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

/**
 * Pure parser for direct latitude/longitude inputs in Search
 * (e.g. `47.5031, 9.7471`, `47.5031 9.7471`, `47.5031°N, 9.7471°E`, `-33.8688, 151.2093`).
 */
object CoordinateParser {
    private val pattern = Regex(
        """^\s*([+-]?\d{1,2}(?:\.\d+)?)\s*°?\s*([NSns])?\s*[,;\s]\s*([+-]?\d{1,3}(?:\.\d+)?)\s*°?\s*([EWew])?\s*$""",
    )

    fun parse(input: String): GeoPoint? {
        val match = pattern.matchEntire(input) ?: return null
        val rawLat = match.groupValues[1].toDoubleOrNull() ?: return null
        val latDir = match.groupValues[2].uppercase()
        val rawLon = match.groupValues[3].toDoubleOrNull() ?: return null
        val lonDir = match.groupValues[4].uppercase()

        val lat = if (latDir == "S") -kotlin.math.abs(rawLat) else rawLat
        val lon = if (lonDir == "W") -kotlin.math.abs(rawLon) else rawLon
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        return GeoPoint(latitude = lat, longitude = lon)
    }
}
