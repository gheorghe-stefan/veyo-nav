package com.veyo.nav.data

import com.veyo.nav.data.packs.InMemoryOfflinePackManager
import com.veyo.nav.data.poi.HybridPoiRepository
import com.veyo.nav.data.routing.FallbackRoutingEngine
import com.veyo.nav.data.routing.StubRoutingEngine
import com.veyo.nav.data.routing.ValhallaOnlineRoutingEngine
import com.veyo.nav.domain.model.BoundingBox
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.domain.model.PackDownloadState
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.RouteResult
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.model.VehicleType
import com.veyo.nav.domain.model.Waypoint
import com.veyo.nav.domain.port.IRoutingEngine
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class M2DataAdaptersTest {

    @Test
    fun `valhalla router parses primary route, maneuvers, and camper costing payload`() {
        val router = ValhallaOnlineRoutingEngine()
        val request = RouteRequest(
            vehicleProfile = VehicleProfile.defaultCamper(),
            waypoints = listOf(
                Waypoint(GeoPoint(47.386, 9.518)),
                Waypoint(GeoPoint(47.424, 9.376)),
            ),
            allowFerries = false,
            maxAlternatives = 2,
        )

        val payload = router.buildRequestPayload(request)
        assertTrue(payload.contains("\"costing\":\"truck\""))
        assertTrue(payload.contains("\"height\":2.5"))
        assertTrue(payload.contains("\"length\":6.2"))
        assertTrue(payload.contains("\"weight\":3.5"))
        assertTrue(payload.contains("\"use_ferry\":0.0"))

        val fixture = """
            {
              "trip": {
                "summary": { "length": 12.5, "time": 900.0 },
                "legs": [
                  {
                    "shape": "{~f~iF~ps|U_ulLnnqC",
                    "maneuvers": [
                      { "type": 1, "instruction": "Drive north on Hauptstrasse.", "street_names": ["Hauptstrasse"], "length": 2.5, "time": 200.0 },
                      { "type": 10, "instruction": "Turn right onto A13.", "street_names": ["A13"], "length": 10.0, "time": 700.0 }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        val result = router.parseResponse(fixture, VehicleType.CAMPER)
        assertEquals("valhalla-primary", result.primary.id)
        assertEquals(2, result.primary.steps.size)
        assertEquals(ManeuverType.DEPART, result.primary.steps[0].maneuver)
        assertEquals(ManeuverType.RIGHT, result.primary.steps[1].maneuver)
        assertEquals("A13", result.primary.steps[1].roadName)
        assertTrue(result.primary.geometry.size >= 2)
    }

    @Test
    fun `fallback routing engine degrades cleanly to stub when primary throws`() = runTest {
        val failingPrimary = object : IRoutingEngine {
            override suspend fun calculateRoutes(request: RouteRequest): RouteResult {
                throw RuntimeException("Offline / timeout")
            }
        }
        val fallbackRouter = FallbackRoutingEngine(failingPrimary, StubRoutingEngine())
        val request = RouteRequest(
            vehicleProfile = VehicleProfile.defaultCar(),
            waypoints = listOf(
                Waypoint(GeoPoint(47.386, 9.518)),
                Waypoint(GeoPoint(47.424, 9.376)),
            ),
        )

        val result = fallbackRouter.calculateRoutes(request)
        assertEquals("stub-primary", result.primary.id)
        assertTrue(result.primary.geometry.size >= 2)
    }

    @Test
    fun `hybrid poi repository searches offline catalog and resolves camper access point`() = runTest {
        val repo = HybridPoiRepository(enableOnlineNominatim = false)
        val bounds = BoundingBox(GeoPoint(47.0, 9.0), GeoPoint(47.6, 9.9))

        val parkings = repo.search("St. Gallen", bounds, setOf(PoiCategory.PARKING))
        assertTrue(parkings.isNotEmpty())

        val stGallenParking = parkings.first()
        val camperAp = repo.resolveAccessPoint(stGallenParking, VehicleProfile.defaultCamper())
        assertNotNull(camperAp)
        assertTrue((camperAp!!.maxHeightMeters ?: 99.0) >= 2.5)
    }

    @Test
    fun `offline pack manager tracks download, coverage, and delete`() = runTest {
        val manager = InMemoryOfflinePackManager()
        val homePoint = GeoPoint(47.38605127835311, 9.517826337793556)

        assertFalse(manager.isPointCoveredOffline(homePoint))

        manager.downloadPack("rhine-valley-home")
        assertTrue(manager.isPointCoveredOffline(homePoint))
        assertTrue(
            manager.packs.value.first { it.pack.id == "rhine-valley-home" }.state is PackDownloadState.Installed,
        )

        manager.deletePack("rhine-valley-home")
        assertFalse(manager.isPointCoveredOffline(homePoint))
    }

    @Test
    fun `european region catalog covers major hubs across all regions with unique ids`() {
        val packs = com.veyo.nav.data.packs.EuropeanRegionCatalog.defaultPacks
        assertEquals(packs.size, packs.map { it.id }.toSet().size)
        assertTrue(packs.size >= 18)

        val hubs = listOf(
            GeoPoint(47.37, 8.54), // Zurich
            GeoPoint(52.52, 13.40), // Berlin
            GeoPoint(48.86, 2.35), // Paris
            GeoPoint(38.72, -9.14), // Lisbon
            GeoPoint(41.39, 2.17), // Barcelona
            GeoPoint(41.90, 12.50), // Rome
            GeoPoint(43.51, 16.44), // Split
            GeoPoint(37.98, 23.73), // Athens
            GeoPoint(52.23, 21.01), // Warsaw
            GeoPoint(59.91, 10.75), // Oslo
            GeoPoint(60.17, 24.94), // Helsinki
            GeoPoint(44.43, 26.10), // Bucharest
        )
        hubs.forEach { city ->
            assertTrue(
                packs.any { it.bounds.contains(city) },
                "Expected a European offline pack covering $city",
            )
        }
    }

    @Test
    fun `stub routing engine builds multi-leg route through intermediate waypoint`() = runTest {
        val engine = StubRoutingEngine()
        val a = GeoPoint(47.386, 9.518)
        val c = GeoPoint(47.424, 9.376)
        val b = GeoPoint(47.503, 9.747)

        val result = engine.calculateRoutes(
            RouteRequest(
                vehicleProfile = VehicleProfile.defaultCar(),
                waypoints = listOf(Waypoint(a), Waypoint(c), Waypoint(b)),
            ),
        )

        assertTrue(result.primary.geometry.size >= 9)
        assertTrue(result.primary.steps.size >= 9)
        assertEquals(a, result.primary.geometry.first())
        assertEquals(b, result.primary.geometry.last())
    }
}
