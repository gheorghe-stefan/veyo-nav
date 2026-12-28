package com.veyo.nav.domain.model

/**
 * Circular bearing smoother with low-speed hold and optional gyroscopic yaw integration.
 * Prevents the map and arrow from spinning randomly on noisy GNSS headings when stopped
 * at traffic lights or crawling in parking lots.
 */
class BearingStabilizer(
    val minGnssBearingSpeedMps: Double = 1.4,
    val gnssBlendAlpha: Double = 0.35,
) {
    private var stabilizedDegrees: Double? = null

    fun updateFromGnss(gnssBearingDegrees: Double, speedMps: Double): Double {
        val normalized = normalize360(gnssBearingDegrees)
        val current = stabilizedDegrees
        if (speedMps < minGnssBearingSpeedMps && current != null) {
            return current
        }
        val next = if (current == null) {
            normalized
        } else {
            val delta = shortestSignedDelta(current, normalized)
            normalize360(current + delta * gnssBlendAlpha.coerceIn(0.0, 1.0))
        }
        stabilizedDegrees = next
        return next
    }

    fun updateFromGyro(
        yawRateDegPerSec: Double,
        dtSeconds: Double,
        speedMps: Double,
    ): Double? {
        val current = stabilizedDegrees ?: return null
        if (speedMps >= minGnssBearingSpeedMps) return current
        val dt = dtSeconds.coerceIn(0.0, 0.5)
        val next = normalize360(current + yawRateDegPerSec * dt)
        stabilizedDegrees = next
        return next
    }

    fun currentBearing(): Double? = stabilizedDegrees

    fun reset() {
        stabilizedDegrees = null
    }

    private fun normalize360(deg: Double): Double = ((deg % 360.0) + 360.0) % 360.0

    private fun shortestSignedDelta(from: Double, to: Double): Double =
        (((to - from) + 540.0) % 360.0) - 180.0
}
