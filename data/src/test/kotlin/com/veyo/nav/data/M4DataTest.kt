package com.veyo.nav.data

import com.veyo.nav.data.corridor.EuropeanCorridorCatalog
import com.veyo.nav.data.routing.ValhallaOnlineRoutingEngine
import com.veyo.nav.data.session.AtomicFileSessionRepository
import com.veyo.nav.domain.model.CorridorEventProjector
import com.veyo.nav.domain.model.EuropeanJurisdictions
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.NavigationSessionSnapshot
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.TollHandling
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.model.Waypoint
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class M4DataTest {

    @Test
    fun `valhalla costing maps toll handling AVOID vs WARN accurately`() {
        val router = ValhallaOnlineRoutingEngine()
        val waypoints = listOf(
            Waypoint(GeoPoint(47.386, 9.518)),
            Waypoint(GeoPoint(47.503, 9.747)),
        )

        val avoidPayload = router.buildRequestPayload(
            RouteRequest(
                vehicleProfile = VehicleProfile.defaultCamper(),
                waypoints = waypoints,
                jurisdictionPolicy = EuropeanJurisdictions.policyFor(TollHandling.AVOID),
            ),
        )
        assertTrue(avoidPayload.contains("\"use_tolls\":0.0"))
        assertTrue(avoidPayload.contains("\"use_highways\":0.35"))

        val warnPayload = router.buildRequestPayload(
            RouteRequest(
                vehicleProfile = VehicleProfile.defaultCamper(),
                waypoints = waypoints,
                jurisdictionPolicy = EuropeanJurisdictions.policyFor(TollHandling.WARN),
            ),
        )
        assertTrue(warnPayload.contains("\"use_tolls\":1.0"))
        assertTrue(warnPayload.contains("\"use_highways\":1.0"))
    }

    @Test
    fun `european corridor catalog projects borders, tunnels, and parkings onto Rhine Valley to Bregenz route`() {
        val route = Route(
            id = "home-to-bregenz",
            geometry = listOf(
                GeoPoint(47.386, 9.518),
                GeoPoint(47.454, 9.641),
                GeoPoint(47.503, 9.747),
            ),
            totalDistanceMeters = 24_000.0,
            estimatedDurationSeconds = 1_600L,
            steps = emptyList(),
        )

        val projected = CorridorEventProjector(maxLateralDistanceMeters = 2_500.0).projectOntoRoute(
            route = route,
            landmarks = EuropeanCorridorCatalog.allLandmarks,
        )

        assertTrue(projected.any { it.id == "border-stmargrethen-hoechst" })
        assertTrue(projected.any { it.id == "tunnel-pfaender" })
    }

    @Test
    fun `session repository persists tollHandling, countryTollOverrides, and corridorLookaheadMeters`(
        @TempDir tempDir: File,
    ) = runTest {
        val repo = AtomicFileSessionRepository(File(tempDir, "m4_session.properties"))
        val snapshot = NavigationSessionSnapshot(
            origin = GeoPoint(47.386, 9.518),
            tollHandling = TollHandling.WARN,
            countryTollOverrides = mapOf("CH" to TollHandling.ALLOW, "AT" to TollHandling.AVOID),
            corridorLookaheadMeters = 200_000.0,
        )

        repo.save(snapshot)
        val restored = repo.load()

        assertEquals(TollHandling.WARN, restored?.tollHandling)
        assertEquals(TollHandling.ALLOW, restored?.countryTollOverrides?.get("CH"))
        assertEquals(TollHandling.AVOID, restored?.countryTollOverrides?.get("AT"))
        assertEquals(200_000.0, restored?.corridorLookaheadMeters)
    }

    @Test
    fun `valhalla extracts forbidden AT toll edges while keeping CH allowed`() {
        val router = ValhallaOnlineRoutingEngine()
        val policy = EuropeanJurisdictions.policyFor(
            defaultHandling = TollHandling.WARN,
            countryOverrides = mapOf("CH" to TollHandling.ALLOW, "AT" to TollHandling.AVOID),
        )
        assertTrue(router.hasMixedPerCountryTollPolicy(policy))
        assertEquals(setOf("AT"), router.countriesToAvoidTolls(policy))

        val decodedShape = listOf(
            GeoPoint(47.38, 9.52), // 0: CH A13
            GeoPoint(47.36, 9.55), // 1: CH A13
            GeoPoint(47.34, 9.63), // 2: AT A14
            GeoPoint(47.30, 9.65), // 3: AT A14
        )
        val traceJson = """
            {
              "admins": [{"country_code": "CH"}, {"country_code": "AT"}],
              "edges": [
                {"toll": true, "begin_shape_index": 0, "end_shape_index": 1, "end_node": {"admin_index": 0}},
                {"toll": true, "begin_shape_index": 2, "end_shape_index": 3, "end_node": {"admin_index": 1}}
              ]
            }
        """.trimIndent()

        val forbidden = router.extractForbiddenPointsFromTrace(traceJson, decodedShape, setOf("AT"))
        assertEquals(1, forbidden.size)
        assertEquals(decodedShape[2], forbidden.first())
    }
}
