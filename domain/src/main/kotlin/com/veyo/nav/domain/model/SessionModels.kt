package com.veyo.nav.domain.model

/**
 * User-saved local favorite place (home, friend's house, frequent destination).
 * Always visible on the map across zoom levels and persisted locally.
 */
data class SavedPlace(
    val id: String,
    val name: String,
    val location: GeoPoint,
    val address: String? = null,
    val createdAtEpochMs: Long = 0L,
) {
    init {
        require(id.isNotBlank()) { "SavedPlace id must not be blank" }
        require(name.isNotBlank()) { "SavedPlace name must not be blank" }
    }
}

/**
 * Crash-resilient snapshot of the active navigation session and user preferences.
 * Persisted atomically on every meaningful state change so Veyo automatically resumes
 * an active route after a crash or OS process kill.
 */
data class NavigationSessionSnapshot(
    val origin: GeoPoint,
    val destination: GeoPoint? = null,
    val intermediateWaypoints: List<GeoPoint> = emptyList(),
    val activeRoute: Route? = null,
    val vehicleProfile: VehicleProfile = VehicleProfile.defaultCar(),
    val carProfile: VehicleProfile? = null,
    val camperProfile: VehicleProfile? = null,
    val mapTheme: MapThemeMode = MapThemeMode.AUTO,
    val preferredProvider: MapProviderId = MapProviderId.MAPTILER,
    val mapTilerApiKey: String? = null,
    val tomTomApiKey: String? = null,
    val tollHandling: TollHandling = TollHandling.WARN,
    val countryTollOverrides: Map<String, TollHandling> = emptyMap(),
    val corridorLookaheadMeters: Double = 25_000.0,
    val corridorProximity: CorridorProximityPreset = CorridorProximityPreset.TIGHT,
    val voiceGuidanceMode: VoiceGuidanceMode = VoiceGuidanceMode.FULL,
    val panPoiCategories: Set<PoiCategory> = setOf(
        PoiCategory.CAMPING,
        PoiCategory.PARKING,
        PoiCategory.FUEL,
        PoiCategory.REST_AREA,
    ),
    val enabledCorridorTypes: Set<CorridorItemType> = CorridorItemType.entries.toSet(),
    val terrainHillshadeEnabled: Boolean = true,
    val autoZoomEnabled: Boolean = true,
    val preferred3dTiltDegrees: Double = 58.0,
    val routeOptimization: RouteOptimization = RouteOptimization.FASTEST,
    val savedPlaces: List<SavedPlace> = emptyList(),
    val isLiveNavigationActive: Boolean = false,
    val isDemoDriving: Boolean = false,
    val demoProgressMeters: Double = 0.0,
    val demoSpeedMultiplier: Double = 1.0,
    val savedAtEpochMs: Long = 0L,
) {
    init {
        require(corridorLookaheadMeters.isFinite() && corridorLookaheadMeters >= 1_000.0) {
            "corridorLookaheadMeters must be >= 1000, was $corridorLookaheadMeters"
        }
        require(demoProgressMeters.isFinite() && demoProgressMeters >= 0.0) {
            "demoProgressMeters must be >= 0, was $demoProgressMeters"
        }
        require(demoSpeedMultiplier.isFinite() && demoSpeedMultiplier > 0.0) {
            "demoSpeedMultiplier must be > 0, was $demoSpeedMultiplier"
        }
    }
}
