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
}
