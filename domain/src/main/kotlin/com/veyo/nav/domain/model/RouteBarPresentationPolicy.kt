package com.veyo.nav.domain.model

import kotlin.math.roundToInt

data class RouteBarNodePlacement(
    val isVisible: Boolean,
    val anchorTrackDp: Float,
    val visibleStartDp: Float,
    val visibleEndDp: Float,
)

/**
 * Pure-Kotlin presentation rules for the TomTom-style vertical Route Bar:
 * - Quantizes displayed distances into calm, readable automotive steps (no 905m -> 899m -> 890m jitter).
 * - Distinguishes point POIs (dot on spine + right-side triangle callout) from stretch events
 *   (highlighted colored bar on spine + right-side triangle callout anchored inside the remaining stretch).
 * - Hides both point and stretch events immediately once their end point is passed.
 */
object RouteBarPresentationPolicy {

    fun formatDistance(meters: Double): String {
        val m = meters.coerceAtLeast(0.0)
        return when {
            m <= 0.0 -> "0m"
            m < 15.0 -> "10m"
            m < 35.0 -> "20m"
            m < 75.0 -> "50m"
            m < 275.0 -> "${((m / 50.0).roundToInt() * 50)}m"
            m < 950.0 -> "${((m / 100.0).roundToInt() * 100).coerceAtMost(900)}m"
            m < 5_000.0 -> {
                val halfKms = (m / 500.0).roundToInt().coerceAtLeast(2)
                if (halfKms % 2 == 0) "${halfKms / 2}km" else "${halfKms / 2}.5km"
            }
            m < 50_000.0 -> "${(m / 1_000.0).roundToInt()}km"
            else -> "${((m / 5_000.0).roundToInt() * 5)}km"
        }
    }

    /**
     * Rounds the main green turn guidance distance into smooth driver-friendly steps:
     * - `>= 950 m`: km with 1 decimal place (e.g. `1.0 km`, `18.7 km`).
     * - `100 m .. 949 m`: 100 m steps (e.g. `900 m`, `500 m`, `100 m`).
     * - `5 m .. 99 m`: 10 m steps (e.g. `90 m`, `80 m`, ..., `10 m`).
     * - `< 5 m`: hidden (`""`) so the final `0 m` step is not shown.
     */
    fun formatTurnDistance(meters: Double): String {
        val m = meters.coerceAtLeast(0.0)
        return when {
            m < 5.0 -> ""
            m < 100.0 -> "${((m / 10.0).roundToInt() * 10).coerceIn(10, 100)} m"
            m < 950.0 -> "${((m / 100.0).roundToInt() * 100).coerceIn(100, 900)} m"
            else -> String.format(java.util.Locale.US, "%.1f km", m / 1_000.0)
        }
    }

    fun isPointCallout(item: CorridorTimelineItem): Boolean {
        if (item.lengthMeters > 0.0) return false
        return when (item.type) {
            CorridorItemType.TUNNEL,
            CorridorItemType.TRAFFIC,
            CorridorItemType.CLOSED_LANE,
            CorridorItemType.CAR_TRAIN,
            CorridorItemType.FERRY,
            -> false
            CorridorItemType.FUEL,
            CorridorItemType.PARKING,
            CorridorItemType.BORDER,
            CorridorItemType.TOLL,
            CorridorItemType.DIVERSION,
            CorridorItemType.WAYPOINT,
            -> true
        }
    }

    fun isStretchEvent(item: CorridorTimelineItem): Boolean = !isPointCallout(item)

    fun computeNodePlacement(
        item: CorridorTimelineItem,
        startTrackDp: Float,
        endTrackDp: Float,
        currentRouteDistanceMeters: Double,
        viewBottomTrackDp: Float,
        viewTopTrackDp: Float,
        isScrolled: Boolean,
    ): RouteBarNodePlacement {
        val isStretch = isStretchEvent(item)
        val itemEndMeters = item.routeDistanceMeters + item.lengthMeters.coerceAtLeast(0.0)
        if (!isScrolled && currentRouteDistanceMeters > itemEndMeters) {
            return RouteBarNodePlacement(false, startTrackDp, startTrackDp, startTrackDp)
        }
        if (!isStretch) {
            val visible = startTrackDp >= viewBottomTrackDp && startTrackDp <= viewTopTrackDp + 24f
            return RouteBarNodePlacement(visible, startTrackDp, startTrackDp, startTrackDp)
        }
        val effectiveEnd = maxOf(endTrackDp, startTrackDp + 8f)
        if (effectiveEnd <= viewBottomTrackDp || startTrackDp > viewTopTrackDp + 24f) {
            return RouteBarNodePlacement(false, startTrackDp, startTrackDp, effectiveEnd)
        }
        val visStart = maxOf(startTrackDp, viewBottomTrackDp)
        val visEnd = minOf(effectiveEnd, viewTopTrackDp)
        if (visEnd < visStart) {
            return RouteBarNodePlacement(false, visStart, visStart, visEnd)
        }
        val span = visEnd - visStart
        val anchor = if (span <= 32f) {
            (visStart + visEnd) * 0.5f
        } else {
            visStart + 16f
        }
        return RouteBarNodePlacement(
            isVisible = true,
            anchorTrackDp = anchor.coerceIn(visStart, visEnd),
            visibleStartDp = visStart,
            visibleEndDp = visEnd,
        )
    }
}
