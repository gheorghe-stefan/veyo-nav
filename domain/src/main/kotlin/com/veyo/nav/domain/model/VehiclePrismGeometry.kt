package com.veyo.nav.domain.model

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

data class VehiclePrismSlice(
    val ring: List<GeoPoint>,
    val baseMeters: Double,
    val heightMeters: Double,
    val colorHex: String,
)

data class VehiclePrismMesh(
    val shadowRing: List<GeoPoint>,
    val slices: List<VehiclePrismSlice>,
)

/**
 * Pure-Kotlin generator for a true 3D faceted TomTom-style chevron prism ("hump") cursor
 * rendered via MapLibre's GPU `FillExtrusionLayer`. Scales inversely with map zoom so the
 * cursor stays a consistent screen size while rising into a sculpted 3D ridge when tilted.
 */
object VehiclePrismGeometry {
    private const val STEPS = 10
    private const val DEFAULT_RADIUS_DP = 23.0
    private const val METERS_PER_DEGREE_LAT = 111_320.0
    private const val EQUATOR_METERS_PER_DP_Z0 = 78_271.517

    fun buildMesh(
        center: GeoPoint,
        bearingDegrees: Double,
        zoom: Double,
        positionSource: PositionSource,
    ): VehiclePrismMesh {
        val clampedZoom = zoom.coerceIn(5.0, 20.0)
        val latRad = Math.toRadians(center.latitude)
        val cosLat = cos(latRad).coerceAtLeast(0.05)
        val metersPerDp = (EQUATOR_METERS_PER_DP_Z0 * cos(latRad)).coerceAtLeast(0.01) / 2.0.pow(clampedZoom)
        val radius = DEFAULT_RADIUS_DP * metersPerDp

        val bearingRad = Math.toRadians(bearingDegrees)
        val cosB = cos(bearingRad)
        val sinB = sin(bearingRad)

        fun toGeoPoint(localRightMeters: Double, localForwardMeters: Double): GeoPoint {
            val eastM = localRightMeters * cosB + localForwardMeters * sinB
            val northM = -localRightMeters * sinB + localForwardMeters * cosB
            val dLat = northM / METERS_PER_DEGREE_LAT
            val dLon = eastM / (METERS_PER_DEGREE_LAT * cosLat)
            return GeoPoint(
                latitude = (center.latitude + dLat).coerceIn(-85.0, 85.0),
                longitude = center.longitude + dLon,
            )
        }

        // Ground drop shadow (slightly larger & offset to the bottom-right in local cursor space)
        val shadowOffsetX = 0.10 * radius
        val shadowOffsetY = -0.14 * radius
        val shadowScale = 1.12 * radius
        val shadowNose = toGeoPoint(shadowOffsetX, shadowOffsetY + 1.15 * shadowScale)
        val shadowRing = listOf(
            shadowNose,
            toGeoPoint(shadowOffsetX + 0.90 * shadowScale, shadowOffsetY - 0.84 * shadowScale),
            toGeoPoint(shadowOffsetX, shadowOffsetY - 0.36 * shadowScale),
            toGeoPoint(shadowOffsetX - 0.90 * shadowScale, shadowOffsetY - 0.84 * shadowScale),
            shadowNose,
        )

        val (leftBase, leftPeak, rightBase, rightPeak) = paletteFor(positionSource)

        val slices = ArrayList<VehiclePrismSlice>(1 + STEPS * 2)

        // 1. Crisp white outer plinth for strong road contrast in day & night themes
        val plinthNose = toGeoPoint(0.0, 1.18 * radius)
        slices += VehiclePrismSlice(
            ring = listOf(
                plinthNose,
                toGeoPoint(0.94 * radius, -0.86 * radius),
                toGeoPoint(0.0, -0.36 * radius),
                toGeoPoint(-0.94 * radius, -0.86 * radius),
                plinthNose,
            ),
            baseMeters = 0.0,
            heightMeters = 0.12 * radius,
            colorHex = "#FFFFFF",
        )

        // 2. Stepped 3D convex hump facets (left sunlit crest + right shaded crest)
        fun zAt(t: Double): Double = radius * (0.12 + 0.72 * sin(t * PI / 2.0))

        for (k in 0 until STEPS) {
            val t0 = k.toDouble() / STEPS
            val t1 = (k + 1).toDouble() / STEPS
            val tMid = (t0 + t1) * 0.5

            val baseM = zAt(t0)
            val heightM = zAt(t1)

            val wingX = radius * (0.88 * (1.0 - t0).pow(0.92)).coerceAtLeast(0.03)
            val noseY = radius * (1.15 - 0.97 * t0.pow(1.15))
            val wingY = radius * (-0.84 + 0.44 * t0)
            val notchY = radius * (-0.36 + 0.04 * t0)

            val nosePt = toGeoPoint(0.0, noseY)
            val notchPt = toGeoPoint(0.0, notchY)
            val leftWingPt = toGeoPoint(-wingX, wingY)
            val rightWingPt = toGeoPoint(wingX, wingY)

            slices += VehiclePrismSlice(
                ring = listOf(nosePt, notchPt, leftWingPt, nosePt),
                baseMeters = baseM,
                heightMeters = heightM,
                colorHex = lerpHexColor(leftBase, leftPeak, tMid),
            )
            slices += VehiclePrismSlice(
                ring = listOf(nosePt, rightWingPt, notchPt, nosePt),
                baseMeters = baseM,
                heightMeters = heightM,
                colorHex = lerpHexColor(rightBase, rightPeak, tMid),
            )
        }

        return VehiclePrismMesh(
            shadowRing = shadowRing,
            slices = slices,
        )
    }

    private data class FacetPalette(
        val leftBase: Int,
        val leftPeak: Int,
        val rightBase: Int,
        val rightPeak: Int,
    )

    private fun paletteFor(source: PositionSource): FacetPalette =
        when (source) {
            PositionSource.GNSS -> FacetPalette(
                leftBase = 0x06B6D4,
                leftPeak = 0xE0F2FE,
                rightBase = 0x0369A1,
                rightPeak = 0x38BDF8,
            )
            PositionSource.DEAD_RECKONING -> FacetPalette(
                leftBase = 0xFACC15,
                leftPeak = 0xFEF9C3,
                rightBase = 0xB45309,
                rightPeak = 0xF59E0B,
            )
            PositionSource.LOST -> FacetPalette(
                leftBase = 0xF87171,
                leftPeak = 0xFEE2E2,
                rightBase = 0x991B1B,
                rightPeak = 0xEF4444,
            )
        }

    private fun lerpHexColor(startRgb: Int, endRgb: Int, fraction: Double): String {
        val f = fraction.coerceIn(0.0, 1.0)
        val r0 = (startRgb shr 16) and 0xFF
        val g0 = (startRgb shr 8) and 0xFF
        val b0 = startRgb and 0xFF
        val r1 = (endRgb shr 16) and 0xFF
        val g1 = (endRgb shr 8) and 0xFF
        val b1 = endRgb and 0xFF
        val r = (r0 + (r1 - r0) * f).roundToInt().coerceIn(0, 255)
        val g = (g0 + (g1 - g0) * f).roundToInt().coerceIn(0, 255)
        val b = (b0 + (b1 - b0) * f).roundToInt().coerceIn(0, 255)
        return "#%02X%02X%02X".format(r, g, b)
    }
}
