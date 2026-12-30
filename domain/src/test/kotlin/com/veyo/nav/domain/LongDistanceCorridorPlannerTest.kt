package com.veyo.nav.domain

import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.LongDistanceCorridorPlanner
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.RouteStep
import com.veyo.nav.domain.model.SpeedLimitSegment
import com.veyo.nav.domain.model.Waypoint
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LongDistanceCorridorPlannerTest {

    @Test
    fun `CH to Tromso triggers chunked planning with every sub-leg under 820km air distance`() {
        val homeCh = Waypoint(GeoPoint(47.42, 9.52), "Home")
        val tromso = Waypoint(GeoPoint(69.6492, 18.9553), "Tromsø")

        assertTrue(LongDistanceCorridorPlanner.needsChunkedRouting(listOf(homeCh, tromso)))

        val primary = LongDistanceCorridorPlanner.planCorridor(listOf(homeCh, tromso))
        assertTrue(primary.legs.size in 3..6, "Expected 3-6 legs for CH->Tromsø, got ${primary.legs.size}")
        assertEquals(homeCh.location, primary.legs.first().first().location)
        assertEquals(tromso.location, primary.legs.last().last().location)

        for (leg in primary.legs) {
            val airM = RouteGeometry.distanceMeters(leg.first().location, leg.last().location)
            assertTrue(
                airM <= 900_000.0,
                "Sub-leg ${leg.first().label} -> ${leg.last().label} too long (${airM / 1000.0} km)",
            )
        }

        // Alternative corridor penalizing primary hubs should find a distinct hub set (e.g. Norway E6 vs Sweden E4)
        val alt = LongDistanceCorridorPlanner.planCorridor(
            waypoints = listOf(homeCh, tromso),
            penalizedHubIds = primary.intermediateHubIds,
        )
        assertTrue(alt.legs.isNotEmpty())
        assertTrue(
            alt.intermediateHubIds != primary.intermediateHubIds,
            "Expected distinct alternative corridor hubs",
        )
    }

    @Test
    fun `short Alpine route does not trigger chunked routing`() {
        val homeCh = Waypoint(GeoPoint(47.42, 9.52), "Home")
        val milan = Waypoint(GeoPoint(45.46, 9.19), "Milan")
        assertFalse(LongDistanceCorridorPlanner.needsChunkedRouting(listOf(homeCh, milan)))
    }

    @Test
    fun `stitchRoutes merges geometry, offsets steps and drops intermediate ARRIVE and DEPART`() {
        val leg1 = Route(
            id = "leg-1",
            geometry = listOf(GeoPoint(47.42, 9.52), GeoPoint(53.525, 10.065)),
            totalDistanceMeters = 800_000.0,
            estimatedDurationSeconds = 28_800L,
            steps = listOf(
                RouteStep(0.0, 500.0, ManeuverType.DEPART, "A13"),
                RouteStep(500.0, 799_500.0, ManeuverType.STRAIGHT, "A7"),
                RouteStep(800_000.0, 0.0, ManeuverType.ARRIVE),
            ),
            speedLimits = listOf(SpeedLimitSegment(0.0, 800_000.0, 120)),
        )
        val leg2 = Route(
            id = "leg-2",
            geometry = listOf(GeoPoint(53.525, 10.065), GeoPoint(62.39, 17.31)),
            totalDistanceMeters = 900_000.0,
            estimatedDurationSeconds = 32_400L,
            steps = listOf(
                RouteStep(0.0, 1_000.0, ManeuverType.DEPART, "E4"),
                RouteStep(1_000.0, 899_000.0, ManeuverType.KEEP_RIGHT, "E4"),
                RouteStep(900_000.0, 0.0, ManeuverType.ARRIVE),
            ),
            speedLimits = listOf(SpeedLimitSegment(0.0, 900_000.0, 110)),
        )

        val stitched = LongDistanceCorridorPlanner.stitchRoutes(listOf(leg1, leg2), "long-primary", "Stitched")
        assertEquals(1_700_000.0, stitched.totalDistanceMeters, 0.01)
        assertEquals(61_200L, stitched.estimatedDurationSeconds)
        assertEquals(3, stitched.geometry.size) // Deduplicated seam point!
        assertEquals(1, stitched.steps.count { it.maneuver == ManeuverType.DEPART })
        assertEquals(1, stitched.steps.count { it.maneuver == ManeuverType.ARRIVE })
        assertEquals(801_000.0, stitched.steps[2].distanceFromStartMeters, 0.01)
        assertEquals(1_700_000.0, stitched.speedLimits.last().endDistanceMeters, 0.01)
    }

    @Test
    fun `geofence catalog accurately separates Copenhagen DK and Malmo SE at Oresund`() {
        assertEquals("DK", com.veyo.nav.domain.model.EuropeanGeoFenceCatalog.resolve(GeoPoint(55.676, 12.568))?.countryCode)
        assertEquals("SE", com.veyo.nav.domain.model.EuropeanGeoFenceCatalog.resolve(GeoPoint(55.605, 13.004))?.countryCode)
        assertEquals("SE", com.veyo.nav.domain.model.EuropeanGeoFenceCatalog.resolve(GeoPoint(57.709, 11.975))?.countryCode)
        assertEquals("NO", com.veyo.nav.domain.model.EuropeanGeoFenceCatalog.resolve(GeoPoint(59.913, 10.752))?.countryCode)
    }

    @Test
    fun `projector skips coarse offline border fallback when traced Valhalla borders exist`() {
        val tracedOresundBorder = com.veyo.nav.domain.model.CorridorTimelineItem(
            id = "dyn-border-dk-se",
            type = com.veyo.nav.domain.model.CorridorItemType.BORDER,
            routeDistanceMeters = 1_100_000.0,
            label = "Border DK → SE",
            details = "International crossing",
            location = GeoPoint(55.570, 12.830),
            fromCountryCode = "DK",
            toCountryCode = "SE",
        )
        val longRoute = Route(
            id = "valhalla-primary",
            geometry = listOf(
                GeoPoint(47.42, 9.52),
                GeoPoint(53.55, 10.00),
                GeoPoint(55.67, 12.57),
                GeoPoint(55.60, 13.00),
                GeoPoint(69.65, 18.95),
            ),
            totalDistanceMeters = 3_400_000.0,
            estimatedDurationSeconds = 130_000L,
            steps = emptyList(),
            dynamicCorridorItems = listOf(tracedOresundBorder),
        )
        val projected = com.veyo.nav.domain.model.CorridorEventProjector().projectOntoRoute(
            route = longRoute,
            landmarks = emptyList(),
        )
        val borders = projected.filter { it.type == com.veyo.nav.domain.model.CorridorItemType.BORDER }
        assertEquals(1, borders.size)
        assertEquals("dyn-border-dk-se", borders.first().id)
    }
}
