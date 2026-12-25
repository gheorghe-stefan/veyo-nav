package com.veyo.nav.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class M5DomainTest {

    @Test
    fun `voice guidance 3-state mode filters priorities and cycles cleanly`() {
        assertEquals(VoiceGuidanceMode.ALERTS_ONLY, VoiceGuidanceMode.FULL.next())
        assertEquals(VoiceGuidanceMode.MUTED, VoiceGuidanceMode.ALERTS_ONLY.next())
        assertEquals(VoiceGuidanceMode.FULL, VoiceGuidanceMode.MUTED.next())

        assertTrue(VoiceGuidanceMode.FULL.shouldSpeak(GuidancePriority.LOW))
        assertTrue(VoiceGuidanceMode.FULL.shouldSpeak(GuidancePriority.NORMAL))

        assertFalse(VoiceGuidanceMode.ALERTS_ONLY.shouldSpeak(GuidancePriority.LOW))
        assertFalse(VoiceGuidanceMode.ALERTS_ONLY.shouldSpeak(GuidancePriority.NORMAL))
        assertTrue(VoiceGuidanceMode.ALERTS_ONLY.shouldSpeak(GuidancePriority.HIGH))
        assertTrue(VoiceGuidanceMode.ALERTS_ONLY.shouldSpeak(GuidancePriority.CRITICAL))

        assertFalse(VoiceGuidanceMode.MUTED.shouldSpeak(GuidancePriority.CRITICAL))
    }

    @Test
    fun `tight proximity filters off-highway fuel stations requiring detours`() {
        val start = GeoPoint(47.3860, 9.5178)
        val end = GeoPoint(47.4160, 9.5178) // ~3.3km north highway
        val route = Route(
            id = "highway-route",
            geometry = listOf(start, end),
            totalDistanceMeters = 3_300.0,
            estimatedDurationSeconds = 110L,
            steps = listOf(
                RouteStep(0.0, 3_300.0, ManeuverType.STRAIGHT, "A13", speedLimitKmh = 120),
            ),
        )

        val onHighwayFuel = CorridorLandmark(
            id = "fuel-on-highway",
            type = CorridorItemType.FUEL,
            location = RouteGeometry.offsetPointMeters(start, northMeters = 1_500.0, eastMeters = 80.0),
            label = "On-Highway Service Fuel",
        )
        val detourFuel = CorridorLandmark(
            id = "fuel-detour",
            type = CorridorItemType.FUEL,
            location = RouteGeometry.offsetPointMeters(start, northMeters = 1_500.0, eastMeters = 700.0),
            label = "Town Detour Fuel",
        )

        val projector = CorridorEventProjector()
        val tight = projector.projectOntoRoute(
            route = route,
            landmarks = listOf(onHighwayFuel, detourFuel),
            proximityPreset = CorridorProximityPreset.TIGHT,
        )
        assertEquals(listOf("fuel-on-highway"), tight.map { it.id })

        val wide = projector.projectOntoRoute(
            route = route,
            landmarks = listOf(onHighwayFuel, detourFuel),
            proximityPreset = CorridorProximityPreset.WIDE,
        )
        assertEquals(2, wide.size)
    }

    @Test
    fun `car train and ferry landmarks format terminal names in driving direction`() {
        val vereina = CorridorLandmark(
            id = "train-vereina",
            type = CorridorItemType.CAR_TRAIN,
            location = GeoPoint(46.810, 9.980),
            label = "Autoverlad Vereina",
            lengthMeters = 19_100.0,
            sideATerminalName = "Klosters",
            sideBTerminalName = "Susch",
            sideABearingFromLocationDegrees = 135.0, // SE: Klosters -> Susch
        )
        val southEastRoute = Route(
            id = "se",
            geometry = listOf(GeoPoint(46.860, 9.900), GeoPoint(46.750, 10.070)),
            totalDistanceMeters = 19_000.0,
            estimatedDurationSeconds = 1_100L,
            steps = emptyList(),
        )
        val northWestRoute = Route(
            id = "nw",
            geometry = listOf(GeoPoint(46.750, 10.070), GeoPoint(46.860, 9.900)),
            totalDistanceMeters = 19_000.0,
            estimatedDurationSeconds = 1_100L,
            steps = emptyList(),
        )

        val projector = CorridorEventProjector(maxLateralDistanceMeters = 2_000.0)
        val seItem = projector.projectOntoRoute(southEastRoute, listOf(vereina)).single()
        val nwItem = projector.projectOntoRoute(northWestRoute, listOf(vereina)).single()

        assertEquals("Autoverlad Vereina (Klosters → Susch)", seItem.label)
        assertEquals("Autoverlad Vereina (Susch → Klosters)", nwItem.label)
    }

    @Test
    fun `elevation profile computes ascent and flags steep camper grades`() {
        val profile = RouteElevationProfile.fromRawAltitudes(
            distancesMeters = listOf(0.0, 1_000.0, 2_000.0),
            altitudesMeters = listOf(450.0, 550.0, 560.0), // 10% climb on first km!
        )
        assertNotNull(profile)
        assertEquals(110.0, profile!!.totalAscentMeters, 1e-6)
        assertEquals(10.0, profile.maxGradePercent, 1e-6)
        assertTrue(profile.hasSteepCamperGrade)
    }

    @Test
    fun `route geometry slices highlighted stretch and samples per-section avoidance points`() {
        val p0 = GeoPoint(47.3800, 9.5200)
        val p1 = RouteGeometry.offsetPointMeters(p0, northMeters = 2_000.0, eastMeters = 0.0)
        val p2 = RouteGeometry.offsetPointMeters(p1, northMeters = 4_000.0, eastMeters = 0.0)
        val route = Route(
            id = "stretch-route",
            geometry = listOf(p0, p1, p2),
            totalDistanceMeters = 6_000.0,
            estimatedDurationSeconds = 240L,
            steps = emptyList(),
        )
        val tollStretch = CorridorTimelineItem(
            id = "toll-1",
            type = CorridorItemType.TOLL,
            routeDistanceMeters = 1_000.0,
            label = "AT Toll: A14",
            location = RouteGeometry.sampleAlongRoute(route, 1_000.0).location,
            lengthMeters = 3_000.0,
        )

        val sliced = RouteGeometry.slicePolyline(route, tollStretch.routeDistanceMeters, tollStretch.lengthMeters)
        assertTrue(sliced.size >= 3) // start + intermediate vertex p1 + end
        assertEquals(3_000.0, RouteGeometry.polylineLengthMeters(sliced), 15.0)

        val mid = RouteGeometry.midpointOfStretch(route, tollStretch)
        val expectedMid = RouteGeometry.sampleAlongRoute(route, 2_500.0).location
        assertEquals(expectedMid.latitude, mid.latitude, 1e-5)

        val avoidPts = RouteGeometry.avoidanceSamplePoints(route, tollStretch, maxSamples = 3)
        assertEquals(3, avoidPts.size)
        assertTrue(CorridorItemType.TOLL.isRouteDecisionSection)
        assertTrue(CorridorItemType.CAR_TRAIN.isRouteDecisionSection)
        assertTrue(CorridorItemType.FERRY.isRouteDecisionSection)
        assertTrue(CorridorItemType.TUNNEL.isRouteDecisionSection)
        assertFalse(CorridorItemType.FUEL.isRouteDecisionSection)
        assertFalse(CorridorItemType.PARKING.isRouteDecisionSection)
    }

    @Test
    fun `smart corridor scroll skips empty stretches rapidly and brakes at next event`() {
        val builder = CorridorTimelineBuilder()
        val farEvent = CorridorTimelineItem(
            id = "far-tunnel",
            type = CorridorItemType.TUNNEL,
            routeDistanceMeters = 90_000.0,
            label = "Gotthard Tunnel",
            lengthMeters = 16_900.0,
        )

        // Over an empty stretch, a 5 km scroll gesture accelerates 5x -> 25 km jump (never overshooting 90 km)
        val fastJump = builder.computeSmartScrollOffset(
            currentRouteDistanceMeters = 0.0,
            currentScrollOffsetMeters = 0.0,
            deltaMeters = 5_000.0,
            totalRouteLengthMeters = 150_000.0,
            items = listOf(farEvent),
            currentVisibleCount = 0,
            currentHorizonMeters = 50_000.0,
        )
        assertEquals(25_000.0, fastJump, 1e-6)

        // When approaching an unseen event beyond the visible window, 5x boost brakes cleanly right as it enters
        val braked = builder.computeSmartScrollOffset(
            currentRouteDistanceMeters = 0.0,
            currentScrollOffsetMeters = 70_000.0,
            deltaMeters = 10_000.0,
            totalRouteLengthMeters = 150_000.0,
            items = listOf(farEvent),
            currentVisibleCount = 0,
            currentHorizonMeters = 15_000.0,
        )
        assertTrue(braked < farEvent.routeDistanceMeters)
        assertTrue(braked >= 85_000.0)

        // When 1 event is ALREADY visible inside the window, scrolling continues smoothly past it to the finish!
        val pastVisible = builder.computeSmartScrollOffset(
            currentRouteDistanceMeters = 0.0,
            currentScrollOffsetMeters = 80_000.0,
            deltaMeters = 10_000.0,
            totalRouteLengthMeters = 150_000.0,
            items = listOf(farEvent),
            currentVisibleCount = 1,
            currentHorizonMeters = 70_000.0,
        )
        assertTrue(pastVisible > farEvent.routeDistanceMeters)

        // Over a dense section (>= 2 visible items), scroll stays precise 1x
        val precise = builder.computeSmartScrollOffset(
            currentRouteDistanceMeters = 0.0,
            currentScrollOffsetMeters = 10_000.0,
            deltaMeters = 2_000.0,
            totalRouteLengthMeters = 150_000.0,
            items = listOf(farEvent),
            currentVisibleCount = 3,
            currentHorizonMeters = 30_000.0,
        )
        assertEquals(12_000.0, precise, 1e-6)
    }

    @Test
    fun `corridorBoundingBoxes chunks a long European route into TomTom-safe bounding boxes`() {
        val start = GeoPoint(47.386, 9.518)
        val end = RouteGeometry.offsetPointMeters(start, northMeters = 260_000.0, eastMeters = 40_000.0)
        val route = Route(
            id = "long-eu-route",
            geometry = listOf(start, end),
            totalDistanceMeters = RouteGeometry.distanceMeters(start, end),
            estimatedDurationSeconds = 10_800L,
            steps = emptyList(),
        )
        val boxes = RouteGeometry.corridorBoundingBoxes(route, chunkLengthMeters = 65_000.0)
        assertTrue(boxes.size >= 4)
        boxes.forEach { box ->
            assertTrue(box.northEast.latitude > box.southWest.latitude)
            assertTrue(box.northEast.longitude > box.southWest.longitude)
        }
    }

    @Test
    fun `elevation profile interpolates flat across tunnels so overhead mountain peaks do not create fake climbs`() {
        // Simulates Pfändertunnel: flat 420m valley -> 794m mountain overhead inside 6.7km tunnel -> 430m valley
        val distances = listOf(0.0, 10_000.0, 19_800.0, 22_000.0, 24_000.0, 26_900.0, 35_000.0)
        val rawDemAltitudes = listOf(415.0, 420.0, 422.0, 794.0, 680.0, 430.0, 435.0)
        val tunnelSpan = 20_000.0..26_700.0

        val rawWithoutFix = RouteElevationProfile.fromRawAltitudes(distances, rawDemAltitudes)!!
        assertTrue(rawWithoutFix.maxAltitudeMeters > 700.0)
        assertTrue(rawWithoutFix.hasSteepCamperGrade)

        val tunnelAware = RouteElevationProfile.fromRawAltitudes(
            distancesMeters = distances,
            altitudesMeters = rawDemAltitudes,
            tunnelSpans = listOf(tunnelSpan),
        )!!
        assertTrue(tunnelAware.maxAltitudeMeters <= 436.0)
        assertFalse(tunnelAware.hasSteepCamperGrade)
        assertTrue(tunnelAware.maxGradePercent < 1.0)
    }

    @Test
    fun `elevation profile smooths SRTM hillside pixel jitter so gentle 5 percent road does not show fake 12 percent spikes`() {
        // 3.5 km hillside descent at true 5% grade (575m -> 400m) sampled every 100m
        // with realistic ±9m SRTM embankment noise (which previously spiked to 14%+!)
        val distances = (0..35).map { it * 100.0 }
        val noisePattern = listOf(0.0, 8.0, -7.0, 5.0, -9.0, 6.0, -4.0, 7.0, -6.0)
        val rawNoisyAltitudes = distances.mapIndexed { i, d ->
            val trueAlt = 575.0 - d * 0.05
            trueAlt + noisePattern[i % noisePattern.size]
        }

        val profile = RouteElevationProfile.fromRawAltitudes(distances, rawNoisyAltitudes)!!
        assertFalse(
            profile.hasSteepCamperGrade,
            "Expected smoothed 5% hillside descent to stay below 8%, got ${profile.maxGradePercent}%",
        )
        assertTrue(profile.maxGradePercent in 3.5..7.5, "Actual max grade was ${profile.maxGradePercent}%")
    }

    @Test
    fun `coordinate parser accepts decimal lat lon formats and rejects invalid coordinates`() {
        val comma = CoordinateParser.parse("47.5031, 9.7471")
        assertNotNull(comma)
        assertEquals(47.5031, comma!!.latitude, 1e-6)
        assertEquals(9.7471, comma.longitude, 1e-6)

        val space = CoordinateParser.parse("47.386051 9.517826")
        assertNotNull(space)
        assertEquals(47.386051, space!!.latitude, 1e-6)

        val hemisphere = CoordinateParser.parse("46.8508°N, 9.5320°E")
        assertNotNull(hemisphere)
        assertEquals(46.8508, hemisphere!!.latitude, 1e-6)

        val southernWest = CoordinateParser.parse("33.8688°S 70.6693°W")
        assertNotNull(southernWest)
        assertEquals(-33.8688, southernWest!!.latitude, 1e-6)
        assertEquals(-70.6693, southernWest.longitude, 1e-6)

        assertEquals(null, CoordinateParser.parse("95.0, 9.5"))
        assertEquals(null, CoordinateParser.parse("Bahnhofstrasse 12, Zurich"))
    }
}
