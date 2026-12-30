package com.veyo.nav.domain.model

/**
 * Editable draft entry inside Veyo's Google-Maps-style multi-stop & A→B Route Planner.
 * Zero network routing calls fire while the user edits, reorders, reverses, or optimizes drafts.
 */
data class RouteStopDraft(
    val id: String,
    val label: String,
    val subtitle: String? = null,
    val location: GeoPoint? = null,
    val isCurrentLocation: Boolean = false,
) {
    val isResolved: Boolean
        get() = isCurrentLocation || location != null
}

/**
 * Pure-Kotlin helper for manipulating multi-stop route drafts:
 * - Move / drag-reorder any stop
 * - Reverse entire itinerary (instant return trip)
 * - Optimize intermediate stop order (nearest-neighbor + 2-opt, keeping Start & Finish fixed)
 * - Instant offline road-distance estimate (~1.30× straight-line air distance)
 */
object RouteStopPlanner {

    fun move(stops: List<RouteStopDraft>, fromIndex: Int, toIndex: Int): List<RouteStopDraft> {
        if (fromIndex !in stops.indices || toIndex !in stops.indices || fromIndex == toIndex) {
            return stops
        }
        val mutable = stops.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }

    fun reverse(stops: List<RouteStopDraft>): List<RouteStopDraft> {
        if (stops.size < 2) return stops
        return stops.reversed()
    }

    /**
     * Optimizes intermediate stops (`indices 1..lastIndex-1`) using nearest-neighbor + 2-opt
     * while keeping Start (`0`) and Destination (`lastIndex`) fixed.
     */
    fun optimizeIntermediateStops(
        stops: List<RouteStopDraft>,
        currentGpsFallback: GeoPoint? = null,
    ): List<RouteStopDraft> {
        if (stops.size <= 3) return stops
        val start = stops.first()
        val end = stops.last()
        val startPt = start.location ?: currentGpsFallback ?: return stops
        val endPt = end.location ?: currentGpsFallback ?: return stops
        val middle = stops.subList(1, stops.lastIndex)
        if (middle.any { it.location == null && !it.isCurrentLocation }) return stops

        fun pointOf(s: RouteStopDraft): GeoPoint = s.location ?: currentGpsFallback ?: startPt

        // 1. Greedy nearest-neighbor from start
        val remaining = middle.toMutableList()
        val ordered = mutableListOf<RouteStopDraft>()
        var cursor = startPt
        while (remaining.isNotEmpty()) {
            val next = remaining.minBy { RouteGeometry.distanceMeters(cursor, pointOf(it)) }
            remaining.remove(next)
            ordered += next
            cursor = pointOf(next)
        }

        // 2. 2-opt local refinement minimizing total path length (start -> ordered -> end)
        fun totalMeters(list: List<RouteStopDraft>): Double {
            var sum = RouteGeometry.distanceMeters(startPt, pointOf(list.first()))
            for (i in 0 until list.lastIndex) {
                sum += RouteGeometry.distanceMeters(pointOf(list[i]), pointOf(list[i + 1]))
            }
            sum += RouteGeometry.distanceMeters(pointOf(list.last()), endPt)
            return sum
        }

        var improved = true
        var guard = 0
        while (improved && guard < 32) {
            improved = false
            guard++
            var bestDist = totalMeters(ordered)
            for (i in 0 until ordered.lastIndex) {
                for (k in (i + 1) until ordered.size) {
                    val candidate = ordered.toMutableList()
                    candidate.subList(i, k + 1).reverse()
                    val candDist = totalMeters(candidate)
                    if (candDist + 50.0 < bestDist) {
                        ordered.clear()
                        ordered.addAll(candidate)
                        bestDist = candDist
                        improved = true
                    }
                }
            }
        }

        return listOf(start) + ordered + listOf(end)
    }

    /**
     * Fast offline estimated road distance across all resolved consecutive stops (~1.30× air distance).
     */
    fun estimateRoadDistanceMeters(
        stops: List<RouteStopDraft>,
        currentGpsFallback: GeoPoint? = null,
    ): Double {
        val points = stops.mapNotNull { it.location ?: if (it.isCurrentLocation) currentGpsFallback else null }
        if (points.size < 2) return 0.0
        var airSum = 0.0
        for (i in 0 until points.lastIndex) {
            airSum += RouteGeometry.distanceMeters(points[i], points[i + 1])
        }
        return airSum * 1.30
    }
}
