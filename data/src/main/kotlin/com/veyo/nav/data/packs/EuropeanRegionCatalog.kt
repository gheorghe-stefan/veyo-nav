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
 * Curated whole-Europe touring regions grouped geographically for offline map downloads.
 * Preserves existing pack IDs (`rhine-valley-home`, `dach-core`, `northern-italy`,
 * `nordics-south`, `balkans-corridor`) so previously downloaded packs stay matched.
 */
object EuropeanRegionCatalog {
    val defaultPacks: List<RegionPack> = listOf(
        // ── DACH & Alpine Core ──
        RegionPack(
            id = "rhine-valley-home",
            name = "Rhine Valley & Vorarlberg (Home)",
            subtitle = "Altstätten, St. Gallen, Bregenz, Lindau, Memmingen",
            countryCodes = listOf("CH", "AT", "LI", "DE"),
            bounds = BoundingBox(
                southWest = GeoPoint(47.15, 9.15),
                northEast = GeoPoint(48.05, 10.35),
            ),
            estimatedSizeMb = 18L,
            minZoom = 6.0,
            maxZoom = 13.0,
            group = "DACH",
            routingTarFileName = "rhine-valley-home-valhalla.tar",
            routingEstimatedSizeMb = 28L,
        ),
        RegionPack(
            id = "dach-core",
            name = "Switzerland, Austria & Southern Germany",
            subtitle = "Alps, Gotthard, Zurich, Munich, Innsbruck",
            countryCodes = listOf("CH", "AT", "DE"),
            bounds = BoundingBox(
                southWest = GeoPoint(45.80, 5.95),
                northEast = GeoPoint(49.00, 14.50),
            ),
            estimatedSizeMb = 420L,
            minZoom = 4.0,
            maxZoom = 12.0,
            group = "DACH",
            routingTarFileName = "dach-core-valhalla.tar",
            routingEstimatedSizeMb = 380L,
        ),
        RegionPack(
            id = "germany-north-central",
            name = "Germany — Central & North",
            subtitle = "Frankfurt, Berlin, Hamburg, Cologne, Baltic Coast",
            countryCodes = listOf("DE"),
            bounds = BoundingBox(
                southWest = GeoPoint(48.80, 5.85),
                northEast = GeoPoint(55.10, 15.10),
            ),
            estimatedSizeMb = 460L,
            minZoom = 4.0,
            maxZoom = 12.0,
            group = "DACH",
            routingTarFileName = "germany-north-central-valhalla.tar",
            routingEstimatedSizeMb = 520L,
        ),

        // ── Western Europe & British Isles ──
        RegionPack(
            id = "france-north-west",
            name = "France — North, Paris & Atlantic",
            subtitle = "Paris, Normandy, Brittany, Loire, Alsace",
            countryCodes = listOf("FR"),
            bounds = BoundingBox(
                southWest = GeoPoint(46.20, -5.20),
                northEast = GeoPoint(51.15, 8.30),
            ),
            estimatedSizeMb = 440L,
            minZoom = 4.0,
            maxZoom = 12.0,
            group = "West",
            routingTarFileName = "france-north-west-valhalla.tar",
            routingEstimatedSizeMb = 480L,
        ),
        RegionPack(
            id = "france-south-alps",
            name = "France — South, Provence & Pyrenees",
            subtitle = "Lyon, Marseille, Côte d'Azur, Chamonix, Corsica",
            countryCodes = listOf("FR", "MC", "AD"),
            bounds = BoundingBox(
                southWest = GeoPoint(41.30, -1.90),
                northEast = GeoPoint(46.50, 9.60),
            ),
            estimatedSizeMb = 390L,
            minZoom = 4.0,
            maxZoom = 12.0,
            group = "West",
            routingTarFileName = "france-south-alps-valhalla.tar",
            routingEstimatedSizeMb = 420L,
        ),
        RegionPack(
            id = "benelux",
            name = "Benelux (Netherlands, Belgium, Luxembourg)",
            subtitle = "Amsterdam, Rotterdam, Brussels, Antwerp, Ardennes",
            countryCodes = listOf("NL", "BE", "LU"),
            bounds = BoundingBox(
                southWest = GeoPoint(49.40, 2.50),
                northEast = GeoPoint(53.60, 7.25),
            ),
            estimatedSizeMb = 220L,
            minZoom = 4.0,
            maxZoom = 12.0,
            group = "West",
            routingTarFileName = "benelux-valhalla.tar",
            routingEstimatedSizeMb = 210L,
        ),
        RegionPack(
            id = "uk-ireland",
            name = "UK & Ireland",
            subtitle = "London, Scotland NC500, Wales, Dublin, Wild Atlantic",
            countryCodes = listOf("GB", "IE"),
            bounds = BoundingBox(
                southWest = GeoPoint(49.85, -10.60),
                northEast = GeoPoint(58.90, 1.85),
            ),
            estimatedSizeMb = 480L,
            minZoom = 4.0,
            maxZoom = 11.0,
            group = "West",
        ),

        // ── Iberia (Spain & Portugal) ──
        RegionPack(
            id = "iberia-spain-north-east",
            name = "Spain — North, Catalonia & Madrid",
            subtitle = "Barcelona, Basque Country, Pyrenees, Madrid, Valencia",
            countryCodes = listOf("ES", "AD"),
            bounds = BoundingBox(
                southWest = GeoPoint(39.20, -9.35),
                northEast = GeoPoint(43.85, 3.40),
            ),
            estimatedSizeMb = 410L,
            minZoom = 4.0,
            maxZoom = 12.0,
            group = "Iberia",
        ),
        RegionPack(
            id = "iberia-south-portugal",
            name = "Portugal & Southern Spain",
            subtitle = "Lisbon, Porto, Algarve, Seville, Andalusia",
            countryCodes = listOf("PT", "ES"),
            bounds = BoundingBox(
                southWest = GeoPoint(35.95, -9.60),
                northEast = GeoPoint(42.20, -0.50),
            ),
            estimatedSizeMb = 390L,
            minZoom = 4.0,
            maxZoom = 12.0,
            group = "Iberia",
        ),

        // ── Italy ──
        RegionPack(
            id = "northern-italy",
            name = "Northern Italy & Dolomites",
            subtitle = "Milan, Lake Garda, Venice, Bolzano, Brenner corridor",
            countryCodes = listOf("IT"),
            bounds = BoundingBox(
                southWest = GeoPoint(44.20, 7.50),
                northEast = GeoPoint(47.10, 13.80),
            ),
            estimatedSizeMb = 310L,
            minZoom = 4.0,
            maxZoom = 12.0,
            group = "Italy",
            routingTarFileName = "northern-italy-valhalla.tar",
            routingEstimatedSizeMb = 320L,
        ),
        RegionPack(
            id = "central-south-italy",
            name = "Central & Southern Italy + Islands",
            subtitle = "Tuscany, Florence, Rome, Amalfi, Puglia, Sicily, Sardinia",
            countryCodes = listOf("IT"),
            bounds = BoundingBox(
                southWest = GeoPoint(36.60, 8.10),
                northEast = GeoPoint(44.45, 18.60),
            ),
            estimatedSizeMb = 430L,
            minZoom = 4.0,
            maxZoom = 11.0,
            group = "Italy",
            routingTarFileName = "central-south-italy-valhalla.tar",
            routingEstimatedSizeMb = 420L,
        ),

        // ── Adriatic, Balkans & Greece ──
        RegionPack(
            id = "croatia-slovenia",
            name = "Slovenia & Croatia (Adriatic Coast)",
            subtitle = "Ljubljana, Istria, Plitvice, Split, Dubrovnik",
            countryCodes = listOf("SI", "HR", "BA"),
            bounds = BoundingBox(
                southWest = GeoPoint(42.30, 13.30),
                northEast = GeoPoint(46.90, 19.50),
            ),
            estimatedSizeMb = 280L,
            minZoom = 4.0,
            maxZoom = 12.0,
            group = "Balkans & GR",
            routingTarFileName = "croatia-slovenia-valhalla.tar",
            routingEstimatedSizeMb = 190L,
        ),
        RegionPack(
            id = "balkans-corridor",
            name = "Hungary & Romania Transit Corridor",
            subtitle = "Vienna, Budapest, Timisoara, Transylvania, Carpathians",
            countryCodes = listOf("AT", "HU", "RO"),
            bounds = BoundingBox(
                southWest = GeoPoint(43.60, 16.00),
                northEast = GeoPoint(48.30, 29.70),
            ),
            estimatedSizeMb = 350L,
            minZoom = 4.0,
            maxZoom = 11.0,
            group = "Balkans & GR",
            routingTarFileName = "balkans-corridor-valhalla.tar",
            routingEstimatedSizeMb = 280L,
        ),
        RegionPack(
            id = "western-balkans-bulgaria",
            name = "Western Balkans & Bulgaria",
            subtitle = "Belgrade, Kotor, Albanian Riviera, Sofia, Black Sea",
            countryCodes = listOf("RS", "ME", "AL", "MK", "BG"),
            bounds = BoundingBox(
                southWest = GeoPoint(40.00, 17.50),
                northEast = GeoPoint(46.20, 28.65),
            ),
            estimatedSizeMb = 320L,
            minZoom = 4.0,
            maxZoom = 11.0,
            group = "Balkans & GR",
        ),
        RegionPack(
            id = "greece-aegean",
            name = "Greece & Peloponnese",
            subtitle = "Thessaloniki, Meteora, Athens, Peloponnese, Crete",
            countryCodes = listOf("GR"),
            bounds = BoundingBox(
                southWest = GeoPoint(34.80, 19.30),
                northEast = GeoPoint(41.80, 28.30),
            ),
            estimatedSizeMb = 340L,
            minZoom = 4.0,
            maxZoom = 11.0,
            group = "Balkans & GR",
        ),

        // ── Central & Eastern Europe ──
        RegionPack(
            id = "poland-cz-sk",
            name = "Poland, Czechia & Slovakia",
            subtitle = "Prague, Kraków, Warsaw, Gdańsk, High Tatras",
            countryCodes = listOf("PL", "CZ", "SK"),
            bounds = BoundingBox(
                southWest = GeoPoint(47.70, 12.05),
                northEast = GeoPoint(54.90, 24.20),
            ),
            estimatedSizeMb = 440L,
            minZoom = 4.0,
            maxZoom = 11.0,
            group = "Central & East",
        ),
        RegionPack(
            id = "baltics",
            name = "Baltic States (Lithuania, Latvia, Estonia)",
            subtitle = "Vilnius, Riga, Tallinn, Curonian Spit",
            countryCodes = listOf("LT", "LV", "EE"),
            bounds = BoundingBox(
                southWest = GeoPoint(53.85, 20.90),
                northEast = GeoPoint(59.70, 28.25),
            ),
            estimatedSizeMb = 190L,
            minZoom = 4.0,
            maxZoom = 12.0,
            group = "Central & East",
        ),

        // ── Scandinavia & Nordics ──
        RegionPack(
            id = "denmark-south-sweden",
            name = "Denmark & Southern Sweden",
            subtitle = "Copenhagen, Jutland, Malmö, Gothenburg, Øresund",
            countryCodes = listOf("DK", "SE"),
            bounds = BoundingBox(
                southWest = GeoPoint(54.50, 8.00),
                northEast = GeoPoint(58.20, 16.80),
            ),
            estimatedSizeMb = 210L,
            minZoom = 4.0,
            maxZoom = 12.0,
            group = "Scandinavia",
            routingTarFileName = "denmark-south-sweden-valhalla.tar",
            routingEstimatedSizeMb = 190L,
        ),
        RegionPack(
            id = "nordics-south",
            name = "Southern Norway & Central Sweden",
            subtitle = "Oslo, Bergen, Western Fjords, Stockholm",
            countryCodes = listOf("NO", "SE"),
            bounds = BoundingBox(
                southWest = GeoPoint(57.50, 4.80),
                northEast = GeoPoint(63.50, 18.50),
            ),
            estimatedSizeMb = 380L,
            minZoom = 4.0,
            maxZoom = 11.0,
            group = "Scandinavia",
            routingTarFileName = "nordics-south-valhalla.tar",
            routingEstimatedSizeMb = 260L,
        ),
        RegionPack(
            id = "nordics-north-finland",
            name = "Northern Scandinavia, Lofoten & Finland",
            subtitle = "Trondheim, Lofoten, Tromsø, Nordkapp, Lapland, Helsinki",
            countryCodes = listOf("NO", "SE", "FI"),
            bounds = BoundingBox(
                southWest = GeoPoint(59.80, 10.50),
                northEast = GeoPoint(71.20, 31.60),
            ),
            estimatedSizeMb = 420L,
            minZoom = 4.0,
            maxZoom = 10.0,
            group = "Scandinavia",
            routingTarFileName = "nordics-north-finland-valhalla.tar",
            routingEstimatedSizeMb = 290L,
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

    override suspend fun pausePack(packId: String) {
        _packs.update { list ->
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

    override suspend fun resumeAllPaused() {
        val pausedIds = _packs.value
            .filter { it.state is PackDownloadState.Paused || it.state is PackDownloadState.Failed }
            .map { it.pack.id }
        pausedIds.forEach { downloadPack(it) }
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
