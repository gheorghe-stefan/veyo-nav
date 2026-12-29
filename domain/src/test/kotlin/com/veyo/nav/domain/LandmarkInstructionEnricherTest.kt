package com.veyo.nav.domain

import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.CorridorTimelineItem
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.LandmarkInstructionEnricher
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.domain.model.Poi
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.RouteStep
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LandmarkInstructionEnricherTest {

    private val origin = GeoPoint(47.3860, 9.5178)

    private fun northRoute(
        corridorItems: List<CorridorTimelineItem> = emptyList(),
        speedLimitKmh: Int? = 50,
    ): Route {
        val turn = RouteGeometry.offsetPointMeters(origin, northMeters = 500.0, eastMeters = 0.0)
        val end = RouteGeometry.offsetPointMeters(turn, northMeters = 0.0, eastMeters = 300.0)
        return Route(
            id = "landmark-test",
            summary = "Landmark test",
            totalDistanceMeters = 800.0,
            estimatedDurationSeconds = 60L,
            geometry = listOf(origin, turn, end),
            steps = listOf(
                RouteStep(0.0, 500.0, ManeuverType.DEPART, speedLimitKmh = speedLimitKmh),
                RouteStep(500.0, 300.0, ManeuverType.RIGHT, speedLimitKmh = speedLimitKmh),
            ),
            dynamicCorridorItems = corridorItems,
        )
    }

    @Test
    fun `detects turn just after tunnel`() {
        val tunnel = CorridorTimelineItem(
            id = "tun-1",
            type = CorridorItemType.TUNNEL,
            label = "Alpine Tunnel",
            routeDistanceMeters = 200.0,
            lengthMeters = 250.0, // ends at 450 m, turn is at 500 m
            location = RouteGeometry.offsetPointMeters(origin, 200.0, 0.0),
        )
        val route = northRoute(corridorItems = listOf(tunnel))
        val cue = LandmarkInstructionEnricher.findCue(route, route.steps[1], emptyList(), speedKmh = 80.0)
        assertNotNull(cue)
        assertEquals("just after the tunnel", cue!!.voicePhrase)
        assertEquals("after tunnel", cue.displayPhrase)
    }

    @Test
    fun `detects turn just past POI on right side when heading north`() {
        val route = northRoute()
        val mcdonaldsRight = Poi(
            id = "mcd-1",
            name = "McDonald's",
            category = PoiCategory.RESTAURANT,
            centroid = RouteGeometry.offsetPointMeters(origin, northMeters = 450.0, eastMeters = 15.0),
        )
        val cue = LandmarkInstructionEnricher.findCue(route, route.steps[1], listOf(mcdonaldsRight), speedKmh = 45.0)
        assertNotNull(cue)
        assertEquals("just past McDonald's on your right", cue!!.voicePhrase)
        assertEquals("past McDonald's (R)", cue.displayPhrase)
    }

    @Test
    fun `flips left and right accurately when heading south`() {
        val southTurn = RouteGeometry.offsetPointMeters(origin, northMeters = -500.0, eastMeters = 0.0)
        val southEnd = RouteGeometry.offsetPointMeters(southTurn, northMeters = 0.0, eastMeters = -300.0)
        val route = Route(
            id = "south-test",
            summary = "South test",
            totalDistanceMeters = 800.0,
            estimatedDurationSeconds = 60L,
            geometry = listOf(origin, southTurn, southEnd),
            steps = listOf(
                RouteStep(0.0, 500.0, ManeuverType.DEPART, speedLimitKmh = 50),
                RouteStep(500.0, 300.0, ManeuverType.RIGHT, speedLimitKmh = 50),
            ),
        )
        // East of a southbound road is on the driver's LEFT side!
        val shellEast = Poi(
            id = "shell-1",
            name = "Shell",
            category = PoiCategory.FUEL,
            centroid = RouteGeometry.offsetPointMeters(origin, northMeters = -490.0, eastMeters = 12.0),
        )
        val cue = LandmarkInstructionEnricher.findCue(route, route.steps[1], listOf(shellEast), speedKmh = 40.0)
        assertNotNull(cue)
        assertTrue(cue!!.voicePhrase.contains("on your left"), "Expected left, got: ${cue.voicePhrase}")
        assertEquals("at Shell (L)", cue.displayPhrase)
    }

    @Test
    fun `skips POIs on high-speed motorways or with generic names or too far away`() {
        val route = northRoute(speedLimitKmh = 120)
        val mcdonalds = Poi(
            id = "mcd-1",
            name = "McDonald's",
            category = PoiCategory.RESTAURANT,
            centroid = RouteGeometry.offsetPointMeters(origin, northMeters = 460.0, eastMeters = 15.0),
        )
        assertNull(LandmarkInstructionEnricher.findCue(route, route.steps[1], listOf(mcdonalds), speedKmh = 110.0))

        val cityRoute = northRoute(speedLimitKmh = 50)
        val generic = Poi("g1", "Fuel", PoiCategory.FUEL, RouteGeometry.offsetPointMeters(origin, 460.0, 12.0))
        val tooFar = Poi("f1", "Coop Pronto", PoiCategory.FUEL, RouteGeometry.offsetPointMeters(origin, 460.0, 75.0))
        assertNull(LandmarkInstructionEnricher.findCue(cityRoute, cityRoute.steps[1], listOf(generic, tooFar), speedKmh = 45.0))
    }
}
