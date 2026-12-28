package com.veyo.nav.domain.model

import kotlin.math.abs

data class SmoothedMotionOutput(
    val location: GeoPoint,
    val bearingDegrees: Double,
    val alongTrackMeters: Double,
    val isSnappedToRoute: Boolean,
    val hasArrived: Boolean,
    val isPassingDestination: Boolean = false,
    val positionSource: PositionSource = PositionSource.GNSS,
)

/**
 * Pure Kotlin windowed route-snapping, latency compensation, stop-aware arrival detection,
 * IMU-aware smooth tunnel dead reckoning, and ~30-60 fps kinematic motion smoother.
 */
class RouteMotionSmoother(
    val snapThresholdMeters: Double = 40.0,
    val arrivalThresholdMeters: Double = 40.0,
    val arrivalSlowZoneMeters: Double = 55.0,
    val arrivalMaxSpeedKmh: Double = 20.0,
    val pipelineLatencySeconds: Double = 0.0,
) {
    private val bearingStabilizer = BearingStabilizer()
    private var activeRouteId: String? = null
    private var isSnapped: Boolean = false
    private var wasDeadReckoning: Boolean = false
    private var enteredArrivalZone: Boolean = false
    private var displayedAlongTrackM: Double = 0.0
    private var gpsSpeedMps: Double = 0.0
    private var blendedSpeedMps: Double = 0.0
    private var drSpeedMps: Double = 0.0
    private var lastTickEpochMs: Long = 0L
    private var lastGnssEpochMs: Long = 0L
    private var lastBearingDeg: Double? = null

    fun reset() {
        bearingStabilizer.reset()
        activeRouteId = null
        isSnapped = false
        wasDeadReckoning = false
        enteredArrivalZone = false
        displayedAlongTrackM = 0.0
        gpsSpeedMps = 0.0
        blendedSpeedMps = 0.0
        drSpeedMps = 0.0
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
        if (route.id != activeRouteId) {
            reset()
            activeRouteId = route.id
        }

        val speedMps = position.speedMps.coerceAtLeast(0.0)
        val dtFixSec = if (lastGnssEpochMs > 0L) {
            ((nowEpochMs - lastGnssEpochMs) / 1000.0).coerceIn(0.0, 120.0)
        } else {
            0.0
        }
        val proj = if (isSnapped || wasDeadReckoning) {
            val forwardWindow = (speedMps * dtFixSec + 200.0).coerceIn(200.0, 2_500.0)
            RouteGeometry.projectOntoRouteWindowed(
                route = route,
                point = position.location,
                hintAlongTrackMeters = displayedAlongTrackM,
                vehicleBearingDegrees = if (speedMps >= 1.5) position.bearingDegrees else lastBearingDeg,
                searchBackwardMeters = 40.0,
                searchForwardMeters = forwardWindow,
            )
        } else {
            RouteGeometry.projectOntoRoute(route, position.location)
        }

        val destPt = destination ?: route.geometry.lastOrNull() ?: position.location
        val directDistToDest = RouteGeometry.distanceMeters(position.location, destPt)
        val remainingOnRoute = (route.totalDistanceMeters - proj.alongTrackMeters).coerceAtLeast(0.0)

        val speedKmh = speedMps * 3.6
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
        gpsSpeedMps = speedMps
        drSpeedMps = speedMps

        return if (proj.crossTrackMeters <= snapThresholdMeters) {
            val fixAgeSec = ((nowEpochMs - position.timestampEpochMs) / 1000.0).coerceIn(0.0, 0.75)
            val latencyLeadM = if (speedMps >= 3.0 && pipelineLatencySeconds > 0.0) {
                speedMps * (fixAgeSec + pipelineLatencySeconds).coerceAtMost(0.90)
            } else {
                0.0
            }
            val targetAlongTrackM = (proj.alongTrackMeters + latencyLeadM)
                .coerceAtMost(route.totalDistanceMeters)

            val maxBlendGap = if (wasDeadReckoning) 250.0 else 35.0
            if (isSnapped && abs(targetAlongTrackM - displayedAlongTrackM) <= maxBlendGap) {
                val errM = targetAlongTrackM - displayedAlongTrackM
                val catchupDivisor = if (wasDeadReckoning) 1.5 else 0.8
                blendedSpeedMps = if (gpsSpeedMps < 0.8 && abs(errM) < 4.0) {
                    0.0
                } else {
                    (gpsSpeedMps + errM / catchupDivisor)
                        .coerceIn(0.0, (gpsSpeedMps * 1.55).coerceAtLeast(gpsSpeedMps + 4.0))
                }
            } else {
                displayedAlongTrackM = targetAlongTrackM
                blendedSpeedMps = gpsSpeedMps
            }
            wasDeadReckoning = false
            isSnapped = true

            val sample = RouteGeometry.sampleAlongRoute(route, displayedAlongTrackM)
            val bearing = if (gpsSpeedMps >= 0.8 || lastBearingDeg == null) {
                bearingStabilizer.updateFromGnss(sample.bearingDegrees, gpsSpeedMps.coerceAtLeast(1.5))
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
                positionSource = PositionSource.GNSS,
            )
        } else {
            wasDeadReckoning = false
            isSnapped = false
            displayedAlongTrackM = proj.alongTrackMeters
            blendedSpeedMps = gpsSpeedMps

            val bearing = bearingStabilizer.updateFromGnss(position.bearingDegrees, gpsSpeedMps)
            lastBearingDeg = bearing

            SmoothedMotionOutput(
                location = position.location,
                bearingDegrees = bearing,
                alongTrackMeters = proj.alongTrackMeters,
                isSnappedToRoute = false,
                hasArrived = hasArrived,
                isPassingDestination = isPassing,
                positionSource = PositionSource.GNSS,
            )
        }
    }

    fun tick(
        route: Route,
        nowEpochMs: Long,
        imuCue: VehicleMotionCue = VehicleMotionCue.NORMAL,
    ): SmoothedMotionOutput? {
        if (!isSnapped || route.id != activeRouteId || lastGnssEpochMs == 0L) return null

        val dt = ((nowEpochMs - lastTickEpochMs) / 1000.0).coerceIn(0.0, 0.25)
        if (dt < 0.005) return null
        lastTickEpochMs = nowEpochMs

        val ageMs = (nowEpochMs - lastGnssEpochMs).coerceAtLeast(0L)
        val inTunnel = route.dynamicCorridorItems.any { item ->
            item.type == CorridorItemType.TUNNEL &&
                item.lengthMeters > 0.0 &&
                displayedAlongTrackM >= (item.routeDistanceMeters - 180.0) &&
                displayedAlongTrackM <= (item.routeDistanceMeters + item.lengthMeters + 300.0)
        }

        // Case A: Normal GNSS interpolation (< 2.5 s since last fix)
        if (ageMs <= 2_500L) {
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
                positionSource = PositionSource.GNSS,
            )
        }

        // Case B: Smooth IMU-aware Tunnel Dead Reckoning (up to 15 min)
        if (inTunnel && ageMs <= 900_000L) {
            if (!wasDeadReckoning) {
                val tunnelLimitMps = route.speedLimitAt(displayedAlongTrackM)?.let { it / 3.6 }
                val baseSpeedMps = if (gpsSpeedMps >= 3.0) gpsSpeedMps else tunnelLimitMps ?: (60.0 / 3.6)
                drSpeedMps = if (tunnelLimitMps != null) {
                    baseSpeedMps.coerceAtMost(tunnelLimitMps * 1.10)
                } else {
                    baseSpeedMps
                }
                wasDeadReckoning = true
            }
            val tunnelLimitMps = route.speedLimitAt(displayedAlongTrackM)?.let { it / 3.6 }
            val targetTunnelSpeed = run {
                val base = if (gpsSpeedMps >= 3.0) gpsSpeedMps else tunnelLimitMps ?: (60.0 / 3.6)
                if (tunnelLimitMps != null) base.coerceAtMost(tunnelLimitMps * 1.10) else base
            }
            drSpeedMps = when (imuCue) {
                VehicleMotionCue.STOPPED -> (drSpeedMps - 4.0 * dt).coerceAtLeast(0.0)
                VehicleMotionCue.BRAKING -> (drSpeedMps - 3.0 * dt).coerceAtLeast(3.0)
                VehicleMotionCue.NORMAL -> {
                    if (drSpeedMps < targetTunnelSpeed) {
                        (drSpeedMps + 2.5 * dt).coerceAtMost(targetTunnelSpeed)
                    } else {
                        targetTunnelSpeed
                    }
                }
            }
            displayedAlongTrackM = (displayedAlongTrackM + drSpeedMps * dt)
                .coerceIn(0.0, route.totalDistanceMeters)
            val sample = RouteGeometry.sampleAlongRoute(route, displayedAlongTrackM)
            lastBearingDeg = sample.bearingDegrees
            return SmoothedMotionOutput(
                location = sample.location,
                bearingDegrees = sample.bearingDegrees,
                alongTrackMeters = displayedAlongTrackM,
                isSnappedToRoute = true,
                hasArrived = false,
                positionSource = PositionSource.DEAD_RECKONING,
            )
        }

        // Case C: Brief open-sky GPS dropout (coast gently up to 12 s)
        if (!inTunnel && ageMs <= 12_000L) {
            wasDeadReckoning = true
            blendedSpeedMps = (blendedSpeedMps * (1.0 - dt * 0.25).coerceAtLeast(0.0)).coerceAtLeast(0.0)
            displayedAlongTrackM = (displayedAlongTrackM + blendedSpeedMps * dt)
                .coerceIn(0.0, route.totalDistanceMeters)
            val sample = RouteGeometry.sampleAlongRoute(route, displayedAlongTrackM)
            lastBearingDeg = sample.bearingDegrees
            return SmoothedMotionOutput(
                location = sample.location,
                bearingDegrees = sample.bearingDegrees,
                alongTrackMeters = displayedAlongTrackM,
                isSnappedToRoute = true,
                hasArrived = false,
                positionSource = PositionSource.DEAD_RECKONING,
            )
        }

        // Case D: Prolonged open-sky GPS outage — hold cleanly at last known position with LOST badge
        val sample = RouteGeometry.sampleAlongRoute(route, displayedAlongTrackM)
        return SmoothedMotionOutput(
            location = sample.location,
            bearingDegrees = lastBearingDeg ?: sample.bearingDegrees,
            alongTrackMeters = displayedAlongTrackM,
            isSnappedToRoute = true,
            hasArrived = false,
            positionSource = PositionSource.LOST,
        )
    }
}
