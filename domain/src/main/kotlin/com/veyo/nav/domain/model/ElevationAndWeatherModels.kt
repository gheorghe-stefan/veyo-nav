package com.veyo.nav.domain.model

import kotlin.math.abs

/**
 * Single sampled point along a route's Alpine elevation & inclination profile.
 */
data class ElevationSample(
    val distanceMeters: Double,
    val altitudeMeters: Double,
    val gradePercent: Double = 0.0,
)

/**
 * Route inclination & elevation summary highlighting steep campervan climbs (>= 8%).
 */
data class RouteElevationProfile(
    val samples: List<ElevationSample>,
    val minAltitudeMeters: Double,
    val maxAltitudeMeters: Double,
    val maxGradePercent: Double,
    val totalAscentMeters: Double,
) {
    val hasSteepCamperGrade: Boolean
        get() = maxGradePercent >= STEEP_CAMPER_GRADE_PERCENT

    companion object {
        const val STEEP_CAMPER_GRADE_PERCENT = 8.0

        fun fromRawAltitudes(
            distancesMeters: List<Double>,
            altitudesMeters: List<Double>,
            tunnelSpans: List<ClosedFloatingPointRange<Double>> = emptyList(),
        ): RouteElevationProfile? {
            if (distancesMeters.size < 2 || distancesMeters.size != altitudesMeters.size) return null

            // Interpolate linearly between entry and exit portals across tunnels / car-train bores
            // so surface DEM mountain peaks directly above a tunnel never create fake climbs.
            val adjusted = altitudesMeters.toMutableList()
            val portalBufferMeters = 150.0
            for (span in tunnelSpans) {
                val paddedStart = (span.start - portalBufferMeters).coerceAtLeast(0.0)
                val paddedEnd = span.endInclusive + portalBufferMeters
                val beforeIdx = distancesMeters.indexOfLast { it <= paddedStart }.coerceAtLeast(0)
                val afterIdx = distancesMeters.indexOfFirst { it >= paddedEnd }
                    .let { if (it == -1) distancesMeters.lastIndex else it }
                if (afterIdx <= beforeIdx + 1) continue

                val startDist = distancesMeters[beforeIdx]
                val endDist = distancesMeters[afterIdx]
                val spanDist = (endDist - startDist).coerceAtLeast(1.0)
                val startAlt = adjusted[beforeIdx]
                val endAlt = adjusted[afterIdx]
                for (k in (beforeIdx + 1) until afterIdx) {
                    val frac = ((distancesMeters[k] - startDist) / spanDist).coerceIn(0.0, 1.0)
                    adjusted[k] = startAlt + (endAlt - startAlt) * frac
                }
            }

            // Distance-weighted triangular smoothing (±220 m) removes 30 m SRTM hillside/embankment
            // quantization jitter without flattening genuine sustained Alpine climbs.
            val smoothRadiusMeters = 220.0
            val smoothed = DoubleArray(adjusted.size) { i ->
                var weightedSum = 0.0
                var weightTotal = 0.0
                val di = distancesMeters[i]
                for (j in adjusted.indices) {
                    val dist = abs(distancesMeters[j] - di)
                    if (dist < smoothRadiusMeters) {
                        val w = 1.0 - (dist / smoothRadiusMeters)
                        weightedSum += adjusted[j] * w
                        weightTotal += w
                    }
                }
                if (weightTotal > 0.0) weightedSum / weightTotal else adjusted[i]
            }

            // Compute sustained road grade over a minimum 300 m baseline so short DEM steps (~80-120 m)
            // never inflate single-pixel noise into fake 12% steep warnings.
            val minGradeSpanMeters = 300.0
            val totalRouteSpan = (distancesMeters.last() - distancesMeters.first()).coerceAtLeast(1.0)
            val samples = mutableListOf<ElevationSample>()
            var totalAscent = 0.0
            var maxAbsGrade = 0.0

            for (i in distancesMeters.indices) {
                if (i > 0) {
                    val dAltStep = smoothed[i] - smoothed[i - 1]
                    if (dAltStep > 0.0) totalAscent += dAltStep
                }

                val grade = if (i == 0) {
                    0.0
                } else {
                    var left = i - 1
                    while (left > 0 && (distancesMeters[i] - distancesMeters[left]) < minGradeSpanMeters) {
                        left--
                    }
                    val dDist = (distancesMeters[i] - distancesMeters[left]).coerceAtLeast(1.0)
                    if (totalRouteSpan >= minGradeSpanMeters && dDist < minGradeSpanMeters * 0.75) {
                        // Look forward symmetrically near the very start of the route so we still
                        // measure over >= 300 m instead of a noisy first 80 m step.
                        var right = i + 1
                        while (right < distancesMeters.lastIndex &&
                            (distancesMeters[right] - distancesMeters[left]) < minGradeSpanMeters
                        ) {
                            right++
                        }
                        val symDist = (distancesMeters[right] - distancesMeters[left]).coerceAtLeast(1.0)
                        (((smoothed[right] - smoothed[left]) / symDist) * 100.0).coerceIn(-30.0, 30.0)
                    } else {
                        (((smoothed[i] - smoothed[left]) / dDist) * 100.0).coerceIn(-30.0, 30.0)
                    }
                }
                maxAbsGrade = maxOf(maxAbsGrade, abs(grade))
                samples += ElevationSample(
                    distanceMeters = distancesMeters[i],
                    altitudeMeters = smoothed[i],
                    gradePercent = grade,
                )
            }
            return RouteElevationProfile(
                samples = samples,
                minAltitudeMeters = smoothed.min(),
                maxAltitudeMeters = smoothed.max(),
                maxGradePercent = maxAbsGrade,
                totalAscentMeters = totalAscent,
            )
        }
    }
}

/**
 * Lightweight weather snapshot at a route endpoint (Open-Meteo or cached fallback).
 */
data class WeatherSnapshot(
    val temperatureCelsius: Double,
    val windSpeedKmh: Double,
    val conditionLabel: String,
    val isPrecipitation: Boolean,
)

/**
 * Google-Maps-style detour proposal with auto-accept countdown (default 5 seconds).
 */
data class DetourProposal(
    val incident: TrafficIncident,
    val detourRoute: Route,
    val timeSavedSeconds: Long,
    val remainingCountdownSeconds: Int = 5,
)
