package com.veyo.nav.data

import com.veyo.nav.data.environment.OpenMeteoWeatherProvider
import com.veyo.nav.data.environment.SwissOpenDataCrossingScheduleProvider
import com.veyo.nav.data.poi.InMemoryPoiRepository
import com.veyo.nav.data.poi.TomTomReverseGeocoder
import com.veyo.nav.data.poi.TomTomSearchPoiRepository
import com.veyo.nav.data.routing.ValhallaOnlineRoutingEngine
import com.veyo.nav.data.session.AtomicFileSessionRepository
import com.veyo.nav.data.traffic.TomTomTrafficProvider
import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.CorridorProximityPreset
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.NavigationSessionSnapshot
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.RouteOptimization
import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.model.VoiceGuidanceMode
import com.veyo.nav.domain.model.Waypoint
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class M5DataTest {

    @Test
    fun `valhalla trace parser dynamically extracts borders, tunnels, tolls, car trains, and ferries`() {
        val router = ValhallaOnlineRoutingEngine()
        val shape = listOf(
            GeoPoint(47.38, 9.52),
            GeoPoint(47.45, 9.64),
            GeoPoint(47.50, 9.75),
            GeoPoint(47.55, 9.75),
            GeoPoint(47.60, 9.42),
        )
        val traceJson = """
            {
              "admins": [{"country_code": "CH"}, {"country_code": "AT"}],
              "edges": [
                {"length": 1.0, "begin_shape_index": 0, "end_shape_index": 1, "toll": false, "tunnel": false, "use": "road", "end_node": {"admin_index": 0}},
                {"length": 1.2, "begin_shape_index": 1, "end_shape_index": 2, "toll": true, "tunnel": true, "use": "road", "names": ["Pfändertunnel"], "end_node": {"admin_index": 1}},
                {"length": 19.1, "begin_shape_index": 2, "end_shape_index": 3, "toll": false, "tunnel": false, "use": "rail_ferry", "names": ["Autoverlad Vereina"], "end_node": {"admin_index": 0}},
                {"length": 11.5, "begin_shape_index": 3, "end_shape_index": 4, "toll": false, "tunnel": false, "use": "ferry", "names": ["Romanshorn - Friedrichshafen"], "end_node": {"admin_index": 0}}
              ]
            }
        """.trimIndent()

        val items = router.parseDynamicCorridorFromTrace(traceJson, shape)
        val types = items.map { it.type }.toSet()

        assertTrue(CorridorItemType.BORDER in types)
        assertTrue(CorridorItemType.TUNNEL in types)
        assertTrue(CorridorItemType.TOLL in types)
        assertTrue(CorridorItemType.CAR_TRAIN in types)
        assertTrue(CorridorItemType.FERRY in types)

        val border = items.first { it.type == CorridorItemType.BORDER }
        assertEquals("CH", border.fromCountryCode)
        assertEquals("AT", border.toCountryCode)
    }

    @Test
    fun `open-meteo parser interprets temperature, wind, and precipitation`() {
        val provider = OpenMeteoWeatherProvider()
        val json = """{"current":{"temperature_2m":4.5,"wind_speed_10m":18.2,"weather_code":73}}"""

        val snapshot = provider.parseResponse(json)
        assertNotNull(snapshot)
        assertEquals(4.5, snapshot!!.temperatureCelsius, 1e-6)
        assertEquals("Snow", snapshot.conditionLabel)
        assertTrue(snapshot.isPrecipitation)
    }

    @Test
    fun `session repository persists voice mode, proximity preset, and pan POI categories`(
        @TempDir tempDir: File,
    ) = runTest {
        val repo = AtomicFileSessionRepository(File(tempDir, "m5_session.properties"))
        val snapshot = NavigationSessionSnapshot(
            origin = GeoPoint(47.386, 9.518),
            voiceGuidanceMode = VoiceGuidanceMode.ALERTS_ONLY,
            corridorProximity = CorridorProximityPreset.TIGHT,
            panPoiCategories = setOf(PoiCategory.CAMPING, PoiCategory.FUEL),
        )

        repo.save(snapshot)
        val restored = repo.load()

        assertEquals(VoiceGuidanceMode.ALERTS_ONLY, restored?.voiceGuidanceMode)
        assertEquals(CorridorProximityPreset.TIGHT, restored?.corridorProximity)
        assertEquals(setOf(PoiCategory.CAMPING, PoiCategory.FUEL), restored?.panPoiCategories)
    }

    @Test
    fun `swiss opendata crossing schedule parses live ferry departure time`() {
        val provider = SwissOpenDataCrossingScheduleProvider()
        val json = """
            {
              "stationboard": [
                {
                  "category": "FAE",
                  "number": "3810",
                  "to": "Friedrichshafen Fähre",
                  "stop": { "departure": "2026-12-26T09:22:00+0100" }
                }
              ]
            }
        """.trimIndent()

        val next = provider.parseStationboard(json, CorridorItemType.FERRY, "Friedrichshafen")
        assertNotNull(next)
        assertEquals("09:22", next!!.departureTimeLocal)
        assertEquals("FAE3810", next.lineLabel)
    }

    @Test
    fun `valhalla trace parser merges multi-edge ferries and splits tolls per country with road names`() {
        val router = ValhallaOnlineRoutingEngine()
        val shape = listOf(
            GeoPoint(47.38, 9.52),
            GeoPoint(47.42, 9.58),
            GeoPoint(47.46, 9.65),
            GeoPoint(47.55, 9.40),
            GeoPoint(47.65, 9.48),
        )
        val traceJson = """
            {
              "admins": [{"country_code": "CH"}, {"country_code": "AT"}],
              "edges": [
                {"length": 3.0, "begin_shape_index": 0, "end_shape_index": 1, "toll": true, "tunnel": false, "use": "road", "names": ["A13"], "end_node": {"admin_index": 0}},
                {"length": 4.0, "begin_shape_index": 1, "end_shape_index": 2, "toll": true, "tunnel": false, "use": "road", "names": ["A14"], "end_node": {"admin_index": 1}},
                {"length": 5.0, "begin_shape_index": 2, "end_shape_index": 3, "toll": false, "tunnel": false, "use": "ferry", "names": ["Romanshorn - Friedrichshafen"], "end_node": {"admin_index": 0}},
                {"length": 6.5, "begin_shape_index": 3, "end_shape_index": 4, "toll": false, "tunnel": false, "use": "ferry", "end_node": {"admin_index": 0}}
              ]
            }
        """.trimIndent()

        val items = router.parseDynamicCorridorFromTrace(traceJson, shape)
        val tolls = items.filter { it.type == CorridorItemType.TOLL }
        val ferries = items.filter { it.type == CorridorItemType.FERRY }

        assertEquals(2, tolls.size)
        assertEquals("CH Toll / Vignette: A13", tolls[0].label)
        assertEquals("AT Toll / Vignette: A14", tolls[1].label)

        assertEquals(1, ferries.size)
        assertEquals(11_500.0, ferries.single().lengthMeters, 1e-6)
        assertEquals("Car Ferry: Romanshorn - Friedrichshafen", ferries.single().label)
    }

    @Test
    fun `valhalla payload sets shortest flag only when SHORTEST optimization is requested and session persists it`(
        @TempDir tempDir: File,
    ) = runTest {
        val router = ValhallaOnlineRoutingEngine()
        val waypoints = listOf(
            Waypoint(GeoPoint(47.386, 9.518), "Home"),
            Waypoint(GeoPoint(47.503, 9.747), "Bregenz"),
        )
        val fastestJson = router.buildRequestPayload(
            RouteRequest(
                vehicleProfile = VehicleProfile.defaultCar(),
                waypoints = waypoints,
                optimization = RouteOptimization.FASTEST,
            ),
        )
        val shortestJson = router.buildRequestPayload(
            RouteRequest(
                vehicleProfile = VehicleProfile.defaultCar(),
                waypoints = waypoints,
                optimization = RouteOptimization.SHORTEST,
            ),
        )

        assertTrue("\"shortest\":true" !in fastestJson)
        assertTrue("\"shortest\":true" in shortestJson)

        val repo = AtomicFileSessionRepository(File(tempDir, "opt_session.properties"))
        repo.save(
            NavigationSessionSnapshot(
                origin = GeoPoint(47.386, 9.518),
                routeOptimization = RouteOptimization.SHORTEST,
                isLiveNavigationActive = true,
            ),
        )
        val restored = repo.load()
        assertEquals(RouteOptimization.SHORTEST, restored?.routeOptimization)
        assertEquals(true, restored?.isLiveNavigationActive)
    }

    @Test
    fun `tomtom traffic, search, reverse geocode parsers and key persistence work cleanly`(
        @TempDir tempDir: File,
    ) = runTest {
        val trafficProvider = TomTomTrafficProvider(apiKeyProvider = { "test-key" })
        val trafficJson = """
            {
              "incidents": [
                {
                  "type": "Feature",
                  "geometry": {"type": "LineString", "coordinates": [[9.68, 47.49], [9.72, 47.51]]},
                  "properties": {
                    "id": "inc-1",
                    "iconCategory": 8,
                    "magnitudeOfDelay": 4,
                    "length": 1800,
                    "delay": 900,
                    "roadNumbers": ["A14"],
                    "from": "Pfändertunnel",
                    "events": [{"description": "Road closed due to tunnel maintenance"}]
                  }
                }
              ]
            }
        """.trimIndent()
        val parsedIncidents = trafficProvider.parseIncidentsResponse(trafficJson)
        assertEquals(1, parsedIncidents.size)
        assertEquals("Road Closed", parsedIncidents.single().categoryLabel)
        assertEquals(2, parsedIncidents.single().geometry.size)
        assertTrue(parsedIncidents.single().isPersistentHazard)
        assertTrue("A14" in parsedIncidents.single().description)

        val geocoder = TomTomReverseGeocoder(apiKeyProvider = { "test-key" })
        val revJson = """{"addresses":[{"address":{"freeformAddress":"Seestraße 12, 6900 Bregenz"}}]}"""
        assertEquals("Seestraße 12, 6900 Bregenz", geocoder.parseReverseGeocode(revJson))

        val searchRepo = TomTomSearchPoiRepository(apiKeyProvider = { "test-key" }, fallback = InMemoryPoiRepository())
        val searchJson = """
            {
              "results": [
                {
                  "id": "p1",
                  "position": {"lat": 47.503, "lon": 9.747},
                  "poi": {"name": "Shell Autobahnraststätte", "categories": ["petrol station"]},
                  "address": {"municipality": "Hohenems"},
                  "entryPoints": [{"position": {"lat": 47.5032, "lon": 9.7471}}]
                }
              ]
            }
        """.trimIndent()
        val pois = searchRepo.parseSearchResponse(searchJson, emptySet())
        assertEquals(1, pois.size)
        assertEquals(PoiCategory.FUEL, pois.single().category)
        assertEquals(1, pois.single().accessPoints.size)

        val repo = AtomicFileSessionRepository(File(tempDir, "tt_session.properties"))
        repo.save(NavigationSessionSnapshot(origin = GeoPoint(47.386, 9.518), tomTomApiKey = "my-secret-tt-key"))
        assertEquals("my-secret-tt-key", repo.load()?.tomTomApiKey)
    }
}
