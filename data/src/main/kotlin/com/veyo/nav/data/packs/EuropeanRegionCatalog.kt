package com.veyo.nav.data.packs

import com.veyo.nav.domain.model.BoundingBox
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.PackDownloadState
import com.veyo.nav.domain.model.RegionPack
import com.veyo.nav.domain.model.RegionPackStatus
import com.veyo.nav.domain.port.IOfflinePackManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Curated European touring regions for M2 regional offline pack downloads.
 */
object EuropeanRegionCatalog {
    val defaultPacks: List<RegionPack> = listOf(
        RegionPack(
            id = "rhine-valley-home",
            name = "Rhine Valley & Vorarlberg (Home)",
            subtitle = "St. Gallen, Appenzell, Bregenz, Lake Constance",
            countryCodes = listOf("CH", "AT", "LI"),
            bounds = BoundingBox(
                southWest = GeoPoint(47.18, 9.20),
                northEast = GeoPoint(47.58, 9.85),
            ),
            estimatedSizeMb = 18L,
            minZoom = 6.0,
            maxZoom = 13.0,
        ),
        RegionPack(
            id = "dach-core",
            name = "DACH — CH, AT & Southern DE",
            subtitle = "Alps, Gotthard, Zurich, Munich, Innsbruck",
            countryCodes = listOf("CH", "AT", "DE"),
            bounds = BoundingBox(
                southWest = GeoPoint(45.80, 5.95),
                northEast = GeoPoint(49.00, 14.50),
            ),
            estimatedSizeMb = 420L,
            minZoom = 4.0,
            maxZoom = 12.0,
        ),
        RegionPack(
            id = "northern-italy",
            name = "Northern Italy & Dolomites",
            subtitle = "Milan, Lake Garda, Bolzano, Brenner corridor",
            countryCodes = listOf("IT"),
            bounds = BoundingBox(
                southWest = GeoPoint(44.20, 7.50),
                northEast = GeoPoint(47.10, 13.80),
            ),
            estimatedSizeMb = 310L,
            minZoom = 4.0,
            maxZoom = 12.0,
        ),
        RegionPack(
            id = "nordics-south",
            name = "Southern Norway & Sweden",
            subtitle = "Oslo, Bergen, fjords & ferry corridors",
            countryCodes = listOf("NO", "SE"),
            bounds = BoundingBox(
                southWest = GeoPoint(57.50, 4.80),
                northEast = GeoPoint(63.50, 18.50),
            ),
            estimatedSizeMb = 380L,
            minZoom = 4.0,
            maxZoom = 11.0,
        ),
        RegionPack(
            id = "balkans-corridor",
            name = "Romania & Transit Corridor",
            subtitle = "Vienna, Budapest, Timisoara, Transylvania",
            countryCodes = listOf("AT", "HU", "RO"),
            bounds = BoundingBox(
                southWest = GeoPoint(43.60, 16.00),
                northEast = GeoPoint(48.30, 29.70),
            ),
            estimatedSizeMb = 350L,
            minZoom = 4.0,
            maxZoom = 11.0,
        ),
    )
}

/**
 * Pure JVM in-memory [IOfflinePackManager] for deterministic unit tests and headless execution.
 */
class InMemoryOfflinePackManager(
    catalog: List<RegionPack> = EuropeanRegionCatalog.defaultPacks,
) : IOfflinePackManager {

    private val _packs = MutableStateFlow(
        catalog.map { RegionPackStatus(it, PackDownloadState.NotInstalled) },
    )
    override val packs: StateFlow<List<RegionPackStatus>> = _packs.asStateFlow()

    override suspend fun downloadPack(packId: String) {
        _packs.update { list ->
            list.map { status ->
                if (status.pack.id == packId) {
                    status.copy(
                        state = PackDownloadState.Installed(
                            sizeBytes = status.pack.estimatedSizeMb * 1_024L * 1_024L,
                            updatedAtEpochMs = System.currentTimeMillis(),
                        ),
                    )
                } else {
                    status
                }
            }
        }
    }

    override suspend fun deletePack(packId: String) {
        _packs.update { list ->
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
        _packs.value.any { status ->
            status.state is PackDownloadState.Installed && status.pack.bounds.contains(point)
        }
}
