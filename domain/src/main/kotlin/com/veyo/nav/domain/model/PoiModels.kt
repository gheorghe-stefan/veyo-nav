package com.veyo.nav.domain.model

enum class AccessPointType {
    PARKING,
    ENTRANCE,
    GATE,
}

/**
 * Usable vehicle arrival coordinate (e.g., parking lot entrance or campsite gate)
 * distinct from a POI's building centroid.
 */
data class AccessPoint(
    val location: GeoPoint,
    val type: AccessPointType,
    val label: String? = null,
    val maxHeightMeters: Double? = null,
    val maxLengthMeters: Double? = null,
) {
    init {
        if (maxHeightMeters != null) {
            require(maxHeightMeters.isFinite() && maxHeightMeters > 0.0) {
                "maxHeightMeters must be positive when specified, was $maxHeightMeters"
            }
        }
        if (maxLengthMeters != null) {
            require(maxLengthMeters.isFinite() && maxLengthMeters > 0.0) {
                "maxLengthMeters must be positive when specified, was $maxLengthMeters"
            }
        }
    }
}

/**
 * Point of interest with both centroid and optional vehicle-usable access points.
 */
data class Poi(
    val id: String,
    val name: String,
    val category: PoiCategory,
    val centroid: GeoPoint,
    val accessPoints: List<AccessPoint> = emptyList(),
    val address: String? = null,
    val description: String? = null,
) {
    init {
        require(id.isNotBlank()) { "Poi id must not be blank" }
        require(name.isNotBlank()) { "Poi name must not be blank" }
    }
}
