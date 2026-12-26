package com.veyo.nav.domain.model

data class DetourDecision(
    val shouldDetour: Boolean,
    val estimatedSavedSeconds: Long,
)

/**
 * Pure Kotlin tunable traffic-jam avoidance policy differentiating easy city detours from
 * higher-threshold highway exits/re-entries.
 */
data class TrafficAvoidancePolicy(
    val cityMinDelaySeconds: Long = 180L,
    val cityMinSevereLengthMeters: Double = 500.0,
    val cityMinTimeSavedSeconds: Long = 90L,
    val highwayMinDelaySeconds: Long = 360L,
    val highwayMinSevereLengthMeters: Double = 1_200.0,
    val highwayMinTimeSavedSeconds: Long = 180L,
    val severeJamPenaltyFactor: Double = 1.25,
    val fallbackSevereCrawlSpeedMps: Double = 12.0 / 3.6,
) {
    /**
     * Returns reported delay when available, or estimates conservative crawl delay from jam
     * length when TomTom flags a long red `SEVERE` queue with `delaySeconds == 0`.
     */
    fun effectiveDelaySeconds(incident: TrafficIncident): Long {
        if (incident.delaySeconds > 0L) return incident.delaySeconds
        if (incident.severity == TrafficSeverity.SEVERE && incident.lengthMeters > 0.0) {
            return (incident.lengthMeters / fallbackSevereCrawlSpeedMps).toLong().coerceAtLeast(0L)
        }
        return 0L
    }

    fun isActionableJam(incident: TrafficIncident, isHighway: Boolean): Boolean {
        if (incident.severity != TrafficSeverity.SEVERE) return false
        val delay = effectiveDelaySeconds(incident)
        val minDelay = if (isHighway) highwayMinDelaySeconds else cityMinDelaySeconds
        val minLen = if (isHighway) highwayMinSevereLengthMeters else cityMinSevereLengthMeters
        return delay >= minDelay || incident.lengthMeters >= minLen
    }

    fun evaluateDetour(
        remainingRouteSec: Long,
        jamDelaySec: Long,
        detourDurationSec: Long,
        isHighway: Boolean,
    ): DetourDecision {
        val weightedCurrentSec = remainingRouteSec + (jamDelaySec * severeJamPenaltyFactor).toLong()
        val savedSec = weightedCurrentSec - detourDurationSec
        val thresholdSec = if (isHighway) highwayMinTimeSavedSeconds else cityMinTimeSavedSeconds
        return DetourDecision(
            shouldDetour = savedSec >= thresholdSec,
            estimatedSavedSeconds = savedSec.coerceAtLeast(0L),
        )
    }
}
