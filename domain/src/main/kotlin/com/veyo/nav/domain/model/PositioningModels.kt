package com.veyo.nav.domain.model

enum class PositionSource {
    GNSS,
    DEAD_RECKONING,
    LOST,
}

/**
 * Fused vehicle position emitted by positioning/sensor-fusion adapters.
 */
data class FusedPosition(
    val location: GeoPoint,
    val speedMps: Double,
    val bearingDegrees: Double,
    val accuracyMeters: Double,
    val confidence: Double,
    val source: PositionSource,
    val timestampEpochMs: Long,
) {
    init {
        require(speedMps.isFinite() && speedMps >= 0.0) { "speedMps must be >= 0, was $speedMps" }
        require(bearingDegrees.isFinite()) { "bearingDegrees must be finite, was $bearingDegrees" }
        require(accuracyMeters.isFinite() && accuracyMeters >= 0.0) {
            "accuracyMeters must be >= 0, was $accuracyMeters"
        }
        require(confidence.isFinite() && confidence in 0.0..1.0) {
            "confidence must be in [0.0, 1.0], was $confidence"
        }
    }
}
