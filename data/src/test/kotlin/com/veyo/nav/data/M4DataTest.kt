package com.veyo.nav.data

import com.veyo.nav.data.corridor.EuropeanCorridorCatalog
import com.veyo.nav.data.routing.ValhallaOnlineRoutingEngine
import com.veyo.nav.data.session.AtomicFileSessionRepository
import com.veyo.nav.domain.model.CorridorEventProjector
import com.veyo.nav.domain.model.EuropeanJurisdictions
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.NavigationSessionSnapshot
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteOptimization
import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.SavedPlace
import com.veyo.nav.domain.model.TollHandling
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.model.VehicleType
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
        assertTrue(warnPayload.contains("\"use_highways\":0.75"))
        assertTrue(warnPayload.contains("\"country_crossing_cost\":30"))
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
    fun `session repository persists independent car and campervan vignettes and identity details`(
        @TempDir tempDir: File,
    ) = runTest {
        val repo = AtomicFileSessionRepository(File(tempDir, "per_vehicle_session.properties"))
        val car = VehicleProfile.defaultCar().copy(
            displayName = "Audi A4",
            vehicleColor = "Silver",
            licensePlate = "SG 11111",
            countryTollOverrides = mapOf("CH" to TollHandling.ALLOW, "AT" to TollHandling.ALLOW),
        )
        val camper = VehicleProfile.defaultCamper().copy(
            displayName = "Grand California",
            vehicleColor = "White",
            licensePlate = "SG 22222",
            widthMeters = 2.05,
            countryTollOverrides = mapOf("CH" to TollHandling.ALLOW, "AT" to TollHandling.AVOID),
        )
        val snapshot = NavigationSessionSnapshot(
            origin = GeoPoint(47.386, 9.518),
            vehicleProfile = camper,
            carProfile = car,
            camperProfile = camper,
            countryTollOverrides = camper.countryTollOverrides,
        )

        repo.save(snapshot)
        val restored = repo.load()

        assertEquals(VehicleType.CAMPER, restored?.vehicleProfile?.type)
        assertEquals("Grand California", restored?.camperProfile?.displayName)
        assertEquals("White", restored?.camperProfile?.vehicleColor)
        assertEquals("SG 22222", restored?.camperProfile?.licensePlate)
        assertEquals(2.05, restored?.camperProfile?.widthMeters)
        assertEquals(TollHandling.AVOID, restored?.camperProfile?.countryTollOverrides?.get("AT"))

        assertEquals("Audi A4", restored?.carProfile?.displayName)
        assertEquals("Silver", restored?.carProfile?.vehicleColor)
        assertEquals("SG 11111", restored?.carProfile?.licensePlate)
        assertEquals(TollHandling.ALLOW, restored?.carProfile?.countryTollOverrides?.get("AT"))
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

    @Test
    fun `explicit owned AT and CH vignettes take precedence over generic AVOID default tolls`() {
        val router = ValhallaOnlineRoutingEngine()
        val policy = EuropeanJurisdictions.policyFor(
            defaultHandling = TollHandling.AVOID,
            countryOverrides = mapOf("CH" to TollHandling.ALLOW, "AT" to TollHandling.ALLOW),
        )
        assertTrue(router.hasMixedPerCountryTollPolicy(policy))
        assertEquals(false, router.isCountryTollForbidden(policy, "CH"))
        assertEquals(false, router.isCountryTollForbidden(policy, "AT"))
        assertEquals(true, router.isCountryTollForbidden(policy, "IT"))

        val decodedShape = listOf(
            GeoPoint(47.38, 9.52), // 0: CH A13
            GeoPoint(47.36, 9.61), // 1: AT A14 (Kriessern/Mäder -> Bregenz)
            GeoPoint(47.48, 9.72), // 2: AT A14
            GeoPoint(46.00, 11.12), // 3: IT A22 (excluded via default AVOID)
        )
        val traceJson = """
            {
              "admins": [{"country_code": "CH"}, {"country_code": "AT"}, {"country_code": "IT"}],
              "edges": [
                {"toll": true, "begin_shape_index": 0, "end_shape_index": 1, "end_node": {"admin_index": 0}},
                {"toll": true, "begin_shape_index": 1, "end_shape_index": 2, "end_node": {"admin_index": 1}},
                {"toll": true, "begin_shape_index": 2, "end_shape_index": 3, "end_node": {"admin_index": 2}}
              ]
            }
        """.trimIndent()

        val forbidden = router.extractForbiddenPointsForPolicy(traceJson, decodedShape, policy)
        assertEquals(1, forbidden.size)
        assertEquals(decodedShape[2], forbidden.first())
    }

    @Test
    fun `valhalla distinct route check separates divergent corridors while filtering duplicates`() {
        val router = ValhallaOnlineRoutingEngine()
        val kriessernRoute = Route(
            id = "primary",
            geometry = listOf(
                GeoPoint(47.386, 9.518),
                GeoPoint(47.358, 9.607), // Kriessern / Mäder
                GeoPoint(47.372, 9.658), // Altach A14
                GeoPoint(47.503, 9.747), // Bregenz
            ),
            totalDistanceMeters = 32_000.0,
            estimatedDurationSeconds = 2_200L,
            steps = emptyList(),
        )
        val diepoldsauAlt = Route(
            id = "alt",
            geometry = listOf(
                GeoPoint(47.386, 9.518),
                GeoPoint(47.415, 9.635), // Balgach / Widnau / Diepoldsau
                GeoPoint(47.392, 9.665), // Hohenems A14
                GeoPoint(47.503, 9.747), // Bregenz
            ),
            totalDistanceMeters = 32_400.0,
            estimatedDurationSeconds = 2_260L,
            steps = emptyList(),
        )
        assertEquals(false, router.isDistinctRoute(kriessernRoute, kriessernRoute))
        assertEquals(true, router.isDistinctRoute(diepoldsauAlt, kriessernRoute))
    }

    @Test
    fun `valhalla ranks primary strictly by fastest time or shortest distance criteria`() {
        val router = ValhallaOnlineRoutingEngine()
        val diepoldsau = Route(
            id = "diepoldsau",
            geometry = listOf(GeoPoint(47.386, 9.518), GeoPoint(47.988, 10.240)),
            totalDistanceMeters = 110_200.0,
            estimatedDurationSeconds = 5_460L, // 1h 31m
            steps = emptyList(),
        )
        val altach = Route(
            id = "altach",
            geometry = listOf(GeoPoint(47.386, 9.518), GeoPoint(47.988, 10.240)),
            totalDistanceMeters = 112_900.0,
            estimatedDurationSeconds = 5_220L, // 1h 27m (faster!)
            steps = emptyList(),
        )
        val scenicShort = Route(
            id = "scenic",
            geometry = listOf(GeoPoint(47.386, 9.518), GeoPoint(47.988, 10.240)),
            totalDistanceMeters = 104_500.0, // shortest distance!
            estimatedDurationSeconds = 6_400L,
            steps = emptyList(),
        )

        val byFastest = router.rankRoutesByOptimization(
            listOf(diepoldsau, altach, scenicShort),
            RouteOptimization.FASTEST,
        )
        assertEquals("altach", byFastest.first().id)
        assertEquals("diepoldsau", byFastest[1].id)

        val byShortest = router.rankRoutesByOptimization(
            listOf(diepoldsau, altach, scenicShort),
            RouteOptimization.SHORTEST,
        )
        assertEquals("scenic", byShortest.first().id)
        assertEquals("diepoldsau", byShortest[1].id)
    }

    @Test
    fun `valhalla parses real OSM speed limits and leaves untagged edges null`() {
        val router = ValhallaOnlineRoutingEngine()
        val traceJson = """
            {
              "edges": [
                {"length": 0.2, "speed_limit": 50},
                {"length": 0.3, "speed_limit": 50},
                {"length": 0.1},
                {"length": 0.4, "speed_limit": 80}
              ]
            }
        """.trimIndent()

        val segments = router.parseSpeedLimitsFromTrace(traceJson)
        assertEquals(2, segments.size)
        assertEquals(0.0, segments[0].startDistanceMeters, 1e-6)
        assertEquals(500.0, segments[0].endDistanceMeters, 1e-6)
        assertEquals(50, segments[0].speedLimitKmh)
        assertEquals(600.0, segments[1].startDistanceMeters, 1e-6)
        assertEquals(1_000.0, segments[1].endDistanceMeters, 1e-6)
        assertEquals(80, segments[1].speedLimitKmh)

        val route = Route(
            id = "test-limits",
            geometry = listOf(GeoPoint(47.386, 9.518), GeoPoint(47.395, 9.518)),
            totalDistanceMeters = 1_000.0,
            estimatedDurationSeconds = 60L,
            steps = emptyList(),
            speedLimits = segments,
        )
        assertEquals(50, route.speedLimitAt(250.0))
        assertEquals(null, route.speedLimitAt(550.0))
        assertEquals(80, route.speedLimitAt(800.0))
    }

    @Test
    fun `session repository persists locally saved places with address and timestamp`(
        @TempDir tempDir: File,
    ) = runTest {
        val repo = AtomicFileSessionRepository(File(tempDir, "saved_places_session.properties"))
        val places = listOf(
            SavedPlace(
                id = "saved-1",
                name = "Andrei's House",
                location = GeoPoint(47.4245, 9.3767),
                address = "Multergasse 10, St. Gallen",
                createdAtEpochMs = 1_798_200_000_000L,
            ),
            SavedPlace(
                id = "saved-2",
                name = "Home",
                location = GeoPoint(47.3862, 9.5188),
                createdAtEpochMs = 1_798_200_001_000L,
            ),
        )
        repo.save(
            NavigationSessionSnapshot(
                origin = GeoPoint(47.3862, 9.5188),
                savedPlaces = places,
            ),
        )
        val restored = repo.load()
        assertEquals(2, restored?.savedPlaces?.size)
        assertEquals("Andrei's House", restored?.savedPlaces?.get(0)?.name)
        assertEquals("Multergasse 10, St. Gallen", restored?.savedPlaces?.get(0)?.address)
        assertEquals(47.4245, restored?.savedPlaces?.get(0)?.location?.latitude ?: 0.0, 1e-6)
        assertEquals(1_798_200_000_000L, restored?.savedPlaces?.get(0)?.createdAtEpochMs)
        assertEquals("Home", restored?.savedPlaces?.get(1)?.name)
        assertEquals(null, restored?.savedPlaces?.get(1)?.address)
    }
}
