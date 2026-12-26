package com.veyo.nav.domain

import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.TunnelMeshGeometry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TunnelMeshGeometryTest {

    @Test
    fun buildsWallsAndEntryExitPortalArchesWithClosedRings() {
        val polyline = listOf(
            GeoPoint(46.8600, 9.8800),
            GeoPoint(46.8620, 9.8800),
            GeoPoint(46.8640, 9.8800),
        )
        val parts = TunnelMeshGeometry.buildTunnel3dParts(polyline)

        // 2 segments * 2 walls + 2 portal arches = 6 parts
        assertEquals(6, parts.size)
        parts.forEach { part ->
            assertEquals(5, part.ring.size)
            assertEquals(part.ring.first(), part.ring.last())
            assertTrue(part.heightMeters > part.baseMeters)
        }
        val portals = parts.filter { it.colorHex == "#94A3B8" }
        assertEquals(2, portals.size)
        assertTrue(portals.all { it.baseMeters > 0.0 })
    }

    @Test
    fun returnsEmptyForSinglePointPolyline() {
        assertTrue(TunnelMeshGeometry.buildTunnel3dParts(listOf(GeoPoint(46.86, 9.88))).isEmpty())
    }
}
