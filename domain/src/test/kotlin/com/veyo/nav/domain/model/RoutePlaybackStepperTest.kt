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
}
