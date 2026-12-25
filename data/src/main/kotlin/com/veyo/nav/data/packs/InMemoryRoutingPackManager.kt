package com.veyo.nav.data.packs

import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.PackDownloadState
import com.veyo.nav.domain.model.RegionPack
import com.veyo.nav.domain.model.RegionPackStatus
import com.veyo.nav.domain.port.IRoutingPackManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Pure JVM in-memory [IRoutingPackManager] for unit tests and headless execution.
 */
class InMemoryRoutingPackManager(
    catalog: List<RegionPack> = EuropeanRegionCatalog.defaultPacks.filter { it.routingTarFileName != null },
) : IRoutingPackManager {

    private val _routingPacks = MutableStateFlow(
        catalog.map { RegionPackStatus(it, PackDownloadState.NotInstalled) },
    )
    override val routingPacks: StateFlow<List<RegionPackStatus>> = _routingPacks.asStateFlow()

    override suspend fun downloadRoutingPack(packId: String) {
        _routingPacks.update { list ->
            list.map { status ->
                if (status.pack.id == packId) {
                    val sizeMb = status.pack.routingEstimatedSizeMb ?: status.pack.estimatedSizeMb
                    status.copy(
                        state = PackDownloadState.Installed(
                            sizeBytes = sizeMb * 1_024L * 1_024L,
                            updatedAtEpochMs = System.currentTimeMillis(),
                        ),
                    )
                } else {
                    status
                }
            }
        }
    }

    override suspend fun pauseRoutingPack(packId: String) {
        _routingPacks.update { list ->
            list.map { status ->
                val cur = status.state
                if (status.pack.id == packId && cur is PackDownloadState.Downloading) {
                    status.copy(state = PackDownloadState.Paused(cur.progressPercent))
                } else {
                    status
                }
            }
        }
    }

    override suspend fun resumeAllPausedRoutingPacks() {
        val pausedIds = _routingPacks.value
            .filter { it.state is PackDownloadState.Paused || it.state is PackDownloadState.Failed }
            .map { it.pack.id }
        pausedIds.forEach { downloadRoutingPack(it) }
    }

    override suspend fun deleteRoutingPack(packId: String) {
        _routingPacks.update { list ->
            list.map { status ->
                if (status.pack.id == packId) {
                    status.copy(state = PackDownloadState.NotInstalled)
                } else {
                    status
                }
            }
        }
    }

    override fun isPointCoveredOffline(point: GeoPoint): Boolean =
        _routingPacks.value.any { status ->
            status.state is PackDownloadState.Installed && status.pack.bounds.contains(point)
        }

    override fun isRouteCoveredOffline(waypoints: List<GeoPoint>): Boolean =
        findBestInstalledPackId(waypoints) != null

    override fun findBestInstalledPackId(waypoints: List<GeoPoint>): String? {
        if (waypoints.isEmpty()) return null
        return _routingPacks.value
            .filter { status ->
                status.state is PackDownloadState.Installed &&
                    waypoints.all { wp -> status.pack.bounds.contains(wp) }
            }
            .minByOrNull { it.pack.routingEstimatedSizeMb ?: Long.MAX_VALUE }
            ?.pack
            ?.id
    }

    override fun findSuggestedPackName(waypoints: List<GeoPoint>): String? {
        if (waypoints.isEmpty()) return null
        return _routingPacks.value
            .filter { status -> waypoints.all { wp -> status.pack.bounds.contains(wp) } }
            .minByOrNull { it.pack.routingEstimatedSizeMb ?: Long.MAX_VALUE }
            ?.pack
            ?.name
    }
}
