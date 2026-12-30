package com.veyo.nav.domain

import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.RouteStopDraft
import com.veyo.nav.domain.model.RouteStopPlanner
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RouteStopPlannerTest {

    @Test
    fun `move and reverse reorder stops deterministically`() {
        val a = RouteStopDraft("a", "Start", location = GeoPoint(47.42, 9.52), isCurrentLocation = true)
        val b = RouteStopDraft("b", "Chur", location = GeoPoint(46.85, 9.53))
        val c = RouteStopDraft("c", "Davos", location = GeoPoint(46.80, 9.84))
        val d = RouteStopDraft("d", "Bormio", location = GeoPoint(46.47, 10.37))

        val moved = RouteStopPlanner.move(listOf(a, b, c, d), fromIndex = 2, toIndex = 1)
        assertEquals(listOf("a", "c", "b", "d"), moved.map { it.id })

        val reversed = RouteStopPlanner.reverse(listOf(a, b, c, d))
        assertEquals(listOf("d", "c", "b", "a"), reversed.map { it.id })
    }

    @Test
    fun `optimizeIntermediateStops sorts scrambled Alpine waypoints keeping start and end fixed`() {
        // Scrambled order: Zurich -> Bormio (far SE) -> Chur (mid) -> Milan (final S)
        // Optimal middle order: Zurich -> Chur -> Bormio -> Milan
        val zurich = RouteStopDraft("zh", "Zurich", location = GeoPoint(47.37, 8.54))
        val bormio = RouteStopDraft("bo", "Bormio", location = GeoPoint(46.47, 10.37))
        val chur = RouteStopDraft("ch", "Chur", location = GeoPoint(46.85, 9.53))
        val stMoritz = RouteStopDraft("sm", "St. Moritz", location = GeoPoint(46.49, 9.84))
        val milan = RouteStopDraft("mi", "Milan", location = GeoPoint(45.46, 9.19))

        val scrambled = listOf(zurich, stMoritz, chur, bormio, milan)
        val optimized = RouteStopPlanner.optimizeIntermediateStops(scrambled)

        assertEquals("zh", optimized.first().id)
        assertEquals("mi", optimized.last().id)
        assertEquals("ch", optimized[1].id) // Chur comes first after Zurich!
        assertTrue(
            RouteStopPlanner.estimateRoadDistanceMeters(optimized) <
                RouteStopPlanner.estimateRoadDistanceMeters(scrambled),
        )
    }
}
