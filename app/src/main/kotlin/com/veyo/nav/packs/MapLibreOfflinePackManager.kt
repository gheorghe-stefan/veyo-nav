package com.veyo.nav.packs

import android.content.Context
import com.veyo.nav.data.map.DefaultMapStyleProvider
import com.veyo.nav.data.packs.EuropeanRegionCatalog
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.PackDownloadState
import com.veyo.nav.domain.model.RegionPack
import com.veyo.nav.domain.model.RegionPackStatus
import com.veyo.nav.domain.port.IOfflinePackManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.maplibre.android.MapLibre
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition
import java.util.concurrent.ConcurrentHashMap

/**
 * Android [IOfflinePackManager] backed by MapLibre Native's on-device SQLite [OfflineManager].
 * Downloads real OpenFreeMap vector tile regions onto the device for offline touring, and cleanly
 * detects & resumes downloads interrupted by app updates, crashes, or network loss without
 * re-downloading already cached tiles.
 */
class MapLibreOfflinePackManager(
    context: Context,
    private val catalog: List<RegionPack> = EuropeanRegionCatalog.defaultPacks,
    private val pixelRatio: Float = context.resources.displayMetrics.density,
) : IOfflinePackManager {

    private val appContext = context.applicationContext
    private val activeRegions = ConcurrentHashMap<String, OfflineRegion>()

    private val _packs = MutableStateFlow(
        catalog.map { RegionPackStatus(it, PackDownloadState.NotInstalled) },
    )
    override val packs: StateFlow<List<RegionPackStatus>> = _packs.asStateFlow()

    private val offlineManager: OfflineManager by lazy {
        MapLibre.getInstance(appContext)
        OfflineManager.getInstance(appContext).apply {
            // OpenFreeMap is not subject to Mapbox's default 6,000-tile cap
            runCatching { setOfflineMapboxTileCountLimit(200_000L) }
        }
    }

    init {
        refreshInstalledRegions()
    }

    private fun refreshInstalledRegions() {
        runCatching {
            offlineManager.listOfflineRegions(
                object : OfflineManager.ListOfflineRegionsCallback {
                    override fun onList(offlineRegions: Array<OfflineRegion>?) {
                        val regions = offlineRegions ?: return
                        regions.forEach { region ->
                            val packId = region.metadata.toString(Charsets.UTF_8)
                            if (catalog.any { it.id == packId }) {
                                val existing = activeRegions.putIfAbsent(packId, region)
                                if (existing != null) {
                                    // Clean up any duplicate region left over from earlier versions
                                    runCatching {
                                        region.setDownloadState(OfflineRegion.STATE_INACTIVE)
                                        region.delete(
                                            object : OfflineRegion.OfflineRegionDeleteCallback {
                                                override fun onDelete() = Unit
                                                override fun onError(error: String) = Unit
                                            },
                                        )
                                    }
                                    return@forEach
                                }
                                region.getStatus(
                                    object : OfflineRegion.OfflineRegionStatusCallback {
                                        override fun onStatus(status: OfflineRegionStatus?) {
                                            if (status == null) return
                                            val state = when {
                                                status.isComplete -> PackDownloadState.Installed(
                                                    sizeBytes = status.completedResourceSize,
                                                    updatedAtEpochMs = System.currentTimeMillis(),
                                                )
                                                status.downloadState == OfflineRegion.STATE_ACTIVE -> {
                                                    attachObserver(packId, region)
                                                    PackDownloadState.Downloading(computePercent(status))
                                                }
                                                else -> {
                                                    // Interrupted (e.g. by app update / kill): mark Paused so user can Resume cleanly
                                                    PackDownloadState.Paused(computePercent(status))
                                                }
                                            }
                                            updatePackState(packId, state)
                                        }

                                        override fun onError(error: String?) = Unit
                                    },
                                )
                            }
                        }
                    }

                    override fun onError(error: String) = Unit
                },
            )
        }
    }

    override suspend fun downloadPack(packId: String) {
        val pack = catalog.firstOrNull { it.id == packId } ?: return

        // If a partial/paused/failed region already exists in SQLite, resume it in-place (zero lost tiles!)
        val existingRegion = activeRegions[packId]
        if (existingRegion != null) {
            val currentPct = when (val cur = _packs.value.firstOrNull { it.pack.id == packId }?.state) {
                is PackDownloadState.Paused -> cur.progressPercent
                is PackDownloadState.Downloading -> cur.progressPercent
                else -> 0
            }
            updatePackState(packId, PackDownloadState.Downloading(currentPct))
            runCatching {
                attachObserver(packId, existingRegion)
                existingRegion.setDownloadState(OfflineRegion.STATE_ACTIVE)
            }.onFailure { err ->
                updatePackState(packId, PackDownloadState.Failed(err.message ?: "Resume failed"))
            }
            return
        }

        updatePackState(packId, PackDownloadState.Downloading(0))

        runCatching {
            val bounds = LatLngBounds.Builder()
                .include(LatLng(pack.bounds.southWest.latitude, pack.bounds.southWest.longitude))
                .include(LatLng(pack.bounds.northEast.latitude, pack.bounds.northEast.longitude))
                .build()

            val definition = OfflineTilePyramidRegionDefinition(
                DefaultMapStyleProvider.OPEN_FREE_MAP_DAY_STYLE,
                bounds,
                pack.minZoom,
                pack.maxZoom,
                pixelRatio,
            )

            offlineManager.createOfflineRegion(
                definition,
                packId.toByteArray(Charsets.UTF_8),
                object : OfflineManager.CreateOfflineRegionCallback {
                    override fun onCreate(offlineRegion: OfflineRegion) {
                        activeRegions[packId] = offlineRegion
                        attachObserver(packId, offlineRegion)
                        offlineRegion.setDownloadState(OfflineRegion.STATE_ACTIVE)
                    }

                    override fun onError(error: String) {
                        updatePackState(packId, PackDownloadState.Failed(error))
                    }
                },
            )
        }.onFailure { err ->
            updatePackState(packId, PackDownloadState.Failed(err.message ?: "Download failed"))
        }
    }

    override suspend fun pausePack(packId: String) {
        val region = activeRegions[packId] ?: return
        runCatching {
            region.setDownloadState(OfflineRegion.STATE_INACTIVE)
            val currentPct = when (val cur = _packs.value.firstOrNull { it.pack.id == packId }?.state) {
                is PackDownloadState.Downloading -> cur.progressPercent
                is PackDownloadState.Paused -> cur.progressPercent
                else -> 0
            }
            updatePackState(packId, PackDownloadState.Paused(currentPct))
        }
    }

    override suspend fun resumeAllPaused() {
        val toResume = _packs.value
            .filter { it.state is PackDownloadState.Paused || it.state is PackDownloadState.Failed }
            .map { it.pack.id }
        toResume.forEach { downloadPack(it) }
    }

    override suspend fun deletePack(packId: String) {
        val region = activeRegions.remove(packId)
        if (region == null) {
            updatePackState(packId, PackDownloadState.NotInstalled)
            return
        }
        runCatching {
            region.setDownloadState(OfflineRegion.STATE_INACTIVE)
            region.delete(
                object : OfflineRegion.OfflineRegionDeleteCallback {
                    override fun onDelete() {
                        updatePackState(packId, PackDownloadState.NotInstalled)
                    }

                    override fun onError(error: String) {
                        updatePackState(packId, PackDownloadState.Failed(error))
                    }
                },
            )
        }.onFailure {
            updatePackState(packId, PackDownloadState.NotInstalled)
        }
    }

    override fun isPointCoveredOffline(point: GeoPoint): Boolean =
        _packs.value.any { status ->
            status.state is PackDownloadState.Installed && status.pack.bounds.contains(point)
        }

    private fun attachObserver(packId: String, offlineRegion: OfflineRegion) {
        offlineRegion.setObserver(
            object : OfflineRegion.OfflineRegionObserver {
                override fun onStatusChanged(status: OfflineRegionStatus) {
                    if (status.isComplete) {
                        offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                        updatePackState(
                            packId,
                            PackDownloadState.Installed(
                                sizeBytes = status.completedResourceSize,
                                updatedAtEpochMs = System.currentTimeMillis(),
                            ),
                        )
                    } else if (status.downloadState == OfflineRegion.STATE_ACTIVE) {
                        updatePackState(
                            packId,
                            PackDownloadState.Downloading(computePercent(status)),
                        )
                    } else {
                        updatePackState(
                            packId,
                            PackDownloadState.Paused(computePercent(status)),
                        )
                    }
                }

                override fun onError(error: OfflineRegionError) {
                    updatePackState(
                        packId,
                        PackDownloadState.Failed(error.message),
                    )
                }

                override fun mapboxTileCountLimitExceeded(limit: Long) {
                    updatePackState(
                        packId,
                        PackDownloadState.Failed("Tile count limit ($limit) reached"),
                    )
                }
            },
        )
    }

    private fun computePercent(status: OfflineRegionStatus): Int {
        val required = status.requiredResourceCount
        if (required <= 0L) return 0
        return ((status.completedResourceCount * 100L) / required).toInt().coerceIn(0, 100)
    }

    private fun updatePackState(packId: String, newState: PackDownloadState) {
        _packs.update { list ->
            list.map { item ->
                if (item.pack.id == packId) item.copy(state = newState) else item
            }
        }
    }
}
