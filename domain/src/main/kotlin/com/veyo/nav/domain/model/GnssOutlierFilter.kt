package com.veyo.nav.domain.model

/**
 * Innovation gate / multipath spike filter for live GNSS fixes.
 *
 * Rejects single-fix teleport spikes (cliff/building reflections) and very low accuracy
 * urban-canyon fixes while guaranteeing automatic recovery if two consecutive fixes agree
 * at the new location (e.g. waking from sleep or driving out of a long outage).
 */
class GnssOutlierFilter(
    val maxAcceptableAccuracyMeters: Double = 65.0,
    val maxPlausibleSpeedMps: Double = 70.0, // ~252 km/h
    val minSpikeJumpMeters: Double = 60.0,
    val maxRecentWindowMs: Long = 10_000L,
    val recoveryConsistencyMeters: Double = 45.0,
) {
    private var lastAcceptedLocation: GeoPoint? = null
    private var lastAcceptedEpochMs: Long = 0L
    private var pendingOutlierLocation: GeoPoint? = null
    private var pendingOutlierEpochMs: Long = 0L

    fun accept(position: FusedPosition, nowEpochMs: Long): Boolean {
        val last = lastAcceptedLocation
        if (last == null || (nowEpochMs - lastAcceptedEpochMs) > maxRecentWindowMs) {
            lastAcceptedLocation = position.location
            lastAcceptedEpochMs = nowEpochMs
            pendingOutlierLocation = null
            pendingOutlierEpochMs = 0L
            return true
        }

        val dtSec = ((nowEpochMs - lastAcceptedEpochMs) / 1000.0).coerceAtLeast(0.1)
        val distMeters = RouteGeometry.distanceMeters(last, position.location)
        val impliedSpeedMps = distMeters / dtSec

        val poorAccuracy = position.accuracyMeters > maxAcceptableAccuracyMeters
        val teleportSpike = distMeters > minSpikeJumpMeters && impliedSpeedMps > maxPlausibleSpeedMps

        if (!poorAccuracy && !teleportSpike) {
            lastAcceptedLocation = position.location
            lastAcceptedEpochMs = nowEpochMs
            pendingOutlierLocation = null
            pendingOutlierEpochMs = 0L
            return true
        }

        // Recovery: two consecutive consistent fixes at the new location override the gate
        val pending = pendingOutlierLocation
        if (pending != null &&
            (nowEpochMs - pendingOutlierEpochMs) <= maxRecentWindowMs &&
            RouteGeometry.distanceMeters(pending, position.location) <= recoveryConsistencyMeters
        ) {
            lastAcceptedLocation = position.location
            lastAcceptedEpochMs = nowEpochMs
            pendingOutlierLocation = null
            pendingOutlierEpochMs = 0L
            return true
        }

        pendingOutlierLocation = position.location
        pendingOutlierEpochMs = nowEpochMs
        return false
    }

    fun reset() {
        lastAcceptedLocation = null
        lastAcceptedEpochMs = 0L
        pendingOutlierLocation = null
        pendingOutlierEpochMs = 0L
    }
}
