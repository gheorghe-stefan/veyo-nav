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

            val samples = mutableListOf<ElevationSample>()
            var totalAscent = 0.0
            var maxAbsGrade = 0.0

            for (i in distancesMeters.indices) {
                val grade = if (i == 0) {
                    0.0
                } else {
                    val dDist = (distancesMeters[i] - distancesMeters[i - 1]).coerceAtLeast(1.0)
                    val dAlt = adjusted[i] - adjusted[i - 1]
                    if (dAlt > 0.0) totalAscent += dAlt
                    ((dAlt / dDist) * 100.0).coerceIn(-30.0, 30.0)
                }
                maxAbsGrade = maxOf(maxAbsGrade, abs(grade))
                samples += ElevationSample(
                    distanceMeters = distancesMeters[i],
                    altitudeMeters = adjusted[i],
                    gradePercent = grade,
                )
            }
            return RouteElevationProfile(
                samples = samples,
                minAltitudeMeters = adjusted.min(),
                maxAltitudeMeters = adjusted.max(),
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
