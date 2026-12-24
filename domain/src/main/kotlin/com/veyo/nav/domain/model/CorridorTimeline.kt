package com.veyo.nav.domain.model

enum class CorridorItemType {
    BORDER,
    TOLL,
    TUNNEL,
    PARKING,
    TRAFFIC,
}

/**
 * A single upcoming event projected onto the active route at distance [routeDistanceMeters] (`s`).
 */
data class CorridorTimelineItem(
    val id: String,
    val type: CorridorItemType,
    val routeDistanceMeters: Double,
    val label: String,
    val details: String? = null,
) {
    init {
        require(id.isNotBlank()) { "CorridorTimelineItem id must not be blank" }
        require(routeDistanceMeters.isFinite() && routeDistanceMeters >= 0.0) {
            "routeDistanceMeters must be >= 0, was $routeDistanceMeters"
        }
        require(label.isNotBlank()) { "CorridorTimelineItem label must not be blank" }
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
}
