package com.veyo.nav.domain.model

enum class VehicleMotionCue {
    NORMAL,
    BRAKING,
    STOPPED,
}

/**
 * Orientation-independent IMU vibration & yaw classifier used during tunnel dead reckoning
 * to detect when the vehicle is stopped in a tunnel traffic jam vs. rolling smoothly.
 */
class ImuTunnelMotionClassifier(
    val stopRmsThresholdMps2: Double = 0.22,
    val stopYawThresholdDegPerSec: Double = 1.5,
    val stopHoldDurationMs: Long = 2_000L,
    val resumeRmsThresholdMps2: Double = 0.45,
    val resumeHoldDurationMs: Long = 800L,
) {
    private var currentCue: VehicleMotionCue = VehicleMotionCue.NORMAL
    private var lowMotionSinceMs: Long? = null
    private var highMotionSinceMs: Long? = null

    fun update(
        linearAccelRmsMps2: Double,
        yawRateDegPerSec: Double,
        nowEpochMs: Long,
    ): VehicleMotionCue {
        val isQuiet = linearAccelRmsMps2 <= stopRmsThresholdMps2 &&
            kotlin.math.abs(yawRateDegPerSec) <= stopYawThresholdDegPerSec
        val isRolling = linearAccelRmsMps2 >= resumeRmsThresholdMps2 ||
            kotlin.math.abs(yawRateDegPerSec) >= stopYawThresholdDegPerSec * 2.0

        when (currentCue) {
            VehicleMotionCue.NORMAL, VehicleMotionCue.BRAKING -> {
                highMotionSinceMs = null
                if (isQuiet) {
                    val since = lowMotionSinceMs ?: nowEpochMs.also { lowMotionSinceMs = it }
                    if ((nowEpochMs - since) >= stopHoldDurationMs) {
                        currentCue = VehicleMotionCue.STOPPED
                        lowMotionSinceMs = null
                    }
                } else {
                    lowMotionSinceMs = null
                }
            }
            VehicleMotionCue.STOPPED -> {
                lowMotionSinceMs = null
                if (isRolling) {
                    val since = highMotionSinceMs ?: nowEpochMs.also { highMotionSinceMs = it }
                    if ((nowEpochMs - since) >= resumeHoldDurationMs) {
                        currentCue = VehicleMotionCue.NORMAL
                        highMotionSinceMs = null
                    }
                } else {
                    highMotionSinceMs = null
                }
            }
        }
        return currentCue
    }

    fun reset() {
        currentCue = VehicleMotionCue.NORMAL
        lowMotionSinceMs = null
        highMotionSinceMs = null
    }
}
