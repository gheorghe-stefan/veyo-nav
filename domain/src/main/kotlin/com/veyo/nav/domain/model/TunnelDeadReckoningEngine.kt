package com.veyo.nav.domain.model

import kotlin.math.exp

/**
 * Output of a single dead-reckoning kinematic integration step.
 */
data class DeadReckoningStepResult(
    val nextDistanceMeters: Double,
    val nextSpeedMps: Double,
    val confidence: Double,
)

/**
 * Pluggable kinematics solver (pure Kotlin default; backed by C++17 JNI in `:native-core` on Android).
 */
fun interface DeadReckoningKinematics {
    fun advance(
        currentDistanceMeters: Double,
        speedMps: Double,
        accelMps2: Double,
        deltaSeconds: Double,
        elapsedOutageSeconds: Double,
        totalRouteLengthMeters: Double,
    ): DeadReckoningStepResult
}

object DefaultDeadReckoningKinematics : DeadReckoningKinematics {
    private const val CONFIDENCE_TAU_SECONDS = 45.0

    override fun advance(
        currentDistanceMeters: Double,
        speedMps: Double,
        accelMps2: Double,
        deltaSeconds: Double,
        elapsedOutageSeconds: Double,
        totalRouteLengthMeters: Double,
    ): DeadReckoningStepResult {
        val clampedSpeed = (speedMps + accelMps2 * deltaSeconds).coerceIn(0.0, 55.0)
        val avgSpeed = (speedMps + clampedSpeed) * 0.5
        val nextDistance = (currentDistanceMeters + avgSpeed * deltaSeconds)
            .coerceIn(0.0, totalRouteLengthMeters)
        val confidence = exp(-elapsedOutageSeconds.coerceAtLeast(0.0) / CONFIDENCE_TAU_SECONDS)
            .coerceIn(0.0, 1.0)
        return DeadReckoningStepResult(
            nextDistanceMeters = nextDistance,
            nextSpeedMps = clampedSpeed,
            confidence = confidence,
        )
    }
}

data class DeadReckoningState(
    val routeDistanceMeters: Double,
    val speedMps: Double,
    val elapsedOutageSeconds: Double,
    val confidence: Double,
    val location: GeoPoint,
    val bearingDegrees: Double,
    val source: PositionSource,
)

/**
 * Map-matched dead-reckoning engine for tunnels and narrow Alpine valleys where GNSS drops out.
 */
class TunnelDeadReckoningEngine(
    private val kinematics: DeadReckoningKinematics = DefaultDeadReckoningKinematics,
    private val minConfidenceBeforeLost: Double = 0.15,
    private val maxOutageSeconds: Double = 180.0,
) {
    private var state: DeadReckoningState? = null

    fun onGnssFix(route: Route, position: FusedPosition): DeadReckoningState {
        val proj = RouteGeometry.projectOntoRoute(route, position.location)
        val next = DeadReckoningState(
            routeDistanceMeters = proj.alongTrackMeters,
            speedMps = position.speedMps,
            elapsedOutageSeconds = 0.0,
            confidence = position.confidence.coerceIn(0.0, 1.0),
            location = position.location,
            bearingDegrees = position.bearingDegrees,
            source = PositionSource.GNSS,
        )
        state = next
        return next
    }

    fun onTunnelTick(
        route: Route,
        deltaSeconds: Double,
        imuAccelMps2: Double = 0.0,
        nowEpochMs: Long,
    ): FusedPosition? {
        val current = state ?: return null
        val totalLen = RouteGeometry.polylineLengthMeters(route.geometry)
        val nextOutage = current.elapsedOutageSeconds + deltaSeconds.coerceAtLeast(0.0)
        val step = kinematics.advance(
            currentDistanceMeters = current.routeDistanceMeters,
            speedMps = current.speedMps,
            accelMps2 = imuAccelMps2,
            deltaSeconds = deltaSeconds.coerceAtLeast(0.0),
            elapsedOutageSeconds = nextOutage,
            totalRouteLengthMeters = totalLen,
        )
        val sampled = RouteGeometry.sampleAlongRoute(route, step.nextDistanceMeters)
        val source = if (nextOutage > maxOutageSeconds || step.confidence < minConfidenceBeforeLost) {
            PositionSource.LOST
        } else {
            PositionSource.DEAD_RECKONING
        }
        val updated = DeadReckoningState(
            routeDistanceMeters = step.nextDistanceMeters,
            speedMps = step.nextSpeedMps,
            elapsedOutageSeconds = nextOutage,
            confidence = step.confidence,
            location = sampled.location,
            bearingDegrees = sampled.bearingDegrees,
            source = source,
        )
        state = updated
        return FusedPosition(
            location = updated.location,
            speedMps = updated.speedMps,
            bearingDegrees = updated.bearingDegrees,
            accuracyMeters = (5.0 + nextOutage * 1.5).coerceAtMost(250.0),
            confidence = updated.confidence,
            source = updated.source,
            timestampEpochMs = nowEpochMs,
        )
    }

    fun reset() {
        state = null
    }
}
