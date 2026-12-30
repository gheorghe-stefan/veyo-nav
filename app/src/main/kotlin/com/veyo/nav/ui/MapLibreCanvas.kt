package com.veyo.nav.ui

import android.content.res.Configuration
import android.graphics.Color
import android.graphics.RectF
import android.view.Choreographer
import android.view.Gravity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.roundToInt
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.veyo.nav.data.map.DefaultMapStyleProvider
import com.veyo.nav.domain.model.BaseLayerCategory
import com.veyo.nav.domain.model.BorderCrossingOrientation
import com.veyo.nav.domain.model.BorderFlagPlacement
import com.veyo.nav.domain.model.BoundingBox
import com.veyo.nav.domain.model.CameraMode
import com.veyo.nav.domain.model.CameraTargetState
import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.CorridorTimelineItem
import com.veyo.nav.domain.model.DetourProposal
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.HorizonLodController
import com.veyo.nav.domain.model.HorizonRenderConfig
import com.veyo.nav.domain.model.ManeuverArrowOverlay
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.state.VehicleMotionFrame
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import com.veyo.nav.domain.model.NavigationCameraPolicy
import com.veyo.nav.domain.model.Poi
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.PoiTapSnapPolicy
import com.veyo.nav.domain.model.PositionSource
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.RouteLodTier
import com.veyo.nav.domain.model.SavedPlace
import com.veyo.nav.domain.model.TapSnapCandidate
import com.veyo.nav.domain.model.TrafficHazardKind
import com.veyo.nav.domain.model.TrafficIncident
import com.veyo.nav.domain.model.TunnelMeshGeometry
import kotlinx.coroutines.delay
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.gestures.ShoveGestureDetector
import org.maplibre.android.gestures.StandardScaleGestureDetector
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.BackgroundLayer
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillExtrusionLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.HillshadeLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.RasterDemSource
import org.maplibre.android.style.sources.TileSet
import org.maplibre.android.style.sources.VectorSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

private const val DEM_SOURCE_ID = "veyo-dem-source"
private const val HILLSHADE_LAYER_ID = "veyo-hillshade-layer"
private const val BUILDINGS_3D_LAYER_ID = "veyo-buildings-3d-layer"
private const val ALT_ROUTE_SOURCE_ID = "veyo-alt-route-source"
private const val ALT_ROUTE_CASING_LAYER_ID = "veyo-alt-route-casing-layer"
private const val ALT_ROUTE_LINE_LAYER_ID = "veyo-alt-route-line-layer"
private const val ROUTE_DRIVEN_SOURCE_ID = "veyo-route-driven-source"
private const val ROUTE_DRIVEN_CASING_LAYER_ID = "veyo-route-driven-casing-layer"
private const val ROUTE_DRIVEN_LINE_LAYER_ID = "veyo-route-driven-line-layer"
private const val ROUTE_SOURCE_ID = "veyo-route-source"
private const val ROUTE_GLOW_LAYER_ID = "veyo-route-glow-layer"
private const val ROUTE_CASING_LAYER_ID = "veyo-route-casing-layer"
private const val ROUTE_LINE_LAYER_ID = "veyo-route-line-layer"
private const val ROUTE_CORE_HIGHLIGHT_LAYER_ID = "veyo-route-core-highlight-layer"
private const val ROUTE_TUNNEL_SOURCE_ID = "veyo-route-tunnel-source"
private const val ROUTE_TUNNEL_SHADOW_LAYER_ID = "veyo-route-tunnel-shadow-layer"
private const val ROUTE_TUNNEL_CASING_LAYER_ID = "veyo-route-tunnel-casing-layer"
private const val ROUTE_TUNNEL_LINE_LAYER_ID = "veyo-route-tunnel-line-layer"
private const val ROUTE_TUNNEL_HIGHLIGHT_LAYER_ID = "veyo-route-tunnel-highlight-layer"
private const val ROUTE_TUNNEL_DASH_LAYER_ID = "veyo-route-tunnel-dash-layer"
private const val ROUTE_TUNNEL_3D_SOURCE_ID = "veyo-route-tunnel-3d-source"
private const val ROUTE_TUNNEL_3D_LAYER_ID = "veyo-route-tunnel-3d-layer"
private const val ROUTE_BORDERS_SOURCE_ID = "veyo-route-borders-source"
private const val ROUTE_BORDERS_LAYER_ID = "veyo-route-borders-layer"
private const val ROUTE_LABELS_SOURCE_ID = "veyo-route-labels-source"
private const val ROUTE_LABELS_LAYER_ID = "veyo-route-labels-layer"
private const val SELECTED_STRETCH_SOURCE_ID = "veyo-selected-stretch-source"
private const val SELECTED_STRETCH_CASING_LAYER_ID = "veyo-selected-stretch-casing-layer"
private const val SELECTED_STRETCH_LINE_LAYER_ID = "veyo-selected-stretch-line-layer"
private const val TRAFFIC_SOURCE_ID = "veyo-traffic-source"
private const val TRAFFIC_LINE_LAYER_ID = "veyo-traffic-line-layer"
private const val TRAFFIC_FLOW_ARROWS_LAYER_ID = "veyo-traffic-flow-arrows-layer"
private const val TRAFFIC_BADGE_SOURCE_ID = "veyo-traffic-badge-source"
private const val TRAFFIC_BADGE_LAYER_ID = "veyo-traffic-badge-layer"
private const val PAN_POI_SOURCE_ID = "veyo-pan-poi-source"
private const val PAN_POI_SYMBOL_LAYER_ID = "veyo-pan-poi-symbol-layer"
private const val PAN_POI_LABEL_LAYER_ID = "veyo-pan-poi-label-layer"
private const val SAVED_PLACES_SOURCE_ID = "veyo-saved-places-source"
private const val SAVED_PLACES_SYMBOL_LAYER_ID = "veyo-saved-places-symbol-layer"
private const val SAVED_PLACES_LABEL_LAYER_ID = "veyo-saved-places-label-layer"
private const val SELECTED_EVENT_SOURCE_ID = "veyo-selected-event-source"
private const val SELECTED_EVENT_HALO_LAYER_ID = "veyo-selected-event-halo-layer"
private const val SELECTED_EVENT_DOT_LAYER_ID = "veyo-selected-event-dot-layer"
private const val SELECTED_EVENT_LABEL_LAYER_ID = "veyo-selected-event-label-layer"
private const val SEARCH_PREVIEW_SOURCE_ID = "veyo-search-preview-source"
private const val SEARCH_PREVIEW_HALO_LAYER_ID = "veyo-search-preview-halo-layer"
private const val SEARCH_PREVIEW_DOT_LAYER_ID = "veyo-search-preview-dot-layer"
private const val SEARCH_PREVIEW_LABEL_LAYER_ID = "veyo-search-preview-label-layer"
private const val PINS_SOURCE_ID = "veyo-pins-source"
private const val ORIGIN_LAYER_ID = "veyo-origin-layer"
private const val WAYPOINT_LAYER_ID = "veyo-waypoint-layer"
private const val DEST_LAYER_ID = "veyo-dest-layer"
private const val TAPPED_POI_ENLARGED_SOURCE_ID = "veyo-tapped-poi-enlarged-source"
private const val TAPPED_POI_ENLARGED_LAYER_ID = "veyo-tapped-poi-enlarged-layer"
private const val VEHICLE_CURSOR_SOURCE_ID = "veyo-vehicle-cursor-source"
private const val VEHICLE_CURSOR_LAYER_ID = "veyo-vehicle-cursor-layer"
internal const val IMG_VEHICLE_CURSOR_GNSS = "veyo-vehicle-cursor-gnss"
internal const val IMG_VEHICLE_CURSOR_DR_GRAY = "veyo-vehicle-cursor-dr-gray"
private const val MANEUVER_ARROW_LINE_SOURCE_ID = "veyo-maneuver-arrow-line-source"
private const val MANEUVER_ARROW_CASING_LAYER_ID = "veyo-maneuver-arrow-casing-layer"
private const val MANEUVER_ARROW_LINE_LAYER_ID = "veyo-maneuver-arrow-line-layer"
private const val MANEUVER_ARROW_HEAD_SOURCE_ID = "veyo-maneuver-arrow-head-source"
private const val MANEUVER_ARROW_HEAD_LAYER_ID = "veyo-maneuver-arrow-head-layer"
internal const val IMG_TURN_ARROW_HEAD = "veyo-turn-arrow-head"
internal const val IMG_POI_PARKING = "veyo-poi-parking"
internal const val IMG_POI_FUEL = "veyo-poi-fuel"
internal const val IMG_POI_REST_AREA = "veyo-poi-rest-area"
internal const val IMG_POI_RESTAURANT = "veyo-poi-restaurant"
internal const val IMG_POI_CAMPING = "veyo-poi-camping"
internal const val IMG_POI_EV = "veyo-poi-ev"
internal const val IMG_POI_CITY = "veyo-poi-city"
internal const val IMG_POI_SAVED = "veyo-poi-saved"
internal const val IMG_TRAFFIC_CLOSED = "veyo-traffic-closed"
internal const val IMG_TRAFFIC_SEVERE = "veyo-traffic-severe"
internal const val IMG_TRAFFIC_MODERATE = "veyo-traffic-moderate"
internal const val IMG_TRAFFIC_LOW = "veyo-traffic-low"
internal const val IMG_FLOW_CHEVRON_0 = "veyo-flow-chevron-0"
internal const val IMG_FLOW_CHEVRON_1 = "veyo-flow-chevron-1"
internal const val IMG_FLOW_CHEVRON_2 = "veyo-flow-chevron-2"
internal const val IMG_SEARCH_PIN = "veyo-search-pin"
internal const val IMG_EVENT_TUNNEL = "veyo-event-tunnel"
internal const val IMG_EVENT_TOLL = "veyo-event-toll"
internal const val IMG_EVENT_CAR_TRAIN = "veyo-event-car-train"
internal const val IMG_EVENT_FERRY = "veyo-event-ferry"
internal const val IMG_EVENT_BORDER_GENERIC = "veyo-event-border-generic"
internal const val IMG_EVENT_DIVERSION = "veyo-event-diversion"
internal const val IMG_EVENT_WAYPOINT = "veyo-event-waypoint"
private const val AWS_TERRARIUM_DEM_URL =
    "https://s3.amazonaws.com/elevation-tiles-prod/terrarium/{z}/{x}/{y}.png"

/**
 * MapLibre Native canvas with:
 * - Authentic **TomTom 3D faceted blue directional arrow cursor** rotating smoothly to vehicle heading
 * - Visual **Traffic congestion segments** (red) + **Pan-POI pins** + **Highlighted Selected Route Bar Event pin**
 * - Auto **3D Heading-Up Navigation Camera** (`tilt = 60°`) during active navigation/demo, flat **2D** for panning
 * - **3D Extruded Buildings** + **30m Alpine DEM Hillshade**
 */
@Composable
fun MapLibreCanvas(
    styleUri: String,
    isNightTheme: Boolean,
    terrainHillshadeEnabled: Boolean,
    origin: GeoPoint,
    destination: GeoPoint?,
    intermediateWaypoints: List<GeoPoint>,
    pendingMapTap: GeoPoint?,
    pendingMapTapPoi: Poi? = null,
    pendingMapTapSavedPlace: SavedPlace? = null,
    activeRoute: Route?,
    alternativeRoutes: List<Route>,
    detourProposal: DetourProposal? = null,
    trafficIncidents: List<TrafficIncident>,
    panPois: List<Poi>,
    savedPlaces: List<SavedPlace>,
    selectedCorridorItem: CorridorTimelineItem?,
    selectedMapIncident: TrafficIncident? = null,
    previewedSearchPoi: Poi? = null,
    vehiclePosition: GeoPoint,
    vehicleBearingDegrees: Double,
    currentSpeedKmh: Int = 0,
    upcomingManeuver: ManeuverType? = null,
    distanceToManeuverMeters: Double? = null,
    autoZoomEnabled: Boolean = true,
    preferred3dTiltDegrees: Double = NavigationCameraPolicy.DEFAULT_3D_TILT_DEGREES,
    maneuverArrow: ManeuverArrowOverlay? = null,
    positionSource: PositionSource,
    isActivelyNavigating: Boolean,
    isCameraFollowing: Boolean,
    cameraMode: CameraMode = CameraMode.TWO_D,
    cameraModeToggleRequestId: Long = 0L,
    cameraCenterRequestId: Long,
    cameraFocusPoint: GeoPoint? = null,
    cameraFocusBounds: List<GeoPoint> = emptyList(),
    cameraFocusRequestId: Long = 0L,
    onMapClick: (GeoPoint) -> Unit,
    onMapPoiClick: (Poi) -> Unit = {},
    onSavedPlaceClick: (SavedPlace) -> Unit = {},
    onSearchPoiPinClick: () -> Unit = {},
    onTrafficIncidentClick: (String) -> Unit = {},
    onViewportIdle: (BoundingBox, Double) -> Unit = { _, _ -> },
    onUserPannedMap: () -> Unit,
    on3dTiltGestureChanged: (Double) -> Unit = {},
    onStyleLoadFailed: () -> Unit,
    motionFrameFlow: StateFlow<VehicleMotionFrame>? = null,
    onPerfSample: (Map<String, Any?>) -> Unit = {},
    onPerfTierChanged: (Int, String) -> Unit = { _, _ -> },
    onLiveFpsChanged: (Int) -> Unit = {},
    onHorizonMistChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val lifecycleOwner = LocalLifecycleOwner.current
    val statusBarTopPx = WindowInsets.statusBars.getTop(density)
    val compassTopMarginPx = statusBarTopPx + with(density) { (if (isLandscape) 196.dp else 218.dp).roundToPx() }
    val sideMarginPx = with(density) { 14.dp.roundToPx() }
    val compassLeftMarginPx = with(density) { 14.dp.roundToPx() }
    val bottomControlMarginPx = with(density) { (if (isLandscape) 24.dp else 112.dp).roundToPx() }
    val naviHorizonPadding3dPx = with(density) { (configuration.screenHeightDp * if (isLandscape) 0.72f else 0.62f).dp.toPx().toDouble() }
    val naviHorizonPadding2dPx = with(density) { (configuration.screenHeightDp * if (isLandscape) 0.60f else 0.50f).dp.toPx().toDouble() }
    val naviBottomPaddingPx = with(density) { (if (isLandscape) 0.dp else 88.dp).toPx().toDouble() }
    val naviLeftPaddingPx = 0.0
    val naviRightPaddingPx = with(density) { (if (isLandscape && activeRoute != null) 66.dp else 0.dp).toPx().toDouble() }

    val latestOnMapClick by rememberUpdatedState(onMapClick)
    val latestOnMapPoiClick by rememberUpdatedState(onMapPoiClick)
    val latestOnSavedPlaceClick by rememberUpdatedState(onSavedPlaceClick)
    val latestOnSearchPoiPinClick by rememberUpdatedState(onSearchPoiPinClick)
    val latestOnTrafficIncidentClick by rememberUpdatedState(onTrafficIncidentClick)
    val latestOnViewportIdle by rememberUpdatedState(onViewportIdle)
    val latestOnUserPannedMap by rememberUpdatedState(onUserPannedMap)
    val latestOn3dTiltGestureChanged by rememberUpdatedState(on3dTiltGestureChanged)
    val latestPreferred3dTilt by rememberUpdatedState(preferred3dTiltDegrees)
    val latestCameraMode by rememberUpdatedState(cameraMode)
    val latestIsActivelyNavigating by rememberUpdatedState(isActivelyNavigating)
    val latestIsCameraFollowing by rememberUpdatedState(isCameraFollowing)
    val latestAutoZoomEnabled by rememberUpdatedState(autoZoomEnabled)
    val latestNaviHorizonPadding3dPx by rememberUpdatedState(naviHorizonPadding3dPx)
    val latestNaviHorizonPadding2dPx by rememberUpdatedState(naviHorizonPadding2dPx)
    val latestNaviBottomPaddingPx by rememberUpdatedState(naviBottomPaddingPx)
    val latestNaviRightPaddingPx by rememberUpdatedState(naviRightPaddingPx)
    val latestOnStyleLoadFailed by rememberUpdatedState(onStyleLoadFailed)
    val latestPanPois by rememberUpdatedState(panPois)
    val latestSavedPlaces by rememberUpdatedState(savedPlaces)
    val latestTrafficIncidents by rememberUpdatedState(trafficIncidents)
    val latestPreviewedSearchPoi by rememberUpdatedState(previewedSearchPoi)
    val latestVehiclePosition by rememberUpdatedState(vehiclePosition)
    val latestVehicleBearing by rememberUpdatedState(vehicleBearingDegrees)
    val latestPositionSource by rememberUpdatedState(positionSource)
    val latestCurrentSpeedKmh by rememberUpdatedState(currentSpeedKmh)
    val latestUpcomingManeuver by rememberUpdatedState(upcomingManeuver)
    val latestDistanceToManeuver by rememberUpdatedState(distanceToManeuverMeters)
    val latestOnPerfSample by rememberUpdatedState(onPerfSample)
    val latestOnPerfTierChanged by rememberUpdatedState(onPerfTierChanged)
    val latestOnLiveFpsChanged by rememberUpdatedState(onLiveFpsChanged)
    val latestOnHorizonMistChanged by rememberUpdatedState(onHorizonMistChanged)
    val lastPrismZoom = remember { doubleArrayOf(-1.0) }
    val lastPrismLat = remember { doubleArrayOf(Double.NaN) }
    val lastPrismLon = remember { doubleArrayOf(Double.NaN) }
    val lastPrismBearing = remember { doubleArrayOf(Double.NaN) }
    val lastPrismSource = remember { arrayOf<PositionSource?>(null) }
    val lastPrismInTunnel = remember { booleanArrayOf(false) }
    val lastBorderCameraBearing = remember { doubleArrayOf(Double.NaN) }
    val lastRouteSplitDist = remember { doubleArrayOf(-1_000.0) }
    val latestActiveRoute by rememberUpdatedState(activeRoute)
    val isGestureActive = remember { booleanArrayOf(false) }
    val isShoveGestureActive = remember { booleanArrayOf(false) }
    val lastShoveEndMs = remember { longArrayOf(0L) }
    val isScaleGestureActive = remember { booleanArrayOf(false) }
    val lastScaleEndMs = remember { longArrayOf(0L) }
    val navZoomBias = rememberSaveable { mutableDoubleStateOf(0.0) }
    val latestNavZoomBias by rememberUpdatedState(navZoomBias.doubleValue)
    val scalePrevSpan = remember { floatArrayOf(0f) }
    var isGestureMoving by remember { mutableStateOf(false) }
    var styleLoadedVersion by remember { mutableIntStateOf(0) }
    var routeLodTier by remember { mutableStateOf(RouteLodTier.REGIONAL) }
    val latestRouteLodTier by rememberUpdatedState(routeLodTier)
    // Adaptive Horizon Tile LOD & aggressive FPS guard (< 28 / < 20 fps)
    val horizonController = remember { HorizonLodController() }
    var horizonConfig by remember { mutableStateOf(HorizonRenderConfig()) }
    val latestHorizonConfig by rememberUpdatedState(horizonConfig)
    val mapFrameTimesNs = remember { LongArray(64) }
    val mapFrameMeta = remember { intArrayOf(0, 0) } // [writeIdx, count]
    val mapFrameInFlight = remember { AtomicBoolean(false) }
    val lastCameraDispatchNs = remember { AtomicLong(0L) }
    val incidentHitRadiusPx = with(density) { 26.dp.toPx() }
    val searchPreviewHitRadiusPx = with(density) { 42.dp.toPx() }
    val poiQueryRadiusPx = with(density) { PoiTapSnapPolicy.ISOLATION_QUERY_RADIUS_DP.dp.toPx() }

    remember { MapLibre.getInstance(context.applicationContext) }

    val mapView = remember {
        MapView(context).apply {
            onCreate(null)
            setMaximumFps(60)
            addOnDidFinishRenderingFrameListener { _, _, _ ->
                mapFrameInFlight.set(false)
                val idx = mapFrameMeta[0]
                mapFrameTimesNs[idx] = System.nanoTime()
                mapFrameMeta[0] = (idx + 1) and 63
                if (mapFrameMeta[1] < 64) mapFrameMeta[1]++
            }
        }
    }
    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyleUri by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val needsOfflineNightRecolor = isNightTheme && styleUri == DefaultMapStyleProvider.OPEN_FREE_MAP_DAY_STYLE
    val styleCacheKey = "$styleUri|nightRecolor=$needsOfflineNightRecolor"

    LaunchedEffect(mapLibreMap, styleCacheKey) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (loadedStyleUri == styleCacheKey) return@LaunchedEffect
        loadedStyleUri = styleCacheKey
        map.setStyle(Style.Builder().fromUri(styleUri)) { style ->
            if (needsOfflineNightRecolor) {
                applyOfflineNightBasePalette(style)
            }
            ensurePoiBadgeImages(style)
            ensureTerrainAnd3dLayers(style, isNightTheme, terrainHillshadeEnabled)
            ensureOverlayLayers(style, isNightTheme)
            applyBaseMapDeclutter(style)
            val initialEffectiveTilt = if (cameraMode == CameraMode.THREE_D) preferred3dTiltDegrees else 0.0
            val initialHorizonCfg = horizonController.evaluate(
                tiltDegrees = initialEffectiveTilt,
                isActivelyNavigating = isActivelyNavigating,
                terrainEnabled = terrainHillshadeEnabled,
            )
            horizonConfig = initialHorizonCfg
            latestOnHorizonMistChanged(initialHorizonCfg.showHorizonMist)
            applyHorizonRenderConfig(map, style, initialHorizonCfg, isGestureActive[0])
            val currentZoom = map.cameraPosition.zoom
            lastPrismZoom[0] = currentZoom
            val initialLod = RouteGeometry.lodTierForZoom(currentZoom)
            routeLodTier = initialLod
            val initialProgress = if (isActivelyNavigating) (motionFrameFlow?.value?.alongTrackMeters ?: 0.0) else 0.0
            updateRouteOverlays(
                style = style,
                activeRoute = activeRoute,
                alternativeRoutes = alternativeRoutes,
                showAlternativeRoutes = !isActivelyNavigating || detourProposal != null,
                detourProposal = detourProposal,
                hasSelectedCorridorItem = selectedCorridorItem != null,
                lodTier = initialLod,
                drivenProgressMeters = initialProgress,
            )
            lastRouteSplitDist[0] = initialProgress
            updateTrafficOverlay(style = style, trafficIncidents = trafficIncidents, activeRoute = activeRoute)
            updatePoisAndSavedOverlay(
                style = style,
                panPois = panPois,
                savedPlaces = savedPlaces,
                showPanPois = panPois.isNotEmpty(),
                activeRoute = activeRoute,
                vehiclePosition = vehiclePosition,
                excludePoiId = pendingMapTapPoi?.id,
                excludeSavedPlaceId = pendingMapTapSavedPlace?.id,
                poiCullRadiusMeters = initialHorizonCfg.poiCullRadiusMeters,
                showNonRoutePois = initialHorizonCfg.showNonRoutePois,
            )
            updatePinsAndSelectionsOverlay(
                style = style,
                origin = origin,
                destination = destination,
                intermediateWaypoints = intermediateWaypoints,
                pendingMapTap = pendingMapTap,
                pendingMapTapPoi = pendingMapTapPoi,
                pendingMapTapSavedPlace = pendingMapTapSavedPlace,
                activeRoute = activeRoute,
                selectedCorridorItem = selectedCorridorItem,
                selectedMapIncident = selectedMapIncident,
                previewedSearchPoi = previewedSearchPoi,
                cameraBearingDegrees = map.cameraPosition.bearing,
            )
            updateRouteBordersOverlay(
                style = style,
                activeRoute = activeRoute,
                cameraBearingDegrees = map.cameraPosition.bearing,
            )
            lastBorderCameraBearing[0] = map.cameraPosition.bearing
            updateManeuverArrowOverlay(style = style, maneuverArrow = maneuverArrow)
            updateVehiclePrismOverlay(
                style = style,
                vehiclePosition = vehiclePosition,
                vehicleBearingDegrees = vehicleBearingDegrees,
                positionSource = positionSource,
                zoom = currentZoom,
                isInTunnel = lastPrismInTunnel[0],
            )
            styleLoadedVersion += 1
        }
    }

    LaunchedEffect(mapLibreMap, terrainHillshadeEnabled, isNightTheme) {
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        ensureTerrainAnd3dLayers(style, isNightTheme, terrainHillshadeEnabled)
        updatePoiLabelTheme(style, isNightTheme)
    }

    // Scoped overlay updates so 30 fps vehicle movement only uploads the vehicle prism source
    LaunchedEffect(
        mapLibreMap,
        styleLoadedVersion,
        activeRoute,
        alternativeRoutes,
        detourProposal,
        isActivelyNavigating,
        selectedCorridorItem != null,
        routeLodTier,
    ) {
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        val currentProgress = if (isActivelyNavigating) (motionFrameFlow?.value?.alongTrackMeters ?: 0.0) else 0.0
        updateRouteOverlays(
            style = style,
            activeRoute = activeRoute,
            alternativeRoutes = alternativeRoutes,
            showAlternativeRoutes = !isActivelyNavigating || detourProposal != null,
            detourProposal = detourProposal,
            hasSelectedCorridorItem = selectedCorridorItem != null,
            lodTier = routeLodTier,
            drivenProgressMeters = currentProgress,
        )
        lastRouteSplitDist[0] = currentProgress
        val camBearing = mapLibreMap?.cameraPosition?.bearing ?: vehicleBearingDegrees
        updateRouteBordersOverlay(
            style = style,
            activeRoute = activeRoute,
            cameraBearingDegrees = camBearing,
        )
        lastBorderCameraBearing[0] = camBearing
    }

    LaunchedEffect(mapLibreMap, styleLoadedVersion, trafficIncidents, activeRoute) {
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        updateTrafficOverlay(style = style, trafficIncidents = trafficIncidents, activeRoute = activeRoute)
    }

    LaunchedEffect(
        mapLibreMap,
        styleLoadedVersion,
        isActivelyNavigating,
        cameraMode,
        preferred3dTiltDegrees,
        terrainHillshadeEnabled,
    ) {
        val map = mapLibreMap ?: return@LaunchedEffect
        val effectiveTilt = if (cameraMode == CameraMode.THREE_D) preferred3dTiltDegrees else 0.0
        if (!isActivelyNavigating) {
            horizonController.reset()
        }
        val cfg = horizonController.evaluate(
            tiltDegrees = effectiveTilt,
            isActivelyNavigating = isActivelyNavigating,
            terrainEnabled = terrainHillshadeEnabled,
        )
        horizonConfig = cfg
        latestOnHorizonMistChanged(cfg.showHorizonMist)
        applyHorizonRenderConfig(map, map.style, cfg, isGestureActive[0])
    }

    LaunchedEffect(
        mapLibreMap,
        styleLoadedVersion,
        panPois,
        savedPlaces,
        activeRoute,
        pendingMapTapPoi?.id,
        pendingMapTapSavedPlace?.id,
        horizonConfig.poiCullRadiusMeters,
        horizonConfig.showNonRoutePois,
    ) {
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        updatePoisAndSavedOverlay(
            style = style,
            panPois = panPois,
            savedPlaces = savedPlaces,
            showPanPois = panPois.isNotEmpty(),
            activeRoute = activeRoute,
            vehiclePosition = latestVehiclePosition,
            excludePoiId = pendingMapTapPoi?.id,
            excludeSavedPlaceId = pendingMapTapSavedPlace?.id,
            poiCullRadiusMeters = horizonConfig.poiCullRadiusMeters,
            showNonRoutePois = horizonConfig.showNonRoutePois,
        )
    }

    LaunchedEffect(
        mapLibreMap,
        styleLoadedVersion,
        origin,
        destination,
        intermediateWaypoints,
        pendingMapTap,
        pendingMapTapPoi,
        pendingMapTapSavedPlace,
        activeRoute,
        selectedCorridorItem,
        selectedMapIncident,
        previewedSearchPoi,
    ) {
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        updatePinsAndSelectionsOverlay(
            style = style,
            origin = origin,
            destination = destination,
            intermediateWaypoints = intermediateWaypoints,
            pendingMapTap = pendingMapTap,
            pendingMapTapPoi = pendingMapTapPoi,
            pendingMapTapSavedPlace = pendingMapTapSavedPlace,
            activeRoute = activeRoute,
            selectedCorridorItem = selectedCorridorItem,
            selectedMapIncident = selectedMapIncident,
            previewedSearchPoi = previewedSearchPoi,
            cameraBearingDegrees = mapLibreMap?.cameraPosition?.bearing ?: vehicleBearingDegrees,
        )
    }

    LaunchedEffect(mapLibreMap, styleLoadedVersion, maneuverArrow) {
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        updateManeuverArrowOverlay(style = style, maneuverArrow = maneuverArrow)
    }

    val gnssCursorBitmap = remember { createGlowingCarCursorBitmap(isLostOrDr = false).asImageBitmap() }
    val drCursorBitmap = remember { createGlowingCarCursorBitmap(isLostOrDr = true).asImageBitmap() }
    var overlayPositionSource by remember { mutableStateOf(positionSource) }
    var overlayInTunnel by remember { mutableStateOf(false) }

    LaunchedEffect(mapLibreMap, styleLoadedVersion, isActivelyNavigating, isCameraFollowing) {
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        val layer = style.getLayerAs<SymbolLayer>(VEHICLE_CURSOR_LAYER_ID) ?: return@LaunchedEffect
        if (isActivelyNavigating && isCameraFollowing) {
            // Use the screen-locked Compose overlay during follow mode so the arrow never bobs
            // due to async GeoJsonSource.setGeoJson() worker-thread lag vs. synchronous moveCamera().
            layer.setProperties(PropertyFactory.visibility(Property.NONE))
        } else {
            val z = mapLibreMap?.cameraPosition?.zoom ?: 15.0
            updateVehiclePrismOverlay(
                style = style,
                vehiclePosition = latestVehiclePosition,
                vehicleBearingDegrees = latestVehicleBearing,
                positionSource = latestPositionSource,
                zoom = z,
                isInTunnel = lastPrismInTunnel[0],
            )
            layer.setProperties(
                PropertyFactory.visibility(Property.VISIBLE),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_MAP),
                PropertyFactory.iconRotate(Expression.get("bearing")),
            )
        }
    }

    LaunchedEffect(mapLibreMap, styleLoadedVersion, vehiclePosition, vehicleBearingDegrees, positionSource) {
        if (motionFrameFlow != null) return@LaunchedEffect
        if (isActivelyNavigating && isCameraFollowing) {
            overlayPositionSource = positionSource
            return@LaunchedEffect
        }
        val map = mapLibreMap ?: return@LaunchedEffect
        val style = map.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        val currentZoom = map.cameraPosition.zoom
        lastPrismZoom[0] = currentZoom
        updateVehiclePrismOverlay(
            style = style,
            vehiclePosition = vehiclePosition,
            vehicleBearingDegrees = vehicleBearingDegrees,
            positionSource = positionSource,
            zoom = currentZoom,
            isInTunnel = lastPrismInTunnel[0],
        )
    }

    // Decoupled 60 Hz motion collector: drives the 3D prism cursor & smooth camera directly
    // using a plain non-observable ref — ZERO Jetpack Compose recompositions per frame!
    val smoothedNavCameraRef = remember { arrayOf<CameraTargetState?>(null) }
    LaunchedEffect(cameraMode, isActivelyNavigating, isCameraFollowing, autoZoomEnabled) {
        smoothedNavCameraRef[0] = null
    }
    LaunchedEffect(
        mapLibreMap,
        styleLoadedVersion,
        motionFrameFlow,
        isActivelyNavigating,
        isCameraFollowing,
        cameraMode,
        autoZoomEnabled,
        isLandscape,
        activeRoute != null,
    ) {
        val flow = motionFrameFlow ?: return@LaunchedEffect
        val map = mapLibreMap ?: return@LaunchedEffect
        flow.collect { frame ->
            val style = map.style
            val currentZoom = map.cameraPosition.zoom
            val sourceChanged = lastPrismSource[0] != frame.positionSource
            val tunnelChanged = lastPrismInTunnel[0] != frame.isInTunnel
            val nowNs = System.nanoTime()
            if (!sourceChanged && !tunnelChanged &&
                mapFrameInFlight.get() &&
                (nowNs - lastCameraDispatchNs.get()) < 80_000_000L
            ) {
                return@collect
            }
            var dispatchedFrame = false
            if (style != null && style.isFullyLoaded) {
                overlayPositionSource = frame.positionSource
                overlayInTunnel = frame.isInTunnel
                val useScreenLockedCursor = isActivelyNavigating && isCameraFollowing
                val movedEnough = lastPrismLat[0].isNaN() ||
                    RouteGeometry.distanceMeters(
                        GeoPoint(lastPrismLat[0], lastPrismLon[0]),
                        frame.position,
                    ) >= 0.4
                val bearingDelta = if (lastPrismBearing[0].isNaN()) {
                    180.0
                } else {
                    kotlin.math.abs(((frame.bearingDegrees - lastPrismBearing[0] + 540.0) % 360.0) - 180.0)
                }
                val zoomChanged = kotlin.math.abs(currentZoom - lastPrismZoom[0]) >= 0.15
                if (!useScreenLockedCursor &&
                    (movedEnough || bearingDelta >= 0.5 || sourceChanged || tunnelChanged || zoomChanged)
                ) {
                    lastPrismLat[0] = frame.position.latitude
                    lastPrismLon[0] = frame.position.longitude
                    lastPrismBearing[0] = frame.bearingDegrees
                    lastPrismSource[0] = frame.positionSource
                    lastPrismInTunnel[0] = frame.isInTunnel
                    lastPrismZoom[0] = currentZoom
                    updateVehiclePrismOverlay(
                        style = style,
                        vehiclePosition = frame.position,
                        vehicleBearingDegrees = frame.bearingDegrees,
                        positionSource = frame.positionSource,
                        zoom = currentZoom,
                        isInTunnel = frame.isInTunnel,
                    )
                    dispatchedFrame = true
                } else if (useScreenLockedCursor) {
                    lastPrismLat[0] = frame.position.latitude
                    lastPrismLon[0] = frame.position.longitude
                    lastPrismBearing[0] = frame.bearingDegrees
                    lastPrismSource[0] = frame.positionSource
                    lastPrismInTunnel[0] = frame.isInTunnel
                }
                val splitRoute = latestActiveRoute
                if (isActivelyNavigating && splitRoute != null && splitRoute.geometry.size >= 2) {
                    if (kotlin.math.abs(frame.alongTrackMeters - lastRouteSplitDist[0]) >= 8.0) {
                        lastRouteSplitDist[0] = frame.alongTrackMeters
                        updatePrimaryRouteProgressSplit(
                            style = style,
                            activeRoute = splitRoute,
                            progressMeters = frame.alongTrackMeters,
                            lodTier = latestRouteLodTier,
                        )
                        dispatchedFrame = true
                    }
                }
                if (isActivelyNavigating && isCameraFollowing) {
                    val bDiff = if (lastBorderCameraBearing[0].isNaN()) {
                        180.0
                    } else {
                        kotlin.math.abs(((frame.bearingDegrees - lastBorderCameraBearing[0] + 540.0) % 360.0) - 180.0)
                    }
                    if (bDiff >= 15.0) {
                        lastBorderCameraBearing[0] = frame.bearingDegrees
                        updateRouteBordersOverlay(
                            style = style,
                            activeRoute = activeRoute,
                            cameraBearingDegrees = frame.bearingDegrees,
                        )
                        dispatchedFrame = true
                    }
                }
            }
            if (isActivelyNavigating && isCameraFollowing && !isShoveGestureActive[0] && !isScaleGestureActive[0]) {
                val desired = NavigationCameraPolicy.computeTarget(
                    cameraMode = cameraMode,
                    speedKmh = latestCurrentSpeedKmh.toDouble(),
                    upcomingManeuver = latestUpcomingManeuver,
                    distanceToManeuverMeters = latestDistanceToManeuver,
                    autoZoomEnabled = autoZoomEnabled,
                    preferred3dTiltDegrees = latestPreferred3dTilt,
                    zoomBias = latestNavZoomBias,
                )
                val smoothed = NavigationCameraPolicy.smoothTowards(smoothedNavCameraRef[0], desired, alpha = 0.08)
                smoothedNavCameraRef[0] = smoothed
                val topPad = if (cameraMode == CameraMode.THREE_D) naviHorizonPadding3dPx else naviHorizonPadding2dPx
                map.moveCamera(
                    CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder()
                            .target(LatLng(frame.position.latitude, frame.position.longitude))
                            .bearing(frame.bearingDegrees)
                            .tilt(smoothed.tiltDegrees)
                            .zoom(smoothed.zoom)
                            .padding(naviLeftPaddingPx, topPad, naviRightPaddingPx, naviBottomPaddingPx)
                            .build(),
                    ),
                )
                dispatchedFrame = true
            }
            if (dispatchedFrame) {
                mapFrameInFlight.set(true)
                lastCameraDispatchNs.set(nowNs)
            }
        }
    }

    // Always-on lightweight 1 Hz live Map FPS readout + active-nav Horizon LOD FPS Guard
    // (No continuous Choreographer callback — prevents forcing 120 Hz SurfaceFlinger thrashing!)
    LaunchedEffect(mapLibreMap, styleLoadedVersion, isActivelyNavigating, terrainHillshadeEnabled) {
        if (!isActivelyNavigating) {
            horizonController.reset()
            val resetCfg = horizonController.evaluate(0.0, false, terrainHillshadeEnabled)
            if (horizonConfig != resetCfg) {
                horizonConfig = resetCfg
                latestOnHorizonMistChanged(false)
                mapLibreMap?.let { applyHorizonRenderConfig(it, it.style, resetCfg, isGestureActive[0]) }
            }
        }
        var tickSec = 0
        val tmpDeltas = DoubleArray(63)
        fun computeFpsAndP95(buf: LongArray, meta: IntArray): Pair<Int, Int> {
            val count = meta[1]
            if (count < 2) return 0 to 0
            val newestIdx = (meta[0] - 1 + 64) and 63
            val oldestIdx = (meta[0] - count + 64) and 63
            val spanNs = (buf[newestIdx] - buf[oldestIdx]).coerceAtLeast(1L)
            val nowNs = System.nanoTime()
            if ((nowNs - buf[newestIdx]) > 1_500_000_000L) return 0 to 0
            val fps = ((count - 1) * 1_000_000_000.0 / spanNs).toInt().coerceIn(0, 120)
            var dCount = 0
            var i = oldestIdx
            var prev = buf[i]
            repeat(count - 1) {
                i = (i + 1) and 63
                val cur = buf[i]
                val dm = (cur - prev) / 1_000_000.0
                if (dm > 0.0 && dm < 1_000.0) tmpDeltas[dCount++] = dm
                prev = cur
            }
            val p95 = if (dCount > 0) {
                java.util.Arrays.sort(tmpDeltas, 0, dCount)
                tmpDeltas[((dCount - 1) * 0.95).toInt()].toInt()
            } else {
                0
            }
            return fps to p95
        }

        while (true) {
            delay(1_000L)
            tickSec++
            val (mapFps, mapP95Ms) = computeFpsAndP95(mapFrameTimesNs, mapFrameMeta)
            latestOnLiveFpsChanged(mapFps)
            if (!isActivelyNavigating) continue

            val currentTilt = mapLibreMap?.cameraPosition?.tilt
                ?: if (latestCameraMode == CameraMode.THREE_D) latestPreferred3dTilt else 0.0
            val prevTier = horizonController.currentTier
            val nextCfg = horizonController.onFpsSample(
                mapFps = mapFps,
                isActivelyNavigating = true,
                tiltDegrees = currentTilt,
                terrainEnabled = terrainHillshadeEnabled,
            )
            if (nextCfg != horizonConfig) {
                horizonConfig = nextCfg
                latestOnHorizonMistChanged(nextCfg.showHorizonMist)
                mapLibreMap?.let { applyHorizonRenderConfig(it, it.style, nextCfg, isGestureActive[0]) }
            }
            if (nextCfg.qualityTier != prevTier) {
                latestOnPerfTierChanged(
                    nextCfg.qualityTier,
                    if (nextCfg.qualityTier > prevTier) "mapFps=$mapFps" else "recovered_mapFps=$mapFps",
                )
            }

            if (tickSec % 10 == 0 || nextCfg.qualityTier != prevTier) {
                val cam = mapLibreMap?.cameraPosition
                latestOnPerfSample(
                    mapOf(
                        "mapFps" to mapFps,
                        "uiFps" to mapFps,
                        "p95FrameMs" to mapP95Ms,
                        "zoom" to (cam?.zoom ?: 0.0),
                        "tilt" to (cam?.tilt ?: 0.0),
                        "pois" to latestPanPois.size,
                        "traffic" to latestTrafficIncidents.size,
                        "routePts" to (activeRoute?.geometry?.size ?: 0),
                        "buildings3d" to nextCfg.show3dBuildings,
                        "hillshade" to nextCfg.showHillshade,
                        "qualityTier" to nextCfg.qualityTier,
                    ),
                )
            }
        }
    }

    // Lightweight TomTom-style pulsating forward directional chevrons along live traffic jams
    // (pure GPU texture swap every 320ms; paused during active gestures or adaptive quality downgrade)
    LaunchedEffect(mapLibreMap, trafficIncidents.isNotEmpty(), isGestureMoving, horizonConfig.animateTrafficChevrons) {
        if (!trafficIncidents.isNotEmpty() || isGestureMoving || !horizonConfig.animateTrafficChevrons) return@LaunchedEffect
        val frames = listOf(IMG_FLOW_CHEVRON_0, IMG_FLOW_CHEVRON_1, IMG_FLOW_CHEVRON_2)
        var idx = 0
        while (true) {
            val style = mapLibreMap?.style
            if (style != null && style.isFullyLoaded) {
                style.getLayer(TRAFFIC_FLOW_ARROWS_LAYER_ID)?.setProperties(
                    PropertyFactory.iconImage(frames[idx]),
                )
            }
            idx = (idx + 1) % frames.size
            delay(320L)
        }
    }

    // Keep MapLibre compass & logo margins synced on rotation
    LaunchedEffect(mapLibreMap, isLandscape, compassLeftMarginPx, compassTopMarginPx, bottomControlMarginPx) {
        val map = mapLibreMap ?: return@LaunchedEffect
        map.uiSettings.apply {
            compassGravity = Gravity.TOP or Gravity.START
            setCompassMargins(compassLeftMarginPx, compassTopMarginPx, 0, 0)
            setLogoMargins(sideMarginPx, 0, 0, bottomControlMarginPx)
            setAttributionMargins(sideMarginPx, 0, 0, bottomControlMarginPx)
        }
    }

    // Only allow 2-finger perspective tilt while in 3D mode
    LaunchedEffect(mapLibreMap, cameraMode) {
        val map = mapLibreMap ?: return@LaunchedEffect
        map.uiSettings.isTiltGesturesEnabled = (cameraMode == CameraMode.THREE_D)
    }

    // Fallback camera effect only when motionFrameFlow is not supplied
    LaunchedEffect(
        mapLibreMap,
        motionFrameFlow,
        vehiclePosition,
        vehicleBearingDegrees,
        currentSpeedKmh,
        upcomingManeuver,
        distanceToManeuverMeters,
        autoZoomEnabled,
        preferred3dTiltDegrees,
        isActivelyNavigating,
        isCameraFollowing,
        cameraMode,
        isLandscape,
        activeRoute != null,
    ) {
        if (motionFrameFlow != null) return@LaunchedEffect
        if (!isActivelyNavigating || !isCameraFollowing || isShoveGestureActive[0] || isScaleGestureActive[0]) return@LaunchedEffect
        val map = mapLibreMap ?: return@LaunchedEffect
        val desired = NavigationCameraPolicy.computeTarget(
            cameraMode = cameraMode,
            speedKmh = currentSpeedKmh.toDouble(),
            upcomingManeuver = upcomingManeuver,
            distanceToManeuverMeters = distanceToManeuverMeters,
            autoZoomEnabled = autoZoomEnabled,
            preferred3dTiltDegrees = preferred3dTiltDegrees,
            zoomBias = navZoomBias.doubleValue,
        )
        val smoothed = NavigationCameraPolicy.smoothTowards(smoothedNavCameraRef[0], desired, alpha = 0.08)
        smoothedNavCameraRef[0] = smoothed
        val topPad = if (cameraMode == CameraMode.THREE_D) naviHorizonPadding3dPx else naviHorizonPadding2dPx
        map.moveCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder()
                    .target(LatLng(vehiclePosition.latitude, vehiclePosition.longitude))
                    .bearing(vehicleBearingDegrees)
                    .tilt(smoothed.tiltDegrees)
                    .zoom(smoothed.zoom)
                    .padding(naviLeftPaddingPx, topPad, naviRightPaddingPx, naviBottomPaddingPx)
                    .build(),
            ),
        )
    }

    // Explicit 2D / 3D toggle button press (works in idle, route preview, panning, AND navigation!)
    LaunchedEffect(mapLibreMap, cameraModeToggleRequestId) {
        if (cameraModeToggleRequestId == 0L) return@LaunchedEffect
        val map = mapLibreMap ?: return@LaunchedEffect
        val cur = map.cameraPosition
        val updated = if (cameraMode == CameraMode.THREE_D) {
            val targetTilt = preferred3dTiltDegrees.coerceIn(
                NavigationCameraPolicy.MIN_3D_TILT_DEGREES,
                NavigationCameraPolicy.MAX_3D_TILT_DEGREES,
            )
            CameraPosition.Builder(cur)
                .tilt(targetTilt)
                .zoom(cur.zoom.coerceAtLeast(14.0))
                .build()
        } else {
            CameraPosition.Builder(cur)
                .tilt(0.0)
                .bearing(0.0)
                .build()
        }
        map.animateCamera(CameraUpdateFactory.newCameraPosition(updated), 380)
    }

    // Focus camera on a Route Preview, Route Overview, or TomTom Route Bar event/stretch (2D overhead view)
    LaunchedEffect(mapLibreMap, cameraFocusRequestId) {
        if (cameraFocusRequestId == 0L || cameraFocusPoint == null) return@LaunchedEffect
        val map = mapLibreMap ?: return@LaunchedEffect
        val stretchCamera = if (cameraFocusBounds.size >= 2) {
            runCatching {
                val minLat = cameraFocusBounds.minOf { it.latitude }
                val maxLat = cameraFocusBounds.maxOf { it.latitude }
                val minLon = cameraFocusBounds.minOf { it.longitude }
                val maxLon = cameraFocusBounds.maxOf { it.longitude }
                if ((maxLat - minLat) > 0.0005 || (maxLon - minLon) > 0.0005) {
                    val bounds = LatLngBounds.Builder()
                        .include(LatLng(minLat, minLon))
                        .include(LatLng(maxLat, maxLon))
                        .build()
                    val viewW = map.width.toInt().coerceAtLeast(300)
                    val viewH = map.height.toInt().coerceAtLeast(300)
                    val leftPadPx = if (detourProposal != null && isLandscape) {
                        (viewW * 0.44f).toInt()
                    } else {
                        with(density) { (if (isLandscape) 48.dp else 40.dp).roundToPx() }
                            .coerceAtMost((viewW * 0.22f).toInt())
                    }
                    val topExtraDp = when {
                        detourProposal != null && !isLandscape -> 195.dp
                        detourProposal != null && isLandscape -> 68.dp
                        isLandscape -> 56.dp
                        else -> 76.dp
                    }
                    val topPadPx = (with(density) { topExtraDp.roundToPx() } + statusBarTopPx)
                        .coerceAtMost((viewH * 0.42f).toInt())
                    val rightPadPx = with(density) { (if (isLandscape) 92.dp else 76.dp).roundToPx() }
                        .coerceAtMost((viewW * 0.28f).toInt())
                    val bottomPadPx = with(density) { (if (isLandscape) 112.dp else 225.dp).roundToPx() }
                        .coerceAtMost((viewH * 0.42f).toInt())
                    // Explicitly compute bounds for flat 2D north-up (bearing=0, tilt=0) so an active
                    // 3D tilted/rotated camera never skews the fitted center or zoom level.
                    val fitted = map.getCameraForLatLngBounds(
                        bounds,
                        intArrayOf(leftPadPx, topPadPx, rightPadPx, bottomPadPx),
                        0.0,
                        0.0,
                    )
                    fitted?.let {
                        CameraPosition.Builder(it)
                            .tilt(0.0)
                            .bearing(0.0)
                            .padding(0.0, 0.0, 0.0, 0.0)
                            .zoom(it.zoom.coerceIn(1.8, 15.5))
                            .build()
                    }
                } else {
                    null
                }
            }.getOrNull()
        } else {
            null
        }

        val targetPosition = stretchCamera ?: CameraPosition.Builder()
            .target(LatLng(cameraFocusPoint.latitude, cameraFocusPoint.longitude))
            .tilt(0.0)
            .bearing(0.0)
            .zoom(14.6)
            .padding(0.0, 0.0, naviRightPaddingPx, 0.0)
            .build()

        map.animateCamera(CameraUpdateFactory.newCameraPosition(targetPosition), 480)
    }

    // Explicit Re-center / Center button press — preserves the current scene's tilt & zoom
    LaunchedEffect(mapLibreMap, cameraCenterRequestId) {
        if (cameraCenterRequestId == 0L) return@LaunchedEffect
        val map = mapLibreMap ?: return@LaunchedEffect
        val cur = map.cameraPosition
        val keepTilt = if (cameraMode == CameraMode.THREE_D) {
            cur.tilt.coerceIn(
                NavigationCameraPolicy.MIN_3D_TILT_DEGREES,
                NavigationCameraPolicy.MAX_3D_TILT_DEGREES,
            )
        } else {
            0.0
        }
        val keepZoom = cur.zoom.coerceIn(
            NavigationCameraPolicy.MIN_NAV_ZOOM,
            NavigationCameraPolicy.MAX_NAV_ZOOM,
        )
        if (cameraMode == CameraMode.THREE_D) {
            latestOn3dTiltGestureChanged(keepTilt)
        }
        val builder = CameraPosition.Builder()
            .target(LatLng(vehiclePosition.latitude, vehiclePosition.longitude))
            .tilt(keepTilt)
            .zoom(keepZoom)
        if (isActivelyNavigating) {
            val baseTarget = NavigationCameraPolicy.computeTarget(
                cameraMode = cameraMode,
                speedKmh = currentSpeedKmh.toDouble(),
                upcomingManeuver = upcomingManeuver,
                distanceToManeuverMeters = distanceToManeuverMeters,
                autoZoomEnabled = autoZoomEnabled,
                preferred3dTiltDegrees = keepTilt,
                zoomBias = 0.0,
            )
            navZoomBias.doubleValue = (keepZoom - baseTarget.zoom).coerceIn(
                NavigationCameraPolicy.MIN_ZOOM_BIAS,
                NavigationCameraPolicy.MAX_ZOOM_BIAS,
            )
            smoothedNavCameraRef[0] = CameraTargetState(zoom = keepZoom, tiltDegrees = keepTilt)
            val topPad = if (cameraMode == CameraMode.THREE_D) naviHorizonPadding3dPx else naviHorizonPadding2dPx
            builder
                .bearing(vehicleBearingDegrees)
                .padding(naviLeftPaddingPx, topPad, naviRightPaddingPx, naviBottomPaddingPx)
        } else {
            builder
                .bearing(0.0)
                .padding(naviLeftPaddingPx, 0.0, naviRightPaddingPx, 0.0)
        }
        map.animateCamera(CameraUpdateFactory.newCameraPosition(builder.build()), 450)
    }

    BoxWithConstraints(modifier = modifier) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = {
            mapView.addOnDidFailLoadingMapListener {
                latestOnStyleLoadFailed()
            }
            mapView.getMapAsync { map ->
                map.setMinPitchPreference(0.0)
                map.setMaxPitchPreference(NavigationCameraPolicy.MAX_3D_TILT_DEGREES)
                map.uiSettings.apply {
                    isCompassEnabled = true
                    isRotateGesturesEnabled = true
                    isTiltGesturesEnabled = (latestCameraMode == CameraMode.THREE_D)
                    isDisableRotateWhenScaling = false
                    isIncreaseRotateThresholdWhenScaling = false
                    isRotateVelocityAnimationEnabled = true
                    compassGravity = Gravity.TOP or Gravity.START
                    setCompassMargins(compassLeftMarginPx, compassTopMarginPx, 0, 0)
                    setLogoMargins(sideMarginPx, 0, 0, bottomControlMarginPx)
                    setAttributionMargins(sideMarginPx, 0, 0, bottomControlMarginPx)
                }
                // Lower 2-finger rotation activation angle & widen shove angle so 2-finger tilt works effortlessly
                runCatching {
                    map.gesturesManager.rotateGestureDetector.angleThreshold = 4.5f
                    map.gesturesManager.shoveGestureDetector.maxShoveAngle = 35f
                }
                map.cameraPosition = CameraPosition.Builder()
                    .target(LatLng(vehiclePosition.latitude, vehiclePosition.longitude))
                    .zoom(13.0)
                    .tilt(0.0)
                    .build()
                map.addOnShoveListener(object : MapLibreMap.OnShoveListener {
                    override fun onShoveBegin(detector: ShoveGestureDetector) {
                        if (latestCameraMode == CameraMode.THREE_D) {
                            isShoveGestureActive[0] = true
                        }
                    }

                    override fun onShove(detector: ShoveGestureDetector) {
                        if (latestCameraMode == CameraMode.THREE_D) {
                            val liveTilt = map.cameraPosition.tilt.coerceIn(
                                NavigationCameraPolicy.MIN_3D_TILT_DEGREES,
                                NavigationCameraPolicy.MAX_3D_TILT_DEGREES,
                            )
                            smoothedNavCameraRef[0] = smoothedNavCameraRef[0]?.copy(tiltDegrees = liveTilt)
                        }
                    }

                    override fun onShoveEnd(detector: ShoveGestureDetector) {
                        isShoveGestureActive[0] = false
                        if (latestCameraMode == CameraMode.THREE_D) {
                            lastShoveEndMs[0] = System.currentTimeMillis()
                            val finalTilt = map.cameraPosition.tilt.coerceIn(
                                NavigationCameraPolicy.MIN_3D_TILT_DEGREES,
                                NavigationCameraPolicy.MAX_3D_TILT_DEGREES,
                            )
                            smoothedNavCameraRef[0] = smoothedNavCameraRef[0]?.copy(tiltDegrees = finalTilt)
                            latestOn3dTiltGestureChanged(finalTilt)
                        }
                    }
                })
                map.addOnScaleListener(object : MapLibreMap.OnScaleListener {
                    override fun onScaleBegin(detector: StandardScaleGestureDetector) {
                        if (latestIsActivelyNavigating && latestIsCameraFollowing) {
                            isScaleGestureActive[0] = true
                            scalePrevSpan[0] = detector.currentSpan
                        }
                    }

                    override fun onScale(detector: StandardScaleGestureDetector) {
                        if (!latestIsActivelyNavigating || !latestIsCameraFollowing) return
                        val prevSpan = scalePrevSpan[0]
                        val curSpan = detector.currentSpan
                        scalePrevSpan[0] = curSpan
                        if (prevSpan <= 1f || curSpan <= 1f) return
                        val zoomDelta = kotlin.math.ln((curSpan / prevSpan).toDouble()) / kotlin.math.ln(2.0)
                        if (kotlin.math.abs(zoomDelta) < 0.0005) return

                        val baseTarget = NavigationCameraPolicy.computeTarget(
                            cameraMode = latestCameraMode,
                            speedKmh = latestCurrentSpeedKmh.toDouble(),
                            upcomingManeuver = latestUpcomingManeuver,
                            distanceToManeuverMeters = latestDistanceToManeuver,
                            autoZoomEnabled = latestAutoZoomEnabled,
                            preferred3dTiltDegrees = latestPreferred3dTilt,
                            zoomBias = 0.0,
                        )
                        val curZoom = smoothedNavCameraRef[0]?.zoom ?: map.cameraPosition.zoom
                        val targetZoom = (curZoom + zoomDelta).coerceIn(
                            NavigationCameraPolicy.MIN_NAV_ZOOM,
                            NavigationCameraPolicy.MAX_NAV_ZOOM,
                        )
                        val nextBias = (targetZoom - baseTarget.zoom).coerceIn(
                            NavigationCameraPolicy.MIN_ZOOM_BIAS,
                            NavigationCameraPolicy.MAX_ZOOM_BIAS,
                        )
                        navZoomBias.doubleValue = nextBias
                        val clampedZoom = (baseTarget.zoom + nextBias).coerceIn(
                            NavigationCameraPolicy.MIN_NAV_ZOOM,
                            NavigationCameraPolicy.MAX_NAV_ZOOM,
                        )
                        val liveTilt = if (latestCameraMode == CameraMode.THREE_D) {
                            smoothedNavCameraRef[0]?.tiltDegrees ?: map.cameraPosition.tilt
                        } else {
                            0.0
                        }
                        smoothedNavCameraRef[0] = CameraTargetState(zoom = clampedZoom, tiltDegrees = liveTilt)
                        val topPad = if (latestCameraMode == CameraMode.THREE_D) {
                            latestNaviHorizonPadding3dPx
                        } else {
                            latestNaviHorizonPadding2dPx
                        }
                        val livePos = motionFrameFlow?.value?.position ?: latestVehiclePosition
                        val liveBearing = motionFrameFlow?.value?.bearingDegrees ?: latestVehicleBearing
                        map.moveCamera(
                            CameraUpdateFactory.newCameraPosition(
                                CameraPosition.Builder()
                                    .target(LatLng(livePos.latitude, livePos.longitude))
                                    .bearing(liveBearing)
                                    .tilt(liveTilt)
                                    .zoom(clampedZoom)
                                    .padding(naviLeftPaddingPx, topPad, latestNaviRightPaddingPx, latestNaviBottomPaddingPx)
                                    .build(),
                            ),
                        )
                    }

                    override fun onScaleEnd(detector: StandardScaleGestureDetector) {
                        if (isScaleGestureActive[0]) {
                            isScaleGestureActive[0] = false
                            lastScaleEndMs[0] = System.currentTimeMillis()
                            scalePrevSpan[0] = 0f
                        }
                    }
                })
                map.addOnCameraMoveStartedListener { reason ->
                    if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                        isGestureActive[0] = true
                        isGestureMoving = true
                        map.style?.let { st -> setAll3dBuildingsVisibility(st, visible = false) }
                        val nowMs = System.currentTimeMillis()
                        val is3dShove = latestCameraMode == CameraMode.THREE_D && (
                            isShoveGestureActive[0] ||
                                runCatching { map.gesturesManager.shoveGestureDetector.isInProgress }.getOrDefault(false) ||
                                horizonController.shouldIgnorePanAfterShove(
                                    nowMs = nowMs,
                                    lastShoveEndMs = lastShoveEndMs[0],
                                )
                            )
                        val isFollowPinch = latestIsActivelyNavigating && latestIsCameraFollowing && (
                            isScaleGestureActive[0] ||
                                runCatching { map.gesturesManager.standardScaleGestureDetector.isInProgress }.getOrDefault(false) ||
                                (lastScaleEndMs[0] > 0L && (nowMs - lastScaleEndMs[0]) <= 450L)
                            )
                        if (!is3dShove && !isFollowPinch) {
                            latestOnUserPannedMap()
                        }
                    }
                }
                map.addOnCameraMoveListener {
                    val style = map.style ?: return@addOnCameraMoveListener
                    if (!style.isFullyLoaded) return@addOnCameraMoveListener
                    val z = map.cameraPosition.zoom
                    if (kotlin.math.abs(z - lastPrismZoom[0]) >= 0.15) {
                        lastPrismZoom[0] = z
                        updateVehiclePrismOverlay(
                            style = style,
                            vehiclePosition = latestVehiclePosition,
                            vehicleBearingDegrees = latestVehicleBearing,
                            positionSource = latestPositionSource,
                            zoom = z,
                            isInTunnel = lastPrismInTunnel[0],
                        )
                    }
                }
                map.addOnCameraIdleListener {
                    if (isGestureActive[0]) {
                        isGestureActive[0] = false
                        isGestureMoving = false
                        map.style?.let { st ->
                            setAll3dBuildingsVisibility(st, visible = latestHorizonConfig.show3dBuildings)
                        }
                    }
                    runCatching {
                        val b = map.projection.visibleRegion.latLngBounds
                        val zoom = map.cameraPosition.zoom
                        val camBearing = map.cameraPosition.bearing
                        val bDiff = if (lastBorderCameraBearing[0].isNaN()) {
                            180.0
                        } else {
                            kotlin.math.abs(((camBearing - lastBorderCameraBearing[0] + 540.0) % 360.0) - 180.0)
                        }
                        if (bDiff >= 15.0) {
                            val style = map.style
                            if (style != null && style.isFullyLoaded) {
                                lastBorderCameraBearing[0] = camBearing
                                updateRouteBordersOverlay(style, activeRoute, camBearing)
                            }
                        }
                        val nextLod = RouteGeometry.lodTierForZoom(zoom)
                        if (nextLod != routeLodTier) {
                            routeLodTier = nextLod
                        }
                        latestOnViewportIdle(
                            BoundingBox(
                                southWest = GeoPoint(b.latitudeSouth, b.longitudeWest),
                                northEast = GeoPoint(b.latitudeNorth, b.longitudeEast),
                            ),
                            zoom,
                        )
                    }
                }
                map.addOnMapClickListener { latLng ->
                    val screenPt = map.projection.toScreenLocation(latLng)
                    val hitBox = RectF(
                        screenPt.x - incidentHitRadiusPx,
                        screenPt.y - incidentHitRadiusPx,
                        screenPt.x + incidentHitRadiusPx,
                        screenPt.y + incidentHitRadiusPx,
                    )
                    val searchPreviewBox = RectF(
                        screenPt.x - searchPreviewHitRadiusPx,
                        screenPt.y - searchPreviewHitRadiusPx,
                        screenPt.x + searchPreviewHitRadiusPx,
                        screenPt.y + searchPreviewHitRadiusPx,
                    )
                    val poiQueryBox = RectF(
                        screenPt.x - poiQueryRadiusPx,
                        screenPt.y - poiQueryRadiusPx,
                        screenPt.x + poiQueryRadiusPx,
                        screenPt.y + poiQueryRadiusPx,
                    )
                    val hitSearchPreview = if (latestPreviewedSearchPoi != null) {
                        runCatching {
                            map.queryRenderedFeatures(
                                searchPreviewBox,
                                SEARCH_PREVIEW_DOT_LAYER_ID,
                                SEARCH_PREVIEW_HALO_LAYER_ID,
                                SEARCH_PREVIEW_LABEL_LAYER_ID,
                            ).isNotEmpty()
                        }.getOrDefault(false)
                    } else {
                        false
                    }
                    if (hitSearchPreview) {
                        latestOnSearchPoiPinClick()
                        return@addOnMapClickListener true
                    }
                    val hitIncidentId = if (latestTrafficIncidents.isNotEmpty()) {
                        runCatching {
                            map.queryRenderedFeatures(hitBox, TRAFFIC_BADGE_LAYER_ID, TRAFFIC_LINE_LAYER_ID)
                                .firstOrNull { it.hasProperty("incidentId") }
                                ?.getStringProperty("incidentId")
                        }.getOrNull()
                    } else {
                        null
                    }
                    if (hitIncidentId != null) {
                        latestOnTrafficIncidentClick(hitIncidentId)
                        return@addOnMapClickListener true
                    }
                    val densityPx = density.density.toDouble().coerceAtLeast(1.0)
                    val dedupedCandidates = linkedMapOf<String, TapSnapCandidate<MapTapTarget>>()
                    val renderedSaved = if (latestSavedPlaces.isNotEmpty()) {
                        runCatching {
                            map.queryRenderedFeatures(
                                poiQueryBox,
                                SAVED_PLACES_SYMBOL_LAYER_ID,
                                SAVED_PLACES_LABEL_LAYER_ID,
                                TAPPED_POI_ENLARGED_LAYER_ID,
                            ).filter { it.hasProperty("savedId") && it.hasProperty("lat") && it.hasProperty("lon") }
                        }.getOrElse { emptyList() }
                    } else {
                        emptyList()
                    }
                    renderedSaved.forEach { feat ->
                        val savedId = feat.getStringProperty("savedId")
                        val matchedSaved = latestSavedPlaces.firstOrNull { it.id == savedId } ?: return@forEach
                        val fLat = feat.getNumberProperty("lat").toDouble()
                        val fLon = feat.getNumberProperty("lon").toDouble()
                        val fScreen = map.projection.toScreenLocation(LatLng(fLat, fLon))
                        val distDp = kotlin.math.hypot(
                            (fScreen.x - screenPt.x).toDouble(),
                            (fScreen.y - screenPt.y).toDouble(),
                        ) / densityPx
                        val key = "saved:$savedId"
                        val existing = dedupedCandidates[key]
                        if (existing == null || distDp < existing.distanceDp) {
                            dedupedCandidates[key] = TapSnapCandidate(
                                item = MapTapTarget.Saved(matchedSaved),
                                distanceDp = distDp,
                                isSavedPlace = true,
                            )
                        }
                    }
                    val renderedPois = if (latestPanPois.isNotEmpty()) {
                        runCatching {
                            map.queryRenderedFeatures(
                                poiQueryBox,
                                PAN_POI_SYMBOL_LAYER_ID,
                                PAN_POI_LABEL_LAYER_ID,
                                TAPPED_POI_ENLARGED_LAYER_ID,
                            ).filter {
                                it.hasProperty("name") &&
                                    !it.hasProperty("savedId") &&
                                    it.hasProperty("lat") &&
                                    it.hasProperty("lon")
                            }
                        }.getOrElse { emptyList() }
                    } else {
                        emptyList()
                    }
                    renderedPois.forEach { feat ->
                        val poiId = if (feat.hasProperty("poiId")) feat.getStringProperty("poiId") else null
                        val fLat = feat.getNumberProperty("lat").toDouble()
                        val fLon = feat.getNumberProperty("lon").toDouble()
                        val fName = feat.getStringProperty("name")
                        val key = "poi:${poiId ?: "$fName@$fLat,$fLon"}"
                        val fScreen = map.projection.toScreenLocation(LatLng(fLat, fLon))
                        val distDp = kotlin.math.hypot(
                            (fScreen.x - screenPt.x).toDouble(),
                            (fScreen.y - screenPt.y).toDouble(),
                        ) / densityPx
                        val existing = dedupedCandidates[key]
                        if (existing == null || distDp < existing.distanceDp) {
                            val matchedPoi = poiId?.let { id -> latestPanPois.firstOrNull { it.id == id } }
                                ?: run {
                                    val fCat = if (feat.hasProperty("category")) {
                                        runCatching {
                                            PoiCategory.valueOf(feat.getStringProperty("category"))
                                        }.getOrDefault(PoiCategory.CITY_CENTER)
                                    } else {
                                        PoiCategory.CITY_CENTER
                                    }
                                    Poi(
                                        id = poiId ?: "map-poi-$fLat-$fLon",
                                        name = fName,
                                        category = fCat,
                                        centroid = GeoPoint(fLat, fLon),
                                    )
                                }
                            dedupedCandidates[key] = TapSnapCandidate(
                                item = MapTapTarget.MapPoi(matchedPoi),
                                distanceDp = distDp,
                                isSavedPlace = false,
                            )
                        }
                    }
                    when (val selected = PoiTapSnapPolicy.selectCandidate(dedupedCandidates.values.toList())) {
                        is MapTapTarget.Saved -> latestOnSavedPlaceClick(selected.place)
                        is MapTapTarget.MapPoi -> latestOnMapPoiClick(selected.poi)
                        null -> latestOnMapClick(GeoPoint(latLng.latitude, latLng.longitude))
                    }
                    true
                }
                mapLibreMap = map
            }
            mapView
        },
    )

    if (isActivelyNavigating && isCameraFollowing) {
        val topPadPx = if (cameraMode == CameraMode.THREE_D) naviHorizonPadding3dPx else naviHorizonPadding2dPx
        val anchorXPx = (constraints.maxWidth + naviLeftPaddingPx - naviRightPaddingPx) / 2.0
        val anchorYPx = (constraints.maxHeight + topPadPx - naviBottomPaddingPx) / 2.0
        val cursorSizePx = 224f * 0.80f
        val cursorSizeDp = with(density) { cursorSizePx.toDp() }
        val cursorAlpha = when {
            overlayInTunnel && overlayPositionSource != PositionSource.GNSS -> 0.55f
            overlayInTunnel -> 0.72f
            else -> 1.0f
        }
        Image(
            bitmap = if (overlayPositionSource == PositionSource.GNSS) gnssCursorBitmap else drCursorBitmap,
            contentDescription = null,
            alpha = cursorAlpha,
            modifier = Modifier
                .size(cursorSizeDp)
                .offset {
                    IntOffset(
                        x = (anchorXPx - cursorSizePx / 2f).roundToInt(),
                        y = (anchorYPx - cursorSizePx / 2f).roundToInt(),
                    )
                },
        )
    }
    }
}

private fun ensureTerrainAnd3dLayers(
    style: Style,
    isNightTheme: Boolean,
    terrainHillshadeEnabled: Boolean,
) {
    runCatching {
        if (!terrainHillshadeEnabled) {
            if (style.getLayer(HILLSHADE_LAYER_ID) != null) {
                style.removeLayer(HILLSHADE_LAYER_ID)
            }
            if (style.getSource(DEM_SOURCE_ID) != null) {
                style.removeSource(DEM_SOURCE_ID)
            }
        } else {
            if (style.getSource(DEM_SOURCE_ID) == null) {
                val tileSet = TileSet("2.2.0", AWS_TERRARIUM_DEM_URL).apply {
                    encoding = "terrarium"
                    minZoom = 0f
                    maxZoom = 12f
                }
                style.addSource(RasterDemSource(DEM_SOURCE_ID, tileSet, 256))
            }
            if (style.getLayer(HILLSHADE_LAYER_ID) == null) {
                val hillshade = HillshadeLayer(HILLSHADE_LAYER_ID, DEM_SOURCE_ID).withProperties(
                    PropertyFactory.hillshadeExaggeration(if (isNightTheme) 0.85f else 0.72f),
                    PropertyFactory.hillshadeShadowColor(
                        if (isNightTheme) Color.parseColor("#020617") else Color.parseColor("#334155"),
                    ),
                    PropertyFactory.hillshadeHighlightColor(
                        if (isNightTheme) Color.parseColor("#64748B") else Color.parseColor("#FFFFFF"),
                    ),
                    PropertyFactory.hillshadeAccentColor(
                        if (isNightTheme) Color.parseColor("#1E293B") else Color.parseColor("#64748B"),
                    ),
                )
                // Anchor below surface roads (NOT water and NOT underground tunnel layers!)
                val anchorLayer = style.layers.firstOrNull { layer ->
                    val id = layer.id.lowercase()
                    !id.contains("tunnel") && (
                        id.contains("road") ||
                            id.contains("highway") ||
                            id.contains("motorway") ||
                            id.contains("bridge") ||
                            id.contains("street")
                        )
                } ?: style.layers.firstOrNull { it.id.contains("label", ignoreCase = true) }
                if (anchorLayer != null) {
                    style.addLayerBelow(hillshade, anchorLayer.id)
                } else {
                    style.addLayer(hillshade)
                }
            }
        }
    }

    runCatching {
        if (style.getLayer(BUILDINGS_3D_LAYER_ID) == null) {
            val vectorSource = style.sources
                .filterIsInstance<VectorSource>()
                .firstOrNull { src ->
                    src.id.contains("openmaptiles", ignoreCase = true) ||
                        src.id.contains("maptiler", ignoreCase = true)
                }
            if (vectorSource != null) {
                val buildingColor = if (isNightTheme) {
                    Color.parseColor("#2B3B52")
                } else {
                    Color.parseColor("#CBD5E1")
                }
                val buildings3d = FillExtrusionLayer(BUILDINGS_3D_LAYER_ID, vectorSource.id).apply {
                    sourceLayer = "building"
                    minZoom = 15.5f
                    setProperties(
                        PropertyFactory.fillExtrusionColor(buildingColor),
                        PropertyFactory.fillExtrusionOpacity(1.0f),
                        PropertyFactory.fillExtrusionHeight(
                            Expression.coalesce(
                                Expression.get("render_height"),
                                Expression.literal(12.0f),
                            ),
                        ),
                        PropertyFactory.fillExtrusionBase(
                            Expression.coalesce(
                                Expression.get("render_min_height"),
                                Expression.literal(0.0f),
                            ),
                        ),
                        PropertyFactory.fillExtrusionVerticalGradient(true),
                    )
                }
                val labelAnchor = style.layers.firstOrNull { it.id.contains("label", ignoreCase = true) }
                if (labelAnchor != null) {
                    style.addLayerBelow(buildings3d, labelAnchor.id)
                } else {
                    style.addLayer(buildings3d)
                }
            }
        }
    }
}

private fun resolveStyleFontStack(style: Style): Array<String> {
    for (layer in style.layers) {
        if (layer is SymbolLayer) {
            val fonts = layer.textFont.value
            if (fonts != null && fonts.isNotEmpty()) {
                return fonts
            }
        }
    }
    return arrayOf("Noto Sans Regular")
}

private fun updatePoiLabelTheme(style: Style, isNightTheme: Boolean) {
    style.getLayerAs<SymbolLayer>(PAN_POI_LABEL_LAYER_ID)?.setProperties(
        PropertyFactory.textColor(
            Expression.toColor(
                Expression.get(if (isNightTheme) "labelColorNight" else "labelColorDay"),
            ),
        ),
        PropertyFactory.textHaloColor(
            if (isNightTheme) Color.parseColor("#0F172A") else Color.WHITE,
        ),
    )
    style.getLayerAs<SymbolLayer>(SAVED_PLACES_LABEL_LAYER_ID)?.setProperties(
        PropertyFactory.textColor(
            Color.parseColor(if (isNightTheme) "#FDE68A" else "#B45309"),
        ),
        PropertyFactory.textHaloColor(
            if (isNightTheme) Color.parseColor("#0F172A") else Color.WHITE,
        ),
    )
}

private fun setAll3dBuildingsVisibility(style: Style, visible: Boolean) {
    val vis = if (visible) Property.VISIBLE else Property.NONE
    style.getLayer(BUILDINGS_3D_LAYER_ID)?.setProperties(PropertyFactory.visibility(vis))
    for (layer in style.layers) {
        if (layer.id == ROUTE_TUNNEL_3D_LAYER_ID) continue
        if (layer is FillExtrusionLayer) {
            runCatching { layer.setProperties(PropertyFactory.visibility(vis)) }
        }
    }
}

private fun applyBaseMapDeclutter(style: Style) {
    // Option A2: keep motorway, trunk, AND primary road shields, but heavily spaced across segments
    val majorRoadOnly = Expression.match(
        Expression.get("class"),
        Expression.literal(false),
        Expression.stop("motorway", true),
        Expression.stop("trunk", true),
        Expression.stop("primary", true),
    )
    for (layer in style.layers) {
        val sourceLayer = (layer as? SymbolLayer)?.sourceLayer
            ?: (layer as? FillLayer)?.sourceLayer
            ?: (layer as? FillExtrusionLayer)?.sourceLayer
        val category = HorizonLodController.classifyBaseLayer(
            layerId = layer.id,
            sourceLayer = sourceLayer,
            isFillExtrusion = layer is FillExtrusionLayer,
            isFill = layer is FillLayer,
            isSymbol = layer is SymbolLayer,
        )
        when (category) {
            BaseLayerCategory.POI -> {
                runCatching { layer.setProperties(PropertyFactory.visibility(Property.NONE)) }
            }
            BaseLayerCategory.ROAD_SHIELD -> {
                val id = layer.id.lowercase()
                val isLowCategory = "secondary" in id ||
                    "tertiary" in id ||
                    "minor" in id ||
                    "local" in id ||
                    "other" in id ||
                    "cantonal" in id ||
                    "unclassified" in id
                if (isLowCategory) {
                    runCatching { layer.setProperties(PropertyFactory.visibility(Property.NONE)) }
                } else {
                    runCatching {
                        val sym = layer as SymbolLayer
                        val existing = sym.filter
                        sym.setFilter(
                            if (existing != null) Expression.all(existing, majorRoadOnly) else majorRoadOnly,
                        )
                        sym.setProperties(
                            PropertyFactory.symbolSpacing(700f),
                            PropertyFactory.iconPadding(85f),
                            PropertyFactory.textPadding(85f),
                            PropertyFactory.iconAllowOverlap(false),
                            PropertyFactory.textAllowOverlap(false),
                        )
                    }
                }
            }
            else -> Unit
        }
        // Enlarge all base-map road/street layers by +20% for easier in-car glanceability
        if (layer is LineLayer && !layer.id.startsWith("veyo-")) {
            val sl = layer.sourceLayer.orEmpty().lowercase()
            val id = layer.id.lowercase()
            val isRoad = (sl == "transportation" ||
                "road" in id ||
                "highway" in id ||
                "street" in id ||
                "motorway" in id ||
                "trunk" in id ||
                "primary" in id ||
                "secondary" in id ||
                "tertiary" in id ||
                "path" in id ||
                "link" in id) &&
                !("rail" in id ||
                    "ferry" in id ||
                    "boundary" in id ||
                    "water" in id ||
                    "river" in id ||
                    "canal" in id ||
                    "aeroway" in id ||
                    "border" in id)
            if (isRoad) {
                runCatching {
                    val lw = layer.lineWidth
                    when {
                        lw.isExpression -> lw.expression?.let { expr ->
                            layer.setProperties(
                                PropertyFactory.lineWidth(Expression.product(expr, Expression.literal(1.20f))),
                            )
                        }
                        lw.isValue -> lw.value?.let { v ->
                            if (v > 0f) {
                                layer.setProperties(PropertyFactory.lineWidth(v * 1.20f))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun applyHorizonRenderConfig(
    map: MapLibreMap,
    style: Style?,
    config: HorizonRenderConfig,
    isGestureActive: Boolean,
) {
    runCatching {
        map.setTileLodPitchThreshold(config.tileLodPitchThresholdRadians)
        map.setTileLodMinRadius(config.tileLodMinRadius)
        map.setTileLodScale(config.tileLodScale)
        map.setTileLodZoomShift(config.tileLodZoomShift)
        map.setPrefetchesTiles(config.prefetchesTiles)
    }
    if (style == null || !style.isFullyLoaded) return
    setAll3dBuildingsVisibility(style, visible = config.show3dBuildings && !isGestureActive)
    style.getLayer(HILLSHADE_LAYER_ID)?.setProperties(
        PropertyFactory.visibility(if (config.showHillshade) Property.VISIBLE else Property.NONE),
    )
    style.getLayer(PAN_POI_LABEL_LAYER_ID)?.setProperties(
        PropertyFactory.visibility(if (config.showPoiLabels) Property.VISIBLE else Property.NONE),
    )
    for (layer in style.layers) {
        val sourceLayer = (layer as? SymbolLayer)?.sourceLayer
            ?: (layer as? FillLayer)?.sourceLayer
            ?: (layer as? FillExtrusionLayer)?.sourceLayer
        val category = HorizonLodController.classifyBaseLayer(
            layerId = layer.id,
            sourceLayer = sourceLayer,
            isFillExtrusion = layer is FillExtrusionLayer,
            isFill = layer is FillLayer,
            isSymbol = layer is SymbolLayer,
        )
        when (category) {
            BaseLayerCategory.BUILDING_2D -> runCatching {
                layer.setProperties(
                    PropertyFactory.visibility(if (config.show2dBuildings) Property.VISIBLE else Property.NONE),
                )
            }
            BaseLayerCategory.MINOR_LABEL -> runCatching {
                layer.setProperties(
                    PropertyFactory.visibility(if (config.showMinorBaseLabels) Property.VISIBLE else Property.NONE),
                )
            }
            BaseLayerCategory.PLACE_OR_ROAD_LABEL -> runCatching {
                layer.setProperties(
                    PropertyFactory.visibility(if (config.showSecondaryBaseLabels) Property.VISIBLE else Property.NONE),
                )
            }
            else -> Unit
        }
        // Enlarge all base-map road/street layers by +20% for easier in-car glanceability
        if (layer is LineLayer && !layer.id.startsWith("veyo-")) {
            val sl = layer.sourceLayer.orEmpty().lowercase()
            val id = layer.id.lowercase()
            val isRoad = (sl == "transportation" ||
                "road" in id ||
                "highway" in id ||
                "street" in id ||
                "motorway" in id ||
                "trunk" in id ||
                "primary" in id ||
                "secondary" in id ||
                "tertiary" in id ||
                "path" in id ||
                "link" in id) &&
                !("rail" in id ||
                    "ferry" in id ||
                    "boundary" in id ||
                    "water" in id ||
                    "river" in id ||
                    "canal" in id ||
                    "aeroway" in id ||
                    "border" in id)
            if (isRoad) {
                runCatching {
                    val lw = layer.lineWidth
                    when {
                        lw.isExpression -> lw.expression?.let { expr ->
                            layer.setProperties(
                                PropertyFactory.lineWidth(Expression.product(expr, Expression.literal(1.20f))),
                            )
                        }
                        lw.isValue -> lw.value?.let { v ->
                            if (v > 0f) {
                                layer.setProperties(PropertyFactory.lineWidth(v * 1.20f))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun applyOfflineNightBasePalette(style: Style) {
    val bgNight = Color.parseColor("#111827")
    val waterNight = Color.parseColor("#0C192C")
    val waterwayNight = Color.parseColor("#102A49")
    val greenNight = Color.parseColor("#152421")
    val buildingNight = Color.parseColor("#1E293B")
    val buildingOutlineNight = Color.parseColor("#2B3B52")
    val aerowayNight = Color.parseColor("#1E2536")
    val urbanNight = Color.parseColor("#161F2F")
    val defaultFillNight = Color.parseColor("#172030")
    val boundaryNight = Color.parseColor("#475569")
    val railNight = Color.parseColor("#334155")
    val casingNight = Color.parseColor("#0B1220")
    val motorwayNight = Color.parseColor("#4A6282")
    val trunkPrimaryNight = Color.parseColor("#3E5372")
    val secondaryTertiaryNight = Color.parseColor("#30425C")
    val defaultRoadNight = Color.parseColor("#243247")
    val placeLabelNight = Color.parseColor("#E2E8F0")
    val defaultLabelNight = Color.parseColor("#CBD5E1")
    val labelHaloNight = Color.parseColor("#0F172A")

    for (layer in style.layers) {
        val id = layer.id.lowercase()
        if (id.startsWith("veyo-")) continue
        runCatching {
            when (layer) {
                is BackgroundLayer -> layer.setProperties(
                    PropertyFactory.backgroundColor(bgNight),
                )
                is FillLayer -> when {
                    "water" in id || "river" in id || "lake" in id || "ocean" in id ->
                        layer.setProperties(PropertyFactory.fillColor(waterNight))
                    "park" in id || "grass" in id || "wood" in id || "forest" in id ||
                        "green" in id || "landcover" in id || "glacier" in id || "ice" in id ->
                        layer.setProperties(PropertyFactory.fillColor(greenNight))
                    "building" in id ->
                        layer.setProperties(
                            PropertyFactory.fillColor(buildingNight),
                            PropertyFactory.fillOutlineColor(buildingOutlineNight),
                        )
                    "aeroway" in id || "runway" in id || "apron" in id ->
                        layer.setProperties(PropertyFactory.fillColor(aerowayNight))
                    "residential" in id || "urban" in id || "industrial" in id ||
                        "commercial" in id || "landuse" in id || "cemetery" in id ||
                        "school" in id || "hospital" in id ->
                        layer.setProperties(PropertyFactory.fillColor(urbanNight))
                    else ->
                        layer.setProperties(PropertyFactory.fillColor(defaultFillNight))
                }
                is FillExtrusionLayer -> layer.setProperties(
                    PropertyFactory.fillExtrusionColor(buildingNight),
                )
                is LineLayer -> when {
                    "waterway" in id || "river" in id || "stream" in id ->
                        layer.setProperties(PropertyFactory.lineColor(waterwayNight))
                    "boundary" in id || "border" in id || "admin" in id ->
                        layer.setProperties(PropertyFactory.lineColor(boundaryNight))
                    "rail" in id || "transit" in id || "ferry" in id ->
                        layer.setProperties(PropertyFactory.lineColor(railNight))
                    "casing" in id || "outline" in id ->
                        layer.setProperties(PropertyFactory.lineColor(casingNight))
                    "motorway" in id || "highway" in id ->
                        layer.setProperties(PropertyFactory.lineColor(motorwayNight))
                    "trunk" in id || "primary" in id ->
                        layer.setProperties(PropertyFactory.lineColor(trunkPrimaryNight))
                    "secondary" in id || "tertiary" in id ->
                        layer.setProperties(PropertyFactory.lineColor(secondaryTertiaryNight))
                    else ->
                        layer.setProperties(PropertyFactory.lineColor(defaultRoadNight))
                }
                is SymbolLayer -> when {
                    "city" in id || "town" in id || "capital" in id ||
                        "country" in id || "state" in id || "place" in id ->
                        layer.setProperties(
                            PropertyFactory.textColor(placeLabelNight),
                            PropertyFactory.textHaloColor(labelHaloNight),
                            PropertyFactory.textHaloWidth(1.5f),
                        )
                    else ->
                        layer.setProperties(
                            PropertyFactory.textColor(defaultLabelNight),
                            PropertyFactory.textHaloColor(labelHaloNight),
                            PropertyFactory.textHaloWidth(1.2f),
                        )
                }
            }
        }
    }
}

private fun ensureOverlayLayers(style: Style, isNightTheme: Boolean) {
    val styleFonts = resolveStyleFontStack(style)
    if (style.getSource(ALT_ROUTE_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(ALT_ROUTE_SOURCE_ID))
    }
    if (style.getLayer(ALT_ROUTE_CASING_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ALT_ROUTE_CASING_LAYER_ID, ALT_ROUTE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Expression.get("casingColor")),
                PropertyFactory.lineOpacity(0.9f),
                PropertyFactory.lineWidth(8.5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getLayer(ALT_ROUTE_LINE_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ALT_ROUTE_LINE_LAYER_ID, ALT_ROUTE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Expression.get("color")),
                PropertyFactory.lineOpacity(0.92f),
                PropertyFactory.lineWidth(5.5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }

    // Already-driven track behind the car: muted dark navy-cyan rendered BELOW the upcoming bright-blue route
    // so overlapping loops / switchbacks / out-and-back stops always show the forward path clearly on top.
    if (style.getSource(ROUTE_DRIVEN_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(ROUTE_DRIVEN_SOURCE_ID))
    }
    if (style.getLayer(ROUTE_DRIVEN_CASING_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ROUTE_DRIVEN_CASING_LAYER_ID, ROUTE_DRIVEN_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.parseColor("#082F49")),
                PropertyFactory.lineOpacity(0.82f),
                PropertyFactory.lineWidth(
                    Expression.interpolate(
                        Expression.exponential(1.4f),
                        Expression.zoom(),
                        Expression.stop(8, 9.5f),
                        Expression.stop(13, 15f),
                        Expression.stop(16, 20f),
                        Expression.stop(18, 26f),
                    ),
                ),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getLayer(ROUTE_DRIVEN_LINE_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ROUTE_DRIVEN_LINE_LAYER_ID, ROUTE_DRIVEN_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.parseColor("#155E75")),
                PropertyFactory.lineOpacity(0.90f),
                PropertyFactory.lineWidth(
                    Expression.interpolate(
                        Expression.exponential(1.4f),
                        Expression.zoom(),
                        Expression.stop(8, 6.0f),
                        Expression.stop(13, 9.8f),
                        Expression.stop(16, 13.5f),
                        Expression.stop(18, 18f),
                    ),
                ),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }

    if (style.getSource(ROUTE_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(ROUTE_SOURCE_ID))
    }
    if (style.getLayer(ROUTE_GLOW_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ROUTE_GLOW_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.parseColor("#0EA5E9")),
                PropertyFactory.lineBlur(10f),
                PropertyFactory.lineOpacity(0.55f),
                PropertyFactory.lineWidth(
                    Expression.interpolate(
                        Expression.exponential(1.4f),
                        Expression.zoom(),
                        Expression.stop(8, 18f),
                        Expression.stop(13, 28f),
                        Expression.stop(16, 39f),
                        Expression.stop(18, 52f),
                    ),
                ),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getLayer(ROUTE_CASING_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ROUTE_CASING_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.parseColor("#0284C7")),
                PropertyFactory.lineWidth(
                    Expression.interpolate(
                        Expression.exponential(1.4f),
                        Expression.zoom(),
                        Expression.stop(8, 11f),
                        Expression.stop(13, 17.5f),
                        Expression.stop(16, 23.5f),
                        Expression.stop(18, 31f),
                    ),
                ),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getLayer(ROUTE_LINE_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ROUTE_LINE_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.parseColor("#38BDF8")),
                PropertyFactory.lineWidth(
                    Expression.interpolate(
                        Expression.exponential(1.4f),
                        Expression.zoom(),
                        Expression.stop(8, 7.2f),
                        Expression.stop(13, 11.8f),
                        Expression.stop(16, 16.2f),
                        Expression.stop(18, 22f),
                    ),
                ),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getLayer(ROUTE_CORE_HIGHLIGHT_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ROUTE_CORE_HIGHLIGHT_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.parseColor("#E0F2FE")),
                PropertyFactory.lineBlur(1.5f),
                PropertyFactory.lineOpacity(0.82f),
                PropertyFactory.lineWidth(
                    Expression.interpolate(
                        Expression.exponential(1.4f),
                        Expression.zoom(),
                        Expression.stop(8, 2.4f),
                        Expression.stop(13, 3.9f),
                        Expression.stop(16, 5.4f),
                        Expression.stop(18, 7.2f),
                    ),
                ),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }

    // Smooth curved 3D tunnel tube + upright silver-rimmed arched portal mouths
    if (style.getSource(ROUTE_TUNNEL_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(ROUTE_TUNNEL_SOURCE_ID))
    }
    if (style.getLayer(ROUTE_TUNNEL_SHADOW_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ROUTE_TUNNEL_SHADOW_LAYER_ID, ROUTE_TUNNEL_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.parseColor("#020617")),
                PropertyFactory.lineBlur(9f),
                PropertyFactory.lineOpacity(0.75f),
                PropertyFactory.lineWidth(
                    Expression.interpolate(
                        Expression.exponential(1.4f),
                        Expression.zoom(),
                        Expression.stop(8, 14f),
                        Expression.stop(13, 22f),
                        Expression.stop(16, 30f),
                        Expression.stop(18, 38f),
                    ),
                ),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getLayer(ROUTE_TUNNEL_CASING_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ROUTE_TUNNEL_CASING_LAYER_ID, ROUTE_TUNNEL_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.parseColor("#94A3B8")),
                PropertyFactory.lineWidth(
                    Expression.interpolate(
                        Expression.exponential(1.4f),
                        Expression.zoom(),
                        Expression.stop(8, 10f),
                        Expression.stop(13, 16f),
                        Expression.stop(16, 23f),
                        Expression.stop(18, 30f),
                    ),
                ),
                PropertyFactory.lineOpacity(0.92f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getLayer(ROUTE_TUNNEL_LINE_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ROUTE_TUNNEL_LINE_LAYER_ID, ROUTE_TUNNEL_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.parseColor("#233044")),
                PropertyFactory.lineWidth(
                    Expression.interpolate(
                        Expression.exponential(1.4f),
                        Expression.zoom(),
                        Expression.stop(8, 6.5f),
                        Expression.stop(13, 11.5f),
                        Expression.stop(16, 17.5f),
                        Expression.stop(18, 23.5f),
                    ),
                ),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getLayer(ROUTE_TUNNEL_HIGHLIGHT_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ROUTE_TUNNEL_HIGHLIGHT_LAYER_ID, ROUTE_TUNNEL_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.parseColor("#475569")),
                PropertyFactory.lineBlur(2.5f),
                PropertyFactory.lineOpacity(0.55f),
                PropertyFactory.lineWidth(
                    Expression.interpolate(
                        Expression.exponential(1.4f),
                        Expression.zoom(),
                        Expression.stop(8, 3.5f),
                        Expression.stop(13, 6.5f),
                        Expression.stop(16, 10f),
                        Expression.stop(18, 13.5f),
                    ),
                ),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getLayer(ROUTE_TUNNEL_DASH_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ROUTE_TUNNEL_DASH_LAYER_ID, ROUTE_TUNNEL_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.parseColor("#E2E8F0")),
                PropertyFactory.lineWidth(2.6f),
                PropertyFactory.lineDasharray(arrayOf(3.0f, 3.0f)),
                PropertyFactory.lineOpacity(0.90f),
            ),
        )
    }
    if (style.getSource(ROUTE_TUNNEL_3D_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(ROUTE_TUNNEL_3D_SOURCE_ID))
    }
    if (style.getLayer(ROUTE_TUNNEL_3D_LAYER_ID) == null) {
        style.addLayer(
            FillExtrusionLayer(ROUTE_TUNNEL_3D_LAYER_ID, ROUTE_TUNNEL_3D_SOURCE_ID).apply {
                minZoom = 11.5f
                setProperties(
                    PropertyFactory.fillExtrusionColor(Expression.get("color")),
                    PropertyFactory.fillExtrusionBase(Expression.get("base")),
                    PropertyFactory.fillExtrusionHeight(Expression.get("height")),
                    PropertyFactory.fillExtrusionOpacity(0.76f),
                    PropertyFactory.fillExtrusionVerticalGradient(true),
                )
            },
        )
    }

    // Direction-aware border crossing badges directly on the route line
    if (style.getSource(ROUTE_BORDERS_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(ROUTE_BORDERS_SOURCE_ID))
    }
    if (style.getLayer(ROUTE_BORDERS_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(ROUTE_BORDERS_LAYER_ID, ROUTE_BORDERS_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(Expression.get("icon")),
                PropertyFactory.iconSize(0.84f),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
        )
    }

    // Highlighted stretch overlay for a selected toll section, tunnel, car train, or ferry
    if (style.getSource(SELECTED_STRETCH_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(SELECTED_STRETCH_SOURCE_ID))
    }
    if (style.getLayer(SELECTED_STRETCH_CASING_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(SELECTED_STRETCH_CASING_LAYER_ID, SELECTED_STRETCH_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.WHITE),
                PropertyFactory.lineWidth(14f),
                PropertyFactory.lineOpacity(0.95f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getLayer(SELECTED_STRETCH_LINE_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(SELECTED_STRETCH_LINE_LAYER_ID, SELECTED_STRETCH_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Expression.get("color")),
                PropertyFactory.lineWidth(9f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }

    if (style.getSource(TRAFFIC_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(TRAFFIC_SOURCE_ID))
    }
    if (style.getLayer(TRAFFIC_LINE_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(TRAFFIC_LINE_LAYER_ID, TRAFFIC_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Expression.get("color")),
                PropertyFactory.lineWidth(7.5f),
                PropertyFactory.lineOpacity(0.94f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    // Pulsating directional flow chevrons aligned along the exact traffic direction (TomTom style)
    if (style.getLayer(TRAFFIC_FLOW_ARROWS_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(TRAFFIC_FLOW_ARROWS_LAYER_ID, TRAFFIC_SOURCE_ID).withProperties(
                PropertyFactory.symbolPlacement(Property.SYMBOL_PLACEMENT_LINE),
                PropertyFactory.symbolSpacing(34f),
                PropertyFactory.iconImage(IMG_FLOW_CHEVRON_0),
                PropertyFactory.iconSize(0.72f),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_MAP),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
        )
    }

    // Road-hugging white turn-by-turn arrow at upcoming maneuver junction
    if (style.getSource(MANEUVER_ARROW_LINE_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(MANEUVER_ARROW_LINE_SOURCE_ID))
    }
    if (style.getLayer(MANEUVER_ARROW_CASING_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(MANEUVER_ARROW_CASING_LAYER_ID, MANEUVER_ARROW_LINE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.parseColor("#0F172A")),
                PropertyFactory.lineWidth(17.5f),
                PropertyFactory.lineOpacity(0.92f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getLayer(MANEUVER_ARROW_LINE_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(MANEUVER_ARROW_LINE_LAYER_ID, MANEUVER_ARROW_LINE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.WHITE),
                PropertyFactory.lineWidth(11.5f),
                PropertyFactory.lineOpacity(0.98f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getSource(MANEUVER_ARROW_HEAD_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(MANEUVER_ARROW_HEAD_SOURCE_ID))
    }
    if (style.getLayer(MANEUVER_ARROW_HEAD_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(MANEUVER_ARROW_HEAD_LAYER_ID, MANEUVER_ARROW_HEAD_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(IMG_TURN_ARROW_HEAD),
                PropertyFactory.iconSize(1.28f),
                PropertyFactory.iconRotate(Expression.get("bearing")),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_MAP),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
        )
    }

    if (style.getSource(PAN_POI_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(PAN_POI_SOURCE_ID))
    }
    // Place POI text labels BELOW POI pictogram icons (MapLibre evaluates symbol layers top-down),
    // and reveal text labels only at street/town zoom (z >= 13.5) so zoomed-out views stay crisp
    // with unobstructed pictogram circles and labels NEVER steal collision space from icons.
    if (style.getLayer(PAN_POI_LABEL_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(PAN_POI_LABEL_LAYER_ID, PAN_POI_SOURCE_ID).apply {
                minZoom = 13.5f
                setProperties(
                    PropertyFactory.textFont(styleFonts),
                    PropertyFactory.textField(Expression.get("shortName")),
                    PropertyFactory.textSize(11f),
                    PropertyFactory.textMaxWidth(8.5f),
                    PropertyFactory.textVariableAnchor(arrayOf("right", "left", "bottom", "top")),
                    PropertyFactory.textRadialOffset(2.0f),
                    PropertyFactory.textJustify(Property.TEXT_JUSTIFY_AUTO),
                    PropertyFactory.symbolSortKey(Expression.get("priority")),
                    PropertyFactory.textColor(
                        Expression.toColor(
                            Expression.get(if (isNightTheme) "labelColorNight" else "labelColorDay"),
                        ),
                    ),
                    PropertyFactory.textHaloColor(
                        if (isNightTheme) Color.parseColor("#0F172A") else Color.WHITE,
                    ),
                    PropertyFactory.textHaloWidth(1.6f),
                    PropertyFactory.textAllowOverlap(false),
                )
            },
        )
    }
    if (style.getLayer(PAN_POI_SYMBOL_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(PAN_POI_SYMBOL_LAYER_ID, PAN_POI_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(Expression.get("icon")),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconSize(0.84f),
                PropertyFactory.iconPadding(3f),
                PropertyFactory.symbolSortKey(Expression.get("priority")),
                PropertyFactory.iconAllowOverlap(false),
                PropertyFactory.iconIgnorePlacement(false),
            ),
        )
    }

    // Locally saved favorite places: always visible across ALL zoom levels (even zoomed out)
    if (style.getSource(SAVED_PLACES_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(SAVED_PLACES_SOURCE_ID))
    }
    if (style.getLayer(SAVED_PLACES_LABEL_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(SAVED_PLACES_LABEL_LAYER_ID, SAVED_PLACES_SOURCE_ID).withProperties(
                PropertyFactory.textFont(styleFonts),
                PropertyFactory.textField(Expression.get("name")),
                PropertyFactory.textSize(12f),
                PropertyFactory.textMaxWidth(11f),
                PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
                PropertyFactory.textOffset(arrayOf(0f, 0.35f)),
                PropertyFactory.textJustify(Property.TEXT_JUSTIFY_CENTER),
                PropertyFactory.textColor(Color.parseColor(if (isNightTheme) "#FDE68A" else "#B45309")),
                PropertyFactory.textHaloColor(if (isNightTheme) Color.parseColor("#0F172A") else Color.WHITE),
                PropertyFactory.textHaloWidth(2.2f),
                PropertyFactory.textAllowOverlap(true),
                PropertyFactory.textIgnorePlacement(true),
            ),
        )
    }
    if (style.getLayer(SAVED_PLACES_SYMBOL_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(SAVED_PLACES_SYMBOL_LAYER_ID, SAVED_PLACES_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(IMG_POI_SAVED),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconSize(0.88f),
                PropertyFactory.iconPadding(2f),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(false),
            ),
        )
    }

    if (style.getSource(TRAFFIC_BADGE_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(TRAFFIC_BADGE_SOURCE_ID))
    }
    if (style.getLayer(TRAFFIC_BADGE_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(TRAFFIC_BADGE_LAYER_ID, TRAFFIC_BADGE_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(Expression.get("icon")),
                PropertyFactory.iconSize(0.68f),
                PropertyFactory.iconAllowOverlap(false),
                PropertyFactory.iconIgnorePlacement(false),
            ),
        )
    }

    if (style.getSource(PINS_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(PINS_SOURCE_ID))
    }
    if (style.getLayer(ORIGIN_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(ORIGIN_LAYER_ID, PINS_SOURCE_ID).withProperties(
                PropertyFactory.circleColor(Color.parseColor("#10B981")),
                PropertyFactory.circleRadius(7f),
                PropertyFactory.circleStrokeColor(Color.WHITE),
                PropertyFactory.circleStrokeWidth(2.5f),
            ).withFilter(Expression.eq(Expression.get("kind"), Expression.literal("origin"))),
        )
    }
    if (style.getLayer(WAYPOINT_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(WAYPOINT_LAYER_ID, PINS_SOURCE_ID).withProperties(
                PropertyFactory.circleColor(Color.parseColor("#F59E0B")),
                PropertyFactory.circleRadius(7.5f),
                PropertyFactory.circleStrokeColor(Color.WHITE),
                PropertyFactory.circleStrokeWidth(2.5f),
            ).withFilter(Expression.eq(Expression.get("kind"), Expression.literal("waypoint"))),
        )
    }
    if (style.getLayer(DEST_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(DEST_LAYER_ID, PINS_SOURCE_ID).withProperties(
                PropertyFactory.circleColor(Color.parseColor("#F43F5E")),
                PropertyFactory.circleRadius(8f),
                PropertyFactory.circleStrokeColor(Color.WHITE),
                PropertyFactory.circleStrokeWidth(2.5f),
            ).withFilter(Expression.eq(Expression.get("kind"), Expression.literal("destination"))),
        )
    }
    if (style.getSource(TAPPED_POI_ENLARGED_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(TAPPED_POI_ENLARGED_SOURCE_ID))
    }
    if (style.getLayer(TAPPED_POI_ENLARGED_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(TAPPED_POI_ENLARGED_LAYER_ID, TAPPED_POI_ENLARGED_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(Expression.get("icon")),
                PropertyFactory.iconSize(Expression.get("scale")),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
        )
    }

    // Highlighted pin + text label for whichever TomTom Route Bar event was clicked
    if (style.getSource(SELECTED_EVENT_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(SELECTED_EVENT_SOURCE_ID))
    }
    if (style.getLayer(SELECTED_EVENT_HALO_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(SELECTED_EVENT_HALO_LAYER_ID, SELECTED_EVENT_SOURCE_ID).withProperties(
                PropertyFactory.circleColor(Expression.get("color")),
                PropertyFactory.circleOpacity(0.32f),
                PropertyFactory.circleRadius(20f),
            ),
        )
    }
    if (style.getLayer(SELECTED_EVENT_DOT_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(SELECTED_EVENT_DOT_LAYER_ID, SELECTED_EVENT_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(Expression.get("icon")),
                PropertyFactory.iconSize(0.84f),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
        )
    }
    if (style.getLayer(SELECTED_EVENT_LABEL_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(SELECTED_EVENT_LABEL_LAYER_ID, SELECTED_EVENT_SOURCE_ID).withProperties(
                PropertyFactory.textFont(styleFonts),
                PropertyFactory.textField(Expression.get("label")),
                PropertyFactory.textSize(12f),
                PropertyFactory.textOffset(arrayOf(0f, -2.5f)),
                PropertyFactory.textColor(Color.WHITE),
                PropertyFactory.textHaloColor(Color.parseColor("#0F172A")),
                PropertyFactory.textHaloWidth(2f),
                PropertyFactory.textAllowOverlap(true),
            ),
        )
    }

    // Clickable search-result preview teardrop pin + label (tapping it opens the standard Route-there menu)
    if (style.getSource(SEARCH_PREVIEW_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(SEARCH_PREVIEW_SOURCE_ID))
    }
    if (style.getLayer(SEARCH_PREVIEW_HALO_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(SEARCH_PREVIEW_HALO_LAYER_ID, SEARCH_PREVIEW_SOURCE_ID).withProperties(
                PropertyFactory.circleColor(Color.parseColor("#0EA5E9")),
                PropertyFactory.circleOpacity(0.28f),
                PropertyFactory.circleRadius(24f),
            ),
        )
    }
    if (style.getLayer(SEARCH_PREVIEW_DOT_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(SEARCH_PREVIEW_DOT_LAYER_ID, SEARCH_PREVIEW_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(IMG_SEARCH_PIN),
                PropertyFactory.iconSize(0.88f),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
        )
    }
    if (style.getLayer(SEARCH_PREVIEW_LABEL_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(SEARCH_PREVIEW_LABEL_LAYER_ID, SEARCH_PREVIEW_SOURCE_ID).withProperties(
                PropertyFactory.textFont(styleFonts),
                PropertyFactory.textField(Expression.get("label")),
                PropertyFactory.textSize(12.5f),
                PropertyFactory.textOffset(arrayOf(0f, -3.5f)),
                PropertyFactory.textColor(Color.WHITE),
                PropertyFactory.textHaloColor(Color.parseColor("#0369A1")),
                PropertyFactory.textHaloWidth(2.4f),
                PropertyFactory.textAllowOverlap(true),
            ),
        )
    }

    // Midpoint time & distance badges on Primary + Alternative routes during Route Planning mode
    if (style.getSource(ROUTE_LABELS_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(ROUTE_LABELS_SOURCE_ID))
    }
    if (style.getLayer(ROUTE_LABELS_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(ROUTE_LABELS_LAYER_ID, ROUTE_LABELS_SOURCE_ID).withProperties(
                PropertyFactory.textFont(styleFonts),
                PropertyFactory.textField(Expression.get("label")),
                PropertyFactory.textSize(11.5f),
                PropertyFactory.textColor(Color.WHITE),
                PropertyFactory.textHaloColor(Expression.toColor(Expression.get("haloColor"))),
                PropertyFactory.textHaloWidth(2.6f),
                PropertyFactory.textAllowOverlap(true),
                PropertyFactory.textIgnorePlacement(true),
            ),
        )
    }

    // High-DPI smooth glowing rounded 3D car cursor symbol (matching concept B & zero triangulation cost)
    if (style.getSource(VEHICLE_CURSOR_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(VEHICLE_CURSOR_SOURCE_ID))
    }
    if (style.getLayer(VEHICLE_CURSOR_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(VEHICLE_CURSOR_LAYER_ID, VEHICLE_CURSOR_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(Expression.get("icon")),
                PropertyFactory.iconOpacity(Expression.get("opacity")),
                PropertyFactory.iconRotate(Expression.get("bearing")),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_MAP),
                PropertyFactory.iconSize(0.80f),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
        )
    }
}

private fun findMostDivergentPoint(
    route: Route,
    compareAgainst: List<Route>,
    fallbackFraction: Double,
): GeoPoint {
    val fractions = listOf(
        0.08, 0.14, 0.20, 0.26, 0.32, 0.38, 0.44, 0.50,
        0.56, 0.62, 0.68, 0.74, 0.80, 0.86, 0.92,
    )
    val sampled = fractions.map { frac ->
        RouteGeometry.sampleAlongRoute(route, route.totalDistanceMeters * frac).location
    }

    fun pickBest(refs: List<Route>): Pair<GeoPoint, Double>? {
        val validRefs = refs.filter { it.geometry.size >= 2 }
        if (validRefs.isEmpty()) return null
        return sampled
            .map { pt ->
                val minCrossTrack = validRefs.minOf { ref ->
                    RouteGeometry.projectOntoRoute(ref, pt).crossTrackMeters
                }
                pt to minCrossTrack
            }
            .maxByOrNull { it.second }
    }

    val bestAll = pickBest(compareAgainst)
    if (bestAll != null && bestAll.second >= 150.0) {
        return bestAll.first
    }
    if (compareAgainst.size > 1) {
        val bestPrimary = pickBest(listOf(compareAgainst.first()))
        if (bestPrimary != null && bestPrimary.second >= 150.0) {
            return bestPrimary.first
        }
    }
    return RouteGeometry.sampleAlongRoute(route, route.totalDistanceMeters * fallbackFraction).location
}

private fun updatePrimaryRouteProgressSplit(
    style: Style,
    activeRoute: Route?,
    progressMeters: Double,
    lodTier: RouteLodTier,
) {
    val drivenSource = style.getSourceAs<GeoJsonSource>(ROUTE_DRIVEN_SOURCE_ID)
    val routeSource = style.getSourceAs<GeoJsonSource>(ROUTE_SOURCE_ID)
    if (activeRoute == null || activeRoute.geometry.size < 2) {
        drivenSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
        routeSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
        return
    }
    val (drivenPts, remainingPts) = RouteGeometry.splitPolylineAtDistance(
        route = activeRoute,
        splitDistanceMeters = progressMeters,
        lodTier = lodTier,
    )
    if (drivenPts.size >= 2) {
        drivenSource?.setGeoJson(
            Feature.fromGeometry(LineString.fromLngLats(drivenPts.map { Point.fromLngLat(it.longitude, it.latitude) })),
        )
    } else {
        drivenSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
    }
    if (remainingPts.size >= 2) {
        routeSource?.setGeoJson(
            Feature.fromGeometry(LineString.fromLngLats(remainingPts.map { Point.fromLngLat(it.longitude, it.latitude) })),
        )
    } else {
        routeSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
    }
}

private fun updateRouteOverlays(
    style: Style,
    activeRoute: Route?,
    alternativeRoutes: List<Route>,
    showAlternativeRoutes: Boolean,
    detourProposal: DetourProposal? = null,
    hasSelectedCorridorItem: Boolean,
    lodTier: RouteLodTier,
    drivenProgressMeters: Double = 0.0,
) {
    // 1. Alternative routes (during preview) OR proposed Detour route (vivid emerald green during navigation!)
    val altSource = style.getSourceAs<GeoJsonSource>(ALT_ROUTE_SOURCE_ID)
    val altPalette = if (detourProposal != null) {
        listOf("#22C55E" to "#065F46") // Detour: vivid Emerald Green
    } else {
        listOf(
            "#14B8A6" to "#0F766E", // Alt 1: Teal
            "#A855F7" to "#6B21A8", // Alt 2: Violet
        )
    }
    val altFeatures = if (showAlternativeRoutes) {
        alternativeRoutes
            .filter { it.geometry.size >= 2 }
            .mapIndexed { idx, alt ->
                val (coreHex, casingHex) = altPalette.getOrElse(idx) { "#14B8A6" to "#0F766E" }
                val pts = RouteGeometry.geometryForLod(alt, lodTier).map { Point.fromLngLat(it.longitude, it.latitude) }
                Feature.fromGeometry(LineString.fromLngLats(pts)).apply {
                    addStringProperty("color", coreHex)
                    addStringProperty("casingColor", casingHex)
                }
            }
            .reversed()
    } else {
        emptyList()
    }
    altSource?.setGeoJson(FeatureCollection.fromFeatures(altFeatures))

    // 1b. Route midpoint time + km badges (shown during planning OR live detour review!)
    val routeLabelsSource = style.getSourceAs<GeoJsonSource>(ROUTE_LABELS_SOURCE_ID)
    if (showAlternativeRoutes && activeRoute != null && alternativeRoutes.isNotEmpty() && !hasSelectedCorridorItem) {
        val labelFeatures = mutableListOf<Feature>()
        if (detourProposal != null) {
            val savedMin = (detourProposal.timeSavedSeconds / 60L).coerceAtLeast(1L)
            val delayMin = (detourProposal.incident.delaySeconds / 60L).coerceAtLeast(1L)
            val jamPt = detourProposal.incident.location
            labelFeatures += Feature.fromGeometry(Point.fromLngLat(jamPt.longitude, jamPt.latitude)).apply {
                addStringProperty("label", "Current • +$delayMin min")
                addStringProperty("haloColor", "#B91C1C")
            }
            val detour = detourProposal.detourRoute
            if (detour.geometry.size >= 2) {
                val incidentAheadM = ((detourProposal.incident.routeDistanceMeters ?: (drivenProgressMeters + 5_000.0)) - drivenProgressMeters)
                    .coerceAtLeast(500.0)
                val bypass = RouteGeometry.analyzeDetourBypass(
                    activeRoute = activeRoute,
                    detourRoute = detour,
                    activeProgressMeters = drivenProgressMeters,
                    incidentAheadMeters = incidentAheadM,
                    incidentLengthMeters = detourProposal.incident.lengthMeters,
                )
                val mid = bypass.peakDivergencePoint
                labelFeatures += Feature.fromGeometry(Point.fromLngLat(mid.longitude, mid.latitude)).apply {
                    addStringProperty("label", "Detour • -$savedMin min")
                    addStringProperty("haloColor", "#059669")
                }
            }
        } else {
            val mainMid = RouteGeometry.sampleAlongRoute(activeRoute, activeRoute.totalDistanceMeters * 0.5).location
            labelFeatures += Feature.fromGeometry(Point.fromLngLat(mainMid.longitude, mainMid.latitude)).apply {
                addStringProperty("label", "Selected • ${formatMapRouteLabel(activeRoute)}")
                addStringProperty("haloColor", "#0369A1")
            }
            alternativeRoutes.forEachIndexed { idx, alt ->
                if (alt.geometry.size >= 2) {
                    val fallbackFrac = if (idx == 0) 0.42 else 0.58
                    val compareAgainst = if (idx == 0) {
                        listOf(activeRoute)
                    } else {
                        listOf(activeRoute) + alternativeRoutes.take(idx)
                    }
                    val mid = findMostDivergentPoint(alt, compareAgainst, fallbackFrac)
                    val halo = altPalette.getOrElse(idx) { "#14B8A6" to "#0F766E" }.second
                    labelFeatures += Feature.fromGeometry(Point.fromLngLat(mid.longitude, mid.latitude)).apply {
                        addStringProperty("label", "Alt ${idx + 1} • ${formatMapRouteLabel(alt)}")
                        addStringProperty("haloColor", halo)
                    }
                }
            }
        }
        routeLabelsSource?.setGeoJson(FeatureCollection.fromFeatures(labelFeatures))
    } else {
        routeLabelsSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
    }

    // 2. Primary route split into already-driven dark cyan (behind) + bright neon sky-blue (ahead)
    val tunnelSource = style.getSourceAs<GeoJsonSource>(ROUTE_TUNNEL_SOURCE_ID)
    val tunnel3dSource = style.getSourceAs<GeoJsonSource>(ROUTE_TUNNEL_3D_SOURCE_ID)
    updatePrimaryRouteProgressSplit(
        style = style,
        activeRoute = activeRoute,
        progressMeters = drivenProgressMeters,
        lodTier = lodTier,
    )
    if (activeRoute != null && activeRoute.geometry.size >= 2) {
        val tunnelLineFeatures = mutableListOf<Feature>()
        val tunnel3dFeatures = mutableListOf<Feature>()
        activeRoute.dynamicCorridorItems
            .asSequence()
            .filter { it.type == CorridorItemType.TUNNEL && it.lengthMeters > 0.0 }
            .forEach { tunnel ->
                val slice = RouteGeometry.slicePolyline(
                    route = activeRoute,
                    startDistanceMeters = tunnel.routeDistanceMeters,
                    lengthMeters = tunnel.lengthMeters,
                )
                if (slice.size >= 2) {
                    tunnelLineFeatures += Feature.fromGeometry(
                        LineString.fromLngLats(slice.map { Point.fromLngLat(it.longitude, it.latitude) }),
                    )
                    TunnelMeshGeometry.buildTunnel3dParts(slice).forEach { part ->
                        val ringPts = part.ring.map { Point.fromLngLat(it.longitude, it.latitude) }
                        tunnel3dFeatures += Feature.fromGeometry(Polygon.fromLngLats(listOf(ringPts))).apply {
                            addStringProperty("color", part.colorHex)
                            addNumberProperty("base", part.baseMeters)
                            addNumberProperty("height", part.heightMeters)
                        }
                    }
                }
            }
        tunnelSource?.setGeoJson(FeatureCollection.fromFeatures(tunnelLineFeatures))
        tunnel3dSource?.setGeoJson(FeatureCollection.fromFeatures(tunnel3dFeatures))
    } else {
        tunnelSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
        tunnel3dSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
    }
}

internal fun trafficHazardImageId(kind: TrafficHazardKind): String =
    "veyo-hazard-${kind.name.lowercase()}"

private fun updateTrafficOverlay(
    style: Style,
    trafficIncidents: List<TrafficIncident>,
    activeRoute: Route?,
) {
    // 3. Live & route traffic congestion lines + clickable midpoint badges (visible while panning & navigating!)
    val trafficSource = style.getSourceAs<GeoJsonSource>(TRAFFIC_SOURCE_ID)
    val trafficBadgeSource = style.getSourceAs<GeoJsonSource>(TRAFFIC_BADGE_SOURCE_ID)
    if (trafficIncidents.isNotEmpty()) {
        val lineFeatures = mutableListOf<Feature>()
        val badgeFeatures = mutableListOf<Feature>()
        trafficIncidents.forEach { incident ->
            val kind = incident.resolvedHazardKind
            val sevHex = if (kind == TrafficHazardKind.ROAD_CLOSED) "#991B1B" else kind.accentHex
            val iconId = trafficHazardImageId(kind)
            val linePts = when {
                incident.geometry.size >= 2 -> incident.geometry.map { Point.fromLngLat(it.longitude, it.latitude) }
                activeRoute != null && incident.routeDistanceMeters != null -> {
                    val startDist = incident.routeDistanceMeters!!
                    val endDist = startDist + incident.lengthMeters.coerceAtLeast(250.0)
                    val steps = 8
                    (0..steps).map { i ->
                        val d = startDist + (endDist - startDist) * i / steps.toDouble()
                        val p = RouteGeometry.sampleAlongRoute(activeRoute, d).location
                        Point.fromLngLat(p.longitude, p.latitude)
                    }
                }
                else -> emptyList()
            }
            if (linePts.size >= 2) {
                lineFeatures += Feature.fromGeometry(LineString.fromLngLats(linePts)).apply {
                    addStringProperty("color", sevHex)
                    addStringProperty("incidentId", incident.id)
                }
            }
            badgeFeatures += Feature.fromGeometry(
                Point.fromLngLat(incident.location.longitude, incident.location.latitude),
            ).apply {
                addStringProperty("icon", iconId)
                addStringProperty("incidentId", incident.id)
            }
        }
        trafficSource?.setGeoJson(FeatureCollection.fromFeatures(lineFeatures))
        trafficBadgeSource?.setGeoJson(FeatureCollection.fromFeatures(badgeFeatures))
    } else {
        trafficSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
        trafficBadgeSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
    }
}

private sealed interface MapTapTarget {
    data class Saved(val place: SavedPlace) : MapTapTarget
    data class MapPoi(val poi: Poi) : MapTapTarget
}

private fun poiCategoryIconId(category: PoiCategory): String = when (category) {
    PoiCategory.PARKING -> IMG_POI_PARKING
    PoiCategory.FUEL -> IMG_POI_FUEL
    PoiCategory.REST_AREA -> IMG_POI_REST_AREA
    PoiCategory.RESTAURANT -> IMG_POI_RESTAURANT
    PoiCategory.CAMPING -> IMG_POI_CAMPING
    PoiCategory.EV_CHARGING -> IMG_POI_EV
    PoiCategory.CITY_CENTER -> IMG_POI_CITY
}

private fun updatePoisAndSavedOverlay(
    style: Style,
    panPois: List<Poi>,
    savedPlaces: List<SavedPlace>,
    showPanPois: Boolean,
    activeRoute: Route?,
    vehiclePosition: GeoPoint,
    excludePoiId: String? = null,
    excludeSavedPlaceId: String? = null,
    poiCullRadiusMeters: Double? = null,
    showNonRoutePois: Boolean = true,
) {
    // 4. Selected POIs shown across ALL modes (free pan, route plan, active navi):
    //    constant full-size light-blue icons with smart collision decluttering & horizon distance culling
    val panPoiSource = style.getSourceAs<GeoJsonSource>(PAN_POI_SOURCE_ID)
    if (showPanPois && panPois.isNotEmpty()) {
        val poiFeatures = panPois.mapNotNull { poi ->
            if (excludePoiId != null && poi.id == excludePoiId) return@mapNotNull null
            val pt = poi.accessPoints.firstOrNull()?.location ?: poi.centroid
            val directDist = RouteGeometry.distanceMeters(vehiclePosition, pt)
            if (poiCullRadiusMeters != null && directDist > poiCullRadiusMeters * 1.5) {
                return@mapNotNull null
            }
            val isOnRoute = activeRoute != null &&
                activeRoute.geometry.size >= 2 &&
                RouteGeometry.projectOntoRoute(activeRoute, pt).crossTrackMeters <= 1_500.0
            if (!showNonRoutePois && !isOnRoute) return@mapNotNull null
            if (poiCullRadiusMeters != null && !isOnRoute && directDist > poiCullRadiusMeters) {
                return@mapNotNull null
            }
            val (dayHex, nightHex) = when (poi.category) {
                PoiCategory.PARKING -> "#0284C7" to "#7DD3FC"
                PoiCategory.FUEL -> "#0EA5E9" to "#7DD3FC"
                PoiCategory.REST_AREA -> "#059669" to "#6EE7B7"
                PoiCategory.RESTAURANT -> "#9333EA" to "#D8B4FE"
                PoiCategory.CAMPING -> "#10B981" to "#6EE7B7"
                PoiCategory.EV_CHARGING -> "#06B6D4" to "#67E8F9"
                PoiCategory.CITY_CENTER -> "#475569" to "#CBD5E1"
            }
            val iconId = poiCategoryIconId(poi.category)
            val shortLabel = poi.name.substringBefore(",").trim().ifEmpty { poi.name }
            Feature.fromGeometry(Point.fromLngLat(pt.longitude, pt.latitude)).apply {
                addStringProperty("poiId", poi.id)
                addStringProperty("category", poi.category.name)
                addStringProperty("icon", iconId)
                addStringProperty("name", poi.name)
                addStringProperty("shortName", shortLabel)
                addStringProperty("labelColorDay", dayHex)
                addStringProperty("labelColorNight", nightHex)
                addNumberProperty("lat", pt.latitude)
                addNumberProperty("lon", pt.longitude)
                addNumberProperty("priority", if (isOnRoute) 0 else 1)
            }
        }
        panPoiSource?.setGeoJson(FeatureCollection.fromFeatures(poiFeatures))
    } else {
        panPoiSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
    }

    // 4b. Locally saved favorite places (always rendered across all zoom levels)
    val savedSource = style.getSourceAs<GeoJsonSource>(SAVED_PLACES_SOURCE_ID)
    if (savedPlaces.isNotEmpty()) {
        val savedFeatures = savedPlaces.mapNotNull { place ->
            if (excludeSavedPlaceId != null && place.id == excludeSavedPlaceId) return@mapNotNull null
            Feature.fromGeometry(Point.fromLngLat(place.location.longitude, place.location.latitude)).apply {
                addStringProperty("savedId", place.id)
                addStringProperty("name", place.name)
                addNumberProperty("lat", place.location.latitude)
                addNumberProperty("lon", place.location.longitude)
            }
        }
        savedSource?.setGeoJson(FeatureCollection.fromFeatures(savedFeatures))
    } else {
        savedSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
    }
}

private fun updateRouteBordersOverlay(
    style: Style,
    activeRoute: Route?,
    cameraBearingDegrees: Double,
) {
    val bordersSource = style.getSourceAs<GeoJsonSource>(ROUTE_BORDERS_SOURCE_ID) ?: return
    if (activeRoute == null || activeRoute.geometry.size < 2) {
        bordersSource.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
        return
    }
    val features = activeRoute.dynamicCorridorItems
        .asSequence()
        .filter { it.type == CorridorItemType.BORDER && it.fromCountryCode != null && it.toCountryCode != null }
        .mapNotNull { item ->
            val from = item.fromCountryCode?.uppercase() ?: return@mapNotNull null
            val to = item.toCountryCode?.uppercase() ?: return@mapNotNull null
            val sampled = RouteGeometry.sampleAlongRoute(activeRoute, item.routeDistanceMeters)
            val loc = item.location ?: sampled.location
            val placement = BorderCrossingOrientation.forMap(
                fromCountryCode = from,
                toCountryCode = to,
                crossingBearingDegrees = sampled.bearingDegrees,
                cameraBearingDegrees = cameraBearingDegrees,
            )
            val iconId = ensureBorderBadgeImage(style, placement)
            Feature.fromGeometry(Point.fromLngLat(loc.longitude, loc.latitude)).apply {
                addStringProperty("icon", iconId)
            }
        }
        .toList()
    bordersSource.setGeoJson(FeatureCollection.fromFeatures(features))
}

internal fun ensureBorderBadgeImage(style: Style, placement: BorderFlagPlacement): String {
    val id = "veyo-border-${placement.layout.name}-${placement.firstCountryCode}-${placement.secondCountryCode}"
    if (style.getImage(id) == null) {
        style.addImage(id, createBorderFlagBadgeBitmap(placement))
    }
    return id
}

private fun updatePinsAndSelectionsOverlay(
    style: Style,
    origin: GeoPoint,
    destination: GeoPoint?,
    intermediateWaypoints: List<GeoPoint>,
    pendingMapTap: GeoPoint?,
    pendingMapTapPoi: Poi?,
    pendingMapTapSavedPlace: SavedPlace?,
    activeRoute: Route?,
    selectedCorridorItem: CorridorTimelineItem?,
    selectedMapIncident: TrafficIncident?,
    previewedSearchPoi: Poi?,
    cameraBearingDegrees: Double = 0.0,
) {
    // 5. Origin / Waypoints / Destination markers
    val pinFeatures = mutableListOf<Feature>()
    pinFeatures += Feature.fromGeometry(Point.fromLngLat(origin.longitude, origin.latitude)).apply {
        addStringProperty("kind", "origin")
    }
    intermediateWaypoints.forEach { wp ->
        pinFeatures += Feature.fromGeometry(Point.fromLngLat(wp.longitude, wp.latitude)).apply {
            addStringProperty("kind", "waypoint")
        }
    }
    if (destination != null) {
        pinFeatures += Feature.fromGeometry(Point.fromLngLat(destination.longitude, destination.latitude)).apply {
            addStringProperty("kind", "destination")
        }
    }
    style.getSourceAs<GeoJsonSource>(PINS_SOURCE_ID)
        ?.setGeoJson(FeatureCollection.fromFeatures(pinFeatures))

    // 5b. Tapped POI / Saved Place shown as its own enlarged Set 3 icon (plain tap shows cyan teardrop pin)
    val tappedEnlargedSource = style.getSourceAs<GeoJsonSource>(TAPPED_POI_ENLARGED_SOURCE_ID)
    when {
        pendingMapTapSavedPlace != null -> {
            val loc = pendingMapTapSavedPlace.location
            tappedEnlargedSource?.setGeoJson(
                Feature.fromGeometry(Point.fromLngLat(loc.longitude, loc.latitude)).apply {
                    addStringProperty("icon", IMG_POI_SAVED)
                    addNumberProperty("scale", 1.24)
                    addStringProperty("savedId", pendingMapTapSavedPlace.id)
                    addStringProperty("name", pendingMapTapSavedPlace.name)
                    addNumberProperty("lat", loc.latitude)
                    addNumberProperty("lon", loc.longitude)
                },
            )
        }
        pendingMapTapPoi != null -> {
            val pt = pendingMapTapPoi.accessPoints.firstOrNull()?.location ?: pendingMapTapPoi.centroid
            tappedEnlargedSource?.setGeoJson(
                Feature.fromGeometry(Point.fromLngLat(pt.longitude, pt.latitude)).apply {
                    addStringProperty("icon", poiCategoryIconId(pendingMapTapPoi.category))
                    addNumberProperty("scale", 1.24)
                    addStringProperty("poiId", pendingMapTapPoi.id)
                    addStringProperty("category", pendingMapTapPoi.category.name)
                    addStringProperty("name", pendingMapTapPoi.name)
                    addNumberProperty("lat", pt.latitude)
                    addNumberProperty("lon", pt.longitude)
                },
            )
        }
        pendingMapTap != null -> {
            tappedEnlargedSource?.setGeoJson(
                Feature.fromGeometry(Point.fromLngLat(pendingMapTap.longitude, pendingMapTap.latitude)).apply {
                    addStringProperty("icon", IMG_SEARCH_PIN)
                    addNumberProperty("scale", 0.92)
                    addNumberProperty("lat", pendingMapTap.latitude)
                    addNumberProperty("lon", pendingMapTap.longitude)
                },
            )
        }
        else -> {
            tappedEnlargedSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
        }
    }

    // 6. Selected Route Overview / Route Bar Event OR Clicked Live Map Incident full-stretch highlight
    val selStretchSource = style.getSourceAs<GeoJsonSource>(SELECTED_STRETCH_SOURCE_ID)
    val selSource = style.getSourceAs<GeoJsonSource>(SELECTED_EVENT_SOURCE_ID)
    if (selectedMapIncident != null) {
        val kind = selectedMapIncident.resolvedHazardKind
        val hex = kind.accentHex
        val incPts = when {
            selectedMapIncident.geometry.size >= 2 -> selectedMapIncident.geometry
            activeRoute != null && selectedMapIncident.routeDistanceMeters != null ->
                RouteGeometry.slicePolyline(
                    activeRoute,
                    selectedMapIncident.routeDistanceMeters!!,
                    selectedMapIncident.lengthMeters.coerceAtLeast(250.0),
                )
            else -> emptyList()
        }
        if (incPts.size >= 2) {
            val line = LineString.fromLngLats(incPts.map { Point.fromLngLat(it.longitude, it.latitude) })
            selStretchSource?.setGeoJson(
                Feature.fromGeometry(line).apply { addStringProperty("color", hex) },
            )
        } else {
            selStretchSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
        }
        val incIcon = trafficHazardImageId(selectedMapIncident.resolvedHazardKind)
        selSource?.setGeoJson(
            Feature.fromGeometry(
                Point.fromLngLat(selectedMapIncident.location.longitude, selectedMapIncident.location.latitude),
            ).apply {
                addStringProperty("color", hex)
                addStringProperty("icon", incIcon)
                addStringProperty("label", selectedMapIncident.categoryLabel ?: "Traffic Incident")
            },
        )
    } else {
        val selLoc = if (selectedCorridorItem != null && activeRoute != null) {
            RouteGeometry.midpointOfStretch(activeRoute, selectedCorridorItem)
        } else {
            selectedCorridorItem?.location
        }
        if (selectedCorridorItem != null && selLoc != null) {
            val hex = when (selectedCorridorItem.type) {
                CorridorItemType.FUEL -> "#2563EB"
                CorridorItemType.PARKING -> "#059669"
                CorridorItemType.TOLL -> "#F59E0B"
                CorridorItemType.TUNNEL -> "#0EA5E9"
                CorridorItemType.CAR_TRAIN -> "#4F46E5"
                CorridorItemType.FERRY -> "#06B6D4"
                CorridorItemType.TRAFFIC, CorridorItemType.CLOSED_LANE -> "#DC2626"
                CorridorItemType.DIVERSION -> "#10B981"
                CorridorItemType.BORDER -> "#0EA5E9"
                CorridorItemType.WAYPOINT -> "#F59E0B"
            }
            val stretchPts = if (activeRoute != null && selectedCorridorItem.lengthMeters > 0.0) {
                RouteGeometry.slicePolyline(
                    route = activeRoute,
                    startDistanceMeters = selectedCorridorItem.routeDistanceMeters,
                    lengthMeters = selectedCorridorItem.lengthMeters,
                )
            } else {
                emptyList()
            }
            if (stretchPts.size >= 2) {
                val line = LineString.fromLngLats(stretchPts.map { Point.fromLngLat(it.longitude, it.latitude) })
                val stretchFeature = Feature.fromGeometry(line).apply {
                    addStringProperty("color", hex)
                }
                selStretchSource?.setGeoJson(stretchFeature)
            } else {
                selStretchSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
            }

            val eventIconId = resolveSelectedCorridorIcon(
                style = style,
                item = selectedCorridorItem,
                activeRoute = activeRoute,
                cameraBearingDegrees = cameraBearingDegrees,
            )
            val f = Feature.fromGeometry(Point.fromLngLat(selLoc.longitude, selLoc.latitude)).apply {
                addStringProperty("color", hex)
                addStringProperty("icon", eventIconId)
                addStringProperty("label", selectedCorridorItem.label)
            }
            selSource?.setGeoJson(f)
        } else {
            selStretchSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
            selSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
        }
    }

    // 6b. Previewed Search Result clickable pin + label
    val searchPreviewSource = style.getSourceAs<GeoJsonSource>(SEARCH_PREVIEW_SOURCE_ID)
    if (previewedSearchPoi != null) {
        val pt = previewedSearchPoi.accessPoints.firstOrNull()?.location ?: previewedSearchPoi.centroid
        val f = Feature.fromGeometry(Point.fromLngLat(pt.longitude, pt.latitude)).apply {
            addStringProperty("label", "${previewedSearchPoi.name} (tap to route)")
        }
        searchPreviewSource?.setGeoJson(f)
    } else {
        searchPreviewSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
    }
}

private fun updateManeuverArrowOverlay(
    style: Style,
    maneuverArrow: ManeuverArrowOverlay?,
) {
    // 6c. Road-hugging white turn-by-turn arrow at upcoming maneuver junction
    val maneuverLineSource = style.getSourceAs<GeoJsonSource>(MANEUVER_ARROW_LINE_SOURCE_ID)
    val maneuverHeadSource = style.getSourceAs<GeoJsonSource>(MANEUVER_ARROW_HEAD_SOURCE_ID)
    if (maneuverArrow != null && maneuverArrow.points.size >= 2) {
        val pts = maneuverArrow.points.map { Point.fromLngLat(it.longitude, it.latitude) }
        maneuverLineSource?.setGeoJson(Feature.fromGeometry(LineString.fromLngLats(pts)))
        maneuverHeadSource?.setGeoJson(
            Feature.fromGeometry(
                Point.fromLngLat(maneuverArrow.tipLocation.longitude, maneuverArrow.tipLocation.latitude),
            ).apply {
                addNumberProperty("bearing", maneuverArrow.tipBearingDegrees)
            },
        )
    } else {
        maneuverLineSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
        maneuverHeadSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
    }
}

private fun updateVehiclePrismOverlay(
    style: Style,
    vehiclePosition: GeoPoint,
    vehicleBearingDegrees: Double,
    positionSource: PositionSource,
    zoom: Double,
    isInTunnel: Boolean = false,
) {
    val iconId = if (positionSource == PositionSource.GNSS) {
        IMG_VEHICLE_CURSOR_GNSS
    } else {
        IMG_VEHICLE_CURSOR_DR_GRAY
    }
    val opacity = when {
        isInTunnel && positionSource != PositionSource.GNSS -> 0.55
        isInTunnel -> 0.48
        else -> 1.0
    }
    val cursorFeature = Feature.fromGeometry(
        Point.fromLngLat(vehiclePosition.longitude, vehiclePosition.latitude),
    ).apply {
        addStringProperty("icon", iconId)
        addNumberProperty("bearing", vehicleBearingDegrees)
        addNumberProperty("opacity", opacity)
    }
    style.getSourceAs<GeoJsonSource>(VEHICLE_CURSOR_SOURCE_ID)?.setGeoJson(cursorFeature)
}

private fun formatMapRouteLabel(route: Route): String {
    val mins = (route.estimatedDurationSeconds / 60L).coerceAtLeast(1L)
    val h = mins / 60L
    val m = mins % 60L
    val dur = if (h > 0L) "${h}h ${m}m" else "${m}m"
    val dist = if (route.totalDistanceMeters >= 1_000.0) {
        String.format(java.util.Locale.US, "%.1f km", route.totalDistanceMeters / 1_000.0)
    } else {
        "${route.totalDistanceMeters.toInt()} m"
    }
    return "$dur • $dist"
}

/**
 * Registers Option 2 Semantic Color Circles (white-bordered semantic color circles with crisp white
 * minimalist glyphs inside) plus traffic badges and 3-phase pulsating flow chevrons.
 */
private fun ensurePoiBadgeImages(style: Style) {
    if (style.getImage(IMG_POI_PARKING) == null) {
        style.addImage(IMG_POI_PARKING, createPoiBadgeBitmap("#38BDF8", PoiCategory.PARKING))
    }
    if (style.getImage(IMG_POI_FUEL) == null) {
        style.addImage(IMG_POI_FUEL, createPoiBadgeBitmap("#38BDF8", PoiCategory.FUEL))
    }
    if (style.getImage(IMG_POI_REST_AREA) == null) {
        style.addImage(IMG_POI_REST_AREA, createPoiBadgeBitmap("#34D399", PoiCategory.REST_AREA))
    }
    if (style.getImage(IMG_POI_RESTAURANT) == null) {
        style.addImage(IMG_POI_RESTAURANT, createPoiBadgeBitmap("#C084FC", PoiCategory.RESTAURANT))
    }
    if (style.getImage(IMG_POI_CAMPING) == null) {
        style.addImage(IMG_POI_CAMPING, createPoiBadgeBitmap("#4ADE80", PoiCategory.CAMPING))
    }
    if (style.getImage(IMG_POI_EV) == null) {
        style.addImage(IMG_POI_EV, createPoiBadgeBitmap("#22D3EE", PoiCategory.EV_CHARGING))
    }
    if (style.getImage(IMG_POI_CITY) == null) {
        style.addImage(IMG_POI_CITY, createPoiBadgeBitmap("#94A3B8", PoiCategory.CITY_CENTER))
    }
    if (style.getImage(IMG_POI_SAVED) == null) {
        style.addImage(IMG_POI_SAVED, createSavedPlaceBadgeBitmap())
    }
    TrafficHazardKind.entries.forEach { kind ->
        val id = trafficHazardImageId(kind)
        if (style.getImage(id) == null) {
            style.addImage(id, createHazardBadgeBitmap(kind))
        }
    }
    if (style.getImage(IMG_TRAFFIC_CLOSED) == null) {
        style.addImage(IMG_TRAFFIC_CLOSED, createHazardBadgeBitmap(TrafficHazardKind.ROAD_CLOSED))
    }
    if (style.getImage(IMG_TRAFFIC_SEVERE) == null) {
        style.addImage(IMG_TRAFFIC_SEVERE, createHazardBadgeBitmap(TrafficHazardKind.HEAVY_TRAFFIC))
    }
    if (style.getImage(IMG_TRAFFIC_MODERATE) == null) {
        style.addImage(IMG_TRAFFIC_MODERATE, createHazardBadgeBitmap(TrafficHazardKind.MODERATE_TRAFFIC))
    }
    if (style.getImage(IMG_TRAFFIC_LOW) == null) {
        style.addImage(IMG_TRAFFIC_LOW, createHazardBadgeBitmap(TrafficHazardKind.LIGHT_TRAFFIC))
    }
    if (style.getImage(IMG_FLOW_CHEVRON_0) == null) {
        style.addImage(IMG_FLOW_CHEVRON_0, createFlowChevronBitmap(phaseOffsetPx = -4f, alpha = 195))
    }
    if (style.getImage(IMG_FLOW_CHEVRON_1) == null) {
        style.addImage(IMG_FLOW_CHEVRON_1, createFlowChevronBitmap(phaseOffsetPx = 0f, alpha = 250))
    }
    if (style.getImage(IMG_FLOW_CHEVRON_2) == null) {
        style.addImage(IMG_FLOW_CHEVRON_2, createFlowChevronBitmap(phaseOffsetPx = 4f, alpha = 215))
    }
    if (style.getImage(IMG_TURN_ARROW_HEAD) == null) {
        style.addImage(IMG_TURN_ARROW_HEAD, createTurnArrowHeadBitmap())
    }
    if (style.getImage(IMG_SEARCH_PIN) == null) {
        style.addImage(IMG_SEARCH_PIN, createSearchPinBitmap())
    }
    if (style.getImage(IMG_EVENT_TUNNEL) == null) {
        style.addImage(IMG_EVENT_TUNNEL, createTunnelEventBadgeBitmap())
    }
    if (style.getImage(IMG_EVENT_TOLL) == null) {
        style.addImage(IMG_EVENT_TOLL, createSimpleEventCircleBitmap("#FBBF24", "€"))
    }
    if (style.getImage(IMG_EVENT_CAR_TRAIN) == null) {
        style.addImage(IMG_EVENT_CAR_TRAIN, createSimpleEventCircleBitmap("#818CF8", "TRAIN"))
    }
    if (style.getImage(IMG_EVENT_FERRY) == null) {
        style.addImage(IMG_EVENT_FERRY, createSimpleEventCircleBitmap("#38BDF8", "⛴"))
    }
    if (style.getImage(IMG_EVENT_BORDER_GENERIC) == null) {
        style.addImage(IMG_EVENT_BORDER_GENERIC, createSimpleEventCircleBitmap("#7DD3FC", "🌐"))
    }
    if (style.getImage(IMG_EVENT_DIVERSION) == null) {
        style.addImage(IMG_EVENT_DIVERSION, createSimpleEventCircleBitmap("#34D399", "↱"))
    }
    if (style.getImage(IMG_EVENT_WAYPOINT) == null) {
        style.addImage(IMG_EVENT_WAYPOINT, createAmberWaypointPinBitmap())
    }
    if (style.getImage(IMG_VEHICLE_CURSOR_GNSS) == null) {
        style.addImage(IMG_VEHICLE_CURSOR_GNSS, createGlowingCarCursorBitmap(isLostOrDr = false))
    }
    if (style.getImage(IMG_VEHICLE_CURSOR_DR_GRAY) == null) {
        style.addImage(IMG_VEHICLE_CURSOR_DR_GRAY, createGlowingCarCursorBitmap(isLostOrDr = true))
    }
}

