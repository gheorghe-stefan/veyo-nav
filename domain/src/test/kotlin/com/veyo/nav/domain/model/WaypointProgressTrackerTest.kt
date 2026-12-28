package com.veyo.nav.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WaypointProgressTrackerTest {

    private val heidiland = GeoPoint(47.0115, 9.5110)

    @Test
    fun `driving straight through within 50m clears waypoint at any speed`() {
        val tracker = WaypointProgressTracker()
        val near = RouteGeometry.offsetPointMeters(heidiland, northMeters = 45.0, eastMeters = 0.0)

        val eval = tracker.evaluate(position = near, speedKmh = 50.0, waypoint = heidiland)
        assertEquals(WaypointProximityState.REACHED, eval.state)
        assertFalse(eval.justEnteredApproaching)
    }

    @Test
    fun `stopping or parking within 120m clears waypoint`() {
        val tracker = WaypointProgressTracker()
        val parked = RouteGeometry.offsetPointMeters(heidiland, northMeters = 95.0, eastMeters = 0.0)

        val eval = tracker.evaluate(position = parked, speedKmh = 5.0, waypoint = heidiland)
        assertEquals(WaypointProximityState.REACHED, eval.state)
    }

    @Test
    fun `approaching within 220m at speed returns APPROACHING and fires once`() {
        val tracker = WaypointProgressTracker()
        val approaching = RouteGeometry.offsetPointMeters(heidiland, northMeters = 180.0, eastMeters = 0.0)

        val first = tracker.evaluate(position = approaching, speedKmh = 60.0, waypoint = heidiland)
        assertEquals(WaypointProximityState.APPROACHING, first.state)
        assertTrue(first.justEnteredApproaching)

        val second = tracker.evaluate(position = approaching, speedKmh = 55.0, waypoint = heidiland)
        assertEquals(WaypointProximityState.APPROACHING, second.state)
        assertFalse(second.justEnteredApproaching)
    }

    @Test
    fun `approaching within 250m then departing past 400m auto-clears waypoint`() {
        val tracker = WaypointProgressTracker()
        val close = RouteGeometry.offsetPointMeters(heidiland, northMeters = 200.0, eastMeters = 0.0)
        val departed = RouteGeometry.offsetPointMeters(heidiland, northMeters = 420.0, eastMeters = 0.0)

        val approachEval = tracker.evaluate(position = close, speedKmh = 70.0, waypoint = heidiland)
        assertEquals(WaypointProximityState.APPROACHING, approachEval.state)

        val departEval = tracker.evaluate(position = departed, speedKmh = 80.0, waypoint = heidiland)
        assertEquals(WaypointProximityState.REACHED, departEval.state)
    }

    @Test
    fun `staying far away without approaching stays EN_ROUTE`() {
        val tracker = WaypointProgressTracker()
        val far = RouteGeometry.offsetPointMeters(heidiland, northMeters = 1_500.0, eastMeters = 0.0)

        val eval = tracker.evaluate(position = far, speedKmh = 100.0, waypoint = heidiland)
        assertEquals(WaypointProximityState.EN_ROUTE, eval.state)
        assertFalse(eval.justEnteredApproaching)
    }

    @Test
    fun `reset clears closest approach history`() {
        val tracker = WaypointProgressTracker()
        val close = RouteGeometry.offsetPointMeters(heidiland, northMeters = 200.0, eastMeters = 0.0)
        val far = RouteGeometry.offsetPointMeters(heidiland, northMeters = 450.0, eastMeters = 0.0)

        tracker.evaluate(position = close, speedKmh = 60.0, waypoint = heidiland)
        tracker.reset()

        val afterReset = tracker.evaluate(position = far, speedKmh = 80.0, waypoint = heidiland)
        assertEquals(WaypointProximityState.EN_ROUTE, afterReset.state)
    }
}
