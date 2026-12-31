package com.veyo.nav.state

import com.veyo.nav.data.corridor.EuropeanCorridorCatalog
import com.veyo.nav.data.map.DefaultMapStyleProvider
import com.veyo.nav.data.packs.InMemoryRoutingPackManager
import com.veyo.nav.data.positioning.SimulatedPositioningEngine
import com.veyo.nav.data.session.DriverLogbookCodec
import com.veyo.nav.data.session.InMemoryDriverLogbookRepository
import com.veyo.nav.data.session.SettingsBackupCodec
import com.veyo.nav.data.session.SettingsImportResult
import com.veyo.nav.domain.model.AvoidedRouteSection
import com.veyo.nav.domain.model.BadgeId
import com.veyo.nav.domain.model.BadgeUnlockEvent
import com.veyo.nav.domain.model.BearingStabilizer
import com.veyo.nav.domain.model.BoundingBox
import com.veyo.nav.domain.model.CameraMode
import com.veyo.nav.domain.model.CorridorEventProjector
import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.CorridorLandmark
import com.veyo.nav.domain.model.CorridorProximityPreset
import com.veyo.nav.domain.model.CorridorTimelineItem
import com.veyo.nav.domain.model.DefaultGuidanceArbiter
import com.veyo.nav.domain.model.DetourProposal
import com.veyo.nav.domain.model.DriverLogbook
import com.veyo.nav.domain.model.DriverLogbookTracker
import com.veyo.nav.domain.model.DriverShareCodeGenerator
import com.veyo.nav.domain.model.EuropeanJurisdictions
import com.veyo.nav.domain.model.FerryPreference
import com.veyo.nav.domain.model.FusedPosition
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.GnssOutlierFilter
import com.veyo.nav.domain.model.GuidancePriority
import com.veyo.nav.domain.model.LogbookMoment
import com.veyo.nav.domain.model.ManeuverArrowOverlay
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.domain.model.MapProviderId
import com.veyo.nav.domain.model.MapStyleSpec
import com.veyo.nav.domain.model.MapThemeMode
import com.veyo.nav.domain.model.NavigationSessionSnapshot
import com.veyo.nav.domain.model.OfflineRoutingUnavailableException
import com.veyo.nav.domain.model.OnlineRoutingServerException
import com.veyo.nav.domain.model.OffRouteDetector
import com.veyo.nav.domain.model.PackDownloadState
import com.veyo.nav.domain.model.Poi
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.PositionSource
import com.veyo.nav.domain.model.RegionPackStatus
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteBarPresentationPolicy
import com.veyo.nav.domain.model.RouteElevationProfile
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.RouteJurisdictionSummary
import com.veyo.nav.domain.model.RouteMotionSmoother
import com.veyo.nav.domain.model.RouteOptimization
import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.RouteStopDraft
import com.veyo.nav.domain.model.RoutingEngineSource
import com.veyo.nav.domain.model.SavedPlace
import com.veyo.nav.domain.model.TollHandling
import com.veyo.nav.domain.model.TrafficAvoidancePolicy
import com.veyo.nav.domain.model.TrafficHazardKind
import com.veyo.nav.domain.model.TrafficIncident
import com.veyo.nav.domain.model.TrafficSeverity
import com.veyo.nav.domain.model.TurnInstruction
import com.veyo.nav.domain.model.VehicleMotionCue
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.model.VehicleType
import com.veyo.nav.domain.model.WaypointProgressTracker
import com.veyo.nav.domain.model.WaypointProximityState
import com.veyo.nav.domain.model.VoiceGuidanceMode
import com.veyo.nav.domain.model.Waypoint
import com.veyo.nav.domain.model.WeatherSnapshot
import com.veyo.nav.domain.port.ICrossingScheduleProvider
import com.veyo.nav.domain.port.IDriverLogbookRepository
import com.veyo.nav.domain.port.IElevationProvider
import com.veyo.nav.domain.port.IGuidanceArbiter
import com.veyo.nav.domain.port.IMapStyleProvider
import com.veyo.nav.domain.port.IOfflinePackManager
import com.veyo.nav.domain.port.IRoutingPackManager
import com.veyo.nav.domain.port.IPoiRepository
import com.veyo.nav.domain.port.IPositioningEngine
import com.veyo.nav.domain.port.IRoutingEngine
import com.veyo.nav.domain.port.ISessionRepository
import com.veyo.nav.domain.port.ITrafficProvider
import com.veyo.nav.domain.port.IWeatherProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

enum class NavPanel {
    NONE,
    ROUTE,
    VEHICLE,
    SETTINGS,
    PLANNING_CRITERIA,
    SEARCH,
    SAVED_PLACES,
    PACKS,
}

/**
 * Editable snapshot of all user-configurable settings.
 * Sub-screens edit a draft copy; nothing is applied or recalculated until the final Settings OK.
 */
data class SettingsDraft(
    val activeVehicleType: VehicleType,
    val carProfile: VehicleProfile,
    val camperProfile: VehicleProfile,
    val routeOptimization: RouteOptimization,
    val tollHandling: TollHandling,
    val panPoiCategories: Set<PoiCategory>,
    val enabledCorridorTypes: Set<CorridorItemType>,
    val corridorProximity: CorridorProximityPreset,
    val corridorLookaheadMeters: Double,
    val mapTheme: MapThemeMode,
    val preferredProvider: MapProviderId,
    val terrainHillshadeEnabled: Boolean,
    val autoZoomEnabled: Boolean,
    val voiceGuidanceMode: VoiceGuidanceMode,
    val tomTomApiKey: String,
    val mapTilerApiKey: String,
) {
    val vehicleProfile: VehicleProfile
        get() = if (activeVehicleType == VehicleType.CAMPER) camperProfile else carProfile

    val countryTollOverrides: Map<String, TollHandling>
        get() = vehicleProfile.countryTollOverrides

    fun profileFor(type: VehicleType): VehicleProfile =
        if (type == VehicleType.CAMPER) camperProfile else carProfile

    fun updateProfile(
        type: VehicleType,
        transform: (VehicleProfile) -> VehicleProfile,
    ): SettingsDraft = if (type == VehicleType.CAMPER) {
        copy(camperProfile = transform(camperProfile))
    } else {
        copy(carProfile = transform(carProfile))
    }

    fun updateActiveProfile(transform: (VehicleProfile) -> VehicleProfile): SettingsDraft =
        updateProfile(activeVehicleType, transform)

    fun changeCountFrom(base: SettingsDraft): Int {
        var count = 0
        if (activeVehicleType != base.activeVehicleType) count++
        if (carProfile != base.carProfile) count++
        if (camperProfile != base.camperProfile) count++
        if (routeOptimization != base.routeOptimization) count++
        if (tollHandling != base.tollHandling) count++
        if (panPoiCategories != base.panPoiCategories) count++
        if (enabledCorridorTypes != base.enabledCorridorTypes) count++
        if (corridorProximity != base.corridorProximity) count++
        if (corridorLookaheadMeters != base.corridorLookaheadMeters) count++
        if (mapTheme != base.mapTheme) count++
        if (preferredProvider != base.preferredProvider) count++
        if (terrainHillshadeEnabled != base.terrainHillshadeEnabled) count++
        if (autoZoomEnabled != base.autoZoomEnabled) count++
        if (voiceGuidanceMode != base.voiceGuidanceMode) count++
        if (tomTomApiKey.trim() != base.tomTomApiKey.trim()) count++
        if (mapTilerApiKey.trim() != base.mapTilerApiKey.trim()) count++
        return count
    }

    fun affectsRouting(base: SettingsDraft): Boolean =
        activeVehicleType != base.activeVehicleType ||
            vehicleProfile.heightMeters != base.vehicleProfile.heightMeters ||
            vehicleProfile.widthMeters != base.vehicleProfile.widthMeters ||
            vehicleProfile.lengthMeters != base.vehicleProfile.lengthMeters ||
            vehicleProfile.weightKg != base.vehicleProfile.weightKg ||
            vehicleProfile.ferryPreference != base.vehicleProfile.ferryPreference ||
            vehicleProfile.countryTollOverrides != base.vehicleProfile.countryTollOverrides ||
            routeOptimization != base.routeOptimization ||
            tollHandling != base.tollHandling
}

/**
 * Lightweight 30 Hz motion snapshot separated from [NavigationUiState] so high-frequency
 * vehicle cursor & camera updates never trigger full-screen Jetpack Compose recompositions.
 */
data class VehicleMotionFrame(
    val position: GeoPoint = NavigationUiState.DEFAULT_HOME_ORIGIN,
    val bearingDegrees: Double = 0.0,
    val alongTrackMeters: Double = 0.0,
    val positionSource: PositionSource = PositionSource.GNSS,
    val isInTunnel: Boolean = false,
)

data class NavigationUiState(
    val origin: GeoPoint = DEFAULT_HOME_ORIGIN,
    val originLabel: String? = null,
    val isCustomStartOrigin: Boolean = false,
    val lastKnownGnssLocation: GeoPoint? = null,
    val pendingCustomStartLiveNavConfirm: Boolean = false,
    val destination: GeoPoint? = null,
    val destinationLabel: String? = null,
    val intermediateWaypoints: List<GeoPoint> = emptyList(),
    val intermediateWaypointLabels: List<String> = emptyList(),
    val nextWaypointRouteDistanceMeters: Double? = null,
    val pendingMapTap: GeoPoint? = null,
    val pendingMapTapLabel: String? = null,
    val pendingMapTapPoi: Poi? = null,
    val pendingMapTapSavedPlace: SavedPlace? = null,
    val savedPlaces: List<SavedPlace> = emptyList(),
    val activeRoute: Route? = null,
    val alternativeRoutes: List<Route> = emptyList(),
    val plannedRouteSlots: List<Route> = emptyList(),
    val routingEngineSource: RoutingEngineSource? = null,
    val offlineRoutingMissingPackHint: String? = null,
    val isRouting: Boolean = false,
    val hasPendingRouteSettings: Boolean = false,
    val vehiclePosition: GeoPoint = DEFAULT_HOME_ORIGIN,
    val vehicleBearingDegrees: Double = 0.0,
    val positionSource: PositionSource = PositionSource.GNSS,
    val positionConfidence: Double = 1.0,
    val currentSpeedKmh: Int = 0,
    val currentSpeedLimitKmh: Int? = null,
    val activeInstruction: TurnInstruction? = null,
    val voiceGuidanceMode: VoiceGuidanceMode = VoiceGuidanceMode.FULL,
    val isTunnelDropoutSimulated: Boolean = false,
    val isOffRouteDriftSimulated: Boolean = false,
    val activeTrafficIncidents: List<TrafficIncident> = emptyList(),
    val viewportTrafficIncidents: List<TrafficIncident> = emptyList(),
    val selectedMapIncident: TrafficIncident? = null,
    val isRefreshingTraffic: Boolean = false,
    val liveTrafficSummary: String? = null,
    val detourProposal: DetourProposal? = null,
    val elevationProfile: RouteElevationProfile? = null,
    val originWeather: WeatherSnapshot? = null,
    val destinationWeather: WeatherSnapshot? = null,
    val demoProgressMeters: Double = 0.0,
    val isDemoDriving: Boolean = false,
    val isLiveDrivingActive: Boolean = false,
    val demoSpeedMultiplier: Double = 1.0,
    val vehicleProfile: VehicleProfile = VehicleProfile.defaultCar(),
    val carProfile: VehicleProfile = VehicleProfile.defaultCar(),
    val camperProfile: VehicleProfile = VehicleProfile.defaultCamper(),
    val routeOptimization: RouteOptimization = RouteOptimization.FASTEST,
    val tollHandling: TollHandling = TollHandling.WARN,
    val countryTollOverrides: Map<String, TollHandling> = emptyMap(),
    val corridorLookaheadMeters: Double = 25_000.0,
    val corridorProximity: CorridorProximityPreset = CorridorProximityPreset.TIGHT,
    val corridorScrollOffsetMeters: Double = 0.0,
    val enabledCorridorTypes: Set<CorridorItemType> = CorridorItemType.entries.toSet(),
    val panPoiCategories: Set<PoiCategory> = setOf(
        PoiCategory.CAMPING,
        PoiCategory.PARKING,
        PoiCategory.FUEL,
        PoiCategory.REST_AREA,
    ),
    val mapPanPois: List<Poi> = emptyList(),
    val allCorridorItems: List<CorridorTimelineItem> = emptyList(),
    val selectedCorridorItem: CorridorTimelineItem? = null,
    val selectedCorridorOpenedFromOverview: Boolean = false,
    val avoidedRouteSections: List<AvoidedRouteSection> = emptyList(),
    val routeJurisdictionSummary: RouteJurisdictionSummary? = null,
    val mapTheme: MapThemeMode = MapThemeMode.AUTO,
    val terrainHillshadeEnabled: Boolean = true,
    val autoZoomEnabled: Boolean = true,
    val preferred3dTiltDegrees: Double = 58.0,
    val preferredProvider: MapProviderId = MapProviderId.MAPTILER,
    val mapTilerApiKey: String = "",
    val tomTomApiKey: String = "",
    val activeStyle: MapStyleSpec,
    val styleFallbackIndex: Int = 0,
    val activePanel: NavPanel = NavPanel.NONE,
    val isCameraFollowing: Boolean = true,
    val cameraMode: CameraMode = CameraMode.TWO_D,
    val cameraModeToggleRequestId: Long = 0L,
    val cameraCenterRequestId: Long = 0L,
    val cameraFocusPoint: GeoPoint? = null,
    val cameraFocusBounds: List<GeoPoint> = emptyList(),
    val cameraFocusRequestId: Long = 0L,
    val restoredFromCrash: Boolean = false,
    val statusBanner: String? = null,
    val searchQuery: String = "",
    val selectedPoiCategory: PoiCategory? = null,
    val searchRadiusKm: Int = 20,
    val searchResults: List<Poi> = emptyList(),
    val previewedSearchPoi: Poi? = null,
    val isSearching: Boolean = false,
    val stopPickerSearchResults: List<Poi> = emptyList(),
    val isSearchingStopPicker: Boolean = false,
    val offlinePacks: List<RegionPackStatus> = emptyList(),
    val routingPacks: List<RegionPackStatus> = emptyList(),
    val isOriginCoveredOffline: Boolean = false,
    val isOriginRoutingCoveredOffline: Boolean = false,
    val isNetworkOffline: Boolean = false,
    val preferredPacksTab: Int = 0,
    val cachedManeuverArrow: ManeuverArrowOverlay? = null,
    val driverLogbook: DriverLogbook = DriverLogbook.empty(),
    val activeBadgeUnlockToast: BadgeUnlockEvent? = null,
    val activeLogbookMoment: LogbookMoment? = null,
    val pendingLogbookBadgeHighlight: BadgeId? = null,
) {
    val isActivelyNavigating: Boolean
        get() = isDemoDriving || (activeRoute != null && isLiveDrivingActive)

    val upcomingManeuverArrow: ManeuverArrowOverlay?
        get() = cachedManeuverArrow

    fun toSettingsDraft(): SettingsDraft = SettingsDraft(
        activeVehicleType = vehicleProfile.type,
        carProfile = if (vehicleProfile.type == VehicleType.CAR) {
            vehicleProfile.copy(countryTollOverrides = countryTollOverrides)
        } else {
            carProfile
        },
        camperProfile = if (vehicleProfile.type == VehicleType.CAMPER) {
            vehicleProfile.copy(countryTollOverrides = countryTollOverrides)
        } else {
            camperProfile
        },
        routeOptimization = routeOptimization,
        tollHandling = tollHandling,
        panPoiCategories = panPoiCategories,
        enabledCorridorTypes = enabledCorridorTypes,
        corridorProximity = corridorProximity,
        corridorLookaheadMeters = corridorLookaheadMeters,
        mapTheme = mapTheme,
        preferredProvider = preferredProvider,
        terrainHillshadeEnabled = terrainHillshadeEnabled,
        autoZoomEnabled = autoZoomEnabled,
        voiceGuidanceMode = voiceGuidanceMode,
        tomTomApiKey = tomTomApiKey,
        mapTilerApiKey = mapTilerApiKey,
    )

    val remainingDistanceMeters: Double
        get() = activeRoute?.let { (it.totalDistanceMeters - demoProgressMeters).coerceAtLeast(0.0) } ?: 0.0

    val routeDecisionSections: List<CorridorTimelineItem>
        get() = allCorridorItems.filter { it.type.isRouteDecisionSection }

    val routeTrafficItems: List<CorridorTimelineItem>
        get() = allCorridorItems.filter {
            it.type == CorridorItemType.TRAFFIC || it.type == CorridorItemType.CLOSED_LANE
        }

    val effectiveEnabledCorridorTypes: Set<CorridorItemType>
        get() {
            val types = enabledCorridorTypes.toMutableSet()
            types += CorridorItemType.WAYPOINT
            if (PoiCategory.FUEL !in panPoiCategories) types.remove(CorridorItemType.FUEL)
            if (PoiCategory.PARKING !in panPoiCategories &&
                PoiCategory.REST_AREA !in panPoiCategories &&
                PoiCategory.CAMPING !in panPoiCategories
            ) {
                types.remove(CorridorItemType.PARKING)
            }
            return types
        }

    val allDisplayTrafficIncidents: List<TrafficIncident>
        get() {
            if (viewportTrafficIncidents.isEmpty()) return activeTrafficIncidents
            if (activeTrafficIncidents.isEmpty()) return viewportTrafficIncidents
            val merged = LinkedHashMap<String, TrafficIncident>()
            activeTrafficIncidents.forEach { merged[it.id] = it }
            viewportTrafficIncidents.forEach { merged.putIfAbsent(it.id, it) }
            return merged.values.toList()
        }

    companion object {
        val DEFAULT_HOME_ORIGIN = GeoPoint(
            latitude = 47.38605127835311,
            longitude = 9.517826337793556,
        )
    }
}

/**
 * Pure Kotlin navigation state holder (decoupled from Compose/Activity for Android Auto readiness).
 * Wires M5 live GNSS + Demo Drive, 3-state voice guidance, dynamic Valhalla corridor extraction,
 * Google-Maps-style 5-second auto-accept traffic detours, elevation, weather, Pan-POIs, and crash recovery.
 */
class NavigationController(
    private val routingEngine: IRoutingEngine,
    private val styleProvider: IMapStyleProvider,
    private val sessionRepository: ISessionRepository,
    private val driverLogbookRepository: IDriverLogbookRepository = InMemoryDriverLogbookRepository(),
    private val poiRepository: IPoiRepository,
    private val offlinePackManager: IOfflinePackManager,
    private val routingPackManager: IRoutingPackManager = InMemoryRoutingPackManager(),
    private val livePositioningEngine: IPositioningEngine? = null,
    private val elevationProvider: IElevationProvider? = null,
    private val weatherProvider: IWeatherProvider? = null,
    private val crossingScheduleProvider: ICrossingScheduleProvider? = null,
    private val trafficProvider: ITrafficProvider? = null,
    private val reverseGeocode: (suspend (GeoPoint) -> String?)? = null,
    private val defaultMapTilerApiKey: String = "",
    private val defaultTomTomApiKey: String = "",
    private val guidanceArbiter: IGuidanceArbiter = DefaultGuidanceArbiter(),
    private val offRouteDetector: OffRouteDetector = OffRouteDetector(),
    private val motionSmoother: RouteMotionSmoother = RouteMotionSmoother(),
    private val outlierFilter: GnssOutlierFilter = GnssOutlierFilter(),
    private val bearingStabilizer: BearingStabilizer = BearingStabilizer(),
    private val imuMotionCueProvider: () -> VehicleMotionCue = { VehicleMotionCue.NORMAL },
    private val imuYawRateProvider: () -> Double = { 0.0 },
    private val waypointTracker: WaypointProgressTracker = WaypointProgressTracker(),
    private val corridorProjector: CorridorEventProjector = CorridorEventProjector(),
    private val corridorLandmarks: List<CorridorLandmark> = EuropeanCorridorCatalog.allLandmarks,
    private val onSpeakInstruction: (TurnInstruction) -> Unit = {},
    private val onStopSpeech: () -> Unit = {},
    private val onLogEvent: (String, Map<String, Any?>) -> Unit = { _, _ -> },
    private val clockMs: () -> Long = System::currentTimeMillis,
    private val onRecordGnssTrace: (FusedPosition) -> Unit = {},
    private val simulator: SimulatedPositioningEngine = SimulatedPositioningEngine(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private val logbookTracker = DriverLogbookTracker(driverLogbookRepository.load())
    private val pendingBadgeToastQueue = ArrayDeque<BadgeUnlockEvent>()
    private val pendingLogbookMomentQueue = ArrayDeque<LogbookMoment>()
    private var lastLogbookPersistMs: Long = 0L

    private val _uiState = MutableStateFlow(
        NavigationUiState(
            mapTilerApiKey = defaultMapTilerApiKey.trim(),
            tomTomApiKey = defaultTomTomApiKey.trim(),
            driverLogbook = logbookTracker.logbook,
            activeStyle = resolveChain(
                theme = MapThemeMode.AUTO,
                preferredProvider = MapProviderId.MAPTILER,
                apiKey = defaultMapTilerApiKey.trim(),
                isOffline = false,
                hasOfflineMapTiles = false,
            ).first(),
        ),
    )
    val uiState: StateFlow<NavigationUiState> = _uiState.asStateFlow()

    private val _motionFrame = MutableStateFlow(VehicleMotionFrame())
    val motionFrame: StateFlow<VehicleMotionFrame> = _motionFrame.asStateFlow()

    private val trafficPolicy = TrafficAvoidancePolicy()
    private val autoEvaluatedTrafficJamIds = LinkedHashSet<String>()
    private var trafficDetourEvalJob: Job? = null
    private var bannerDismissJob: Job? = null
    private var lastArrowStepDistM: Double = -1_000.0
    private var lastArrowRouteId: String? = null
    private var lastHudSmoothSyncDistM: Double = -1_000.0
    private var lastHudSmoothSyncMs: Long = 0L
    private var lastDrGuidanceEvalMs: Long = 0L
    private var lastSimEvalMs: Long = 0L

    private var lastPersistedProgressMeters: Double = 0.0
    private var lastRequestedDestination: GeoPoint? = null
    private var lastRequestedIntermediateWaypoints: List<GeoPoint> = emptyList()
    private var lastRequestedLabel: String? = null
    private val autoAvoidedClosureIds = LinkedHashSet<String>()
    private var autoClosureRerouteAttempts: Int = 0
    private val autoAvoidedCrossingKeys = LinkedHashSet<String>()
    private var autoCrossingRerouteAttempts: Int = 0
    private val crossingDepartureByRouteItem = java.util.concurrent.ConcurrentHashMap<Pair<String, String>, String>()
    private var lastViewportZoom: Double = 13.0
    private var smoothTickerJob: Job? = null
    private var searchJob: Job? = null
    private var stopPickerSearchJob: Job? = null
    private var routingJob: Job? = null
    private var detourCountdownJob: Job? = null
    private var trafficJob: Job? = null
    private var elevationJob: Job? = null
    private var viewportTrafficJob: Job? = null
    private var panPoiJob: Job? = null
    private var lastViewportTrafficCenter: GeoPoint? = null
    private var lastViewportTrafficFetchedAtMs: Long = 0L
    private var lastWeatherFetchMs: Long = 0L
    private var lastWeatherOrigin: GeoPoint? = null
    private var lastWeatherDest: GeoPoint? = null
    private val recentOffRouteRerouteMs = ArrayDeque<Long>()
    private var lastPanPoiCenter: GeoPoint? = null
    private var lastPanPoiZoom: Double = 0.0
    private var lastPanPoiFetchedAtMs: Long = 0L
    private var lastPanPoiBounds: BoundingBox? = null
    private var reverseGeocodeJob: Job? = null

    init {
        (guidanceArbiter as? DefaultGuidanceArbiter)?.apply {
            nearbyPoisProvider = { _uiState.value.mapPanPois }
            defaultCountryCodeProvider = { _uiState.value.routeJurisdictionSummary?.countries?.firstOrNull() }
        }
        observeSimulator()
        observeLiveGnss()
        observeOfflinePacks()
        hydrateSession()
        runPoiSearch(query = "", category = null)
        refreshPanPois()
        refreshOriginWeather()
    }

    private fun publishMotionFrame(
        position: GeoPoint,
        bearingDegrees: Double,
        alongTrackMeters: Double,
        positionSource: PositionSource,
    ) {
        val state = _uiState.value
        val insideRouteTunnel = state.activeRoute?.dynamicCorridorItems?.any { item ->
            item.type == CorridorItemType.TUNNEL &&
                item.lengthMeters > 0.0 &&
                alongTrackMeters >= item.routeDistanceMeters &&
                alongTrackMeters <= (item.routeDistanceMeters + item.lengthMeters)
        } == true
        val hasSimulatedAheadTunnel = state.activeRoute?.dynamicCorridorItems?.any {
            it.id == SIMULATED_TUNNEL_ITEM_ID
        } == true
        val inTunnel = insideRouteTunnel || (state.isTunnelDropoutSimulated && !hasSimulatedAheadTunnel)
        _motionFrame.value = VehicleMotionFrame(
            position = position,
            bearingDegrees = bearingDegrees,
            alongTrackMeters = alongTrackMeters,
            positionSource = positionSource,
            isInTunnel = inTunnel,
        )
    }

    private fun computeCachedArrow(route: Route?, progressMeters: Double, navigating: Boolean): ManeuverArrowOverlay? {
        if (route == null || !navigating) {
            lastArrowRouteId = null
            lastArrowStepDistM = -1_000.0
            return null
        }
        val currentCached = _uiState.value.cachedManeuverArrow
        if (route.id == lastArrowRouteId && kotlin.math.abs(progressMeters - lastArrowStepDistM) < 40.0) {
            return currentCached
        }
        lastArrowRouteId = route.id
        lastArrowStepDistM = progressMeters
        return RouteGeometry.upcomingManeuverArrow(
            route = route,
            currentDistanceMeters = progressMeters,
            maxLookaheadMeters = 650.0,
        )
    }

    fun on3dTiltGestureChanged(tiltDegrees: Double) {
        val clamped = tiltDegrees.coerceIn(
            com.veyo.nav.domain.model.NavigationCameraPolicy.MIN_3D_TILT_DEGREES,
            com.veyo.nav.domain.model.NavigationCameraPolicy.MAX_3D_TILT_DEGREES,
        )
        _uiState.update { state ->
            state.copy(
                preferred3dTiltDegrees = clamped,
                isCameraFollowing = if (state.isActivelyNavigating && state.cameraMode == CameraMode.THREE_D) {
                    true
                } else {
                    state.isCameraFollowing
                },
            )
        }
        persistCurrentState()
    }

    fun logPerfSample(sample: Map<String, Any?>) {
        onLogEvent("PERF_SAMPLE", sample)
    }

    fun logPerfDowngrade(tier: Int, reason: String) {
        onLogEvent("PERF_AUTO_DOWNGRADE", mapOf("tier" to tier, "reason" to reason))
    }

    private fun observeSimulator() {
        scope.launch {
            var lastDemoCorridorDist = -1_000.0
            var lastDemoUiSyncMs = 0L
            simulator.playbackState.collect { playback ->
                if (playback == null) return@collect
                if (playback.isFinished) {
                    val finishedRoute = _uiState.value.activeRoute
                    if (finishedRoute != null && finishedRoute.geometry.isNotEmpty()) {
                        simulator.stop()
                        simulator.loadRoute(finishedRoute, 0.0)
                        guidanceArbiter.reset()
                        offRouteDetector.reset()
                        lastPersistedProgressMeters = 0.0
                        lastDemoCorridorDist = -1_000.0
                        lastDemoUiSyncMs = 0L
                        val startBearing = RouteGeometry.sampleAlongRoute(finishedRoute, 0.0).bearingDegrees
                        publishMotionFrame(
                            finishedRoute.geometry.first(),
                            startBearing,
                            0.0,
                            PositionSource.GNSS,
                        )
                        _uiState.update { state ->
                            state.copy(
                                vehiclePosition = finishedRoute.geometry.first(),
                                vehicleBearingDegrees = startBearing,
                                demoProgressMeters = 0.0,
                                isDemoDriving = false,
                                currentSpeedKmh = 0,
                                currentSpeedLimitKmh = finishedRoute.speedLimitAt(0.0),
                                activeInstruction = null,
                                cachedManeuverArrow = null,
                                statusBanner = "Demo finished — reset to start",
                            )
                        }
                        persistCurrentState()
                        return@collect
                    }
                }
                if (playback.distanceMeters < lastDemoCorridorDist) {
                    lastDemoCorridorDist = -1_000.0
                }
                val nowMs = System.currentTimeMillis()
                val curState = _uiState.value
                // Engage simulated tunnel dead-reckoning right when demo playback enters/exits the
                // 10 km-ahead simulated tunnel on the route.
                if (curState.isTunnelDropoutSimulated) {
                    val simTunnel = curState.activeRoute?.dynamicCorridorItems?.firstOrNull {
                        it.id == SIMULATED_TUNNEL_ITEM_ID
                    }
                    if (simTunnel != null) {
                        val insideSimTunnel = playback.distanceMeters >= simTunnel.routeDistanceMeters &&
                            playback.distanceMeters <= (simTunnel.routeDistanceMeters + simTunnel.lengthMeters)
                        simulator.setTunnelDropoutActive(insideSimTunnel)
                    }
                }
                val activelyMovingDemo = simulator.isPlaying.value && !playback.isFinished
                val needsHudSync = kotlin.math.abs(playback.distanceMeters - lastDemoCorridorDist) >= 25.0 ||
                    (nowMs - lastDemoUiSyncMs) >= 250L ||
                    activelyMovingDemo != curState.isDemoDriving ||
                    playback.speedKmh.toInt() != curState.currentSpeedKmh ||
                    playback.speedLimitKmh != curState.currentSpeedLimitKmh
                if (!needsHudSync) return@collect
                lastDemoUiSyncMs = nowMs

                _uiState.update { state ->
                    if (kotlin.math.abs(playback.distanceMeters - lastDemoCorridorDist) >= 25.0) {
                        lastDemoCorridorDist = playback.distanceMeters
                    }
                    state.copy(
                        currentSpeedKmh = if (activelyMovingDemo) playback.speedKmh.toInt() else 0,
                        currentSpeedLimitKmh = playback.speedLimitKmh,
                        demoProgressMeters = playback.distanceMeters,
                        cachedManeuverArrow = computeCachedArrow(
                            state.activeRoute,
                            playback.distanceMeters,
                            activelyMovingDemo,
                        ),
                        isDemoDriving = activelyMovingDemo,
                    )
                }
                if (kotlin.math.abs(playback.distanceMeters - lastPersistedProgressMeters) >= 250.0) {
                    lastPersistedProgressMeters = playback.distanceMeters
                    persistCurrentState()
                }
            }
        }
        scope.launch {
            simulator.positions.collect { position ->
                handleFusedPosition(position, isSimulated = true)
            }
        }
        scope.launch {
            simulator.isPlaying.collect { playing ->
                _uiState.update { state ->
                    state.copy(
                        isDemoDriving = playing,
                        currentSpeedKmh = if (!playing && !state.isLiveDrivingActive) 0 else state.currentSpeedKmh,
                    )
                }
            }
        }
    }

    private fun observeLiveGnss() {
        val liveEngine = livePositioningEngine ?: return
        scope.launch {
            liveEngine.positions.collect { position ->
                if (_uiState.value.isDemoDriving) return@collect
                handleFusedPosition(position, isSimulated = false)
            }
        }
    }

    private fun handleFusedPosition(position: FusedPosition, isSimulated: Boolean) {
        val state = _uiState.value
        val route = state.activeRoute
        val now = position.timestampEpochMs

        // Only evaluate turn guidance, speak audio instructions, and trigger off-route rerouting
        // when the user has explicitly entered active navigation (Start or Demo Drive) — NEVER in planning mode!
        // In Demo Mode (60 Hz ticks), throttle full polyline projections to 4 Hz so the Main thread stays silky.
        val activelyNavigating = route != null && state.isActivelyNavigating
        val shouldEvalSim = !isSimulated ||
            position.source != state.positionSource ||
            (now - lastSimEvalMs) >= 250L
        if (activelyNavigating && isSimulated && shouldEvalSim) {
            lastSimEvalMs = now
        }
        val freshlyEvaluated = activelyNavigating && shouldEvalSim
        val evalPosition = if (isSimulated && state.demoSpeedMultiplier > 1.0) {
            position.copy(speedMps = position.speedMps * state.demoSpeedMultiplier)
        } else {
            position
        }
        val rawInstruction = if (freshlyEvaluated) {
            guidanceArbiter.evaluate(route, evalPosition, now)
        } else if (activelyNavigating) {
            state.activeInstruction?.copy(shouldSpeak = false)
        } else {
            null
        }
        val activeWpName = state.intermediateWaypointLabels.firstOrNull()?.takeIf { it.isNotBlank() } ?: "Waypoint 1"
        val instruction = if (
            rawInstruction != null &&
            state.intermediateWaypoints.isNotEmpty() &&
            rawInstruction.maneuver == ManeuverType.ARRIVE
        ) {
            rawInstruction.copy(text = "Reaching waypoint $activeWpName")
        } else {
            rawInstruction
        }

        if (freshlyEvaluated &&
            instruction != null &&
            instruction.shouldSpeak &&
            state.voiceGuidanceMode.shouldSpeak(instruction.priority)
        ) {
            onSpeakInstruction(instruction)
            onLogEvent("TURN_SPEAK", mapOf("text" to instruction.text, "priority" to instruction.priority.name))
        }

        val speedKmh = (position.speedMps * 3.6).toInt()
        if (!isSimulated) {
            if (!outlierFilter.accept(position, now)) {
                onLogEvent(
                    "GNSS_OUTLIER_REJECTED",
                    mapOf("accM" to position.accuracyMeters.toInt(), "speedKmh" to speedKmh),
                )
                return
            }
            if (position.source == PositionSource.GNSS) {
                _uiState.update { cur ->
                    if (cur.lastKnownGnssLocation == position.location) cur
                    else cur.copy(lastKnownGnssLocation = position.location)
                }
            }
        }
        if (activelyNavigating && shouldEvalSim && state.intermediateWaypoints.isNotEmpty()) {
            val activeWp = state.intermediateWaypoints.first()
            val wpEval = waypointTracker.evaluate(
                position = position.location,
                speedKmh = position.speedMps * 3.6,
                waypoint = activeWp,
            )
            when {
                wpEval.state == WaypointProximityState.REACHED -> {
                    val remainingWps = state.intermediateWaypoints.drop(1)
                    val remainingLabels = state.intermediateWaypointLabels.drop(1)
                    waypointTracker.reset()
                    val reachedInstruction = TurnInstruction(
                        id = "wp-reached-${route.id}-${activeWp.latitude}-${activeWp.longitude}",
                        distanceToManeuverMeters = 0.0,
                        maneuver = ManeuverType.STRAIGHT,
                        text = "Reached waypoint $activeWpName",
                        priority = GuidancePriority.HIGH,
                        shouldSpeak = true,
                    )
                    if (state.voiceGuidanceMode.shouldSpeak(reachedInstruction.priority)) {
                        onSpeakInstruction(reachedInstruction)
                    }
                    onLogEvent(
                        "WAYPOINT_CLEARED",
                        mapOf("label" to activeWpName, "distM" to wpEval.distanceMeters.toInt(), "speedKmh" to speedKmh),
                    )
                    val nextWpDist = remainingWps.firstOrNull()?.let {
                        RouteGeometry.projectOntoRoute(route, it).alongTrackMeters
                    }
                    _uiState.update { cur ->
                        val projected = corridorProjector.projectOntoRoute(
                            route = route,
                            landmarks = landmarksForRoute(route),
                            trafficIncidents = cur.activeTrafficIncidents,
                            proximityPreset = cur.corridorProximity,
                            waypoints = waypointPairs(remainingWps, remainingLabels),
                        )
                        cur.copy(
                            intermediateWaypoints = remainingWps,
                            intermediateWaypointLabels = remainingLabels,
                            nextWaypointRouteDistanceMeters = nextWpDist,
                            allCorridorItems = projected,
                            statusBanner = "Passed waypoint $activeWpName",
                        )
                    }
                    persistCurrentState()
                }
                wpEval.justEnteredApproaching -> {
                    val approachingInstruction = TurnInstruction(
                        id = "wp-approach-${route.id}-${activeWp.latitude}-${activeWp.longitude}",
                        distanceToManeuverMeters = wpEval.distanceMeters,
                        maneuver = ManeuverType.STRAIGHT,
                        text = "Reaching waypoint $activeWpName",
                        priority = GuidancePriority.HIGH,
                        shouldSpeak = true,
                    )
                    if (state.voiceGuidanceMode.shouldSpeak(approachingInstruction.priority)) {
                        onSpeakInstruction(approachingInstruction)
                    }
                    onLogEvent(
                        "WAYPOINT_APPROACHING",
                        mapOf("label" to activeWpName, "distM" to wpEval.distanceMeters.toInt(), "speedKmh" to speedKmh),
                    )
                    _uiState.update { cur ->
                        cur.copy(
                            activeInstruction = approachingInstruction.copy(shouldSpeak = false),
                            statusBanner = "Reaching waypoint $activeWpName",
                        )
                    }
                }
            }
        }
        if (!isSimulated) {
            if (activelyNavigating) {
                onRecordGnssTrace(position)
                val smoothed = motionSmoother.onGnssFix(route, position, state.destination, now)
                val destName = state.destinationLabel ?: "your destination"
                if (smoothed.hasArrived) {
                    val arrivalInstruction = TurnInstruction(
                        id = "arrive-${route.id}",
                        distanceToManeuverMeters = 0.0,
                        maneuver = ManeuverType.ARRIVE,
                        text = "You have arrived at $destName",
                        priority = GuidancePriority.HIGH,
                        shouldSpeak = true,
                    )
                    if (state.voiceGuidanceMode.shouldSpeak(arrivalInstruction.priority)) {
                        onSpeakInstruction(arrivalInstruction)
                    }
                    onLogEvent("ROUTE_ARRIVED", mapOf("routeId" to route.id, "dest" to destName))
                    val arrivalLog = logbookTracker.onRealDestinationArrived(
                        destinationName = destName,
                        location = smoothed.location,
                        vehicleType = state.vehicleProfile.type,
                        nowEpochMs = now,
                    )
                    applyLogbookResult(arrivalLog, forcePersist = true)
                    clearRoute()
                    _uiState.update { cur ->
                        cur.copy(
                            vehiclePosition = smoothed.location,
                            origin = smoothed.location,
                            statusBanner = "Arrived at $destName",
                        )
                    }
                    return
                }

                val progress = smoothed.alongTrackMeters

                publishMotionFrame(
                    position = smoothed.location,
                    bearingDegrees = smoothed.bearingDegrees,
                    alongTrackMeters = progress,
                    positionSource = smoothed.positionSource,
                )
                lastHudSmoothSyncDistM = progress
                lastHudSmoothSyncMs = now
                val prevLiveSource = state.positionSource
                _uiState.update { cur ->
                    cur.copy(
                        vehiclePosition = smoothed.location,
                        vehicleBearingDegrees = smoothed.bearingDegrees,
                        positionSource = smoothed.positionSource,
                        positionConfidence = position.confidence,
                        currentSpeedKmh = speedKmh,
                        currentSpeedLimitKmh = route.speedLimitAt(progress),
                        activeInstruction = if (cur.isActivelyNavigating) instruction?.copy(shouldSpeak = false) else null,
                        cachedManeuverArrow = computeCachedArrow(route, progress, cur.isActivelyNavigating),
                        demoProgressMeters = progress,
                        isOriginCoveredOffline = offlinePackManager.isPointCoveredOffline(position.location),
                        isOriginRoutingCoveredOffline = routingPackManager.isPointCoveredOffline(position.location),
                        statusBanner = if (smoothed.isPassingDestination) {
                            "Passing $destName — keep driving to loop back"
                        } else {
                            cur.statusBanner
                        },
                    )
                }
                if (smoothed.positionSource != prevLiveSource) {
                    notifyGpsSourceTransition(prevLiveSource, smoothed.positionSource)
                }
                recordRealDriveLogbookTick(
                    position = position,
                    isActivelyNavigating = true,
                    alongTrackMeters = progress,
                    isDeadReckoning = smoothed.positionSource == PositionSource.DEAD_RECKONING,
                    instruction = instruction,
                )
            } else {
                val stabilizedBearing = bearingStabilizer.updateFromGnss(
                    gnssBearingDegrees = position.bearingDegrees,
                    speedMps = position.speedMps,
                )
                publishMotionFrame(
                    position = position.location,
                    bearingDegrees = stabilizedBearing,
                    alongTrackMeters = state.demoProgressMeters,
                    positionSource = position.source,
                )
                _uiState.update { cur ->
                    cur.copy(
                        origin = if (cur.activeRoute == null) position.location else cur.origin,
                        vehiclePosition = position.location,
                        vehicleBearingDegrees = stabilizedBearing,
                        positionSource = position.source,
                        positionConfidence = position.confidence,
                        currentSpeedKmh = speedKmh,
                        currentSpeedLimitKmh = null,
                        activeInstruction = null,
                        cachedManeuverArrow = null,
                        isOriginCoveredOffline = offlinePackManager.isPointCoveredOffline(position.location),
                        isOriginRoutingCoveredOffline = routingPackManager.isPointCoveredOffline(position.location),
                    )
                }
                recordRealDriveLogbookTick(
                    position = position,
                    isActivelyNavigating = false,
                    alongTrackMeters = null,
                    isDeadReckoning = position.source == PositionSource.DEAD_RECKONING,
                    instruction = null,
                )
            }
        } else {
            publishMotionFrame(
                position = position.location,
                bearingDegrees = position.bearingDegrees,
                alongTrackMeters = simulator.playbackState.value?.distanceMeters ?: state.demoProgressMeters,
                positionSource = position.source,
            )
            // Keep HUD state decoupled from 30 fps simulated ticks unless source, step, text, or rounded distance changed
            val prevInstr = state.activeInstruction
            val instrChanged = instruction?.id != prevInstr?.id ||
                instruction?.displayText != prevInstr?.displayText ||
                (instruction != null && prevInstr != null &&
                    RouteBarPresentationPolicy.formatTurnDistance(instruction.distanceToManeuverMeters) !=
                    RouteBarPresentationPolicy.formatTurnDistance(prevInstr.distanceToManeuverMeters))
            if (position.source != state.positionSource || instrChanged) {
                _uiState.update {
                    it.copy(
                        positionSource = position.source,
                        positionConfidence = position.confidence,
                        activeInstruction = if (it.isActivelyNavigating) instruction?.copy(shouldSpeak = false) else null,
                    )
                }
            }
        }

        if (activelyNavigating && !state.isRouting && shouldEvalSim) {
            val offRoute = offRouteDetector.evaluate(
                route = route,
                position = position,
                nowEpochMs = now,
                hintAlongTrackMeters = state.demoProgressMeters,
            )
            if (offRoute.shouldReroute) {
                while (recentOffRouteRerouteMs.isNotEmpty() && (now - recentOffRouteRerouteMs.first()) > 60_000L) {
                    recentOffRouteRerouteMs.removeFirst()
                }
                val lastReroute = recentOffRouteRerouteMs.lastOrNull() ?: 0L
                val backoffMs = if (recentOffRouteRerouteMs.size >= 3) 15_000L else 0L
                if (backoffMs == 0L || (now - lastReroute) >= backoffMs) {
                    recentOffRouteRerouteMs.addLast(now)
                    if (!isSimulated) {
                        logbookTracker.onOffRouteReroute()
                    }
                    onLogEvent("OFF_ROUTE", mapOf("crossTrackM" to offRoute.crossTrackMeters.toInt()))
                    triggerAutomaticReroute(fromLocation = position.location)
                }
            }
        }
    }

    private fun startSmoothMotionTicker() {
        smoothTickerJob?.cancel()
        lastHudSmoothSyncDistM = -1_000.0
        lastHudSmoothSyncMs = 0L
        lastDrGuidanceEvalMs = 0L
        smoothTickerJob = scope.launch {
            while (true) {
                delay(16L)
                val s = _uiState.value
                if (!s.isLiveDrivingActive || s.isDemoDriving) break
                val route = s.activeRoute ?: break
                val now = clockMs()
                val out = motionSmoother.tick(route, now, imuCue = imuMotionCueProvider()) ?: continue

                // Always drive the 30 Hz MapLibre cursor & camera via decoupled StateFlow (zero HUD recomposition!)
                publishMotionFrame(
                    position = out.location,
                    bearingDegrees = out.bearingDegrees,
                    alongTrackMeters = out.alongTrackMeters,
                    positionSource = out.positionSource,
                )

                val newLimit = route.speedLimitAt(out.alongTrackMeters)
                val needsHudSync = out.positionSource != s.positionSource ||
                    newLimit != s.currentSpeedLimitKmh ||
                    kotlin.math.abs(out.alongTrackMeters - lastHudSmoothSyncDistM) >= 25.0 ||
                    (now - lastHudSmoothSyncMs) >= 500L

                if (needsHudSync) {
                    lastHudSmoothSyncDistM = out.alongTrackMeters
                    lastHudSmoothSyncMs = now
                    val drInstruction = if (out.positionSource != PositionSource.GNSS &&
                        (now - lastDrGuidanceEvalMs) >= 950L
                    ) {
                        lastDrGuidanceEvalMs = now
                        guidanceArbiter.evaluate(
                            route = route,
                            position = FusedPosition(
                                location = out.location,
                                speedMps = (s.currentSpeedKmh / 3.6).coerceAtLeast(0.0),
                                bearingDegrees = out.bearingDegrees,
                                accuracyMeters = 25.0,
                                confidence = if (out.positionSource == PositionSource.DEAD_RECKONING) 0.5 else 0.2,
                                source = out.positionSource,
                                timestampEpochMs = now,
                            ),
                            nowEpochMs = now,
                        )
                    } else {
                        null
                    }
                    val prevTickerSource = s.positionSource
                    _uiState.update { cur ->
                        if (!cur.isLiveDrivingActive || cur.activeRoute?.id != route.id) {
                            cur
                        } else {
                            cur.copy(
                                positionSource = out.positionSource,
                                demoProgressMeters = out.alongTrackMeters,
                                currentSpeedLimitKmh = newLimit,
                                activeInstruction = drInstruction ?: cur.activeInstruction,
                                cachedManeuverArrow = computeCachedArrow(
                                    route,
                                    out.alongTrackMeters,
                                    cur.isActivelyNavigating,
                                ),
                            )
                        }
                    }
                    if (out.positionSource != prevTickerSource) {
                        notifyGpsSourceTransition(prevTickerSource, out.positionSource)
                    }
                }
            }
        }
    }

    private fun stopSmoothMotionTicker() {
        smoothTickerJob?.cancel()
        smoothTickerJob = null
    }

    private fun triggerAutomaticReroute(fromLocation: GeoPoint) {
        val state = _uiState.value
        val dest = state.destination ?: return
        val wasPlayingDemo = state.isDemoDriving
        val wasLiveNavi = state.isLiveDrivingActive
        simulator.setOffRouteDriftActive(false)

        // Preserve known severe jams on the previous route so intentionally exiting onto a parallel
        // secondary road (e.g. National 13 bypassing A13) does not pull the driver back into the jam!
        val prevRoute = state.activeRoute
        val preservedJamPoints = if (prevRoute != null) {
            state.activeTrafficIncidents
                .filter { it.severity == TrafficSeverity.SEVERE && trafficPolicy.isActionableJam(it, isHighway = true) }
                .flatMap { interiorSamplePoints(it) }
                .filter { pt -> RouteGeometry.distanceMeters(pt, fromLocation) > 250.0 }
                .distinct()
                .take(8)
        } else {
            emptyList()
        }
        val heading = if (state.currentSpeedKmh >= 10) state.vehicleBearingDegrees else null
        val speedMps = (state.currentSpeedKmh / 3.6).coerceAtLeast(0.0)
        val leadMeters = if (heading != null && state.currentSpeedKmh >= 30) {
            (speedMps * 2.5).coerceAtMost(65.0)
        } else {
            0.0
        }
        val rerouteOrigin = if (leadMeters > 0.0 && heading != null) {
            RouteGeometry.forwardProjectMeters(fromLocation, heading, leadMeters)
        } else {
            fromLocation
        }
        if (leadMeters > 0.0) {
            onLogEvent("REROUTE_ORIGIN_LEAD", mapOf("leadM" to leadMeters.toInt(), "speedKmh" to state.currentSpeedKmh))
        }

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
            excludedLocations = preservedJamPoints,
            autoStartDemo = wasPlayingDemo,
            autoStartLiveNavi = wasLiveNavi,
            originHeadingDegrees = heading,
            originOverride = rerouteOrigin,
        )
    }

    private fun observeOfflinePacks() {
        scope.launch {
            offlinePackManager.packs.collect { packs ->
                val origin = _uiState.value.origin
                val hasTiles = hasLocalOfflineMapTiles(packs)
                var switchedToOffline = false
                _uiState.update { state ->
                    val shouldUseOffline = state.isNetworkOffline &&
                        hasTiles &&
                        state.activeStyle.providerId != MapProviderId.OFFLINE_PACK
                    val nextStyle = if (shouldUseOffline) {
                        switchedToOffline = true
                        resolveChain(
                            theme = state.mapTheme,
                            preferredProvider = state.preferredProvider,
                            apiKey = state.mapTilerApiKey,
                            isOffline = true,
                            hasOfflineMapTiles = true,
                        ).first()
                    } else {
                        state.activeStyle
                    }
                    state.copy(
                        offlinePacks = packs,
                        isOriginCoveredOffline = offlinePackManager.isPointCoveredOffline(origin),
                        activeStyle = nextStyle,
                        styleFallbackIndex = if (shouldUseOffline) 0 else state.styleFallbackIndex,
                        statusBanner = if (shouldUseOffline) {
                            "Offline mode — using installed offline map"
                        } else {
                            state.statusBanner
                        },
                    )
                }
                if (switchedToOffline) {
                    val installedIds = packs
                        .filter { it.state is PackDownloadState.Installed }
                        .map { it.pack.id }
                    onLogEvent(
                        "MAP_STYLE_OFFLINE_SWITCH",
                        mapOf("reason" to "PACKS_DISCOVERED", "packs" to installedIds.joinToString(",")),
                    )
                }
            }
        }
        scope.launch {
            routingPackManager.routingPacks.collect { packs ->
                val origin = _uiState.value.origin
                _uiState.update { state ->
                    state.copy(
                        routingPacks = packs,
                        isOriginRoutingCoveredOffline = routingPackManager.isPointCoveredOffline(origin),
                    )
                }
            }
        }
    }

    fun setNetworkOffline(offline: Boolean) {
        val current = _uiState.value
        val hasTiles = hasLocalOfflineMapTiles(current.offlinePacks)
        val chain = resolveChain(
            theme = current.mapTheme,
            preferredProvider = current.preferredProvider,
            apiKey = current.mapTilerApiKey,
            isOffline = offline,
            hasOfflineMapTiles = hasTiles,
        )
        val nextStyle = chain.first()
        val styleChanged = nextStyle.styleUri != current.activeStyle.styleUri ||
            nextStyle.providerId != current.activeStyle.providerId ||
            nextStyle.effectiveTheme != current.activeStyle.effectiveTheme
        if (current.isNetworkOffline == offline && !styleChanged) return

        val switchedToOffline = nextStyle.providerId == MapProviderId.OFFLINE_PACK &&
            current.activeStyle.providerId != MapProviderId.OFFLINE_PACK
        val restoredOnline = !offline &&
            current.activeStyle.providerId == MapProviderId.OFFLINE_PACK &&
            nextStyle.providerId != MapProviderId.OFFLINE_PACK

        _uiState.update { state ->
            state.copy(
                isNetworkOffline = offline,
                activeStyle = if (styleChanged) nextStyle else state.activeStyle,
                styleFallbackIndex = if (styleChanged) 0 else state.styleFallbackIndex,
                statusBanner = when {
                    switchedToOffline -> "Offline mode — using installed offline map"
                    else -> state.statusBanner
                },
            )
        }

        if (switchedToOffline) {
            val installedIds = current.offlinePacks
                .filter { it.state is PackDownloadState.Installed }
                .map { it.pack.id }
            onLogEvent(
                "MAP_STYLE_OFFLINE_SWITCH",
                mapOf("reason" to "NETWORK_OFFLINE", "packs" to installedIds.joinToString(",")),
            )
        } else if (restoredOnline) {
            onLogEvent(
                "MAP_STYLE_ONLINE_RESTORE",
                mapOf("style" to nextStyle.displayName),
            )
        }
    }

    private fun hydrateSession() {
        scope.launch {
            val saved = runCatching { sessionRepository.load() }.getOrNull() ?: return@launch
            val apiKey = saved.mapTilerApiKey?.takeIf { it.isNotBlank() } ?: defaultMapTilerApiKey.trim()
            val ttKey = saved.tomTomApiKey?.takeIf { it.isNotBlank() } ?: defaultTomTomApiKey.trim()
            val chain = resolveChain(
                theme = saved.mapTheme,
                preferredProvider = saved.preferredProvider,
                apiKey = apiKey,
                isOffline = _uiState.value.isNetworkOffline,
                hasOfflineMapTiles = hasLocalOfflineMapTiles(_uiState.value.offlinePacks),
            )
            val route = saved.activeRoute

            val sampled = route?.let { RouteGeometry.sampleAlongRoute(it, saved.demoProgressMeters) }
            val projected = route?.let {
                val lm = landmarksForRoute(it)
                corridorProjector.projectOntoRoute(
                    route = it,
                    landmarks = lm,
                    proximityPreset = saved.corridorProximity,
                    waypoints = waypointPairs(saved.intermediateWaypoints, emptyList()),
                )
            }.orEmpty()
            val nextWpDist = route?.let { r ->
                saved.intermediateWaypoints.firstOrNull()?.let { RouteGeometry.projectOntoRoute(r, it).alongTrackMeters }
            }
            val summary = route?.let { corridorProjector.summarizeJurisdictions(it, landmarksForRoute(it)) }
            _uiState.update { state ->
                state.copy(
                    origin = saved.origin,
                    destination = saved.destination,
                    intermediateWaypoints = saved.intermediateWaypoints,
                    intermediateWaypointLabels = saved.intermediateWaypoints.indices.map { idx -> "Waypoint ${idx + 1}" },
                    nextWaypointRouteDistanceMeters = nextWpDist,
                    activeRoute = route,
                    plannedRouteSlots = listOfNotNull(route),
                    allCorridorItems = projected,
                    corridorScrollOffsetMeters = 0.0,
                    routeJurisdictionSummary = summary,
                    vehiclePosition = sampled?.location ?: saved.origin,
                    vehicleBearingDegrees = sampled?.bearingDegrees ?: 0.0,
                    currentSpeedLimitKmh = if (route != null && route.speedLimits.isNotEmpty()) {
                        route.speedLimitAt(saved.demoProgressMeters)
                    } else {
                        sampled?.activeStep?.speedLimitKmh
                    },
                    demoProgressMeters = saved.demoProgressMeters,
                    demoSpeedMultiplier = saved.demoSpeedMultiplier,
                    isLiveDrivingActive = route != null && saved.isLiveNavigationActive && !saved.isDemoDriving,
                    vehicleProfile = saved.vehicleProfile,
                    carProfile = saved.carProfile
                        ?: if (saved.vehicleProfile.type == VehicleType.CAR) saved.vehicleProfile else VehicleProfile.defaultCar(),
                    camperProfile = saved.camperProfile
                        ?: if (saved.vehicleProfile.type == VehicleType.CAMPER) saved.vehicleProfile else VehicleProfile.defaultCamper(),
                    routeOptimization = saved.routeOptimization,
                    tollHandling = saved.tollHandling,
                    countryTollOverrides = saved.vehicleProfile.countryTollOverrides.ifEmpty { saved.countryTollOverrides },
                    corridorLookaheadMeters = saved.corridorLookaheadMeters,
                    corridorProximity = saved.corridorProximity,
                    voiceGuidanceMode = saved.voiceGuidanceMode,
                    panPoiCategories = saved.panPoiCategories,
                    enabledCorridorTypes = saved.enabledCorridorTypes + CorridorItemType.WAYPOINT,
                    terrainHillshadeEnabled = saved.terrainHillshadeEnabled,
                    autoZoomEnabled = saved.autoZoomEnabled,
                    preferred3dTiltDegrees = saved.preferred3dTiltDegrees.coerceIn(
                        com.veyo.nav.domain.model.NavigationCameraPolicy.MIN_3D_TILT_DEGREES,
                        com.veyo.nav.domain.model.NavigationCameraPolicy.MAX_3D_TILT_DEGREES,
                    ),
                    mapTheme = saved.mapTheme,
                    preferredProvider = saved.preferredProvider,
                    mapTilerApiKey = apiKey,
                    tomTomApiKey = ttKey,
                    savedPlaces = saved.savedPlaces,
                    activeStyle = chain.first(),
                    styleFallbackIndex = 0,
                    isOriginCoveredOffline = offlinePackManager.isPointCoveredOffline(saved.origin),
                    isOriginRoutingCoveredOffline = routingPackManager.isPointCoveredOffline(saved.origin),
                    restoredFromCrash = route != null,
                    statusBanner = if (route != null) "Restored saved route" else null,
                )
            }

            if (route != null) {
                guidanceArbiter.reset()
                offRouteDetector.reset()
                motionSmoother.reset()
                simulator.setSpeedMultiplier(saved.demoSpeedMultiplier)
                simulator.loadRoute(route, saved.demoProgressMeters)
                if (saved.isDemoDriving) {
                    simulator.start()
                } else if (saved.isLiveNavigationActive) {
                    startSmoothMotionTicker()
                }
                fetchElevationAndWeather(route, saved.origin, saved.destination)
                if (ttKey.isNotBlank()) {
                    startLiveTrafficObservation(route)
                }
            } else if (ttKey.isNotBlank()) {
                val c = saved.origin
                onMapViewportIdle(
                    bounds = BoundingBox(
                        southWest = GeoPoint((c.latitude - 0.25).coerceIn(-89.0, 89.0), (c.longitude - 0.35).coerceIn(-179.0, 179.0)),
                        northEast = GeoPoint((c.latitude + 0.25).coerceIn(-89.0, 89.0), (c.longitude + 0.35).coerceIn(-179.0, 179.0)),
                    ),
                    zoom = 12.0,
                )
            }
            refreshPanPois()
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
                isOriginRoutingCoveredOffline = routingPackManager.isPointCoveredOffline(location),
            )
        }
        refreshOriginWeather()
    }

    fun onMapTapped(point: GeoPoint) {
        reverseGeocodeJob?.cancel()
        _uiState.update {
            it.copy(
                pendingMapTap = point,
                pendingMapTapLabel = null,
                pendingMapTapPoi = null,
                pendingMapTapSavedPlace = null,
                selectedCorridorItem = null,
                selectedCorridorOpenedFromOverview = false,
                selectedMapIncident = null,
            )
        }
        val geocoder = reverseGeocode ?: return
        if (_uiState.value.tomTomApiKey.isBlank()) return
        reverseGeocodeJob = scope.launch {
            val label = runCatching { geocoder(point) }.getOrNull()
            if (label != null && _uiState.value.pendingMapTap == point) {
                _uiState.update { it.copy(pendingMapTapLabel = label) }
            }
        }
    }

    fun dismissMapTapMenu() {
        reverseGeocodeJob?.cancel()
        _uiState.update {
            it.copy(
                pendingMapTap = null,
                pendingMapTapLabel = null,
                pendingMapTapPoi = null,
                pendingMapTapSavedPlace = null,
            )
        }
    }

    fun savePlace(name: String, location: GeoPoint, address: String? = null) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        val created = SavedPlace(
            id = "saved-${System.currentTimeMillis()}",
            name = trimmed,
            location = location,
            address = address?.takeIf { it.isNotBlank() },
            createdAtEpochMs = System.currentTimeMillis(),
        )
        _uiState.update { cur ->
            val matchesTap = cur.pendingMapTap == location
            cur.copy(
                savedPlaces = cur.savedPlaces + created,
                pendingMapTapSavedPlace = if (matchesTap) created else cur.pendingMapTapSavedPlace,
                pendingMapTapLabel = if (matchesTap) created.name else cur.pendingMapTapLabel,
                statusBanner = "Saved \"$trimmed\"",
            )
        }
        persistCurrentState()
    }

    fun renameSavedPlace(id: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        _uiState.update { cur ->
            val updatedList = cur.savedPlaces.map {
                if (it.id == id) it.copy(name = trimmed) else it
            }
            val updatedTap = cur.pendingMapTapSavedPlace?.let {
                if (it.id == id) it.copy(name = trimmed) else it
            }
            cur.copy(
                savedPlaces = updatedList,
                pendingMapTapSavedPlace = updatedTap,
                pendingMapTapLabel = if (cur.pendingMapTapSavedPlace?.id == id) trimmed else cur.pendingMapTapLabel,
                statusBanner = "Renamed to \"$trimmed\"",
            )
        }
        persistCurrentState()
    }

    fun deleteSavedPlace(id: String) {
        _uiState.update { cur ->
            val isSelected = cur.pendingMapTapSavedPlace?.id == id
            cur.copy(
                savedPlaces = cur.savedPlaces.filterNot { it.id == id },
                pendingMapTapSavedPlace = if (isSelected) null else cur.pendingMapTapSavedPlace,
                statusBanner = "Removed saved place",
            )
        }
        persistCurrentState()
    }

    fun onSavedPlaceClicked(place: SavedPlace, centerCamera: Boolean = false) {
        reverseGeocodeJob?.cancel()
        _uiState.update {
            it.copy(
                activePanel = NavPanel.NONE,
                pendingMapTap = place.location,
                pendingMapTapLabel = place.name,
                pendingMapTapPoi = null,
                pendingMapTapSavedPlace = place,
                selectedCorridorItem = null,
                selectedMapIncident = null,
                previewedSearchPoi = null,
                isCameraFollowing = if (centerCamera) false else it.isCameraFollowing,
                cameraMode = if (centerCamera) CameraMode.TWO_D else it.cameraMode,
                cameraFocusPoint = if (centerCamera) place.location else it.cameraFocusPoint,
                cameraFocusBounds = if (centerCamera) emptyList() else it.cameraFocusBounds,
                cameraFocusRequestId = if (centerCamera) it.cameraFocusRequestId + 1L else it.cameraFocusRequestId,
                statusBanner = null,
            )
        }
    }

    fun routeToPendingTap() {
        val state = _uiState.value
        val point = state.pendingMapTap ?: return
        val label = state.pendingMapTapLabel
        autoAvoidedClosureIds.clear()
        autoClosureRerouteAttempts = 0
        autoAvoidedCrossingKeys.clear()
        autoCrossingRerouteAttempts = 0
        crossingDepartureByRouteItem.clear()
        autoEvaluatedTrafficJamIds.clear()
        trafficDetourEvalJob?.cancel()
        _uiState.update {
            it.copy(
                pendingMapTap = null,
                pendingMapTapLabel = null,
                pendingMapTapPoi = null,
                pendingMapTapSavedPlace = null,
                previewedSearchPoi = null,
                avoidedRouteSections = emptyList(),
            )
        }
        calculateRouteTo(
            destination = point,
            intermediateWaypoints = emptyList(),
            label = label,
        )
    }

    fun setPendingTapAsStart() {
        val point = _uiState.value.pendingMapTap ?: return
        val label = _uiState.value.pendingMapTapLabel?.takeIf { it.isNotBlank() } ?: "Custom Start"
        simulator.stop()
        _uiState.update { state ->
            state.copy(
                origin = point,
                originLabel = label,
                isCustomStartOrigin = true,
                vehiclePosition = point,
                pendingMapTap = null,
                pendingMapTapLabel = null,
                pendingMapTapPoi = null,
                pendingMapTapSavedPlace = null,
                isOriginCoveredOffline = offlinePackManager.isPointCoveredOffline(point),
                isOriginRoutingCoveredOffline = routingPackManager.isPointCoveredOffline(point),
                statusBanner = "Start set to $label — tap destination on map",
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

    /**
     * Applies a finalized multi-stop draft from the Google-Maps-style Stop Planner in ONE
     * clean route calculation (zero server calls while dragging/reordering).
     */
    fun applyPlannedStops(stops: List<RouteStopDraft>) {
        val state = _uiState.value
        val gpsPoint = state.lastKnownGnssLocation ?: state.vehiclePosition
        val resolved = stops.mapNotNull { stop ->
            val loc = if (stop.isCurrentLocation) gpsPoint else stop.location
            loc?.let { stop.copy(location = it) }
        }
        if (resolved.size < 2) {
            showTransientBanner("Add at least a Start and Destination", durationMs = 3_000L)
            return
        }
        val startStop = resolved.first()
        val endStop = resolved.last()
        val middleStops = resolved.subList(1, resolved.lastIndex)

        val startPoint = startStop.location!!
        val customStart = !startStop.isCurrentLocation
        val startLabel = if (customStart) startStop.label else null
        val middlePoints = middleStops.map { it.location!! }
        val middleLabels = middleStops.map { it.label }

        simulator.stop()
        _uiState.update { cur ->
            cur.copy(
                origin = startPoint,
                originLabel = startLabel,
                isCustomStartOrigin = customStart,
                vehiclePosition = startPoint,
                intermediateWaypoints = middlePoints,
                intermediateWaypointLabels = middleLabels,
                pendingCustomStartLiveNavConfirm = false,
                activePanel = NavPanel.NONE,
                isOriginCoveredOffline = offlinePackManager.isPointCoveredOffline(startPoint),
                isOriginRoutingCoveredOffline = routingPackManager.isPointCoveredOffline(startPoint),
            )
        }
        calculateRouteTo(
            destination = endStop.location!!,
            intermediateWaypoints = middlePoints,
            label = endStop.label,
        )
    }

    fun searchPoisForStopPicker(query: String) {
        val trimmed = query.trim()
        stopPickerSearchJob?.cancel()
        if (trimmed.length < 2) {
            _uiState.update { it.copy(stopPickerSearchResults = emptyList(), isSearchingStopPicker = false) }
            return
        }
        val center = _uiState.value.lastKnownGnssLocation ?: _uiState.value.vehiclePosition
        stopPickerSearchJob = scope.launch {
            _uiState.update { it.copy(isSearchingStopPicker = true) }
            delay(250L)
            val bounds = BoundingBox(
                southWest = GeoPoint(
                    (center.latitude - 2.2).coerceAtLeast(-85.0),
                    (center.longitude - 3.0).coerceAtLeast(-180.0),
                ),
                northEast = GeoPoint(
                    (center.latitude + 2.2).coerceAtMost(85.0),
                    (center.longitude + 3.0).coerceAtMost(180.0),
                ),
            )
            val results = runCatching {
                poiRepository.search(trimmed, bounds, emptySet()).take(15)
            }.getOrElse { emptyList() }
            _uiState.update { it.copy(stopPickerSearchResults = results, isSearchingStopPicker = false) }
        }
    }

    fun clearStopPickerSearch() {
        stopPickerSearchJob?.cancel()
        _uiState.update { it.copy(stopPickerSearchResults = emptyList(), isSearchingStopPicker = false) }
    }

    fun addPendingTapAsWaypoint() {
        val state = _uiState.value
        val tapped = state.pendingMapTap ?: return
        val dest = state.destination ?: return routeToPendingTap()
        val updatedStops = state.intermediateWaypoints + tapped
        val newLabel = state.pendingMapTapLabel?.takeIf { it.isNotBlank() } ?: "Waypoint ${updatedStops.size}"
        val updatedLabels = state.intermediateWaypointLabels + newLabel
        _uiState.update {
            it.copy(
                pendingMapTap = null,
                pendingMapTapLabel = null,
                pendingMapTapPoi = null,
                pendingMapTapSavedPlace = null,
                intermediateWaypointLabels = updatedLabels,
            )
        }
        calculateRouteTo(
            destination = dest,
            intermediateWaypoints = updatedStops,
            label = state.destinationLabel,
        )
    }

    fun extendRouteToPendingTap() {
        val state = _uiState.value
        val tapped = state.pendingMapTap ?: return
        val tappedLabel = state.pendingMapTapLabel
        val prevDest = state.destination ?: return routeToPendingTap()
        val updatedStops = state.intermediateWaypoints + prevDest
        val prevLabel = state.destinationLabel?.takeIf { it.isNotBlank() } ?: "Stop ${updatedStops.size}"
        val updatedLabels = state.intermediateWaypointLabels + prevLabel
        _uiState.update {
            it.copy(
                pendingMapTap = null,
                pendingMapTapLabel = null,
                pendingMapTapPoi = null,
                pendingMapTapSavedPlace = null,
                intermediateWaypointLabels = updatedLabels,
            )
        }
        calculateRouteTo(
            destination = tapped,
            intermediateWaypoints = updatedStops,
            label = tappedLabel,
        )
    }

    /**
     * Clicking a search result closes Search, drops a bold target pin on the map, re-centers on it,
     * AND immediately opens the compact bottom action menu (Route here / Add stop / Set as start)
     * so the user sees the exact pin AND can route in one tap.
     */
    fun onPoiSelected(poi: Poi) {
        scope.launch {
            val profile = _uiState.value.vehicleProfile
            val accessPoint = runCatching { poiRepository.resolveAccessPoint(poi, profile) }.getOrNull()
            val target = accessPoint?.location ?: poi.centroid
            val apNote = accessPoint?.label?.let { " ($it)" }.orEmpty()
            _uiState.update {
                it.copy(
                    activePanel = NavPanel.NONE,
                    previewedSearchPoi = poi,
                    pendingMapTap = target,
                    pendingMapTapLabel = "${poi.name}$apNote",
                    pendingMapTapPoi = poi,
                    pendingMapTapSavedPlace = null,
                    selectedCorridorItem = null,
                    selectedMapIncident = null,
                    isCameraFollowing = false,
                    cameraMode = CameraMode.TWO_D,
                    cameraFocusPoint = target,
                    cameraFocusBounds = emptyList(),
                    cameraFocusRequestId = it.cameraFocusRequestId + 1L,
                    statusBanner = null,
                )
            }
        }
    }

    /**
     * Triggered when the user taps the previewed search result pin on the map:
     * opens the standard Map Tap Action Menu (Route here, Set as start, Add stop, End here).
     */
    fun onPreviewedSearchPoiTapped() {
        val poi = _uiState.value.previewedSearchPoi ?: return
        scope.launch {
            val profile = _uiState.value.vehicleProfile
            val accessPoint = runCatching { poiRepository.resolveAccessPoint(poi, profile) }.getOrNull()
            val arrival = accessPoint?.location ?: poi.centroid
            val apNote = accessPoint?.label?.let { " ($it)" }.orEmpty()
            _uiState.update {
                it.copy(
                    pendingMapTap = arrival,
                    pendingMapTapLabel = "${poi.name}$apNote",
                    pendingMapTapPoi = poi,
                    selectedCorridorItem = null,
                    selectedMapIncident = null,
                    statusBanner = null,
                )
            }
        }
    }

    fun closeActivePanel() {
        _uiState.update { it.copy(activePanel = NavPanel.NONE) }
    }

    /**
     * Injects a realistic severe traffic jam ahead on the active route, displays it visually
     * on MapLibre + TomTom Route Bar, computes a real Valhalla `exclude_locations` detour,
     * and starts a Google-Maps-style 5-second auto-accept countdown!
     */
    private fun currentVehiclePose(): Pair<GeoPoint, Double> {
        val state = _uiState.value
        return if (state.isActivelyNavigating) {
            val frame = _motionFrame.value
            frame.position to frame.bearingDegrees
        } else {
            state.vehiclePosition to state.vehicleBearingDegrees
        }
    }

    private fun currentRouteProgressMeters(): Double {
        val state = _uiState.value
        return when {
            state.isDemoDriving -> simulator.playbackState.value?.distanceMeters ?: _motionFrame.value.alongTrackMeters
            state.isLiveDrivingActive -> _motionFrame.value.alongTrackMeters.coerceAtLeast(state.demoProgressMeters)
            else -> state.demoProgressMeters
        }
    }

    private data class SimulatedAheadStretch(
        val startMeters: Double,
        val lengthMeters: Double,
        val leadMeters: Double,
        val geometry: List<GeoPoint>,
        val excludePoints: List<GeoPoint>,
    )

    private fun simulatedAheadStretch(
        route: Route,
        liveProgress: Double,
        desiredLeadMeters: Double = SIMULATED_EVENT_LEAD_METERS,
        desiredLengthMeters: Double = 2_000.0,
    ): SimulatedAheadStretch {
        val totalLen = RouteGeometry.polylineLengthMeters(route.geometry).coerceAtLeast(300.0)
        val remaining = (totalLen - liveProgress).coerceAtLeast(0.0)
        val lead = minOf(desiredLeadMeters, (remaining * 0.45).coerceAtLeast(500.0))
        val start = (liveProgress + lead).coerceAtMost((totalLen - 400.0).coerceAtLeast(liveProgress + 100.0))
            .coerceAtMost(totalLen - 50.0)
            .coerceAtLeast(0.0)
        val maxAvailLen = (totalLen - start - 100.0).coerceAtLeast(200.0)
        val len = desiredLengthMeters.coerceAtMost(maxAvailLen)
        val sampleCount = 7
        val geom = (0..sampleCount).map { i ->
            val d = (start + len * (i.toDouble() / sampleCount)).coerceAtMost(totalLen)
            RouteGeometry.sampleAlongRoute(route, d).location
        }
        val excludes = listOf(0.20, 0.50, 0.80).map { frac ->
            val d = (start + len * frac).coerceAtMost(totalLen)
            RouteGeometry.sampleAlongRoute(route, d).location
        }.distinct()
        return SimulatedAheadStretch(
            startMeters = start,
            lengthMeters = len,
            leadMeters = (start - liveProgress).coerceAtLeast(0.0),
            geometry = geom,
            excludePoints = excludes,
        )
    }

    private fun formatSimDistanceLabel(meters: Double): String =
        if (meters >= 1_000.0) "${"%.1f".format(java.util.Locale.US, meters / 1_000.0)} km"
        else "${meters.toInt()} m"

    fun simulateTrafficAhead() {
        val state = _uiState.value
        val route = state.activeRoute ?: return
        val dest = state.destination ?: return
        val (livePos, liveBearing) = currentVehiclePose()
        val liveProgress = currentRouteProgressMeters()
        val stretch = simulatedAheadStretch(
            route = route,
            liveProgress = liveProgress,
            desiredLeadMeters = SIMULATED_EVENT_LEAD_METERS,
            desiredLengthMeters = 2_000.0,
        )
        val aheadLabel = formatSimDistanceLabel(stretch.leadMeters)
        val jamPoint = stretch.excludePoints[stretch.excludePoints.size / 2]

        val incident = TrafficIncident(
            id = "traffic-sim-${System.currentTimeMillis()}",
            location = jamPoint,
            geometry = stretch.geometry,
            routeDistanceMeters = stretch.startMeters,
            lengthMeters = stretch.lengthMeters,
            delaySeconds = 840L, // +14 min severe congestion
            severity = TrafficSeverity.SEVERE,
            description = "Heavy traffic jam $aheadLabel ahead (+14 min)",
        )
        onLogEvent("TRAFFIC_DETECTED", mapOf("delaySec" to incident.delaySeconds, "atM" to stretch.startMeters.toInt()))

        val updatedIncidents = listOf(incident)
        rebuildCorridorForCurrentState(incidents = updatedIncidents)
        showTransientBanner("Simulating heavy traffic $aheadLabel ahead — checking detour…", durationMs = 3_000L)

        scope.launch {
            val waypoints = buildList {
                add(Waypoint(livePos, "Current"))
                state.intermediateWaypoints.forEachIndexed { i, pt ->
                    add(Waypoint(pt, state.intermediateWaypointLabels.getOrNull(i) ?: "Stop ${i + 1}"))
                }
                add(Waypoint(dest, state.destinationLabel ?: "Destination"))
            }
            val detourResult = runCatching {
                routingEngine.calculateRoutes(
                    RouteRequest(
                        vehicleProfile = state.vehicleProfile,
                        waypoints = waypoints,
                        jurisdictionPolicy = EuropeanJurisdictions.policyFor(
                            defaultHandling = state.tollHandling,
                            countryOverrides = state.countryTollOverrides,
                        ),
                        excludedLocations = stretch.excludePoints,
                        maxAlternatives = 1,
                        optimization = state.routeOptimization,
                        originHeadingDegrees = liveBearing,
                    ),
                )
            }.getOrNull() ?: return@launch

            val proposal = DetourProposal(
                incident = incident,
                detourRoute = detourResult.primary,
                timeSavedSeconds = 660L, // ~11 min saved
                remainingCountdownSeconds = 30,
            )
            startDetourCountdown(proposal)
        }
    }

    /**
     * Blocks the road ~10 km ahead (scaled on short routes) using Valhalla `exclude_locations`
     * and offers a visual detour proposal from the car's live position.
     */
    fun blockRoadAhead() {
        val state = _uiState.value
        val route = state.activeRoute ?: return
        val dest = state.destination ?: return
        val (livePos, liveBearing) = currentVehiclePose()
        val liveProgress = currentRouteProgressMeters()
        val stretch = simulatedAheadStretch(
            route = route,
            liveProgress = liveProgress,
            desiredLeadMeters = SIMULATED_EVENT_LEAD_METERS,
            desiredLengthMeters = 1_500.0,
        )
        val aheadLabel = formatSimDistanceLabel(stretch.leadMeters)
        val blockPoint = stretch.excludePoints[stretch.excludePoints.size / 2]

        val closure = TrafficIncident(
            id = "closure-${System.currentTimeMillis()}",
            location = blockPoint,
            geometry = stretch.geometry,
            routeDistanceMeters = stretch.startMeters,
            lengthMeters = stretch.lengthMeters,
            delaySeconds = 1_200L,
            severity = TrafficSeverity.CLOSED,
            description = "Road blocked $aheadLabel ahead",
            categoryLabel = "Road Closed",
        )
        rebuildCorridorForCurrentState(incidents = listOf(closure))
        showTransientBanner("Blocking road $aheadLabel ahead — finding detour…", durationMs = 3_000L)

        scope.launch {
            val waypoints = buildList {
                add(Waypoint(livePos, "Current"))
                state.intermediateWaypoints.forEachIndexed { i, pt ->
                    add(Waypoint(pt, state.intermediateWaypointLabels.getOrNull(i) ?: "Stop ${i + 1}"))
                }
                add(Waypoint(dest, state.destinationLabel ?: "Destination"))
            }
            val detourResult = runCatching {
                routingEngine.calculateRoutes(
                    RouteRequest(
                        vehicleProfile = state.vehicleProfile,
                        waypoints = waypoints,
                        jurisdictionPolicy = EuropeanJurisdictions.policyFor(
                            defaultHandling = state.tollHandling,
                            countryOverrides = state.countryTollOverrides,
                        ),
                        excludedLocations = stretch.excludePoints,
                        maxAlternatives = 1,
                        optimization = state.routeOptimization,
                        originHeadingDegrees = liveBearing,
                    ),
                )
            }.getOrNull()
            if (detourResult == null) {
                showTransientBanner("Road blocked $aheadLabel ahead — no detour found", durationMs = 3_500L)
                return@launch
            }
            val proposal = DetourProposal(
                incident = closure,
                detourRoute = detourResult.primary,
                timeSavedSeconds = 900L,
                remainingCountdownSeconds = 30,
            )
            startDetourCountdown(proposal)
        }
    }

    private fun startDetourCountdown(proposal: DetourProposal) {
        detourCountdownJob?.cancel()
        // Frame BOTH the affected forward section of the active route and the proposed detour
        // starting from the car's ACTUAL live position through the divergent bypass until rejoin!
        val currentState = _uiState.value
        val (livePos, _) = currentVehiclePose()
        val liveProgress = currentRouteProgressMeters()
        val activeRoute = currentState.activeRoute
        val detourRoute = proposal.detourRoute
        val focusPoints = buildList {
            add(livePos)
            add(proposal.incident.location)

            val detourGeom = detourRoute.geometry
            if (detourGeom.size >= 2 && activeRoute != null && activeRoute.geometry.size >= 2) {
                val incidentAheadM = ((proposal.incident.routeDistanceMeters ?: (liveProgress + 5_000.0)) - liveProgress)
                    .coerceAtLeast(500.0)
                val bypass = RouteGeometry.analyzeDetourBypass(
                    activeRoute = activeRoute,
                    detourRoute = detourRoute,
                    activeProgressMeters = liveProgress,
                    incidentAheadMeters = incidentAheadM,
                    incidentLengthMeters = proposal.incident.lengthMeters,
                )
                val detourSpanM = (bypass.detourRejoinDistanceMeters + 1_200.0)
                    .coerceIn(2_500.0, detourRoute.totalDistanceMeters)
                val origSpanM = ((bypass.originalRejoinDistanceMeters - liveProgress) + 1_200.0)
                    .coerceIn(2_500.0, (activeRoute.totalDistanceMeters - liveProgress).coerceAtLeast(2_500.0))
                val detourSlice = RouteGeometry.slicePolyline(detourRoute, 0.0, detourSpanM)
                val origSlice = RouteGeometry.slicePolyline(activeRoute, liveProgress, origSpanM)
                fun addSampled(pts: List<GeoPoint>) {
                    if (pts.isEmpty()) return
                    val s = (pts.size / 30).coerceAtLeast(1)
                    var k = 0
                    while (k < pts.size) {
                        add(pts[k])
                        k += s
                    }
                    if (last() != pts.last()) add(pts.last())
                }
                addSampled(detourSlice)
                addSampled(origSlice)
            } else {
                addAll(detourGeom.take(40))
            }
        }
        _uiState.update {
            it.copy(
                detourProposal = proposal,
                isCameraFollowing = false,
                cameraFocusPoint = proposal.incident.location,
                cameraFocusBounds = focusPoints,
                cameraFocusRequestId = it.cameraFocusRequestId + 1L,
            )
        }
        detourCountdownJob = scope.launch {
            var remaining = proposal.remainingCountdownSeconds
            while (remaining > 0) {
                delay(1_000L)
                remaining -= 1
                val cur = _uiState.value.detourProposal ?: return@launch
                _uiState.update { it.copy(detourProposal = cur.copy(remainingCountdownSeconds = remaining)) }
            }
            acceptDetourProposal()
        }
    }

    fun acceptDetourProposal() {
        detourCountdownJob?.cancel()
        val state = _uiState.value
        val proposal = state.detourProposal ?: return
        val detour = proposal.detourRoute
        val wasPlaying = state.isDemoDriving

        val projected = corridorProjector.projectOntoRoute(
            route = detour,
            landmarks = landmarksForRoute(detour),
            proximityPreset = state.corridorProximity,
            waypoints = waypointPairs(state.intermediateWaypoints, state.intermediateWaypointLabels),
        )
        val summary = corridorProjector.summarizeJurisdictions(detour, landmarksForRoute(detour))

        guidanceArbiter.reset()
        offRouteDetector.reset()
        simulator.stop()
        simulator.loadRoute(detour, 0.0)
        if (wasPlaying) simulator.start()

        val voiceAlert = TurnInstruction(
            id = "detour-${System.currentTimeMillis()}",
            distanceToManeuverMeters = 0.0,
            maneuver = ManeuverType.MERGE,
            text = "Rerouting around traffic ahead, saving ${(proposal.timeSavedSeconds / 60L).coerceAtLeast(1L)} minutes",
            priority = GuidancePriority.HIGH,
            shouldSpeak = true,
        )
        if (state.voiceGuidanceMode.shouldSpeak(voiceAlert.priority)) {
            onSpeakInstruction(voiceAlert)
        }
        onLogEvent("DETOUR_ACCEPTED", mapOf("savedSec" to proposal.timeSavedSeconds))
        if (!wasPlaying && state.isLiveDrivingActive) {
            val detourLog = logbookTracker.onDetourAccepted(
                timeSavedSeconds = proposal.timeSavedSeconds,
                location = state.vehiclePosition,
                vehicleType = state.vehicleProfile.type,
                nowEpochMs = clockMs(),
            )
            applyLogbookResult(detourLog, forcePersist = true)
        }

        val (livePos, _) = currentVehiclePose()
        _uiState.update {
            it.copy(
                origin = livePos,
                vehiclePosition = livePos,
                activeRoute = detour,
                alternativeRoutes = emptyList(),
                plannedRouteSlots = listOf(detour),
                detourProposal = null,
                cameraFocusBounds = emptyList(),
                isCameraFollowing = it.isActivelyNavigating,
                cameraCenterRequestId = if (it.isActivelyNavigating) it.cameraCenterRequestId + 1L else it.cameraCenterRequestId,
                activeTrafficIncidents = emptyList(),
                allCorridorItems = projected,
                corridorScrollOffsetMeters = 0.0,
                routeJurisdictionSummary = summary,
                demoProgressMeters = 0.0,
                statusBanner = "Detour active — saved ~${(proposal.timeSavedSeconds / 60L).coerceAtLeast(1L)} min",
            )
        }
        persistCurrentState()
    }

    fun dismissDetourProposal() {
        detourCountdownJob?.cancel()
        _uiState.update {
            it.copy(
                detourProposal = null,
                cameraFocusBounds = emptyList(),
                isCameraFollowing = it.isActivelyNavigating,
                cameraCenterRequestId = if (it.isActivelyNavigating) it.cameraCenterRequestId + 1L else it.cameraCenterRequestId,
                statusBanner = "Staying on current route",
            )
        }
    }

    private fun calculateRouteTo(
        destination: GeoPoint,
        intermediateWaypoints: List<GeoPoint>,
        label: String?,
        excludedLocations: List<GeoPoint> = emptyList(),
        autoStartDemo: Boolean = false,
        autoStartLiveNavi: Boolean = false,
        postRouteStatusBanner: String? = null,
        rollbackAvoidedOnError: List<AvoidedRouteSection>? = null,
        originHeadingDegrees: Double? = null,
        originOverride: GeoPoint? = null,
    ) {
        routingJob?.cancel()
        detourCountdownJob?.cancel()
        trafficDetourEvalJob?.cancel()
        if (lastRequestedDestination != null && lastRequestedDestination != destination) {
            autoAvoidedClosureIds.clear()
            autoClosureRerouteAttempts = 0
            autoAvoidedCrossingKeys.clear()
            autoCrossingRerouteAttempts = 0
            autoEvaluatedTrafficJamIds.clear()
        }
        lastRequestedDestination = destination
        lastRequestedIntermediateWaypoints = intermediateWaypoints
        lastRequestedLabel = label
        routingJob = scope.launch {
            val state = _uiState.value
            val start = originOverride ?: state.origin
            simulator.stop()
            _uiState.update {
                it.copy(
                    isRouting = true,
                    hasPendingRouteSettings = false,
                    offlineRoutingMissingPackHint = null,
                    detourProposal = null,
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

            val avoidCarTrains = state.avoidedRouteSections.any { it.type == CorridorItemType.CAR_TRAIN }
            val avoidFerries = state.avoidedRouteSections.any { it.type == CorridorItemType.FERRY }
            val baseAllowFerries = state.vehicleProfile.ferryPreference != FerryPreference.AVOID
            val combinedExclusions = (
                state.avoidedRouteSections
                    .filter { it.type != CorridorItemType.CAR_TRAIN }
                    .flatMap { it.excludePoints } + excludedLocations
                ).distinct()

            val result = try {
                routingEngine.calculateRoutes(
                    RouteRequest(
                        vehicleProfile = state.vehicleProfile,
                        waypoints = allWaypoints,
                        jurisdictionPolicy = EuropeanJurisdictions.policyFor(
                            defaultHandling = state.tollHandling,
                            countryOverrides = state.countryTollOverrides,
                        ),
                        allowFerries = baseAllowFerries && !avoidFerries,
                        allowRailFerries = baseAllowFerries && !avoidCarTrains,
                        excludedLocations = combinedExclusions,
                        optimization = state.routeOptimization,
                        originHeadingDegrees = originHeadingDegrees,
                    ),
                )
            } catch (err: OnlineRoutingServerException) {
                onLogEvent(
                    "ROUTE_CALC_FAILED",
                    mapOf("reason" to "ONLINE_TIMEOUT", "detail" to (err.cause?.message ?: err.message ?: "")),
                )
                _uiState.update {
                    it.copy(
                        isRouting = false,
                        offlineRoutingMissingPackHint = null,
                        avoidedRouteSections = rollbackAvoidedOnError ?: it.avoidedRouteSections,
                        statusBanner = if (rollbackAvoidedOnError != null) {
                            "Closure / crossing avoided — no open detour found"
                        } else {
                            err.message?.takeIf { it.isNotBlank() }
                                ?: "Routing server timed out — tap Retry or try again"
                        },
                    )
                }
                return@launch
            } catch (err: OfflineRoutingUnavailableException) {
                val hint = err.missingRegionHint ?: "this region"
                onLogEvent(
                    "ROUTE_CALC_FAILED",
                    mapOf("reason" to "OFFLINE_NO_PACK", "hint" to hint),
                )
                _uiState.update {
                    it.copy(
                        isRouting = false,
                        offlineRoutingMissingPackHint = hint,
                        avoidedRouteSections = rollbackAvoidedOnError ?: it.avoidedRouteSections,
                        statusBanner = null,
                    )
                }
                return@launch
            } catch (err: Throwable) {
                onLogEvent(
                    "ROUTE_CALC_FAILED",
                    mapOf("reason" to (err.message ?: err::class.java.simpleName)),
                )
                _uiState.update {
                    it.copy(
                        isRouting = false,
                        avoidedRouteSections = rollbackAvoidedOnError ?: it.avoidedRouteSections,
                        statusBanner = if (rollbackAvoidedOnError != null) {
                            "Closure / crossing avoided — no open detour found"
                        } else {
                            "Route calculation failed"
                        },
                    )
                }
                return@launch
            }

            val route = result.primary
            val resolvedWpLabels = if (intermediateWaypoints.isEmpty()) {
                emptyList()
            } else {
                intermediateWaypoints.indices.map { idx ->
                    state.intermediateWaypointLabels.getOrNull(idx)?.takeIf { it.isNotBlank() }
                        ?: "Waypoint ${idx + 1}"
                }
            }
            val nextWpDist = intermediateWaypoints.firstOrNull()?.let {
                RouteGeometry.projectOntoRoute(route, it).alongTrackMeters
            }
            val (projected, summary) = kotlinx.coroutines.withContext(Dispatchers.Default) {
                val lm = landmarksForRoute(route)
                val p = corridorProjector.projectOntoRoute(
                    route = route,
                    landmarks = lm,
                    trafficIncidents = state.activeTrafficIncidents,
                    proximityPreset = state.corridorProximity,
                    waypoints = waypointPairs(intermediateWaypoints, resolvedWpLabels),
                )
                val s = corridorProjector.summarizeJurisdictions(route, lm)
                Pair(p, s)
            }
            guidanceArbiter.reset()
            offRouteDetector.reset()
            waypointTracker.reset()
            stopSmoothMotionTicker()
            motionSmoother.reset()
            simulator.setSpeedMultiplier(state.demoSpeedMultiplier)
            simulator.loadRoute(route, 0.0)
            lastPersistedProgressMeters = 0.0
            val engineTag = when (result.source) {
                RoutingEngineSource.OFFLINE_VALHALLA -> "VALHALLA_OFFLINE"
                RoutingEngineSource.ONLINE_VALHALLA -> "VALHALLA_ONLINE"
                RoutingEngineSource.STUB_FALLBACK -> "OFFLINE_STUB_FALLBACK"
            }
            onLogEvent(
                "ROUTE_CALC",
                mapOf(
                    "routeId" to route.id,
                    "engine" to engineTag,
                    "distM" to route.totalDistanceMeters.toInt(),
                    "alternatives" to result.alternatives.size,
                    "dynBorders" to route.dynamicCorridorItems.count { it.type == CorridorItemType.BORDER },
                    "dynTunnels" to route.dynamicCorridorItems.count { it.type == CorridorItemType.TUNNEL },
                    "dynTolls" to route.dynamicCorridorItems.count { it.type == CorridorItemType.TOLL },
                    "dynFerries" to route.dynamicCorridorItems.count { it.type == CorridorItemType.FERRY },
                    "dynCarTrains" to route.dynamicCorridorItems.count { it.type == CorridorItemType.CAR_TRAIN },
                    "dynSpeedLimits" to route.speedLimits.size,
                    "corridorTotal" to projected.size,
                ),
            )

            val fallbackNotice = if (result.source == RoutingEngineSource.OFFLINE_VALHALLA) {
                null // Dedicated amber warning banner shown instead of generic pill
            } else if (postRouteStatusBanner != null) {
                postRouteStatusBanner
            } else if (autoStartDemo) {
                "Rerouted — resuming navigation"
            } else {
                null
            }

            val isNavigatingNow = autoStartDemo || autoStartLiveNavi
            val overviewBounds = buildList {
                fun addSampled(pts: List<GeoPoint>) {
                    if (pts.isEmpty()) return
                    val step = (pts.size / 60).coerceAtLeast(1)
                    var i = 0
                    while (i < pts.size) {
                        add(pts[i])
                        i += step
                    }
                    if (last() != pts.last()) add(pts.last())
                }
                addSampled(route.geometry)
                result.alternatives.forEach { addSampled(it.geometry) }
            }
            val overviewMidpoint = RouteGeometry.sampleAlongRoute(
                route,
                route.totalDistanceMeters * 0.5,
            ).location

            _uiState.update {
                it.copy(
                    destination = destination,
                    destinationLabel = label,
                    intermediateWaypoints = intermediateWaypoints,
                    intermediateWaypointLabels = resolvedWpLabels,
                    nextWaypointRouteDistanceMeters = nextWpDist,
                    activeRoute = route,
                    alternativeRoutes = result.alternatives,
                    plannedRouteSlots = listOf(route) + result.alternatives,
                    routingEngineSource = result.source,
                    offlineRoutingMissingPackHint = null,
                    allCorridorItems = projected,
                    corridorScrollOffsetMeters = 0.0,
                    routeJurisdictionSummary = summary,
                    elevationProfile = null,
                    isRouting = false,
                    vehiclePosition = start,
                    positionSource = PositionSource.GNSS,
                    positionConfidence = 1.0,
                    isTunnelDropoutSimulated = false,
                    isOffRouteDriftSimulated = false,
                    demoProgressMeters = 0.0,
                    isDemoDriving = autoStartDemo,
                    isLiveDrivingActive = autoStartLiveNavi && !autoStartDemo,
                    activeInstruction = null,
                    currentSpeedKmh = 0,
                    currentSpeedLimitKmh = route.speedLimitAt(0.0),
                    statusBanner = fallbackNotice,
                    activePanel = if (isNavigatingNow) NavPanel.NONE else NavPanel.ROUTE,
                    isCameraFollowing = isNavigatingNow,
                    cameraFocusPoint = if (isNavigatingNow) it.cameraFocusPoint else overviewMidpoint,
                    cameraFocusBounds = if (isNavigatingNow) emptyList() else overviewBounds,
                    cameraFocusRequestId = if (isNavigatingNow) it.cameraFocusRequestId else it.cameraFocusRequestId + 1L,
                )
            }
            if (autoStartDemo) {
                simulator.start()
            } else if (autoStartLiveNavi) {
                startSmoothMotionTicker()
            }
            persistCurrentState()
            fetchElevationAndWeather(route, start, destination)
            enrichCrossingDepartures(route, projected)
            startLiveTrafficObservation(route)
            refreshPanPois()
        }
    }

    fun onMapPoiClicked(poi: Poi) {
        reverseGeocodeJob?.cancel()
        scope.launch {
            val profile = _uiState.value.vehicleProfile
            val accessPoint = runCatching { poiRepository.resolveAccessPoint(poi, profile) }.getOrNull()
            val target = accessPoint?.location ?: poi.centroid
            _uiState.update {
                it.copy(
                    pendingMapTap = target,
                    pendingMapTapLabel = poi.name,
                    pendingMapTapPoi = poi,
                    pendingMapTapSavedPlace = null,
                    selectedCorridorItem = null,
                    selectedMapIncident = null,
                    previewedSearchPoi = null,
                    statusBanner = null,
                )
            }
        }
    }

    fun onMapViewportIdle(bounds: BoundingBox, zoom: Double) {
        lastViewportZoom = zoom
        val centerLat = (bounds.southWest.latitude + bounds.northEast.latitude) * 0.5
        val centerLon = (bounds.southWest.longitude + bounds.northEast.longitude) * 0.5
        val center = GeoPoint(centerLat, centerLon)

        // 1. Viewport-aware POI refresh (works at street/city zoom as well as regional zoom!)
        if (zoom >= 9.0 && _uiState.value.panPoiCategories.isNotEmpty()) {
            val s = _uiState.value
            val isFollowingActiveNav = s.isActivelyNavigating && s.isCameraFollowing
            val nowMs = clockMs()
            val viewportRadiusM = RouteGeometry.distanceMeters(center, bounds.northEast).coerceIn(800.0, 25_000.0)
            val prevPoiCenter = lastPanPoiCenter
            val distFromPrev = prevPoiCenter?.let { RouteGeometry.distanceMeters(it, center) } ?: Double.MAX_VALUE
            val movedEnough = if (isFollowingActiveNav) {
                prevPoiCenter == null || (distFromPrev >= 3_000.0 && (nowMs - lastPanPoiFetchedAtMs) >= 20_000L)
            } else {
                prevPoiCenter == null || distFromPrev >= (viewportRadiusM * 0.35).coerceAtLeast(350.0)
            }
            val zoomedEnough = !isFollowingActiveNav && kotlin.math.abs(zoom - lastPanPoiZoom) >= 1.1
            if (movedEnough || zoomedEnough) {
                lastPanPoiCenter = center
                lastPanPoiZoom = zoom
                lastPanPoiBounds = bounds
                lastPanPoiFetchedAtMs = nowMs
                refreshPanPois(focusCenter = center, viewportBounds = bounds, debounceMs = 550L)
            }
        }

        // 2. Live TomTom viewport traffic refresh (throttled to respect quota)
        val provider = trafficProvider ?: return
        if (_uiState.value.tomTomApiKey.isBlank()) return
        if (zoom < 8.0) return

        val now = System.currentTimeMillis()
        val prevCenter = lastViewportTrafficCenter
        if (prevCenter != null &&
            RouteGeometry.distanceMeters(prevCenter, center) < 10_000.0 &&
            (now - lastViewportTrafficFetchedAtMs) < 120_000L
        ) {
            return
        }

        // Clamp bounding box strictly below TomTom's 10,000 km² limit (~60 km x 65 km max)
        val halfLat = ((bounds.northEast.latitude - bounds.southWest.latitude) * 0.5).coerceIn(0.05, 0.28)
        val halfLon = ((bounds.northEast.longitude - bounds.southWest.longitude) * 0.5).coerceIn(0.05, 0.42)
        val safeBounds = BoundingBox(
            southWest = GeoPoint((centerLat - halfLat).coerceIn(-89.0, 89.0), (centerLon - halfLon).coerceIn(-179.0, 179.0)),
            northEast = GeoPoint((centerLat + halfLat).coerceIn(-89.0, 89.0), (centerLon + halfLon).coerceIn(-179.0, 179.0)),
        )

        viewportTrafficJob?.cancel()
        viewportTrafficJob = scope.launch {
            delay(750L)
            val result = runCatching { provider.observeInBounds(safeBounds).first() }
            val fetched = result.getOrElse { err ->
                if (err is kotlinx.coroutines.CancellationException) throw err
                onLogEvent(
                    "TRAFFIC_UNAVAILABLE",
                    mapOf(
                        "source" to "TOMTOM",
                        "scope" to "VIEWPORT",
                        "reason" to (err.message ?: "offline_or_timeout"),
                        "fallback" to "NONE",
                    ),
                )
                emptyList()
            }
            if (result.isSuccess) {
                onLogEvent(
                    "TRAFFIC_LOADED",
                    mapOf("source" to "TOMTOM", "scope" to "VIEWPORT", "count" to fetched.size),
                )
            }
            lastViewportTrafficCenter = center
            lastViewportTrafficFetchedAtMs = System.currentTimeMillis()
            _uiState.update { it.copy(viewportTrafficIncidents = fetched) }
        }
    }

    fun onTrafficIncidentSelected(incidentId: String) {
        val incident = _uiState.value.allDisplayTrafficIncidents.firstOrNull { it.id == incidentId }
            ?: return
        val focusBounds = if (incident.geometry.size >= 2) {
            incident.geometry
        } else {
            emptyList()
        }
        _uiState.update {
            it.copy(
                isCameraFollowing = false,
                selectedMapIncident = incident,
                selectedCorridorItem = null,
                selectedCorridorOpenedFromOverview = false,
                pendingMapTap = null,
                pendingMapTapLabel = null,
                activePanel = NavPanel.NONE,
                cameraFocusPoint = incident.location,
                cameraFocusBounds = focusBounds,
                cameraFocusRequestId = it.cameraFocusRequestId + 1L,
            )
        }
    }

    fun dismissSelectedMapIncident() {
        _uiState.update {
            it.copy(selectedMapIncident = null, cameraFocusBounds = emptyList())
        }
    }

    fun avoidSelectedMapIncident() {
        val state = _uiState.value
        val inc = state.selectedMapIncident ?: return
        val dest = state.destination ?: return
        val pts = when {
            inc.geometry.size >= 3 -> listOf(
                inc.geometry.first(),
                inc.geometry[inc.geometry.size / 2],
                inc.geometry.last(),
            ).distinct()
            inc.geometry.isNotEmpty() -> inc.geometry
            else -> listOf(inc.location)
        }
        val avoided = AvoidedRouteSection(
            id = inc.id,
            label = inc.categoryLabel ?: inc.description.take(28),
            type = if (inc.severity == TrafficSeverity.CLOSED) CorridorItemType.CLOSED_LANE else CorridorItemType.TRAFFIC,
            excludePoints = pts,
        )
        val updatedAvoided = (state.avoidedRouteSections.filterNot { it.id == avoided.id } + avoided)
        val wasPlaying = state.isDemoDriving
        val wasLive = state.isLiveDrivingActive
        _uiState.update {
            it.copy(
                avoidedRouteSections = updatedAvoided,
                selectedMapIncident = null,
                cameraFocusBounds = emptyList(),
                statusBanner = "Avoiding ${avoided.label}...",
            )
        }
        calculateRouteTo(
            destination = dest,
            intermediateWaypoints = state.intermediateWaypoints,
            label = state.destinationLabel,
            autoStartDemo = wasPlaying,
            autoStartLiveNavi = wasLive,
        )
    }

    fun refreshLiveTraffic() {
        val state = _uiState.value
        if (state.tomTomApiKey.isBlank()) {
            _uiState.update { it.copy(statusBanner = "Add TomTom API key in Settings for live traffic") }
            return
        }
        val route = state.activeRoute
        if (route != null) {
            startLiveTrafficObservation(route)
        } else {
            val provider = trafficProvider ?: return
            trafficJob?.cancel()
            trafficJob = scope.launch {
                _uiState.update { it.copy(isRefreshingTraffic = true) }
                val center = state.vehiclePosition
                val bounds = BoundingBox(
                    southWest = GeoPoint((center.latitude - 0.25).coerceIn(-89.0, 89.0), (center.longitude - 0.35).coerceIn(-179.0, 179.0)),
                    northEast = GeoPoint((center.latitude + 0.25).coerceIn(-89.0, 89.0), (center.longitude + 0.35).coerceIn(-179.0, 179.0)),
                )
                provider.observeInBounds(bounds).collect { incidents ->
                    onLogEvent(
                        "TRAFFIC_LOADED",
                        mapOf("source" to "TOMTOM", "scope" to "AREA", "count" to incidents.size),
                    )
                    _uiState.update { cur ->
                        cur.copy(
                            activeTrafficIncidents = incidents,
                            isRefreshingTraffic = false,
                            liveTrafficSummary = if (incidents.isEmpty()) {
                                "TomTom Live: Area clear"
                            } else {
                                "TomTom Live: ${incidents.size} nearby incident(s)"
                            },
                        )
                    }
                }
            }
        }
    }

    private fun startLiveTrafficObservation(route: Route) {
        trafficJob?.cancel()
        val provider = trafficProvider ?: return
        if (_uiState.value.tomTomApiKey.isBlank()) {
            onLogEvent(
                "TRAFFIC_UNAVAILABLE",
                mapOf(
                    "source" to "TOMTOM",
                    "scope" to "ROUTE",
                    "reason" to "NO_API_KEY",
                    "fallback" to "LOCAL_CORRIDOR_ONLY",
                ),
            )
            return
        }
        trafficJob = scope.launch {
            if (recentOffRouteRerouteMs.size >= 2) {
                delay(5_000L)
            }
            val fetchMsg = "Fetching traffic events on corridor…"
            var firstEmissionForRoute = true
            _uiState.update { cur ->
                cur.copy(
                    isRefreshingTraffic = true,
                    statusBanner = cur.statusBanner ?: fetchMsg,
                )
            }
            runCatching {
                provider.observeAlongRoute(route).collect { incidents ->
                    if (_uiState.value.activeRoute?.id != route.id) return@collect
                    val persistentCount = incidents.count { it.isPersistentHazard }
                    onLogEvent(
                        "TRAFFIC_LOADED",
                        mapOf(
                            "source" to "TOMTOM",
                            "scope" to "ROUTE",
                            "count" to incidents.size,
                            "persistentHazards" to persistentCount,
                        ),
                    )
                    val summary = when {
                        incidents.isEmpty() -> "TomTom Live: Route clear"
                        persistentCount > 0 -> "TomTom Live: ${incidents.size} incident(s) ($persistentCount hazard/closure)"
                        else -> "TomTom Live: ${incidents.size} traffic incident(s)"
                    }
                    _uiState.update { it.copy(isRefreshingTraffic = false, liveTrafficSummary = summary) }
                    rebuildCorridorForCurrentState(incidents = incidents)

                    if (firstEmissionForRoute) {
                        firstEmissionForRoute = false
                        val curItems = _uiState.value.allCorridorItems
                        val borders = curItems.count { it.type == CorridorItemType.BORDER }
                        val tunnels = curItems.count { it.type == CorridorItemType.TUNNEL }
                        val readyParts = buildList {
                            if (borders > 0) add("$borders border${if (borders == 1) "" else "s"}")
                            if (tunnels > 0) add("$tunnels tunnel${if (tunnels == 1) "" else "s"}")
                            if (incidents.isNotEmpty()) {
                                add("${incidents.size} traffic")
                            } else {
                                add("traffic clear")
                            }
                        }
                        showTransientBanner(
                            message = "Corridor ready • ${readyParts.joinToString(", ")}",
                            durationMs = 3_500L,
                        )
                    }

                    val state = _uiState.value
                    val dest = state.destination
                    val isUserInspectingMap = state.pendingMapTap != null ||
                        state.selectedCorridorItem != null ||
                        state.selectedMapIncident != null ||
                        state.detourProposal != null
                    if (dest != null && autoClosureRerouteAttempts < 4 && !state.isRouting && !isUserInspectingMap) {
                        val blocking = blockingRoadClosuresOnRoute(
                            route = route,
                            incidents = incidents,
                            origin = state.origin,
                            destination = dest,
                            currentProgressMeters = state.demoProgressMeters,
                        )
                        if (blocking.isNotEmpty()) {
                            blocking.forEach { autoAvoidedClosureIds += it.id }
                            autoClosureRerouteAttempts++
                            val previousAvoided = state.avoidedRouteSections
                            val groupedNewSections = blocking
                                .groupBy { cleanClosureLabel(it.description).lowercase() }
                                .values
                                .map { group ->
                                    val first = group.first()
                                    val label = cleanClosureLabel(first.description)
                                    val totalLen = group.sumOf { inc ->
                                        when {
                                            inc.lengthMeters > 0.0 -> inc.lengthMeters
                                            inc.geometry.size >= 2 -> RouteGeometry.polylineLengthMeters(inc.geometry)
                                            else -> 0.0
                                        }
                                    }
                                    val mergedExcludePts = group
                                        .flatMap { interiorSamplePoints(it) }
                                        .distinct()
                                        .take(6)
                                    AvoidedRouteSection(
                                        id = first.id,
                                        label = label,
                                        type = CorridorItemType.CLOSED_LANE,
                                        excludePoints = mergedExcludePts,
                                        isAutoAvoided = true,
                                        lengthMeters = totalLen,
                                    )
                                }
                            val updatedAvoided = previousAvoided.toMutableList()
                            for (sec in groupedNewSections) {
                                val secKey = sec.label.lowercase()
                                val existingIdx = updatedAvoided.indexOfFirst { prev ->
                                    prev.id == sec.id ||
                                        (prev.isAutoAvoided &&
                                            prev.type == CorridorItemType.CLOSED_LANE &&
                                            prev.label.lowercase() == secKey)
                                }
                                if (existingIdx >= 0) {
                                    val prev = updatedAvoided[existingIdx]
                                    updatedAvoided[existingIdx] = prev.copy(
                                        excludePoints = (prev.excludePoints + sec.excludePoints).distinct().take(6),
                                        lengthMeters = prev.lengthMeters + sec.lengthMeters,
                                    )
                                } else {
                                    updatedAvoided += sec
                                }
                            }
                            onLogEvent(
                                "AUTO_AVOID_ROAD_CLOSURE",
                                mapOf(
                                    "count" to blocking.size,
                                    "merged" to groupedNewSections.size,
                                    "attempt" to autoClosureRerouteAttempts,
                                    "labels" to groupedNewSections.joinToString(" | ") { it.label },
                                ),
                            )
                            _uiState.update { cur ->
                                cur.copy(
                                    avoidedRouteSections = updatedAvoided,
                                    statusBanner = "Road closed ahead — rerouting...",
                                )
                            }
                            val firstLabel = groupedNewSections.first().label
                            calculateRouteTo(
                                destination = dest,
                                intermediateWaypoints = state.intermediateWaypoints,
                                label = state.destinationLabel,
                                autoStartDemo = state.isDemoDriving,
                                autoStartLiveNavi = state.isLiveDrivingActive,
                                postRouteStatusBanner = "Rerouted around closure: $firstLabel",
                                rollbackAvoidedOnError = previousAvoided,
                            )
                            return@collect
                        }

                        // Evaluate severe (red) jams using city vs highway detour policy
                        val actionableJam = incidents
                            .asSequence()
                            .filter { inc ->
                                inc.severity == TrafficSeverity.SEVERE &&
                                    inc.id !in autoEvaluatedTrafficJamIds
                            }
                            .mapNotNull { inc ->
                                val pts = interiorSamplePoints(inc)
                                val nearTerminal = pts.any { pt ->
                                    RouteGeometry.distanceMeters(pt, state.origin) <= 250.0 ||
                                        RouteGeometry.distanceMeters(pt, dest) <= 250.0
                                }
                                if (nearTerminal) return@mapNotNull null
                                val along = pts.mapNotNull { pt ->
                                    val proj = RouteGeometry.projectOntoRoute(route, pt)
                                    if (proj.crossTrackMeters <= 60.0 &&
                                        proj.alongTrackMeters >= (state.demoProgressMeters - 50.0)
                                    ) {
                                        proj.alongTrackMeters
                                    } else {
                                        null
                                    }
                                }.minOrNull() ?: return@mapNotNull null
                                val isHighway = (route.speedLimitAt(along) ?: 100) >= 90
                                if (trafficPolicy.isActionableJam(inc, isHighway)) {
                                    Triple(inc, along, isHighway)
                                } else {
                                    null
                                }
                            }
                            .minByOrNull { it.second }

                        if (actionableJam != null) {
                            val (jam, _, isHighway) = actionableJam
                            autoEvaluatedTrafficJamIds += jam.id
                            evaluateSevereJamDetour(route, jam, isHighway)
                        }
                    }
                }
            }.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) throw err
                onLogEvent(
                    "TRAFFIC_UNAVAILABLE",
                    mapOf(
                        "source" to "TOMTOM",
                        "scope" to "ROUTE",
                        "reason" to (err.message ?: "network_error"),
                        "fallback" to "LOCAL_CORRIDOR_ONLY",
                    ),
                )
                _uiState.update {
                    it.copy(
                        isRefreshingTraffic = false,
                        liveTrafficSummary = "TomTom unavailable — using local corridor only",
                    )
                }
            }
        }
    }

    private fun evaluateSevereJamDetour(
        route: Route,
        jam: TrafficIncident,
        isHighway: Boolean,
    ) {
        trafficDetourEvalJob?.cancel()
        trafficDetourEvalJob = scope.launch {
            val state = _uiState.value
            val dest = state.destination ?: return@launch
            if (state.activeRoute?.id != route.id) return@launch

            val jamExcludes = interiorSamplePoints(jam)
            val existingExcludes = state.avoidedRouteSections
                .filter { it.type != CorridorItemType.CAR_TRAIN }
                .flatMap { it.excludePoints }
            val (livePos, liveBearing) = currentVehiclePose()
            val startPt = if (state.isActivelyNavigating) livePos else state.origin
            val detourWaypoints = buildList {
                add(Waypoint(startPt, "Current"))
                state.intermediateWaypoints.forEachIndexed { i, pt ->
                    add(Waypoint(pt, state.intermediateWaypointLabels.getOrNull(i) ?: "Stop ${i + 1}"))
                }
                add(Waypoint(dest, state.destinationLabel ?: "Destination"))
            }
            val detourResult = runCatching {
                routingEngine.calculateRoutes(
                    RouteRequest(
                        vehicleProfile = state.vehicleProfile,
                        waypoints = detourWaypoints,
                        jurisdictionPolicy = EuropeanJurisdictions.policyFor(
                            defaultHandling = state.tollHandling,
                            countryOverrides = state.countryTollOverrides,
                        ),
                        allowFerries = state.vehicleProfile.ferryPreference != FerryPreference.AVOID &&
                            state.avoidedRouteSections.none { it.type == CorridorItemType.FERRY },
                        allowRailFerries = state.vehicleProfile.ferryPreference != FerryPreference.AVOID &&
                            state.avoidedRouteSections.none { it.type == CorridorItemType.CAR_TRAIN },
                        excludedLocations = (existingExcludes + jamExcludes).distinct(),
                        maxAlternatives = 0,
                        optimization = state.routeOptimization,
                        originHeadingDegrees = if (state.isActivelyNavigating) liveBearing else null,
                    ),
                )
            }.getOrNull() ?: return@launch

            val cur = _uiState.value
            if (cur.activeRoute?.id != route.id || cur.isRouting) return@launch

            val remainingRatio = (cur.remainingDistanceMeters / route.totalDistanceMeters.coerceAtLeast(1.0))
                .coerceIn(0.0, 1.0)
            val remainingSec = (route.estimatedDurationSeconds * remainingRatio).toLong().coerceAtLeast(1L)
            val jamDelaySec = trafficPolicy.effectiveDelaySeconds(jam)
            val decision = trafficPolicy.evaluateDetour(
                remainingRouteSec = remainingSec,
                jamDelaySec = jamDelaySec,
                detourDurationSec = detourResult.primary.estimatedDurationSeconds,
                isHighway = isHighway,
            )
            if (!decision.shouldDetour) return@launch

            onLogEvent(
                "TRAFFIC_DETOUR_FOUND",
                mapOf(
                    "isHighway" to isHighway,
                    "delaySec" to jamDelaySec,
                    "savedSec" to decision.estimatedSavedSeconds,
                    "label" to jam.description.take(40),
                ),
            )
            val savedMin = (decision.estimatedSavedSeconds / 60L).coerceAtLeast(1L)
            if (!cur.isActivelyNavigating) {
                val previousAvoided = cur.avoidedRouteSections
                val avoidedJam = AvoidedRouteSection(
                    id = jam.id,
                    label = "Jam: ${cleanClosureLabel(jam.description)}",
                    type = CorridorItemType.TRAFFIC,
                    excludePoints = jamExcludes,
                    isAutoAvoided = true,
                    lengthMeters = jam.lengthMeters,
                )
                _uiState.update { s ->
                    s.copy(
                        avoidedRouteSections = previousAvoided.filterNot { it.id == avoidedJam.id } + avoidedJam,
                        statusBanner = "Heavy traffic ahead — bypassing (saves ~$savedMin min)",
                    )
                }
                calculateRouteTo(
                    destination = dest,
                    intermediateWaypoints = cur.intermediateWaypoints,
                    label = cur.destinationLabel,
                    postRouteStatusBanner = "Bypassed traffic jam (saves ~$savedMin min)",
                    rollbackAvoidedOnError = previousAvoided,
                )
            } else {
                startDetourCountdown(
                    DetourProposal(
                        incident = jam,
                        detourRoute = detourResult.primary,
                        timeSavedSeconds = decision.estimatedSavedSeconds,
                        remainingCountdownSeconds = 30,
                    ),
                )
            }
        }
    }

    private fun cleanClosureLabel(description: String): String {
        var cleaned = description.trim()
        val prefixes = listOf(
            "Road Closed • ",
            "Road Closed: ",
            "Road closed - ",
            "Road Closed - ",
            "Road Closed ",
            "Road Closed",
            "Closed: ",
            "Closed - ",
        )
        for (p in prefixes) {
            if (cleaned.startsWith(p, ignoreCase = true)) {
                cleaned = cleaned.substring(p.length).trim()
                break
            }
        }
        return cleaned.takeIf { it.isNotBlank() }?.take(28) ?: "Closed Road"
    }

    private fun interiorSamplePoints(incident: TrafficIncident): List<GeoPoint> {
        val g = incident.geometry
        return when {
            g.size >= 5 -> listOf(
                g[g.size / 4],
                g[g.size / 2],
                g[(g.size * 3) / 4],
            ).distinct()
            g.size >= 3 -> listOf(g[g.size / 2])
            g.size == 2 -> listOf(
                GeoPoint(
                    latitude = (g[0].latitude + g[1].latitude) * 0.5,
                    longitude = (g[0].longitude + g[1].longitude) * 0.5,
                ),
            )
            else -> listOf(incident.location)
        }
    }

    private fun blockingRoadClosuresOnRoute(
        route: Route,
        incidents: List<TrafficIncident>,
        origin: GeoPoint,
        destination: GeoPoint,
        currentProgressMeters: Double,
    ): List<TrafficIncident> {
        if (route.geometry.size < 2 || incidents.isEmpty()) return emptyList()
        return incidents
            .asSequence()
            .filter { inc ->
                inc.severity == TrafficSeverity.CLOSED &&
                    (inc.categoryLabel.equals("Road Closed", ignoreCase = true) ||
                        inc.hazardKind == TrafficHazardKind.ROAD_CLOSED) &&
                    inc.id !in autoAvoidedClosureIds
            }
            .mapNotNull { inc ->
                val pts = interiorSamplePoints(inc)
                val nearTerminal = pts.any { pt ->
                    RouteGeometry.distanceMeters(pt, origin) <= 250.0 ||
                        RouteGeometry.distanceMeters(pt, destination) <= 250.0
                }
                if (nearTerminal) return@mapNotNull null

                val matchingAheadAlongTrack = pts.mapNotNull { pt ->
                    val proj = RouteGeometry.projectOntoRoute(route, pt)
                    if (proj.crossTrackMeters <= 60.0 && proj.alongTrackMeters >= (currentProgressMeters - 50.0)) {
                        proj.alongTrackMeters
                    } else {
                        null
                    }
                }.minOrNull() ?: return@mapNotNull null

                inc to matchingAheadAlongTrack
            }
            .sortedBy { it.second }
            .take(4)
            .map { it.first }
            .toList()
    }

    private fun enrichCrossingDepartures(route: Route, items: List<CorridorTimelineItem>) {
        val provider = crossingScheduleProvider ?: return
        val crossings = items.filter {
            it.type == CorridorItemType.FERRY || it.type == CorridorItemType.CAR_TRAIN
        }
        if (crossings.isEmpty()) return

        scope.launch {
            for (item in crossings) {
                if (_uiState.value.activeRoute?.id != route.id) return@launch
                val terminals = parseTerminalsFromLabel(item.label)
                if (terminals == null && item.type != CorridorItemType.CAR_TRAIN) continue
                val fromTerminal = terminals?.first ?: item.label
                val toTerminal = terminals?.second

                val fraction = (item.routeDistanceMeters / route.totalDistanceMeters.coerceAtLeast(1.0)).coerceIn(0.0, 1.0)
                val etaSec = (route.estimatedDurationSeconds * fraction).toLong()
                val arrivalEpochSec = (clockMs() / 1000L) + etaSec

                val next = runCatching {
                    provider.fetchNextDeparture(
                        type = item.type,
                        fromTerminal = fromTerminal,
                        toTerminal = toTerminal,
                        arrivalEpochSeconds = arrivalEpochSec,
                        crossingName = item.label,
                    )
                }.getOrNull() ?: continue

                if (_uiState.value.activeRoute?.id != route.id) return@launch

                val depText = if (next.isClosedAtArrival) {
                    val waitPart = next.waitMinutes?.let { w ->
                        val waitStr = if (w >= 60) "${w / 60}h ${w % 60}m" else "${w}m"
                        ", ~$waitStr wait"
                    }.orEmpty()
                    "Closed at ETA (next ${next.departureTimeLocal}$waitPart)"
                } else {
                    val waitPart = next.waitMinutes?.let { " (~${it}m wait)" }.orEmpty()
                    val notePart = next.scheduleNote?.let { " • $it" }.orEmpty()
                    "Next dep: ${next.departureTimeLocal}$waitPart$notePart"
                }

                crossingDepartureByRouteItem.keys.removeAll { it.first != route.id }
                crossingDepartureByRouteItem[route.id to item.id] = depText

                _uiState.update { state ->
                    val updatedAll = applyStoredCrossingDepartures(route.id, state.allCorridorItems)
                    val updatedSelected = state.selectedCorridorItem?.let { sel ->
                        if (sel.id == item.id) updatedAll.firstOrNull { it.id == sel.id } else sel
                    }
                    state.copy(
                        allCorridorItems = updatedAll,
                        selectedCorridorItem = updatedSelected,
                    )
                }

                val crossingKey = "${item.type.name}:${item.label.lowercase().trim()}"
                if (next.isClosedAtArrival &&
                    crossingKey !in autoAvoidedCrossingKeys &&
                    autoCrossingRerouteAttempts < 2
                ) {
                    val cur = _uiState.value
                    val dest = cur.destination
                    if (cur.activeRoute?.id == route.id && dest != null && !cur.isRouting) {
                        autoAvoidedCrossingKeys += crossingKey
                        autoCrossingRerouteAttempts++
                        val previousAvoided = cur.avoidedRouteSections
                        val cleanName = item.label
                            .removePrefix("Car Train: ")
                            .removePrefix("Car Ferry: ")
                            .trim()
                        val avoided = AvoidedRouteSection(
                            id = "closed-crossing-${item.id}",
                            label = "${cleanName.take(24)} (closed til ${next.departureTimeLocal})",
                            type = item.type,
                            excludePoints = listOfNotNull(
                                item.location ?: RouteGeometry.sampleAlongRoute(route, item.routeDistanceMeters).location,
                            ),
                            isAutoAvoided = true,
                        )
                        onLogEvent(
                            "AUTO_AVOID_CLOSED_CROSSING",
                            mapOf(
                                "label" to cleanName,
                                "type" to item.type.name,
                                "nextDep" to next.departureTimeLocal,
                                "waitMin" to (next.waitMinutes ?: -1),
                            ),
                        )
                        _uiState.update { state ->
                            state.copy(
                                avoidedRouteSections = previousAvoided + avoided,
                                statusBanner = "$cleanName closed until ${next.departureTimeLocal} — rerouting...",
                            )
                        }
                        calculateRouteTo(
                            destination = dest,
                            intermediateWaypoints = cur.intermediateWaypoints,
                            label = cur.destinationLabel,
                            autoStartDemo = cur.isDemoDriving,
                            autoStartLiveNavi = cur.isLiveDrivingActive,
                            postRouteStatusBanner = "$cleanName closed until ${next.departureTimeLocal} — rerouted",
                            rollbackAvoidedOnError = previousAvoided,
                        )
                        return@launch
                    }
                }
            }
        }
    }

    private fun parseTerminalsFromLabel(label: String): Pair<String, String?>? {
        val insideParens = label.substringAfter("(", "").substringBefore(")", "")
        val target = if (insideParens.isNotBlank()) insideParens else label.substringAfter(":", label)
        val sep = when {
            "→" in target -> "→"
            "-" in target -> "-"
            else -> return null
        }
        val parts = target.split(sep).map { it.trim() }.filter { it.isNotBlank() }
        if (parts.isEmpty()) return null
        return parts[0] to parts.getOrNull(1)
    }

    private fun fetchElevationAndWeather(route: Route, origin: GeoPoint, dest: GeoPoint?) {
        elevationJob?.cancel()
        elevationProvider?.let { provider ->
            val debounceMs = if (recentOffRouteRerouteMs.size >= 2) 5_000L else 0L
            elevationJob = scope.launch {
                if (debounceMs > 0L) delay(debounceMs)
                val profile = runCatching { provider.fetchProfile(route) }.getOrNull()
                if (profile != null && _uiState.value.activeRoute?.id == route.id) {
                    onLogEvent(
                        "ENV_ELEVATION_LOADED",
                        mapOf("samples" to profile.samples.size, "maxGradePct" to profile.maxGradePercent),
                    )
                    _uiState.update { it.copy(elevationProfile = profile) }
                } else {
                    onLogEvent("ENV_ELEVATION_UNAVAILABLE", mapOf("source" to "VALHALLA_HEIGHT"))
                }
            }
        }
        weatherProvider?.let { provider ->
            val nowMs = clockMs()
            val weatherFresh = (nowMs - lastWeatherFetchMs) < 15 * 60_000L &&
                lastWeatherOrigin?.let { RouteGeometry.distanceMeters(it, origin) <= 2_000.0 } == true &&
                ((dest == null && lastWeatherDest == null) ||
                    (dest != null && lastWeatherDest != null && RouteGeometry.distanceMeters(lastWeatherDest!!, dest) <= 2_000.0))
            if (!weatherFresh) {
                lastWeatherFetchMs = nowMs
                lastWeatherOrigin = origin
                lastWeatherDest = dest
                scope.launch {
                    val originW = runCatching { provider.fetchWeather(origin) }.getOrNull()
                    val destW = dest?.let { d -> runCatching { provider.fetchWeather(d) }.getOrNull() }
                    if (originW != null || destW != null) {
                        onLogEvent(
                            "ENV_WEATHER_LOADED",
                            mapOf("originTempC" to originW?.temperatureCelsius, "destTempC" to destW?.temperatureCelsius),
                        )
                    } else {
                        onLogEvent("ENV_WEATHER_UNAVAILABLE", mapOf("source" to "OPEN_METEO"))
                    }
                    _uiState.update {
                        it.copy(
                            originWeather = originW ?: it.originWeather,
                            destinationWeather = destW ?: it.destinationWeather,
                        )
                    }
                }
            }
        }
    }

    private fun refreshOriginWeather() {
        val provider = weatherProvider ?: return
        scope.launch {
            val w = runCatching { provider.fetchWeather(_uiState.value.origin) }.getOrNull()
            if (w != null) _uiState.update { it.copy(originWeather = w) }
        }
    }

    fun selectAlternativeRoute(route: Route) {
        val state = _uiState.value
        val currentPrimary = state.activeRoute ?: return
        val slots = state.plannedRouteSlots.ifEmpty { listOf(currentPrimary) + state.alternativeRoutes }
        val routeMid = if (route.geometry.isNotEmpty()) {
            RouteGeometry.sampleAlongRoute(route, route.totalDistanceMeters * 0.5).location
        } else {
            state.vehiclePosition
        }

        // Clicking an already-selected route simply fits & centers it in its entirety on the map
        if (route.id == currentPrimary.id) {
            _uiState.update {
                it.copy(
                    isCameraFollowing = false,
                    cameraMode = CameraMode.TWO_D,
                    selectedCorridorItem = null,
                    selectedMapIncident = null,
                    cameraFocusPoint = routeMid,
                    cameraFocusBounds = route.geometry,
                    cameraFocusRequestId = it.cameraFocusRequestId + 1L,
                )
            }
            return
        }

        // Keep original slot ordering intact; unselected slots become Alt 1, Alt 2 in slot order
        val newAlternatives = slots.filter { it.id != route.id }
            .take(RouteRequest.MAX_ALTERNATIVES)
        val projected = corridorProjector.projectOntoRoute(
            route = route,
            landmarks = landmarksForRoute(route),
            proximityPreset = state.corridorProximity,
            waypoints = waypointPairs(state.intermediateWaypoints, state.intermediateWaypointLabels),
        )
        val summary = corridorProjector.summarizeJurisdictions(route, landmarksForRoute(route))
        guidanceArbiter.reset()
        offRouteDetector.reset()
        simulator.stop()
        simulator.loadRoute(route, 0.0)
        lastPersistedProgressMeters = 0.0
        _uiState.update {
            it.copy(
                activeRoute = route,
                alternativeRoutes = newAlternatives,
                plannedRouteSlots = slots,
                allCorridorItems = projected,
                corridorScrollOffsetMeters = 0.0,
                routeJurisdictionSummary = summary,
                elevationProfile = null,
                demoProgressMeters = 0.0,
                isDemoDriving = false,
                currentSpeedKmh = 0,
                currentSpeedLimitKmh = route.speedLimitAt(0.0),
                isCameraFollowing = false,
                cameraMode = CameraMode.TWO_D,
                selectedCorridorItem = null,
                selectedMapIncident = null,
                cameraFocusPoint = routeMid,
                cameraFocusBounds = route.geometry,
                cameraFocusRequestId = it.cameraFocusRequestId + 1L,
            )
        }
        persistCurrentState()
        fetchElevationAndWeather(route, state.origin, state.destination)
        enrichCrossingDepartures(route, projected)
        startLiveTrafficObservation(route)
        refreshPanPois()
    }

    /**
     * Cycles Google-Maps-style 3-state voice control:
     * FULL (3 waves) -> ALERTS_ONLY (speaker + !) -> MUTED (crossed out) -> FULL.
     */
    fun cycleVoiceGuidanceMode() {
        val next = _uiState.value.voiceGuidanceMode.next()
        val label = when (next) {
            VoiceGuidanceMode.FULL -> "Voice: Full instructions"
            VoiceGuidanceMode.ALERTS_ONLY -> "Voice: Alerts only"
            VoiceGuidanceMode.MUTED -> "Voice: Muted"
        }
        _uiState.update { it.copy(voiceGuidanceMode = next, statusBanner = label) }
        persistCurrentState()
    }

    fun toggleTunnelDropout() {
        val state = _uiState.value
        val next = !state.isTunnelDropoutSimulated
        val route = state.activeRoute
        onLogEvent("TUNNEL_SIM", mapOf("active" to next))

        if (route != null) {
            if (next) {
                val liveProgress = currentRouteProgressMeters()
                val stretch = simulatedAheadStretch(
                    route = route,
                    liveProgress = liveProgress,
                    desiredLeadMeters = SIMULATED_EVENT_LEAD_METERS,
                    desiredLengthMeters = 3_000.0,
                )
                val aheadLabel = formatSimDistanceLabel(stretch.leadMeters)
                val lenLabel = formatSimDistanceLabel(stretch.lengthMeters)
                val simTunnelItem = CorridorTimelineItem(
                    id = SIMULATED_TUNNEL_ITEM_ID,
                    type = CorridorItemType.TUNNEL,
                    routeDistanceMeters = stretch.startMeters,
                    label = "Simulated Tunnel ($lenLabel)",
                    details = "Demo tunnel • $aheadLabel ahead",
                    location = stretch.geometry.firstOrNull(),
                    lengthMeters = stretch.lengthMeters,
                )
                val updatedDynamic = route.dynamicCorridorItems
                    .filterNot { it.id == SIMULATED_TUNNEL_ITEM_ID } + simTunnelItem
                val updatedRoute = route.copy(dynamicCorridorItems = updatedDynamic)
                simulator.setTunnelDropoutActive(false)
                _uiState.update {
                    it.copy(
                        activeRoute = updatedRoute,
                        isTunnelDropoutSimulated = true,
                        statusBanner = "Simulated $lenLabel tunnel placed $aheadLabel ahead",
                    )
                }
                rebuildCorridorForCurrentState()
            } else {
                val cleanedDynamic = route.dynamicCorridorItems.filterNot { it.id == SIMULATED_TUNNEL_ITEM_ID }
                val updatedRoute = route.copy(dynamicCorridorItems = cleanedDynamic)
                simulator.setTunnelDropoutActive(false)
                _uiState.update {
                    it.copy(
                        activeRoute = updatedRoute,
                        isTunnelDropoutSimulated = false,
                        statusBanner = "Simulated tunnel cleared • GNSS restored",
                    )
                }
                rebuildCorridorForCurrentState()
            }
        } else {
            simulator.setTunnelDropoutActive(next)
            _uiState.update {
                it.copy(
                    isTunnelDropoutSimulated = next,
                    statusBanner = if (next) "Tunnel mode: GPS lost → Dead Reckoning active" else "GNSS signal restored",
                )
            }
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

    fun onSearchRadiusSelected(radiusKm: Int) {
        _uiState.update { it.copy(searchRadiusKm = radiusKm) }
        runPoiSearch(query = _uiState.value.searchQuery, category = _uiState.value.selectedPoiCategory, debounceMs = 0L)
    }

    private fun runPoiSearch(query: String, category: PoiCategory?, debounceMs: Long = 0L) {
        searchJob?.cancel()
        searchJob = scope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            _uiState.update { it.copy(isSearching = true) }
            val center = _uiState.value.vehiclePosition
            val radiusKm = _uiState.value.searchRadiusKm.toDouble().coerceIn(2.0, 150.0)
            val latDelta = radiusKm / 111.32
            val cosLat = kotlin.math.cos(Math.toRadians(center.latitude)).coerceAtLeast(0.2)
            val lonDelta = radiusKm / (111.32 * cosLat)
            val bounds = BoundingBox(
                southWest = GeoPoint(
                    (center.latitude - latDelta).coerceIn(-89.0, 89.0),
                    (center.longitude - lonDelta).coerceIn(-179.0, 179.0),
                ),
                northEast = GeoPoint(
                    (center.latitude + latDelta).coerceIn(-89.0, 89.0),
                    (center.longitude + lonDelta).coerceIn(-179.0, 179.0),
                ),
            )
            val categories = category?.let { setOf(it) } ?: emptySet()
            val hits = runCatching { poiRepository.search(query, bounds, categories) }
                .getOrElse { emptyList() }
            _uiState.update { it.copy(searchResults = hits, isSearching = false) }
        }
    }

    fun togglePanPoiCategory(category: PoiCategory) {
        _uiState.update { state ->
            val next = if (category in state.panPoiCategories) {
                state.panPoiCategories - category
            } else {
                state.panPoiCategories + category
            }
            state.copy(panPoiCategories = next)
        }
        refreshPanPois()
        rebuildCorridorForCurrentState()
        persistCurrentState()
    }

    fun setCorridorProximity(preset: CorridorProximityPreset) {
        _uiState.update { it.copy(corridorProximity = preset) }
        rebuildCorridorForCurrentState()
        persistCurrentState()
    }

    /**
     * Populates map POIs for the user's selected [NavigationUiState.panPoiCategories] across ALL modes
     * (free pan, route planning, active navigation):
     * - Dense viewport-sized search around the visible map area (city-block zoom up to 25 km)
     * - Circle radius (25 km) around current vehicle / panned position
     * - Route corridor band (2.5 km lateral) along the active route when planning or navigating
     */
    private fun refreshPanPois(
        focusCenter: GeoPoint? = null,
        viewportBounds: BoundingBox? = lastPanPoiBounds,
        debounceMs: Long = 0L,
    ) {
        panPoiJob?.cancel()
        panPoiJob = scope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val state = _uiState.value
            val enabledCats = state.panPoiCategories
            if (enabledCats.isEmpty()) {
                _uiState.update { it.copy(mapPanPois = emptyList()) }
                return@launch
            }

            val vehiclePos = state.vehiclePosition
            val queryCenter = focusCenter ?: vehiclePos
            val route = state.activeRoute
            val circleRadiusMeters = 25_000.0
            val corridorLateralMeters = 2_500.0

            val latDelta = circleRadiusMeters / 111_320.0
            val cosLat = kotlin.math.cos(Math.toRadians(queryCenter.latitude)).coerceAtLeast(0.2)
            val lonDelta = circleRadiusMeters / (111_320.0 * cosLat)
            val circleBounds = BoundingBox(
                southWest = GeoPoint(
                    (queryCenter.latitude - latDelta).coerceIn(-89.0, 89.0),
                    (queryCenter.longitude - lonDelta).coerceIn(-179.0, 179.0),
                ),
                northEast = GeoPoint(
                    (queryCenter.latitude + latDelta).coerceIn(-89.0, 89.0),
                    (queryCenter.longitude + lonDelta).coerceIn(-179.0, 179.0),
                ),
            )

            // Use the actual visible viewport bounds (clamped to 1..25 km) so zooming into a town
            // returns dense local POIs (restaurants, parking, fuel) right in view!
            val activeBounds = if (viewportBounds != null) {
                val halfLat = ((viewportBounds.northEast.latitude - viewportBounds.southWest.latitude) * 0.55)
                    .coerceIn(0.01, latDelta)
                val halfLon = ((viewportBounds.northEast.longitude - viewportBounds.southWest.longitude) * 0.55)
                    .coerceIn(0.014, lonDelta)
                val vcLat = (viewportBounds.southWest.latitude + viewportBounds.northEast.latitude) * 0.5
                val vcLon = (viewportBounds.southWest.longitude + viewportBounds.northEast.longitude) * 0.5
                BoundingBox(
                    southWest = GeoPoint((vcLat - halfLat).coerceIn(-89.0, 89.0), (vcLon - halfLon).coerceIn(-179.0, 179.0)),
                    northEast = GeoPoint((vcLat + halfLat).coerceIn(-89.0, 89.0), (vcLon + halfLon).coerceIn(-179.0, 179.0)),
                )
            } else {
                circleBounds
            }

            val collected = LinkedHashMap<String, Poi>()

            // 1. Offline + nearby POIs inside the 25 km circle radius around position
            val broadLocal = runCatching { poiRepository.search("", circleBounds, enabledCats) }
                .getOrElse { emptyList() }
            broadLocal.forEach { collected[it.id] = it }

            if (state.tomTomApiKey.isNotBlank() && lastViewportZoom >= 9.5) {
                // Query TomTom categorySearch in parallel for enabled POI categories inside the active viewport
                val catResults = coroutineScope {
                    enabledCats.map { cat ->
                        async(Dispatchers.IO) {
                            runCatching { poiRepository.search("", activeBounds, setOf(cat)) }
                                .getOrElse { emptyList() }
                        }
                    }.awaitAll()
                }
                catResults.forEach { hits -> hits.forEach { collected.putIfAbsent(it.id, it) } }
            }

            // 2. When a route is active (planning or navigating), also include POIs along the route corridor
            if (route != null && route.geometry.size >= 2) {
                state.allCorridorItems.forEach { item ->
                    val loc = item.location ?: return@forEach
                    val mappedCat = when (item.type) {
                        CorridorItemType.FUEL -> PoiCategory.FUEL
                        CorridorItemType.PARKING -> PoiCategory.PARKING
                        else -> null
                    }
                    if (mappedCat != null && mappedCat in enabledCats) {
                        collected.putIfAbsent(
                            "corr-poi-${item.id}",
                            Poi(
                                id = "corr-poi-${item.id}",
                                name = item.label,
                                category = mappedCat,
                                centroid = loc,
                            ),
                        )
                    }
                }

                if (state.tomTomApiKey.isNotBlank() &&
                    route.totalDistanceMeters >= 30_000.0 &&
                    lastViewportZoom >= 9.5
                ) {
                    // Horizon-aware corridor probe ahead of the car (not halfway to Oslo!)
                    val probeDistance = (state.demoProgressMeters + 45_000.0)
                        .coerceAtMost(route.totalDistanceMeters * 0.85)
                    val ahead = RouteGeometry.sampleAlongRoute(route, probeDistance).location
                    val aheadBounds = BoundingBox(
                        southWest = GeoPoint((ahead.latitude - 0.18).coerceIn(-89.0, 89.0), (ahead.longitude - 0.25).coerceIn(-179.0, 179.0)),
                        northEast = GeoPoint((ahead.latitude + 0.18).coerceIn(-89.0, 89.0), (ahead.longitude + 0.25).coerceIn(-179.0, 179.0)),
                    )
                    val aheadResults = coroutineScope {
                        enabledCats.take(4).map { cat ->
                            async(Dispatchers.IO) {
                                runCatching { poiRepository.search("", aheadBounds, setOf(cat)) }
                                    .getOrElse { emptyList() }
                            }
                        }.awaitAll()
                    }
                    aheadResults.forEach { hits -> hits.forEach { collected.putIfAbsent(it.id, it) } }
                }
            }

            // 3. Filter strictly to circle radius around position/viewport OR along active route corridor (off Main Thread)
            val filtered = withContext(Dispatchers.Default) {
                collected.values.filter { poi ->
                    if (poi.category !in enabledCats) return@filter false
                    val pt = poi.accessPoints.firstOrNull()?.location ?: poi.centroid
                    val inPosCircle = RouteGeometry.distanceMeters(vehiclePos, pt) <= circleRadiusMeters ||
                        RouteGeometry.distanceMeters(queryCenter, pt) <= circleRadiusMeters
                    val onCorridor = route != null &&
                        route.geometry.size >= 2 &&
                        RouteGeometry.projectOntoRoute(route, pt).crossTrackMeters <= corridorLateralMeters
                    inPosCircle || onCorridor
                }
            }

            onLogEvent(
                "POIS_LOADED",
                mapOf(
                    "count" to filtered.size,
                    "source" to if (state.tomTomApiKey.isNotBlank()) "TOMTOM+LOCAL" else "LOCAL_ONLY",
                    "categories" to enabledCats.joinToString(",") { it.name },
                ),
            )
            _uiState.update { it.copy(mapPanPois = filtered) }
        }
    }

    private fun applyStoredCrossingDepartures(
        routeId: String,
        items: List<CorridorTimelineItem>,
    ): List<CorridorTimelineItem> {
        if (crossingDepartureByRouteItem.isEmpty()) return items
        return items.map { item ->
            val depText = crossingDepartureByRouteItem[routeId to item.id] ?: return@map item
            val existing = item.details
            if (existing != null && existing.startsWith(depText)) {
                item
            } else {
                item.copy(details = listOfNotNull(depText, existing).joinToString(" • "))
            }
        }
    }

    private fun rebuildCorridorForCurrentState(incidents: List<TrafficIncident>? = null) {
        _uiState.update { state ->
            val activeIncidents = incidents ?: state.activeTrafficIncidents
            val route = state.activeRoute ?: return@update state.copy(activeTrafficIncidents = activeIncidents)
            val projected = applyStoredCrossingDepartures(
                routeId = route.id,
                items = corridorProjector.projectOntoRoute(
                    route = route,
                    landmarks = landmarksForRoute(route),
                    trafficIncidents = activeIncidents,
                    proximityPreset = state.corridorProximity,
                    waypoints = waypointPairs(state.intermediateWaypoints, state.intermediateWaypointLabels),
                ),
            )
            val updatedSelected = state.selectedCorridorItem?.let { sel ->
                projected.firstOrNull { it.id == sel.id } ?: sel
            }
            state.copy(
                activeTrafficIncidents = activeIncidents,
                allCorridorItems = projected,
                selectedCorridorItem = updatedSelected,
            )
        }
    }

    private fun landmarksForRoute(route: Route): List<CorridorLandmark> =
        if (route.id.startsWith("valhalla-")) {
            // Real Valhalla routes supply borders, tunnels, tolls, ferries, and car trains dynamically
            // from the OSM road graph. Keep only local fuel/parking landmarks so fake parallel borders
            // (e.g. CH↔LI next to the Swiss A13) never appear on the Route Bar.
            corridorLandmarks.filter {
                it.type == CorridorItemType.FUEL || it.type == CorridorItemType.PARKING
            }
        } else {
            corridorLandmarks
        }

    private fun waypointPairs(
        waypoints: List<GeoPoint>,
        labels: List<String>,
    ): List<Pair<GeoPoint, String>> = waypoints.mapIndexed { idx, pt ->
        pt to (labels.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: "Waypoint ${idx + 1}")
    }

    private fun effectiveCorridorTypes(state: NavigationUiState): Set<CorridorItemType> {
        val types = state.enabledCorridorTypes.toMutableSet()
        types += CorridorItemType.WAYPOINT
        if (PoiCategory.FUEL !in state.panPoiCategories) types.remove(CorridorItemType.FUEL)
        if (PoiCategory.PARKING !in state.panPoiCategories &&
            PoiCategory.REST_AREA !in state.panPoiCategories &&
            PoiCategory.CAMPING !in state.panPoiCategories
        ) {
            types.remove(CorridorItemType.PARKING)
        }
        return types
    }

    fun downloadRegionPack(packId: String) {
        onLogEvent("PACK_DOWNLOAD_START", mapOf("packId" to packId))
        scope.launch { offlinePackManager.downloadPack(packId) }
    }

    fun pauseRegionPack(packId: String) {
        onLogEvent("PACK_PAUSED", mapOf("packId" to packId))
        scope.launch { offlinePackManager.pausePack(packId) }
    }

    fun resumeAllPausedPacks() {
        onLogEvent("PACK_RESUME_ALL", emptyMap())
        scope.launch { offlinePackManager.resumeAllPaused() }
    }

    fun deleteRegionPack(packId: String) {
        onLogEvent("PACK_DELETED", mapOf("packId" to packId))
        scope.launch { offlinePackManager.deletePack(packId) }
    }

    fun downloadRoutingPack(packId: String) {
        onLogEvent("ROUTING_PACK_DOWNLOAD_START", mapOf("packId" to packId))
        scope.launch { routingPackManager.downloadRoutingPack(packId) }
    }

    fun pauseRoutingPack(packId: String) {
        onLogEvent("ROUTING_PACK_PAUSED", mapOf("packId" to packId))
        scope.launch { routingPackManager.pauseRoutingPack(packId) }
    }

    fun resumeAllPausedRoutingPacks() {
        onLogEvent("ROUTING_PACK_RESUME_ALL", emptyMap())
        scope.launch { routingPackManager.resumeAllPausedRoutingPacks() }
    }

    fun deleteRoutingPack(packId: String) {
        onLogEvent("ROUTING_PACK_DELETED", mapOf("packId" to packId))
        scope.launch { routingPackManager.deleteRoutingPack(packId) }
    }

    fun openOfflineRoutingPacks() {
        _uiState.update {
            it.copy(
                activePanel = NavPanel.PACKS,
                preferredPacksTab = 1,
                offlineRoutingMissingPackHint = null,
            )
        }
    }

    fun selectPacksTab(tabIndex: Int) {
        _uiState.update { it.copy(preferredPacksTab = tabIndex.coerceIn(0, 1)) }
    }

    fun dismissOfflineRoutingMissingBanner() {
        _uiState.update { it.copy(offlineRoutingMissingPackHint = null) }
    }

    fun retryCurrentRouteOnline() {
        val state = _uiState.value
        val dest = state.destination ?: lastRequestedDestination ?: return
        val waypoints = if (state.destination != null) state.intermediateWaypoints else lastRequestedIntermediateWaypoints
        val label = state.destinationLabel ?: lastRequestedLabel
        calculateRouteTo(
            destination = dest,
            intermediateWaypoints = waypoints,
            label = label,
            autoStartDemo = state.isDemoDriving,
            autoStartLiveNavi = state.isLiveDrivingActive,
        )
    }

    /**
     * Explicit Google-Maps-style Start button: accepts the planned route, closes preview panels,
     * enables turn-by-turn voice & banner guidance, and snaps to the 3D heading-up driving camera.
     */
    fun startLiveNavigation() {
        val state = _uiState.value
        val route = state.activeRoute ?: return
        // If user planned a custom A→B route starting > 500 m away from their real GPS position,
        // ask cleanly whether to drive My Location -> A -> B or My Location -> B!
        val gps = state.lastKnownGnssLocation
        if (state.isCustomStartOrigin && gps != null && RouteGeometry.distanceMeters(gps, state.origin) > 500.0) {
            _uiState.update { it.copy(pendingCustomStartLiveNavConfirm = true) }
            return
        }
        startLiveNavigationConfirmed()
    }

    fun confirmLiveNavigationPrependingGps() {
        val state = _uiState.value
        val gps = state.lastKnownGnssLocation ?: return startLiveNavigationConfirmed()
        val dest = state.destination ?: return dismissCustomStartLiveNavConfirm()
        val customPointA = state.origin
        val customPointALabel = state.originLabel?.takeIf { it.isNotBlank() } ?: "Start A"
        val updatedWps = listOf(customPointA) + state.intermediateWaypoints
        val updatedLabels = listOf(customPointALabel) + state.intermediateWaypointLabels
        _uiState.update {
            it.copy(
                origin = gps,
                originLabel = null,
                isCustomStartOrigin = false,
                vehiclePosition = gps,
                intermediateWaypoints = updatedWps,
                intermediateWaypointLabels = updatedLabels,
                pendingCustomStartLiveNavConfirm = false,
                activePanel = NavPanel.NONE,
            )
        }
        calculateRouteTo(
            destination = dest,
            intermediateWaypoints = updatedWps,
            label = state.destinationLabel,
            autoStartLiveNavi = true,
        )
    }

    fun confirmLiveNavigationReplacingStartWithGps() {
        val state = _uiState.value
        val gps = state.lastKnownGnssLocation ?: return startLiveNavigationConfirmed()
        val dest = state.destination ?: return dismissCustomStartLiveNavConfirm()
        _uiState.update {
            it.copy(
                origin = gps,
                originLabel = null,
                isCustomStartOrigin = false,
                vehiclePosition = gps,
                pendingCustomStartLiveNavConfirm = false,
                activePanel = NavPanel.NONE,
            )
        }
        calculateRouteTo(
            destination = dest,
            intermediateWaypoints = state.intermediateWaypoints,
            label = state.destinationLabel,
            autoStartLiveNavi = true,
        )
    }

    fun dismissCustomStartLiveNavConfirm() {
        _uiState.update { it.copy(pendingCustomStartLiveNavConfirm = false) }
    }

    private fun startLiveNavigationConfirmed() {
        val state = _uiState.value
        val route = state.activeRoute ?: return
        simulator.stop()
        guidanceArbiter.reset()
        offRouteDetector.reset()
        motionSmoother.reset()
        outlierFilter.reset()
        bearingStabilizer.reset()
        waypointTracker.reset()
        onLogEvent("NAVI_START", mapOf("routeId" to route.id, "distM" to route.totalDistanceMeters.toInt()))
        _uiState.update {
            it.copy(
                isLiveDrivingActive = true,
                isDemoDriving = false,
                isCameraFollowing = true,
                cameraMode = CameraMode.THREE_D,
                activePanel = NavPanel.NONE,
                pendingCustomStartLiveNavConfirm = false,
                selectedCorridorItem = null,
                selectedCorridorOpenedFromOverview = false,
                cameraFocusBounds = emptyList(),
                cameraCenterRequestId = it.cameraCenterRequestId + 1L,
                statusBanner = "Navigation started",
            )
        }
        startSmoothMotionTicker()
        persistCurrentState()
    }

    /**
     * Exits live navigation back to Route Planning / Preview mode (silences guidance & flattens to 2D).
     */
    fun stopLiveNavigation() {
        val state = _uiState.value
        val route = state.activeRoute ?: return
        stopSmoothMotionTicker()
        motionSmoother.reset()
        guidanceArbiter.reset()
        offRouteDetector.reset()
        val overviewBounds = buildList {
            addAll(route.geometry)
            state.alternativeRoutes.forEach { addAll(it.geometry) }
        }
        val mid = RouteGeometry.sampleAlongRoute(route, route.totalDistanceMeters * 0.5).location
        onLogEvent("NAVI_STOP", mapOf("routeId" to route.id))
        _uiState.update {
            it.copy(
                isLiveDrivingActive = false,
                activeInstruction = null,
                isCameraFollowing = false,
                cameraMode = CameraMode.TWO_D,
                cameraFocusPoint = mid,
                cameraFocusBounds = overviewBounds,
                cameraFocusRequestId = it.cameraFocusRequestId + 1L,
                statusBanner = "Route preview mode",
            )
        }
        persistCurrentState()
    }

    fun toggleDemoDrive() {
        val state = _uiState.value
        val route = state.activeRoute ?: return
        if (simulator.isPlaying.value) {
            simulator.stop()
            _uiState.update { it.copy(activeInstruction = null, currentSpeedKmh = 0) }
        } else {
            if (simulator.playbackState.value == null) {
                simulator.loadRoute(route, state.demoProgressMeters)
            }
            guidanceArbiter.reset()
            offRouteDetector.reset()
            waypointTracker.reset()
            stopSmoothMotionTicker()
            motionSmoother.reset()
            simulator.setSpeedMultiplier(state.demoSpeedMultiplier)
            simulator.start()
            _uiState.update {
                it.copy(
                    isLiveDrivingActive = false,
                    isCameraFollowing = true,
                    cameraMode = CameraMode.THREE_D,
                    activePanel = NavPanel.NONE,
                    selectedCorridorItem = null,
                    selectedCorridorOpenedFromOverview = false,
                    cameraFocusBounds = emptyList(),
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
        stopSmoothMotionTicker()
        motionSmoother.reset()
        detourCountdownJob?.cancel()
        trafficJob?.cancel()
        elevationJob?.cancel()
        reverseGeocodeJob?.cancel()
        recentOffRouteRerouteMs.clear()
        simulator.clear()
        guidanceArbiter.reset()
        onStopSpeech()
        offRouteDetector.reset()
        outlierFilter.reset()
        bearingStabilizer.reset()
        waypointTracker.reset()
        autoAvoidedClosureIds.clear()
        autoClosureRerouteAttempts = 0
        autoAvoidedCrossingKeys.clear()
        autoCrossingRerouteAttempts = 0
        crossingDepartureByRouteItem.clear()
        autoEvaluatedTrafficJamIds.clear()
        trafficDetourEvalJob?.cancel()
        bannerDismissJob?.cancel()
        lastPersistedProgressMeters = 0.0
        _uiState.update { state ->
            state.copy(
                origin = state.lastKnownGnssLocation ?: state.origin,
                originLabel = null,
                isCustomStartOrigin = false,
                pendingCustomStartLiveNavConfirm = false,
                destination = null,
                destinationLabel = null,
                intermediateWaypoints = emptyList(),
                intermediateWaypointLabels = emptyList(),
                nextWaypointRouteDistanceMeters = null,
                pendingMapTap = null,
                pendingMapTapLabel = null,
                pendingMapTapPoi = null,
                pendingMapTapSavedPlace = null,
                activeRoute = null,
                alternativeRoutes = emptyList(),
                plannedRouteSlots = emptyList(),
                routingEngineSource = null,
                offlineRoutingMissingPackHint = null,
                allCorridorItems = emptyList(),
                selectedCorridorItem = null,
                selectedCorridorOpenedFromOverview = false,
                avoidedRouteSections = emptyList(),
                activeTrafficIncidents = emptyList(),
                isRefreshingTraffic = false,
                liveTrafficSummary = null,
                detourProposal = null,
                elevationProfile = null,
                destinationWeather = null,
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
                isLiveDrivingActive = false,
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

    fun setRouteOptimization(
        optimization: RouteOptimization,
        recalculateImmediately: Boolean = false,
    ) {
        if (_uiState.value.routeOptimization == optimization) return
        _uiState.update {
            it.copy(
                routeOptimization = optimization,
                hasPendingRouteSettings = !recalculateImmediately && it.destination != null,
            )
        }
        persistCurrentState()
        if (recalculateImmediately) {
            val state = _uiState.value
            val dest = state.destination ?: return
            calculateRouteTo(
                destination = dest,
                intermediateWaypoints = state.intermediateWaypoints,
                label = state.destinationLabel,
                autoStartDemo = state.isDemoDriving,
                autoStartLiveNavi = state.isLiveDrivingActive,
            )
        }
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

    /**
     * Atomically applies all changes confirmed on the final Settings OK button.
     * Triggers at most one persistence write, one POI/corridor refresh, and one route recalculation.
     */
    fun applySettingsDraft(draft: SettingsDraft) {
        val before = _uiState.value
        val baseDraft = before.toSettingsDraft()
        val trimmedTomTom = draft.tomTomApiKey.trim()
        val trimmedMapTiler = draft.mapTilerApiKey.trim()
        val normalized = draft.copy(
            tomTomApiKey = trimmedTomTom,
            mapTilerApiKey = trimmedMapTiler,
        )

        val routingChanged = normalized.affectsRouting(baseDraft)
        val styleChanged = normalized.mapTheme != before.mapTheme ||
            normalized.preferredProvider != before.preferredProvider ||
            trimmedMapTiler != before.mapTilerApiKey
        val poisChanged = normalized.panPoiCategories != before.panPoiCategories ||
            trimmedTomTom != before.tomTomApiKey
        val corridorChanged = normalized.corridorProximity != before.corridorProximity ||
            normalized.corridorLookaheadMeters != before.corridorLookaheadMeters ||
            normalized.enabledCorridorTypes != before.enabledCorridorTypes ||
            normalized.panPoiCategories != before.panPoiCategories
        val tomTomKeyChanged = trimmedTomTom != before.tomTomApiKey

        val nextChain = if (styleChanged) {
            resolveChain(normalized.mapTheme, normalized.preferredProvider, trimmedMapTiler)
        } else {
            null
        }

        val banner = when {
            tomTomKeyChanged && trimmedTomTom.isNotBlank() -> "Settings applied • TomTom Live active"
            tomTomKeyChanged -> "Settings applied • TomTom key cleared"
            routingChanged && before.destination != null -> "Settings applied — recalculating route..."
            normalized.changeCountFrom(baseDraft) > 0 -> "Settings applied"
            else -> before.statusBanner
        }

        _uiState.update { state ->
            state.copy(
                vehicleProfile = normalized.vehicleProfile,
                carProfile = normalized.carProfile,
                camperProfile = normalized.camperProfile,
                routeOptimization = normalized.routeOptimization,
                tollHandling = normalized.tollHandling,
                countryTollOverrides = normalized.countryTollOverrides,
                panPoiCategories = normalized.panPoiCategories,
                enabledCorridorTypes = normalized.enabledCorridorTypes,
                corridorProximity = normalized.corridorProximity,
                corridorLookaheadMeters = normalized.corridorLookaheadMeters,
                mapTheme = normalized.mapTheme,
                preferredProvider = normalized.preferredProvider,
                terrainHillshadeEnabled = normalized.terrainHillshadeEnabled,
                autoZoomEnabled = normalized.autoZoomEnabled,
                voiceGuidanceMode = normalized.voiceGuidanceMode,
                tomTomApiKey = trimmedTomTom,
                mapTilerApiKey = trimmedMapTiler,
                activeStyle = nextChain?.first() ?: state.activeStyle,
                styleFallbackIndex = if (nextChain != null) 0 else state.styleFallbackIndex,
                hasPendingRouteSettings = false,
                activePanel = NavPanel.NONE,
                statusBanner = banner,
            )
        }

        persistCurrentState()

        if (corridorChanged && !routingChanged) {
            rebuildCorridorForCurrentState()
        }

        if (poisChanged) {
            refreshPanPois()
        }

        if (tomTomKeyChanged) {
            lastViewportTrafficCenter = null
            lastViewportTrafficFetchedAtMs = 0L
            if (trimmedTomTom.isNotBlank()) {
                val route = _uiState.value.activeRoute
                if (route != null) {
                    startLiveTrafficObservation(route)
                } else {
                    refreshLiveTraffic()
                }
                val c = _uiState.value.vehiclePosition
                onMapViewportIdle(
                    bounds = BoundingBox(
                        southWest = GeoPoint((c.latitude - 0.25).coerceIn(-89.0, 89.0), (c.longitude - 0.35).coerceIn(-179.0, 179.0)),
                        northEast = GeoPoint((c.latitude + 0.25).coerceIn(-89.0, 89.0), (c.longitude + 0.35).coerceIn(-179.0, 179.0)),
                    ),
                    zoom = 12.0,
                )
            } else {
                trafficJob?.cancel()
                viewportTrafficJob?.cancel()
                _uiState.update {
                    it.copy(
                        viewportTrafficIncidents = emptyList(),
                        selectedMapIncident = null,
                        liveTrafficSummary = null,
                        isRefreshingTraffic = false,
                    )
                }
            }
        }

        val dest = before.destination
        if (routingChanged && dest != null) {
            calculateRouteTo(
                destination = dest,
                intermediateWaypoints = before.intermediateWaypoints,
                label = before.destinationLabel,
                autoStartDemo = before.isDemoDriving,
                autoStartLiveNavi = before.isLiveDrivingActive,
            )
        }
    }

    fun setCorridorLookaheadMeters(lookaheadMeters: Double) {
        _uiState.update { state ->
            state.copy(corridorLookaheadMeters = lookaheadMeters)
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
            state.copy(enabledCorridorTypes = nextTypes)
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

    fun toggleCameraMode() {
        _uiState.update { state ->
            val nextMode = if (state.cameraMode == CameraMode.THREE_D) {
                CameraMode.TWO_D
            } else {
                CameraMode.THREE_D
            }
            state.copy(
                cameraMode = nextMode,
                cameraModeToggleRequestId = state.cameraModeToggleRequestId + 1L,
            )
        }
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

    fun setTomTomApiKey(apiKey: String) {
        val trimmed = apiKey.trim()
        _uiState.update {
            it.copy(
                tomTomApiKey = trimmed,
                statusBanner = if (trimmed.isNotBlank()) {
                    "TomTom key saved — live traffic & POIs active"
                } else {
                    "TomTom key cleared"
                },
            )
        }
        persistCurrentState()
        val activeRoute = _uiState.value.activeRoute
        lastViewportTrafficCenter = null
        lastViewportTrafficFetchedAtMs = 0L
        if (trimmed.isNotBlank()) {
            if (activeRoute != null) {
                startLiveTrafficObservation(activeRoute)
            } else {
                refreshLiveTraffic()
            }
            refreshPanPois()
            val c = _uiState.value.vehiclePosition
            onMapViewportIdle(
                bounds = BoundingBox(
                    southWest = GeoPoint((c.latitude - 0.25).coerceIn(-89.0, 89.0), (c.longitude - 0.35).coerceIn(-179.0, 179.0)),
                    northEast = GeoPoint((c.latitude + 0.25).coerceIn(-89.0, 89.0), (c.longitude + 0.35).coerceIn(-179.0, 179.0)),
                ),
                zoom = 12.0,
            )
        } else {
            trafficJob?.cancel()
            viewportTrafficJob?.cancel()
            _uiState.update {
                it.copy(
                    viewportTrafficIncidents = emptyList(),
                    selectedMapIncident = null,
                    liveTrafficSummary = null,
                    isRefreshingTraffic = false,
                )
            }
        }
    }

    fun onStyleLoadFailed() {
        val state = _uiState.value
        val chain = resolveChain(state.mapTheme, state.preferredProvider, state.mapTilerApiKey)
        val nextIndex = state.styleFallbackIndex + 1
        if (nextIndex < chain.size) {
            val fallback = chain[nextIndex]
            onLogEvent(
                "MAP_STYLE_FAILED",
                mapOf(
                    "failedStyle" to state.activeStyle.displayName,
                    "fallbackStyle" to fallback.displayName,
                    "fallbackIndex" to nextIndex,
                ),
            )
            _uiState.update {
                it.copy(
                    activeStyle = fallback,
                    styleFallbackIndex = nextIndex,
                    statusBanner = "Switched to fallback: ${fallback.displayName}",
                )
            }
        } else {
            onLogEvent(
                "MAP_DATA_UNAVAILABLE",
                mapOf(
                    "failedStyle" to state.activeStyle.displayName,
                    "fallback" to "NONE_EXHAUSTED",
                ),
            )
            _uiState.update {
                it.copy(statusBanner = "Map tiles unavailable (offline / no cached pack)")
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

    fun focusOnCorridorItem(
        item: CorridorTimelineItem,
        openedFromOverview: Boolean = false,
    ) {
        val state = _uiState.value
        val route = state.activeRoute
        val stretchPoints = if (route != null && item.lengthMeters > 0.0) {
            RouteGeometry.slicePolyline(route, item.routeDistanceMeters, item.lengthMeters)
        } else {
            emptyList()
        }
        val target = if (route != null) {
            RouteGeometry.midpointOfStretch(route, item)
        } else {
            item.location
        } ?: return

        _uiState.update {
            it.copy(
                isCameraFollowing = false,
                selectedCorridorItem = item,
                selectedCorridorOpenedFromOverview = openedFromOverview,
                selectedMapIncident = null,
                activePanel = if (openedFromOverview) NavPanel.NONE else it.activePanel,
                cameraFocusPoint = target,
                cameraFocusBounds = stretchPoints,
                cameraFocusRequestId = it.cameraFocusRequestId + 1L,
            )
        }
    }

    fun dismissSelectedCorridorItem() {
        _uiState.update {
            it.copy(
                selectedCorridorItem = null,
                selectedCorridorOpenedFromOverview = false,
                cameraFocusBounds = emptyList(),
            )
        }
    }

    fun returnToRouteOverview() {
        _uiState.update {
            it.copy(
                selectedCorridorItem = null,
                selectedCorridorOpenedFromOverview = false,
                cameraFocusBounds = emptyList(),
                activePanel = NavPanel.ROUTE,
            )
        }
    }

    /**
     * Avoids ONLY the currently selected toll stretch, car train, ferry, or tunnel by sampling
     * exclusion points along that specific stretch and recalculating the route around it.
     */
    fun avoidSelectedCorridorItem() {
        val state = _uiState.value
        val item = state.selectedCorridorItem ?: return
        val route = state.activeRoute ?: return
        val dest = state.destination ?: return
        val samplePoints = RouteGeometry.avoidanceSamplePoints(route, item, maxSamples = 3)
        if (samplePoints.isEmpty()) return

        val avoided = AvoidedRouteSection(
            id = item.id,
            label = item.label,
            type = item.type,
            excludePoints = samplePoints,
        )
        val updatedAvoided = (state.avoidedRouteSections.filterNot { it.id == avoided.id } + avoided)
        val wasPlaying = state.isDemoDriving
        onLogEvent(
            "AVOID_SECTION",
            mapOf("type" to item.type.name, "label" to item.label, "points" to samplePoints.size),
        )
        _uiState.update {
            it.copy(
                avoidedRouteSections = updatedAvoided,
                selectedCorridorItem = null,
                selectedCorridorOpenedFromOverview = false,
                cameraFocusBounds = emptyList(),
                statusBanner = "Avoiding ${item.label}...",
            )
        }
        calculateRouteTo(
            destination = dest,
            intermediateWaypoints = state.intermediateWaypoints,
            label = state.destinationLabel,
            autoStartDemo = wasPlaying,
        )
    }

    fun removeAvoidedSection(sectionId: String) {
        val state = _uiState.value
        val dest = state.destination ?: return
        val updated = state.avoidedRouteSections.filterNot { it.id == sectionId }
        val wasPlaying = state.isDemoDriving
        _uiState.update {
            it.copy(
                avoidedRouteSections = updated,
                statusBanner = "Restored route section — recalculating...",
            )
        }
        calculateRouteTo(
            destination = dest,
            intermediateWaypoints = state.intermediateWaypoints,
            label = state.destinationLabel,
            autoStartDemo = wasPlaying,
        )
    }

    fun clearAvoidedSections() {
        val state = _uiState.value
        val dest = state.destination ?: return
        if (state.avoidedRouteSections.isEmpty()) return
        val wasPlaying = state.isDemoDriving
        _uiState.update {
            it.copy(
                avoidedRouteSections = emptyList(),
                statusBanner = "Cleared avoided sections — recalculating...",
            )
        }
        calculateRouteTo(
            destination = dest,
            intermediateWaypoints = state.intermediateWaypoints,
            label = state.destinationLabel,
            autoStartDemo = wasPlaying,
        )
    }

    fun addSelectedCorridorItemAsStop() {
        val state = _uiState.value
        val item = state.selectedCorridorItem ?: return
        val point = item.location
            ?: state.activeRoute?.let { RouteGeometry.sampleAlongRoute(it, item.routeDistanceMeters).location }
            ?: return
        val dest = state.destination ?: return
        val updatedStops = state.intermediateWaypoints + point
        val updatedLabels = state.intermediateWaypointLabels + item.label.ifBlank { "Waypoint ${updatedStops.size}" }
        _uiState.update {
            it.copy(
                selectedCorridorItem = null,
                intermediateWaypointLabels = updatedLabels,
            )
        }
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
                selectedMapIncident = null,
                previewedSearchPoi = null,
                cameraCenterRequestId = it.cameraCenterRequestId + 1L,
            )
        }
    }

    /**
     * Fits the entire active route (plus visible alternatives) cleanly inside the map viewport.
     */
    fun centerEntireRoute() {
        val state = _uiState.value
        val route = state.activeRoute ?: return
        if (route.geometry.isEmpty()) return
        val boundsPoints = buildList {
            addAll(route.geometry)
            if (!state.isActivelyNavigating) {
                state.alternativeRoutes.forEach { addAll(it.geometry) }
            }
        }
        val mid = RouteGeometry.sampleAlongRoute(route, route.totalDistanceMeters * 0.5).location
        _uiState.update {
            it.copy(
                isCameraFollowing = false,
                cameraMode = CameraMode.TWO_D,
                selectedCorridorItem = null,
                selectedMapIncident = null,
                cameraFocusPoint = mid,
                cameraFocusBounds = boundsPoints,
                cameraFocusRequestId = it.cameraFocusRequestId + 1L,
            )
        }
    }

    private fun notifyGpsSourceTransition(previous: PositionSource, current: PositionSource) {
        if (previous == current) return
        if (previous == PositionSource.GNSS && current != PositionSource.GNSS) {
            showTransientBanner("GPS lost — Dead Reckoning", durationMs = 4_500L)
            onLogEvent("GPS_LOST", mapOf("source" to current.name))
        } else if (previous != PositionSource.GNSS && current == PositionSource.GNSS) {
            showTransientBanner("GPS signal regained", durationMs = 3_500L)
            onLogEvent("GPS_REGAINED", emptyMap())
        }
    }

    private fun showTransientBanner(message: String, durationMs: Long = 4_500L) {
        bannerDismissJob?.cancel()
        _uiState.update { it.copy(statusBanner = message) }
        bannerDismissJob = scope.launch {
            delay(durationMs)
            _uiState.update { cur ->
                if (cur.statusBanner == message) cur.copy(statusBanner = null) else cur
            }
        }
    }

    fun dismissBanner() {
        bannerDismissJob?.cancel()
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun telemetrySnapshot(): Map<String, Any?> {
        val s = _uiState.value
        return mapOf(
            "lat" to s.vehiclePosition.latitude,
            "lon" to s.vehiclePosition.longitude,
            "speedKmh" to s.currentSpeedKmh,
            "posSource" to s.positionSource.name,
            "is3d" to (s.isActivelyNavigating && s.isCameraFollowing),
            "demo" to s.isDemoDriving,
            "routeId" to s.activeRoute?.id,
        )
    }

    fun dispose() {
        stopSmoothMotionTicker()
        motionSmoother.reset()
        detourCountdownJob?.cancel()
        trafficJob?.cancel()
        viewportTrafficJob?.cancel()
        panPoiJob?.cancel()
        reverseGeocodeJob?.cancel()
        simulator.stop()
        persistCurrentState()
    }

    private fun hasLocalOfflineMapTiles(packs: List<RegionPackStatus>): Boolean =
        packs.any { status ->
            when (val s = status.state) {
                is PackDownloadState.Installed -> true
                is PackDownloadState.Paused -> s.progressPercent > 0
                else -> false
            }
        }

    private fun resolveChain(
        theme: MapThemeMode,
        preferredProvider: MapProviderId,
        apiKey: String,
        isOffline: Boolean = _uiState.value.isNetworkOffline,
        hasOfflineMapTiles: Boolean = hasLocalOfflineMapTiles(_uiState.value.offlinePacks),
    ): List<MapStyleSpec> = if (isOffline && hasOfflineMapTiles) {
        styleProvider.fallbackChain(
            theme = theme,
            isNightNow = isLocalNightHour(),
            preferredProvider = MapProviderId.OFFLINE_PACK,
            mapTilerApiKey = apiKey.takeIf { it.isNotBlank() },
            offlineStyleUri = DefaultMapStyleProvider.OPEN_FREE_MAP_DAY_STYLE,
        )
    } else {
        styleProvider.fallbackChain(
            theme = theme,
            isNightNow = isLocalNightHour(),
            preferredProvider = preferredProvider,
            mapTilerApiKey = apiKey.takeIf { it.isNotBlank() },
        )
    }

    private fun isLocalNightHour(): Boolean {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return hour < 6 || hour >= 20
    }

    fun exportSettingsToJson(): String {
        val snapshot = buildCurrentSessionSnapshot(_uiState.value)
        val json = SettingsBackupCodec.encode(snapshot, logbookTracker.logbook)
        showTransientBanner("Settings & Driver Logbook exported to clipboard", durationMs = 3_500L)
        onLogEvent("SETTINGS_EXPORTED", mapOf("savedPlaces" to snapshot.savedPlaces.size))
        return json
    }

    fun exportLogbookToJson(): String {
        val json = DriverLogbookCodec.encodeToString(logbookTracker.logbook)
        showTransientBanner("Driver Logbook (${logbookTracker.logbook.shareCode}) copied", durationMs = 3_500L)
        return json
    }

    fun importLogbookFromJson(rawJson: String?): Boolean {
        val decoded = DriverLogbookCodec.decodeFromString(rawJson)
        if (decoded == null) {
            showTransientBanner("No valid Veyo Logbook found in clipboard", durationMs = 4_000L)
            return false
        }
        val merged = logbookTracker.logbook.mergeWith(decoded)
        logbookTracker.replaceLogbook(merged)
        persistLogbookAsync(merged)
        _uiState.update { it.copy(driverLogbook = merged) }
        showTransientBanner(
            "Merged logbook from ${decoded.shareCode} (${merged.badgeEvents.size} badges)",
            durationMs = 4_000L,
        )
        return true
    }

    fun updateDriverShareCode(rawCode: String): Boolean {
        val normalized = rawCode.trim().uppercase()
        if (!DriverShareCodeGenerator.isValid(normalized)) {
            showTransientBanner("Code must match VEYO-ABCDE", durationMs = 3_500L)
            return false
        }
        val updated = logbookTracker.setShareCode(normalized, clockMs())
        persistLogbookAsync(updated)
        _uiState.update { it.copy(driverLogbook = updated) }
        showTransientBanner("Share code updated to $normalized", durationMs = 3_000L)
        return true
    }

    fun dismissBadgeUnlockToast() {
        val next = pendingBadgeToastQueue.removeFirstOrNull()
        _uiState.update { it.copy(activeBadgeUnlockToast = next) }
    }

    fun dismissLogbookMoment() {
        val next = pendingLogbookMomentQueue.removeFirstOrNull()
        _uiState.update { it.copy(activeLogbookMoment = next) }
    }

    fun openBadgeFromUnlockToast(badgeId: BadgeId) {
        pendingBadgeToastQueue.clear()
        _uiState.update {
            it.copy(
                activeBadgeUnlockToast = null,
                pendingLogbookBadgeHighlight = badgeId,
                activePanel = NavPanel.SETTINGS,
            )
        }
    }

    fun consumePendingLogbookBadgeHighlight() {
        _uiState.update { it.copy(pendingLogbookBadgeHighlight = null) }
    }

    private fun recordRealDriveLogbookTick(
        position: FusedPosition,
        isActivelyNavigating: Boolean,
        alongTrackMeters: Double?,
        isDeadReckoning: Boolean,
        instruction: TurnInstruction?,
    ) {
        val state = _uiState.value
        val activeTunnel = if (alongTrackMeters != null) {
            state.allCorridorItems.firstOrNull { item ->
                item.type == CorridorItemType.TUNNEL &&
                    alongTrackMeters >= (item.routeDistanceMeters - 80.0) &&
                    alongTrackMeters <= (item.routeDistanceMeters + item.lengthMeters + 80.0)
            }
        } else {
            null
        }
        val isInTunnel = isDeadReckoning || activeTunnel != null
        val roundaboutStepId = if (
            isActivelyNavigating &&
            instruction?.maneuver == ManeuverType.ROUNDABOUT_ENTER &&
            instruction.distanceToManeuverMeters <= 60.0
        ) {
            instruction.id
        } else {
            null
        }

        val tick = logbookTracker.onRealPosition(
            position = position,
            vehicleType = state.vehicleProfile.type,
            isActivelyNavigating = isActivelyNavigating,
            isInTunnel = isInTunnel,
            tunnelLabel = activeTunnel?.label,
            weather = state.originWeather,
            localHourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
            activeRoundaboutStepId = roundaboutStepId,
        )
        applyLogbookResult(
            result = tick,
            forcePersist = tick.newlyUnlockedBadges.isNotEmpty() || tick.moments.isNotEmpty(),
        )

        // Detect crossing a Car Train or Ferry along the active corridor
        if (alongTrackMeters != null) {
            val crossing = state.allCorridorItems.firstOrNull { item ->
                (item.type == CorridorItemType.CAR_TRAIN || item.type == CorridorItemType.FERRY) &&
                    kotlin.math.abs(alongTrackMeters - item.routeDistanceMeters) <= 250.0
            }
            if (crossing != null) {
                val crossTick = logbookTracker.onCarTrainOrFerryCrossing(
                    crossingId = crossing.id,
                    label = crossing.label,
                    location = position.location,
                    vehicleType = state.vehicleProfile.type,
                    nowEpochMs = position.timestampEpochMs,
                )
                applyLogbookResult(crossTick, forcePersist = crossTick.dirty)
            }
        }
    }

    private fun applyLogbookResult(
        result: com.veyo.nav.domain.model.LogbookTickResult,
        forcePersist: Boolean,
    ) {
        if (!result.dirty && result.newlyUnlockedBadges.isEmpty() && result.moments.isEmpty()) return
        val now = clockMs()
        if (result.newlyUnlockedBadges.isNotEmpty()) {
            for (ev in result.newlyUnlockedBadges) {
                onLogEvent("BADGE_UNLOCKED", mapOf("badge" to ev.badgeId.name, "place" to ev.placeLabel))
                pendingBadgeToastQueue.addLast(ev)
            }
        }
        if (result.moments.isNotEmpty()) {
            for (m in result.moments) {
                // Cap queue so rapid sequences never pile up stale pills
                if (pendingLogbookMomentQueue.size < 4) {
                    pendingLogbookMomentQueue.addLast(m)
                }
            }
        }
        _uiState.update { cur ->
            val nextToast = cur.activeBadgeUnlockToast ?: pendingBadgeToastQueue.removeFirstOrNull()
            val nextMoment = cur.activeLogbookMoment ?: pendingLogbookMomentQueue.removeFirstOrNull()
            cur.copy(
                driverLogbook = result.logbook,
                activeBadgeUnlockToast = nextToast,
                activeLogbookMoment = nextMoment,
            )
        }
        if (forcePersist || (now - lastLogbookPersistMs) >= 15_000L) {
            lastLogbookPersistMs = now
            persistLogbookAsync(result.logbook)
        }
    }

    private fun persistLogbookAsync(logbook: DriverLogbook) {
        scope.launch(Dispatchers.IO) {
            driverLogbookRepository.save(logbook)
        }
    }

    fun importSettingsFromJson(rawJson: String?): Boolean {
        val current = buildCurrentSessionSnapshot(_uiState.value)
        return when (val result = SettingsBackupCodec.applyJson(rawJson, current)) {
            is SettingsImportResult.Invalid -> {
                showTransientBanner(result.reason, durationMs = 4_500L)
                onLogEvent("SETTINGS_IMPORT_INVALID", mapOf("reason" to result.reason))
                false
            }
            is SettingsImportResult.Success -> {
                val m = result.merged
                val newMapTilerKey = m.mapTilerApiKey.orEmpty().trim()
                val newTomTomKey = m.tomTomApiKey.orEmpty().trim()
                val chain = resolveChain(
                    theme = m.mapTheme,
                    preferredProvider = m.preferredProvider,
                    apiKey = newMapTilerKey,
                )
                val mergedLogbook = result.importedLogbook?.let { remote ->
                    logbookTracker.logbook.mergeWith(remote).also { mergedLb ->
                        logbookTracker.replaceLogbook(mergedLb)
                        persistLogbookAsync(mergedLb)
                    }
                }
                _uiState.update { cur ->
                    cur.copy(
                        vehicleProfile = m.vehicleProfile,
                        carProfile = m.carProfile ?: cur.carProfile,
                        camperProfile = m.camperProfile ?: cur.camperProfile,
                        mapTheme = m.mapTheme,
                        preferredProvider = m.preferredProvider,
                        mapTilerApiKey = newMapTilerKey,
                        tomTomApiKey = newTomTomKey,
                        activeStyle = chain.first(),
                        styleFallbackIndex = 0,
                        tollHandling = m.tollHandling,
                        countryTollOverrides = m.countryTollOverrides,
                        corridorLookaheadMeters = m.corridorLookaheadMeters,
                        corridorProximity = m.corridorProximity,
                        voiceGuidanceMode = m.voiceGuidanceMode,
                        panPoiCategories = m.panPoiCategories,
                        enabledCorridorTypes = m.enabledCorridorTypes,
                        terrainHillshadeEnabled = m.terrainHillshadeEnabled,
                        autoZoomEnabled = m.autoZoomEnabled,
                        preferred3dTiltDegrees = m.preferred3dTiltDegrees,
                        routeOptimization = m.routeOptimization,
                        savedPlaces = m.savedPlaces,
                        driverLogbook = mergedLogbook ?: cur.driverLogbook,
                    )
                }
                persistCurrentState()
                val placesNote = result.importedSavedPlacesCount?.let { " ($it places)" }.orEmpty()
                showTransientBanner(
                    "Imported ${result.appliedKeysCount} settings$placesNote",
                    durationMs = 4_000L,
                )
                onLogEvent(
                    "SETTINGS_IMPORTED",
                    mapOf("keys" to result.appliedKeysCount, "places" to (result.importedSavedPlacesCount ?: -1)),
                )
                true
            }
        }
    }

    private fun buildCurrentSessionSnapshot(state: NavigationUiState): NavigationSessionSnapshot =
        NavigationSessionSnapshot(
            origin = state.origin,
            destination = state.destination,
            intermediateWaypoints = state.intermediateWaypoints,
            activeRoute = state.activeRoute,
            vehicleProfile = state.vehicleProfile,
            carProfile = state.carProfile,
            camperProfile = state.camperProfile,
            mapTheme = state.mapTheme,
            preferredProvider = state.preferredProvider,
            mapTilerApiKey = state.mapTilerApiKey.takeIf { it.isNotBlank() },
            tomTomApiKey = state.tomTomApiKey.takeIf { it.isNotBlank() },
            tollHandling = state.tollHandling,
            countryTollOverrides = state.countryTollOverrides,
            corridorLookaheadMeters = state.corridorLookaheadMeters,
            corridorProximity = state.corridorProximity,
            voiceGuidanceMode = state.voiceGuidanceMode,
            panPoiCategories = state.panPoiCategories,
            enabledCorridorTypes = state.enabledCorridorTypes,
            terrainHillshadeEnabled = state.terrainHillshadeEnabled,
            autoZoomEnabled = state.autoZoomEnabled,
            preferred3dTiltDegrees = state.preferred3dTiltDegrees,
            routeOptimization = state.routeOptimization,
            savedPlaces = state.savedPlaces,
            isLiveNavigationActive = state.isLiveDrivingActive,
            isDemoDriving = state.isDemoDriving,
            demoProgressMeters = state.demoProgressMeters,
            demoSpeedMultiplier = state.demoSpeedMultiplier,
            savedAtEpochMs = System.currentTimeMillis(),
        )

    private fun persistCurrentState() {
        val snapshot = buildCurrentSessionSnapshot(_uiState.value)
        scope.launch {
            runCatching { sessionRepository.save(snapshot) }
        }
    }

    companion object {
        private const val SIMULATED_EVENT_LEAD_METERS = 10_000.0
        private const val SIMULATED_TUNNEL_ITEM_ID = "sim-tunnel-ahead"
    }
}
