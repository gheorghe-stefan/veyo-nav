package com.veyo.nav.ui

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color
import android.graphics.CornerPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import com.veyo.nav.domain.model.BorderCrossingLayout
import com.veyo.nav.domain.model.BorderCrossingOrientation
import com.veyo.nav.domain.model.BorderFlagPlacement
import com.veyo.nav.domain.model.BoundingBox
import com.veyo.nav.domain.model.CameraMode
import com.veyo.nav.domain.model.CameraTargetState
import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.CorridorTimelineItem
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
import com.veyo.nav.domain.model.TrafficSeverity
import com.veyo.nav.domain.model.TunnelMeshGeometry
import kotlinx.coroutines.delay
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.gestures.ShoveGestureDetector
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
private const val IMG_VEHICLE_CURSOR_GNSS = "veyo-vehicle-cursor-gnss"
private const val IMG_VEHICLE_CURSOR_DR_GRAY = "veyo-vehicle-cursor-dr-gray"
private const val MANEUVER_ARROW_LINE_SOURCE_ID = "veyo-maneuver-arrow-line-source"
private const val MANEUVER_ARROW_CASING_LAYER_ID = "veyo-maneuver-arrow-casing-layer"
private const val MANEUVER_ARROW_LINE_LAYER_ID = "veyo-maneuver-arrow-line-layer"
private const val MANEUVER_ARROW_HEAD_SOURCE_ID = "veyo-maneuver-arrow-head-source"
private const val MANEUVER_ARROW_HEAD_LAYER_ID = "veyo-maneuver-arrow-head-layer"
private const val IMG_TURN_ARROW_HEAD = "veyo-turn-arrow-head"
private const val IMG_POI_PARKING = "veyo-poi-parking"
private const val IMG_POI_FUEL = "veyo-poi-fuel"
private const val IMG_POI_REST_AREA = "veyo-poi-rest-area"
private const val IMG_POI_RESTAURANT = "veyo-poi-restaurant"
private const val IMG_POI_CAMPING = "veyo-poi-camping"
private const val IMG_POI_EV = "veyo-poi-ev"
private const val IMG_POI_CITY = "veyo-poi-city"
private const val IMG_POI_SAVED = "veyo-poi-saved"
private const val IMG_TRAFFIC_CLOSED = "veyo-traffic-closed"
private const val IMG_TRAFFIC_SEVERE = "veyo-traffic-severe"
private const val IMG_TRAFFIC_MODERATE = "veyo-traffic-moderate"
private const val IMG_TRAFFIC_LOW = "veyo-traffic-low"
private const val IMG_FLOW_CHEVRON_0 = "veyo-flow-chevron-0"
private const val IMG_FLOW_CHEVRON_1 = "veyo-flow-chevron-1"
private const val IMG_FLOW_CHEVRON_2 = "veyo-flow-chevron-2"
private const val IMG_SEARCH_PIN = "veyo-search-pin"
private const val IMG_EVENT_TUNNEL = "veyo-event-tunnel"
private const val IMG_EVENT_TOLL = "veyo-event-toll"
private const val IMG_EVENT_CAR_TRAIN = "veyo-event-car-train"
private const val IMG_EVENT_FERRY = "veyo-event-ferry"
private const val IMG_EVENT_BORDER_GENERIC = "veyo-event-border-generic"
private const val IMG_EVENT_DIVERSION = "veyo-event-diversion"
private const val IMG_EVENT_WAYPOINT = "veyo-event-waypoint"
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
    val isGestureActive = remember { booleanArrayOf(false) }
    val isShoveGestureActive = remember { booleanArrayOf(false) }
    val lastShoveEndMs = remember { longArrayOf(0L) }
    var isGestureMoving by remember { mutableStateOf(false) }
    var styleLoadedVersion by remember { mutableIntStateOf(0) }
    var routeLodTier by remember { mutableStateOf(RouteLodTier.REGIONAL) }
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
            updateRouteOverlays(
                style = style,
                activeRoute = activeRoute,
                alternativeRoutes = alternativeRoutes,
                showAlternativeRoutes = !isActivelyNavigating,
                hasSelectedCorridorItem = selectedCorridorItem != null,
                lodTier = initialLod,
            )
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
        isActivelyNavigating,
        selectedCorridorItem != null,
        routeLodTier,
    ) {
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        updateRouteOverlays(
            style = style,
            activeRoute = activeRoute,
            alternativeRoutes = alternativeRoutes,
            showAlternativeRoutes = !isActivelyNavigating,
            hasSelectedCorridorItem = selectedCorridorItem != null,
            lodTier = routeLodTier,
        )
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
            if (isActivelyNavigating && isCameraFollowing && !isShoveGestureActive[0]) {
                val desired = NavigationCameraPolicy.computeTarget(
                    cameraMode = cameraMode,
                    speedKmh = latestCurrentSpeedKmh.toDouble(),
                    upcomingManeuver = latestUpcomingManeuver,
                    distanceToManeuverMeters = latestDistanceToManeuver,
                    autoZoomEnabled = autoZoomEnabled,
                    preferred3dTiltDegrees = latestPreferred3dTilt,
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
        if (!isActivelyNavigating || !isCameraFollowing || isShoveGestureActive[0]) return@LaunchedEffect
        val map = mapLibreMap ?: return@LaunchedEffect
        val desired = NavigationCameraPolicy.computeTarget(
            cameraMode = cameraMode,
            speedKmh = currentSpeedKmh.toDouble(),
            upcomingManeuver = upcomingManeuver,
            distanceToManeuverMeters = distanceToManeuverMeters,
            autoZoomEnabled = autoZoomEnabled,
            preferred3dTiltDegrees = preferred3dTiltDegrees,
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

    // Focus camera on a tapped Route Overview / TomTom Route Bar event or highlighted stretch (2D overhead view)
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
                        .includes(cameraFocusBounds.map { LatLng(it.latitude, it.longitude) })
                        .build()
                    val padPx = with(density) { 64.dp.roundToPx() }
                    val bottomPadPx = with(density) { (if (isLandscape) 80.dp else 210.dp).roundToPx() }
                    val rightPadPx = with(density) { (if (isLandscape) 160.dp else 72.dp).roundToPx() }
                    val fitted = map.getCameraForLatLngBounds(
                        bounds,
                        intArrayOf(padPx, padPx + statusBarTopPx, rightPadPx, bottomPadPx),
                    )
                    fitted?.let {
                        CameraPosition.Builder(it)
                            .tilt(0.0)
                            .bearing(0.0)
                            .zoom(it.zoom.coerceIn(7.5, 15.2))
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

    // Explicit Re-center / Center button press
    LaunchedEffect(mapLibreMap, cameraCenterRequestId) {
        if (cameraCenterRequestId == 0L) return@LaunchedEffect
        val map = mapLibreMap ?: return@LaunchedEffect
        val builder = CameraPosition.Builder()
            .target(LatLng(vehiclePosition.latitude, vehiclePosition.longitude))
        val targetTilt = preferred3dTiltDegrees.coerceIn(
            NavigationCameraPolicy.MIN_3D_TILT_DEGREES,
            NavigationCameraPolicy.MAX_3D_TILT_DEGREES,
        )
        if (isActivelyNavigating) {
            val topPad = if (cameraMode == CameraMode.THREE_D) naviHorizonPadding3dPx else naviHorizonPadding2dPx
            builder
                .tilt(if (cameraMode == CameraMode.THREE_D) targetTilt else 0.0)
                .bearing(vehicleBearingDegrees)
                .zoom(if (cameraMode == CameraMode.THREE_D) 16.5 else 15.5)
                .padding(naviLeftPaddingPx, topPad, naviRightPaddingPx, naviBottomPaddingPx)
        } else {
            builder
                .tilt(if (cameraMode == CameraMode.THREE_D) targetTilt else 0.0)
                .bearing(0.0)
                .zoom(13.8)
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
                // Lower 2-finger rotation activation angle from stock 15.3° to 4.5° for effortless rotation
                runCatching {
                    map.gesturesManager.rotateGestureDetector.angleThreshold = 4.5f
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
                map.addOnCameraMoveStartedListener { reason ->
                    if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                        isGestureActive[0] = true
                        isGestureMoving = true
                        map.style?.let { st -> setAll3dBuildingsVisibility(st, visible = false) }
                        val is3dShove = latestCameraMode == CameraMode.THREE_D && (
                            isShoveGestureActive[0] ||
                                runCatching { map.gesturesManager.shoveGestureDetector.isInProgress }.getOrDefault(false) ||
                                horizonController.shouldIgnorePanAfterShove(
                                    nowMs = System.currentTimeMillis(),
                                    lastShoveEndMs = lastShoveEndMs[0],
                                )
                            )
                        if (!is3dShove) {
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
                PropertyFactory.lineWidth(10.5f),
                PropertyFactory.lineOpacity(0.85f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getLayer(MANEUVER_ARROW_LINE_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(MANEUVER_ARROW_LINE_LAYER_ID, MANEUVER_ARROW_LINE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.WHITE),
                PropertyFactory.lineWidth(6.2f),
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
                PropertyFactory.iconSize(0.72f),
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

private fun updateRouteOverlays(
    style: Style,
    activeRoute: Route?,
    alternativeRoutes: List<Route>,
    showAlternativeRoutes: Boolean,
    hasSelectedCorridorItem: Boolean,
    lodTier: RouteLodTier,
) {
    // 1. Alternative routes in distinct secondary colors (visible during route planning/preview)
    val altSource = style.getSourceAs<GeoJsonSource>(ALT_ROUTE_SOURCE_ID)
    val altPalette = listOf(
        "#14B8A6" to "#0F766E", // Alt 1: Teal
        "#A855F7" to "#6B21A8", // Alt 2: Violet
    )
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

    // 1b. Route midpoint time + km badges (shown during planning when alternatives exist & no single stretch is selected)
    val routeLabelsSource = style.getSourceAs<GeoJsonSource>(ROUTE_LABELS_SOURCE_ID)
    if (showAlternativeRoutes && activeRoute != null && alternativeRoutes.isNotEmpty() && !hasSelectedCorridorItem) {
        val labelFeatures = mutableListOf<Feature>()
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
        routeLabelsSource?.setGeoJson(FeatureCollection.fromFeatures(labelFeatures))
    } else {
        routeLabelsSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
    }

    // 2. Primary route (LOD-simplified for fast GPU rendering at overview/regional zooms)
    val routeSource = style.getSourceAs<GeoJsonSource>(ROUTE_SOURCE_ID)
    val tunnelSource = style.getSourceAs<GeoJsonSource>(ROUTE_TUNNEL_SOURCE_ID)
    val tunnel3dSource = style.getSourceAs<GeoJsonSource>(ROUTE_TUNNEL_3D_SOURCE_ID)
    if (activeRoute != null && activeRoute.geometry.size >= 2) {
        val pts = RouteGeometry.geometryForLod(activeRoute, lodTier).map { Point.fromLngLat(it.longitude, it.latitude) }
        routeSource?.setGeoJson(Feature.fromGeometry(LineString.fromLngLats(pts)))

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
        routeSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
        tunnelSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
        tunnel3dSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
    }
}

private fun trafficHazardImageId(kind: TrafficHazardKind): String =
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

private fun ensureBorderBadgeImage(style: Style, placement: BorderFlagPlacement): String {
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

/**
 * Sculpted smooth rounded glowing 3D arrow cursor matching the approved HUD Proposal B concept.
 * Renders a Gaussian radial cyan glow (or metallic gray with embossed `?` during DR/No-GPS),
 * soft ground drop shadow, beveled 3D underside skirt, dual-faceted cyan gradient top face,
 * subtle center crest, and crisp glowing white-ice rounded rim.
 */
private fun createAmberWaypointPinBitmap(): Bitmap {
    val size = 128
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = size / 2f
    val headCy = size * 0.39f
    val r = size * 0.27f
    val tipY = size * 0.88f
    val amber = Color.parseColor("#F59E0B")
    val cream = Color.parseColor("#FEF3C7")

    // Outer neon amber glow
    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.RadialGradient(
            cx,
            headCy,
            size * 0.44f,
            intArrayOf(Color.argb(120, 245, 158, 11), Color.argb(30, 245, 158, 11), Color.TRANSPARENT),
            floatArrayOf(0f, 0.65f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        )
    }
    canvas.drawCircle(cx, headCy, size * 0.44f, glowPaint)

    val pinPath = android.graphics.Path().apply {
        moveTo(cx, tipY)
        cubicTo(cx - r * 0.45f, headCy + r * 1.15f, cx - r, headCy + r * 0.52f, cx - r, headCy)
        arcTo(cx - r, headCy - r, cx + r, headCy + r, 180f, 180f, false)
        cubicTo(cx + r, headCy + r * 0.52f, cx + r * 0.45f, headCy + r * 1.15f, cx, tipY)
        close()
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(232, 21, 36, 58)
    }
    canvas.drawPath(pinPath, fillPaint)
    val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(64, 245, 158, 11)
    }
    canvas.drawPath(pinPath, tintPaint)
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 7f
        strokeJoin = Paint.Join.ROUND
        color = amber
    }
    canvas.drawPath(pinPath, strokePaint)

    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = cream
    }
    canvas.drawCircle(cx, headCy, r * 0.34f, dotPaint)
    return bmp
}

private fun createGlowingCarCursorBitmap(isLostOrDr: Boolean): Bitmap {
    val size = 224
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = size / 2f
    val cy = 104f
    val cornerFx = CornerPathEffect(14f)

    // Layer 1: Outer radial neon glow halo
    val glowColors = if (isLostOrDr) {
        intArrayOf(
            Color.argb(115, 148, 163, 184),
            Color.argb(40, 100, 116, 139),
            Color.TRANSPARENT,
        )
    } else {
        intArrayOf(
            Color.argb(160, 56, 189, 248),
            Color.argb(60, 14, 165, 233),
            Color.TRANSPARENT,
        )
    }
    canvas.drawCircle(
        cx,
        cy + 4f,
        98f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx,
                cy + 4f,
                98f,
                glowColors,
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        },
    )

    val topPath = Path().apply {
        moveTo(cx, 32f)
        lineTo(cx + 66f, 152f)
        lineTo(cx, 128f)
        lineTo(cx - 66f, 152f)
        close()
    }
    val skirtPath = Path().apply {
        moveTo(cx, 45f)
        lineTo(cx + 66f, 165f)
        lineTo(cx, 141f)
        lineTo(cx - 66f, 165f)
        close()
    }

    // Layer 2: Soft ground drop shadow
    canvas.drawPath(
        skirtPath,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(165, 2, 6, 23)
            style = Paint.Style.FILL
            pathEffect = cornerFx
            maskFilter = BlurMaskFilter(12f, BlurMaskFilter.Blur.NORMAL)
        },
    )

    // Layer 3: Vertical connector between top wings and skirt + beveled 3D underside
    val skirtGrad = if (isLostOrDr) {
        LinearGradient(cx - 66f, 140f, cx + 66f, 168f, intArrayOf(Color.parseColor("#94A3B8"), Color.parseColor("#475569"), Color.parseColor("#1E293B")), null, Shader.TileMode.CLAMP)
    } else {
        LinearGradient(cx - 66f, 140f, cx + 66f, 168f, intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"), Color.parseColor("#1D4ED8")), null, Shader.TileMode.CLAMP)
    }
    val connectorLeft = Path().apply {
        moveTo(cx - 66f, 152f)
        lineTo(cx, 128f)
        lineTo(cx, 141f)
        lineTo(cx - 66f, 165f)
        close()
    }
    val connectorRight = Path().apply {
        moveTo(cx + 66f, 152f)
        lineTo(cx, 128f)
        lineTo(cx, 141f)
        lineTo(cx + 66f, 165f)
        close()
    }
    val skirtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = skirtGrad
        style = Paint.Style.FILL_AND_STROKE
        strokeWidth = 6f
        strokeJoin = Paint.Join.ROUND
        pathEffect = cornerFx
    }
    canvas.drawPath(skirtPath, skirtPaint)
    canvas.drawPath(connectorLeft, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isLostOrDr) Color.parseColor("#64748B") else Color.parseColor("#0EA5E9")
        style = Paint.Style.FILL
    })
    canvas.drawPath(connectorRight, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isLostOrDr) Color.parseColor("#334155") else Color.parseColor("#0369A1")
        style = Paint.Style.FILL
    })

    // Layer 4: Smooth dual-faceted gradient top face clipped to rounded arrow contour
    canvas.save()
    val clipArrow = Path().apply {
        // Slightly expanded rounded path using Paint fill path
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            pathEffect = cornerFx
        }
        fillPaint.getFillPath(topPath, this)
    }
    canvas.clipPath(clipArrow)

    val leftFacet = Path().apply {
        moveTo(cx, 16f)
        lineTo(cx, 145f)
        lineTo(cx - 82f, 168f)
        lineTo(cx - 82f, 16f)
        close()
    }
    val rightFacet = Path().apply {
        moveTo(cx, 16f)
        lineTo(cx + 82f, 16f)
        lineTo(cx + 82f, 168f)
        lineTo(cx, 145f)
        close()
    }
    val leftGrad = if (isLostOrDr) {
        LinearGradient(cx, 32f, cx - 64f, 152f, intArrayOf(Color.parseColor("#E2E8F0"), Color.parseColor("#94A3B8"), Color.parseColor("#64748B")), null, Shader.TileMode.CLAMP)
    } else {
        LinearGradient(cx, 32f, cx - 64f, 152f, intArrayOf(Color.parseColor("#7DD3FC"), Color.parseColor("#38BDF8"), Color.parseColor("#0EA5E9")), null, Shader.TileMode.CLAMP)
    }
    val rightGrad = if (isLostOrDr) {
        LinearGradient(cx, 32f, cx + 64f, 152f, intArrayOf(Color.parseColor("#CBD5E1"), Color.parseColor("#64748B"), Color.parseColor("#334155")), null, Shader.TileMode.CLAMP)
    } else {
        LinearGradient(cx, 32f, cx + 64f, 152f, intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"), Color.parseColor("#1D7ED8")), null, Shader.TileMode.CLAMP)
    }
    canvas.drawPath(leftFacet, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = leftGrad })
    canvas.drawPath(rightFacet, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = rightGrad })

    // Subtle luminous center crest
    canvas.drawLine(
        cx,
        36f,
        cx,
        126f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isLostOrDr) Color.argb(115, 241, 245, 249) else Color.argb(135, 224, 242, 254)
            strokeWidth = 2.6f
            strokeCap = Paint.Cap.ROUND
        },
    )
    canvas.restore()

    // Layer 5: Delicate outer white-cyan bloom + crisp glowing white-ice rounded rim
    canvas.drawPath(
        topPath,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isLostOrDr) Color.argb(95, 226, 232, 240) else Color.argb(125, 186, 230, 253)
            style = Paint.Style.STROKE
            strokeWidth = 10f
            strokeJoin = Paint.Join.ROUND
            pathEffect = cornerFx
            maskFilter = BlurMaskFilter(4f, BlurMaskFilter.Blur.NORMAL)
        },
    )
    canvas.drawPath(
        topPath,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isLostOrDr) Color.parseColor("#E2E8F0") else Color.parseColor("#F0F9FF")
            style = Paint.Style.STROKE
            strokeWidth = 6.2f
            strokeJoin = Paint.Join.ROUND
            pathEffect = cornerFx
        },
    )

    // Layer 6: DR / No-GPS embossed `?` badge centered on gray prism
    if (isLostOrDr) {
        val qPaintFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val qPaintStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            style = Paint.Style.STROKE
            strokeWidth = 5.5f
            strokeJoin = Paint.Join.ROUND
        }
        val fm = qPaintFill.fontMetrics
        val baseline = (cy + 8f) - (fm.ascent + fm.descent) / 2f
        canvas.drawText("?", cx, baseline, qPaintStroke)
        canvas.drawText("?", cx, baseline, qPaintFill)
    }

    return bmp
}

/**
 * Upright horseshoe 3D tunnel portal mouth bitmap matching the approved HUD Proposal B concept.
 * Anchored at bottom center so the glowing cyan route line dives straight into the dark arch opening.
 */
private fun createTunnelPortalArchBitmap(): Bitmap {
    val size = 128
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = size / 2f
    val bottomY = 114f
    val halfW = 31f
    val archTopY = 48f

    val interiorPath = Path().apply {
        moveTo(cx - halfW, bottomY)
        lineTo(cx - halfW, archTopY + 30f)
        cubicTo(
            cx - halfW,
            archTopY - 12f,
            cx + halfW,
            archTopY - 12f,
            cx + halfW,
            archTopY + 30f,
        )
        lineTo(cx + halfW, bottomY)
        close()
    }
    val archStrokePath = Path().apply {
        moveTo(cx - halfW, bottomY - 2f)
        lineTo(cx - halfW, archTopY + 30f)
        cubicTo(
            cx - halfW,
            archTopY - 12f,
            cx + halfW,
            archTopY - 12f,
            cx + halfW,
            archTopY + 30f,
        )
        lineTo(cx + halfW, bottomY - 2f)
    }

    // Soft dark ambient outer glow
    canvas.drawPath(
        archStrokePath,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(145, 2, 6, 23)
            style = Paint.Style.STROKE
            strokeWidth = 22f
            strokeCap = Paint.Cap.ROUND
            maskFilter = BlurMaskFilter(10f, BlurMaskFilter.Blur.NORMAL)
        },
    )

    // Deep recessed dark tunnel interior
    canvas.drawPath(
        interiorPath,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx,
                archTopY,
                cx,
                bottomY,
                intArrayOf(Color.parseColor("#090F1D"), Color.parseColor("#1E293B")),
                null,
                Shader.TileMode.CLAMP,
            )
            style = Paint.Style.FILL
        },
    )

    // Faint cyan route reflection right at the threshold floor
    canvas.drawCircle(
        cx,
        bottomY - 6f,
        22f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx,
                bottomY - 4f,
                22f,
                intArrayOf(Color.argb(95, 56, 189, 248), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP,
            )
        },
    )

    // Smooth thick silver-slate outer arch rim
    canvas.drawPath(
        archStrokePath,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx,
                archTopY - 6f,
                cx,
                bottomY,
                intArrayOf(Color.parseColor("#CBD5E1"), Color.parseColor("#64748B")),
                null,
                Shader.TileMode.CLAMP,
            )
            style = Paint.Style.STROKE
            strokeWidth = 11f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        },
    )

    // Crisp bright lip highlight along upper arch crest
    val topHighlight = Path().apply {
        moveTo(cx - halfW + 1f, archTopY + 26f)
        cubicTo(
            cx - halfW + 1f,
            archTopY - 12f,
            cx + halfW - 1f,
            archTopY - 12f,
            cx + halfW - 1f,
            archTopY + 26f,
        )
    }
    canvas.drawPath(
        topHighlight,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 241, 245, 249)
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            strokeCap = Paint.Cap.ROUND
        },
    )

    return bmp
}

private fun resolveSelectedCorridorIcon(
    style: Style,
    item: CorridorTimelineItem,
    activeRoute: Route?,
    cameraBearingDegrees: Double,
): String = when (item.type) {
    CorridorItemType.FUEL -> IMG_POI_FUEL
    CorridorItemType.PARKING -> IMG_POI_PARKING
    CorridorItemType.TUNNEL -> IMG_EVENT_TUNNEL
    CorridorItemType.TOLL -> IMG_EVENT_TOLL
    CorridorItemType.CAR_TRAIN -> IMG_EVENT_CAR_TRAIN
    CorridorItemType.FERRY -> IMG_EVENT_FERRY
    CorridorItemType.TRAFFIC -> item.hazardKind?.let(::trafficHazardImageId) ?: IMG_TRAFFIC_SEVERE
    CorridorItemType.CLOSED_LANE -> item.hazardKind?.let(::trafficHazardImageId) ?: IMG_TRAFFIC_CLOSED
    CorridorItemType.DIVERSION -> IMG_EVENT_DIVERSION
    CorridorItemType.WAYPOINT -> IMG_EVENT_WAYPOINT
    CorridorItemType.BORDER -> {
        val from = item.fromCountryCode?.uppercase()
        val to = item.toCountryCode?.uppercase()
        if (from != null && to != null) {
            val crossingBearing = if (activeRoute != null && activeRoute.geometry.size >= 2) {
                RouteGeometry.sampleAlongRoute(activeRoute, item.routeDistanceMeters).bearingDegrees
            } else {
                cameraBearingDegrees
            }
            val placement = BorderCrossingOrientation.forMap(
                fromCountryCode = from,
                toCountryCode = to,
                crossingBearingDegrees = crossingBearing,
                cameraBearingDegrees = cameraBearingDegrees,
            )
            ensureBorderBadgeImage(style, placement)
        } else {
            IMG_EVENT_BORDER_GENERIC
        }
    }
}

private fun iso2ToFlagEmoji(iso2: String): String {
    val upper = iso2.uppercase()
    if (upper.length != 2) return upper
    val first = Character.toChars(0x1F1E6 + (upper[0] - 'A'))
    val second = Character.toChars(0x1F1E6 + (upper[1] - 'A'))
    return String(first) + String(second)
}

/**
 * Builds a single continuous closed teardrop contour with a very subtle rounded tip at the bottom
 * (zero internal chord line, zero clunky triangle).
 */
private fun buildSeamlessTeardropPath(cx: Float, cy: Float, r: Float, tipDrop: Float): Path {
    val startRad = Math.toRadians(114.0)
    val endRad = Math.toRadians(66.0)
    val startX = cx + (r * kotlin.math.cos(startRad)).toFloat()
    val startY = cy + (r * kotlin.math.sin(startRad)).toFloat()
    val endX = cx + (r * kotlin.math.cos(endRad)).toFloat()
    val endY = cy + (r * kotlin.math.sin(endRad)).toFloat()
    val tipY = cy + r + tipDrop
    return Path().apply {
        moveTo(startX, startY)
        arcTo(RectF(cx - r, cy - r, cx + r, cy + r), 114f, 312f, false)
        cubicTo(endX - 4f, endY + tipDrop * 0.45f, cx + 4.5f, tipY - 2f, cx, tipY)
        cubicTo(cx - 4.5f, tipY - 2f, startX + 4f, startY + tipDrop * 0.45f, startX, startY)
        close()
    }
}

/**
 * Draws the pale translucent accent-tinted smoked-glass backdrop + soft outer neon bloom +
 * crisp luminous neon outline matching Set 3 Minimalist Neon Vector faithfully.
 */
private fun drawPaleNeonBackdrop(
    canvas: AndroidCanvas,
    path: Path,
    cx: Float,
    cy: Float,
    r: Float,
    accentColor: Int,
) {
    val ar = Color.red(accentColor)
    val ag = Color.green(accentColor)
    val ab = Color.blue(accentColor)
    val centerFill = Color.argb(
        182,
        (26 * 0.70f + ar * 0.30f).toInt().coerceIn(0, 255),
        (43 * 0.70f + ag * 0.30f).toInt().coerceIn(0, 255),
        (69 * 0.70f + ab * 0.30f).toInt().coerceIn(0, 255),
    )
    val edgeFill = Color.argb(
        165,
        (20 * 0.84f + ar * 0.16f).toInt().coerceIn(0, 255),
        (34 * 0.84f + ag * 0.16f).toInt().coerceIn(0, 255),
        (56 * 0.84f + ab * 0.16f).toInt().coerceIn(0, 255),
    )

    canvas.drawPath(
        path,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(135, ar, ag, ab)
            style = Paint.Style.STROKE
            strokeWidth = 10f
            strokeJoin = Paint.Join.ROUND
            maskFilter = BlurMaskFilter(7.5f, BlurMaskFilter.Blur.NORMAL)
        },
    )
    canvas.drawPath(
        path,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx,
                cy - r * 0.15f,
                r * 1.15f,
                intArrayOf(centerFill, edgeFill),
                null,
                Shader.TileMode.CLAMP,
            )
            style = Paint.Style.FILL
        },
    )
    canvas.drawPath(
        path,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            strokeJoin = Paint.Join.ROUND
        },
    )
}

/**
 * Set 3 — Minimalist Neon Vector teardrop target pin for search results, anchored at subtle tip.
 */
private fun createSearchPinBitmap(): Bitmap {
    val w = 128
    val h = 136
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = w / 2f
    val cy = 60f
    val r = 46f
    val cyan = Color.parseColor("#38BDF8")
    val pinPath = buildSeamlessTeardropPath(cx, cy, r, tipDrop = 10f)
    drawPaleNeonBackdrop(canvas, pinPath, cx, cy, r, cyan)

    canvas.drawCircle(cx, cy, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = cyan
        style = Paint.Style.STROKE
        strokeWidth = 3.4f
    })
    canvas.drawCircle(cx, cy, 6.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E0F2FE")
        style = Paint.Style.FILL
    })
    return bmp
}

private fun createSavedPlaceBadgeBitmap(): Bitmap {
    val w = 128
    val h = 136
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = w / 2f
    val cy = 60f
    val r = 46f
    val amber = Color.parseColor("#FBBF24")
    val pinPath = buildSeamlessTeardropPath(cx, cy, r, tipDrop = 10f)
    drawPaleNeonBackdrop(canvas, pinPath, cx, cy, r, amber)

    val starPath = Path()
    val starCy = cy + 1.8f
    val outerR = 25f
    val innerR = 11f
    for (i in 0 until 10) {
        val angleRad = Math.toRadians((-90 + i * 36).toDouble())
        val rad = if (i % 2 == 0) outerR else innerR
        val x = cx + (kotlin.math.cos(angleRad) * rad).toFloat()
        val y = starCy + (kotlin.math.sin(angleRad) * rad).toFloat()
        if (i == 0) starPath.moveTo(x, y) else starPath.lineTo(x, y)
    }
    starPath.close()
    canvas.drawPath(starPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = amber
        style = Paint.Style.STROKE
        strokeWidth = 3.2f
        strokeJoin = Paint.Join.ROUND
        pathEffect = CornerPathEffect(3.5f)
    })
    return bmp
}

private fun createTunnelEventBadgeBitmap(): Bitmap {
    val size = 128
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = size / 2f
    val cy = size / 2f
    val r = 48f
    val accent = Color.parseColor("#CBD5E1")
    val circle = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
    drawPaleNeonBackdrop(canvas, circle, cx, cy, r, accent)

    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        style = Paint.Style.STROKE
        strokeWidth = 3.2f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val outer = Path().apply {
        moveTo(cx - 24f, cy + 22f)
        lineTo(cx - 24f, cy - 2f)
        cubicTo(cx - 24f, cy - 28f, cx + 24f, cy - 28f, cx + 24f, cy - 2f)
        lineTo(cx + 24f, cy + 22f)
    }
    val inner = Path().apply {
        moveTo(cx - 14f, cy + 22f)
        lineTo(cx - 14f, cy + 2f)
        cubicTo(cx - 14f, cy - 16f, cx + 14f, cy - 16f, cx + 14f, cy + 2f)
        lineTo(cx + 14f, cy + 22f)
    }
    canvas.drawPath(outer, stroke)
    canvas.drawPath(inner, stroke)
    // Crisp horizontal baseline under tunnel arch feet
    canvas.drawLine(cx - 27f, cy + 22f, cx + 27f, cy + 22f, stroke)
    // Converging perspective road lines inside tunnel mouth
    canvas.drawLine(cx - 8f, cy + 22f, cx - 3f, cy + 4f, stroke)
    canvas.drawLine(cx + 8f, cy + 22f, cx + 3f, cy + 4f, stroke)
    return bmp
}

private fun createBorderFlagBadgeBitmap(placement: BorderFlagPlacement): Bitmap {
    val isHorizontal = placement.layout == BorderCrossingLayout.LEFT_RIGHT
    val w = if (isHorizontal) 186 else 124
    val h = if (isHorizontal) 124 else 186
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val rect = RectF(16f, 16f, w - 16f, h - 16f)
    val cornerR = 46f
    val accent = Color.parseColor("#7DD3FC")
    val pillPath = Path().apply {
        addRoundRect(rect, cornerR, cornerR, Path.Direction.CW)
    }
    drawPaleNeonBackdrop(canvas, pillPath, w / 2f, h / 2f, cornerR, accent)

    val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(145, 148, 163, 184)
        strokeWidth = 2.4f
    }
    val flagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 35f
        textAlign = Paint.Align.CENTER
    }
    val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E2E8F0")
        textSize = 19f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    if (isHorizontal) {
        canvas.drawLine(w / 2f, 28f, w / 2f, h - 28f, dividerPaint)
        canvas.drawText(iso2ToFlagEmoji(placement.firstCountryCode), w * 0.31f, h * 0.49f, flagPaint)
        canvas.drawText(placement.firstCountryCode, w * 0.31f, h * 0.72f, codePaint)
        canvas.drawText(iso2ToFlagEmoji(placement.secondCountryCode), w * 0.69f, h * 0.49f, flagPaint)
        canvas.drawText(placement.secondCountryCode, w * 0.69f, h * 0.72f, codePaint)
    } else {
        canvas.drawLine(28f, h / 2f, w - 28f, h / 2f, dividerPaint)
        canvas.drawText(iso2ToFlagEmoji(placement.firstCountryCode), w / 2f, h * 0.30f, flagPaint)
        canvas.drawText(placement.firstCountryCode, w / 2f, h * 0.43f, codePaint)
        canvas.drawText(iso2ToFlagEmoji(placement.secondCountryCode), w / 2f, h * 0.70f, flagPaint)
        canvas.drawText(placement.secondCountryCode, w / 2f, h * 0.83f, codePaint)
    }
    return bmp
}

private fun createSimpleEventCircleBitmap(accentHex: String, glyph: String): Bitmap {
    val size = 128
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = size / 2f
    val cy = size / 2f
    val r = 48f
    val accent = Color.parseColor(accentHex)
    val circle = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
    drawPaleNeonBackdrop(canvas, circle, cx, cy, r, accent)

    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        style = Paint.Style.STROKE
        strokeWidth = 3.2f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    when (glyph) {
        "€" -> {
            // Pure geometric monoline Euro symbol mathematically centered inside concentric inner ring
            canvas.drawCircle(cx, cy, 30f, Paint(stroke).apply { strokeWidth = 2.6f })
            val euroCx = cx + 2.5f
            val er = 16.5f
            val oval = RectF(euroCx - er, cy - er, euroCx + er, cy + er)
            canvas.drawArc(oval, 46f, 268f, false, stroke)
            canvas.drawLine(cx - 17.5f, cy - 4.2f, cx + 6.5f, cy - 4.2f, stroke)
            canvas.drawLine(cx - 17.5f, cy + 4.2f, cx + 3.5f, cy + 4.2f, stroke)
        }
        "TRAIN" -> {
            // Streamlined side-profile car-train shuttle with cab windshield, windows, stripe & rail
            val body = Path().apply {
                moveTo(cx - 28f, cy + 7f)
                lineTo(cx - 28f, cy - 11f)
                quadTo(cx - 28f, cy - 16f, cx - 22f, cy - 16f)
                lineTo(cx + 8f, cy - 16f)
                quadTo(cx + 16f, cy - 16f, cx + 21f, cy - 9f)
                lineTo(cx + 29f, cy + 1f)
                quadTo(cx + 31f, cy + 7f, cx + 24f, cy + 7f)
                close()
            }
            canvas.drawPath(body, stroke)
            val thin = Paint(stroke).apply { strokeWidth = 2.5f }
            canvas.drawRoundRect(RectF(cx - 22f, cy - 11f, cx - 11f, cy - 3f), 1.8f, 1.8f, thin)
            canvas.drawRoundRect(RectF(cx - 7f, cy - 11f, cx + 4f, cy - 3f), 1.8f, 1.8f, thin)
            val cab = Path().apply {
                moveTo(cx + 8f, cy - 11f)
                lineTo(cx + 15f, cy - 11f)
                lineTo(cx + 21f, cy - 3f)
                lineTo(cx + 8f, cy - 3f)
                close()
            }
            canvas.drawPath(cab, thin)
            canvas.drawLine(cx - 27f, cy + 1.5f, cx + 27f, cy + 1.5f, thin)
            canvas.drawLine(cx - 31f, cy + 14.5f, cx + 31f, cy + 14.5f, stroke)
            canvas.drawCircle(cx - 16f, cy + 11f, 2.6f, thin)
            canvas.drawCircle(cx + 14f, cy + 11f, 2.6f, thin)
        }
        else -> {
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                textSize = 48f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val fm = tp.fontMetrics
            canvas.drawText(glyph, cx, cy - (fm.ascent + fm.descent) / 2f, tp)
        }
    }
    return bmp
}

/**
 * Crisp white directional arrowhead pointing UP (0° north) with subtle dark halo outline,
 * rotated by MapLibre to match the exact outgoing road bearing of the upcoming turn.
 */
private fun createTurnArrowHeadBitmap(): Bitmap {
    val size = 64
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = size / 2f

    val head = Path().apply {
        moveTo(cx, 6f)
        lineTo(size - 10f, size - 14f)
        lineTo(cx, size - 24f)
        lineTo(10f, size - 14f)
        close()
    }
    val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        style = Paint.Style.STROKE
        strokeWidth = 6f
        strokeJoin = Paint.Join.ROUND
    }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawPath(head, outline)
    canvas.drawPath(head, fill)
    return bmp
}

/**
 * Draws a sharp forward-pointing chevron (`>`) aligned along MapLibre's line-placement direction
 * (pointing right along +X = forward along LineString vertices) for TomTom-style traffic flow.
 */
private fun createFlowChevronBitmap(phaseOffsetPx: Float, alpha: Int): Bitmap {
    val w = 36
    val h = 24
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cy = h / 2f
    val cx = w / 2f + phaseOffsetPx

    val darkUnderlay = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb((alpha * 0.85f).toInt(), 127, 29, 29)
        style = Paint.Style.STROKE
        strokeWidth = 6.5f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val brightChevron = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(alpha, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = 3.2f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val path = Path().apply {
        moveTo(cx - 5.5f, cy - 6.5f)
        lineTo(cx + 3.5f, cy)
        lineTo(cx - 5.5f, cy + 6.5f)
    }
    canvas.drawPath(path, darkUnderlay)
    canvas.drawPath(path, brightChevron)
    return bmp
}

private fun createHazardBadgeBitmap(kind: TrafficHazardKind): Bitmap {
    val size = 116
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = size / 2f
    val cy = size / 2f
    val r = 44f
    val accent = Color.parseColor(kind.accentHex)
    val circle = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
    drawPaleNeonBackdrop(canvas, circle, cx, cy, r, accent)

    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        style = Paint.Style.STROKE
        strokeWidth = 3.6f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val thin = Paint(stroke).apply { strokeWidth = 2.8f }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        style = Paint.Style.FILL
    }

    when (kind) {
        TrafficHazardKind.ROAD_CLOSED -> {
            canvas.drawRoundRect(RectF(cx - 21f, cy - 5.5f, cx + 21f, cy + 5.5f), 4f, 4f, stroke)
        }
        TrafficHazardKind.LANE_CLOSED -> {
            // European 2-lane closure: straight left lane, dashed divider, right lane merging left + X
            canvas.drawLine(cx - 14f, cy - 22f, cx - 14f, cy + 22f, stroke)
            canvas.drawLine(cx, cy - 20f, cx, cy - 11f, thin)
            canvas.drawLine(cx, cy - 4f, cx, cy + 5f, thin)
            canvas.drawLine(cx, cy + 12f, cx, cy + 21f, thin)
            val rightLane = Path().apply {
                moveTo(cx + 14f, cy + 22f)
                lineTo(cx + 14f, cy + 6f)
                quadTo(cx + 14f, cy - 3f, cx + 2f, cy - 9f)
            }
            canvas.drawPath(rightLane, stroke)
            // Small crisp X marking the closed right lane
            canvas.drawLine(cx + 8f, cy - 21f, cx + 20f, cy - 9f, stroke)
            canvas.drawLine(cx + 20f, cy - 21f, cx + 8f, cy - 9f, stroke)
        }
        TrafficHazardKind.ROADWORKS -> {
            // Striped traffic cone
            val cone = Path().apply {
                moveTo(cx - 5f, cy - 21f)
                lineTo(cx + 5f, cy - 21f)
                lineTo(cx + 16f, cy + 18f)
                lineTo(cx - 16f, cy + 18f)
                close()
            }
            canvas.drawPath(cone, stroke)
            canvas.drawLine(cx - 22f, cy + 18f, cx + 22f, cy + 18f, stroke)
            canvas.drawLine(cx - 8f, cy - 8f, cx + 8f, cy - 8f, thin)
            canvas.drawLine(cx - 11f, cy + 3f, cx + 11f, cy + 3f, thin)
        }
        TrafficHazardKind.HEAVY_TRAFFIC,
        TrafficHazardKind.MODERATE_TRAFFIC,
        TrafficHazardKind.LIGHT_TRAFFIC,
        -> {
            // Stacked 2-car queue
            val backCar = Path().apply {
                moveTo(cx - 12f, cy - 11f)
                lineTo(cx - 6f, cy - 20f)
                lineTo(cx + 14f, cy - 20f)
                lineTo(cx + 20f, cy - 11f)
                lineTo(cx + 23f, cy - 11f)
                lineTo(cx + 23f, cy - 2f)
            }
            canvas.drawPath(backCar, thin)
            canvas.drawLine(cx - 10f, cy - 11f, cx + 19f, cy - 11f, thin)
            val frontCar = Path().apply {
                moveTo(cx - 20f, cy + 4f)
                lineTo(cx - 13f, cy - 5f)
                lineTo(cx + 7f, cy - 5f)
                lineTo(cx + 14f, cy + 4f)
                lineTo(cx + 19f, cy + 4f)
                lineTo(cx + 19f, cy + 16f)
                lineTo(cx - 24f, cy + 16f)
                lineTo(cx - 24f, cy + 4f)
                close()
            }
            canvas.drawPath(frontCar, stroke)
            canvas.drawLine(cx - 19f, cy + 4f, cx + 13f, cy + 4f, thin)
            canvas.drawCircle(cx - 14f, cy + 17f, 3.8f, stroke)
            canvas.drawCircle(cx + 8f, cy + 17f, 3.8f, stroke)
        }
        TrafficHazardKind.ACCIDENT,
        TrafficHazardKind.DANGEROUS_CONDITIONS,
        -> {
            val tri = Path().apply {
                moveTo(cx, cy - 23f)
                lineTo(cx + 24f, cy + 17f)
                lineTo(cx - 24f, cy + 17f)
                close()
            }
            canvas.drawPath(tri, Paint(stroke).apply { pathEffect = CornerPathEffect(4f) })
            canvas.drawLine(cx, cy - 8f, cx, cy + 5f, stroke)
            canvas.drawCircle(cx, cy + 11.5f, 2.8f, fill)
        }
        TrafficHazardKind.ICE_SNOW -> {
            // 6-branch geometric snowflake
            val armR = 23f
            val branchR = 13f
            val twigLen = 6.5f
            for (i in 0 until 6) {
                val angle = Math.toRadians((i * 60).toDouble())
                val cos = kotlin.math.cos(angle).toFloat()
                val sin = kotlin.math.sin(angle).toFloat()
                canvas.drawLine(cx, cy, cx + cos * armR, cy + sin * armR, thin)
                val bx = cx + cos * branchR
                val by = cy + sin * branchR
                val a1 = Math.toRadians((i * 60 + 48).toDouble())
                val a2 = Math.toRadians((i * 60 - 48).toDouble())
                canvas.drawLine(bx, by, bx + kotlin.math.cos(a1).toFloat() * twigLen, by + kotlin.math.sin(a1).toFloat() * twigLen, thin)
                canvas.drawLine(bx, by, bx + kotlin.math.cos(a2).toFloat() * twigLen, by + kotlin.math.sin(a2).toFloat() * twigLen, thin)
            }
        }
        TrafficHazardKind.RAIN_FLOOD -> {
            val cloud = Path().apply {
                moveTo(cx - 16f, cy + 2f)
                quadTo(cx - 25f, cy + 2f, cx - 23f, cy - 8f)
                quadTo(cx - 20f, cy - 16f, cx - 10f, cy - 15f)
                quadTo(cx - 3f, cy - 26f, cx + 10f, cy - 17f)
                quadTo(cx + 22f, cy - 16f, cx + 22f, cy - 6f)
                quadTo(cx + 23f, cy + 2f, cx + 14f, cy + 2f)
                close()
            }
            canvas.drawPath(cloud, stroke)
            canvas.drawLine(cx - 12f, cy + 10f, cx - 16f, cy + 21f, thin)
            canvas.drawLine(cx + 1f, cy + 10f, cx - 3f, cy + 21f, thin)
            canvas.drawLine(cx + 14f, cy + 10f, cx + 10f, cy + 21f, thin)
        }
        TrafficHazardKind.FOG -> {
            for (dy in listOf(-12f, 0f, 12f)) {
                val fog = Path().apply {
                    moveTo(cx - 22f, cy + dy)
                    cubicTo(cx - 10f, cy + dy - 5f, cx + 10f, cy + dy + 5f, cx + 22f, cy + dy)
                }
                canvas.drawPath(fog, stroke)
            }
        }
        TrafficHazardKind.WIND -> {
            val g1 = Path().apply {
                moveTo(cx - 23f, cy - 5f)
                lineTo(cx + 9f, cy - 5f)
                cubicTo(cx + 21f, cy - 5f, cx + 22f, cy - 20f, cx + 11f, cy - 19f)
            }
            val g2 = Path().apply {
                moveTo(cx - 19f, cy + 6f)
                lineTo(cx + 12f, cy + 6f)
                cubicTo(cx + 24f, cy + 6f, cx + 23f, cy + 20f, cx + 12f, cy + 19f)
            }
            canvas.drawPath(g1, stroke)
            canvas.drawPath(g2, stroke)
        }
    }
    return bmp
}

private fun createPoiBadgeBitmap(accentHex: String, category: PoiCategory): Bitmap {
    val w = 128
    val h = 136
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = w / 2f
    val cy = 60f
    val r = 46f
    val accent = Color.parseColor(accentHex)

    val pinPath = buildSeamlessTeardropPath(cx, cy, r, tipDrop = 10f)
    drawPaleNeonBackdrop(canvas, pinPath, cx, cy, r, accent)

    val fgStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        style = Paint.Style.STROKE
        strokeWidth = 3.2f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val fgFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        style = Paint.Style.FILL
    }

    when (category) {
        PoiCategory.PARKING -> {
            // Pure analytical geometric hollow double-outlined P (zero font artifacts)
            val xL = cx - 18f
            val yT = cy - 23f
            val yB = cy + 23f
            val stemW = 10.5f
            val stemR = xL + stemW
            val yMid = cy + 5f
            val outerR = (yMid - yT) / 2f // 14f
            val arcCx = cx + 4.5f
            val outerP = Path().apply {
                moveTo(xL, yB)
                lineTo(xL, yT)
                lineTo(arcCx, yT)
                arcTo(RectF(arcCx - outerR, yT, arcCx + outerR, yMid), -90f, 180f, false)
                lineTo(stemR, yMid)
                lineTo(stemR, yB)
                close()
            }
            val inset = 8.0f
            val inT = yT + inset
            val inB = yMid - inset
            val inR = (inB - inT) / 2f // 6f
            val innerD = Path().apply {
                moveTo(stemR, inB)
                lineTo(stemR, inT)
                lineTo(arcCx, inT)
                arcTo(RectF(arcCx - inR, inT, arcCx + inR, inB), -90f, 180f, false)
                close()
            }
            val pPaint = Paint(fgStroke).apply {
                strokeWidth = 3.0f
                pathEffect = CornerPathEffect(2.0f)
            }
            canvas.drawPath(outerP, pPaint)
            canvas.drawPath(innerD, pPaint)
        }

        PoiCategory.FUEL -> {
            canvas.drawRoundRect(RectF(cx - 19f, cy - 22f, cx + 6f, cy + 23f), 4f, 4f, fgStroke)
            canvas.drawLine(cx - 24f, cy + 23f, cx + 11f, cy + 23f, fgStroke)
            canvas.drawRoundRect(RectF(cx - 13f, cy - 16f, cx, cy - 4f), 2f, 2f, fgStroke)
            val hose = Path().apply {
                moveTo(cx + 6f, cy - 8f)
                lineTo(cx + 17f, cy - 8f)
                lineTo(cx + 17f, cy + 14f)
                quadTo(cx + 17f, cy + 19f, cx + 12f, cy + 19f)
                lineTo(cx + 6f, cy + 19f)
            }
            canvas.drawPath(hose, fgStroke)
            canvas.drawLine(cx + 13f, cy - 18f, cx + 22f, cy - 11f, fgStroke)
        }

        PoiCategory.REST_AREA -> {
            // Left: Single continuous stepped 3-tier pine silhouette (no internal crossing lines)
            val tx = cx - 15f
            val pine = Path().apply {
                moveTo(tx, cy - 24f)
                lineTo(tx + 9f, cy - 11f)
                lineTo(tx + 4.5f, cy - 11f)
                lineTo(tx + 12f, cy + 1f)
                lineTo(tx + 6.5f, cy + 1f)
                lineTo(tx + 14.5f, cy + 13f)
                lineTo(tx - 14.5f, cy + 13f)
                lineTo(tx - 6.5f, cy + 1f)
                lineTo(tx - 12f, cy + 1f)
                lineTo(tx - 4.5f, cy - 11f)
                lineTo(tx - 9f, cy - 11f)
                close()
            }
            canvas.drawPath(pine, fgStroke)
            canvas.drawLine(tx, cy + 13f, tx, cy + 22f, fgStroke)
            // Right: Clean park bench (2 backrest slats + seat + legs)
            canvas.drawLine(cx + 4f, cy + 1f, cx + 25f, cy + 1f, fgStroke)
            canvas.drawLine(cx + 4f, cy + 7f, cx + 25f, cy + 7f, fgStroke)
            canvas.drawLine(cx + 2f, cy + 13f, cx + 27f, cy + 13f, fgStroke)
            canvas.drawLine(cx + 6f, cy + 1f, cx + 6f, cy + 22f, fgStroke)
            canvas.drawLine(cx + 23f, cy + 1f, cx + 23f, cy + 22f, fgStroke)
        }

        PoiCategory.RESTAURANT -> {
            // Sleek thin outlined silhouettes: 3-tine fork (left) + curved dining knife (right)
            val cStroke = Paint(fgStroke).apply { strokeWidth = 2.6f }
            val fork = Path().apply {
                moveTo(cx - 19f, cy - 22f)
                lineTo(cx - 19f, cy - 7f)
                quadTo(cx - 19f, cy - 2f, cx - 14.5f, cy - 1.5f)
                lineTo(cx - 14.5f, cy + 21f)
                quadTo(cx - 14.5f, cy + 23.5f, cx - 12f, cy + 23.5f)
                quadTo(cx - 9.5f, cy + 23.5f, cx - 9.5f, cy + 21f)
                lineTo(cx - 9.5f, cy - 1.5f)
                quadTo(cx - 5f, cy - 2f, cx - 5f, cy - 7f)
                lineTo(cx - 5f, cy - 22f)
            }
            canvas.drawPath(fork, cStroke)
            canvas.drawLine(cx - 14.3f, cy - 22f, cx - 14.3f, cy - 10f, cStroke)
            canvas.drawLine(cx - 9.7f, cy - 22f, cx - 9.7f, cy - 10f, cStroke)
            val knife = Path().apply {
                moveTo(cx + 9.5f, cy + 21f)
                lineTo(cx + 9.5f, cy - 22f)
                quadTo(cx + 20f, cy - 14f, cx + 19f, cy - 3f)
                quadTo(cx + 18.5f, cy + 1f, cx + 14.5f, cy + 1.5f)
                lineTo(cx + 14.5f, cy + 21f)
                quadTo(cx + 14.5f, cy + 23.5f, cx + 12f, cy + 23.5f)
                quadTo(cx + 9.5f, cy + 23.5f, cx + 9.5f, cy + 21f)
                close()
            }
            canvas.drawPath(knife, cStroke)
        }

        PoiCategory.CAMPING -> {
            // Left: A-frame tent with crossed apex poles & clean open doorway triangle
            val tent = Path().apply {
                moveTo(cx - 8f, cy - 18f)
                lineTo(cx + 12f, cy + 18f)
                lineTo(cx - 28f, cy + 18f)
                close()
            }
            val door = Path().apply {
                moveTo(cx - 15f, cy + 18f)
                lineTo(cx - 8f, cy + 2f)
                lineTo(cx - 1f, cy + 18f)
            }
            canvas.drawPath(tent, fgStroke)
            canvas.drawPath(door, fgStroke)
            canvas.drawLine(cx - 12f, cy - 24f, cx - 4f, cy - 14f, fgStroke)
            canvas.drawLine(cx - 4f, cy - 24f, cx - 12f, cy - 14f, fgStroke)
            // Right: Outlined campfire flame & crossed logs
            val flame = Path().apply {
                moveTo(cx + 20f, cy - 10f)
                quadTo(cx + 28f, cy + 1f, cx + 20f, cy + 8f)
                quadTo(cx + 12f, cy + 1f, cx + 20f, cy - 10f)
                close()
            }
            canvas.drawPath(flame, fgStroke)
            canvas.drawLine(cx + 14f, cy + 15f, cx + 26f, cy + 19f, fgStroke)
            canvas.drawLine(cx + 26f, cy + 15f, cx + 14f, cy + 19f, fgStroke)
        }

        PoiCategory.EV_CHARGING -> {
            val bolt = Path().apply {
                moveTo(cx + 5f, cy - 25f)
                lineTo(cx - 15f, cy + 2f)
                lineTo(cx - 1f, cy + 2f)
                lineTo(cx - 6f, cy + 25f)
                lineTo(cx + 15f, cy - 2f)
                lineTo(cx + 1f, cy - 2f)
                close()
            }
            canvas.drawPath(bolt, fgStroke)
        }

        PoiCategory.CITY_CENTER -> {
            canvas.drawRect(cx - 22f, cy - 2f, cx - 10f, cy + 20f, fgStroke)
            canvas.drawRect(cx - 7f, cy - 21f, cx + 7f, cy + 20f, fgStroke)
            canvas.drawRect(cx + 10f, cy - 10f, cx + 22f, cy + 20f, fgStroke)
            canvas.drawCircle(cx, cy - 12f, 2f, fgFill)
            canvas.drawCircle(cx, cy - 3f, 2f, fgFill)
        }
    }

    return bmp
}
