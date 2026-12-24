package com.veyo.nav.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class M4DomainTest {

    @Test
    fun `european jurisdictions builds data-driven country policies`() {
        val warnPolicy = EuropeanJurisdictions.policyFor(TollHandling.WARN)
        assertEquals(TollHandling.WARN, warnPolicy.ruleFor("AT").vignettes)
        assertEquals(TollHandling.WARN, warnPolicy.ruleFor("AT").tunnelTolls)
        assertEquals(TollHandling.ALLOW, warnPolicy.ruleFor("DE").vignettes)
        assertEquals(TollHandling.WARN, warnPolicy.ruleFor("IT").distanceTolls)

        val avoidPolicy = EuropeanJurisdictions.policyFor(TollHandling.AVOID)
        assertEquals(TollHandling.AVOID, avoidPolicy.ruleFor("CH").vignettes)
        assertEquals(TollHandling.AVOID, avoidPolicy.ruleFor("FR").distanceTolls)
    }

    @Test
    fun `corridor event projector projects on-corridor landmarks and filters distant ones`() {
        val route = Route(
            id = "ch-at-route",
            geometry = listOf(
                GeoPoint(47.386, 9.518), // Rhine Valley home
                GeoPoint(47.454, 9.635), // CH-AT Border St. Margrethen
                GeoPoint(47.503, 9.747), // Bregenz / Pfändertunnel approach
            ),
            totalDistanceMeters = 22_000.0,
            estimatedDurationSeconds = 1_500L,
            steps = emptyList(),
        )

        val landmarks = listOf(
            CorridorLandmark(
                id = "border-ch-at",
                type = CorridorItemType.BORDER,
                location = GeoPoint(47.454, 9.636),
                label = "Border CH → AT",
                countryCode = "AT",
            ),
            CorridorLandmark(
                id = "tunnel-pfaender",
                type = CorridorItemType.TUNNEL,
                location = GeoPoint(47.504, 9.752),
                label = "Pfändertunnel (6.7 km)",
                countryCode = "AT",
            ),
            CorridorLandmark(
                id = "gotthard-far",
                type = CorridorItemType.TUNNEL,
                location = GeoPoint(46.600, 8.590), // > 100 km away
                label = "Gotthard Tunnel",
                countryCode = "CH",
            ),
        )

        val projector = CorridorEventProjector(maxLateralDistanceMeters = 2_500.0)
        val projected = projector.projectOntoRoute(route, landmarks)

        assertEquals(listOf("border-ch-at", "tunnel-pfaender"), projected.map { it.id })

        val timeline = CorridorTimelineBuilder().build(
            currentRouteDistanceMeters = 0.0,
            items = projected,
            config = CorridorTimelineConfig(lookaheadMeters = 50_000.0),
        )
        assertEquals(2, timeline.size)
        assertTrue(timeline[0].routeDistanceMeters < timeline[1].routeDistanceMeters)

        val summary = projector.summarizeJurisdictions(route, landmarks)
        assertEquals(1, summary.borderCount)
        assertEquals(1, summary.tunnelCount)
        assertTrue(summary.hasTaxOrTollWarning)
        assertFalse("CH" in summary.countries)
        assertTrue("AT" in summary.countries)
    }

    @Test
    fun `corridor event projector orders border flags based on driving direction`() {
        val border = CorridorLandmark(
            id = "border-ch-at",
            type = CorridorItemType.BORDER,
            location = GeoPoint(47.454, 9.641),
            label = "Border St. Margrethen",
            countryCode = "AT",
            sideACountryCode = "CH",
            sideBCountryCode = "AT",
            sideABearingFromLocationDegrees = 70.0,
        )
        val projector = CorridorEventProjector()

        val eastbound = Route(
            id = "east",
            geometry = listOf(GeoPoint(47.44, 9.60), GeoPoint(47.47, 9.68)),
            totalDistanceMeters = 7_000.0,
            estimatedDurationSeconds = 400L,
            steps = emptyList(),
        )
        val westbound = Route(
            id = "west",
            geometry = listOf(GeoPoint(47.47, 9.68), GeoPoint(47.44, 9.60)),
            totalDistanceMeters = 7_000.0,
            estimatedDurationSeconds = 400L,
            steps = emptyList(),
        )

        val eastItem = projector.projectOntoRoute(eastbound, listOf(border)).single()
        val westItem = projector.projectOntoRoute(westbound, listOf(border)).single()

        assertEquals("CH", eastItem.fromCountryCode)
        assertEquals("AT", eastItem.toCountryCode)
        assertEquals("AT", westItem.fromCountryCode)
        assertEquals("CH", westItem.toCountryCode)
    }
}
