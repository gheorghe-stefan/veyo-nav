package com.veyo.nav.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CorridorTimelineBuilderTest {

    private val builder = CorridorTimelineBuilder()

    @Test
    fun `sorts upcoming items ascending by route distance with deterministic id tie-breaker`() {
        val items = listOf(
            CorridorTimelineItem(
                id = "tunnel-gotthard",
                type = CorridorItemType.TUNNEL,
                routeDistanceMeters = 45_000.0,
                label = "Gotthard Tunnel",
            ),
            CorridorTimelineItem(
                id = "parking-b",
                type = CorridorItemType.PARKING,
                routeDistanceMeters = 12_000.0,
                label = "Rest Area B",
            ),
            CorridorTimelineItem(
                id = "parking-a",
                type = CorridorItemType.PARKING,
                routeDistanceMeters = 12_000.0,
                label = "Rest Area A",
            ),
            CorridorTimelineItem(
                id = "toll-chiasso",
                type = CorridorItemType.TOLL,
                routeDistanceMeters = 80_000.0,
                label = "Chiasso Toll",
            ),
        )

        val result = builder.build(
            currentRouteDistanceMeters = 10_000.0,
            items = items,
            config = CorridorTimelineConfig(lookaheadMeters = 100_000.0),
        )

        assertEquals(
            listOf("parking-a", "parking-b", "tunnel-gotthard", "toll-chiasso"),
            result.map { it.id },
        )
    }

    @Test
    fun `filters items outside current distance and lookahead threshold inclusively`() {
        val items = listOf(
            CorridorTimelineItem(
                id = "behind",
                type = CorridorItemType.PARKING,
                routeDistanceMeters = 9_999.9,
                label = "Passed Parking",
            ),
            CorridorTimelineItem(
                id = "at-current",
                type = CorridorItemType.TRAFFIC,
                routeDistanceMeters = 10_000.0,
                label = "Congestion Start",
            ),
            CorridorTimelineItem(
                id = "within",
                type = CorridorItemType.BORDER,
                routeDistanceMeters = 35_000.0,
                label = "CH -> IT Border",
            ),
            CorridorTimelineItem(
                id = "at-threshold",
                type = CorridorItemType.TOLL,
                routeDistanceMeters = 60_000.0,
                label = "Toll Plaza",
            ),
            CorridorTimelineItem(
                id = "beyond",
                type = CorridorItemType.TUNNEL,
                routeDistanceMeters = 60_000.1,
                label = "Distant Tunnel",
            ),
        )

        val result = builder.build(
            currentRouteDistanceMeters = 10_000.0,
            items = items,
            config = CorridorTimelineConfig(lookaheadMeters = 50_000.0),
        )

        assertEquals(listOf("at-current", "within", "at-threshold"), result.map { it.id })
    }

    @Test
    fun `filters items by enabled corridor types`() {
        val items = listOf(
            CorridorTimelineItem("border-1", CorridorItemType.BORDER, 15_000.0, "Border"),
            CorridorTimelineItem("toll-1", CorridorItemType.TOLL, 20_000.0, "Toll"),
            CorridorTimelineItem("tunnel-1", CorridorItemType.TUNNEL, 25_000.0, "Tunnel"),
            CorridorTimelineItem("parking-1", CorridorItemType.PARKING, 30_000.0, "Parking"),
            CorridorTimelineItem("traffic-1", CorridorItemType.TRAFFIC, 35_000.0, "Traffic"),
        )

        val config = CorridorTimelineConfig(
            lookaheadMeters = 50_000.0,
            enabledTypes = setOf(CorridorItemType.BORDER, CorridorItemType.TUNNEL, CorridorItemType.TRAFFIC),
        )

        val result = builder.build(
            currentRouteDistanceMeters = 0.0,
            items = items,
            config = config,
        )

        assertEquals(listOf("border-1", "tunnel-1", "traffic-1"), result.map { it.id })
    }

    @Test
    fun `returns empty list when no types are enabled`() {
        val items = listOf(
            CorridorTimelineItem("toll-1", CorridorItemType.TOLL, 5_000.0, "Toll"),
        )

        val result = builder.build(
            currentRouteDistanceMeters = 0.0,
            items = items,
            config = CorridorTimelineConfig(lookaheadMeters = 10_000.0, enabledTypes = emptySet()),
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun `rejects negative current route distance or negative lookahead`() {
        assertThrows(IllegalArgumentException::class.java) {
            CorridorTimelineConfig(lookaheadMeters = -1.0)
        }

        assertThrows(IllegalArgumentException::class.java) {
            builder.build(
                currentRouteDistanceMeters = -10.0,
                items = emptyList(),
                config = CorridorTimelineConfig(lookaheadMeters = 10_000.0),
            )
        }
    }

    @Test
    fun `adaptive window tightens horizon when dense and expands when sparse`() {
        val denseItems = (1..8).map { i ->
            CorridorTimelineItem("ev-$i", CorridorItemType.FUEL, i * 2_000.0, "Station $i")
        }

        val denseWindow = builder.buildAdaptiveWindow(
            currentRouteDistanceMeters = 0.0,
            scrollOffsetMeters = 0.0,
            totalRouteLengthMeters = 150_000.0,
            items = denseItems,
            maxVisibleItems = 5,
            minHorizonMeters = 5_000.0,
            maxHorizonMeters = 150_000.0,
        )
        assertEquals(5, denseWindow.items.size)
        assertEquals("ev-5", denseWindow.items.last().id)
        // Tightened around 5th event at 10km (~11.8km), NOT 150km
        assertTrue(denseWindow.horizonMeters in 10_000.0..15_000.0)

        val sparseItems = listOf(
            CorridorTimelineItem("b-1", CorridorItemType.BORDER, 30_000.0, "Border"),
            CorridorTimelineItem("t-1", CorridorItemType.TUNNEL, 110_000.0, "Tunnel"),
        )
        val sparseWindow = builder.buildAdaptiveWindow(
            currentRouteDistanceMeters = 0.0,
            scrollOffsetMeters = 0.0,
            totalRouteLengthMeters = 150_000.0,
            items = sparseItems,
            maxVisibleItems = 5,
            minHorizonMeters = 5_000.0,
            maxHorizonMeters = 150_000.0,
        )
        assertEquals(2, sparseWindow.items.size)
        assertEquals(150_000.0, sparseWindow.horizonMeters, 1e-6)
    }

    @Test
    fun `adaptive window scrolls forward only and never scrolls backward behind vehicle`() {
        val items = listOf(
            CorridorTimelineItem("e1", CorridorItemType.FUEL, 5_000.0, "Early"),
            CorridorTimelineItem("e2", CorridorItemType.TOLL, 25_000.0, "Mid"),
            CorridorTimelineItem("e3", CorridorItemType.TUNNEL, 60_000.0, "Late"),
        )

        // Attempt to scroll backward (-10 km) -> clamped to current distance (10 km)
        val clampedBack = builder.buildAdaptiveWindow(
            currentRouteDistanceMeters = 10_000.0,
            scrollOffsetMeters = -10_000.0,
            totalRouteLengthMeters = 100_000.0,
            items = items,
        )
        assertEquals(10_000.0, clampedBack.windowStartMeters, 1e-6)
        assertEquals(listOf("e2", "e3"), clampedBack.items.map { it.id })

        // Scroll forward by 20 km (to 30 km) -> reveals only e3 ahead
        val scrolledForward = builder.buildAdaptiveWindow(
            currentRouteDistanceMeters = 10_000.0,
            scrollOffsetMeters = 20_000.0,
            totalRouteLengthMeters = 100_000.0,
            items = items,
        )
        assertEquals(30_000.0, scrolledForward.windowStartMeters, 1e-6)
        assertEquals(listOf("e3"), scrolledForward.items.map { it.id })
    }

    @Test
    fun `sliding window reachesDestination is true only when finish enters the window`() {
        val items = listOf(
            CorridorTimelineItem("t1", CorridorItemType.TUNNEL, 12_000.0, "Tunnel"),
            CorridorTimelineItem("f1", CorridorItemType.FUEL, 58_000.0, "Fuel"),
        )

        // 68 km route with 25 km sliding window: at start (0..25 km), end is NOT in window
        val atStart = builder.buildAdaptiveWindow(
            currentRouteDistanceMeters = 0.0,
            scrollOffsetMeters = 0.0,
            totalRouteLengthMeters = 68_000.0,
            items = items,
            maxHorizonMeters = 25_000.0,
        )
        assertEquals(false, atStart.reachesDestination)
        assertEquals(25_000.0, atStart.horizonMeters, 1e-6)

        // Scrolled halfway (20..45 km): end still NOT in window
        val atMid = builder.buildAdaptiveWindow(
            currentRouteDistanceMeters = 0.0,
            scrollOffsetMeters = 20_000.0,
            totalRouteLengthMeters = 68_000.0,
            items = items,
            maxHorizonMeters = 25_000.0,
        )
        assertEquals(false, atMid.reachesDestination)

        // Scrolled to end (43..68 km): end IS in window and full 25 km width is preserved
        val atEnd = builder.buildAdaptiveWindow(
            currentRouteDistanceMeters = 0.0,
            scrollOffsetMeters = 48_000.0,
            totalRouteLengthMeters = 68_000.0,
            items = items,
            maxHorizonMeters = 25_000.0,
        )
        assertEquals(true, atEnd.reachesDestination)
        assertEquals(43_000.0, atEnd.windowStartMeters, 1e-6)
        assertEquals(25_000.0, atEnd.horizonMeters, 1e-6)
    }

    @Test
    fun `continuous track guarantees minimum spacing for dense cluster and compresses long empty gaps`() {
        val items = listOf(
            CorridorTimelineItem("c1", CorridorItemType.FUEL, 5_000.0, "Fuel 1"),
            CorridorTimelineItem("c2", CorridorItemType.PARKING, 5_300.0, "Parking 1"),
            CorridorTimelineItem("c3", CorridorItemType.BORDER, 5_600.0, "Border"),
            CorridorTimelineItem("far", CorridorItemType.TUNNEL, 105_600.0, "Far Tunnel", lengthMeters = 6_000.0),
        )

        val track = builder.buildContinuousTrack(
            totalRouteLengthMeters = 120_000.0,
            items = items,
            minEventSpacingDp = 44.0,
            logScaleDp = 28.0,
            maxGapDp = 130.0,
            gapHintThresholdMeters = 15_000.0,
        )

        assertEquals(4, track.nodes.size)
        // Dense 300 m cluster gets at least 44 dp spacing between consecutive icons
        val gap12 = track.nodes[1].startPositionDp - track.nodes[0].startPositionDp
        val gap23 = track.nodes[2].startPositionDp - track.nodes[1].startPositionDp
        assertTrue(gap12 >= 44.0, "Expected gap12 >= 44dp, was $gap12")
        assertTrue(gap23 >= 44.0, "Expected gap23 >= 44dp, was $gap23")

        // 100 km empty stretch compresses to <= 130 dp and emits a gap hint
        val longGap = track.nodes[3].startPositionDp - track.nodes[2].startPositionDp
        assertTrue(longGap <= 130.0 && longGap >= 110.0, "Expected compressed gap in [110, 130], was $longGap")
        assertEquals(1, track.gapHints.size)
        assertEquals(100_000.0, track.gapHints.first().distanceMeters, 1e-6)

        // Monotonic round-trip conversion across events and empty stretches
        val testDistances = listOf(0.0, 2_500.0, 5_000.0, 5_300.0, 5_600.0, 50_000.0, 105_600.0, 120_000.0)
        var prevDp = -1.0
        for (d in testDistances) {
            val dp = track.distanceToTrackDp(d)
            assertTrue(dp >= prevDp, "Expected monotonic dp at $d m")
            prevDp = dp
            val roundTrip = track.trackDpToDistanceMeters(dp)
            assertEquals(d, roundTrip, 1.0)
        }
    }
}
