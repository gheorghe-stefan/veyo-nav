package com.veyo.nav.domain.model

import kotlin.math.abs

data class SmoothedMotionOutput(
    val location: GeoPoint,
    val bearingDegrees: Double,
    val alongTrackMeters: Double,
    val isSnappedToRoute: Boolean,
    val hasArrived: Boolean,
    val isPassingDestination: Boolean = false,
)

/**
 * Pure Kotlin route-snapping, stop-aware arrival detection, and ~30 fps kinematic motion smoother
 * between discrete (e.g. 1 Hz) GNSS updates.
 */
class RouteMotionSmoother(
    val snapThresholdMeters: Double = 40.0,
    val arrivalThresholdMeters: Double = 40.0,
    val arrivalSlowZoneMeters: Double = 55.0,
    val arrivalMaxSpeedKmh: Double = 20.0,
) {
    private var activeRouteId: String? = null
    private var isSnapped: Boolean = false
    private var enteredArrivalZone: Boolean = false
    private var displayedAlongTrackM: Double = 0.0
    private var gpsSpeedMps: Double = 0.0
    private var blendedSpeedMps: Double = 0.0
    private var lastTickEpochMs: Long = 0L
    private var lastGnssEpochMs: Long = 0L
    private var lastBearingDeg: Double? = null

    fun reset() {
        activeRouteId = null
        isSnapped = false
        enteredArrivalZone = false
        displayedAlongTrackM = 0.0
        gpsSpeedMps = 0.0
        blendedSpeedMps = 0.0
        lastTickEpochMs = 0L
        lastGnssEpochMs = 0L
        lastBearingDeg = null
    }

    fun onGnssFix(
        route: Route,
        position: FusedPosition,
        destination: GeoPoint?,
        nowEpochMs: Long,
    ): SmoothedMotionOutput {
        val proj = RouteGeometry.projectOntoRoute(route, position.location)
        val destPt = destination ?: route.geometry.lastOrNull() ?: position.location
        val directDistToDest = RouteGeometry.distanceMeters(position.location, destPt)
        val remainingOnRoute = (route.totalDistanceMeters - proj.alongTrackMeters).coerceAtLeast(0.0)

        if (route.id != activeRouteId) {
            reset()
            activeRouteId = route.id
        }

        val speedKmh = position.speedMps.coerceAtLeast(0.0) * 3.6
        val inCoreZone = directDistToDest <= arrivalThresholdMeters ||
            (remainingOnRoute <= arrivalThresholdMeters && directDistToDest <= arrivalSlowZoneMeters)
        if (inCoreZone) {
            enteredArrivalZone = true
        } else if (directDistToDest > arrivalSlowZoneMeters) {
            enteredArrivalZone = false
        }
        val hasArrived = enteredArrivalZone &&
            directDistToDest <= arrivalSlowZoneMeters &&
            speedKmh < arrivalMaxSpeedKmh
        val isPassing = enteredArrivalZone && speedKmh >= arrivalMaxSpeedKmh

        lastGnssEpochMs = nowEpochMs
        lastTickEpochMs = nowEpochMs
        gpsSpeedMps = position.speedMps.coerceAtLeast(0.0)

        return if (proj.crossTrackMeters <= snapThresholdMeters) {
            if (isSnapped && abs(proj.alongTrackMeters - displayedAlongTrackM) <= 35.0) {
                val errM = proj.alongTrackMeters - displayedAlongTrackM
                blendedSpeedMps = if (gpsSpeedMps < 0.8 && abs(errM) < 4.0) {
                    0.0
                } else {
                    (gpsSpeedMps + errM / 0.8)
                        .coerceIn(0.0, (gpsSpeedMps * 1.55).coerceAtLeast(gpsSpeedMps + 4.0))
                }
            } else {
                displayedAlongTrackM = proj.alongTrackMeters
                blendedSpeedMps = gpsSpeedMps
            }
            isSnapped = true

            val sample = RouteGeometry.sampleAlongRoute(route, displayedAlongTrackM)
            val bearing = if (gpsSpeedMps >= 0.8 || lastBearingDeg == null) {
                sample.bearingDegrees
            } else {
                lastBearingDeg!!
            }
            lastBearingDeg = bearing

            SmoothedMotionOutput(
                location = sample.location,
                bearingDegrees = bearing,
                alongTrackMeters = displayedAlongTrackM,
                isSnappedToRoute = true,
                hasArrived = hasArrived,
                isPassingDestination = isPassing,
            )
        } else {
            isSnapped = false
            displayedAlongTrackM = proj.alongTrackMeters
            blendedSpeedMps = gpsSpeedMps

            val bearing = if (gpsSpeedMps >= 1.4) {
                position.bearingDegrees
            } else {
                lastBearingDeg ?: position.bearingDegrees
            }
            lastBearingDeg = bearing

            SmoothedMotionOutput(
                location = position.location,
                bearingDegrees = bearing,
                alongTrackMeters = proj.alongTrackMeters,
                isSnappedToRoute = false,
                hasArrived = hasArrived,
                isPassingDestination = isPassing,
            )
        }
    }

    fun tick(route: Route, nowEpochMs: Long): SmoothedMotionOutput? {
        if (!isSnapped || route.id != activeRouteId || lastGnssEpochMs == 0L) return null
        if ((nowEpochMs - lastGnssEpochMs) > 3_000L) return null

        val dt = ((nowEpochMs - lastTickEpochMs) / 1000.0).coerceIn(0.0, 0.25)
        if (dt < 0.005) return null
        lastTickEpochMs = nowEpochMs
        if (blendedSpeedMps < 0.2) return null

        displayedAlongTrackM = (displayedAlongTrackM + blendedSpeedMps * dt)
            .coerceIn(0.0, route.totalDistanceMeters)
        blendedSpeedMps += (gpsSpeedMps - blendedSpeedMps) * (dt * 1.5).coerceAtMost(1.0)

        val sample = RouteGeometry.sampleAlongRoute(route, displayedAlongTrackM)
        lastBearingDeg = sample.bearingDegrees
        return SmoothedMotionOutput(
            location = sample.location,
            bearingDegrees = sample.bearingDegrees,
            alongTrackMeters = displayedAlongTrackM,
            isSnappedToRoute = true,
            hasArrived = false,
        )
    }
}
