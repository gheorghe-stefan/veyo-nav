package com.veyo.nav.ui

import android.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.Route
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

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

@Composable
fun MapLibreCanvas(
    styleUri: String,
    origin: GeoPoint,
    destination: GeoPoint?,
    intermediateWaypoints: List<GeoPoint>,
    pendingMapTap: GeoPoint?,
    activeRoute: Route?,
    vehiclePosition: GeoPoint,
    isDemoDriving: Boolean,
    isCameraFollowing: Boolean,
    cameraCenterRequestId: Long,
    onMapClick: (GeoPoint) -> Unit,
    onUserPannedMap: () -> Unit,
    onStyleLoadFailed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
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
            ensureOverlayLayers(style)
            updateOverlays(style, origin, destination, intermediateWaypoints, pendingMapTap, activeRoute, vehiclePosition)
        }
    }

    LaunchedEffect(mapLibreMap, origin, destination, intermediateWaypoints, pendingMapTap, activeRoute, vehiclePosition) {
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        ensureOverlayLayers(style)
        updateOverlays(style, origin, destination, intermediateWaypoints, pendingMapTap, activeRoute, vehiclePosition)
    }

    LaunchedEffect(mapLibreMap, vehiclePosition, isDemoDriving, isCameraFollowing) {
        if (!isDemoDriving || !isCameraFollowing) return@LaunchedEffect
        val map = mapLibreMap ?: return@LaunchedEffect
        map.animateCamera(
            CameraUpdateFactory.newLatLng(
                LatLng(vehiclePosition.latitude, vehiclePosition.longitude),
            ),
            200,
        )
    }

    LaunchedEffect(mapLibreMap, cameraCenterRequestId) {
        if (cameraCenterRequestId == 0L) return@LaunchedEffect
        val map = mapLibreMap ?: return@LaunchedEffect
        map.animateCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder()
                    .target(LatLng(vehiclePosition.latitude, vehiclePosition.longitude))
                    .zoom(13.5)
                    .build(),
            ),
            500,
        )
    }

    AndroidView(
        modifier = modifier,
        factory = {
            mapView.addOnDidFailLoadingMapListener {
                latestOnStyleLoadFailed()
            }
            mapView.getMapAsync { map ->
                map.cameraPosition = CameraPosition.Builder()
                    .target(LatLng(vehiclePosition.latitude, vehiclePosition.longitude))
                    .zoom(13.0)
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

private fun ensureOverlayLayers(style: Style) {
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
            ).withFilter(org.maplibre.android.style.expressions.Expression.eq(
                org.maplibre.android.style.expressions.Expression.get("kind"),
                org.maplibre.android.style.expressions.Expression.literal("origin"),
            )),
        )
    }
    if (style.getLayer(WAYPOINT_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(WAYPOINT_LAYER_ID, PINS_SOURCE_ID).withProperties(
                PropertyFactory.circleColor(Color.parseColor("#F59E0B")),
                PropertyFactory.circleRadius(7.5f),
                PropertyFactory.circleStrokeColor(Color.WHITE),
                PropertyFactory.circleStrokeWidth(2.5f),
            ).withFilter(org.maplibre.android.style.expressions.Expression.eq(
                org.maplibre.android.style.expressions.Expression.get("kind"),
                org.maplibre.android.style.expressions.Expression.literal("waypoint"),
            )),
        )
    }
    if (style.getLayer(DEST_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(DEST_LAYER_ID, PINS_SOURCE_ID).withProperties(
                PropertyFactory.circleColor(Color.parseColor("#F43F5E")),
                PropertyFactory.circleRadius(8f),
                PropertyFactory.circleStrokeColor(Color.WHITE),
                PropertyFactory.circleStrokeWidth(2.5f),
            ).withFilter(org.maplibre.android.style.expressions.Expression.eq(
                org.maplibre.android.style.expressions.Expression.get("kind"),
                org.maplibre.android.style.expressions.Expression.literal("destination"),
            )),
        )
    }
    if (style.getLayer(TAPPED_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(TAPPED_LAYER_ID, PINS_SOURCE_ID).withProperties(
                PropertyFactory.circleColor(Color.parseColor("#A855F7")),
                PropertyFactory.circleRadius(8.5f),
                PropertyFactory.circleStrokeColor(Color.WHITE),
                PropertyFactory.circleStrokeWidth(2.5f),
            ).withFilter(org.maplibre.android.style.expressions.Expression.eq(
                org.maplibre.android.style.expressions.Expression.get("kind"),
                org.maplibre.android.style.expressions.Expression.literal("tapped"),
            )),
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
    vehiclePosition: GeoPoint,
) {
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

    style.getSourceAs<GeoJsonSource>(VEHICLE_SOURCE_ID)
        ?.setGeoJson(Feature.fromGeometry(Point.fromLngLat(vehiclePosition.longitude, vehiclePosition.latitude)))
}
