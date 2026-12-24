package com.veyo.nav.data.poi

import com.veyo.nav.domain.model.AccessPoint
import com.veyo.nav.domain.model.BoundingBox
import com.veyo.nav.domain.model.Poi
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.port.IPoiRepository

/**
 * In-memory [IPoiRepository] supporting simple substring + bounds filtering and
 * vehicle-dimension-aware [AccessPoint] resolution.
 */
class InMemoryPoiRepository(
    private val pois: List<Poi> = emptyList(),
) : IPoiRepository {

    override suspend fun search(
        query: String,
        bounds: BoundingBox,
        categories: Set<PoiCategory>,
    ): List<Poi> {
        val normalizedQuery = query.trim()
        return pois.filter { poi ->
            val inBounds = poi.centroid.latitude in bounds.southWest.latitude..bounds.northEast.latitude &&
                poi.centroid.longitude in bounds.southWest.longitude..bounds.northEast.longitude
            val matchesCategory = categories.isEmpty() || poi.category in categories
            val matchesQuery = normalizedQuery.isEmpty() ||
                poi.name.contains(normalizedQuery, ignoreCase = true)
            inBounds && matchesCategory && matchesQuery
        }
    }

    override suspend fun resolveAccessPoint(
        poi: Poi,
        vehicleProfile: VehicleProfile,
    ): AccessPoint? =
        poi.accessPoints.firstOrNull { accessPoint ->
            val maxHeight = accessPoint.maxHeightMeters
            val maxLength = accessPoint.maxLengthMeters
            val heightOk = maxHeight == null || vehicleProfile.heightMeters <= maxHeight
            val lengthOk = maxLength == null || vehicleProfile.lengthMeters <= maxLength
            heightOk && lengthOk
        }
}
