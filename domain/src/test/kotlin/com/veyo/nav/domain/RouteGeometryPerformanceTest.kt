package com.veyo.nav.domain

import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.PolylineDecoder
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.RouteLodTier
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RouteGeometryPerformanceTest {

    private fun buildLongEuropeanRoute(vertices: Int = 20_000): Route {
        val pts = ArrayList<GeoPoint>(vertices)
        for (i in 0 until vertices) {
            val t = i.toDouble() / (vertices - 1)
            val lat = 47.01 + 12.90 * t // ~1,435+ km north (CH -> Oslo corridor)
            val lon = 9.51 + 1.24 * t + 0.05 * kotlin.math.sin(t * 25.0)
            pts += GeoPoint(lat, lon)
        }
        val total = RouteGeometry.polylineLengthMeters(pts)
        return Route(
            id = "long-oslo-test",
            geometry = pts,
            totalDistanceMeters = total,
            estimatedDurationSeconds = 60_000L,
            steps = emptyList(),
        )
    }

    @Test
    fun spatialIndexSnapsAccuratelyAndFastOn20kVertexRoute() {
        val route = buildLongEuropeanRoute(20_000)

        // Accuracy check at start, middle, and end
        val probes = listOf(0.01, 0.50, 0.99).map { frac ->
            val targetDist = route.totalDistanceMeters * frac
            val sampled = RouteGeometry.sampleAlongRoute(route, targetDist)
            assertEquals(targetDist, sampled.distanceFromStartMeters, 5.0)
            sampled.location
        }
        probes.forEach { pt ->
            val proj = RouteGeometry.projectOntoRoute(route, pt)
            assertTrue(proj.crossTrackMeters < 15.0, "Expected snap < 15m, was ${proj.crossTrackMeters}")
        }

        // Performance check: 200 projections (simulating 150 POIs + 50 traffic incidents)
        val startNs = System.nanoTime()
        for (i in 0 until 200) {
            val probe = route.geometry[(i * 97) % route.geometry.size]
            val proj = RouteGeometry.projectOntoRoute(route, probe)
            assertTrue(proj.crossTrackMeters < 5.0)
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        assertTrue(elapsedMs < 250L, "200 projections took ${elapsedMs}ms (expected < 250ms)")
    }

    @Test
    fun overviewLodDramaticallyReducesVertexCountWhilePreservingEndpoints() {
        val route = buildLongEuropeanRoute(20_000)
        val simplified = RouteGeometry.geometryForLod(route, RouteLodTier.OVERVIEW)

        assertTrue(
            simplified.size <= route.geometry.size * 0.15,
            "Expected >=85% reduction, got ${simplified.size}/${route.geometry.size}",
        )
        assertEquals(route.geometry.first(), simplified.first())
        assertEquals(route.geometry.last(), simplified.last())
    }

    @Test
    fun polyline6EncodeDecodeRoundTripsAccurately() {
        val route = buildLongEuropeanRoute(2_000)
        val encoded = PolylineDecoder.encode(route.geometry, precision = 6)
        val decoded = PolylineDecoder.decode(encoded, precision = 6)

        assertEquals(route.geometry.size, decoded.size)
        for (i in route.geometry.indices step 199) {
            assertEquals(route.geometry[i].latitude, decoded[i].latitude, 2e-6)
            assertEquals(route.geometry[i].longitude, decoded[i].longitude, 2e-6)
        }
    }

    @Test
    fun splitPolylineAtDistanceSeparatesDrivenBehindAndRemainingAheadCleanly() {
        val route = buildLongEuropeanRoute(400)
        val total = RouteGeometry.polylineLengthMeters(route.geometry)

        val (drivenStart, remStart) = RouteGeometry.splitPolylineAtDistance(route, 0.0, RouteLodTier.STREET)
        assertTrue(drivenStart.isEmpty())
        assertEquals(route.geometry.size, remStart.size)

        val (drivenMid, remMid) = RouteGeometry.splitPolylineAtDistance(route, total * 0.4, RouteLodTier.STREET)
        assertTrue(drivenMid.size >= 2)
        assertTrue(remMid.size >= 2)
        assertEquals(route.geometry.first(), drivenMid.first())
        assertEquals(route.geometry.last(), remMid.last())
        assertEquals(drivenMid.last(), remMid.first())

        val (drivenOverview, remOverview) = RouteGeometry.splitPolylineAtDistance(route, total * 0.6, RouteLodTier.OVERVIEW)
        assertTrue(drivenOverview.size >= 2)
        assertTrue(remOverview.size >= 2)
        assertEquals(drivenOverview.last(), remOverview.first())
    }

    @Test
    fun analyzeDetourBypassStopsAtFirstLocalRejoinInsteadOfDownstreamDivergence() {
        // 500 km route heading straight north from lat 47.0 -> 51.5
        val activeGeom = (0..500).map { i -> GeoPoint(47.0 + i * 0.009, 9.50) }
        val activeRoute = Route(
            id = "active-long",
            geometry = activeGeom,
            totalDistanceMeters = RouteGeometry.polylineLengthMeters(activeGeom),
            estimatedDurationSeconds = 18_000L,
            steps = emptyList(),
        )
        // Detour bypasses a jam at ~10 km (lat 47.05..47.20 -> east to lon 9.56), rejoins at ~22 km,
        // then ALSO has a minor unrelated divergence 300 km later (lat 49.7..50.2 -> lon 9.58)!
        val detourGeom = (0..500).map { i ->
            val lat = 47.0 + i * 0.009
            val lon = when {
                i in 6..20 -> 9.56 // Local bypass around jam (~6..20 km)
                i in 300..350 -> 9.58 // Unrelated 300 km downstream divergence (e.g. Bavaria)
                else -> 9.50
            }
            GeoPoint(lat, lon)
        }
        val detourRoute = Route(
            id = "detour-long",
            geometry = detourGeom,
            totalDistanceMeters = RouteGeometry.polylineLengthMeters(detourGeom),
            estimatedDurationSeconds = 17_400L,
            steps = emptyList(),
        )

        val bypass = RouteGeometry.analyzeDetourBypass(
            activeRoute = activeRoute,
            detourRoute = detourRoute,
            activeProgressMeters = 0.0,
            incidentAheadMeters = 10_000.0,
            incidentLengthMeters = 2_000.0,
        )

        // Must stop right after the local ~22 km rejoin, NOT zoom out to the 300 km downstream divergence!
        assertTrue(
            bypass.detourRejoinDistanceMeters < 30_000.0,
            "Expected tight local rejoin < 30 km, got ${bypass.detourRejoinDistanceMeters} m",
        )
        assertTrue(
            bypass.peakDivergencePoint.latitude < 47.30,
            "Expected peak badge point on local bypass (< 47.30), got lat=${bypass.peakDivergencePoint.latitude}",
        )
    }
}
