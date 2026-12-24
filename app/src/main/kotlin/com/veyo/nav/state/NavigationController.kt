package com.veyo.nav.state

import com.veyo.nav.data.positioning.SimulatedPositioningEngine
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.MapProviderId
import com.veyo.nav.domain.model.MapStyleSpec
import com.veyo.nav.domain.model.MapThemeMode
import com.veyo.nav.domain.model.NavigationSessionSnapshot
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.model.Waypoint
import com.veyo.nav.domain.port.IMapStyleProvider
import com.veyo.nav.domain.port.IRoutingEngine
import com.veyo.nav.domain.port.ISessionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

enum class NavPanel {
    NONE,
    ROUTE,
    GUIDANCE,
    TRAFFIC,
    VEHICLE,
    SETTINGS,
}

data class NavigationUiState(
    val origin: GeoPoint = DEFAULT_HOME_ORIGIN,
    val destination: GeoPoint? = null,
    val activeRoute: Route? = null,
    val vehiclePosition: GeoPoint = DEFAULT_HOME_ORIGIN,
    val vehicleBearingDegrees: Double = 0.0,
    val currentSpeedKmh: Int = 0,
    val currentSpeedLimitKmh: Int? = null,
    val demoProgressMeters: Double = 0.0,
    val isDemoDriving: Boolean = false,
    val demoSpeedMultiplier: Double = 1.0,
    val vehicleProfile: VehicleProfile = VehicleProfile.defaultCar(),
    val mapTheme: MapThemeMode = MapThemeMode.AUTO,
    val preferredProvider: MapProviderId = MapProviderId.MAPTILER,
    val mapTilerApiKey: String = "",
    val activeStyle: MapStyleSpec,
    val styleFallbackIndex: Int = 0,
    val activePanel: NavPanel = NavPanel.NONE,
    val isCameraFollowing: Boolean = true,
    val cameraCenterRequestId: Long = 0L,
    val restoredFromCrash: Boolean = false,
    val statusBanner: String? = null,
) {
    val remainingDistanceMeters: Double
        get() = activeRoute?.let { (it.totalDistanceMeters - demoProgressMeters).coerceAtLeast(0.0) } ?: 0.0

    companion object {
        val DEFAULT_HOME_ORIGIN = GeoPoint(
            latitude = 47.38605127835311,
            longitude = 9.517826337793556,
        )
    }
}

/**
 * Pure Kotlin navigation state holder (decoupled from Compose/Activity for Android Auto readiness).
 * Persists [NavigationSessionSnapshot] atomically on every state change for crash recovery.
 */
class NavigationController(
    private val routingEngine: IRoutingEngine,
    private val styleProvider: IMapStyleProvider,
    private val sessionRepository: ISessionRepository,
    private val simulator: SimulatedPositioningEngine = SimulatedPositioningEngine(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private val _uiState = MutableStateFlow(
        NavigationUiState(
            activeStyle = resolveChain(
                theme = MapThemeMode.AUTO,
                preferredProvider = MapProviderId.MAPTILER,
                apiKey = "",
            ).first(),
        ),
    )
    val uiState: StateFlow<NavigationUiState> = _uiState.asStateFlow()

    private var lastPersistedProgressMeters: Double = 0.0

    init {
        observeSimulator()
        hydrateSession()
    }

    private fun observeSimulator() {
        scope.launch {
            simulator.playbackState.collect { playback ->
                if (playback == null) return@collect
                _uiState.update { state ->
                    state.copy(
                        vehiclePosition = playback.location,
                        vehicleBearingDegrees = playback.bearingDegrees,
                        currentSpeedKmh = playback.speedKmh.toInt(),
                        currentSpeedLimitKmh = playback.speedLimitKmh,
                        demoProgressMeters = playback.distanceMeters,
                        isDemoDriving = simulator.isPlaying.value && !playback.isFinished,
                    )
                }
                if (kotlin.math.abs(playback.distanceMeters - lastPersistedProgressMeters) >= 250.0 ||
                    playback.isFinished
                ) {
                    lastPersistedProgressMeters = playback.distanceMeters
                    persistCurrentState()
                }
            }
        }
        scope.launch {
            simulator.isPlaying.collect { playing ->
                _uiState.update { it.copy(isDemoDriving = playing) }
            }
        }
    }

    private fun hydrateSession() {
        scope.launch {
            val saved = runCatching { sessionRepository.load() }.getOrNull() ?: return@launch
            val apiKey = saved.mapTilerApiKey.orEmpty()
            val chain = resolveChain(saved.mapTheme, saved.preferredProvider, apiKey)
            val route = saved.activeRoute

            val sampled = route?.let { RouteGeometry.sampleAlongRoute(it, saved.demoProgressMeters) }
            _uiState.update { state ->
                state.copy(
                    origin = saved.origin,
                    destination = saved.destination,
                    activeRoute = route,
                    vehiclePosition = sampled?.location ?: saved.origin,
                    vehicleBearingDegrees = sampled?.bearingDegrees ?: 0.0,
                    currentSpeedLimitKmh = sampled?.activeStep?.speedLimitKmh,
                    demoProgressMeters = saved.demoProgressMeters,
                    demoSpeedMultiplier = saved.demoSpeedMultiplier,
                    vehicleProfile = saved.vehicleProfile,
                    mapTheme = saved.mapTheme,
                    preferredProvider = saved.preferredProvider,
                    mapTilerApiKey = apiKey,
                    activeStyle = chain.first(),
                    styleFallbackIndex = 0,
                    restoredFromCrash = route != null,
                    statusBanner = if (route != null) "Restored saved route" else null,
                )
            }

            if (route != null) {
                simulator.setSpeedMultiplier(saved.demoSpeedMultiplier)
                simulator.loadRoute(route, saved.demoProgressMeters)
                if (saved.isDemoDriving) {
                    simulator.start()
                }
            }
        }
    }

    fun updateLiveOrigin(location: GeoPoint) {
        val current = _uiState.value
        if (current.isDemoDriving || current.activeRoute != null) return
        _uiState.update {
            it.copy(
                origin = location,
                vehiclePosition = location,
            )
        }
    }

    fun onMapTapped(destination: GeoPoint) {
        scope.launch {
            val state = _uiState.value
            val start = state.origin
            simulator.stop()

            val result = runCatching {
                routingEngine.calculateRoutes(
                    RouteRequest(
                        vehicleProfile = state.vehicleProfile,
                        waypoints = listOf(
                            Waypoint(start, "Origin"),
                            Waypoint(destination, "Destination"),
                        ),
                    ),
                )
            }.getOrNull() ?: return@launch

            val route = result.primary
            simulator.setSpeedMultiplier(state.demoSpeedMultiplier)
            simulator.loadRoute(route, 0.0)
            lastPersistedProgressMeters = 0.0

            _uiState.update {
                it.copy(
                    destination = destination,
                    activeRoute = route,
                    vehiclePosition = start,
                    demoProgressMeters = 0.0,
                    isDemoDriving = false,
                    currentSpeedKmh = 0,
                    currentSpeedLimitKmh = route.steps.firstOrNull()?.speedLimitKmh,
                    statusBanner = null,
                    activePanel = NavPanel.ROUTE,
                )
            }
            persistCurrentState()
        }
    }

    fun toggleDemoDrive() {
        val state = _uiState.value
        val route = state.activeRoute ?: return
        if (simulator.isPlaying.value) {
            simulator.stop()
        } else {
            if (simulator.playbackState.value == null) {
                simulator.loadRoute(route, state.demoProgressMeters)
            }
            simulator.setSpeedMultiplier(state.demoSpeedMultiplier)
            simulator.start()
            _uiState.update {
                it.copy(
                    isCameraFollowing = true,
                    cameraCenterRequestId = it.cameraCenterRequestId + 1L,
                )
            }
        }
        persistCurrentState()
    }

    fun cycleDemoSpeedMultiplier() {
        val next = when (_uiState.value.demoSpeedMultiplier) {
            1.0 -> 2.0
            2.0 -> 5.0
            5.0 -> 10.0
            else -> 1.0
        }
        simulator.setSpeedMultiplier(next)
        _uiState.update { it.copy(demoSpeedMultiplier = next) }
        persistCurrentState()
    }

    fun clearRoute() {
        simulator.clear()
        lastPersistedProgressMeters = 0.0
        _uiState.update { state ->
            state.copy(
                destination = null,
                activeRoute = null,
                vehiclePosition = state.origin,
                vehicleBearingDegrees = 0.0,
                currentSpeedKmh = 0,
                currentSpeedLimitKmh = null,
                demoProgressMeters = 0.0,
                isDemoDriving = false,
                statusBanner = null,
                activePanel = NavPanel.NONE,
            )
        }
        persistCurrentState()
    }

    fun selectVehicleProfile(profile: VehicleProfile) {
        _uiState.update { it.copy(vehicleProfile = profile) }
        val destination = _uiState.value.destination
        if (destination != null) {
            onMapTapped(destination)
        } else {
            persistCurrentState()
        }
    }

    fun setMapTheme(theme: MapThemeMode) {
        val state = _uiState.value
        val chain = resolveChain(theme, state.preferredProvider, state.mapTilerApiKey)
        _uiState.update {
            it.copy(
                mapTheme = theme,
                activeStyle = chain.first(),
                styleFallbackIndex = 0,
                statusBanner = null,
            )
        }
        persistCurrentState()
    }

    fun toggleDayNightQuick() {
        val next = if (_uiState.value.activeStyle.effectiveTheme == MapThemeMode.NIGHT) {
            MapThemeMode.DAY
        } else {
            MapThemeMode.NIGHT
        }
        setMapTheme(next)
    }

    fun setPreferredProvider(provider: MapProviderId) {
        val state = _uiState.value
        val chain = resolveChain(state.mapTheme, provider, state.mapTilerApiKey)
        _uiState.update {
            it.copy(
                preferredProvider = provider,
                activeStyle = chain.first(),
                styleFallbackIndex = 0,
                statusBanner = null,
            )
        }
        persistCurrentState()
    }

    fun setMapTilerApiKey(apiKey: String) {
        val trimmed = apiKey.trim()
        val state = _uiState.value
        val chain = resolveChain(state.mapTheme, state.preferredProvider, trimmed)
        _uiState.update {
            it.copy(
                mapTilerApiKey = trimmed,
                activeStyle = chain.first(),
                styleFallbackIndex = 0,
                statusBanner = null,
            )
        }
        persistCurrentState()
    }

    fun onStyleLoadFailed() {
        val state = _uiState.value
        val chain = resolveChain(state.mapTheme, state.preferredProvider, state.mapTilerApiKey)
        val nextIndex = state.styleFallbackIndex + 1
        if (nextIndex < chain.size) {
            val fallback = chain[nextIndex]
            _uiState.update {
                it.copy(
                    activeStyle = fallback,
                    styleFallbackIndex = nextIndex,
                    statusBanner = "Switched to fallback: ${fallback.displayName}",
                )
            }
        }
    }

    fun togglePanel(panel: NavPanel) {
        _uiState.update { state ->
            state.copy(activePanel = if (state.activePanel == panel) NavPanel.NONE else panel)
        }
    }

    fun onUserPannedMap() {
        if (_uiState.value.isCameraFollowing) {
            _uiState.update { it.copy(isCameraFollowing = false) }
        }
    }

    fun requestCenterOnVehicle() {
        _uiState.update {
            it.copy(
                isCameraFollowing = true,
                cameraCenterRequestId = it.cameraCenterRequestId + 1L,
            )
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun dispose() {
        simulator.stop()
        persistCurrentState()
    }

    private fun resolveChain(
        theme: MapThemeMode,
        preferredProvider: MapProviderId,
        apiKey: String,
    ): List<MapStyleSpec> = styleProvider.fallbackChain(
        theme = theme,
        isNightNow = isLocalNightHour(),
        preferredProvider = preferredProvider,
        mapTilerApiKey = apiKey.takeIf { it.isNotBlank() },
    )

    private fun isLocalNightHour(): Boolean {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return hour < 6 || hour >= 20
    }

    private fun persistCurrentState() {
        val state = _uiState.value
        val snapshot = NavigationSessionSnapshot(
            origin = state.origin,
            destination = state.destination,
            activeRoute = state.activeRoute,
            vehicleProfile = state.vehicleProfile,
            mapTheme = state.mapTheme,
            preferredProvider = state.preferredProvider,
            mapTilerApiKey = state.mapTilerApiKey.takeIf { it.isNotBlank() },
            isDemoDriving = state.isDemoDriving,
            demoProgressMeters = state.demoProgressMeters,
            demoSpeedMultiplier = state.demoSpeedMultiplier,
            savedAtEpochMs = System.currentTimeMillis(),
        )
        scope.launch {
            runCatching { sessionRepository.save(snapshot) }
        }
    }
}
