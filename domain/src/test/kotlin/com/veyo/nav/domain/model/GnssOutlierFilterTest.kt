package com.veyo.nav.domain.model

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GnssOutlierFilterTest {

    private val origin = GeoPoint(47.2000, 9.5500)

    private fun fix(northM: Double, eastM: Double, accM: Double, tsMs: Long) = FusedPosition(
        location = RouteGeometry.offsetPointMeters(origin, northMeters = northM, eastMeters = eastM),
        speedMps = 33.3,
        bearingDegrees = 0.0,
        accuracyMeters = accM,
        confidence = 0.9,
        source = PositionSource.GNSS,
        timestampEpochMs = tsMs,
    )

    @Test
    fun `normal 1Hz highway progression at 120 kmh is accepted`() {
        val filter = GnssOutlierFilter()
        assertTrue(filter.accept(fix(0.0, 0.0, 5.0, 1_000L), 1_000L))
        assertTrue(filter.accept(fix(33.3, 0.0, 5.0, 2_000L), 2_000L))
        assertTrue(filter.accept(fix(66.6, 0.0, 5.0, 3_000L), 3_000L))
    }

    @Test
    fun `single multipath spike jumping 180m in 1s is rejected`() {
        val filter = GnssOutlierFilter()
        assertTrue(filter.accept(fix(0.0, 0.0, 5.0, 1_000L), 1_000L))
        assertFalse(filter.accept(fix(0.0, 180.0, 8.0, 2_000L), 2_000L))
        // Next normal fix continues cleanly
        assertTrue(filter.accept(fix(33.0, 0.0, 5.0, 3_000L), 3_000L))
    }

    @Test
    fun `low accuracy canyon fix shortly after clean fix is rejected`() {
        val filter = GnssOutlierFilter()
        assertTrue(filter.accept(fix(0.0, 0.0, 5.0, 1_000L), 1_000L))
        assertFalse(filter.accept(fix(25.0, 20.0, 85.0, 2_000L), 2_000L))
    }

    @Test
    fun `two consecutive fixes at new location recover automatically`() {
        val filter = GnssOutlierFilter()
        assertTrue(filter.accept(fix(0.0, 0.0, 5.0, 1_000L), 1_000L))
        assertFalse(filter.accept(fix(500.0, 0.0, 10.0, 2_000L), 2_000L))
        // Second consistent fix near the new position confirms real jump / sleep wake
        assertTrue(filter.accept(fix(510.0, 0.0, 10.0, 3_000L), 3_000L))
    }
}
