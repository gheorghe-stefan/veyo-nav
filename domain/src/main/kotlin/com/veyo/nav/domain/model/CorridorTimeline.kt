package com.veyo.nav.domain.model

enum class CorridorItemType {
    BORDER,
    TOLL,
    TUNNEL,
    CAR_TRAIN,
    FERRY,
    PARKING,
    FUEL,
    TRAFFIC,
    CLOSED_LANE,
    DIVERSION,
    ;

    /**
     * Whether this corridor item represents an individually avoidable route decision
     * surfaced in Route Overview (toll stretches, car trains, ferries, tunnels).
     */
    val isRouteDecisionSection: Boolean
        get() = this == TOLL || this == CAR_TRAIN || this == FERRY || this == TUNNEL

    /**
     * Whether the user can tap "Avoid" on this specific section or live traffic hazard.
     */
    val isAvoidableSection: Boolean
        get() = isRouteDecisionSection || this == TRAFFIC || this == CLOSED_LANE
}

/**
 * A specific route decision (e.g. a single toll stretch, tunnel, car train, or ferry)
 * that the user explicitly chose to avoid on the current trip without disabling all
 * other features globally.
 */
data class AvoidedRouteSection(
    val id: String,
    val label: String,
    val type: CorridorItemType,
    val excludePoints: List<GeoPoint>,
) {
    init {
        require(id.isNotBlank()) { "AvoidedRouteSection id must not be blank" }
        require(label.isNotBlank()) { "AvoidedRouteSection label must not be blank" }
        require(excludePoints.isNotEmpty()) { "AvoidedRouteSection requires at least one excludePoint" }
    }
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
    val reachesDestination: Boolean = false,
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
        val effectiveMaxHorizon = maxHorizonMeters.coerceAtLeast(minHorizonMeters)
        val maxScrollForFullWindow = (remainingTotal - minHorizonMeters).coerceAtLeast(0.0)
        val clampedScroll = scrollOffsetMeters.coerceIn(0.0, maxScrollForFullWindow)
        var windowStart = currentRouteDistanceMeters + clampedScroll
        var remainingFromWindow = (totalRouteLengthMeters - windowStart).coerceAtLeast(0.0)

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
            val reachesEnd = totalRouteLengthMeters > 0.0 &&
                (windowStart + adaptiveHorizon) >= (totalRouteLengthMeters - 150.0)
            return AdaptiveCorridorWindow(
                windowStartMeters = windowStart,
                horizonMeters = adaptiveHorizon,
                items = capped,
                reachesDestination = reachesEnd,
            )
        }

        // True sliding window at the end of the route: keep full window width [totalLen - W .. totalLen]
        // instead of squishing the window down to 5 km when scrolled to the finish.
        if (remainingTotal > effectiveMaxHorizon && remainingFromWindow < effectiveMaxHorizon) {
            windowStart = (totalRouteLengthMeters - effectiveMaxHorizon).coerceAtLeast(currentRouteDistanceMeters)
            remainingFromWindow = (totalRouteLengthMeters - windowStart).coerceAtLeast(0.0)
        }
        val finalUpcoming = items
            .asSequence()
            .filter { it.type in enabledTypes }
            .filter { it.routeDistanceMeters >= windowStart && it.routeDistanceMeters <= windowStart + effectiveMaxHorizon }
            .sortedWith(compareBy<CorridorTimelineItem> { it.routeDistanceMeters }.thenBy { it.id })
            .take(maxVisibleItems)
            .toList()
        val expandedHorizon = remainingFromWindow.coerceIn(minHorizonMeters, effectiveMaxHorizon)
        val reachesEnd = totalRouteLengthMeters > 0.0 &&
            (windowStart + expandedHorizon) >= (totalRouteLengthMeters - 150.0)
        return AdaptiveCorridorWindow(
            windowStartMeters = windowStart,
            horizonMeters = expandedHorizon,
            items = finalUpcoming,
            reachesDestination = reachesEnd,
        )
    }

    /**
     * Event-aware Route Bar sliding-window scroll helper:
     * - Slides the window forward toward the destination or back toward the vehicle (clamped >= 0).
     * - Stops cleanly as soon as the destination enters the top of the sliding window.
     */
    fun computeSmartScrollOffset(
        currentRouteDistanceMeters: Double,
        currentScrollOffsetMeters: Double,
        deltaMeters: Double,
        totalRouteLengthMeters: Double,
        items: Iterable<CorridorTimelineItem>,
        enabledTypes: Set<CorridorItemType> = CorridorItemType.entries.toSet(),
        currentVisibleCount: Int,
        currentHorizonMeters: Double = 5_000.0,
        minHorizonMeters: Double = 5_000.0,
        maxHorizonMeters: Double = 25_000.0,
    ): Double {
        val remainingTotal = (totalRouteLengthMeters - currentRouteDistanceMeters).coerceAtLeast(0.0)
        val effectiveWindow = if (currentVisibleCount >= 5) {
            minHorizonMeters
        } else {
            maxHorizonMeters.coerceAtLeast(minHorizonMeters)
        }
        val maxOffset = (remainingTotal - effectiveWindow).coerceAtLeast(0.0)
        if (maxOffset <= 0.0) return 0.0

        val currentWindowStart = currentRouteDistanceMeters + currentScrollOffsetMeters
        val visibleEnd = currentWindowStart + currentHorizonMeters.coerceAtLeast(minHorizonMeters)
        val enabledSorted = items
            .asSequence()
            .filter { it.type in enabledTypes }
            .sortedBy { it.routeDistanceMeters }
            .toList()

        if (deltaMeters > 0.0) {
            val multiplier = when {
                currentVisibleCount == 0 -> 5.0
                currentVisibleCount == 1 -> 2.2
                else -> 1.0
            }
            val boosted = deltaMeters * multiplier
            var nextOffset = currentScrollOffsetMeters + boosted

            // Only brake for UNSEEN events strictly beyond the current visible window so visible
            // events can always be scrolled past cleanly all the way to the finish flag.
            if (multiplier > 1.0) {
                val nextUnseen = enabledSorted.firstOrNull { it.routeDistanceMeters > visibleEnd }
                if (nextUnseen != null) {
                    val arrivalOffset = (nextUnseen.routeDistanceMeters - currentRouteDistanceMeters - minHorizonMeters * 0.85)
                        .coerceAtLeast(currentScrollOffsetMeters + deltaMeters)
                    if (nextOffset > arrivalOffset) {
                        nextOffset = arrivalOffset
                    }
                }
            }
            return nextOffset.coerceIn(0.0, maxOffset)
        } else if (deltaMeters < 0.0) {
            val multiplier = if (currentVisibleCount == 0) 3.5 else 1.0
            return (currentScrollOffsetMeters + deltaMeters * multiplier).coerceIn(0.0, maxOffset)
        }
        return currentScrollOffsetMeters.coerceIn(0.0, maxOffset)
    }
}
