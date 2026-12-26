package com.veyo.nav.domain.model

import kotlin.math.cos
import kotlin.math.pow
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
    val haloColorHex: String = "#38BDF8",
)

/**
 * Pure-Kotlin generator for a sleek, uniform-height 3D triangular/chevron prism cursor
 * (no stepped wedding-cake layers) rendered via MapLibre's GPU `FillExtrusionLayer` with
 * a glowing cyan road halo underneath (or cool metallic gray when GPS is lost).
 */
object VehiclePrismGeometry {
    private const val DEFAULT_RADIUS_DP = 24.0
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

        // Soft glowing road halo beneath the prism (1.28x radius, centered slightly aft)
        val haloOffsetY = -0.06 * radius
        val haloScale = 1.28 * radius
        val haloNose = toGeoPoint(0.0, haloOffsetY + 1.15 * haloScale)
        val shadowRing = listOf(
            haloNose,
            toGeoPoint(0.90 * haloScale, haloOffsetY - 0.84 * haloScale),
            toGeoPoint(0.0, haloOffsetY - 0.36 * haloScale),
            toGeoPoint(-0.90 * haloScale, haloOffsetY - 0.84 * haloScale),
            haloNose,
        )

        val palette = paletteFor(positionSource)

        val baseH = 0.12 * radius
        val prismH = 0.44 * radius
        val spineH = 0.48 * radius

        val plinthScale = 1.04 * radius
        val plinthNose = toGeoPoint(0.0, 1.18 * plinthScale)
        val plinthRing = listOf(
            plinthNose,
            toGeoPoint(0.92 * plinthScale, -0.84 * plinthScale),
            toGeoPoint(0.0, -0.34 * plinthScale),
            toGeoPoint(-0.92 * plinthScale, -0.84 * plinthScale),
            plinthNose,
        )

        val nose = toGeoPoint(0.0, 1.15 * radius)
        val notch = toGeoPoint(0.0, -0.36 * radius)
        val leftWing = toGeoPoint(-0.88 * radius, -0.84 * radius)
        val rightWing = toGeoPoint(0.88 * radius, -0.84 * radius)

        val spineHalfW = 0.10 * radius
        val spineNose = toGeoPoint(0.0, 1.02 * radius)
        val spineNotch = toGeoPoint(0.0, -0.26 * radius)
        val spineRing = listOf(
            spineNose,
            toGeoPoint(spineHalfW, 0.05 * radius),
            spineNotch,
            toGeoPoint(-spineHalfW, 0.05 * radius),
            spineNose,
        )

        val slices = listOf(
            // 0: Backlit base rim plinth
            VehiclePrismSlice(
                ring = plinthRing,
                baseMeters = 0.0,
                heightMeters = baseH,
                colorHex = palette.plinthHex,
            ),
            // 1: Left sunlit uniform-height prism half
            VehiclePrismSlice(
                ring = listOf(nose, notch, leftWing, nose),
                baseMeters = baseH,
                heightMeters = prismH,
                colorHex = palette.leftHex,
            ),
            // 2: Right shaded uniform-height prism half
            VehiclePrismSlice(
                ring = listOf(nose, rightWing, notch, nose),
                baseMeters = baseH,
                heightMeters = prismH,
                colorHex = palette.rightHex,
            ),
            // 3: Subtle glowing center ridge highlight
            VehiclePrismSlice(
                ring = spineRing,
                baseMeters = prismH,
                heightMeters = spineH,
                colorHex = palette.spineHex,
            ),
        )

        return VehiclePrismMesh(
            shadowRing = shadowRing,
            slices = slices,
            haloColorHex = palette.haloHex,
        )
    }

    private data class PrismPalette(
        val plinthHex: String,
        val leftHex: String,
        val rightHex: String,
        val spineHex: String,
        val haloHex: String,
    )

    private fun paletteFor(source: PositionSource): PrismPalette =
        when (source) {
            PositionSource.GNSS -> PrismPalette(
                plinthHex = "#E0F2FE",
                leftHex = "#38BDF8",
                rightHex = "#0284C7",
                spineHex = "#BAE6FD",
                haloHex = "#38BDF8",
            )
            PositionSource.DEAD_RECKONING,
            PositionSource.LOST,
            -> PrismPalette(
                plinthHex = "#E2E8F0",
                leftHex = "#94A3B8",
                rightHex = "#475569",
                spineHex = "#F1F5F9",
                haloHex = "#64748B",
            )
        }
}
