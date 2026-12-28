package com.veyo.nav.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WindowedMapMatcherTest {

    @Test
    fun `self-intersecting loop snaps to early leg matching hint and heading`() {
        val origin = GeoPoint(47.2000, 9.5500)
        // Route goes north (0..500m), loops east/south/west, and crosses back over (0, 250m) heading east
        val geometry = listOf(
            RouteGeometry.offsetPointMeters(origin, northMeters = 0.0, eastMeters = 0.0),
            RouteGeometry.offsetPointMeters(origin, northMeters = 500.0, eastMeters = 0.0),
            RouteGeometry.offsetPointMeters(origin, northMeters = 500.0, eastMeters = 400.0),
            RouteGeometry.offsetPointMeters(origin, northMeters = 250.0, eastMeters = 400.0),
            RouteGeometry.offsetPointMeters(origin, northMeters = 250.0, eastMeters = -200.0),
        )
        val route = Route(
            id = "loop-r",
            geometry = geometry,
            steps = emptyList(),
            totalDistanceMeters = RouteGeometry.polylineLengthMeters(geometry),
            estimatedDurationSeconds = 120L,
        )

        // Vehicle is near the intersection (250m N, 2m E) heading north (0 deg) with hint ~240m
        val carPos = RouteGeometry.offsetPointMeters(origin, northMeters = 250.0, eastMeters = 2.0)
        val proj = RouteGeometry.projectOntoRouteWindowed(
            route = route,
            point = carPos,
            hintAlongTrackMeters = 240.0,
            vehicleBearingDegrees = 0.0,
        )
        assertEquals(250.0, proj.alongTrackMeters, 15.0)
        assertEquals(0.0, proj.segmentBearingDegrees, 10.0)
    }

    @Test
    fun `tight hairpin parallel legs snap to leg matching travel heading`() {
        val origin = GeoPoint(46.7500, 9.9500)
        // Northbound leg at x=0m, tight hairpin turn at y=400m, southbound leg at x=25m
        val geometry = listOf(
            RouteGeometry.offsetPointMeters(origin, northMeters = 0.0, eastMeters = 0.0),
            RouteGeometry.offsetPointMeters(origin, northMeters = 400.0, eastMeters = 0.0),
            RouteGeometry.offsetPointMeters(origin, northMeters = 400.0, eastMeters = 25.0),
            RouteGeometry.offsetPointMeters(origin, northMeters = 0.0, eastMeters = 25.0),
        )
        val route = Route(
            id = "hairpin-r",
            geometry = geometry,
            steps = emptyList(),
            totalDistanceMeters = RouteGeometry.polylineLengthMeters(geometry),
            estimatedDurationSeconds = 90L,
        )

        // Car is at x=12m (equidistant between legs), heading south (180 deg) on return leg
        val carPos = RouteGeometry.offsetPointMeters(origin, northMeters = 200.0, eastMeters = 12.0)
        val proj = RouteGeometry.projectOntoRouteWindowed(
            route = route,
            point = carPos,
            hintAlongTrackMeters = 620.0,
            vehicleBearingDegrees = 180.0,
        )
        assertTrue(proj.alongTrackMeters > 500.0, "Expected return leg > 500m, got ${proj.alongTrackMeters}")
        assertEquals(180.0, proj.segmentBearingDegrees, 10.0)
    }

    @Test
    fun `expanded forward window finds long tunnel exit jump`() {
        val origin = GeoPoint(47.0000, 9.5000)
        val geometry = (0..15).map { i ->
            RouteGeometry.offsetPointMeters(origin, northMeters = i * 100.0, eastMeters = 0.0)
        }
        val route = Route(
            id = "tunnel-exit-r",
            geometry = geometry,
            steps = emptyList(),
            totalDistanceMeters = 1_500.0,
            estimatedDurationSeconds = 90L,
        )

        val exitPos = RouteGeometry.offsetPointMeters(origin, northMeters = 1_100.0, eastMeters = 5.0)
        val proj = RouteGeometry.projectOntoRouteWindowed(
            route = route,
            point = exitPos,
            hintAlongTrackMeters = 300.0,
            vehicleBearingDegrees = 0.0,
            searchForwardMeters = 1_000.0,
        )
        assertEquals(1_100.0, proj.alongTrackMeters, 15.0)
    }

    @Test
    fun `far off-route point falls back to global projection`() {
        val origin = GeoPoint(47.2000, 9.5500)
        val geometry = (0..10).map { i ->
            RouteGeometry.offsetPointMeters(origin, northMeters = i * 100.0, eastMeters = 0.0)
        }
        val route = Route(
            id = "fallback-r",
            geometry = geometry,
            steps = emptyList(),
            totalDistanceMeters = 1_000.0,
            estimatedDurationSeconds = 60L,
        )

        // Car is 120 m east of the route at y=800m while hint is at 100m
        val offPos = RouteGeometry.offsetPointMeters(origin, northMeters = 800.0, eastMeters = 120.0)
        val proj = RouteGeometry.projectOntoRouteWindowed(
            route = route,
            point = offPos,
            hintAlongTrackMeters = 100.0,
            vehicleBearingDegrees = 0.0,
        )
        assertEquals(800.0, proj.alongTrackMeters, 15.0)
        assertEquals(120.0, proj.crossTrackMeters, 10.0)
    }
}
