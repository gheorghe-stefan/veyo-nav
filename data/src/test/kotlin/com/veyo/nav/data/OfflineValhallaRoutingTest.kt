package com.veyo.nav.data

import com.veyo.nav.data.packs.EuropeanRegionCatalog
import com.veyo.nav.data.packs.InMemoryRoutingPackManager
import com.veyo.nav.data.routing.HybridValhallaRoutingEngine
import com.veyo.nav.data.routing.ValhallaOnlineRoutingEngine
import com.veyo.nav.data.routing.ValhallaTransport
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.JurisdictionPolicy
import com.veyo.nav.domain.model.JurisdictionRule
import com.veyo.nav.domain.model.OfflineRoutingUnavailableException
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.RouteResult
import com.veyo.nav.domain.model.RoutingEngineSource
import com.veyo.nav.domain.model.TollHandling
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.model.Waypoint
import com.veyo.nav.domain.port.IRoutingEngine
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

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
    fun rhineValleyStarterPackCoversAltstaettenThroughMemmingen() {
        val pack = EuropeanRegionCatalog.defaultPacks.first { it.id == "rhine-valley-home" }
        assertEquals("rhine-valley-home-valhalla.tar", pack.routingTarFileName)
        assertTrue(pack.bounds.contains(altstaetten))
        assertTrue(pack.bounds.contains(stGallen))
        assertTrue(pack.bounds.contains(bregenz))
        assertTrue(pack.bounds.contains(lindau))
        assertTrue(pack.bounds.contains(memmingenFmm))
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
