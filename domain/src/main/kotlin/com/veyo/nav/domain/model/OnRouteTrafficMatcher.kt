package com.veyo.nav.domain.model

import kotlin.math.abs

/**
 * Strict on-route matcher for projecting traffic incidents & road hazards onto the Route Bar.
 *
 * Nearby off-route incidents remain visible on the map (`viewportTrafficIncidents`), while the
 * Route Bar only shows incidents that are actually on the active route in the driving direction:
 * - Point incidents (`geometry.size < 2`): cross-track distance `<= 25 m`.
 * - Stretch incidents (`geometry.size >= 2`): at least `70%` of sampled vertices within `35 m`
 *   of the route AND overall stretch bearing aligned within `45°` of the route's driving direction.
 */
object OnRouteTrafficMatcher {
    const val MAX_POINT_CROSS_TRACK_METERS = 25.0
    const val MAX_STRETCH_CROSS_TRACK_METERS = 35.0
    const val MIN_STRETCH_ON_ROUTE_FRACTION = 0.70
    const val MAX_BEARING_DIFF_DEGREES = 45.0
    private const val MAX_SAMPLED_VERTICES = 12
    private const val MIN_BEARING_SPAN_METERS = 10.0

    /**
     * Returns the entry along-track distance (in meters from route start) if [incident] lies
     * strictly on [route] in the travel direction, or `null` otherwise.
     */
    fun matchAlongTrackMeters(route: Route, incident: TrafficIncident): Double? {
        if (route.geometry.size < 2) return null

        val geom = incident.geometry
        if (geom.size < 2) {
            val proj = RouteGeometry.projectOntoRoute(route, incident.location)
            return if (proj.crossTrackMeters <= MAX_POINT_CROSS_TRACK_METERS) {
                proj.alongTrackMeters
            } else {
                null
            }
        }

        val sampled = sampleVertices(geom, MAX_SAMPLED_VERTICES)
        var onRouteCount = 0
        var minAlongTrack = Double.POSITIVE_INFINITY
        var refRouteBearing: Double? = null
        val midIdx = sampled.size / 2

        for (i in sampled.indices) {
            val proj = RouteGeometry.projectOntoRoute(route, sampled[i])
            if (proj.crossTrackMeters <= MAX_STRETCH_CROSS_TRACK_METERS) {
                onRouteCount++
                if (proj.alongTrackMeters < minAlongTrack) {
                    minAlongTrack = proj.alongTrackMeters
                }
                if (refRouteBearing == null || i == midIdx) {
                    refRouteBearing = proj.segmentBearingDegrees
                }
            }
        }

        val onRouteFraction = onRouteCount.toDouble() / sampled.size.toDouble()
        if (onRouteFraction < MIN_STRETCH_ON_ROUTE_FRACTION) return null

        val start = geom.first()
        val end = geom.last()
        if (RouteGeometry.distanceMeters(start, end) >= MIN_BEARING_SPAN_METERS) {
            val incBearing = RouteGeometry.bearingDegrees(start, end)
            val routeBearing = refRouteBearing ?: return null
            val bearingDiff = angularDifferenceDegrees(incBearing, routeBearing)
            if (bearingDiff > MAX_BEARING_DIFF_DEGREES) return null
        }

        return if (minAlongTrack.isFinite()) minAlongTrack else null
    }

    private fun sampleVertices(geometry: List<GeoPoint>, maxCount: Int): List<GeoPoint> {
        if (geometry.size <= maxCount) return geometry
        val result = ArrayList<GeoPoint>(maxCount)
        val lastIdx = geometry.lastIndex
        for (i in 0 until maxCount) {
            val idx = ((i.toLong() * lastIdx) / (maxCount - 1)).toInt().coerceIn(0, lastIdx)
            result += geometry[idx]
        }
        return result
    }

    private fun angularDifferenceDegrees(a: Double, b: Double): Double =
        abs(((a - b + 540.0) % 360.0) - 180.0)
}
