package com.veyo.nav.domain

import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.TunnelMeshGeometry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TunnelMeshGeometryTest {

    @Test
    fun buildsFullLengthWallsShouldersRoofCoverAndPortalCollarsWithClosedRings() {
        val polyline = listOf(
            GeoPoint(46.8600, 9.8800),
            GeoPoint(46.8620, 9.8800),
            GeoPoint(46.8640, 9.8800),
        )
        val parts = TunnelMeshGeometry.buildTunnel3dParts(polyline)

        // 2 segments * 5 bands (2 walls + 2 shoulders + roof crown) + 2 portal collars = 12 parts
        assertEquals(12, parts.size)
        parts.forEach { part ->
            assertEquals(5, part.ring.size)
            assertEquals(part.ring.first(), part.ring.last())
            assertTrue(part.heightMeters > part.baseMeters)
        }
        val roofCrowns = parts.filter { it.colorHex == "#64748B" }
        assertEquals(2, roofCrowns.size)
        assertTrue(roofCrowns.all { it.baseMeters > 0.0 })

        val portals = parts.filter { it.colorHex == "#CBD5E1" }
        assertEquals(2, portals.size)
        assertTrue(portals.all { it.baseMeters > 0.0 })
    }

    @Test
    fun curvedPolylineProducesJoinedFiniteMiterVertices() {
        val curve = listOf(
            GeoPoint(46.8600, 9.8800),
            GeoPoint(46.8620, 9.8800),
            GeoPoint(46.8635, 9.8818),
        )
        val parts = TunnelMeshGeometry.buildTunnel3dParts(curve)
        assertEquals(12, parts.size)
        parts.forEach { part ->
            part.ring.forEach { pt ->
                assertTrue(pt.latitude.isFinite() && pt.longitude.isFinite())
            }
        }
        val roofCrowns = parts.filter { it.colorHex == "#64748B" }
        assertEquals(2, roofCrowns.size)
        // End edge of segment 0 matches start edge of segment 1 along the miter seam
        assertEquals(roofCrowns[0].ring[3], roofCrowns[1].ring[0])
        assertEquals(roofCrowns[0].ring[2], roofCrowns[1].ring[1])
    }

    @Test
    fun returnsEmptyForSinglePointPolyline() {
        assertTrue(TunnelMeshGeometry.buildTunnel3dParts(listOf(GeoPoint(46.86, 9.88))).isEmpty())
    }
}
