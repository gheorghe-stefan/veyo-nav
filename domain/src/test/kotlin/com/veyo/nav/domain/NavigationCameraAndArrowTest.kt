package com.veyo.nav.domain

import com.veyo.nav.domain.model.CameraMode
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.domain.model.NavigationCameraPolicy
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.RouteStep
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NavigationCameraAndArrowTest {

    @Test
    fun `zooms out smoothly as speed increases in both 3D and 2D`() {
        val city3d = NavigationCameraPolicy.computeTarget(CameraMode.THREE_D, 25.0, null, null)
        val rural3d = NavigationCameraPolicy.computeTarget(CameraMode.THREE_D, 80.0, null, null)
        val autobahn3d = NavigationCameraPolicy.computeTarget(CameraMode.THREE_D, 130.0, null, null)

        assertTrue(city3d.zoom > rural3d.zoom)
        assertTrue(rural3d.zoom > autobahn3d.zoom)
        assertEquals(17.7, city3d.zoom, 0.01)
        assertEquals(15.2, autobahn3d.zoom, 0.01)

        val city2d = NavigationCameraPolicy.computeTarget(CameraMode.TWO_D, 25.0, null, null)
        val autobahn2d = NavigationCameraPolicy.computeTarget(CameraMode.TWO_D, 130.0, null, null)
        assertTrue(city2d.zoom > autobahn2d.zoom)
        assertEquals(0.0, city2d.tiltDegrees, 0.001)
        assertEquals(0.0, autobahn2d.tiltDegrees, 0.001)
    }

    @Test
    fun `approaching roundabout zooms in and softens 3D tilt while straight is ignored`() {
        val cruise = NavigationCameraPolicy.computeTarget(CameraMode.THREE_D, 90.0, ManeuverType.STRAIGHT, 80.0)
        val roundaboutClose = NavigationCameraPolicy.computeTarget(
            CameraMode.THREE_D,
            90.0,
            ManeuverType.ROUNDABOUT_ENTER,
            40.0,
        )

        assertTrue(roundaboutClose.zoom > cruise.zoom + 1.5)
        assertTrue(roundaboutClose.tiltDegrees < cruise.tiltDegrees - 8.0)
    }

    @Test
    fun `smoothing respects deadband and approaches target gradually`() {
        val start = NavigationCameraPolicy.computeTarget(CameraMode.THREE_D, 120.0, null, null)
        val tinyShift = start.copy(zoom = start.zoom + 0.03)
        assertEquals(start.zoom, NavigationCameraPolicy.smoothTowards(start, tinyShift).zoom, 0.0001)

        val farTarget = NavigationCameraPolicy.computeTarget(CameraMode.THREE_D, 30.0, null, null)
        val stepped = NavigationCameraPolicy.smoothTowards(start, farTarget)
        assertTrue(stepped.zoom > start.zoom && stepped.zoom < farTarget.zoom)
    }

    @Test
    fun `upcomingManeuverArrow slices road-hugging right turn polyline with eastward tip bearing`() {
        val p0 = GeoPoint(47.3860, 9.5178)
        val pTurn = RouteGeometry.offsetPointMeters(p0, northMeters = 120.0, eastMeters = 0.0)
        val pEnd = RouteGeometry.offsetPointMeters(pTurn, northMeters = 0.0, eastMeters = 120.0)
        val route = Route(
            id = "turn-test",
            summary = "Right turn test",
            totalDistanceMeters = 240.0,
            estimatedDurationSeconds = 30L,
            geometry = listOf(p0, pTurn, pEnd),
            steps = listOf(
                RouteStep(
                    distanceFromStartMeters = 0.0,
                    lengthMeters = 120.0,
                    maneuver = ManeuverType.DEPART,
                    instructionHint = "Head north",
                ),
                RouteStep(
                    distanceFromStartMeters = 120.0,
                    lengthMeters = 120.0,
                    maneuver = ManeuverType.RIGHT,
                    instructionHint = "Turn right",
                ),
            ),
        )

        val arrow = RouteGeometry.upcomingManeuverArrow(route, currentDistanceMeters = 30.0)
        assertNotNull(arrow)
        assertEquals(ManeuverType.RIGHT, arrow!!.maneuver)
        assertTrue(arrow.points.size >= 3)
        assertEquals(90.0, arrow.tipBearingDegrees, 2.0)

        // Far beyond lookahead returns null
        assertNull(RouteGeometry.upcomingManeuverArrow(route, currentDistanceMeters = 0.0, maxLookaheadMeters = 50.0))
    }

    @Test
    fun preferred3dTiltOverridesDefaultHorizonAndStaysClampedIn3dWhile2dRemainsFlat() {
        val tiltedDown = NavigationCameraPolicy.computeTarget(
            cameraMode = CameraMode.THREE_D,
            speedKmh = 80.0,
            upcomingManeuver = null,
            distanceToManeuverMeters = null,
            autoZoomEnabled = true,
            preferred3dTiltDegrees = 42.0,
        )
        assertEquals(42.0, tiltedDown.tiltDegrees, 0.5)

        val moreHorizon = NavigationCameraPolicy.computeTarget(
            cameraMode = CameraMode.THREE_D,
            speedKmh = 80.0,
            upcomingManeuver = null,
            distanceToManeuverMeters = null,
            autoZoomEnabled = true,
            preferred3dTiltDegrees = 64.0,
        )
        assertEquals(64.0, moreHorizon.tiltDegrees, 0.5)

        val clampedHigh = NavigationCameraPolicy.computeTarget(
            cameraMode = CameraMode.THREE_D,
            speedKmh = 80.0,
            upcomingManeuver = null,
            distanceToManeuverMeters = null,
            autoZoomEnabled = true,
            preferred3dTiltDegrees = 90.0,
        )
        assertTrue(clampedHigh.tiltDegrees <= 65.0)

        val clampedLow = NavigationCameraPolicy.computeTarget(
            cameraMode = CameraMode.THREE_D,
            speedKmh = 80.0,
            upcomingManeuver = null,
            distanceToManeuverMeters = null,
            autoZoomEnabled = true,
            preferred3dTiltDegrees = -10.0,
        )
        assertEquals(0.0, clampedLow.tiltDegrees, 0.01)

        val topDownIn3d = NavigationCameraPolicy.computeTarget(
            cameraMode = CameraMode.THREE_D,
            speedKmh = 80.0,
            upcomingManeuver = null,
            distanceToManeuverMeters = null,
            autoZoomEnabled = true,
            preferred3dTiltDegrees = 0.0,
        )
        assertEquals(0.0, topDownIn3d.tiltDegrees, 0.01)

        val flat2d = NavigationCameraPolicy.computeTarget(
            cameraMode = CameraMode.TWO_D,
            speedKmh = 80.0,
            upcomingManeuver = null,
            distanceToManeuverMeters = null,
            autoZoomEnabled = true,
            preferred3dTiltDegrees = 64.0,
        )
        assertEquals(0.0, flat2d.tiltDegrees, 0.01)

        val manualZoom3d = NavigationCameraPolicy.computeTarget(
            cameraMode = CameraMode.THREE_D,
            speedKmh = 80.0,
            upcomingManeuver = null,
            distanceToManeuverMeters = null,
            autoZoomEnabled = false,
            preferred3dTiltDegrees = 44.0,
        )
        assertEquals(44.0, manualZoom3d.tiltDegrees, 0.5)
    }

    @Test
    fun `zoomBias shifts closer or farther and clamps safely`() {
        val base = NavigationCameraPolicy.computeTarget(
            cameraMode = CameraMode.THREE_D,
            speedKmh = 80.0,
            upcomingManeuver = null,
            distanceToManeuverMeters = null,
        )
        val closer = NavigationCameraPolicy.computeTarget(
            cameraMode = CameraMode.THREE_D,
            speedKmh = 80.0,
            upcomingManeuver = null,
            distanceToManeuverMeters = null,
            zoomBias = 1.5,
        )
        val farther = NavigationCameraPolicy.computeTarget(
            cameraMode = CameraMode.THREE_D,
            speedKmh = 80.0,
            upcomingManeuver = null,
            distanceToManeuverMeters = null,
            zoomBias = -2.0,
        )
        val clampedHigh = NavigationCameraPolicy.computeTarget(
            cameraMode = CameraMode.THREE_D,
            speedKmh = 30.0,
            upcomingManeuver = null,
            distanceToManeuverMeters = null,
            zoomBias = 10.0,
        )
        val clampedLow = NavigationCameraPolicy.computeTarget(
            cameraMode = CameraMode.TWO_D,
            speedKmh = 130.0,
            upcomingManeuver = null,
            distanceToManeuverMeters = null,
            zoomBias = -10.0,
        )

        assertEquals(base.zoom + 1.5, closer.zoom, 0.01)
        assertEquals(base.zoom - 2.0, farther.zoom, 0.01)
        assertTrue(clampedHigh.zoom <= NavigationCameraPolicy.MAX_NAV_ZOOM)
        assertTrue(clampedLow.zoom >= NavigationCameraPolicy.MIN_NAV_ZOOM)
    }
}
