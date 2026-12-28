package com.veyo.nav.domain.model

import kotlin.math.abs

data class OffRouteConfig(
    val deviationThresholdMeters: Double = 50.0,
    val sustainedDurationMs: Long = 3_000L,
    val rerouteCooldownMs: Long = 10_000L,
    val headingDivergenceDegrees: Double = 45.0,
    val headingFastDeviationMeters: Double = 22.0,
    val headingFastSustainedMs: Long = 1_800L,
    val accuracyDiscountFactor: Double = 0.45,
    val maxAccuracyDiscountMeters: Double = 25.0,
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
 * Pure domain off-route detector with:
 * - Accuracy-discounted cross-track threshold (prevents false reroutes in urban canyons).
 * - Heading-divergence fast-trigger (~2 s when taking a wrong motorway exit / Y-fork).
 * - Tunnel suppression during [PositionSource.DEAD_RECKONING] / [PositionSource.LOST].
 */
class OffRouteDetector(
    private val config: OffRouteConfig = OffRouteConfig(),
) {
    private var offRouteSinceEpochMs: Long? = null
    private var headingDivergeSinceEpochMs: Long? = null
    private var lastCrossTrackMeters: Double? = null
    private var lastRerouteEpochMs: Long? = null

    fun evaluate(
        route: Route,
        position: FusedPosition,
        nowEpochMs: Long,
        hintAlongTrackMeters: Double? = null,
    ): OffRouteStatus {
        val projection = if (hintAlongTrackMeters != null) {
            RouteGeometry.projectOntoRouteWindowed(
                route = route,
                point = position.location,
                hintAlongTrackMeters = hintAlongTrackMeters,
                vehicleBearingDegrees = if (position.speedMps >= 1.5) position.bearingDegrees else null,
            )
        } else {
            RouteGeometry.projectOntoRoute(route, position.location)
        }

        if (position.source != PositionSource.GNSS) {
            offRouteSinceEpochMs = null
            headingDivergeSinceEpochMs = null
            lastCrossTrackMeters = null
            return OffRouteStatus(
                isOffRoute = false,
                crossTrackMeters = projection.crossTrackMeters,
                projectedDistanceMeters = projection.alongTrackMeters,
                shouldReroute = false,
            )
        }

        val discount = (position.accuracyMeters * config.accuracyDiscountFactor)
            .coerceIn(0.0, config.maxAccuracyDiscountMeters)
        val effectiveCrossTrack = (projection.crossTrackMeters - discount).coerceAtLeast(0.0)
        val deviated = effectiveCrossTrack > config.deviationThresholdMeters

        val headingDiff = abs(((position.bearingDegrees - projection.segmentBearingDegrees + 540.0) % 360.0) - 180.0)
        val crossTrackGrowing = lastCrossTrackMeters == null || projection.crossTrackMeters >= lastCrossTrackMeters!! - 2.0
        val headingDiverging = position.speedMps >= 3.0 &&
            headingDiff >= config.headingDivergenceDegrees &&
            effectiveCrossTrack >= config.headingFastDeviationMeters &&
            crossTrackGrowing
        lastCrossTrackMeters = projection.crossTrackMeters

        if (!deviated) {
            offRouteSinceEpochMs = null
        } else if (offRouteSinceEpochMs == null) {
            offRouteSinceEpochMs = nowEpochMs
        }

        if (!headingDiverging) {
            headingDivergeSinceEpochMs = null
        } else if (headingDivergeSinceEpochMs == null) {
            headingDivergeSinceEpochMs = nowEpochMs
        }

        if (!deviated && !headingDiverging) {
            return OffRouteStatus(
                isOffRoute = false,
                crossTrackMeters = projection.crossTrackMeters,
                projectedDistanceMeters = projection.alongTrackMeters,
                shouldReroute = false,
            )
        }

        val sustained = offRouteSinceEpochMs?.let { (nowEpochMs - it) >= config.sustainedDurationMs } == true
        val headingFastSustained = headingDivergeSinceEpochMs?.let {
            (nowEpochMs - it) >= config.headingFastSustainedMs
        } == true
        val cooledDown = lastRerouteEpochMs == null ||
            (nowEpochMs - lastRerouteEpochMs!!) >= config.rerouteCooldownMs

        val shouldReroute = (sustained || headingFastSustained) && cooledDown
        if (shouldReroute) {
            lastRerouteEpochMs = nowEpochMs
            offRouteSinceEpochMs = null
            headingDivergeSinceEpochMs = null
        }

        return OffRouteStatus(
            isOffRoute = deviated || headingDiverging,
            crossTrackMeters = projection.crossTrackMeters,
            projectedDistanceMeters = projection.alongTrackMeters,
            shouldReroute = shouldReroute,
        )
    }

    fun reset() {
        offRouteSinceEpochMs = null
        headingDivergeSinceEpochMs = null
        lastCrossTrackMeters = null
        lastRerouteEpochMs = null
    }
}
