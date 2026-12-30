package com.veyo.nav.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RoutePlaybackStepperTest {

    private val stepper = RoutePlaybackStepper(defaultSpeedKmh = 50.0)

    private fun sampleRoute(): Route {
        // ~1.11 km north along longitude 9.5178
        val start = GeoPoint(47.3860, 9.5178)
        val mid = GeoPoint(47.3910, 9.5178)
        val end = GeoPoint(47.3960, 9.5178)
        val seg1 = RouteGeometry.distanceMeters(start, mid)
        val seg2 = RouteGeometry.distanceMeters(mid, end)
        return Route(
            id = "test-route",
            geometry = listOf(start, mid, end),
            totalDistanceMeters = seg1 + seg2,
            estimatedDurationSeconds = 90L,
            steps = listOf(
                RouteStep(0.0, seg1, ManeuverType.DEPART, "Local Rd", speedLimitKmh = 50),
                RouteStep(seg1, seg2, ManeuverType.STRAIGHT, "Highway", speedLimitKmh = 100),
                RouteStep(seg1 + seg2, 0.0, ManeuverType.ARRIVE, speedLimitKmh = 30),
            ),
        )
    }

    @Test
    fun `advances along route at active segment speed limit`() {
        val route = sampleRoute()
        val initial = stepper.initialState(route)

        assertEquals(0.0, initial.distanceMeters, 1e-6)
        assertEquals(50, initial.speedLimitKmh)
        assertEquals(50.0, initial.speedKmh, 1e-6)
        assertFalse(initial.isFinished)

        // 10 seconds at 50 km/h (~13.889 m/s) -> ~138.89 meters
        val after10s = stepper.advance(initial, deltaSeconds = 10.0, speedMultiplier = 1.0)
        assertEquals(50.0 / 3.6 * 10.0, after10s.distanceMeters, 0.1)
        assertTrue(after10s.location.latitude > initial.location.latitude)
        assertEquals(0.0, after10s.bearingDegrees, 1.0) // heading due north
    }

    @Test
    fun `applies speed multiplier and transitions speed limit across segments`() {
        val route = sampleRoute()
        val initial = stepper.initialState(route)

        // Advance 25 seconds at 2x speed on 50 km/h segment -> ~694m (past midpoint ~556m into 100 km/h segment)
        val next = stepper.advance(initial, deltaSeconds = 25.0, speedMultiplier = 2.0)
        assertEquals(100, next.speedLimitKmh)
        assertEquals(100.0, next.speedKmh, 1e-6)
        assertFalse(next.isFinished)
    }

    @Test
    fun `clamps cleanly at destination and marks finished`() {
        val route = sampleRoute()
        val initial = stepper.initialState(route)

        val finished = stepper.advance(initial, deltaSeconds = 600.0, speedMultiplier = 5.0)
        assertTrue(finished.isFinished)
        assertEquals(0.0, finished.speedKmh, 1e-6)
        assertEquals(route.geometry.last().latitude, finished.location.latitude, 1e-6)
        assertEquals(route.geometry.last().longitude, finished.location.longitude, 1e-6)
    }

    @Test
    fun `tracks per-edge speedLimitSegments inside a single motorway step (sliproad 70 to Autobahn 120)`() {
        val start = GeoPoint(47.0400, 9.4620)
        val end = GeoPoint(47.0600, 9.4620)
        val total = RouteGeometry.distanceMeters(start, end) // ~2.22 km
        val route = Route(
            id = "sarganserland-merge",
            geometry = listOf(start, end),
            totalDistanceMeters = total,
            estimatedDurationSeconds = 90L,
            // Single maneuver step whose midpoint was sampled at 70 km/h on the sliproad
            steps = listOf(
                RouteStep(0.0, total, ManeuverType.KEEP_RIGHT, "A13", speedLimitKmh = 70),
                RouteStep(total, 0.0, ManeuverType.ARRIVE, speedLimitKmh = 70),
            ),
            // Exact Valhalla /trace_attributes edge speed limits: 70 on sliproad (0..400m), 120 on A13 (400m..end)
            speedLimits = listOf(
                SpeedLimitSegment(0.0, 400.0, 70),
                SpeedLimitSegment(400.0, total, 120),
            ),
        )

        val onSliproad = stepper.initialState(route, startDistanceMeters = 100.0)
        assertEquals(70, onSliproad.speedLimitKmh)
        assertEquals(70.0, onSliproad.speedKmh, 1e-6)

        // Advance 25s at 70 km/h (~486 m -> ~586 m along route, merged onto 120 km/h Autobahn)
        val onAutobahn = stepper.advance(onSliproad, deltaSeconds = 25.0, speedMultiplier = 1.0)
        assertEquals(120, onAutobahn.speedLimitKmh)
        assertEquals(120.0, onAutobahn.speedKmh, 1e-6)
    }
}
