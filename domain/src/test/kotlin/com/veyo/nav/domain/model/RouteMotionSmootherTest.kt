package com.veyo.nav.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RouteMotionSmootherTest {

    private val straightRoute = Route(
        id = "r1",
        geometry = listOf(
            GeoPoint(47.3860, 9.5180),
            GeoPoint(47.3950, 9.5180), // ~1,000 m due north
        ),
        totalDistanceMeters = 1_000.0,
        estimatedDurationSeconds = 100L,
        steps = emptyList(),
        speedLimits = listOf(
            SpeedLimitSegment(0.0, 400.0, 50),
            SpeedLimitSegment(600.0, 1_000.0, 80),
        ),
    )

    @Test
    fun `snaps to route within 40m and unsnaps when beyond 40m`() {
        val smoother = RouteMotionSmoother(snapThresholdMeters = 40.0, arrivalThresholdMeters = 35.0)

        // ~12m east of route (~0.00016 lon at 47.4°N)
        val nearFix = FusedPosition(
            location = GeoPoint(47.3880, 9.51816),
            bearingDegrees = 0.0,
            speedMps = 10.0,
            accuracyMeters = 5.0,
            source = PositionSource.GNSS,
            confidence = 1.0,
            timestampEpochMs = 1_000L,
        )
        val snapped = smoother.onGnssFix(straightRoute, nearFix, straightRoute.geometry.last(), 1_000L)
        assertTrue(snapped.isSnappedToRoute)
        assertEquals(9.5180, snapped.location.longitude, 1e-6)
        assertFalse(snapped.hasArrived)

        // ~55m east of route (~0.00073 lon at 47.4°N)
        val farFix = nearFix.copy(
            location = GeoPoint(47.3880, 9.51873),
            timestampEpochMs = 2_000L,
        )
        val unsnapped = smoother.onGnssFix(straightRoute, farFix, straightRoute.geometry.last(), 2_000L)
        assertFalse(unsnapped.isSnappedToRoute)
        assertEquals(9.51873, unsnapped.location.longitude, 1e-6)
    }

    @Test
    fun `smoothly interpolates between 1Hz fixes and blends catch-up speed without jumping back`() {
        val smoother = RouteMotionSmoother()
        val fix1 = FusedPosition(
            location = GeoPoint(47.3869, 9.5180), // ~100 m north
            bearingDegrees = 0.0,
            speedMps = 10.0,
            accuracyMeters = 5.0,
            source = PositionSource.GNSS,
            confidence = 1.0,
            timestampEpochMs = 1_000L,
        )
        val out1 = smoother.onGnssFix(straightRoute, fix1, straightRoute.geometry.last(), 1_000L)
        assertTrue(out1.isSnappedToRoute)

        var lastAlong = out1.alongTrackMeters
        for (dtMs in listOf(100L, 200L, 300L, 400L, 500L)) {
            val tickOut = smoother.tick(straightRoute, 1_000L + dtMs)!!
            assertTrue(tickOut.alongTrackMeters >= lastAlong)
            lastAlong = tickOut.alongTrackMeters
        }
        assertTrue(lastAlong > out1.alongTrackMeters + 4.0)

        // Next GPS fix is slightly ahead (10 m ahead of current smoothed point) -> blends without snapping back
        val fix2Pos = RouteGeometry.sampleAlongRoute(straightRoute, lastAlong + 10.0).location
        val fix2 = fix1.copy(location = fix2Pos, timestampEpochMs = 2_000L)
        val out2 = smoother.onGnssFix(straightRoute, fix2, straightRoute.geometry.last(), 2_000L)
        assertTrue(out2.alongTrackMeters >= lastAlong)
        val catchUpTick = smoother.tick(straightRoute, 2_200L)!!
        assertTrue(catchUpTick.alongTrackMeters > out2.alongTrackMeters + 2.0)
    }

    @Test
    fun `detects arrival within 40m when slow below 20 kmh`() {
        val smoother = RouteMotionSmoother(arrivalThresholdMeters = 40.0)
        val nearDest = FusedPosition(
            location = GeoPoint(47.3948, 9.5180), // ~22 m from destination
            bearingDegrees = 0.0,
            speedMps = 3.0, // ~10.8 km/h
            accuracyMeters = 5.0,
            source = PositionSource.GNSS,
            confidence = 1.0,
            timestampEpochMs = 5_000L,
        )
        val out = smoother.onGnssFix(straightRoute, nearDest, straightRoute.geometry.last(), 5_000L)
        assertTrue(out.hasArrived)
        assertFalse(out.isPassingDestination)
    }

    @Test
    fun `passing destination at 30 kmh keeps route active and braking below 20 kmh within 55m completes arrival`() {
        val smoother = RouteMotionSmoother()
        val passingFast = FusedPosition(
            location = GeoPoint(47.39478, 9.5180), // ~25 m from destination
            bearingDegrees = 0.0,
            speedMps = 8.33, // ~30 km/h
            accuracyMeters = 5.0,
            source = PositionSource.GNSS,
            confidence = 1.0,
            timestampEpochMs = 5_000L,
        )
        val passOut = smoother.onGnssFix(straightRoute, passingFast, straightRoute.geometry.last(), 5_000L)
        assertFalse(passOut.hasArrived)
        assertTrue(passOut.isPassingDestination)

        // Braking down to 12 km/h ~48 m past destination still finishes arrival
        val brakingJustPast = passingFast.copy(
            location = GeoPoint(47.39543, 9.5180), // ~48 m from destination
            speedMps = 3.33, // ~12 km/h
            timestampEpochMs = 6_000L,
        )
        val arrivedOut = smoother.onGnssFix(straightRoute, brakingJustPast, straightRoute.geometry.last(), 6_000L)
        assertTrue(arrivedOut.hasArrived)

        // Driving straight past > 55 m at 30 km/h exits arrival zone for loop-back reroute
        val drivenPast = passingFast.copy(
            location = GeoPoint(47.39560, 9.5180), // ~67 m from destination
            timestampEpochMs = 7_000L,
        )
        val beyondOut = smoother.onGnssFix(straightRoute, drivenPast, straightRoute.geometry.last(), 7_000L)
        assertFalse(beyondOut.hasArrived)
        assertFalse(beyondOut.isPassingDestination)
    }

    @Test
    fun `route speedLimitAt returns exact segment speed or null for untagged gaps`() {
        assertEquals(50, straightRoute.speedLimitAt(200.0))
        assertNull(straightRoute.speedLimitAt(500.0))
        assertEquals(80, straightRoute.speedLimitAt(750.0))
    }

    @Test
    fun `tunnel dead reckoning continues smoothly past 3s and 30s without freezing`() {
        val tunnelRoute = Route(
            id = "tunnel-r1",
            geometry = listOf(
                GeoPoint(47.0000, 9.5000),
                GeoPoint(47.0500, 9.5000), // ~5.5 km north
            ),
            totalDistanceMeters = 5_500.0,
            estimatedDurationSeconds = 250L,
            steps = emptyList(),
            speedLimits = listOf(SpeedLimitSegment(0.0, 5_500.0, 80)),
            dynamicCorridorItems = listOf(
                CorridorTimelineItem(
                    id = "tun-1",
                    type = CorridorItemType.TUNNEL,
                    routeDistanceMeters = 500.0,
                    label = "Gotschnatunnel",
                    lengthMeters = 4_200.0,
                ),
            ),
        )
        val smoother = RouteMotionSmoother()
        val portalPt = RouteGeometry.sampleAlongRoute(tunnelRoute, 490.0).location
        val portalFix = FusedPosition(
            location = portalPt,
            bearingDegrees = 0.0,
            speedMps = 20.0, // 72 km/h
            accuracyMeters = 5.0,
            source = PositionSource.GNSS,
            confidence = 1.0,
            timestampEpochMs = 1_000L,
        )
        smoother.onGnssFix(tunnelRoute, portalFix, tunnelRoute.geometry.last(), 1_000L)

        var lastAlong = 490.0
        var lastOut: SmoothedMotionOutput? = null
        // Simulate 30 s of complete GNSS dropout inside tunnel at 200 ms ticks
        for (i in 1..150) {
            val now = 1_000L + i * 200L
            val out = smoother.tick(tunnelRoute, now)!!
            assertTrue(out.alongTrackMeters > lastAlong)
            lastAlong = out.alongTrackMeters
            lastOut = out
        }
        assertEquals(PositionSource.DEAD_RECKONING, lastOut!!.positionSource)
        assertTrue(lastAlong > 1_000.0)
    }

    @Test
    fun `open-sky GPS dropout coasts briefly then switches to LOST`() {
        val smoother = RouteMotionSmoother()
        val fix = FusedPosition(
            location = GeoPoint(47.3869, 9.5180),
            bearingDegrees = 0.0,
            speedMps = 10.0,
            accuracyMeters = 5.0,
            source = PositionSource.GNSS,
            confidence = 1.0,
            timestampEpochMs = 1_000L,
        )
        smoother.onGnssFix(straightRoute, fix, straightRoute.geometry.last(), 1_000L)

        val drOut = smoother.tick(straightRoute, 5_000L)!!
        assertEquals(PositionSource.DEAD_RECKONING, drOut.positionSource)

        val lostOut = smoother.tick(straightRoute, 15_000L)!!
        assertEquals(PositionSource.LOST, lostOut.positionSource)
    }

    @Test
    fun `latency compensation leads snapped position ahead at speed`() {
        val smoother = RouteMotionSmoother(pipelineLatencySeconds = 0.45)
        val fix = FusedPosition(
            location = RouteGeometry.sampleAlongRoute(straightRoute, 200.0).location,
            bearingDegrees = 0.0,
            speedMps = 20.0, // 72 km/h -> 0.45 s lead = ~9 m
            accuracyMeters = 5.0,
            source = PositionSource.GNSS,
            confidence = 1.0,
            timestampEpochMs = 1_000L,
        )
        val out = smoother.onGnssFix(straightRoute, fix, straightRoute.geometry.last(), 1_000L)
        assertTrue(out.alongTrackMeters > 207.0 && out.alongTrackMeters < 215.0)
    }

    @Test
    fun `imu STOPPED cue halts tunnel dead reckoning during traffic jam`() {
        val tunnelRoute = Route(
            id = "tunnel-jam-r",
            geometry = listOf(GeoPoint(47.0000, 9.5000), GeoPoint(47.0500, 9.5000)),
            totalDistanceMeters = 5_500.0,
            estimatedDurationSeconds = 250L,
            steps = emptyList(),
            speedLimits = listOf(SpeedLimitSegment(0.0, 5_500.0, 80)),
            dynamicCorridorItems = listOf(
                CorridorTimelineItem(
                    id = "tun-jam",
                    type = CorridorItemType.TUNNEL,
                    routeDistanceMeters = 500.0,
                    label = "San Bernardino",
                    lengthMeters = 4_200.0,
                ),
            ),
        )
        val smoother = RouteMotionSmoother()
        val portalFix = FusedPosition(
            location = RouteGeometry.sampleAlongRoute(tunnelRoute, 600.0).location,
            bearingDegrees = 0.0,
            speedMps = 12.0,
            accuracyMeters = 5.0,
            source = PositionSource.GNSS,
            confidence = 1.0,
            timestampEpochMs = 1_000L,
        )
        smoother.onGnssFix(tunnelRoute, portalFix, tunnelRoute.geometry.last(), 1_000L)

        // Enter DR with STOPPED IMU cue -> decelerates smoothly to 0 m/s
        var lastDist = 600.0
        for (i in 1..40) {
            val out = smoother.tick(tunnelRoute, 1_000L + i * 200L, imuCue = VehicleMotionCue.STOPPED)!!
            lastDist = out.alongTrackMeters
        }
        val distWhenStopped = lastDist
        val stillStopped = smoother.tick(tunnelRoute, 10_000L, imuCue = VehicleMotionCue.STOPPED)!!
        assertEquals(distWhenStopped, stillStopped.alongTrackMeters, 0.2)
    }
}
