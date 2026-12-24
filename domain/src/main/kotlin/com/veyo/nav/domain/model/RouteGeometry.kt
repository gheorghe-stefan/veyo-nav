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
}
