package com.veyo.nav.domain.model

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OffRouteDetectorTest {

    private val origin = GeoPoint(47.2000, 9.5500)
    private val northRoute = Route(
        id = "north-r",
        geometry = (0..20).map { i ->
            RouteGeometry.offsetPointMeters(origin, northMeters = i * 100.0, eastMeters = 0.0)
        },
        steps = emptyList(),
        totalDistanceMeters = 2_000.0,
        estimatedDurationSeconds = 100L,
    )

    private fun pos(
        northM: Double,
        eastM: Double,
        bearingDeg: Double = 0.0,
        speedMps: Double = 20.0,
        accM: Double = 5.0,
        source: PositionSource = PositionSource.GNSS,
        tsMs: Long,
    ) = FusedPosition(
        location = RouteGeometry.offsetPointMeters(origin, northMeters = northM, eastMeters = eastM),
        speedMps = speedMps,
        bearingDegrees = bearingDeg,
        accuracyMeters = accM,
        confidence = 0.9,
        source = source,
        timestampEpochMs = tsMs,
    )

    @Test
    fun `urban canyon poor accuracy discounts cross-track to prevent false reroute`() {
        val detector = OffRouteDetector()
        // 55 m east with 40 m accuracy -> discount = min(40*0.45=18, 25) = 18 -> effective = 37 m <= 50 m
        assertFalse(detector.evaluate(northRoute, pos(500.0, 55.0, accM = 40.0, tsMs = 1_000L), 1_000L).shouldReroute)
        assertFalse(detector.evaluate(northRoute, pos(520.0, 55.0, accM = 40.0, tsMs = 5_000L), 5_000L).shouldReroute)
    }

    @Test
    fun `genuine off-route sustained for 3s triggers reroute and respects cooldown`() {
        val detector = OffRouteDetector()
        assertFalse(detector.evaluate(northRoute, pos(500.0, 65.0, tsMs = 1_000L), 1_000L).shouldReroute)
        assertFalse(detector.evaluate(northRoute, pos(520.0, 65.0, tsMs = 3_000L), 3_000L).shouldReroute)
        assertTrue(detector.evaluate(northRoute, pos(540.0, 65.0, tsMs = 4_100L), 4_100L).shouldReroute)
        // Within 10 s cooldown -> suppressed
        assertFalse(detector.evaluate(northRoute, pos(560.0, 65.0, tsMs = 8_000L), 8_000L).shouldReroute)
    }

    @Test
    fun `wrong motorway exit with heading divergence triggers fast reroute around 2s`() {
        val detector = OffRouteDetector()
        // 28 m east, bearing 55 deg (diverging from 0 deg northbound highway), growing cross-track
        assertFalse(detector.evaluate(northRoute, pos(500.0, 26.0, bearingDeg = 55.0, tsMs = 1_000L), 1_000L).shouldReroute)
        assertFalse(detector.evaluate(northRoute, pos(515.0, 32.0, bearingDeg = 55.0, tsMs = 2_000L), 2_000L).shouldReroute)
        assertTrue(detector.evaluate(northRoute, pos(530.0, 38.0, bearingDeg = 55.0, tsMs = 3_000L), 3_000L).shouldReroute)
    }

    @Test
    fun `dead reckoning suppresses off-route triggering inside tunnels`() {
        val detector = OffRouteDetector()
        val dr = pos(500.0, 80.0, source = PositionSource.DEAD_RECKONING, tsMs = 1_000L)
        assertFalse(detector.evaluate(northRoute, dr, 1_000L).shouldReroute)
        val dr2 = pos(540.0, 80.0, source = PositionSource.DEAD_RECKONING, tsMs = 6_000L)
        assertFalse(detector.evaluate(northRoute, dr2, 6_000L).shouldReroute)
    }
}
