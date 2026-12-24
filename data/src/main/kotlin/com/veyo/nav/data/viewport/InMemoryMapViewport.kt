package com.veyo.nav.data.viewport

import com.veyo.nav.domain.model.CameraMode
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.MapViewportState
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.port.IMapViewport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * In-memory [IMapViewport] implementation holding camera and pan-POI preferences without a renderer.
 */
class InMemoryMapViewport(
    initialState: MapViewportState = MapViewportState(
        center = GeoPoint(latitude = 47.3769, longitude = 8.5417), // Zurich
        zoom = 12.0,
    ),
) : IMapViewport {

    private val _state = MutableStateFlow(initialState)
    override val state: StateFlow<MapViewportState> = _state.asStateFlow()

    override fun setCameraMode(mode: CameraMode) {
        _state.update { it.copy(cameraMode = mode) }
    }

    override fun setTerrainEnabled(enabled: Boolean) {
        _state.update { it.copy(terrainEnabled = enabled) }
    }

    override fun setPanPoiCategories(categories: Set<PoiCategory>) {
        _state.update { it.copy(panPoiCategories = categories.toSet()) }
    }

    override fun moveTo(
        center: GeoPoint,
        zoom: Double,
        bearingDegrees: Double,
    ) {
        _state.update {
            it.copy(
                center = center,
                zoom = zoom,
                bearingDegrees = bearingDegrees,
            )
        }
    }
}
