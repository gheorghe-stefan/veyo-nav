package com.veyo.nav.domain.port

import com.veyo.nav.domain.model.CameraMode
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.MapViewportState
import com.veyo.nav.domain.model.PoiCategory
import kotlinx.coroutines.flow.StateFlow

/**
 * Port controlling map camera mode (2D/3D), terrain rendering flag, and pan-revealed POI categories.
 */
interface IMapViewport {
    val state: StateFlow<MapViewportState>

    fun setCameraMode(mode: CameraMode)

    fun setTerrainEnabled(enabled: Boolean)

    fun setPanPoiCategories(categories: Set<PoiCategory>)

    fun moveTo(
        center: GeoPoint,
        zoom: Double,
        bearingDegrees: Double = 0.0,
    )
}
