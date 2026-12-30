package com.veyo.nav.domain.model

/**
 * Pure deterministic stepper for Fake GPS / Demo Drive playback along a [Route].
 * Advances along the route geometry at the active segment's `speedLimitKmh` (or a fallback speed)
 * scaled by [speedMultiplier].
 */
data class RoutePlaybackState(
    val route: Route,
    val distanceMeters: Double = 0.0,
    val speedKmh: Double = 0.0,
    val speedLimitKmh: Int? = null,
    val location: GeoPoint = route.geometry.first(),
    val bearingDegrees: Double = 0.0,
    val isFinished: Boolean = false,
)

class RoutePlaybackStepper(
    private val defaultSpeedKmh: Double = 50.0,
) {
    init {
        require(defaultSpeedKmh.isFinite() && defaultSpeedKmh > 0.0) {
            "defaultSpeedKmh must be positive, was $defaultSpeedKmh"
        }
    }

    fun initialState(route: Route, startDistanceMeters: Double = 0.0): RoutePlaybackState {
        val total = RouteGeometry.polylineLengthMeters(route.geometry)
        val clamped = startDistanceMeters.coerceIn(0.0, total)
        val sampled = RouteGeometry.sampleAlongRoute(route, clamped)
        val limit = resolveSpeedLimit(route, clamped, sampled.activeStep)
        val driveSpeedKmh = limit?.toDouble() ?: sampled.activeStep?.speedLimitKmh?.toDouble() ?: defaultSpeedKmh
        val isFinished = total > 0.0 && clamped >= total
        return RoutePlaybackState(
            route = route,
            distanceMeters = clamped,
            speedKmh = if (isFinished) 0.0 else driveSpeedKmh,
            speedLimitKmh = limit,
            location = sampled.location,
            bearingDegrees = sampled.bearingDegrees,
            isFinished = isFinished,
        )
    }

    fun advance(
        state: RoutePlaybackState,
        deltaSeconds: Double,
        speedMultiplier: Double = 1.0,
    ): RoutePlaybackState {
        require(deltaSeconds.isFinite() && deltaSeconds >= 0.0) {
            "deltaSeconds must be >= 0, was $deltaSeconds"
        }
        require(speedMultiplier.isFinite() && speedMultiplier > 0.0) {
            "speedMultiplier must be > 0, was $speedMultiplier"
        }

        if (state.isFinished) return state

        val total = RouteGeometry.polylineLengthMeters(state.route.geometry)
        val currentStep = RouteGeometry.activeStepAt(state.route, state.distanceMeters)
        val currentLimit = resolveSpeedLimit(state.route, state.distanceMeters, currentStep)
        val segmentSpeedKmh = currentLimit?.toDouble()
            ?: currentStep?.speedLimitKmh?.toDouble()
            ?: defaultSpeedKmh
        val stepMeters = (segmentSpeedKmh / 3.6) * deltaSeconds * speedMultiplier
        val nextDistance = (state.distanceMeters + stepMeters).coerceAtMost(total)
        val finished = nextDistance >= total
        val sampled = RouteGeometry.sampleAlongRoute(state.route, nextDistance)
        val nextLimit = resolveSpeedLimit(state.route, nextDistance, sampled.activeStep)
        val nextDriveSpeedKmh = nextLimit?.toDouble()
            ?: sampled.activeStep?.speedLimitKmh?.toDouble()
            ?: defaultSpeedKmh

        return state.copy(
            distanceMeters = nextDistance,
            speedKmh = if (finished) 0.0 else nextDriveSpeedKmh,
            speedLimitKmh = nextLimit,
            location = sampled.location,
            bearingDegrees = sampled.bearingDegrees,
            isFinished = finished,
        )
    }

    private fun resolveSpeedLimit(
        route: Route,
        distanceMeters: Double,
        fallbackStep: RouteStep?,
    ): Int? = if (route.speedLimits.isNotEmpty()) {
        route.speedLimitAt(distanceMeters)
    } else {
        fallbackStep?.speedLimitKmh
    }
}
