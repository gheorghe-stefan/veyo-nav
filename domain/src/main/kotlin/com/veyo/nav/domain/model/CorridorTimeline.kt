package com.veyo.nav.domain.model

enum class CorridorItemType {
    BORDER,
    TOLL,
    TUNNEL,
    PARKING,
    FUEL,
    TRAFFIC,
    CLOSED_LANE,
    DIVERSION,
}

/**
 * A single upcoming event (point or stretch) projected onto the active route at distance
 * [routeDistanceMeters] (`s`).
 */
data class CorridorTimelineItem(
    val id: String,
    val type: CorridorItemType,
    val routeDistanceMeters: Double,
    val label: String,
    val details: String? = null,
    val location: GeoPoint? = null,
    val lengthMeters: Double = 0.0,
    val fromCountryCode: String? = null,
    val toCountryCode: String? = null,
) {
    init {
        require(id.isNotBlank()) { "CorridorTimelineItem id must not be blank" }
        require(routeDistanceMeters.isFinite() && routeDistanceMeters >= 0.0) {
            "routeDistanceMeters must be >= 0, was $routeDistanceMeters"
        }
        require(label.isNotBlank()) { "CorridorTimelineItem label must not be blank" }
        require(lengthMeters.isFinite() && lengthMeters >= 0.0) {
            "lengthMeters must be >= 0, was $lengthMeters"
        }
    }
}

/**
 * Filter configuration for the TomTom-style right-hand corridor lookahead rail.
 */
data class CorridorTimelineConfig(
    val lookaheadMeters: Double,
    val enabledTypes: Set<CorridorItemType> = CorridorItemType.entries.toSet(),
) {
    init {
        require(lookaheadMeters.isFinite() && lookaheadMeters >= 0.0) {
            "lookaheadMeters must be >= 0, was $lookaheadMeters"
        }
    }
}

/**
 * Output of adaptive TomTom-style Route Bar horizon sizing and forward-only scrolling.
 */
data class AdaptiveCorridorWindow(
    val windowStartMeters: Double,
    val horizonMeters: Double,
    val items: List<CorridorTimelineItem>,
)

/**
 * Projects upcoming borders, tolls, tunnels, parkings, and traffic onto the active route distance
 * `s` (in meters), filtering by lookahead threshold and enabled item types, and sorting ascending
 * by route distance.
 */
class CorridorTimelineBuilder {
    fun build(
        currentRouteDistanceMeters: Double,
        items: Iterable<CorridorTimelineItem>,
        config: CorridorTimelineConfig,
    ): List<CorridorTimelineItem> {
        require(currentRouteDistanceMeters.isFinite() && currentRouteDistanceMeters >= 0.0) {
            "currentRouteDistanceMeters must be >= 0, was $currentRouteDistanceMeters"
        }

        val maxDistanceMeters = currentRouteDistanceMeters + config.lookaheadMeters
        return items
            .asSequence()
            .filter { it.type in config.enabledTypes }
            .filter {
                it.routeDistanceMeters >= currentRouteDistanceMeters &&
                    it.routeDistanceMeters <= maxDistanceMeters
            }
            .sortedWith(
                compareBy<CorridorTimelineItem> { it.routeDistanceMeters }
                    .thenBy { it.id },
            )
            .toList()
    }

    /**
     * Computes a TomTom-style adaptive Route Bar window:
     * - Forward-only scrolling: [scrollOffsetMeters] is strictly clamped to `>= 0.0` (never behind vehicle).
     * - Dense road (more than [maxVisibleItems] upcoming events): takes the first [maxVisibleItems]
     *   events and tightens [AdaptiveCorridorWindow.horizonMeters] proportionally around them.
     * - Sparse road (few events): expands horizon across the remaining route (up to [maxHorizonMeters]).
     */
    fun buildAdaptiveWindow(
        currentRouteDistanceMeters: Double,
        scrollOffsetMeters: Double,
        totalRouteLengthMeters: Double,
        items: Iterable<CorridorTimelineItem>,
        enabledTypes: Set<CorridorItemType> = CorridorItemType.entries.toSet(),
        maxVisibleItems: Int = 5,
        minHorizonMeters: Double = 5_000.0,
        maxHorizonMeters: Double = 200_000.0,
    ): AdaptiveCorridorWindow {
        require(currentRouteDistanceMeters.isFinite() && currentRouteDistanceMeters >= 0.0) {
            "currentRouteDistanceMeters must be >= 0, was $currentRouteDistanceMeters"
        }
        require(maxVisibleItems > 0) { "maxVisibleItems must be > 0" }

        val remainingTotal = (totalRouteLengthMeters - currentRouteDistanceMeters).coerceAtLeast(0.0)
        val clampedScroll = scrollOffsetMeters.coerceIn(0.0, (remainingTotal - minHorizonMeters).coerceAtLeast(0.0))
        val windowStart = currentRouteDistanceMeters + clampedScroll
        val remainingFromWindow = (totalRouteLengthMeters - windowStart).coerceAtLeast(minHorizonMeters)
        val effectiveMaxHorizon = maxHorizonMeters.coerceAtLeast(minHorizonMeters)

        val upcoming = items
            .asSequence()
            .filter { it.type in enabledTypes }
            .filter { it.routeDistanceMeters >= windowStart && it.routeDistanceMeters <= windowStart + effectiveMaxHorizon }
            .sortedWith(compareBy<CorridorTimelineItem> { it.routeDistanceMeters }.thenBy { it.id })
            .toList()

        if (upcoming.size > maxVisibleItems) {
            val capped = upcoming.take(maxVisibleItems)
            val farthestDelta = (capped.last().routeDistanceMeters - windowStart).coerceAtLeast(0.0)
            val adaptiveHorizon = (farthestDelta * 1.18).coerceIn(minHorizonMeters, effectiveMaxHorizon)
            return AdaptiveCorridorWindow(
                windowStartMeters = windowStart,
                horizonMeters = adaptiveHorizon,
                items = capped,
            )
        }

        val expandedHorizon = remainingFromWindow.coerceIn(minHorizonMeters, effectiveMaxHorizon)
        return AdaptiveCorridorWindow(
            windowStartMeters = windowStart,
            horizonMeters = expandedHorizon,
            items = upcoming,
        )
    }
}
