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
    fun buildMeshGeneratesSleekFourSliceUniformHeightPrismWithGlowHalo() {
        val mesh = VehiclePrismGeometry.buildMesh(center, bearingDegrees = 0.0, zoom = 16.0, PositionSource.GNSS)

        assertEquals(4, mesh.slices.size)
        assertEquals("#38BDF8", mesh.haloColorHex)
        assertTrue(mesh.shadowRing.size >= 4)
        assertEquals(mesh.shadowRing.first(), mesh.shadowRing.last())

        mesh.slices.forEach { slice ->
            assertTrue(slice.ring.size >= 4)
            assertEquals(slice.ring.first(), slice.ring.last())
            assertTrue(slice.baseMeters >= 0.0)
            assertTrue(slice.heightMeters > slice.baseMeters)
        }

        // Left and right prism halves share identical uniform height (no stepped layers)
        assertEquals(mesh.slices[1].baseMeters, mesh.slices[2].baseMeters, 1e-6)
        assertEquals(mesh.slices[1].heightMeters, mesh.slices[2].heightMeters, 1e-6)

        val plinthHeight = mesh.slices.first().heightMeters
        val peakHeight = mesh.slices.maxOf { it.heightMeters }
        assertTrue(peakHeight > plinthHeight * 3.0)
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
    fun gnssUsesCyanGlowAndDrOrLostUseGrayPalette() {
        val gnss = VehiclePrismGeometry.buildMesh(center, 0.0, 16.0, PositionSource.GNSS)
        val dr = VehiclePrismGeometry.buildMesh(center, 0.0, 16.0, PositionSource.DEAD_RECKONING)
        val lost = VehiclePrismGeometry.buildMesh(center, 0.0, 16.0, PositionSource.LOST)

        assertNotEquals(gnss.slices[1].colorHex, dr.slices[1].colorHex)
        assertEquals(dr.slices[1].colorHex, lost.slices[1].colorHex)
        assertEquals("#64748B", dr.haloColorHex)
        assertEquals("#64748B", lost.haloColorHex)
    }
}
