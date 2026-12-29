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
    WAYPOINT,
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
    val isAutoAvoided: Boolean = false,
    val lengthMeters: Double = 0.0,
) {
    init {
        require(id.isNotBlank()) { "AvoidedRouteSection id must not be blank" }
        require(label.isNotBlank()) { "AvoidedRouteSection label must not be blank" }
        require(excludePoints.isNotEmpty() || type == CorridorItemType.CAR_TRAIN || type == CorridorItemType.FERRY) {
            "AvoidedRouteSection requires at least one excludePoint"
        }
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
    val hazardKind: TrafficHazardKind? = null,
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
 * Single event node placed on the fixed continuous virtual Route Bar track (in `dp`).
 */
data class RouteBarNode(
    val item: CorridorTimelineItem,
    val startPositionDp: Double,
    val endPositionDp: Double,
)

/**
 * Subtle km indicator placed in the middle of a long empty stretch on the continuous Route Bar.
 */
data class RouteBarGapHint(
    val distanceMeters: Double,
    val centerPositionDp: Double,
    val startDistanceMeters: Double = 0.0,
)

/**
 * Fixed log-compressed continuous virtual Route Bar layout mapping real route meters to `dp`
 * so dragging scrolls 1:1 with zero rescaling, zero batch jumping, and guaranteed icon spacing.
 */
data class RouteBarTrack(
    val totalRouteLengthMeters: Double,
    val totalTrackDp: Double,
    val nodes: List<RouteBarNode>,
    val gapHints: List<RouteBarGapHint>,
    val anchors: List<Pair<Double, Double>>,
) {
    fun distanceToTrackDp(routeDistanceMeters: Double): Double {
        if (totalRouteLengthMeters <= 0.0 || anchors.isEmpty()) return 0.0
        val target = routeDistanceMeters.coerceIn(0.0, totalRouteLengthMeters)
        if (anchors.size == 1) return anchors.first().second
        for (i in 0 until anchors.lastIndex) {
            val (d0, y0) = anchors[i]
            val (d1, y1) = anchors[i + 1]
            if (target <= d1) {
                val span = d1 - d0
                if (span <= 1e-9) return y1
                val frac = ((target - d0) / span).coerceIn(0.0, 1.0)
                return y0 + frac * (y1 - y0)
            }
        }
        return anchors.last().second
    }

    fun trackDpToDistanceMeters(trackDp: Double): Double {
        if (totalTrackDp <= 0.0 || anchors.isEmpty()) return 0.0
        val target = trackDp.coerceIn(0.0, totalTrackDp)
        if (anchors.size == 1) return anchors.first().first
        for (i in 0 until anchors.lastIndex) {
            val (d0, y0) = anchors[i]
            val (d1, y1) = anchors[i + 1]
            if (target <= y1) {
                val span = y1 - y0
                if (span <= 1e-9) return d1
                val frac = ((target - y0) / span).coerceIn(0.0, 1.0)
                return d0 + frac * (d1 - d0)
            }
        }
        return anchors.last().first
    }
}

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

    /**
     * Lays out the entire route onto a single fixed continuous virtual track (in `dp`) using
     * monotonic log-compressed spacing:
     * - Clustered events always get at least [minEventSpacingDp] (zero overlap).
     * - Long empty stretches compress smoothly toward [maxGapDp] with a [RouteBarGapHint].
     */
    fun buildContinuousTrack(
        totalRouteLengthMeters: Double,
        items: Iterable<CorridorTimelineItem>,
        enabledTypes: Set<CorridorItemType> = CorridorItemType.entries.toSet(),
        minEventSpacingDp: Double = 44.0,
        logScaleDp: Double = 28.0,
        maxGapDp: Double = 130.0,
        gapHintThresholdMeters: Double = 15_000.0,
    ): RouteBarTrack {
        val safeTotalMeters = totalRouteLengthMeters.coerceAtLeast(0.0)
        val effectiveMaxGap = maxGapDp.coerceAtLeast(minEventSpacingDp)
        val sorted = items
            .asSequence()
            .filter { it.type in enabledTypes }
            .map { item ->
                val clamped = item.routeDistanceMeters.coerceIn(0.0, safeTotalMeters)
                if (clamped == item.routeDistanceMeters) item else item.copy(routeDistanceMeters = clamped)
            }
            .sortedWith(compareBy<CorridorTimelineItem> { it.routeDistanceMeters }.thenBy { it.id })
            .toList()

        fun computeGapDp(deltaMeters: Double, isEdge: Boolean): Double {
            val km = deltaMeters.coerceAtLeast(0.0) / 1_000.0
            return if (!isEdge) {
                (minEventSpacingDp + logScaleDp * kotlin.math.ln(1.0 + km / 3.0))
                    .coerceIn(minEventSpacingDp, effectiveMaxGap)
            } else if (deltaMeters < 100.0) {
                18.0
            } else {
                (24.0 + logScaleDp * kotlin.math.ln(1.0 + km / 3.0))
                    .coerceIn(24.0, effectiveMaxGap)
            }
        }

        val anchors = mutableListOf(0.0 to 0.0)
        val gapHints = mutableListOf<RouteBarGapHint>()
        val placedStarts = mutableListOf<Pair<CorridorTimelineItem, Double>>()

        var currentDp = 0.0
        var prevMeters = 0.0

        sorted.forEachIndexed { idx, event ->
            val delta = (event.routeDistanceMeters - prevMeters).coerceAtLeast(0.0)
            val gap = computeGapDp(delta, isEdge = idx == 0)
            if (delta >= gapHintThresholdMeters) {
                gapHints += RouteBarGapHint(
                    distanceMeters = delta,
                    centerPositionDp = currentDp + gap * 0.5,
                    startDistanceMeters = prevMeters,
                )
            }
            val nodeStartDp = currentDp + gap
            placedStarts += event to nodeStartDp
            anchors += event.routeDistanceMeters to nodeStartDp
            currentDp = nodeStartDp
            prevMeters = event.routeDistanceMeters
        }

        val totalTrackDp = if (sorted.isEmpty()) {
            val km = safeTotalMeters / 1_000.0
            val span = (64.0 + logScaleDp * kotlin.math.ln(1.0 + km / 3.0)).coerceIn(80.0, effectiveMaxGap)
            if (safeTotalMeters >= gapHintThresholdMeters) {
                gapHints += RouteBarGapHint(
                    distanceMeters = safeTotalMeters,
                    centerPositionDp = span * 0.5,
                    startDistanceMeters = 0.0,
                )
            }
            span
        } else {
            val tailDelta = (safeTotalMeters - prevMeters).coerceAtLeast(0.0)
            val tailGap = computeGapDp(tailDelta, isEdge = true)
            if (tailDelta >= gapHintThresholdMeters) {
                gapHints += RouteBarGapHint(
                    distanceMeters = tailDelta,
                    centerPositionDp = currentDp + tailGap * 0.5,
                    startDistanceMeters = prevMeters,
                )
            }
            currentDp + tailGap
        }
        anchors += safeTotalMeters to totalTrackDp

        val tempTrack = RouteBarTrack(
            totalRouteLengthMeters = safeTotalMeters,
            totalTrackDp = totalTrackDp,
            nodes = emptyList(),
            gapHints = gapHints,
            anchors = anchors,
        )

        val nodes = placedStarts.map { (item, startDp) ->
            val endDp = if (item.lengthMeters > 0.0) {
                val endMeters = (item.routeDistanceMeters + item.lengthMeters).coerceAtMost(safeTotalMeters)
                tempTrack.distanceToTrackDp(endMeters)
                    .coerceAtLeast(startDp + 12.0)
                    .coerceAtMost(totalTrackDp)
            } else {
                startDp
            }
            RouteBarNode(
                item = item,
                startPositionDp = startDp,
                endPositionDp = endDp,
            )
        }

        return tempTrack.copy(nodes = nodes)
    }
}
