package com.veyo.nav.domain.model

enum class TrafficSeverity {
    LOW,
    MODERATE,
    SEVERE,
    CLOSED,
}

/**
 * Semantic traffic / road hazard category for Set 3 Minimalist Neon badges on both the map
 * and the vertical Route Bar.
 */
enum class TrafficHazardKind(val accentHex: String) {
    ROAD_CLOSED("#F87171"),
    HEAVY_TRAFFIC("#F87171"),
    ACCIDENT("#F87171"),
    LANE_CLOSED("#FB923C"),
    ROADWORKS("#FB923C"),
    MODERATE_TRAFFIC("#FB923C"),
    DANGEROUS_CONDITIONS("#FB923C"),
    ICE_SNOW("#38BDF8"),
    RAIN_FLOOD("#38BDF8"),
    FOG("#CBD5E1"),
    WIND("#7DD3FC"),
    LIGHT_TRAFFIC("#FACC15"),
}

object TrafficHazardClassifier {
    fun classify(
        iconCategory: Int? = null,
        severity: TrafficSeverity,
        categoryLabel: String? = null,
        description: String = "",
    ): TrafficHazardKind {
        when (iconCategory) {
            8 -> return TrafficHazardKind.ROAD_CLOSED
            7 -> return TrafficHazardKind.LANE_CLOSED
            9 -> return TrafficHazardKind.ROADWORKS
            1 -> return TrafficHazardKind.ACCIDENT
            5 -> return TrafficHazardKind.ICE_SNOW
            4, 11 -> return TrafficHazardKind.RAIN_FLOOD
            2 -> return TrafficHazardKind.FOG
            10 -> return TrafficHazardKind.WIND
            3, 14 -> return TrafficHazardKind.DANGEROUS_CONDITIONS
            6 -> return when (severity) {
                TrafficSeverity.CLOSED, TrafficSeverity.SEVERE -> TrafficHazardKind.HEAVY_TRAFFIC
                TrafficSeverity.MODERATE -> TrafficHazardKind.MODERATE_TRAFFIC
                TrafficSeverity.LOW -> TrafficHazardKind.LIGHT_TRAFFIC
            }
        }
        val text = "${categoryLabel.orEmpty()} $description".lowercase()
        return when {
            "lane closed" in text || "lane closure" in text -> TrafficHazardKind.LANE_CLOSED
            "roadworks" in text || "construction" in text || "maintenance" in text -> TrafficHazardKind.ROADWORKS
            "snow" in text || "ice" in text || "icy" in text || "frost" in text || "slippery" in text ->
                TrafficHazardKind.ICE_SNOW
            "flood" in text || "rain" in text || "aquaplaning" in text -> TrafficHazardKind.RAIN_FLOOD
            "fog" in text || "mist" in text || "visibility" in text -> TrafficHazardKind.FOG
            "wind" in text || "gust" in text || "storm" in text -> TrafficHazardKind.WIND
            "accident" in text || "crash" in text || "collision" in text -> TrafficHazardKind.ACCIDENT
            "road closed" in text || "blocked" in text -> TrafficHazardKind.ROAD_CLOSED
            else -> when (severity) {
                TrafficSeverity.CLOSED -> TrafficHazardKind.ROAD_CLOSED
                TrafficSeverity.SEVERE -> TrafficHazardKind.HEAVY_TRAFFIC
                TrafficSeverity.MODERATE -> TrafficHazardKind.MODERATE_TRAFFIC
                TrafficSeverity.LOW -> TrafficHazardKind.LIGHT_TRAFFIC
            }
        }
    }
}

/**
 * Congestion or traffic incident along a route or within a geographic bounding box.
 */
data class TrafficIncident(
    val id: String,
    val location: GeoPoint,
    val geometry: List<GeoPoint> = emptyList(),
    val routeDistanceMeters: Double? = null,
    val lengthMeters: Double,
    val delaySeconds: Long,
    val severity: TrafficSeverity,
    val description: String,
    val categoryLabel: String? = null,
    val isPersistentHazard: Boolean = false,
    val hazardKind: TrafficHazardKind? = null,
) {
    val resolvedHazardKind: TrafficHazardKind
        get() = hazardKind ?: TrafficHazardClassifier.classify(
            severity = severity,
            categoryLabel = categoryLabel,
            description = description,
        )

    init {
        require(id.isNotBlank()) { "TrafficIncident id must not be blank" }
        if (routeDistanceMeters != null) {
            require(routeDistanceMeters.isFinite() && routeDistanceMeters >= 0.0) {
                "routeDistanceMeters must be >= 0, was $routeDistanceMeters"
            }
        }
        require(lengthMeters.isFinite() && lengthMeters >= 0.0) {
            "lengthMeters must be >= 0, was $lengthMeters"
        }
        require(delaySeconds >= 0L) { "delaySeconds must be >= 0, was $delaySeconds" }
    }
}
