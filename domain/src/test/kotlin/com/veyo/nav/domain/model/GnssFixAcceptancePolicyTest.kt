package com.veyo.nav.domain.model

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GnssFixAcceptancePolicyTest {

    @Test
    fun `gps provider fix with satellites is accepted`() {
        assertTrue(
            GnssFixAcceptancePolicy.shouldAcceptAsGnss(
                isGpsProvider = true,
                usedSatellites = 8,
                lastRealGpsFixMs = 1_000L,
                nowMs = 2_000L,
            ),
        )
    }

    @Test
    fun `gps provider fix with zero satellites is rejected`() {
        assertFalse(
            GnssFixAcceptancePolicy.shouldAcceptAsGnss(
                isGpsProvider = true,
                usedSatellites = 0,
                lastRealGpsFixMs = 1_000L,
                nowMs = 2_000L,
            ),
        )
    }

    @Test
    fun `fused provider fix with zero satellites inside tunnel is rejected`() {
        assertFalse(
            GnssFixAcceptancePolicy.shouldAcceptAsGnss(
                isGpsProvider = false,
                usedSatellites = 0,
                lastRealGpsFixMs = 1_000L,
                nowMs = 1_500L,
            ),
        )
    }

    @Test
    fun `fused provider fix when gps provider is silent over 2500ms is rejected`() {
        assertFalse(
            GnssFixAcceptancePolicy.shouldAcceptAsGnss(
                isGpsProvider = false,
                usedSatellites = 5,
                lastRealGpsFixMs = 1_000L,
                nowMs = 4_000L,
            ),
        )
    }

    @Test
    fun `fused provider fix when gps provider is fresh is accepted`() {
        assertTrue(
            GnssFixAcceptancePolicy.shouldAcceptAsGnss(
                isGpsProvider = false,
                usedSatellites = 6,
                lastRealGpsFixMs = 1_000L,
                nowMs = 1_900L,
            ),
        )
    }

    @Test
    fun `initial startup fused fix before any gps lock is accepted`() {
        assertTrue(
            GnssFixAcceptancePolicy.shouldAcceptAsGnss(
                isGpsProvider = false,
                usedSatellites = -1,
                lastRealGpsFixMs = 0L,
                nowMs = 10_000L,
            ),
        )
    }
}
