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
    const val MAX_BIDIRECTIONAL_CLOSURE_CENTERLINE_METERS = 8.0
    const val MIN_STRETCH_ON_ROUTE_FRACTION = 0.70
    const val MIN_CLOSED_STRETCH_ON_ROUTE_FRACTION = 0.35
    const val MAX_BEARING_DIFF_DEGREES = 45.0
    private const val MAX_SAMPLED_VERTICES = 16
    private const val MIN_BEARING_SPAN_METERS = 10.0

    /**
     * Returns the entry along-track distance (in meters from route start) if [incident] lies
     * strictly on [route] in the travel direction, or `null` otherwise.
     *
     * Full road closures ([TrafficSeverity.CLOSED]) additionally match:
     * - Partial overlaps (`>= 35%` and `>= 2` vertices) for branching mountain-pass closures
     *   (e.g. Bormio ↔ Umbrail + Stelvio).
     * - Reversed-direction single-carriageway closures (`bearingDiff >= 135°`) ONLY when the
     *   matched centerline lies within `8 m` (still rejecting divided-highway opposite carriageways).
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
        val matchedPoints = ArrayList<Pair<GeoPoint, RouteProjection>>(sampled.size)
        var minAlongTrack = Double.POSITIVE_INFINITY
        var sumCrossTrack = 0.0

        for (pt in sampled) {
            val proj = RouteGeometry.projectOntoRoute(route, pt)
            if (proj.crossTrackMeters <= MAX_STRETCH_CROSS_TRACK_METERS) {
                matchedPoints += pt to proj
                sumCrossTrack += proj.crossTrackMeters
                if (proj.alongTrackMeters < minAlongTrack) {
                    minAlongTrack = proj.alongTrackMeters
                }
            }
        }

        val isClosed = incident.severity == TrafficSeverity.CLOSED
        val requiredFraction = if (isClosed) {
            MIN_CLOSED_STRETCH_ON_ROUTE_FRACTION
        } else {
            MIN_STRETCH_ON_ROUTE_FRACTION
        }
        val onRouteFraction = matchedPoints.size.toDouble() / sampled.size.toDouble()
        if (matchedPoints.size < 2 || onRouteFraction < requiredFraction) return null

        val firstMatch = matchedPoints.first()
        val lastMatch = matchedPoints.last()
        val spanMeters = RouteGeometry.distanceMeters(firstMatch.first, lastMatch.first)
        if (spanMeters >= MIN_BEARING_SPAN_METERS) {
            val incBearing = RouteGeometry.bearingDegrees(firstMatch.first, lastMatch.first)
            val routeStartPt = RouteGeometry.sampleAlongRoute(route, firstMatch.second.alongTrackMeters).location
            val routeEndPt = RouteGeometry.sampleAlongRoute(route, lastMatch.second.alongTrackMeters).location
            val routeSpanMeters = RouteGeometry.distanceMeters(routeStartPt, routeEndPt)
            val routeBearing = if (routeSpanMeters >= MIN_BEARING_SPAN_METERS) {
                // Compare overall direction across the matched span (robust against zigzag Alpine hairpins!)
                if (lastMatch.second.alongTrackMeters >= firstMatch.second.alongTrackMeters) {
                    RouteGeometry.bearingDegrees(routeStartPt, routeEndPt)
                } else {
                    RouteGeometry.bearingDegrees(routeEndPt, routeStartPt)
                }
            } else {
                firstMatch.second.segmentBearingDegrees
            }

            val bearingDiff = angularDifferenceDegrees(incBearing, routeBearing)
            if (bearingDiff > MAX_BEARING_DIFF_DEGREES) {
                val avgCrossTrack = sumCrossTrack / matchedPoints.size.toDouble()
                val isBidirectionalSingleCarriagewayClosure = isClosed &&
                    bearingDiff >= (180.0 - MAX_BEARING_DIFF_DEGREES) &&
                    avgCrossTrack <= MAX_BIDIRECTIONAL_CLOSURE_CENTERLINE_METERS
                if (!isBidirectionalSingleCarriagewayClosure) {
                    return null
                }
            }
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
