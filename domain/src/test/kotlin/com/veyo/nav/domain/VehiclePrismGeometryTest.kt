package com.veyo.nav.domain

import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.PositionSource
import com.veyo.nav.domain.model.VehiclePrismGeometry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class VehiclePrismGeometryTest {

    private val center = GeoPoint(47.377, 9.546)

    @Test
    fun buildMeshGeneratesClosedSteppedSlicesAndSculptedHump() {
        val mesh = VehiclePrismGeometry.buildMesh(center, bearingDegrees = 0.0, zoom = 16.0, PositionSource.GNSS)

        assertEquals(13, mesh.slices.size)
        assertTrue(mesh.shadowRing.size >= 4)
        assertEquals(mesh.shadowRing.first(), mesh.shadowRing.last())

        mesh.slices.forEach { slice ->
            assertTrue(slice.ring.size >= 4)
            assertEquals(slice.ring.first(), slice.ring.last())
            assertTrue(slice.baseMeters >= 0.0)
            assertTrue(slice.heightMeters > slice.baseMeters)
        }

        val plinthHeight = mesh.slices.first().heightMeters
        val peakHeight = mesh.slices.maxOf { it.heightMeters }
        assertTrue(peakHeight > plinthHeight * 5.0)
    }

    @Test
    fun bearingRotatesNoseNorthAtZeroAndEastAtNinety() {
        val northMesh = VehiclePrismGeometry.buildMesh(center, bearingDegrees = 0.0, zoom = 16.0, PositionSource.GNSS)
        val eastMesh = VehiclePrismGeometry.buildMesh(center, bearingDegrees = 90.0, zoom = 16.0, PositionSource.GNSS)

        val northNose = northMesh.slices.first().ring.first()
        val eastNose = eastMesh.slices.first().ring.first()

        assertTrue(northNose.latitude > center.latitude)
        assertTrue(eastNose.longitude > center.longitude)
    }

    @Test
    fun zoomingOutByOneLevelDoublesPhysicalHeight() {
        val z16 = VehiclePrismGeometry.buildMesh(center, bearingDegrees = 0.0, zoom = 16.0, PositionSource.GNSS)
        val z15 = VehiclePrismGeometry.buildMesh(center, bearingDegrees = 0.0, zoom = 15.0, PositionSource.GNSS)

        val ratio = z15.slices.maxOf { it.heightMeters } / z16.slices.maxOf { it.heightMeters }
        assertEquals(2.0, ratio, 0.02)
    }

    @Test
    fun positionSourcesUseDistinctColorPalettes() {
        val gnssColor = VehiclePrismGeometry.buildMesh(center, 0.0, 16.0, PositionSource.GNSS).slices[1].colorHex
        val drColor = VehiclePrismGeometry.buildMesh(center, 0.0, 16.0, PositionSource.DEAD_RECKONING).slices[1].colorHex
        val lostColor = VehiclePrismGeometry.buildMesh(center, 0.0, 16.0, PositionSource.LOST).slices[1].colorHex

        assertNotEquals(gnssColor, drColor)
        assertNotEquals(drColor, lostColor)
        assertNotEquals(gnssColor, lostColor)
    }
}
