package com.veyo.nav.domain.model

/**
 * Pure domain resolver selecting the best vehicle-compatible [AccessPoint] (parking, entrance, gate)
 * for a [Poi] so vehicles (especially campervans) navigate to usable entrances instead of building centroids.
 */
object AccessPointResolver {
    private val preferredOrder = listOf(
        AccessPointType.PARKING,
        AccessPointType.GATE,
        AccessPointType.ENTRANCE,
    )

    fun resolve(poi: Poi, vehicleProfile: VehicleProfile): AccessPoint? {
        val compatible = poi.accessPoints.filter { ap ->
            val heightOk = ap.maxHeightMeters == null || vehicleProfile.heightMeters <= ap.maxHeightMeters
            val lengthOk = ap.maxLengthMeters == null || vehicleProfile.lengthMeters <= ap.maxLengthMeters
            heightOk && lengthOk
        }
        if (compatible.isEmpty()) return null
        return compatible.minByOrNull { ap ->
            val typeRank = preferredOrder.indexOf(ap.type).takeIf { it >= 0 } ?: Int.MAX_VALUE
            typeRank
        }
    }

    /**
     * Returns the resolved [AccessPoint] coordinate if available and compatible,
     * otherwise falls back to the POI's centroid.
     */
    fun arrivalLocation(poi: Poi, vehicleProfile: VehicleProfile): GeoPoint =
        resolve(poi, vehicleProfile)?.location ?: poi.centroid
}
