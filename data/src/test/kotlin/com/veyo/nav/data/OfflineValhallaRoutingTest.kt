package com.veyo.nav.data

import com.veyo.nav.data.environment.SwissOpenDataCrossingScheduleProvider
import com.veyo.nav.data.packs.EuropeanRegionCatalog
import com.veyo.nav.data.packs.InMemoryRoutingPackManager
import com.veyo.nav.data.poi.TomTomSearchPoiRepository
import com.veyo.nav.data.routing.HybridValhallaRoutingEngine
import com.veyo.nav.data.routing.ValhallaOnlineRoutingEngine
import com.veyo.nav.data.routing.ValhallaTransport
import com.veyo.nav.data.session.AtomicFileSessionRepository
import com.veyo.nav.domain.model.BoundingBox
import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.CorridorTimelineItem
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.JurisdictionPolicy
import com.veyo.nav.domain.model.JurisdictionRule
import com.veyo.nav.domain.model.NavigationSessionSnapshot
import com.veyo.nav.domain.model.OfflineRoutingUnavailableException
import com.veyo.nav.domain.model.OnlineRoutingServerException
import com.veyo.nav.domain.model.Poi
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.RouteResult
import com.veyo.nav.domain.model.RoutingEngineSource
import com.veyo.nav.domain.model.SpeedLimitSegment
import com.veyo.nav.domain.model.TollHandling
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.model.Waypoint
import com.veyo.nav.domain.port.IPoiRepository
import com.veyo.nav.domain.port.IRoutingEngine
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.nio.file.Files

class OfflineValhallaRoutingTest {

    private val altstaetten = GeoPoint(47.377, 9.546)
    private val stGallen = GeoPoint(47.424, 9.376)
    private val bregenz = GeoPoint(47.503, 9.747)
    private val lindau = GeoPoint(47.546, 9.684)
    private val memmingenFmm = GeoPoint(47.988, 10.239)

    private val minimalValhallaRouteJson = """
        {
          "trip": {
            "summary": { "length": 10.0, "time": 600 },
            "legs": [
              {
                "shape": "_ibE_seK_seK_seK",
                "maneuvers": [
                  { "type": 1, "length": 10.0, "instruction": "Drive north.", "street_names": ["A13"] }
                ]
              }
            ]
          }
        }
    """.trimIndent()

    private val minimalTraceJson = """
        {
          "admins": [
            { "country_code": "CH" },
            { "country_code": "AT" }
          ],
          "edges": [
            {
              "length": 5.0,
              "speed_limit": 120,
              "toll": true,
              "begin_shape_index": 0,
              "end_shape_index": 1,
              "end_node": { "admin_index": 0 }
            }
          ]
        }
    """.trimIndent()

    @Test
    fun offlineTransportReusesFullValhallaEngineAndTagsSourceOffline() = runTest {
        val routeRequests = mutableListOf<String>()
        val traceRequests = mutableListOf<String>()
        val mockTransport = object : ValhallaTransport {
            override val isOffline: Boolean = true
            override suspend fun route(requestJson: String): String {
                routeRequests += requestJson
                return minimalValhallaRouteJson
            }

            override suspend fun traceAttributes(requestJson: String): String {
                traceRequests += requestJson
                return minimalTraceJson
            }
        }

        val engine = ValhallaOnlineRoutingEngine(transport = mockTransport)
        val result = engine.calculateRoutes(
            RouteRequest(
                vehicleProfile = VehicleProfile.defaultCamper(),
                waypoints = listOf(Waypoint(altstaetten, "Home"), Waypoint(bregenz, "Bregenz")),
                jurisdictionPolicy = JurisdictionPolicy(
                    defaultRule = JurisdictionRule(countryCode = "DEFAULT", vignettes = TollHandling.WARN),
                    countryOverrides = mapOf("CH" to JurisdictionRule(countryCode = "CH", vignettes = TollHandling.ALLOW)),
                ),
                maxAlternatives = 0,
            ),
        )

        assertEquals(RoutingEngineSource.OFFLINE_VALHALLA, result.source)
        assertTrue(routeRequests.isNotEmpty())
        assertTrue(routeRequests.first().contains("\"costing\":\"truck\""))
        assertTrue(routeRequests.first().contains("\"width\":"))
        assertTrue(traceRequests.isNotEmpty())
        assertEquals(120, result.primary.speedLimitAt(1_000.0))
    }

    @Test
    fun hybridEnginePrefersOnlineAndSkipsOfflineWhenOnlineSucceeds() = runTest {
        var offlineCalled = false
        val online = object : IRoutingEngine {
            override suspend fun calculateRoutes(request: RouteRequest): RouteResult =
                RouteResult(dummyRoute("online-1"), source = RoutingEngineSource.ONLINE_VALHALLA)
        }
        val offline = object : IRoutingEngine {
            override suspend fun calculateRoutes(request: RouteRequest): RouteResult {
                offlineCalled = true
                return RouteResult(dummyRoute("offline-1"), source = RoutingEngineSource.OFFLINE_VALHALLA)
            }
        }
        val hybrid = HybridValhallaRoutingEngine(
            onlineEngine = online,
            offlineEngine = offline,
            isOfflinePackAvailable = { true },
            suggestPackName = { "Rhine Valley & Vorarlberg (Home)" },
        )

        val result = hybrid.calculateRoutes(sampleRequest())
        assertEquals(RoutingEngineSource.ONLINE_VALHALLA, result.source)
        assertEquals("online-1", result.primary.id)
        assertEquals(false, offlineCalled)
    }

    @Test
    fun hybridEngineFallsBackToOfflineWhenPackInstalled() = runTest {
        val online = object : IRoutingEngine {
            override suspend fun calculateRoutes(request: RouteRequest): RouteResult {
                throw IllegalStateException("Network unavailable")
            }
        }
        val offline = object : IRoutingEngine {
            override suspend fun calculateRoutes(request: RouteRequest): RouteResult =
                RouteResult(dummyRoute("valhalla-offline"), source = RoutingEngineSource.OFFLINE_VALHALLA)
        }
        val packs = InMemoryRoutingPackManager()
        packs.downloadRoutingPack("rhine-valley-home")

        val hybrid = HybridValhallaRoutingEngine(
            onlineEngine = online,
            offlineEngine = offline,
            isOfflinePackAvailable = { pts -> packs.isRouteCoveredOffline(pts) },
            suggestPackName = { pts -> packs.findSuggestedPackName(pts) },
        )

        val result = hybrid.calculateRoutes(sampleRequest())
        assertEquals(RoutingEngineSource.OFFLINE_VALHALLA, result.source)
        assertEquals("valhalla-offline", result.primary.id)
    }

    @Test
    fun hybridEngineThrowsActionableExceptionWhenOfflineWithoutPack() = runTest {
        val online = object : IRoutingEngine {
            override suspend fun calculateRoutes(request: RouteRequest): RouteResult {
                throw IllegalStateException("Network unavailable")
            }
        }
        val offline = object : IRoutingEngine {
            override suspend fun calculateRoutes(request: RouteRequest): RouteResult =
                error("Should not be called without pack")
        }
        val packs = InMemoryRoutingPackManager()
        val hybrid = HybridValhallaRoutingEngine(
            onlineEngine = online,
            offlineEngine = offline,
            isOfflinePackAvailable = { pts -> packs.isRouteCoveredOffline(pts) },
            suggestPackName = { pts -> packs.findSuggestedPackName(pts) },
        )

        val ex = assertThrows(OfflineRoutingUnavailableException::class.java) {
            kotlinx.coroutines.runBlocking {
                hybrid.calculateRoutes(sampleRequest())
            }
        }
        assertEquals("Rhine Valley & Vorarlberg (Home)", ex.missingRegionHint)
    }

    @Test
    fun hybridEngineThrowsServerTimeoutExceptionInsteadOfOfflineWhenServerTimesOut() = runTest {
        val online = object : IRoutingEngine {
            override suspend fun calculateRoutes(request: RouteRequest): RouteResult {
                throw java.net.SocketTimeoutException("Read timed out")
            }
        }
        val offline = object : IRoutingEngine {
            override suspend fun calculateRoutes(request: RouteRequest): RouteResult =
                error("Should not be called without pack")
        }
        val packs = InMemoryRoutingPackManager()
        val hybrid = HybridValhallaRoutingEngine(
            onlineEngine = online,
            offlineEngine = offline,
            isOfflinePackAvailable = { pts -> packs.isRouteCoveredOffline(pts) },
            suggestPackName = { pts -> packs.findSuggestedPackName(pts) },
        )

        assertThrows(OnlineRoutingServerException::class.java) {
            kotlinx.coroutines.runBlocking {
                hybrid.calculateRoutes(sampleRequest())
            }
        }
    }

    @Test
    fun rhineValleyStarterPackCoversAltstaettenThroughMemmingen() {
        val pack = EuropeanRegionCatalog.defaultPacks.first { it.id == "rhine-valley-home" }
        assertEquals("rhine-valley-home-valhalla.tar", pack.routingTarFileName)
        assertTrue(pack.bounds.contains(altstaetten))
        assertTrue(pack.bounds.contains(stGallen))
        assertTrue(pack.bounds.contains(bregenz))
        assertTrue(pack.bounds.contains(lindau))
        assertTrue(pack.bounds.contains(memmingenFmm))
    }

    @Test
    fun parseDynamicCorridorResolvesBordersFromStateTextWhenCountryCodeMissing() {
        val engine = ValhallaOnlineRoutingEngine(
            transport = object : ValhallaTransport {
                override val isOffline: Boolean = true
                override suspend fun route(requestJson: String): String = minimalValhallaRouteJson
                override suspend fun traceAttributes(requestJson: String): String = "{}"
            },
        )
        val traceJson = """
            {
              "admins": [
                { "country_code": "", "state_text": "Vorarlberg" },
                { "country_code": "", "state_text": "Bayern" },
                { "country_code": "", "state_text": "Graubünden" },
                { "country_code": "", "state_text": "Lombardia" }
              ],
              "edges": [
                { "length": 3.0, "begin_shape_index": 0, "end_shape_index": 1, "end_node": { "admin_index": 0 } },
                { "length": 2.0, "begin_shape_index": 1, "end_shape_index": 2, "end_node": { "admin_index": 1 } },
                { "length": 4.0, "begin_shape_index": 2, "end_shape_index": 3, "end_node": { "admin_index": 2 } },
                { "length": 2.0, "begin_shape_index": 3, "end_shape_index": 4, "end_node": { "admin_index": 3 } }
              ]
            }
        """.trimIndent()
        val shape = listOf(
            GeoPoint(47.52, 9.74),
            GeoPoint(47.55, 9.74),
            GeoPoint(47.56, 9.73),
            GeoPoint(46.34, 9.52),
            GeoPoint(46.32, 9.48),
        )
        val items = engine.parseDynamicCorridorFromTrace(traceJson, shape)
        val borders = items.filter { it.type == CorridorItemType.BORDER }
        assertEquals(3, borders.size)
        assertEquals("AT" to "DE", borders[0].fromCountryCode to borders[0].toCountryCode)
        assertEquals("DE" to "CH", borders[1].fromCountryCode to borders[1].toCountryCode)
        assertEquals("CH" to "IT", borders[2].fromCountryCode to borders[2].toCountryCode)
    }

    @Test
    fun chunkedTraceCarriesPreviousCountryAcrossBoundary() {
        val engine = ValhallaOnlineRoutingEngine(
            transport = object : ValhallaTransport {
                override val isOffline: Boolean = true
                override suspend fun route(requestJson: String): String = minimalValhallaRouteJson
                override suspend fun traceAttributes(requestJson: String): String = "{}"
            },
        )
        val traceJsonChunk2 = """
            {
              "admins": [
                { "country_code": "", "state_text": "Bayern" }
              ],
              "edges": [
                { "length": 1.5, "begin_shape_index": 0, "end_shape_index": 1, "end_node": { "admin_index": 0 } }
              ]
            }
        """.trimIndent()
        val items = engine.parseDynamicCorridorFromTrace(
            traceJson = traceJsonChunk2,
            decodedShape = listOf(GeoPoint(47.552, 9.742), GeoPoint(47.565, 9.735)),
            legOffsetMeters = 50_000.0,
            legIndex = 1,
            initialPrevCountry = "AT",
        )
        val border = items.single { it.type == CorridorItemType.BORDER }
        assertEquals("AT", border.fromCountryCode)
        assertEquals("DE", border.toCountryCode)
        assertEquals(50_000.0, border.routeDistanceMeters, 0.01)

        // Also verify splitShapeIntoTraceChunks splits a >140 km shape
        val longShape = (0..10).map { i -> GeoPoint(47.0 + i * 0.25, 9.5) }
        val chunks = engine.splitShapeIntoTraceChunks(longShape, maxChunkMeters = 100_000.0, maxChunkPoints = 100)
        assertTrue(chunks.size >= 2)
    }

    @Test
    fun atomicFileSessionRepositoryPersistsDynamicCorridorAndSpeedLimits() = runTest {
        val tempFile = Files.createTempFile("veyo_session_test_", ".properties").toFile()
        try {
            val repo = AtomicFileSessionRepository(tempFile)
            val route = Route(
                id = "offline-r1",
                geometry = listOf(altstaetten, bregenz),
                totalDistanceMeters = 24_000.0,
                estimatedDurationSeconds = 1_500L,
                steps = emptyList(),
                summary = "Offline test",
                dynamicCorridorItems = listOf(
                    CorridorTimelineItem(
                        id = "dyn-border-0-1-CH-AT",
                        type = CorridorItemType.BORDER,
                        routeDistanceMeters = 8_500.0,
                        label = "Border CH → AT",
                        details = "International crossing",
                        location = GeoPoint(47.4347, 9.6486),
                        fromCountryCode = "CH",
                        toCountryCode = "AT",
                    ),
                ),
                speedLimits = listOf(
                    SpeedLimitSegment(0.0, 8_500.0, 80),
                    SpeedLimitSegment(8_500.0, 24_000.0, 100),
                ),
            )
            repo.save(
                NavigationSessionSnapshot(
                    origin = altstaetten,
                    destination = bregenz,
                    activeRoute = route,
                ),
            )
            val loaded = repo.load()!!
            val loadedRoute = loaded.activeRoute!!
            assertEquals(1, loadedRoute.dynamicCorridorItems.size)
            val b = loadedRoute.dynamicCorridorItems.single()
            assertEquals(CorridorItemType.BORDER, b.type)
            assertEquals("CH", b.fromCountryCode)
            assertEquals("AT", b.toCountryCode)
            assertEquals(2, loadedRoute.speedLimits.size)
            assertEquals(80, loadedRoute.speedLimitAt(4_000.0))
            assertEquals(100, loadedRoute.speedLimitAt(12_000.0))
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun tomTomSearchPoiRepositoryServesCachedPoisOffline() = runTest {
        val tempCache = Files.createTempFile("veyo_poi_cache_", ".json").toFile()
        try {
            // Seed cache file with a previously fetched TomTom POI
            tempCache.writeText(
                """
                [
                  {
                    "id": "tt-poi-offline-1",
                    "name": "Shell Feldkirch Cached",
                    "category": "FUEL",
                    "lat": 47.236,
                    "lon": 9.595,
                    "address": "Feldkirch, AT"
                  }
                ]
                """.trimIndent(),
                Charsets.UTF_8,
            )
            val emptyFallback = object : IPoiRepository {
                override suspend fun search(
                    query: String,
                    bounds: BoundingBox,
                    categories: Set<PoiCategory>,
                ): List<Poi> = emptyList()

                override suspend fun resolveAccessPoint(poi: Poi, vehicleProfile: VehicleProfile) = null
            }
            val repo = TomTomSearchPoiRepository(
                apiKeyProvider = { null },
                fallback = emptyFallback,
                cacheFile = tempCache,
            )
            val bounds = BoundingBox(GeoPoint(47.20, 9.50), GeoPoint(47.30, 9.70))
            val hits = repo.search("", bounds, setOf(PoiCategory.FUEL))
            assertEquals(1, hits.size)
            assertEquals("Shell Feldkirch Cached", hits.single().name)
            assertEquals(PoiCategory.FUEL, hits.single().category)
        } finally {
            tempCache.delete()
        }
    }

    @Test
    fun parseDynamicCorridorHandlesJsonNullFieldsAndExtractsFerryAndOresundTollFromManeuvers() {
        val engine = ValhallaOnlineRoutingEngine(
            transport = object : ValhallaTransport {
                override val isOffline: Boolean = true
                override suspend fun route(requestJson: String): String = minimalValhallaRouteJson
                override suspend fun traceAttributes(requestJson: String): String = "{}"
            },
        )
        val traceWithNulls = """
            {
              "admins": [
                { "country_code": "DK", "state_text": null },
                { "country_code": null, "state_text": "Skåne län" }
              ],
              "edges": [
                { "length": 1.0, "begin_shape_index": null, "end_shape_index": 1, "end_node": null, "names": null, "toll": null, "tunnel": null, "speed_limit": null },
                { "length": 2.0, "begin_shape_index": 0, "end_shape_index": 1, "end_node": { "admin_index": 0 }, "names": ["E 20"], "toll": true, "speed_limit": 110 }
              ]
            }
        """.trimIndent()
        val parsed = engine.parseDynamicCorridorFromTrace(
            traceJson = traceWithNulls,
            decodedShape = listOf(GeoPoint(55.60, 12.60), GeoPoint(55.60, 12.70)),
        )
        assertTrue(parsed.any { it.type == CorridorItemType.TOLL && it.label.contains("E 20") })

        val tripJson = com.google.gson.JsonParser.parseString(
            """
            {
              "legs": [
                {
                  "shape": "",
                  "maneuvers": [
                    { "type": 28, "toll": true, "ferry": true, "length": 18.925, "instruction": "Take the Rødby (DK) - Puttgarden (D)/E 47 Ferry." },
                    { "type": 24, "toll": true, "length": 299.987, "instruction": "Keep left to stay on E 20 toward Malmø." }
                  ]
                }
              ]
            }
            """.trimIndent(),
        ).asJsonObject
        val fb = engine.extractManeuverFallbackCorridor(tripJson)
        assertEquals(2, fb.size)
        val ferry = fb.first { it.type == CorridorItemType.FERRY }
        assertTrue(ferry.label.contains("Rødby (DK) - Puttgarden (D)"))
        val toll = fb.first { it.type == CorridorItemType.TOLL }
        assertTrue(toll.label.contains("E 20"))
    }

    @Test
    fun consolidateTollItemsCollapsesVignetteCountriesAndKeepsDistinctDistanceTolls() {
        val engine = ValhallaOnlineRoutingEngine(
            transport = object : ValhallaTransport {
                override val isOffline: Boolean = true
                override suspend fun route(requestJson: String): String = minimalValhallaRouteJson
                override suspend fun traceAttributes(requestJson: String): String = "{}"
            },
        )
        val input = listOf(
            CorridorTimelineItem("ch-1", CorridorItemType.TOLL, 1_000.0, "CH Toll: A13", lengthMeters = 10_000.0, toCountryCode = "CH"),
            CorridorTimelineItem("ch-2", CorridorItemType.TOLL, 15_000.0, "CH Toll: A13", lengthMeters = 20_000.0, toCountryCode = "CH"),
            CorridorTimelineItem("fr-1", CorridorItemType.TOLL, 50_000.0, "FR Toll: A40", lengthMeters = 8_000.0, toCountryCode = "FR"),
            CorridorTimelineItem("fr-2", CorridorItemType.TOLL, 58_800.0, "FR Toll: A40", lengthMeters = 5_000.0, toCountryCode = "FR"),
            CorridorTimelineItem("fr-3", CorridorItemType.TOLL, 75_000.0, "FR Toll: A41", lengthMeters = 12_000.0, toCountryCode = "FR"),
        )
        val out = engine.consolidateTollItems(input)
        val chItems = out.filter { it.toCountryCode == "CH" }
        assertEquals(1, chItems.size)
        assertEquals("Switzerland Vignette", chItems.single().label)
        assertEquals(0.0, chItems.single().lengthMeters, 0.01) // highway-entry point event only
        assertTrue(chItems.single().details!!.contains("30.0 km"))

        val frItems = out.filter { it.toCountryCode == "FR" }
        assertEquals(2, frItems.size)
        assertEquals(13_800.0, frItems[0].lengthMeters, 0.01) // merged across 800m ramp gap
        assertEquals(12_000.0, frItems[1].lengthMeters, 0.01) // kept separate (>1.5km gap)
    }

    @Test
    fun buildRequestPayloadSetsUseRailFerryForCarAndCamper() {
        val engine = ValhallaOnlineRoutingEngine(
            transport = object : ValhallaTransport {
                override val isOffline: Boolean = true
                override suspend fun route(requestJson: String): String = minimalValhallaRouteJson
                override suspend fun traceAttributes(requestJson: String): String = "{}"
            },
        )
        val carAllowed = engine.buildRequestPayload(
            RouteRequest(
                vehicleProfile = VehicleProfile.defaultCar(),
                waypoints = listOf(Waypoint(altstaetten, "Home"), Waypoint(bregenz, "Bregenz")),
                allowFerries = true,
            ),
        )
        val carBlocked = engine.buildRequestPayload(
            RouteRequest(
                vehicleProfile = VehicleProfile.defaultCar(),
                waypoints = listOf(Waypoint(altstaetten, "Home"), Waypoint(bregenz, "Bregenz")),
                allowFerries = false,
            ),
        )
        val camperAllowed = engine.buildRequestPayload(
            RouteRequest(
                vehicleProfile = VehicleProfile.defaultCamper(),
                waypoints = listOf(Waypoint(altstaetten, "Home"), Waypoint(bregenz, "Bregenz")),
                allowFerries = true,
            ),
        )
        val camperBlocked = engine.buildRequestPayload(
            RouteRequest(
                vehicleProfile = VehicleProfile.defaultCamper(),
                waypoints = listOf(Waypoint(altstaetten, "Home"), Waypoint(bregenz, "Bregenz")),
                allowFerries = false,
            ),
        )

        assertTrue(carAllowed.contains("\"use_rail_ferry\":0.5"))
        assertTrue(carBlocked.contains("\"use_rail_ferry\":0.0"))
        assertTrue(camperAllowed.contains("\"use_rail_ferry\":0.5"))
        assertTrue(camperBlocked.contains("\"use_rail_ferry\":0.0"))
    }

    @Test
    fun enrichTripWithTraceDeduplicatesMultipleSwissTollStretchesAndManeuverFallback() = runTest {
        val routeJson = """
            {
              "trip": {
                "summary": { "length": 45.0, "time": 2700 },
                "legs": [
                  {
                    "shape": "_ibE_seK_seK_seK",
                    "maneuvers": [
                      { "type": 1, "length": 7.6, "toll": true, "instruction": "Drive north on A13.", "street_names": ["A13"], "begin_shape_index": 0 },
                      { "type": 8, "length": 34.1, "toll": true, "instruction": "Continue on A13.", "street_names": ["A13"], "begin_shape_index": 0 }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()
        val traceJson = """
            {
              "admins": [{ "country_code": "CH" }],
              "edges": [
                { "length": 0.321, "toll": false, "begin_shape_index": 0, "end_shape_index": 0, "end_node": { "admin_index": 0 } },
                { "length": 6.0, "toll": true, "names": ["A13"], "begin_shape_index": 0, "end_shape_index": 1, "end_node": { "admin_index": 0 } },
                { "length": 4.5, "toll": false, "begin_shape_index": 1, "end_shape_index": 1, "end_node": { "admin_index": 0 } },
                { "length": 20.0, "toll": true, "names": ["A13"], "begin_shape_index": 1, "end_shape_index": 1, "end_node": { "admin_index": 0 } }
              ]
            }
        """.trimIndent()

        val engine = ValhallaOnlineRoutingEngine(
            transport = object : ValhallaTransport {
                override val isOffline: Boolean = true
                override suspend fun route(requestJson: String): String = routeJson
                override suspend fun traceAttributes(requestJson: String): String = traceJson
            },
        )
        val result = engine.calculateRoutes(
            RouteRequest(
                vehicleProfile = VehicleProfile.defaultCamper(),
                waypoints = listOf(Waypoint(altstaetten, "Heidiland"), Waypoint(bregenz, "Home")),
                maxAlternatives = 0,
            ),
        )

        val tollItems = result.primary.dynamicCorridorItems.filter { it.type == CorridorItemType.TOLL }
        assertEquals(1, tollItems.size)
        val chVignette = tollItems.single()
        assertEquals("Switzerland Vignette", chVignette.label)
        assertEquals("CH", chVignette.toCountryCode)
        assertEquals(0.0, chVignette.lengthMeters, 0.01)
        assertTrue(chVignette.details?.contains("26.0 km motorway") == true)
        assertTrue(chVignette.details?.contains("0.0 km motorway") == false)
    }

    @Test
    fun vereinaRailFerryIsClassifiedAsSingleCarTrainNotFerryOrTunnel() = runTest {
        val routeJson = """
            {
              "trip": {
                "summary": { "length": 71.5, "time": 6000 },
                "legs": [
                  {
                    "shape": "_ibE_seK_seK_seK",
                    "maneuvers": [
                      { "type": 28, "length": 19.5, "ferry": true, "instruction": "Take the RhB Autoverlad Vereina Ferry.", "street_names": ["RhB Autoverlad Vereina"], "begin_shape_index": 0 }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()
        val traceJson = """
            {
              "admins": [{ "country_code": "CH" }],
              "edges": [
                { "length": 19.488, "use": "rail-ferry", "tunnel": true, "names": ["RhB Autoverlad Vereina"], "begin_shape_index": 0, "end_shape_index": 1, "end_node": { "admin_index": 0 } }
              ]
            }
        """.trimIndent()

        val engine = ValhallaOnlineRoutingEngine(
            transport = object : ValhallaTransport {
                override val isOffline: Boolean = true
                override suspend fun route(requestJson: String): String = routeJson
                override suspend fun traceAttributes(requestJson: String): String = traceJson
            },
        )
        val result = engine.calculateRoutes(
            RouteRequest(
                vehicleProfile = VehicleProfile.defaultCamper(),
                waypoints = listOf(Waypoint(altstaetten, "Heidiland"), Waypoint(bregenz, "Zernez")),
                maxAlternatives = 0,
            ),
        )

        val items = result.primary.dynamicCorridorItems
        assertEquals(1, items.count { it.type == CorridorItemType.CAR_TRAIN })
        assertEquals("Car Train: RhB Autoverlad Vereina", items.single { it.type == CorridorItemType.CAR_TRAIN }.label)
        assertEquals(0, items.count { it.type == CorridorItemType.FERRY })
        assertEquals(0, items.count { it.type == CorridorItemType.TUNNEL })
    }

    @Test
    fun buildRequestPayloadRespectsAllowRailFerriesIndependentlyOfAllowFerries() {
        val engine = ValhallaOnlineRoutingEngine(
            transport = object : ValhallaTransport {
                override val isOffline: Boolean = true
                override suspend fun route(requestJson: String): String = minimalValhallaRouteJson
                override suspend fun traceAttributes(requestJson: String): String = "{}"
            },
        )
        val payload = engine.buildRequestPayload(
            RouteRequest(
                vehicleProfile = VehicleProfile.defaultCamper(),
                waypoints = listOf(Waypoint(altstaetten, "Heidiland"), Waypoint(bregenz, "Zernez")),
                allowFerries = true,
                allowRailFerries = false,
            ),
        )
        assertTrue(payload.contains("\"use_ferry\":0.5"))
        assertTrue(payload.contains("\"use_rail_ferry\":0.0"))
    }

    @Test
    fun vereinaAndEurotunnelSchedulesEvaluateClosedAtEtaProperly() {
        val provider = SwissOpenDataCrossingScheduleProvider()
        val zone = java.time.ZoneId.of("Europe/Zurich")

        val nightVereina = provider.evaluateCarTrainSchedule(
            "Car Train: RhB Autoverlad Vereina",
            java.time.ZonedDateTime.of(2026, 12, 26, 1, 10, 0, 0, zone),
        )!!
        assertEquals(true, nightVereina.isClosedAtArrival)
        assertEquals("05:20", nightVereina.departureTimeLocal)
        assertEquals(250, nightVereina.waitMinutes)

        val preOpenVereina = provider.evaluateCarTrainSchedule(
            "Car Train: RhB Autoverlad Vereina",
            java.time.ZonedDateTime.of(2026, 12, 26, 5, 5, 0, 0, zone),
        )!!
        assertEquals(false, preOpenVereina.isClosedAtArrival)
        assertEquals("05:20", preOpenVereina.departureTimeLocal)
        assertEquals(15, preOpenVereina.waitMinutes)

        val afternoonVereina = provider.evaluateCarTrainSchedule(
            "Car Train: RhB Autoverlad Vereina",
            java.time.ZonedDateTime.of(2026, 12, 26, 14, 5, 0, 0, zone),
        )!!
        assertEquals(false, afternoonVereina.isClosedAtArrival)
        assertEquals("14:20", afternoonVereina.departureTimeLocal)
        assertEquals(15, afternoonVereina.waitMinutes)

        val eurotunnel = provider.evaluateCarTrainSchedule(
            "Car Train: Eurotunnel Le Shuttle",
            java.time.ZonedDateTime.of(2026, 12, 26, 1, 10, 0, 0, zone),
        )!!
        assertEquals(false, eurotunnel.isClosedAtArrival)
    }

    @Test
    fun buildRequestPayloadIncludesOriginHeadingAndToleranceWhenProvided() {
        val engine = ValhallaOnlineRoutingEngine(
            transport = object : ValhallaTransport {
                override val isOffline: Boolean = true
                override suspend fun route(requestJson: String): String = minimalValhallaRouteJson
                override suspend fun traceAttributes(requestJson: String): String = "{}"
            },
        )
        val payload = engine.buildRequestPayload(
            RouteRequest(
                vehicleProfile = VehicleProfile.defaultCar(),
                waypoints = listOf(Waypoint(altstaetten, "Home"), Waypoint(bregenz, "Bregenz")),
                originHeadingDegrees = 185.4,
            ),
        )
        assertTrue(payload.contains("\"heading\":185"))
        assertTrue(payload.contains("\"heading_tolerance\":60"))
    }

    @Test
    fun sessionRepositoryPersistsAndRestoresPreferred3dTiltAcrossReinstalls() = runTest {
        val tempFile = Files.createTempFile("veyo-session-tilt-", ".props").toFile()
        try {
            val writer = AtomicFileSessionRepository(tempFile)
            writer.save(
                NavigationSessionSnapshot(
                    origin = altstaetten,
                    preferred3dTiltDegrees = 43.5,
                ),
            )
            val reader = AtomicFileSessionRepository(tempFile)
            val loaded = reader.load()
            assertEquals(43.5, loaded!!.preferred3dTiltDegrees, 0.01)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun longDistanceStitchedRoutesTraceAllLegsWithEdgeWalkAndPreserveExactBorders() = runTest {
        val routeCalls = java.util.concurrent.atomic.AtomicInteger(0)
        val tracePayloads = java.util.Collections.synchronizedList(mutableListOf<String>())
        val fakeTransport = object : ValhallaTransport {
            override val isOffline: Boolean = false
            override suspend fun route(requestJson: String): String {
                routeCalls.incrementAndGet()
                return minimalValhallaRouteJson
            }

            override suspend fun traceAttributes(requestJson: String): String {
                tracePayloads += requestJson
                return """
                    {
                      "admins": [
                        {"country_code": "DK", "country_text": "Danmark"},
                        {"country_code": "SE", "country_text": "Sverige"}
                      ],
                      "edges": [
                        {"length": 15.4, "begin_shape_index": 0, "end_shape_index": 1, "end_node": {"admin_index": 0}},
                        {"length": 14.2, "begin_shape_index": 1, "end_shape_index": 2, "end_node": {"admin_index": 1}}
                      ]
                    }
                """.trimIndent()
            }
        }
        val engine = ValhallaOnlineRoutingEngine(transport = fakeTransport)
        val result = engine.calculateRoutes(
            RouteRequest(
                vehicleProfile = VehicleProfile.defaultCar(),
                waypoints = listOf(
                    Waypoint(GeoPoint(47.42, 9.52), "Home CH"),
                    Waypoint(GeoPoint(69.65, 18.95), "Tromso NO"),
                ),
                maxAlternatives = 0,
            ),
        )
        assertTrue(routeCalls.get() >= 3, "Expected multi-leg continental route, got ${routeCalls.get()} legs")
        assertEquals(routeCalls.get(), tracePayloads.size, "Expected every stitched leg to be traced via /trace_attributes")
        assertTrue(tracePayloads.all { it.contains("\"shape_match\":\"edge_walk\"") })
        val borders = result.primary.dynamicCorridorItems.filter { it.type == CorridorItemType.BORDER }
        assertTrue(borders.size >= routeCalls.get(), "Expected traced border items across all stitched legs")
    }

    private fun sampleRequest(): RouteRequest =
        RouteRequest(
            vehicleProfile = VehicleProfile.defaultCar(),
            waypoints = listOf(Waypoint(altstaetten, "Home"), Waypoint(memmingenFmm, "FMM")),
        )

    private fun dummyRoute(id: String): Route =
        Route(
            id = id,
            geometry = listOf(altstaetten, memmingenFmm),
            totalDistanceMeters = 95_000.0,
            estimatedDurationSeconds = 5_200L,
            steps = emptyList(),
        )
}
