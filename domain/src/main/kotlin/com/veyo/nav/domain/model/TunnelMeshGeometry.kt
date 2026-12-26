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
 * Pure-Kotlin generator for lightweight mitered 3D extruded covered tunnels (walls, curved
 * shoulder haunches, full-length arched roof crown, and raised metallic entry/exit portal collars)
 * rendered over the active route so drivers clearly see the entire tunnel volume.
 */
object TunnelMeshGeometry {
    private const val METERS_PER_DEGREE_LAT = 111_320.0

    fun buildTunnel3dParts(
        polyline: List<GeoPoint>,
        halfWidthMeters: Double = 7.5,
        wallThicknessMeters: Double = 3.0,
        wallHeightMeters: Double = 7.5,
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

        val segCount = simplified.lastIndex
        val segDirE = DoubleArray(segCount)
        val segDirN = DoubleArray(segCount)
        val segRightE = DoubleArray(segCount)
        val segRightN = DoubleArray(segCount)
        val segValid = BooleanArray(segCount)

        for (i in 0 until segCount) {
            val a = simplified[i]
            val b = simplified[i + 1]
            val midLatRad = Math.toRadians((a.latitude + b.latitude) * 0.5)
            val cosLat = cos(midLatRad).coerceAtLeast(0.05)
            val dEast = (b.longitude - a.longitude) * METERS_PER_DEGREE_LAT * cosLat
            val dNorth = (b.latitude - a.latitude) * METERS_PER_DEGREE_LAT
            val len = hypot(dEast, dNorth)
            if (len < 1.0) continue
            val dE = dEast / len
            val dN = dNorth / len
            segDirE[i] = dE
            segDirN[i] = dN
            segRightE[i] = dN
            segRightN[i] = -dE
            segValid[i] = true
        }

        // Compute averaged unit miter right-normals at each vertex with miter scale clamped to [1.0, 2.0]
        val vCount = simplified.size
        val miterE = DoubleArray(vCount)
        val miterN = DoubleArray(vCount)
        for (k in 0 until vCount) {
            val hasPrev = k > 0 && segValid[k - 1]
            val hasNext = k < segCount && segValid[k]
            when {
                hasPrev && hasNext -> {
                    val sumE = segRightE[k - 1] + segRightE[k]
                    val sumN = segRightN[k - 1] + segRightN[k]
                    val sumLen = hypot(sumE, sumN)
                    if (sumLen < 1e-6) {
                        miterE[k] = segRightE[k]
                        miterN[k] = segRightN[k]
                    } else {
                        val uE = sumE / sumLen
                        val uN = sumN / sumLen
                        val dot = (uE * segRightE[k] + uN * segRightN[k]).coerceAtLeast(0.5)
                        val scale = (1.0 / dot).coerceIn(1.0, 2.0)
                        miterE[k] = uE * scale
                        miterN[k] = uN * scale
                    }
                }
                hasPrev -> {
                    miterE[k] = segRightE[k - 1]
                    miterN[k] = segRightN[k - 1]
                }
                hasNext -> {
                    miterE[k] = segRightE[k]
                    miterN[k] = segRightN[k]
                }
                else -> {
                    miterE[k] = 1.0
                    miterN[k] = 0.0
                }
            }
        }

        fun shiftAlongMiter(vertexIndex: Int, rightM: Double): GeoPoint {
            val base = simplified[vertexIndex]
            val cosLat = cos(Math.toRadians(base.latitude)).coerceAtLeast(0.05)
            val e = miterE[vertexIndex] * rightM
            val n = miterN[vertexIndex] * rightM
            return GeoPoint(
                latitude = (base.latitude + n / METERS_PER_DEGREE_LAT).coerceIn(-85.0, 85.0),
                longitude = base.longitude + e / (METERS_PER_DEGREE_LAT * cosLat),
            )
        }

        fun shiftSeg(base: GeoPoint, segIdx: Int, rightM: Double, fwdM: Double): GeoPoint {
            val cosLat = cos(Math.toRadians(base.latitude)).coerceAtLeast(0.05)
            val e = segRightE[segIdx] * rightM + segDirE[segIdx] * fwdM
            val n = segRightN[segIdx] * rightM + segDirN[segIdx] * fwdM
            return GeoPoint(
                latitude = (base.latitude + n / METERS_PER_DEGREE_LAT).coerceIn(-85.0, 85.0),
                longitude = base.longitude + e / (METERS_PER_DEGREE_LAT * cosLat),
            )
        }

        val parts = ArrayList<TunnelExtrusionPart>(segCount * 5 + 2)
        val firstValidSeg = segValid.indexOfFirst { it }
        val lastValidSeg = segValid.indexOfLast { it }

        for (i in 0 until segCount) {
            if (!segValid[i]) continue

            fun addBand(leftOff: Double, rightOff: Double, baseM: Double, heightM: Double, colorHex: String) {
                val p0 = shiftAlongMiter(i, leftOff)
                val p1 = shiftAlongMiter(i, rightOff)
                val p2 = shiftAlongMiter(i + 1, rightOff)
                val p3 = shiftAlongMiter(i + 1, leftOff)
                parts += TunnelExtrusionPart(
                    ring = listOf(p0, p1, p2, p3, p0),
                    baseMeters = baseM,
                    heightMeters = heightM,
                    colorHex = colorHex,
                )
            }

            // 1. Left wall
            addBand(-(halfWidthMeters + wallThicknessMeters), -halfWidthMeters, 0.0, wallHeightMeters, "#1E293B")
            // 2. Right wall
            addBand(halfWidthMeters, halfWidthMeters + wallThicknessMeters, 0.0, wallHeightMeters, "#283548")
            // 3. Left curved shoulder haunch
            addBand(
                -(halfWidthMeters + wallThicknessMeters * 0.85),
                -(halfWidthMeters * 0.62),
                (wallHeightMeters - 1.0).coerceAtLeast(0.0),
                wallHeightMeters + 2.7,
                "#334155",
            )
            // 4. Right curved shoulder haunch
            addBand(
                halfWidthMeters * 0.62,
                halfWidthMeters + wallThicknessMeters * 0.85,
                (wallHeightMeters - 1.0).coerceAtLeast(0.0),
                wallHeightMeters + 2.7,
                "#475569",
            )
            // 5. Full-length arched roof/cover crown
            addBand(
                -(halfWidthMeters * 0.72),
                halfWidthMeters * 0.72,
                wallHeightMeters + 1.7,
                wallHeightMeters + 3.9,
                "#64748B",
            )

            val collarHalfW = halfWidthMeters + wallThicknessMeters + 0.6
            if (i == firstValidSeg) {
                val a = simplified[i]
                val p0 = shiftSeg(a, i, -collarHalfW, 0.0)
                val p1 = shiftSeg(a, i, collarHalfW, 0.0)
                val p2 = shiftSeg(a, i, collarHalfW, 6.0)
                val p3 = shiftSeg(a, i, -collarHalfW, 6.0)
                parts += TunnelExtrusionPart(
                    ring = listOf(p0, p1, p2, p3, p0),
                    baseMeters = wallHeightMeters + 1.2,
                    heightMeters = wallHeightMeters + 4.8,
                    colorHex = "#CBD5E1",
                )
            }
            if (i == lastValidSeg) {
                val b = simplified[i + 1]
                val p0 = shiftSeg(b, i, -collarHalfW, -6.0)
                val p1 = shiftSeg(b, i, collarHalfW, -6.0)
                val p2 = shiftSeg(b, i, collarHalfW, 0.0)
                val p3 = shiftSeg(b, i, -collarHalfW, 0.0)
                parts += TunnelExtrusionPart(
                    ring = listOf(p0, p1, p2, p3, p0),
                    baseMeters = wallHeightMeters + 1.2,
                    heightMeters = wallHeightMeters + 4.8,
                    colorHex = "#CBD5E1",
                )
            }
        }

        return parts
    }
}
