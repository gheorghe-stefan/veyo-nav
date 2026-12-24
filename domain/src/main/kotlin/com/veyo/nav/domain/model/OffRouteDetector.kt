package com.veyo.nav.domain.model

data class OffRouteConfig(
    val deviationThresholdMeters: Double = 50.0,
    val sustainedDurationMs: Long = 3_000L,
    val rerouteCooldownMs: Long = 10_000L,
) {
    init {
        require(deviationThresholdMeters > 0.0) { "deviationThresholdMeters must be > 0" }
        require(sustainedDurationMs >= 0L) { "sustainedDurationMs must be >= 0" }
        require(rerouteCooldownMs >= 0L) { "rerouteCooldownMs must be >= 0" }
    }
}

data class OffRouteStatus(
    val isOffRoute: Boolean,
    val crossTrackMeters: Double,
    val projectedDistanceMeters: Double,
    val shouldReroute: Boolean,
)

/**
 * Pure domain off-route detector. Only triggers a reroute when GNSS reports a sustained
 * cross-track deviation above [OffRouteConfig.deviationThresholdMeters] for at least
 * [OffRouteConfig.sustainedDurationMs]. Suppressed during tunnel [PositionSource.DEAD_RECKONING].
 */
class OffRouteDetector(
    private val config: OffRouteConfig = OffRouteConfig(),
) {
    private var offRouteSinceEpochMs: Long? = null
    private var lastRerouteEpochMs: Long? = null

    fun evaluate(
        route: Route,
        position: FusedPosition,
        nowEpochMs: Long,
    ): OffRouteStatus {
        val projection = RouteGeometry.projectOntoRoute(route, position.location)
        if (position.source != PositionSource.GNSS) {
            offRouteSinceEpochMs = null
            return OffRouteStatus(
                isOffRoute = false,
                crossTrackMeters = projection.crossTrackMeters,
                projectedDistanceMeters = projection.alongTrackMeters,
                shouldReroute = false,
            )
        }

        val deviated = projection.crossTrackMeters > config.deviationThresholdMeters
        if (!deviated) {
            offRouteSinceEpochMs = null
            return OffRouteStatus(
                isOffRoute = false,
                crossTrackMeters = projection.crossTrackMeters,
                projectedDistanceMeters = projection.alongTrackMeters,
                shouldReroute = false,
            )
        }

        val since = offRouteSinceEpochMs ?: nowEpochMs.also { offRouteSinceEpochMs = it }
        val sustained = (nowEpochMs - since) >= config.sustainedDurationMs
        val cooledDown = lastRerouteEpochMs == null ||
            (nowEpochMs - lastRerouteEpochMs!!) >= config.rerouteCooldownMs

        val shouldReroute = sustained && cooledDown
        if (shouldReroute) {
            lastRerouteEpochMs = nowEpochMs
            offRouteSinceEpochMs = null
        }

        return OffRouteStatus(
            isOffRoute = true,
            crossTrackMeters = projection.crossTrackMeters,
            projectedDistanceMeters = projection.alongTrackMeters,
            shouldReroute = shouldReroute,
        )
    }

    fun reset() {
        offRouteSinceEpochMs = null
        lastRerouteEpochMs = null
    }
}
