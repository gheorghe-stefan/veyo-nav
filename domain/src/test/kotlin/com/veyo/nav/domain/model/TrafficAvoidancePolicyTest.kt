package com.veyo.nav.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TrafficAvoidancePolicyTest {

    private val policy = TrafficAvoidancePolicy()

    @Test
    fun `city jams trigger sooner than highway jams`() {
        val fourMinJam = TrafficIncident(
            id = "jam-4m",
            location = GeoPoint(47.38, 9.52),
            lengthMeters = 600.0,
            delaySeconds = 240L,
            severity = TrafficSeverity.SEVERE,
            description = "Slow queue",
        )
        assertTrue(policy.isActionableJam(fourMinJam, isHighway = false))
        assertFalse(policy.isActionableJam(fourMinJam, isHighway = true))
    }

    @Test
    fun `long red severe jam with zero reported delay estimates conservative crawl delay`() {
        val zeroDelayRed = TrafficIncident(
            id = "jam-zero",
            location = GeoPoint(47.00, 9.55),
            lengthMeters = 1_500.0,
            delaySeconds = 0L,
            severity = TrafficSeverity.SEVERE,
            description = "Standstill traffic on A13",
        )
        assertTrue(policy.effectiveDelaySeconds(zeroDelayRed) >= 400L)
        assertTrue(policy.isActionableJam(zeroDelayRed, isHighway = true))
    }

    @Test
    fun `evaluateDetour applies different time saved thresholds for city vs highway`() {
        // Current remaining 600s + 240s * 1.25 = 900s; detour 780s -> saves 120s (2 min)
        val cityDecision = policy.evaluateDetour(600L, 240L, 780L, isHighway = false)
        assertTrue(cityDecision.shouldDetour)
        assertEquals(120L, cityDecision.estimatedSavedSeconds)

        val highwayDecision = policy.evaluateDetour(600L, 240L, 780L, isHighway = true)
        assertFalse(highwayDecision.shouldDetour)
    }
}
