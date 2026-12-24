package com.veyo.nav.domain.model

/**
 * Immutable WGS84 geographic coordinate.
 */
data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double? = null,
) {
    init {
        require(latitude.isFinite() && latitude in -90.0..90.0) {
            "latitude must be in [-90.0, 90.0], was $latitude"
        }
        require(longitude.isFinite() && longitude in -180.0..180.0) {
            "longitude must be in [-180.0, 180.0], was $longitude"
        }
        if (altitudeMeters != null) {
            require(altitudeMeters.isFinite()) {
                "altitudeMeters must be finite, was $altitudeMeters"
            }
        }
    }
}

/**
 * Axis-aligned geographic bounding box defined by southwest and northeast corners.
 */
data class BoundingBox(
    val southWest: GeoPoint,
    val northEast: GeoPoint,
) {
    init {
        require(southWest.latitude <= northEast.latitude) {
            "southWest.latitude (${southWest.latitude}) must be <= northEast.latitude (${northEast.latitude})"
        }
    }

    fun contains(point: GeoPoint): Boolean {
        val latMatch = point.latitude in southWest.latitude..northEast.latitude
        val lonMatch = if (southWest.longitude <= northEast.longitude) {
            point.longitude in southWest.longitude..northEast.longitude
        } else {
            point.longitude >= southWest.longitude || point.longitude <= northEast.longitude
        }
        return latMatch && lonMatch
    }
}
