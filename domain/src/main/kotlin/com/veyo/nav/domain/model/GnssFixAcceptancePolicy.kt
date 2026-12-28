package com.veyo.nav.domain.model

/**
 * Pure gate deciding whether an Android location update represents a real GNSS satellite fix
 * or a synthetic fused/cell/IMU estimate emitted while inside a tunnel.
 */
object GnssFixAcceptancePolicy {
    const val GPS_STALE_THRESHOLD_MS = 2_500L

    fun shouldAcceptAsGnss(
        isGpsProvider: Boolean,
        usedSatellites: Int,
        lastRealGpsFixMs: Long,
        nowMs: Long,
    ): Boolean {
        if (usedSatellites == 0) return false
        if (isGpsProvider) return true
        if (lastRealGpsFixMs > 0L && (nowMs - lastRealGpsFixMs) > GPS_STALE_THRESHOLD_MS) {
            return false
        }
        return true
    }
}
