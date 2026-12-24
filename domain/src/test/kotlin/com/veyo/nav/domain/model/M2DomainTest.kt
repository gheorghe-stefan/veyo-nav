package com.veyo.nav.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class M2DomainTest {

    @Test
    fun `decodes precision 5 and precision 6 polylines accurately`() {
        // Standard Google Encoded Polyline example (precision 5):
        // (38.5, -120.2), (40.7, -120.95), (43.252, -126.453)
        val decoded5 = PolylineDecoder.decode("_p~iF~ps|U_ulLnnqC_mqNvxq`@", precision = 5)
        assertEquals(3, decoded5.size)
        assertEquals(38.5, decoded5[0].latitude, 1e-5)
        assertEquals(-120.2, decoded5[0].longitude, 1e-5)
        assertEquals(40.7, decoded5[1].latitude, 1e-5)
        assertEquals(-120.95, decoded5[1].longitude, 1e-5)
        assertEquals(43.252, decoded5[2].latitude, 1e-5)
        assertEquals(-126.453, decoded5[2].longitude, 1e-5)

        assertTrue(PolylineDecoder.decode("", precision = 6).isEmpty())
    }

    @Test
    fun `access point resolver filters out low garages for campervan`() {
        val camper = VehicleProfile.defaultCamper() // 2.5m height, 6.2m length
        val car = VehicleProfile.defaultCar() // 1.5m height, 4.5m length

        val lowGarage = AccessPoint(
            location = GeoPoint(47.42, 9.37),
            type = AccessPointType.PARKING,
            label = "Underground Garage (2.0m)",
            maxHeightMeters = 2.0,
        )
        val camperGate = AccessPoint(
            location = GeoPoint(47.421, 9.372),
            type = AccessPointType.GATE,
            label = "Camper Entrance (3.5m)",
            maxHeightMeters = 3.5,
            maxLengthMeters = 8.0,
        )
        val poi = Poi(
            id = "p-1",
            name = "St. Gallen Center",
            category = PoiCategory.PARKING,
            centroid = GeoPoint(47.4205, 9.371),
            accessPoints = listOf(lowGarage, camperGate),
        )

        assertEquals(lowGarage, AccessPointResolver.resolve(poi, car))
        assertEquals(camperGate, AccessPointResolver.resolve(poi, camper))
        assertEquals(camperGate.location, AccessPointResolver.arrivalLocation(poi, camper))
    }

    @Test
    fun `access point resolver returns null when vehicle exceeds all limits and falls back to centroid`() {
        val tallCamper = VehicleProfile.defaultCamper().copy(heightMeters = 3.8)
        val lowOnly = AccessPoint(
            location = GeoPoint(47.42, 9.37),
            type = AccessPointType.PARKING,
            maxHeightMeters = 2.2,
        )
        val poi = Poi(
            id = "p-2",
            name = "Low Garage Only",
            category = PoiCategory.PARKING,
            centroid = GeoPoint(47.4205, 9.371),
            accessPoints = listOf(lowOnly),
        )

        assertNull(AccessPointResolver.resolve(poi, tallCamper))
        assertEquals(poi.centroid, AccessPointResolver.arrivalLocation(poi, tallCamper))
    }

    @Test
    fun `bounding box contains checks coordinates accurately`() {
        val homeBox = BoundingBox(
            southWest = GeoPoint(47.2, 9.2),
            northEast = GeoPoint(47.6, 9.8),
        )
        assertTrue(homeBox.contains(GeoPoint(47.386051, 9.517826)))
        assertFalse(homeBox.contains(GeoPoint(48.1351, 11.5820))) // Munich
    }
}
