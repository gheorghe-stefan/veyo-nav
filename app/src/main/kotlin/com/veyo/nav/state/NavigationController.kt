package com.veyo.nav.state

import com.veyo.nav.data.corridor.EuropeanCorridorCatalog
import com.veyo.nav.data.positioning.SimulatedPositioningEngine
import com.veyo.nav.domain.model.BoundingBox
import com.veyo.nav.domain.model.CorridorEventProjector
import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.CorridorLandmark
import com.veyo.nav.domain.model.CorridorTimelineBuilder
import com.veyo.nav.domain.model.CorridorTimelineConfig
import com.veyo.nav.domain.model.CorridorTimelineItem
import com.veyo.nav.domain.model.DefaultGuidanceArbiter
import com.veyo.nav.domain.model.EuropeanJurisdictions
import com.veyo.nav.domain.model.FerryPreference
import com.veyo.nav.domain.model.FusedPosition
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.MapProviderId
import com.veyo.nav.domain.model.MapStyleSpec
import com.veyo.nav.domain.model.MapThemeMode
import com.veyo.nav.domain.model.NavigationSessionSnapshot
import com.veyo.nav.domain.model.OffRouteDetector
import com.veyo.nav.domain.model.Poi
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.PositionSource
import com.veyo.nav.domain.model.RegionPackStatus
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.RouteJurisdictionSummary
import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.TollHandling
import com.veyo.nav.domain.model.TurnInstruction
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.model.Waypoint
import com.veyo.nav.domain.port.IGuidanceArbiter
import com.veyo.nav.domain.port.IMapStyleProvider
import com.veyo.nav.domain.port.IOfflinePackManager
import com.veyo.nav.domain.port.IPoiRepository
import com.veyo.nav.domain.port.IRoutingEngine
import com.veyo.nav.domain.port.ISessionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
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
    SEARCH,
    PACKS,
}

data class NavigationUiState(
    val origin: GeoPoint = DEFAULT_HOME_ORIGIN,
    val destination: GeoPoint? = null,
    val destinationLabel: String? = null,
    val intermediateWaypoints: List<GeoPoint> = emptyList(),
    val pendingMapTap: GeoPoint? = null,
    val activeRoute: Route? = null,
    val alternativeRoutes: List<Route> = emptyList(),
    val isRouting: Boolean = false,
    val hasPendingRouteSettings: Boolean = false,
    val vehiclePosition: GeoPoint = DEFAULT_HOME_ORIGIN,
    val vehicleBearingDegrees: Double = 0.0,
    val positionSource: PositionSource = PositionSource.GNSS,
    val positionConfidence: Double = 1.0,
    val currentSpeedKmh: Int = 0,
    val currentSpeedLimitKmh: Int? = null,
    val activeInstruction: TurnInstruction? = null,
    val isVoiceMuted: Boolean = false,
    val isTunnelDropoutSimulated: Boolean = false,
    val isOffRouteDriftSimulated: Boolean = false,
    val demoProgressMeters: Double = 0.0,
    val isDemoDriving: Boolean = false,
    val demoSpeedMultiplier: Double = 1.0,
    val vehicleProfile: VehicleProfile = VehicleProfile.defaultCar(),
    val tollHandling: TollHandling = TollHandling.WARN,
    val countryTollOverrides: Map<String, TollHandling> = emptyMap(),
    val corridorLookaheadMeters: Double = 100_000.0,
    val corridorScrollOffsetMeters: Double = 0.0,
    val corridorWindowStartMeters: Double = 0.0,
    val corridorAdaptiveHorizonMeters: Double = 50_000.0,
    val enabledCorridorTypes: Set<CorridorItemType> = CorridorItemType.entries.toSet(),
    val allCorridorItems: List<CorridorTimelineItem> = emptyList(),
    val visibleCorridorItems: List<CorridorTimelineItem> = emptyList(),
    val selectedCorridorItem: CorridorTimelineItem? = null,
    val routeJurisdictionSummary: RouteJurisdictionSummary? = null,
    val mapTheme: MapThemeMode = MapThemeMode.AUTO,
    val terrainHillshadeEnabled: Boolean = true,
    val preferredProvider: MapProviderId = MapProviderId.MAPTILER,
    val mapTilerApiKey: String = "",
    val activeStyle: MapStyleSpec,
    val styleFallbackIndex: Int = 0,
    val activePanel: NavPanel = NavPanel.NONE,
    val isCameraFollowing: Boolean = true,
    val cameraCenterRequestId: Long = 0L,
    val cameraFocusPoint: GeoPoint? = null,
    val cameraFocusRequestId: Long = 0L,
    val restoredFromCrash: Boolean = false,
    val statusBanner: String? = null,
    val searchQuery: String = "",
    val selectedPoiCategory: PoiCategory? = null,
    val searchResults: List<Poi> = emptyList(),
    val isSearching: Boolean = false,
    val offlinePacks: List<RegionPackStatus> = emptyList(),
    val isOriginCoveredOffline: Boolean = false,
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
 * Wires M3 GuidanceArbiter + TTS, OffRouteDetector + automatic rerouting, tunnel dead reckoning,
 * and atomic session persistence.
 */
class NavigationController(
    private val routingEngine: IRoutingEngine,
    private val styleProvider: IMapStyleProvider,
    private val sessionRepository: ISessionRepository,
    private val poiRepository: IPoiRepository,
    private val offlinePackManager: IOfflinePackManager,
    private val guidanceArbiter: IGuidanceArbiter = DefaultGuidanceArbiter(),
    private val offRouteDetector: OffRouteDetector = OffRouteDetector(),
    private val corridorProjector: CorridorEventProjector = CorridorEventProjector(),
    private val corridorBuilder: CorridorTimelineBuilder = CorridorTimelineBuilder(),
    private val corridorLandmarks: List<CorridorLandmark> = EuropeanCorridorCatalog.allLandmarks,
    private val onSpeakInstruction: (TurnInstruction) -> Unit = {},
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
    private var searchJob: Job? = null
    private var routingJob: Job? = null

    init {
        observeSimulator()
        observeOfflinePacks()
        hydrateSession()
        runPoiSearch(query = "", category = null)
    }

    private fun observeSimulator() {
        scope.launch {
            simulator.playbackState.collect { playback ->
                if (playback == null) return@collect
                _uiState.update { state ->
                    val routeLen = state.activeRoute?.totalDistanceMeters ?: 0.0
                    val window = corridorBuilder.buildAdaptiveWindow(
                        currentRouteDistanceMeters = playback.distanceMeters,
                        scrollOffsetMeters = state.corridorScrollOffsetMeters,
                        totalRouteLengthMeters = routeLen,
                        items = state.allCorridorItems,
                        enabledTypes = state.enabledCorridorTypes,
                        maxHorizonMeters = state.corridorLookaheadMeters,
                    )
                    state.copy(
                        currentSpeedKmh = playback.speedKmh.toInt(),
                        currentSpeedLimitKmh = playback.speedLimitKmh,
                        demoProgressMeters = playback.distanceMeters,
                        corridorWindowStartMeters = window.windowStartMeters,
                        corridorAdaptiveHorizonMeters = window.horizonMeters,
                        visibleCorridorItems = window.items,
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
            simulator.positions.collect { position ->
                handleFusedPosition(position)
            }
        }
        scope.launch {
            simulator.isPlaying.collect { playing ->
                _uiState.update { it.copy(isDemoDriving = playing) }
            }
        }
    }

    private fun handleFusedPosition(position: FusedPosition) {
        val state = _uiState.value
        val route = state.activeRoute
        val now = position.timestampEpochMs

        val instruction = if (route != null) {
            guidanceArbiter.evaluate(route, position, now)
        } else {
            null
        }

        if (instruction != null && instruction.shouldSpeak && !state.isVoiceMuted) {
            onSpeakInstruction(instruction)
        }

        _uiState.update {
            it.copy(
                vehiclePosition = position.location,
                vehicleBearingDegrees = position.bearingDegrees,
                positionSource = position.source,
                positionConfidence = position.confidence,
                activeInstruction = instruction,
            )
        }

        if (route != null && !state.isRouting) {
            val offRoute = offRouteDetector.evaluate(route, position, now)
            if (offRoute.shouldReroute) {
                triggerAutomaticReroute(fromLocation = position.location)
            }
        }
    }

    private fun triggerAutomaticReroute(fromLocation: GeoPoint) {
        val state = _uiState.value
        val dest = state.destination ?: return
        val wasPlaying = state.isDemoDriving
        simulator.setOffRouteDriftActive(false)
        _uiState.update {
            it.copy(
                origin = fromLocation,
                isOffRouteDriftSimulated = false,
                statusBanner = "Off-route (>50m) — recalculating...",
            )
        }
        calculateRouteTo(
            destination = dest,
            intermediateWaypoints = state.intermediateWaypoints,
            label = state.destinationLabel,
            autoStartDemo = wasPlaying,
        )
    }

    private fun observeOfflinePacks() {
        scope.launch {
            offlinePackManager.packs.collect { packs ->
                val origin = _uiState.value.origin
                _uiState.update { state ->
                    state.copy(
                        offlinePacks = packs,
                        isOriginCoveredOffline = offlinePackManager.isPointCoveredOffline(origin),
                    )
                }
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
            val projected = route?.let { corridorProjector.projectOntoRoute(it, corridorLandmarks) }.orEmpty()
            val summary = route?.let { corridorProjector.summarizeJurisdictions(it, corridorLandmarks) }
            val window = corridorBuilder.buildAdaptiveWindow(
                currentRouteDistanceMeters = saved.demoProgressMeters,
                scrollOffsetMeters = 0.0,
                totalRouteLengthMeters = route?.totalDistanceMeters ?: 0.0,
                items = projected,
                maxHorizonMeters = saved.corridorLookaheadMeters,
            )
            _uiState.update { state ->
                state.copy(
                    origin = saved.origin,
                    destination = saved.destination,
                    intermediateWaypoints = saved.intermediateWaypoints,
                    activeRoute = route,
                    allCorridorItems = projected,
                    corridorScrollOffsetMeters = 0.0,
                    corridorWindowStartMeters = window.windowStartMeters,
                    corridorAdaptiveHorizonMeters = window.horizonMeters,
                    visibleCorridorItems = window.items,
                    routeJurisdictionSummary = summary,
                    vehiclePosition = sampled?.location ?: saved.origin,
                    vehicleBearingDegrees = sampled?.bearingDegrees ?: 0.0,
                    currentSpeedLimitKmh = sampled?.activeStep?.speedLimitKmh,
                    demoProgressMeters = saved.demoProgressMeters,
                    demoSpeedMultiplier = saved.demoSpeedMultiplier,
                    vehicleProfile = saved.vehicleProfile,
                    tollHandling = saved.tollHandling,
                    countryTollOverrides = saved.countryTollOverrides,
                    corridorLookaheadMeters = saved.corridorLookaheadMeters,
                    mapTheme = saved.mapTheme,
                    preferredProvider = saved.preferredProvider,
                    mapTilerApiKey = apiKey,
                    activeStyle = chain.first(),
                    styleFallbackIndex = 0,
                    isOriginCoveredOffline = offlinePackManager.isPointCoveredOffline(saved.origin),
                    restoredFromCrash = route != null,
                    statusBanner = if (route != null) "Restored saved route" else null,
                )
            }

            if (route != null) {
                guidanceArbiter.reset()
                offRouteDetector.reset()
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
                isOriginCoveredOffline = offlinePackManager.isPointCoveredOffline(location),
            )
        }
    }

    fun onMapTapped(point: GeoPoint) {
        _uiState.update { it.copy(pendingMapTap = point) }
    }

    fun dismissMapTapMenu() {
        _uiState.update { it.copy(pendingMapTap = null) }
    }

    fun routeToPendingTap() {
        val point = _uiState.value.pendingMapTap ?: return
        _uiState.update { it.copy(pendingMapTap = null) }
        calculateRouteTo(
            destination = point,
            intermediateWaypoints = emptyList(),
            label = null,
        )
    }

    fun setPendingTapAsStart() {
        val point = _uiState.value.pendingMapTap ?: return
        simulator.stop()
        _uiState.update { state ->
            state.copy(
                origin = point,
                vehiclePosition = point,
                pendingMapTap = null,
                isOriginCoveredOffline = offlinePackManager.isPointCoveredOffline(point),
                statusBanner = "Start set — tap destination on map",
            )
        }
        val existingDest = _uiState.value.destination
        if (existingDest != null) {
            calculateRouteTo(
                destination = existingDest,
                intermediateWaypoints = _uiState.value.intermediateWaypoints,
                label = _uiState.value.destinationLabel,
            )
        } else {
            persistCurrentState()
        }
    }

    fun addPendingTapAsWaypoint() {
        val state = _uiState.value
        val tapped = state.pendingMapTap ?: return
        val dest = state.destination ?: return routeToPendingTap()
        val updatedStops = state.intermediateWaypoints + tapped
        _uiState.update { it.copy(pendingMapTap = null) }
        calculateRouteTo(
            destination = dest,
            intermediateWaypoints = updatedStops,
            label = state.destinationLabel,
        )
    }

    fun extendRouteToPendingTap() {
        val state = _uiState.value
        val tapped = state.pendingMapTap ?: return
        val prevDest = state.destination ?: return routeToPendingTap()
        val updatedStops = state.intermediateWaypoints + prevDest
        _uiState.update { it.copy(pendingMapTap = null) }
        calculateRouteTo(
            destination = tapped,
            intermediateWaypoints = updatedStops,
            label = null,
        )
    }

    fun onPoiSelected(poi: Poi) {
        scope.launch {
            val profile = _uiState.value.vehicleProfile
            val accessPoint = runCatching { poiRepository.resolveAccessPoint(poi, profile) }.getOrNull()
            val arrival = accessPoint?.location ?: poi.centroid
            val apNote = accessPoint?.label?.let { " ($it)" }.orEmpty()
            calculateRouteTo(
                destination = arrival,
                intermediateWaypoints = emptyList(),
                label = "${poi.name}$apNote",
            )
        }
    }

    private fun calculateRouteTo(
        destination: GeoPoint,
        intermediateWaypoints: List<GeoPoint>,
        label: String?,
        autoStartDemo: Boolean = false,
    ) {
        routingJob?.cancel()
        routingJob = scope.launch {
            val state = _uiState.value
            val start = state.origin
            simulator.stop()
            _uiState.update {
                it.copy(
                    isRouting = true,
                    hasPendingRouteSettings = false,
                    statusBanner = "Calculating paved route...",
                )
            }

            val allWaypoints = buildList {
                add(Waypoint(start, "Origin"))
                intermediateWaypoints.forEachIndexed { idx, pt ->
                    add(Waypoint(pt, "Stop ${idx + 1}"))
                }
                add(Waypoint(destination, label ?: "Destination"))
            }

            val result = runCatching {
                routingEngine.calculateRoutes(
                    RouteRequest(
                        vehicleProfile = state.vehicleProfile,
                        waypoints = allWaypoints,
                        jurisdictionPolicy = EuropeanJurisdictions.policyFor(
                            defaultHandling = state.tollHandling,
                            countryOverrides = state.countryTollOverrides,
                        ),
                    ),
                )
            }.getOrNull()

            if (result == null) {
                _uiState.update {
                    it.copy(isRouting = false, statusBanner = "Route calculation failed")
                }
                return@launch
            }

            val route = result.primary
            val projected = corridorProjector.projectOntoRoute(route, corridorLandmarks)
            val summary = corridorProjector.summarizeJurisdictions(route, corridorLandmarks)
            val window = corridorBuilder.buildAdaptiveWindow(
                currentRouteDistanceMeters = 0.0,
                scrollOffsetMeters = 0.0,
                totalRouteLengthMeters = route.totalDistanceMeters,
                items = projected,
                enabledTypes = state.enabledCorridorTypes,
                maxHorizonMeters = state.corridorLookaheadMeters,
            )
            guidanceArbiter.reset()
            offRouteDetector.reset()
            simulator.setSpeedMultiplier(state.demoSpeedMultiplier)
            simulator.loadRoute(route, 0.0)
            lastPersistedProgressMeters = 0.0

            val fallbackNotice = if (route.id.startsWith("stub")) {
                "Offline fallback route (no routing server)"
            } else if (autoStartDemo) {
                "Rerouted — resuming navigation"
            } else {
                label?.let { "Route to $it" }
            }

            _uiState.update {
                it.copy(
                    destination = destination,
                    destinationLabel = label,
                    intermediateWaypoints = intermediateWaypoints,
                    activeRoute = route,
                    alternativeRoutes = result.alternatives,
                    allCorridorItems = projected,
                    corridorScrollOffsetMeters = 0.0,
                    corridorWindowStartMeters = window.windowStartMeters,
                    corridorAdaptiveHorizonMeters = window.horizonMeters,
                    visibleCorridorItems = window.items,
                    routeJurisdictionSummary = summary,
                    isRouting = false,
                    vehiclePosition = start,
                    positionSource = PositionSource.GNSS,
                    positionConfidence = 1.0,
                    isTunnelDropoutSimulated = false,
                    isOffRouteDriftSimulated = false,
                    demoProgressMeters = 0.0,
                    isDemoDriving = autoStartDemo,
                    currentSpeedKmh = 0,
                    currentSpeedLimitKmh = route.steps.firstOrNull()?.speedLimitKmh,
                    statusBanner = fallbackNotice,
                    activePanel = if (autoStartDemo) NavPanel.NONE else NavPanel.ROUTE,
                )
            }
            if (autoStartDemo) {
                simulator.start()
            }
            persistCurrentState()
        }
    }

    fun selectAlternativeRoute(route: Route) {
        val state = _uiState.value
        val currentPrimary = state.activeRoute ?: return
        val newAlternatives = (state.alternativeRoutes.filter { it.id != route.id } + currentPrimary)
            .take(RouteRequest.MAX_ALTERNATIVES)
        val projected = corridorProjector.projectOntoRoute(route, corridorLandmarks)
        val summary = corridorProjector.summarizeJurisdictions(route, corridorLandmarks)
        val window = corridorBuilder.buildAdaptiveWindow(
            currentRouteDistanceMeters = 0.0,
            scrollOffsetMeters = 0.0,
            totalRouteLengthMeters = route.totalDistanceMeters,
            items = projected,
            enabledTypes = state.enabledCorridorTypes,
            maxHorizonMeters = state.corridorLookaheadMeters,
        )
        guidanceArbiter.reset()
        offRouteDetector.reset()
        simulator.stop()
        simulator.loadRoute(route, 0.0)
        lastPersistedProgressMeters = 0.0
        _uiState.update {
            it.copy(
                activeRoute = route,
                alternativeRoutes = newAlternatives,
                allCorridorItems = projected,
                corridorScrollOffsetMeters = 0.0,
                corridorWindowStartMeters = window.windowStartMeters,
                corridorAdaptiveHorizonMeters = window.horizonMeters,
                visibleCorridorItems = window.items,
                routeJurisdictionSummary = summary,
                demoProgressMeters = 0.0,
                isDemoDriving = false,
                currentSpeedKmh = 0,
                currentSpeedLimitKmh = route.steps.firstOrNull()?.speedLimitKmh,
            )
        }
        persistCurrentState()
    }

    fun toggleVoiceMute() {
        _uiState.update { it.copy(isVoiceMuted = !it.isVoiceMuted) }
    }

    fun toggleTunnelDropout() {
        val next = !_uiState.value.isTunnelDropoutSimulated
        simulator.setTunnelDropoutActive(next)
        _uiState.update {
            it.copy(
                isTunnelDropoutSimulated = next,
                statusBanner = if (next) "Tunnel mode: GPS lost → Dead Reckoning active" else "GNSS signal restored",
            )
        }
    }

    fun toggleOffRouteDrift() {
        val next = !_uiState.value.isOffRouteDriftSimulated
        simulator.setOffRouteDriftActive(next)
        _uiState.update {
            it.copy(
                isOffRouteDriftSimulated = next,
                statusBanner = if (next) "Simulating 90m off-route drift (reroutes in 3s)..." else null,
            )
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        runPoiSearch(query = query, category = _uiState.value.selectedPoiCategory, debounceMs = 300L)
    }

    fun onSearchCategorySelected(category: PoiCategory?) {
        val next = if (_uiState.value.selectedPoiCategory == category) null else category
        _uiState.update { it.copy(selectedPoiCategory = next) }
        runPoiSearch(query = _uiState.value.searchQuery, category = next, debounceMs = 0L)
    }

    private fun runPoiSearch(query: String, category: PoiCategory?, debounceMs: Long = 0L) {
        searchJob?.cancel()
        searchJob = scope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            _uiState.update { it.copy(isSearching = true) }
            val center = _uiState.value.vehiclePosition
            val bounds = BoundingBox(
                southWest = GeoPoint(
                    (center.latitude - 0.6).coerceIn(-89.0, 89.0),
                    (center.longitude - 0.8).coerceIn(-179.0, 179.0),
                ),
                northEast = GeoPoint(
                    (center.latitude + 0.6).coerceIn(-89.0, 89.0),
                    (center.longitude + 0.8).coerceIn(-179.0, 179.0),
                ),
            )
            val categories = category?.let { setOf(it) } ?: emptySet()
            val hits = runCatching { poiRepository.search(query, bounds, categories) }
                .getOrElse { emptyList() }
            _uiState.update { it.copy(searchResults = hits, isSearching = false) }
        }
    }

    fun downloadRegionPack(packId: String) {
        scope.launch {
            offlinePackManager.downloadPack(packId)
        }
    }

    fun deleteRegionPack(packId: String) {
        scope.launch {
            offlinePackManager.deletePack(packId)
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
                    activePanel = NavPanel.NONE,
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
        guidanceArbiter.reset()
        offRouteDetector.reset()
        lastPersistedProgressMeters = 0.0
        _uiState.update { state ->
            state.copy(
                destination = null,
                destinationLabel = null,
                intermediateWaypoints = emptyList(),
                pendingMapTap = null,
                activeRoute = null,
                alternativeRoutes = emptyList(),
                allCorridorItems = emptyList(),
                visibleCorridorItems = emptyList(),
                routeJurisdictionSummary = null,
                activeInstruction = null,
                vehiclePosition = state.origin,
                vehicleBearingDegrees = 0.0,
                positionSource = PositionSource.GNSS,
                positionConfidence = 1.0,
                isTunnelDropoutSimulated = false,
                isOffRouteDriftSimulated = false,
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
        _uiState.update {
            it.copy(
                vehicleProfile = profile,
                hasPendingRouteSettings = it.destination != null,
            )
        }
        persistCurrentState()
    }

    fun adjustVehicleDimensions(
        heightDeltaMeters: Double = 0.0,
        lengthDeltaMeters: Double = 0.0,
        weightDeltaKg: Double = 0.0,
    ) {
        val current = _uiState.value.vehicleProfile
        val updated = current.copy(
            heightMeters = ((current.heightMeters + heightDeltaMeters) * 10).toInt().coerceIn(12, 42) / 10.0,
            lengthMeters = ((current.lengthMeters + lengthDeltaMeters) * 10).toInt().coerceIn(30, 120) / 10.0,
            weightKg = (current.weightKg + weightDeltaKg).coerceIn(1_000.0, 12_000.0),
        )
        selectVehicleProfile(updated)
    }

    fun setFerryPreference(preference: FerryPreference) {
        selectVehicleProfile(_uiState.value.vehicleProfile.copy(ferryPreference = preference))
    }

    fun setTollHandling(handling: TollHandling) {
        _uiState.update {
            it.copy(
                tollHandling = handling,
                hasPendingRouteSettings = it.destination != null,
            )
        }
        persistCurrentState()
    }

    /**
     * Cycles a country's per-country vignette/toll override:
     * Default -> ALLOW (Have Vignette/Pass) -> AVOID (No Vignette / Avoid Tolls) -> Default.
     */
    fun cycleCountryTollHandling(countryCode: String) {
        val code = countryCode.uppercase()
        val current = _uiState.value.countryTollOverrides[code]
        val updated = _uiState.value.countryTollOverrides.toMutableMap()
        when (current) {
            null -> updated[code] = TollHandling.ALLOW
            TollHandling.ALLOW -> updated[code] = TollHandling.AVOID
            else -> updated.remove(code)
        }
        _uiState.update {
            it.copy(
                countryTollOverrides = updated,
                hasPendingRouteSettings = it.destination != null,
            )
        }
        persistCurrentState()
    }

    /**
     * Confirms batched vehicle/toll/ferry settings and recalculates the active route once.
     */
    fun applyRouteSettings() {
        val state = _uiState.value
        val dest = state.destination
        _uiState.update { it.copy(hasPendingRouteSettings = false, activePanel = NavPanel.NONE) }
        if (dest != null) {
            calculateRouteTo(
                destination = dest,
                intermediateWaypoints = state.intermediateWaypoints,
                label = state.destinationLabel,
            )
        }
    }

    fun scrollCorridorBy(deltaMeters: Double) {
        _uiState.update { state ->
            val routeLen = state.activeRoute?.totalDistanceMeters ?: return@update state
            val maxOffset = (routeLen - state.demoProgressMeters - 5_000.0).coerceAtLeast(0.0)
            val nextOffset = (state.corridorScrollOffsetMeters + deltaMeters).coerceIn(0.0, maxOffset)
            val window = corridorBuilder.buildAdaptiveWindow(
                currentRouteDistanceMeters = state.demoProgressMeters,
                scrollOffsetMeters = nextOffset,
                totalRouteLengthMeters = routeLen,
                items = state.allCorridorItems,
                enabledTypes = state.enabledCorridorTypes,
                maxHorizonMeters = state.corridorLookaheadMeters,
            )
            state.copy(
                corridorScrollOffsetMeters = nextOffset,
                corridorWindowStartMeters = window.windowStartMeters,
                corridorAdaptiveHorizonMeters = window.horizonMeters,
                visibleCorridorItems = window.items,
            )
        }
    }

    fun resetCorridorScroll() {
        scrollCorridorBy(-_uiState.value.corridorScrollOffsetMeters)
    }

    fun setCorridorLookaheadMeters(lookaheadMeters: Double) {
        _uiState.update { state ->
            val routeLen = state.activeRoute?.totalDistanceMeters ?: 0.0
            val window = corridorBuilder.buildAdaptiveWindow(
                currentRouteDistanceMeters = state.demoProgressMeters,
                scrollOffsetMeters = state.corridorScrollOffsetMeters,
                totalRouteLengthMeters = routeLen,
                items = state.allCorridorItems,
                enabledTypes = state.enabledCorridorTypes,
                maxHorizonMeters = lookaheadMeters,
            )
            state.copy(
                corridorLookaheadMeters = lookaheadMeters,
                corridorWindowStartMeters = window.windowStartMeters,
                corridorAdaptiveHorizonMeters = window.horizonMeters,
                visibleCorridorItems = window.items,
            )
        }
        persistCurrentState()
    }

    fun toggleCorridorItemType(type: CorridorItemType) {
        _uiState.update { state ->
            val nextTypes = if (type in state.enabledCorridorTypes) {
                state.enabledCorridorTypes - type
            } else {
                state.enabledCorridorTypes + type
            }
            val routeLen = state.activeRoute?.totalDistanceMeters ?: 0.0
            val window = corridorBuilder.buildAdaptiveWindow(
                currentRouteDistanceMeters = state.demoProgressMeters,
                scrollOffsetMeters = state.corridorScrollOffsetMeters,
                totalRouteLengthMeters = routeLen,
                items = state.allCorridorItems,
                enabledTypes = nextTypes,
                maxHorizonMeters = state.corridorLookaheadMeters,
            )
            state.copy(
                enabledCorridorTypes = nextTypes,
                corridorWindowStartMeters = window.windowStartMeters,
                corridorAdaptiveHorizonMeters = window.horizonMeters,
                visibleCorridorItems = window.items,
            )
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

    fun toggleTerrainHillshade() {
        _uiState.update { it.copy(terrainHillshadeEnabled = !it.terrainHillshadeEnabled) }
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

    fun focusOnCorridorItem(item: CorridorTimelineItem) {
        val state = _uiState.value
        val target = item.location
            ?: state.activeRoute?.let {
                RouteGeometry.sampleAlongRoute(it, item.routeDistanceMeters).location
            }
            ?: return
        _uiState.update {
            it.copy(
                isCameraFollowing = false,
                selectedCorridorItem = item,
                cameraFocusPoint = target,
                cameraFocusRequestId = it.cameraFocusRequestId + 1L,
            )
        }
    }

    fun dismissSelectedCorridorItem() {
        _uiState.update { it.copy(selectedCorridorItem = null) }
    }

    fun addSelectedCorridorItemAsStop() {
        val state = _uiState.value
        val item = state.selectedCorridorItem ?: return
        val point = item.location
            ?: state.activeRoute?.let { RouteGeometry.sampleAlongRoute(it, item.routeDistanceMeters).location }
            ?: return
        val dest = state.destination ?: return
        val updatedStops = state.intermediateWaypoints + point
        _uiState.update { it.copy(selectedCorridorItem = null) }
        calculateRouteTo(
            destination = dest,
            intermediateWaypoints = updatedStops,
            label = state.destinationLabel,
        )
    }

    fun requestCenterOnVehicle() {
        _uiState.update {
            it.copy(
                isCameraFollowing = true,
                selectedCorridorItem = null,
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
            intermediateWaypoints = state.intermediateWaypoints,
            activeRoute = state.activeRoute,
            vehicleProfile = state.vehicleProfile,
            mapTheme = state.mapTheme,
            preferredProvider = state.preferredProvider,
            mapTilerApiKey = state.mapTilerApiKey.takeIf { it.isNotBlank() },
            tollHandling = state.tollHandling,
            countryTollOverrides = state.countryTollOverrides,
            corridorLookaheadMeters = state.corridorLookaheadMeters,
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
