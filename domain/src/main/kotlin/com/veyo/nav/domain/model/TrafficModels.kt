package com.veyo.nav.domain.model

enum class TrafficSeverity {
    LOW,
    MODERATE,
    SEVERE,
    CLOSED,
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
) {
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
