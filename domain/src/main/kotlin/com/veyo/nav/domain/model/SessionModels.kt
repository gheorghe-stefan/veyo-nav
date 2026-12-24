package com.veyo.nav.domain.model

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
    val mapTheme: MapThemeMode = MapThemeMode.AUTO,
    val preferredProvider: MapProviderId = MapProviderId.MAPTILER,
    val mapTilerApiKey: String? = null,
    val isDemoDriving: Boolean = false,
    val demoProgressMeters: Double = 0.0,
    val demoSpeedMultiplier: Double = 1.0,
    val savedAtEpochMs: Long = 0L,
) {
    init {
        require(demoProgressMeters.isFinite() && demoProgressMeters >= 0.0) {
            "demoProgressMeters must be >= 0, was $demoProgressMeters"
        }
        require(demoSpeedMultiplier.isFinite() && demoSpeedMultiplier > 0.0) {
            "demoSpeedMultiplier must be > 0, was $demoSpeedMultiplier"
        }
    }
}
