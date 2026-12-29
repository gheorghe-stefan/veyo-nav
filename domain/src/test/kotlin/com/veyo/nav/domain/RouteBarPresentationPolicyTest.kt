package com.veyo.nav.domain

import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.CorridorTimelineItem
import com.veyo.nav.domain.model.RouteBarPresentationPolicy
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RouteBarPresentationPolicyTest {

    @Test
    fun formatsDistancesWithAutomotiveQuantizedStepping() {
        // >= 50 km -> 5 km steps
        assertEquals("125km", RouteBarPresentationPolicy.formatDistance(127_400.0))
        assertEquals("55km", RouteBarPresentationPolicy.formatDistance(52_600.0))
        assertEquals("50km", RouteBarPresentationPolicy.formatDistance(50_000.0))

        // 5 km .. < 50 km -> 1 km steps
        assertEquals("25km", RouteBarPresentationPolicy.formatDistance(24_600.0))
        assertEquals("5km", RouteBarPresentationPolicy.formatDistance(5_100.0))

        // 1 km .. < 5 km -> 0.5 km steps
        assertEquals("4.5km", RouteBarPresentationPolicy.formatDistance(4_600.0))
        assertEquals("2km", RouteBarPresentationPolicy.formatDistance(2_100.0))
        assertEquals("1.5km", RouteBarPresentationPolicy.formatDistance(1_600.0))
        assertEquals("1km", RouteBarPresentationPolicy.formatDistance(1_050.0))
        assertEquals("1km", RouteBarPresentationPolicy.formatDistance(950.0))

        // 275 m .. 949 m -> 100 m steps (no 905m / 899m / 890m jitter)
        assertEquals("900m", RouteBarPresentationPolicy.formatDistance(949.0))
        assertEquals("900m", RouteBarPresentationPolicy.formatDistance(905.0))
        assertEquals("900m", RouteBarPresentationPolicy.formatDistance(899.0))
        assertEquals("900m", RouteBarPresentationPolicy.formatDistance(890.0))
        assertEquals("800m", RouteBarPresentationPolicy.formatDistance(840.0))
        assertEquals("500m", RouteBarPresentationPolicy.formatDistance(510.0))
        assertEquals("300m", RouteBarPresentationPolicy.formatDistance(300.0))

        // 75 m .. 274 m -> 50 m steps
        assertEquals("250m", RouteBarPresentationPolicy.formatDistance(255.0))
        assertEquals("200m", RouteBarPresentationPolicy.formatDistance(205.0))
        assertEquals("150m", RouteBarPresentationPolicy.formatDistance(145.0))
        assertEquals("100m", RouteBarPresentationPolicy.formatDistance(95.0))

        // Fine end-of-approach steps: 50m -> 20m -> 10m -> 0m
        assertEquals("50m", RouteBarPresentationPolicy.formatDistance(62.0))
        assertEquals("50m", RouteBarPresentationPolicy.formatDistance(40.0))
        assertEquals("20m", RouteBarPresentationPolicy.formatDistance(28.0))
        assertEquals("20m", RouteBarPresentationPolicy.formatDistance(18.0))
        assertEquals("10m", RouteBarPresentationPolicy.formatDistance(12.0))
        assertEquals("10m", RouteBarPresentationPolicy.formatDistance(5.0))
        assertEquals("0m", RouteBarPresentationPolicy.formatDistance(0.0))
    }

    @Test
    fun formattedDistancesAreMonotonicallyNonIncreasingAsVehicleApproaches() {
        var prevMeters = Double.MAX_VALUE
        var d = 60_000.0
        while (d >= 0.0) {
            val label = RouteBarPresentationPolicy.formatDistance(d)
            val parsed = parseMeters(label)
            assertTrue(
                parsed <= prevMeters,
                "Expected non-increasing distance at d=$d: got $label ($parsed) > $prevMeters",
            )
            prevMeters = parsed
            d -= 5.0
        }
    }

    @Test
    fun classifiesPointPoisAsRightSideCalloutsAndStretchesOnSpine() {
        fun item(type: CorridorItemType, lengthMeters: Double = 0.0) = CorridorTimelineItem(
            id = "${type.name}-$lengthMeters",
            type = type,
            label = type.name,
            routeDistanceMeters = 1_000.0,
            lengthMeters = lengthMeters,
        )

        // Point POIs -> dot on spine + triangle callout on the right
        assertTrue(RouteBarPresentationPolicy.isPointCallout(item(CorridorItemType.FUEL)))
        assertTrue(RouteBarPresentationPolicy.isPointCallout(item(CorridorItemType.PARKING)))
        assertTrue(RouteBarPresentationPolicy.isPointCallout(item(CorridorItemType.BORDER)))
        assertTrue(RouteBarPresentationPolicy.isPointCallout(item(CorridorItemType.TOLL, lengthMeters = 0.0)))
        assertTrue(RouteBarPresentationPolicy.isPointCallout(item(CorridorItemType.DIVERSION)))

        // Stretch events -> directly on the spine
        assertFalse(RouteBarPresentationPolicy.isPointCallout(item(CorridorItemType.TUNNEL, lengthMeters = 0.0)))
        assertFalse(RouteBarPresentationPolicy.isPointCallout(item(CorridorItemType.TUNNEL, lengthMeters = 1_200.0)))
        assertFalse(RouteBarPresentationPolicy.isPointCallout(item(CorridorItemType.TRAFFIC, lengthMeters = 800.0)))
        assertFalse(RouteBarPresentationPolicy.isPointCallout(item(CorridorItemType.CLOSED_LANE, lengthMeters = 500.0)))
        assertFalse(RouteBarPresentationPolicy.isPointCallout(item(CorridorItemType.CAR_TRAIN, lengthMeters = 18_000.0)))
        assertFalse(RouteBarPresentationPolicy.isPointCallout(item(CorridorItemType.FERRY, lengthMeters = 12_000.0)))
        assertFalse(RouteBarPresentationPolicy.isPointCallout(item(CorridorItemType.TOLL, lengthMeters = 6_000.0)))

        assertTrue(RouteBarPresentationPolicy.isStretchEvent(item(CorridorItemType.TUNNEL, lengthMeters = 1_200.0)))
        assertTrue(RouteBarPresentationPolicy.isStretchEvent(item(CorridorItemType.TOLL, lengthMeters = 6_000.0)))
        assertFalse(RouteBarPresentationPolicy.isStretchEvent(item(CorridorItemType.FUEL)))
        assertFalse(RouteBarPresentationPolicy.isStretchEvent(item(CorridorItemType.TOLL, lengthMeters = 0.0)))
    }

    @Test
    fun computeNodePlacementHidesPassedEventsImmediatelyAndClipsActiveStretches() {
        val fuel = CorridorTimelineItem(
            id = "fuel-1",
            type = CorridorItemType.FUEL,
            label = "Fuel",
            routeDistanceMeters = 1_000.0,
            lengthMeters = 0.0,
        )
        val tunnel = CorridorTimelineItem(
            id = "tunnel-1",
            type = CorridorItemType.TUNNEL,
            label = "Gotschnatunnel",
            routeDistanceMeters = 1_000.0,
            lengthMeters = 1_000.0,
        )

        // Point event ahead
        val fuelAhead = RouteBarPresentationPolicy.computeNodePlacement(
            item = fuel,
            startTrackDp = 120f,
            endTrackDp = 120f,
            currentRouteDistanceMeters = 500.0,
            viewBottomTrackDp = 50f,
            viewTopTrackDp = 300f,
            isScrolled = false,
        )
        assertTrue(fuelAhead.isVisible)
        assertEquals(120f, fuelAhead.anchorTrackDp)

        // Point event just passed -> immediately hidden
        val fuelPassed = RouteBarPresentationPolicy.computeNodePlacement(
            item = fuel,
            startTrackDp = 49f,
            endTrackDp = 49f,
            currentRouteDistanceMeters = 1_005.0,
            viewBottomTrackDp = 50f,
            viewTopTrackDp = 300f,
            isScrolled = false,
        )
        assertFalse(fuelPassed.isVisible)

        // Stretch event approaching
        val tunnelAhead = RouteBarPresentationPolicy.computeNodePlacement(
            item = tunnel,
            startTrackDp = 120f,
            endTrackDp = 180f,
            currentRouteDistanceMeters = 500.0,
            viewBottomTrackDp = 50f,
            viewTopTrackDp = 300f,
            isScrolled = false,
        )
        assertTrue(tunnelAhead.isVisible)
        assertEquals(120f, tunnelAhead.visibleStartDp)
        assertEquals(180f, tunnelAhead.visibleEndDp)
        assertTrue(tunnelAhead.anchorTrackDp in tunnelAhead.visibleStartDp..tunnelAhead.visibleEndDp)

        // Vehicle inside tunnel -> passed part clipped at vehicle arrow, icon stays anchored inside remaining stretch
        val insideTunnel = RouteBarPresentationPolicy.computeNodePlacement(
            item = tunnel,
            startTrackDp = 40f,
            endTrackDp = 95f,
            currentRouteDistanceMeters = 1_400.0,
            viewBottomTrackDp = 60f,
            viewTopTrackDp = 300f,
            isScrolled = false,
        )
        assertTrue(insideTunnel.isVisible)
        assertEquals(60f, insideTunnel.visibleStartDp)
        assertEquals(95f, insideTunnel.visibleEndDp)
        assertTrue(insideTunnel.anchorTrackDp in 60f..95f)

        // Immediately after exiting tunnel -> MUST disappear even if endTrackDp is near bottom margin
        val exitedTunnel = RouteBarPresentationPolicy.computeNodePlacement(
            item = tunnel,
            startTrackDp = 10f,
            endTrackDp = 62f,
            currentRouteDistanceMeters = 2_001.0,
            viewBottomTrackDp = 60f,
            viewTopTrackDp = 300f,
            isScrolled = false,
        )
        assertFalse(exitedTunnel.isVisible)

        // Scrolled past bottom while inspecting route ahead
        val scrolledPast = RouteBarPresentationPolicy.computeNodePlacement(
            item = tunnel,
            startTrackDp = 10f,
            endTrackDp = 55f,
            currentRouteDistanceMeters = 500.0,
            viewBottomTrackDp = 60f,
            viewTopTrackDp = 300f,
            isScrolled = true,
        )
        assertFalse(scrolledPast.isVisible)
    }

    @Test
    fun formatsTurnDistanceWithRoundedSteps() {
        assertEquals("18.7 km", RouteBarPresentationPolicy.formatTurnDistance(18_740.0))
        assertEquals("1.0 km", RouteBarPresentationPolicy.formatTurnDistance(1_000.0))
        assertEquals("1.0 km", RouteBarPresentationPolicy.formatTurnDistance(950.0))
        assertEquals("900 m", RouteBarPresentationPolicy.formatTurnDistance(949.0))
        assertEquals("500 m", RouteBarPresentationPolicy.formatTurnDistance(540.0))
        assertEquals("100 m", RouteBarPresentationPolicy.formatTurnDistance(120.0))
        assertEquals("100 m", RouteBarPresentationPolicy.formatTurnDistance(96.0))
        assertEquals("90 m", RouteBarPresentationPolicy.formatTurnDistance(94.0))
        assertEquals("70 m", RouteBarPresentationPolicy.formatTurnDistance(74.0))
        assertEquals("20 m", RouteBarPresentationPolicy.formatTurnDistance(15.0))
        assertEquals("10 m", RouteBarPresentationPolicy.formatTurnDistance(8.0))
        assertEquals("", RouteBarPresentationPolicy.formatTurnDistance(4.9))
        assertEquals("", RouteBarPresentationPolicy.formatTurnDistance(0.0))
    }

    private fun parseMeters(label: String): Double = when {
        label.endsWith("km") -> label.removeSuffix("km").toDouble() * 1_000.0
        label.endsWith("m") -> label.removeSuffix("m").toDouble()
        else -> error("Unexpected label: $label")
    }
}
