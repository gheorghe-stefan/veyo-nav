package com.veyo.nav.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OnRouteTrafficMatcherTest {

    private fun buildNorthboundHighwayRoute(): Route {
        val origin = GeoPoint(47.2000, 9.5500)
        // 2 km straight northbound route (bearing ~0 degrees)
        val geometry = (0..20).map { i ->
            RouteGeometry.offsetPointMeters(origin, northMeters = i * 100.0, eastMeters = 0.0)
        }
        return Route(
            id = "route-a13-north",
            geometry = geometry,
            steps = listOf(
                RouteStep(
                    distanceFromStartMeters = 0.0,
                    lengthMeters = 2_000.0,
                    maneuver = ManeuverType.STRAIGHT,
                    instructionHint = "Continue north on A13",
                    speedLimitKmh = 120,
                ),
            ),
            totalDistanceMeters = 2_000.0,
            estimatedDurationSeconds = 60L,
        )
    }

    @Test
    fun `point incident within 25m of route is matched`() {
        val route = buildNorthboundHighwayRoute()
        val loc = RouteGeometry.offsetPointMeters(route.geometry[5], northMeters = 0.0, eastMeters = 18.0)
        val incident = TrafficIncident(
            id = "pt-on-route",
            description = "Disabled vehicle",
            severity = TrafficSeverity.MODERATE,
            location = loc,
            lengthMeters = 0.0,
            delaySeconds = 120L,
        )

        val matched = OnRouteTrafficMatcher.matchAlongTrackMeters(route, incident)
        assertNotNull(matched)
        assertEquals(500.0, matched!!, 15.0)
    }

    @Test
    fun `point incident at 45m lateral offset is rejected`() {
        val route = buildNorthboundHighwayRoute()
        val loc = RouteGeometry.offsetPointMeters(route.geometry[5], northMeters = 0.0, eastMeters = 45.0)
        val incident = TrafficIncident(
            id = "pt-canal-closed",
            description = "Road closed across canal",
            severity = TrafficSeverity.CLOSED,
            location = loc,
            lengthMeters = 0.0,
            delaySeconds = 0L,
            hazardKind = TrafficHazardKind.ROAD_CLOSED,
        )

        assertNull(OnRouteTrafficMatcher.matchAlongTrackMeters(route, incident))
    }

    @Test
    fun `stretch incident along route in same direction is matched`() {
        val route = buildNorthboundHighwayRoute()
        val stretch = (4..8).map { i ->
            RouteGeometry.offsetPointMeters(route.geometry[i], northMeters = 0.0, eastMeters = 12.0)
        }
        val incident = TrafficIncident(
            id = "st-on-route",
            description = "Roadworks on A13",
            severity = TrafficSeverity.MODERATE,
            location = stretch[2],
            delaySeconds = 300L,
            lengthMeters = 400.0,
            geometry = stretch,
            hazardKind = TrafficHazardKind.ROADWORKS,
        )

        val matched = OnRouteTrafficMatcher.matchAlongTrackMeters(route, incident)
        assertNotNull(matched)
        assertEquals(400.0, matched!!, 15.0)
    }

    @Test
    fun `parallel frontage road stretch at 55m lateral offset is rejected`() {
        val route = buildNorthboundHighwayRoute()
        val stretch = (4..8).map { i ->
            RouteGeometry.offsetPointMeters(route.geometry[i], northMeters = 0.0, eastMeters = 55.0)
        }
        val incident = TrafficIncident(
            id = "st-frontage",
            description = "Roadworks on frontage road",
            severity = TrafficSeverity.MODERATE,
            location = stretch[2],
            delaySeconds = 180L,
            lengthMeters = 400.0,
            geometry = stretch,
            hazardKind = TrafficHazardKind.ROADWORKS,
        )

        assertNull(OnRouteTrafficMatcher.matchAlongTrackMeters(route, incident))
    }

    @Test
    fun `opposite carriageway stretch within 20m is rejected due to bearing mismatch`() {
        val route = buildNorthboundHighwayRoute()
        // Runs southbound (180 degrees opposite) only 14 m west of northbound centerline
        val stretch = (8 downTo 4).map { i ->
            RouteGeometry.offsetPointMeters(route.geometry[i], northMeters = 0.0, eastMeters = -14.0)
        }
        val incident = TrafficIncident(
            id = "st-opposite",
            description = "Closed road southbound",
            severity = TrafficSeverity.CLOSED,
            location = stretch[2],
            delaySeconds = 0L,
            lengthMeters = 400.0,
            geometry = stretch,
            hazardKind = TrafficHazardKind.ROAD_CLOSED,
        )

        assertNull(OnRouteTrafficMatcher.matchAlongTrackMeters(route, incident))
    }

    @Test
    fun `crossing overpass stretch perpendicular to route is rejected`() {
        val route = buildNorthboundHighwayRoute()
        val center = route.geometry[10]
        val stretch = (-2..2).map { i ->
            RouteGeometry.offsetPointMeters(center, northMeters = 0.0, eastMeters = i * 50.0)
        }
        val incident = TrafficIncident(
            id = "st-overpass",
            description = "Overpass lane closed",
            severity = TrafficSeverity.MODERATE,
            location = center,
            delaySeconds = 120L,
            lengthMeters = 200.0,
            geometry = stretch,
            hazardKind = TrafficHazardKind.LANE_CLOSED,
        )

        assertNull(OnRouteTrafficMatcher.matchAlongTrackMeters(route, incident))
    }

    @Test
    fun `corridor projector excludes off-route incident at 80m`() {
        val route = buildNorthboundHighwayRoute()
        val offRoute = RouteGeometry.offsetPointMeters(route.geometry[6], northMeters = 0.0, eastMeters = 80.0)
        val onRoute = RouteGeometry.offsetPointMeters(route.geometry[8], northMeters = 0.0, eastMeters = 5.0)
        val projector = CorridorEventProjector()

        val items = projector.projectOntoRoute(
            route = route,
            landmarks = emptyList(),
            trafficIncidents = listOf(
                TrafficIncident(
                    id = "off-80",
                    description = "Side road closed",
                    severity = TrafficSeverity.CLOSED,
                    location = offRoute,
                    lengthMeters = 0.0,
                    delaySeconds = 0L,
                ),
                TrafficIncident(
                    id = "on-5",
                    description = "Accident ahead",
                    severity = TrafficSeverity.SEVERE,
                    location = onRoute,
                    lengthMeters = 0.0,
                    delaySeconds = 600L,
                ),
            ),
        )

        assertEquals(1, items.size)
        assertTrue(items.single().id == "on-5")
    }

    @Test
    fun `single-carriageway mountain pass closure drawn in reverse with branching leg is matched`() {
        val origin = GeoPoint(46.5400, 10.4300)
        // Zigzag southbound pass (like Umbrail Pass -> Bormio)
        val passGeometry = listOf(
            RouteGeometry.offsetPointMeters(origin, northMeters = 0.0, eastMeters = 0.0),
            RouteGeometry.offsetPointMeters(origin, northMeters = -200.0, eastMeters = 40.0),
            RouteGeometry.offsetPointMeters(origin, northMeters = -400.0, eastMeters = -40.0),
            RouteGeometry.offsetPointMeters(origin, northMeters = -600.0, eastMeters = 40.0),
            RouteGeometry.offsetPointMeters(origin, northMeters = -800.0, eastMeters = -40.0),
            RouteGeometry.offsetPointMeters(origin, northMeters = -1_000.0, eastMeters = 0.0),
        )
        val route = Route(
            id = "route-umbrail",
            geometry = passGeometry,
            steps = listOf(RouteStep(0.0, 1_100.0, ManeuverType.STRAIGHT, speedLimitKmh = 60)),
            totalDistanceMeters = 1_100.0,
            estimatedDurationSeconds = 90L,
        )
        // TomTom closure drawn uphill (reversed!) along the shared centerline + branching east to Stelvio
        val closureGeom = listOf(
            passGeometry[5],
            passGeometry[4],
            passGeometry[3],
            passGeometry[2],
            // Branching east off-route toward Stelvio Pass
            RouteGeometry.offsetPointMeters(passGeometry[2], northMeters = 50.0, eastMeters = 300.0),
            RouteGeometry.offsetPointMeters(passGeometry[2], northMeters = 120.0, eastMeters = 600.0),
            RouteGeometry.offsetPointMeters(passGeometry[2], northMeters = 200.0, eastMeters = 900.0),
        )
        val umbrailClosure = TrafficIncident(
            id = "umbrail-closed",
            description = "Road Closed — Umbrail / Stelvio Pass",
            categoryLabel = "Road Closed",
            severity = TrafficSeverity.CLOSED,
            location = passGeometry[3],
            delaySeconds = 0L,
            lengthMeters = 1_800.0,
            geometry = closureGeom,
            hazardKind = TrafficHazardKind.ROAD_CLOSED,
            isPersistentHazard = true,
        )

        val matched = OnRouteTrafficMatcher.matchAlongTrackMeters(route, umbrailClosure)
        assertNotNull(matched, "Closed single-carriageway mountain pass must be detected even if reversed & branching")
    }
}
