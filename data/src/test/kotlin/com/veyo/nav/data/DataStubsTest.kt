package com.veyo.nav.data

import com.veyo.nav.data.poi.InMemoryPoiRepository
import com.veyo.nav.data.routing.StubRoutingEngine
import com.veyo.nav.data.viewport.InMemoryMapViewport
import com.veyo.nav.domain.model.AccessPoint
import com.veyo.nav.domain.model.AccessPointType
import com.veyo.nav.domain.model.BoundingBox
import com.veyo.nav.domain.model.CameraMode
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.Poi
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.model.Waypoint
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test

class DataStubsTest {

    @Test
    fun `stub routing engine returns primary and requested alternatives`() = runTest {
        val engine = StubRoutingEngine()
        val request = RouteRequest(
            vehicleProfile = VehicleProfile.defaultCamper(),
            waypoints = listOf(
                Waypoint(GeoPoint(47.3769, 8.5417), "Zurich"),
                Waypoint(GeoPoint(46.0037, 8.9511), "Lugano"),
            ),
            maxAlternatives = 2,
        )

        val result = engine.calculateRoutes(request)

        assertEquals("stub-primary", result.primary.id)
        assertEquals(2, result.alternatives.size)
    }

    @Test
    fun `in-memory map viewport updates camera mode, terrain, and pan POIs`() {
        val viewport = InMemoryMapViewport()

        viewport.setCameraMode(CameraMode.THREE_D)
        viewport.setTerrainEnabled(true)
        viewport.setPanPoiCategories(setOf(PoiCategory.CAMPING, PoiCategory.PARKING))

        assertEquals(CameraMode.THREE_D, viewport.state.value.cameraMode)
        assertEquals(true, viewport.state.value.terrainEnabled)
        assertEquals(setOf(PoiCategory.CAMPING, PoiCategory.PARKING), viewport.state.value.panPoiCategories)
    }

    @Test
    fun `in-memory poi repository resolves vehicle-compatible access point`() = runTest {
        val camper = VehicleProfile.defaultCamper() // height 2.5m, length 6.2m
        val lowGarage = AccessPoint(
            location = GeoPoint(47.3770, 8.5420),
            type = AccessPointType.PARKING,
            label = "Underground Garage",
            maxHeightMeters = 2.0,
        )
        val surfaceLot = AccessPoint(
            location = GeoPoint(47.3775, 8.5425),
            type = AccessPointType.PARKING,
            label = "Surface Camper Parking",
            maxHeightMeters = 3.5,
            maxLengthMeters = 7.5,
        )
        val poi = Poi(
            id = "mall-1",
            name = "Alpine Center",
            category = PoiCategory.PARKING,
            centroid = GeoPoint(47.3769, 8.5417),
            accessPoints = listOf(lowGarage, surfaceLot),
        )
        val repository = InMemoryPoiRepository(listOf(poi))

        val matches = repository.search(
            query = "alpine",
            bounds = BoundingBox(GeoPoint(47.0, 8.0), GeoPoint(48.0, 9.0)),
        )
        val resolved = repository.resolveAccessPoint(poi, camper)

        assertEquals(1, matches.size)
        assertNotNull(resolved)
        assertEquals("Surface Camper Parking", resolved?.label)
    }
}
