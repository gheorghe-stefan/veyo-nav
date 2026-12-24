package com.veyo.nav.domain.port

import com.veyo.nav.domain.model.AccessPoint
import com.veyo.nav.domain.model.BoundingBox
import com.veyo.nav.domain.model.Poi
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.VehicleProfile

/**
 * Port for POI search and vehicle-compatible [AccessPoint] (parking/entrance/gate) resolution.
 */
interface IPoiRepository {
    suspend fun search(
        query: String,
        bounds: BoundingBox,
        categories: Set<PoiCategory> = emptySet(),
    ): List<Poi>

    suspend fun resolveAccessPoint(
        poi: Poi,
        vehicleProfile: VehicleProfile,
    ): AccessPoint?
}
