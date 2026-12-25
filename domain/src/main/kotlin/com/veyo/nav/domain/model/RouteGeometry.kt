package com.veyo.nav.domain.model

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Result of sampling a route polyline at distance [distanceFromStartMeters] (`s`).
 */
data class SampledRoutePoint(
    val location: GeoPoint,
    val bearingDegrees: Double,
    val distanceFromStartMeters: Double,
    val activeStep: RouteStep?,
)

/**
 * Result of projecting an arbitrary [GeoPoint] onto the closest point on a [Route] polyline.
 */
data class RouteProjection(
    val snappedLocation: GeoPoint,
    val alongTrackMeters: Double,
    val crossTrackMeters: Double,
    val segmentBearingDegrees: Double,
)

/**
 * Road-hugging turn-by-turn arrow geometry rendered directly on top of the active route at the
 * upcoming maneuver junction (crisp white curved path + directional arrowhead tip).
 */
data class ManeuverArrowOverlay(
    val points: List<GeoPoint>,
    val tipLocation: GeoPoint,
    val tipBearingDegrees: Double,
    val maneuver: ManeuverType,
    val distanceAheadMeters: Double,
)

/**
 * Pure geodesic utilities for paved-road route polylines (WGS84 spherical approximation).
 */
object RouteGeometry {
    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val METERS_PER_DEGREE_LAT = 111_320.0

    fun offsetPointMeters(origin: GeoPoint, northMeters: Double, eastMeters: Double): GeoPoint {
        val dLat = northMeters / METERS_PER_DEGREE_LAT
        val cosLat = cos(Math.toRadians(origin.latitude)).coerceAtLeast(1e-6)
        val dLon = eastMeters / (METERS_PER_DEGREE_LAT * cosLat)
        return GeoPoint(
            latitude = (origin.latitude + dLat).coerceIn(-90.0, 90.0),
            longitude = (origin.longitude + dLon).coerceIn(-180.0, 180.0),
        )
    }

    fun projectOntoRoute(route: Route, point: GeoPoint): RouteProjection {
        require(route.geometry.isNotEmpty()) { "Route geometry must not be empty" }
        if (route.geometry.size == 1) {
            val only = route.geometry.first()
            return RouteProjection(
                snappedLocation = only,
                alongTrackMeters = 0.0,
                crossTrackMeters = distanceMeters(only, point),
                segmentBearingDegrees = 0.0,
            )
        }

        val cosRefLat = cos(Math.toRadians(point.latitude)).coerceAtLeast(1e-6)
        var bestCrossTrack = Double.POSITIVE_INFINITY
        var bestAlongTrack = 0.0
        var bestSnapped = route.geometry.first()
        var bestBearing = 0.0
        var accumulated = 0.0

        for (i in 0 until route.geometry.lastIndex) {
            val a = route.geometry[i]
            val b = route.geometry[i + 1]
            val segLen = distanceMeters(a, b)

            val ax = (a.longitude - point.longitude) * METERS_PER_DEGREE_LAT * cosRefLat
            val ay = (a.latitude - point.latitude) * METERS_PER_DEGREE_LAT
            val bx = (b.longitude - point.longitude) * METERS_PER_DEGREE_LAT * cosRefLat
            val by = (b.latitude - point.latitude) * METERS_PER_DEGREE_LAT

            val dx = bx - ax
            val dy = by - ay
            val lenSq = dx * dx + dy * dy
            val t = if (lenSq <= 1e-9) 0.0 else (-(ax * dx + ay * dy) / lenSq).coerceIn(0.0, 1.0)

            val projLat = a.latitude + (b.latitude - a.latitude) * t
            val projLon = a.longitude + (b.longitude - a.longitude) * t
            val snapped = GeoPoint(projLat, projLon)
            val crossTrack = distanceMeters(point, snapped)

            if (crossTrack < bestCrossTrack) {
                bestCrossTrack = crossTrack
                bestAlongTrack = accumulated + segLen * t
                bestSnapped = snapped
                bestBearing = bearingDegrees(a, b)
            }
            accumulated += segLen
        }

        return RouteProjection(
            snappedLocation = bestSnapped,
            alongTrackMeters = bestAlongTrack,
            crossTrackMeters = bestCrossTrack,
            segmentBearingDegrees = bestBearing,
        )
    }

    fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
        val lat1 = Math.toRadians(a.latitude)
        val lat2 = Math.toRadians(b.latitude)
        val dLat = lat2 - lat1
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val sinHalfLat = sin(dLat / 2.0)
        val sinHalfLon = sin(dLon / 2.0)
        val h = sinHalfLat * sinHalfLat + cos(lat1) * cos(lat2) * sinHalfLon * sinHalfLon
        return 2.0 * EARTH_RADIUS_METERS * atan2(sqrt(h), sqrt((1.0 - h).coerceAtLeast(0.0)))
    }

    fun bearingDegrees(from: GeoPoint, to: GeoPoint): Double {
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val dLon = Math.toRadians(to.longitude - from.longitude)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val raw = Math.toDegrees(atan2(y, x))
        return (raw + 360.0) % 360.0
    }

    fun polylineLengthMeters(geometry: List<GeoPoint>): Double {
        if (geometry.size < 2) return 0.0
        var total = 0.0
        for (i in 0 until geometry.lastIndex) {
            total += distanceMeters(geometry[i], geometry[i + 1])
        }
        return total
    }

    fun activeStepAt(route: Route, distanceMeters: Double): RouteStep? {
        if (route.steps.isEmpty()) return null
        val clamped = distanceMeters.coerceAtLeast(0.0)
        return route.steps.lastOrNull { it.distanceFromStartMeters <= clamped } ?: route.steps.first()
    }

    fun sampleAlongRoute(route: Route, distanceMeters: Double): SampledRoutePoint {
        require(route.geometry.isNotEmpty()) { "Route geometry must not be empty" }
        val clamped = distanceMeters.coerceAtLeast(0.0)
        val step = activeStepAt(route, clamped)

        if (route.geometry.size == 1) {
            return SampledRoutePoint(
                location = route.geometry.first(),
                bearingDegrees = 0.0,
                distanceFromStartMeters = 0.0,
                activeStep = step,
            )
        }

        var accumulated = 0.0
        for (i in 0 until route.geometry.lastIndex) {
            val start = route.geometry[i]
            val end = route.geometry[i + 1]
            val segLen = distanceMeters(start, end)
            if (segLen <= 0.0) continue

            if (accumulated + segLen >= clamped) {
                val fraction = ((clamped - accumulated) / segLen).coerceIn(0.0, 1.0)
                val lat = start.latitude + (end.latitude - start.latitude) * fraction
                val lon = start.longitude + (end.longitude - start.longitude) * fraction
                return SampledRoutePoint(
                    location = GeoPoint(lat, lon),
                    bearingDegrees = bearingDegrees(start, end),
                    distanceFromStartMeters = clamped,
                    activeStep = step,
                )
            }
            accumulated += segLen
        }

        val lastStart = route.geometry[route.geometry.lastIndex - 1]
        val lastEnd = route.geometry.last()
        return SampledRoutePoint(
            location = lastEnd,
            bearingDegrees = bearingDegrees(lastStart, lastEnd),
            distanceFromStartMeters = accumulated,
            activeStep = step,
        )
    }

    /**
     * Extracts the exact sub-polyline along [route] covering `[startDistanceMeters, startDistanceMeters + lengthMeters]`,
     * interpolating precise start/end endpoints and retaining all intermediate geometry vertices.
     */
    fun slicePolyline(
        route: Route,
        startDistanceMeters: Double,
        lengthMeters: Double,
    ): List<GeoPoint> {
        if (route.geometry.size < 2 || !lengthMeters.isFinite() || lengthMeters <= 0.0) {
            return emptyList()
        }
        val totalLen = polylineLengthMeters(route.geometry)
        if (totalLen <= 0.0) return emptyList()

        val clampedStart = startDistanceMeters.coerceIn(0.0, totalLen)
        val clampedEnd = (clampedStart + lengthMeters).coerceIn(clampedStart, totalLen)
        if (clampedEnd - clampedStart < 1.0) return emptyList()

        val result = mutableListOf<GeoPoint>()
        var accumulated = 0.0
        var started = false

        for (i in 0 until route.geometry.lastIndex) {
            val a = route.geometry[i]
            val b = route.geometry[i + 1]
            val segLen = distanceMeters(a, b)
            if (segLen <= 0.0) continue
            val segEnd = accumulated + segLen

            if (!started && segEnd >= clampedStart) {
                val frac = ((clampedStart - accumulated) / segLen).coerceIn(0.0, 1.0)
                result += interpolate(a, b, frac)
                started = true
            }

            if (started) {
                if (segEnd < clampedEnd) {
                    if (result.lastOrNull() != b) result += b
                } else {
                    val frac = ((clampedEnd - accumulated) / segLen).coerceIn(0.0, 1.0)
                    val endPt = interpolate(a, b, frac)
                    if (result.lastOrNull() != endPt) result += endPt
                    break
                }
            }
            accumulated = segEnd
        }

        return if (result.size >= 2) result else emptyList()
    }

    /**
     * Returns the visual center point of a [CorridorTimelineItem]: the midpoint along its stretch
     * when [CorridorTimelineItem.lengthMeters] > 0, or its pin location otherwise.
     */
    fun midpointOfStretch(route: Route, item: CorridorTimelineItem): GeoPoint {
        if (route.geometry.size >= 2 && item.lengthMeters > 0.0) {
            val midDist = item.routeDistanceMeters + item.lengthMeters * 0.5
            return sampleAlongRoute(route, midDist).location
        }
        return item.location ?: sampleAlongRoute(route, item.routeDistanceMeters).location
    }

    /**
     * Samples 1..[maxSamples] exclusion points along [item] so Valhalla's `exclude_locations`
     * cleanly routes around ONLY that specific toll stretch, tunnel, ferry, or car train.
     */
    fun avoidanceSamplePoints(
        route: Route,
        item: CorridorTimelineItem,
        maxSamples: Int = 3,
    ): List<GeoPoint> {
        require(maxSamples >= 1) { "maxSamples must be >= 1" }
        if (route.geometry.size < 2) {
            return listOfNotNull(item.location)
        }
        if (item.lengthMeters < 400.0 || maxSamples == 1) {
            return listOf(midpointOfStretch(route, item))
        }
        val count = if (item.lengthMeters >= 2_500.0) maxSamples.coerceAtMost(3) else 2
        val fractions = when (count) {
            3 -> listOf(0.22, 0.50, 0.78)
            else -> listOf(0.30, 0.70)
        }
        return fractions.map { frac ->
            val d = item.routeDistanceMeters + item.lengthMeters * frac
            sampleAlongRoute(route, d).location
        }.distinct()
    }

    private fun interpolate(a: GeoPoint, b: GeoPoint, fraction: Double): GeoPoint = GeoPoint(
        latitude = a.latitude + (b.latitude - a.latitude) * fraction,
        longitude = a.longitude + (b.longitude - a.longitude) * fraction,
    )

    /**
     * Splits a [route] into contiguous ~[chunkLengthMeters] segments and returns padded
     * [BoundingBox]es sized safely under TomTom's 10,000 km² per-request limit, enabling
     * full-corridor live traffic & hazard scanning (even 4+ hours ahead).
     */
    fun corridorBoundingBoxes(
        route: Route,
        chunkLengthMeters: Double = 65_000.0,
        padDegrees: Double = 0.035,
        maxChunks: Int = 12,
    ): List<BoundingBox> {
        if (route.geometry.size < 2) return emptyList()
        val totalLen = polylineLengthMeters(route.geometry)
        if (totalLen <= 0.0) return emptyList()

        val chunkCount = kotlin.math.ceil(totalLen / chunkLengthMeters).toInt().coerceIn(1, maxChunks)
        val stepLen = totalLen / chunkCount.toDouble()
        val boxes = mutableListOf<BoundingBox>()

        for (c in 0 until chunkCount) {
            val startD = c * stepLen
            val slice = slicePolyline(route, startD, stepLen)
            if (slice.isEmpty()) continue
            val minLat = (slice.minOf { it.latitude } - padDegrees).coerceIn(-89.0, 89.0)
            val maxLat = (slice.maxOf { it.latitude } + padDegrees).coerceIn(-89.0, 89.0)
            val minLon = (slice.minOf { it.longitude } - padDegrees).coerceIn(-179.0, 179.0)
            val maxLon = (slice.maxOf { it.longitude } + padDegrees).coerceIn(-179.0, 179.0)
            boxes += BoundingBox(
                southWest = GeoPoint(minLat, minLon),
                northEast = GeoPoint(maxLat, maxLon),
            )
        }
        return boxes
    }

    /**
     * Builds a road-hugging white maneuver arrow overlay for the next upcoming important instruction
     * within [maxLookaheadMeters] of [currentDistanceMeters].
     */
    fun upcomingManeuverArrow(
        route: Route,
        currentDistanceMeters: Double,
        maxLookaheadMeters: Double = 650.0,
    ): ManeuverArrowOverlay? {
        if (route.geometry.size < 2 || route.steps.isEmpty()) return null
        val totalLen = polylineLengthMeters(route.geometry)
        if (totalLen < 25.0) return null

        val nextStep = route.steps.firstOrNull { step ->
            NavigationCameraPolicy.isImportantManeuver(step.maneuver) &&
                step.distanceFromStartMeters >= (currentDistanceMeters - 12.0) &&
                step.distanceFromStartMeters <= (currentDistanceMeters + maxLookaheadMeters)
        } ?: return null

        val isHighwayFork = nextStep.maneuver == ManeuverType.SLIGHT_LEFT ||
            nextStep.maneuver == ManeuverType.SLIGHT_RIGHT ||
            nextStep.maneuver == ManeuverType.KEEP_LEFT ||
            nextStep.maneuver == ManeuverType.KEEP_RIGHT ||
            nextStep.maneuver == ManeuverType.MERGE
        val leadIn = if (isHighwayFork) 40.0 else 26.0
        val leadOut = if (nextStep.maneuver == ManeuverType.ARRIVE) 0.0 else if (isHighwayFork) 42.0 else 28.0

        val startD = (nextStep.distanceFromStartMeters - leadIn).coerceAtLeast(0.0)
        val endD = (nextStep.distanceFromStartMeters + leadOut).coerceAtMost(totalLen)
        val span = (endD - startD).coerceAtLeast(10.0)
        val sliced = slicePolyline(route, startD, span)
        if (sliced.size < 2) return null

        val tip = sliced.last()
        val prev = sliced[sliced.lastIndex - 1]
        val tipBearing = bearingDegrees(prev, tip)
        return ManeuverArrowOverlay(
            points = sliced,
            tipLocation = tip,
            tipBearingDegrees = tipBearing,
            maneuver = nextStep.maneuver,
            distanceAheadMeters = (nextStep.distanceFromStartMeters - currentDistanceMeters).coerceAtLeast(0.0),
        )
    }
}
