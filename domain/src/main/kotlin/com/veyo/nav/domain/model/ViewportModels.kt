package com.veyo.nav.domain.model

enum class CameraMode {
    TWO_D,
    THREE_D,
}

enum class PoiCategory {
    CAMPING,
    PARKING,
    REST_AREA,
    RESTAURANT,
    CITY_CENTER,
    FUEL,
    EV_CHARGING,
}

/**
 * Immutable snapshot of map viewport presentation settings.
 */
data class MapViewportState(
    val center: GeoPoint,
    val zoom: Double,
    val bearingDegrees: Double = 0.0,
    val cameraMode: CameraMode = CameraMode.TWO_D,
    val terrainEnabled: Boolean = false,
    val panPoiCategories: Set<PoiCategory> = emptySet(),
) {
    init {
        require(zoom.isFinite() && zoom >= 0.0) { "zoom must be >= 0, was $zoom" }
        require(bearingDegrees.isFinite()) { "bearingDegrees must be finite, was $bearingDegrees" }
    }
}
