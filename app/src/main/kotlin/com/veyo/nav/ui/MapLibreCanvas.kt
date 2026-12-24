package com.veyo.nav.ui

import android.content.res.Configuration
import android.graphics.Color
import android.view.Gravity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.PositionSource
import com.veyo.nav.domain.model.Route
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillExtrusionLayer
import org.maplibre.android.style.layers.HillshadeLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.RasterDemSource
import org.maplibre.android.style.sources.TileSet
import org.maplibre.android.style.sources.VectorSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

private const val DEM_SOURCE_ID = "veyo-dem-source"
private const val HILLSHADE_LAYER_ID = "veyo-hillshade-layer"
private const val BUILDINGS_3D_LAYER_ID = "veyo-buildings-3d-layer"
private const val ALT_ROUTE_SOURCE_ID = "veyo-alt-route-source"
private const val ALT_ROUTE_LINE_LAYER_ID = "veyo-alt-route-line-layer"
private const val ROUTE_SOURCE_ID = "veyo-route-source"
private const val ROUTE_CASING_LAYER_ID = "veyo-route-casing-layer"
private const val ROUTE_LINE_LAYER_ID = "veyo-route-line-layer"
private const val PINS_SOURCE_ID = "veyo-pins-source"
private const val ORIGIN_LAYER_ID = "veyo-origin-layer"
private const val WAYPOINT_LAYER_ID = "veyo-waypoint-layer"
private const val DEST_LAYER_ID = "veyo-dest-layer"
private const val TAPPED_LAYER_ID = "veyo-tapped-layer"
private const val VEHICLE_SOURCE_ID = "veyo-vehicle-source"
private const val VEHICLE_HALO_LAYER_ID = "veyo-vehicle-halo-layer"
private const val VEHICLE_DOT_LAYER_ID = "veyo-vehicle-dot-layer"
private const val AWS_TERRARIUM_DEM_URL =
    "https://s3.amazonaws.com/elevation-tiles-prod/terrarium/{z}/{x}/{y}.png"

/**
 * MapLibre Native canvas supporting:
 * - Safe inset bounds for MapLibre's compass & attribution so nothing overlaps the status bar / battery icon
 * - True lower-third **3D Heading-Up Navigation Camera** (`tilt = 60°`, `zoom = 16.5`) while moving & following
 * - Flat **2D Overhead Mode** (`tilt = 0°`, `bearing = 0°`) when idle or panning manually
 * - **3D Extruded Buildings** (`FillExtrusionLayer`) + **30m Alpine DEM Hillshade** (`RasterDemSource`)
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
    activeRoute: Route?,
    alternativeRoutes: List<Route>,
    vehiclePosition: GeoPoint,
    vehicleBearingDegrees: Double,
    positionSource: PositionSource,
    isDemoDriving: Boolean,
    isCameraFollowing: Boolean,
    cameraCenterRequestId: Long,
    cameraFocusPoint: GeoPoint? = null,
    cameraFocusRequestId: Long = 0L,
    onMapClick: (GeoPoint) -> Unit,
    onUserPannedMap: () -> Unit,
    onStyleLoadFailed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val lifecycleOwner = LocalLifecycleOwner.current
    val statusBarTopPx = WindowInsets.statusBars.getTop(density)
    val compassTopMarginPx = statusBarTopPx + with(density) { (if (isLandscape) 148.dp else 196.dp).roundToPx() }
    val sideMarginPx = with(density) { 14.dp.roundToPx() }
    val bottomControlMarginPx = with(density) { (if (isLandscape) 24.dp else 112.dp).roundToPx() }
    val naviHorizonPaddingPx = with(density) { (if (isLandscape) 96.dp else 180.dp).toPx().toDouble() }
    val naviRightPaddingPx = with(density) { (if (isLandscape) 260.dp else 0.dp).toPx().toDouble() }

    val latestOnMapClick by rememberUpdatedState(onMapClick)
    val latestOnUserPannedMap by rememberUpdatedState(onUserPannedMap)
    val latestOnStyleLoadFailed by rememberUpdatedState(onStyleLoadFailed)

    remember { MapLibre.getInstance(context.applicationContext) }

    val mapView = remember {
        MapView(context).apply { onCreate(null) }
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

    LaunchedEffect(mapLibreMap, styleUri) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (loadedStyleUri == styleUri) return@LaunchedEffect
        loadedStyleUri = styleUri
        map.setStyle(Style.Builder().fromUri(styleUri)) { style ->
            ensureTerrainAnd3dLayers(style, isNightTheme, terrainHillshadeEnabled)
            ensureOverlayLayers(style)
            updateOverlays(
                style = style,
                origin = origin,
                destination = destination,
                intermediateWaypoints = intermediateWaypoints,
                pendingMapTap = pendingMapTap,
                activeRoute = activeRoute,
                alternativeRoutes = alternativeRoutes,
                vehiclePosition = vehiclePosition,
                positionSource = positionSource,
            )
        }
    }

    LaunchedEffect(mapLibreMap, terrainHillshadeEnabled, isNightTheme) {
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        ensureTerrainAnd3dLayers(style, isNightTheme, terrainHillshadeEnabled)
    }

    LaunchedEffect(
        mapLibreMap,
        origin,
        destination,
        intermediateWaypoints,
        pendingMapTap,
        activeRoute,
        alternativeRoutes,
        vehiclePosition,
        positionSource,
    ) {
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        ensureOverlayLayers(style)
        updateOverlays(
            style = style,
            origin = origin,
            destination = destination,
            intermediateWaypoints = intermediateWaypoints,
            pendingMapTap = pendingMapTap,
            activeRoute = activeRoute,
            alternativeRoutes = alternativeRoutes,
            vehiclePosition = vehiclePosition,
            positionSource = positionSource,
        )
    }

    // Keep MapLibre compass & logo margins synced on rotation
    LaunchedEffect(mapLibreMap, isLandscape, compassTopMarginPx, bottomControlMarginPx) {
        val map = mapLibreMap ?: return@LaunchedEffect
        map.uiSettings.apply {
            compassGravity = Gravity.TOP or Gravity.START
            setCompassMargins(sideMarginPx, compassTopMarginPx, 0, 0)
            setLogoMargins(sideMarginPx, 0, 0, bottomControlMarginPx)
            setAttributionMargins(sideMarginPx, 0, 0, bottomControlMarginPx)
        }
    }

    // Smooth lower-third 3D heading-up navigation camera while moving & following
    LaunchedEffect(
        mapLibreMap,
        vehiclePosition,
        vehicleBearingDegrees,
        isDemoDriving,
        isCameraFollowing,
        isLandscape,
    ) {
        if (!isDemoDriving || !isCameraFollowing) return@LaunchedEffect
        val map = mapLibreMap ?: return@LaunchedEffect
        map.easeCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder()
                    .target(LatLng(vehiclePosition.latitude, vehiclePosition.longitude))
                    .bearing(vehicleBearingDegrees)
                    .tilt(60.0)
                    .zoom(16.5)
                    .padding(0.0, naviHorizonPaddingPx, naviRightPaddingPx, 0.0)
                    .build(),
            ),
            200,
            false,
        )
    }

    // Flatten back to 2D overhead when idle or manually panning
    LaunchedEffect(mapLibreMap, isDemoDriving, isCameraFollowing) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (!isDemoDriving || !isCameraFollowing) {
            if (map.cameraPosition.tilt > 1.0) {
                map.animateCamera(
                    CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder(map.cameraPosition)
                            .tilt(0.0)
                            .bearing(0.0)
                            .padding(0.0, 0.0, naviRightPaddingPx, 0.0)
                            .build(),
                    ),
                    350,
                )
            }
        }
    }

    // Focus camera on a tapped TomTom Route Bar event (2D overhead view)
    LaunchedEffect(mapLibreMap, cameraFocusRequestId) {
        if (cameraFocusRequestId == 0L || cameraFocusPoint == null) return@LaunchedEffect
        val map = mapLibreMap ?: return@LaunchedEffect
        map.animateCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder()
                    .target(LatLng(cameraFocusPoint.latitude, cameraFocusPoint.longitude))
                    .tilt(0.0)
                    .bearing(0.0)
                    .zoom(14.5)
                    .padding(0.0, 0.0, naviRightPaddingPx, 0.0)
                    .build(),
            ),
            450,
        )
    }

    // Explicit Re-center / Center button press
    LaunchedEffect(mapLibreMap, cameraCenterRequestId) {
        if (cameraCenterRequestId == 0L) return@LaunchedEffect
        val map = mapLibreMap ?: return@LaunchedEffect
        val builder = CameraPosition.Builder()
            .target(LatLng(vehiclePosition.latitude, vehiclePosition.longitude))
        if (isDemoDriving) {
            builder
                .tilt(60.0)
                .bearing(vehicleBearingDegrees)
                .zoom(16.5)
                .padding(0.0, naviHorizonPaddingPx, naviRightPaddingPx, 0.0)
        } else {
            builder
                .tilt(0.0)
                .bearing(0.0)
                .zoom(13.5)
                .padding(0.0, 0.0, naviRightPaddingPx, 0.0)
        }
        map.animateCamera(CameraUpdateFactory.newCameraPosition(builder.build()), 450)
    }

    AndroidView(
        modifier = modifier,
        factory = {
            mapView.addOnDidFailLoadingMapListener {
                latestOnStyleLoadFailed()
            }
            mapView.getMapAsync { map ->
                map.uiSettings.apply {
                    isCompassEnabled = true
                    compassGravity = Gravity.TOP or Gravity.START
                    setCompassMargins(sideMarginPx, compassTopMarginPx, 0, 0)
                    setLogoMargins(sideMarginPx, 0, 0, bottomControlMarginPx)
                    setAttributionMargins(sideMarginPx, 0, 0, bottomControlMarginPx)
                }
                map.cameraPosition = CameraPosition.Builder()
                    .target(LatLng(vehiclePosition.latitude, vehiclePosition.longitude))
                    .zoom(13.0)
                    .tilt(0.0)
                    .build()
                map.addOnCameraMoveStartedListener { reason ->
                    if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                        latestOnUserPannedMap()
                    }
                }
                map.addOnMapClickListener { latLng ->
                    latestOnMapClick(GeoPoint(latLng.latitude, latLng.longitude))
                    true
                }
                mapLibreMap = map
            }
            mapView
        },
    )
}

private fun ensureTerrainAnd3dLayers(
    style: Style,
    isNightTheme: Boolean,
    terrainHillshadeEnabled: Boolean,
) {
    // 1. 30m Alpine DEM Hillshade (free AWS Terrarium elevation tiles)
    runCatching {
        if (style.getSource(DEM_SOURCE_ID) == null) {
            val tileSet = TileSet("2.2.0", AWS_TERRARIUM_DEM_URL).apply {
                encoding = "terrarium"
                minZoom = 0f
                maxZoom = 14f
            }
            style.addSource(RasterDemSource(DEM_SOURCE_ID, tileSet, 256))
        }
        val existingHillshade = style.getLayer(HILLSHADE_LAYER_ID)
        val visibility = if (terrainHillshadeEnabled) Property.VISIBLE else Property.NONE
        if (existingHillshade == null) {
            val hillshade = HillshadeLayer(HILLSHADE_LAYER_ID, DEM_SOURCE_ID).withProperties(
                PropertyFactory.hillshadeExaggeration(if (isNightTheme) 0.55f else 0.7f),
                PropertyFactory.hillshadeShadowColor(
                    if (isNightTheme) Color.parseColor("#020617") else Color.parseColor("#334155"),
                ),
                PropertyFactory.hillshadeHighlightColor(
                    if (isNightTheme) Color.parseColor("#334155") else Color.parseColor("#FFFFFF"),
                ),
                PropertyFactory.hillshadeAccentColor(
                    if (isNightTheme) Color.parseColor("#0F172A") else Color.parseColor("#64748B"),
                ),
                PropertyFactory.visibility(visibility),
            )
            // Place below roads/labels when possible so streets remain razor-sharp
            val anchorLayer = style.layers.firstOrNull { layer ->
                layer.id.contains("road", ignoreCase = true) ||
                    layer.id.contains("highway", ignoreCase = true) ||
                    layer.id.contains("water", ignoreCase = true)
            }
            if (anchorLayer != null) {
                style.addLayerBelow(hillshade, anchorLayer.id)
            } else {
                style.addLayer(hillshade)
            }
        } else {
            existingHillshade.setProperties(PropertyFactory.visibility(visibility))
        }
    }

    // 2. 3D Extruded Buildings (visible in both Day & Night themes when zoomed in & tilted)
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
                    minZoom = 14.5f
                    setProperties(
                        PropertyFactory.fillExtrusionColor(buildingColor),
                        PropertyFactory.fillExtrusionOpacity(0.75f),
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

private fun ensureOverlayLayers(style: Style) {
    if (style.getSource(ALT_ROUTE_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(ALT_ROUTE_SOURCE_ID))
    }
    if (style.getLayer(ALT_ROUTE_LINE_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ALT_ROUTE_LINE_LAYER_ID, ALT_ROUTE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.parseColor("#64748B")),
                PropertyFactory.lineOpacity(0.75f),
                PropertyFactory.lineWidth(5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }

    if (style.getSource(ROUTE_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(ROUTE_SOURCE_ID))
    }
    if (style.getLayer(ROUTE_CASING_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ROUTE_CASING_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.parseColor("#0369A1")),
                PropertyFactory.lineWidth(9f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }
    if (style.getLayer(ROUTE_LINE_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ROUTE_LINE_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.parseColor("#38BDF8")),
                PropertyFactory.lineWidth(5.5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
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
            ).withFilter(
                Expression.eq(Expression.get("kind"), Expression.literal("origin")),
            ),
        )
    }
    if (style.getLayer(WAYPOINT_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(WAYPOINT_LAYER_ID, PINS_SOURCE_ID).withProperties(
                PropertyFactory.circleColor(Color.parseColor("#F59E0B")),
                PropertyFactory.circleRadius(7.5f),
                PropertyFactory.circleStrokeColor(Color.WHITE),
                PropertyFactory.circleStrokeWidth(2.5f),
            ).withFilter(
                Expression.eq(Expression.get("kind"), Expression.literal("waypoint")),
            ),
        )
    }
    if (style.getLayer(DEST_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(DEST_LAYER_ID, PINS_SOURCE_ID).withProperties(
                PropertyFactory.circleColor(Color.parseColor("#F43F5E")),
                PropertyFactory.circleRadius(8f),
                PropertyFactory.circleStrokeColor(Color.WHITE),
                PropertyFactory.circleStrokeWidth(2.5f),
            ).withFilter(
                Expression.eq(Expression.get("kind"), Expression.literal("destination")),
            ),
        )
    }
    if (style.getLayer(TAPPED_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(TAPPED_LAYER_ID, PINS_SOURCE_ID).withProperties(
                PropertyFactory.circleColor(Color.parseColor("#A855F7")),
                PropertyFactory.circleRadius(8.5f),
                PropertyFactory.circleStrokeColor(Color.WHITE),
                PropertyFactory.circleStrokeWidth(2.5f),
            ).withFilter(
                Expression.eq(Expression.get("kind"), Expression.literal("tapped")),
            ),
        )
    }

    if (style.getSource(VEHICLE_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(VEHICLE_SOURCE_ID))
    }
    if (style.getLayer(VEHICLE_HALO_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(VEHICLE_HALO_LAYER_ID, VEHICLE_SOURCE_ID).withProperties(
                PropertyFactory.circleColor(Color.parseColor("#2DD4BF")),
                PropertyFactory.circleOpacity(0.28f),
                PropertyFactory.circleRadius(16f),
            ),
        )
    }
    if (style.getLayer(VEHICLE_DOT_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(VEHICLE_DOT_LAYER_ID, VEHICLE_SOURCE_ID).withProperties(
                PropertyFactory.circleColor(Color.parseColor("#0F766E")),
                PropertyFactory.circleRadius(8.5f),
                PropertyFactory.circleStrokeColor(Color.WHITE),
                PropertyFactory.circleStrokeWidth(3f),
            ),
        )
    }
}

private fun updateOverlays(
    style: Style,
    origin: GeoPoint,
    destination: GeoPoint?,
    intermediateWaypoints: List<GeoPoint>,
    pendingMapTap: GeoPoint?,
    activeRoute: Route?,
    alternativeRoutes: List<Route>,
    vehiclePosition: GeoPoint,
    positionSource: PositionSource,
) {
    val altSource = style.getSourceAs<GeoJsonSource>(ALT_ROUTE_SOURCE_ID)
    val altFeatures = alternativeRoutes
        .filter { it.geometry.size >= 2 }
        .map { alt ->
            val pts = alt.geometry.map { Point.fromLngLat(it.longitude, it.latitude) }
            Feature.fromGeometry(LineString.fromLngLats(pts))
        }
    altSource?.setGeoJson(FeatureCollection.fromFeatures(altFeatures))

    val routeSource = style.getSourceAs<GeoJsonSource>(ROUTE_SOURCE_ID)
    if (activeRoute != null && activeRoute.geometry.size >= 2) {
        val pts = activeRoute.geometry.map { Point.fromLngLat(it.longitude, it.latitude) }
        routeSource?.setGeoJson(Feature.fromGeometry(LineString.fromLngLats(pts)))
    } else {
        routeSource?.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
    }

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
        pinFeatures += Feature.fromGeometry(
            Point.fromLngLat(destination.longitude, destination.latitude),
        ).apply {
            addStringProperty("kind", "destination")
        }
    }
    if (pendingMapTap != null) {
        pinFeatures += Feature.fromGeometry(
            Point.fromLngLat(pendingMapTap.longitude, pendingMapTap.latitude),
        ).apply {
            addStringProperty("kind", "tapped")
        }
    }
    style.getSourceAs<GeoJsonSource>(PINS_SOURCE_ID)
        ?.setGeoJson(FeatureCollection.fromFeatures(pinFeatures))

    val dotColor = when (positionSource) {
        PositionSource.GNSS -> Color.parseColor("#0F766E")
        PositionSource.DEAD_RECKONING -> Color.parseColor("#F59E0B")
        PositionSource.LOST -> Color.parseColor("#EF4444")
    }
    style.getLayerAs<CircleLayer>(VEHICLE_DOT_LAYER_ID)
        ?.setProperties(PropertyFactory.circleColor(dotColor))

    style.getSourceAs<GeoJsonSource>(VEHICLE_SOURCE_ID)
        ?.setGeoJson(Feature.fromGeometry(Point.fromLngLat(vehiclePosition.longitude, vehiclePosition.latitude)))
}
