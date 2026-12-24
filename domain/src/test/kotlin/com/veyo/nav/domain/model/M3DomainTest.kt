package com.veyo.nav.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class M3DomainTest {

    private fun straightNorthRoute(): Route {
        val p0 = GeoPoint(47.3860, 9.5178)
        val p1 = GeoPoint(47.3960, 9.5178) // ~1112m north
        val p2 = GeoPoint(47.3960, 9.5320) // ~1068m east
        val leg1 = RouteGeometry.distanceMeters(p0, p1)
        val leg2 = RouteGeometry.distanceMeters(p1, p2)
        return Route(
            id = "m3-route",
            geometry = listOf(p0, p1, p2),
            totalDistanceMeters = leg1 + leg2,
            estimatedDurationSeconds = 180L,
            steps = listOf(
                RouteStep(0.0, leg1, ManeuverType.DEPART, "Rheintalstrasse", "Drive north on Rheintalstrasse", 80),
                RouteStep(leg1, leg2, ManeuverType.RIGHT, "A13", "Turn right onto A13", 100),
                RouteStep(leg1 + leg2, 0.0, ManeuverType.ARRIVE, null, "Arrive at destination", 30),
            ),
        )
    }

    @Test
    fun `projects on-route and laterally offset points accurately`() {
        val route = straightNorthRoute()
        val onRoute = RouteGeometry.offsetPointMeters(route.geometry.first(), northMeters = 500.0, eastMeters = 0.0)
        val offRoute = RouteGeometry.offsetPointMeters(route.geometry.first(), northMeters = 500.0, eastMeters = 100.0)

        val projOn = RouteGeometry.projectOntoRoute(route, onRoute)
        val projOff = RouteGeometry.projectOntoRoute(route, offRoute)

        assertEquals(500.0, projOn.alongTrackMeters, 5.0)
        assertTrue(projOn.crossTrackMeters < 2.0)

        assertEquals(500.0, projOff.alongTrackMeters, 5.0)
        assertEquals(100.0, projOff.crossTrackMeters, 5.0)
    }

    @Test
    fun `guidance arbiter throttles, deduplicates, and triggers staged approach prompts`() {
        val route = straightNorthRoute()
        val arbiter = DefaultGuidanceArbiter(spokenCooldownMs = 4_000L)
        val turnAt = route.steps[1].distanceFromStartMeters // ~1112m

        // 250m before turn -> PREPARE_300M speaks once
        val pos250 = RouteGeometry.sampleAlongRoute(route, turnAt - 250.0).location
        val first = arbiter.evaluate(
            route,
            FusedPosition(pos250, 20.0, 0.0, 5.0, 1.0, PositionSource.GNSS, 1_000L),
            nowEpochMs = 1_000L,
        )
        assertNotNull(first)
        assertTrue(first!!.shouldSpeak)
        assertEquals(ManeuverType.RIGHT, first.maneuver)

        // Repeated tick in same stage -> does not re-speak
        val repeat = arbiter.evaluate(
            route,
            FusedPosition(pos250, 20.0, 0.0, 5.0, 1.0, PositionSource.GNSS, 10_000L),
            nowEpochMs = 10_000L,
        )
        assertFalse(repeat!!.shouldSpeak)

        // 60m before turn after cooldown -> ACTION_80M speaks with HIGH priority
        val pos60 = RouteGeometry.sampleAlongRoute(route, turnAt - 60.0).location
        val action = arbiter.evaluate(
            route,
            FusedPosition(pos60, 15.0, 0.0, 5.0, 1.0, PositionSource.GNSS, 15_000L),
            nowEpochMs = 15_000L,
        )
        assertTrue(action!!.shouldSpeak)
        assertEquals(GuidancePriority.HIGH, action.priority)
    }

    @Test
    fun `off-route detector requires sustained GNSS deviation and suppresses dead reckoning`() {
        val route = straightNorthRoute()
        val detector = OffRouteDetector(
            OffRouteConfig(deviationThresholdMeters = 50.0, sustainedDurationMs = 3_000L),
        )
        val driftedPoint = RouteGeometry.offsetPointMeters(route.geometry.first(), northMeters = 300.0, eastMeters = 90.0)

        // Dead reckoning inside tunnel should NOT trigger off-route reroute
        val drStatus = detector.evaluate(
            route,
            FusedPosition(driftedPoint, 20.0, 0.0, 25.0, 0.6, PositionSource.DEAD_RECKONING, 1_000L),
            nowEpochMs = 1_000L,
        )
        assertFalse(drStatus.shouldReroute)

        // Transient GNSS spike at t=2000ms -> off-route true, but not yet sustained
        val t1 = detector.evaluate(
            route,
            FusedPosition(driftedPoint, 20.0, 0.0, 5.0, 1.0, PositionSource.GNSS, 2_000L),
            nowEpochMs = 2_000L,
        )
        assertTrue(t1.isOffRoute)
        assertFalse(t1.shouldReroute)

        // Sustained 3s later at t=5100ms -> triggers reroute!
        val t2 = detector.evaluate(
            route,
            FusedPosition(driftedPoint, 20.0, 0.0, 5.0, 1.0, PositionSource.GNSS, 5_100L),
            nowEpochMs = 5_100L,
        )
        assertTrue(t2.shouldReroute)
    }

    @Test
    fun `tunnel dead reckoning advances along route, decays confidence, and recovers on GNSS`() {
        val route = straightNorthRoute()
        val dr = TunnelDeadReckoningEngine()
        val startFix = FusedPosition(
            location = route.geometry.first(),
            speedMps = 20.0, // 72 km/h
            bearingDegrees = 0.0,
            accuracyMeters = 4.0,
            confidence = 1.0,
            source = PositionSource.GNSS,
            timestampEpochMs = 0L,
        )
        dr.onGnssFix(route, startFix)

        // 10 seconds inside tunnel at 20 m/s -> ~200m forward, DEAD_RECKONING, decayed confidence
        val tick10 = dr.onTunnelTick(route, deltaSeconds = 10.0, nowEpochMs = 10_000L)
        assertNotNull(tick10)
        assertEquals(PositionSource.DEAD_RECKONING, tick10!!.source)
        assertTrue(tick10.confidence in 0.5..0.95)
        val proj10 = RouteGeometry.projectOntoRoute(route, tick10.location)
        assertEquals(200.0, proj10.alongTrackMeters, 5.0)

        // Very long outage (200s) -> transitions to LOST
        val tickLost = dr.onTunnelTick(route, deltaSeconds = 200.0, nowEpochMs = 210_000L)
        assertEquals(PositionSource.LOST, tickLost!!.source)

        // GNSS returns -> back to GNSS with full confidence
        val recovered = dr.onGnssFix(route, startFix.copy(timestampEpochMs = 220_000L))
        assertEquals(PositionSource.GNSS, recovered.source)
        assertEquals(1.0, recovered.confidence, 1e-6)
    }
}
