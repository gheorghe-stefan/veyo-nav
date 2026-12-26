package com.veyo.nav.domain.model

import kotlin.math.cos
import kotlin.math.hypot

data class TunnelExtrusionPart(
    val ring: List<GeoPoint>,
    val baseMeters: Double,
    val heightMeters: Double,
    val colorHex: String,
)

/**
 * Pure-Kotlin generator for lightweight 3D extruded tunnel side walls and raised entry/exit
 * portal arches rendered over the active route so drivers clearly spot where a tunnel starts and ends.
 */
object TunnelMeshGeometry {
    private const val METERS_PER_DEGREE_LAT = 111_320.0

    fun buildTunnel3dParts(
        polyline: List<GeoPoint>,
        halfWidthMeters: Double = 7.5,
        wallThicknessMeters: Double = 3.0,
        wallHeightMeters: Double = 8.5,
    ): List<TunnelExtrusionPart> {
        if (polyline.size < 2) return emptyList()

        // Gently thin dense vertices (< 12 m apart) while preserving start & end portals
        val simplified = mutableListOf(polyline.first())
        for (i in 1 until polyline.lastIndex) {
            if (RouteGeometry.distanceMeters(simplified.last(), polyline[i]) >= 12.0) {
                simplified += polyline[i]
            }
        }
        if (simplified.last() != polyline.last()) {
            simplified += polyline.last()
        }
        if (simplified.size < 2) return emptyList()

        val parts = ArrayList<TunnelExtrusionPart>((simplified.size - 1) * 2 + 2)

        for (i in 0 until simplified.lastIndex) {
            val a = simplified[i]
            val b = simplified[i + 1]
            val midLatRad = Math.toRadians((a.latitude + b.latitude) * 0.5)
            val cosLat = cos(midLatRad).coerceAtLeast(0.05)
            val dEast = (b.longitude - a.longitude) * METERS_PER_DEGREE_LAT * cosLat
            val dNorth = (b.latitude - a.latitude) * METERS_PER_DEGREE_LAT
            val len = hypot(dEast, dNorth)
            if (len < 1.0) continue

            val dirE = dEast / len
            val dirN = dNorth / len
            val rightE = dirN
            val rightN = -dirE

            fun shift(base: GeoPoint, rightM: Double, fwdM: Double): GeoPoint {
                val e = rightE * rightM + dirE * fwdM
                val n = rightN * rightM + dirN * fwdM
                return GeoPoint(
                    latitude = (base.latitude + n / METERS_PER_DEGREE_LAT).coerceIn(-85.0, 85.0),
                    longitude = base.longitude + e / (METERS_PER_DEGREE_LAT * cosLat),
                )
            }

            // Left wall quad
            val l0 = shift(a, -(halfWidthMeters + wallThicknessMeters), 0.0)
            val l1 = shift(a, -halfWidthMeters, 0.0)
            val l2 = shift(b, -halfWidthMeters, 0.0)
            val l3 = shift(b, -(halfWidthMeters + wallThicknessMeters), 0.0)
            parts += TunnelExtrusionPart(
                ring = listOf(l0, l1, l2, l3, l0),
                baseMeters = 0.0,
                heightMeters = wallHeightMeters,
                colorHex = "#334155",
            )

            // Right wall quad
            val r0 = shift(a, halfWidthMeters, 0.0)
            val r1 = shift(a, halfWidthMeters + wallThicknessMeters, 0.0)
            val r2 = shift(b, halfWidthMeters + wallThicknessMeters, 0.0)
            val r3 = shift(b, halfWidthMeters, 0.0)
            parts += TunnelExtrusionPart(
                ring = listOf(r0, r1, r2, r3, r0),
                baseMeters = 0.0,
                heightMeters = wallHeightMeters,
                colorHex = "#1E293B",
            )

            // Raised entry portal arch lintel on first segment
            if (i == 0) {
                val outerW = halfWidthMeters + wallThicknessMeters
                val p0 = shift(a, -outerW, 0.0)
                val p1 = shift(a, outerW, 0.0)
                val p2 = shift(a, outerW, 6.0)
                val p3 = shift(a, -outerW, 6.0)
                parts += TunnelExtrusionPart(
                    ring = listOf(p0, p1, p2, p3, p0),
                    baseMeters = (wallHeightMeters - 2.2).coerceAtLeast(1.0),
                    heightMeters = wallHeightMeters + 1.0,
                    colorHex = "#94A3B8",
                )
            }

            // Raised exit portal arch lintel on last segment
            if (i == simplified.lastIndex - 1) {
                val outerW = halfWidthMeters + wallThicknessMeters
                val p0 = shift(b, -outerW, -6.0)
                val p1 = shift(b, outerW, -6.0)
                val p2 = shift(b, outerW, 0.0)
                val p3 = shift(b, -outerW, 0.0)
                parts += TunnelExtrusionPart(
                    ring = listOf(p0, p1, p2, p3, p0),
                    baseMeters = (wallHeightMeters - 2.2).coerceAtLeast(1.0),
                    heightMeters = wallHeightMeters + 1.0,
                    colorHex = "#94A3B8",
                )
            }
        }

        return parts
    }
}
