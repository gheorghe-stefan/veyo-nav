package com.veyo.nav.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.automirrored.filled.VolumeMute
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AirportShuttle
import androidx.compose.material.icons.filled.Cabin
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EuroSymbol
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RemoveRoad
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.RoundaboutRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Straight
import androidx.compose.material.icons.filled.Subway
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.filled.TurnLeft
import androidx.compose.material.icons.filled.TurnRight
import androidx.compose.material.icons.filled.TurnSlightLeft
import androidx.compose.material.icons.filled.TurnSlightRight
import androidx.compose.material.icons.filled.UTurnLeft
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.AirportShuttle
import androidx.compose.material.icons.outlined.Cabin
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DirectionsBoat
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.EuroSymbol
import androidx.compose.material.icons.outlined.EvStation
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.LocalParking
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RemoveRoad
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.veyo.nav.diagnostics.PowerDiagnosticsSnapshot
import com.veyo.nav.domain.model.AccessPointResolver
import com.veyo.nav.domain.model.BorderCrossingOrientation
import com.veyo.nav.domain.model.CameraMode
import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.CorridorProximityPreset
import com.veyo.nav.domain.model.CorridorTimelineBuilder
import com.veyo.nav.domain.model.CorridorTimelineItem
import com.veyo.nav.domain.model.DetourProposal
import com.veyo.nav.domain.model.EuropeanJurisdictions
import com.veyo.nav.domain.model.FerryPreference
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.domain.model.MapProviderId
import com.veyo.nav.domain.model.MapThemeMode
import com.veyo.nav.domain.model.PackDownloadState
import com.veyo.nav.domain.model.RegionPackStatus
import com.veyo.nav.domain.model.Poi
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.PositionSource
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteBarPresentationPolicy
import com.veyo.nav.domain.model.RouteElevationProfile
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.RouteOptimization
import com.veyo.nav.domain.model.SavedPlace
import com.veyo.nav.domain.model.TollHandling
import com.veyo.nav.domain.model.TrafficHazardKind
import com.veyo.nav.domain.model.TrafficIncident
import com.veyo.nav.domain.model.TrafficSeverity
import com.veyo.nav.domain.model.TurnInstruction
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.model.VehicleType
import com.veyo.nav.domain.model.VoiceGuidanceMode
import com.veyo.nav.state.NavPanel
import com.veyo.nav.state.NavigationController
import com.veyo.nav.state.NavigationUiState
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale

private val VeyoHudGlassBg = Color(0xFF131D30).copy(alpha = 0.84f)
private val VeyoHudGlassOrb = Color(0xFF1B2840).copy(alpha = 0.78f)
private val VeyoHudGlassBorder = Color(0xFF64748B).copy(alpha = 0.45f)
private val VeyoHudCyanGlow = Color(0xFF38BDF8)
private val VeyoHudEmeraldTop = Color(0xFF126158)
private val VeyoHudEmeraldBottom = Color(0xFF0A3D38)
private val VeyoHudEmeraldBorder = Color(0xFF2DD4BF).copy(alpha = 0.62f)
private val VeyoHudCrimsonTop = Color(0xFFEF4444)
private val VeyoHudCrimsonBottom = Color(0xFFDC2626)
private val VeyoHudAmberGlow = Color(0xFFFBBF24)

@Composable
fun VeyoNavigationScreen(
    controller: NavigationController,
    appVersion: String,
    nativeCoreStatus: String,
    freeStorageGb: Double,
    powerSnapshot: PowerDiagnosticsSnapshot,
    isInPipMode: Boolean = false,
    onDumpThreads: () -> Unit,
    onResetNetworkCounters: () -> Unit = {},
) {
    val state by controller.uiState.collectAsState()
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var showClearRouteConfirm by remember(state.activeRoute != null) { mutableStateOf(false) }
    var showReplaceRouteConfirm by remember(state.pendingMapTap) { mutableStateOf(false) }
    var showSavePlaceDialog by remember(state.pendingMapTap) { mutableStateOf(false) }
    var savePlaceDraftName by remember { mutableStateOf(TextFieldValue("")) }
    var placeToRename by remember { mutableStateOf<SavedPlace?>(null) }
    var renameDraftName by remember { mutableStateOf(TextFieldValue("")) }
    var placeToDelete by remember { mutableStateOf<SavedPlace?>(null) }
    var isBottomBarMinimized by remember { mutableStateOf(false) }
    var liveMapFps by remember { mutableIntStateOf(0) }
    var showHorizonMist by remember { mutableStateOf(false) }
    val hasModalPanel = !isInPipMode && state.activePanel != NavPanel.NONE

    LaunchedEffect(state.activePanel) {
        if (state.activePanel != NavPanel.NONE) {
            isBottomBarMinimized = false
        }
    }

    val isSettingsModal = state.activePanel == NavPanel.SETTINGS ||
        state.activePanel == NavPanel.VEHICLE ||
        state.activePanel == NavPanel.PLANNING_CRITERIA
    BackHandler(enabled = hasModalPanel && !isSettingsModal) {
        controller.closeActivePanel()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Base layer: MapLibre canvas + live driving HUD (blurred & locked whenever a modal window is open)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (hasModalPanel) Modifier.blur(12.dp) else Modifier),
        ) {
            MapLibreCanvas(
                styleUri = state.activeStyle.styleUri,
                isNightTheme = state.activeStyle.effectiveTheme == MapThemeMode.NIGHT,
                terrainHillshadeEnabled = state.terrainHillshadeEnabled,
                origin = state.origin,
                destination = state.destination,
                intermediateWaypoints = state.intermediateWaypoints,
                pendingMapTap = state.pendingMapTap,
                pendingMapTapPoi = state.pendingMapTapPoi,
                pendingMapTapSavedPlace = state.pendingMapTapSavedPlace,
                activeRoute = state.activeRoute,
                alternativeRoutes = state.alternativeRoutes,
                trafficIncidents = state.allDisplayTrafficIncidents,
                panPois = state.mapPanPois,
                savedPlaces = state.savedPlaces,
                selectedCorridorItem = state.selectedCorridorItem,
                selectedMapIncident = state.selectedMapIncident,
                previewedSearchPoi = state.previewedSearchPoi,
                vehiclePosition = state.vehiclePosition,
                vehicleBearingDegrees = state.vehicleBearingDegrees,
                currentSpeedKmh = state.currentSpeedKmh,
                upcomingManeuver = state.activeInstruction?.maneuver ?: state.upcomingManeuverArrow?.maneuver,
                distanceToManeuverMeters = state.activeInstruction?.distanceToManeuverMeters
                    ?: state.upcomingManeuverArrow?.distanceAheadMeters,
                autoZoomEnabled = state.autoZoomEnabled,
                preferred3dTiltDegrees = state.preferred3dTiltDegrees,
                maneuverArrow = state.upcomingManeuverArrow,
                positionSource = state.positionSource,
                isActivelyNavigating = state.isActivelyNavigating,
                isCameraFollowing = state.isCameraFollowing,
                cameraMode = state.cameraMode,
                cameraModeToggleRequestId = state.cameraModeToggleRequestId,
                cameraCenterRequestId = state.cameraCenterRequestId,
                cameraFocusPoint = state.cameraFocusPoint,
                cameraFocusBounds = state.cameraFocusBounds,
                cameraFocusRequestId = state.cameraFocusRequestId,
                onMapClick = controller::onMapTapped,
                onMapPoiClick = controller::onMapPoiClicked,
                onSavedPlaceClick = { controller.onSavedPlaceClicked(it, centerCamera = false) },
                onSearchPoiPinClick = controller::onPreviewedSearchPoiTapped,
                onTrafficIncidentClick = controller::onTrafficIncidentSelected,
                onViewportIdle = controller::onMapViewportIdle,
                onUserPannedMap = controller::onUserPannedMap,
                on3dTiltGestureChanged = controller::on3dTiltGestureChanged,
                onStyleLoadFailed = controller::onStyleLoadFailed,
                motionFrameFlow = controller.motionFrame,
                onPerfSample = controller::logPerfSample,
                onPerfTierChanged = controller::logPerfDowngrade,
                onLiveFpsChanged = { liveMapFps = it },
                onHorizonMistChanged = { showHorizonMist = it },
                modifier = Modifier.fillMaxSize(),
            )

            if (showHorizonMist && !isInPipMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(if (isLandscape) 44.dp else 68.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF0A1222).copy(alpha = 0.78f),
                                    Color(0xFF0A1222).copy(alpha = 0.34f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
            }

            if (isInPipMode) {
                PipNavigationOverlay(state = state)
            } else if (isLandscape) {
                LandscapeHudOverlay(
                    state = state,
                    controller = controller,
                    isBottomBarMinimized = isBottomBarMinimized,
                    onToggleMinimizeBottomBar = {
                        isBottomBarMinimized = !isBottomBarMinimized
                        if (isBottomBarMinimized && state.activePanel != NavPanel.NONE) {
                            controller.togglePanel(state.activePanel)
                        }
                    },
                    onRequestClearRoute = { showClearRouteConfirm = true },
                    onRequestRouteToPendingTap = {
                        if (state.activeRoute != null) {
                            showReplaceRouteConfirm = true
                        } else {
                            controller.routeToPendingTap()
                        }
                    },
                    onRequestSavePosition = {
                        val initial = state.pendingMapTapPoi?.name ?: state.pendingMapTapLabel.orEmpty()
                        savePlaceDraftName = TextFieldValue(initial, TextRange(0, initial.length))
                        showSavePlaceDialog = true
                    },
                    onRequestRenameSavedPlace = { place ->
                        renameDraftName = TextFieldValue(place.name, TextRange(0, place.name.length))
                        placeToRename = place
                    },
                    onRequestDeleteSavedPlace = { place ->
                        placeToDelete = place
                    },
                )
            } else {
                PortraitHudOverlay(
                    state = state,
                    controller = controller,
                    isBottomBarMinimized = isBottomBarMinimized,
                    onToggleMinimizeBottomBar = {
                        isBottomBarMinimized = !isBottomBarMinimized
                        if (isBottomBarMinimized && state.activePanel != NavPanel.NONE) {
                            controller.togglePanel(state.activePanel)
                        }
                    },
                    onRequestClearRoute = { showClearRouteConfirm = true },
                    onRequestRouteToPendingTap = {
                        if (state.activeRoute != null) {
                            showReplaceRouteConfirm = true
                        } else {
                            controller.routeToPendingTap()
                        }
                    },
                    onRequestSavePosition = {
                        val initial = state.pendingMapTapPoi?.name ?: state.pendingMapTapLabel.orEmpty()
                        savePlaceDraftName = TextFieldValue(initial, TextRange(0, initial.length))
                        showSavePlaceDialog = true
                    },
                    onRequestRenameSavedPlace = { place ->
                        renameDraftName = TextFieldValue(place.name, TextRange(0, place.name.length))
                        placeToRename = place
                    },
                    onRequestDeleteSavedPlace = { place ->
                        placeToDelete = place
                    },
                )
            }

            if (!isInPipMode) {
                val fpsColor = when {
                    liveMapFps >= 30 -> Color(0xFF34D399)
                    liveMapFps in 18..29 -> Color(0xFFFBBF24)
                    liveMapFps in 1..17 -> Color(0xFFF87171)
                    else -> Color(0xFF94A3B8)
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF0F172A).copy(alpha = 0.72f),
                    border = BorderStroke(0.5.dp, Color(0xFF475569).copy(alpha = 0.55f)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 0.dp),
                ) {
                    Text(
                        text = if (liveMapFps > 0) "$liveMapFps fps" else "-- fps",
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = fpsColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }

        // Full-screen blurred modal overlay for Route, Turns, Traffic, Vehicle, Settings, Search, Packs
        // Blocks all map touches underneath until closed.
        if (hasModalPanel) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                FullScreenPanelModal(
                    state = state,
                    controller = controller,
                    appVersion = appVersion,
                    nativeCoreStatus = nativeCoreStatus,
                    freeStorageGb = freeStorageGb,
                    powerSnapshot = powerSnapshot,
                    onDumpThreads = onDumpThreads,
                    onResetNetworkCounters = onResetNetworkCounters,
                    onRequestClearRoute = { showClearRouteConfirm = true },
                    onClose = controller::closeActivePanel,
                )
            }
        }

        if (showSavePlaceDialog && state.pendingMapTap != null) {
            val tapPoint = state.pendingMapTap!!
            val tapAddress = state.pendingMapTapPoi?.address
                ?: state.pendingMapTapLabel?.takeIf { it != savePlaceDraftName.text }
            val saveFocusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                runCatching { saveFocusRequester.requestFocus() }
            }
            AlertDialog(
                onDismissRequest = { showSavePlaceDialog = false },
                title = { Text("Save Place", fontWeight = FontWeight.SemiBold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Give this position a memorable name. Saved places stay visible on the map at every zoom level.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = savePlaceDraftName,
                            onValueChange = { savePlaceDraftName = it },
                            label = { Text("Place name") },
                            placeholder = { Text("e.g. Home, Andrei's House") },
                            singleLine = true,
                            trailingIcon = {
                                if (savePlaceDraftName.text.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            savePlaceDraftName = TextFieldValue("")
                                            runCatching { saveFocusRequester.requestFocus() }
                                        },
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear")
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(saveFocusRequester),
                        )
                    }
                },
                confirmButton = {
                    Button(
                        enabled = savePlaceDraftName.text.isNotBlank(),
                        onClick = {
                            controller.savePlace(
                                name = savePlaceDraftName.text,
                                location = tapPoint,
                                address = tapAddress,
                            )
                            showSavePlaceDialog = false
                        },
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showSavePlaceDialog = false }) {
                        Text("Cancel")
                    }
                },
            )
        }

        if (placeToRename != null) {
            val target = placeToRename!!
            val renameFocusRequester = remember(target.id) { FocusRequester() }
            LaunchedEffect(target.id) {
                runCatching { renameFocusRequester.requestFocus() }
            }
            AlertDialog(
                onDismissRequest = { placeToRename = null },
                title = { Text("Rename Saved Place", fontWeight = FontWeight.SemiBold) },
                text = {
                    OutlinedTextField(
                        value = renameDraftName,
                        onValueChange = { renameDraftName = it },
                        label = { Text("New name") },
                        singleLine = true,
                        trailingIcon = {
                            if (renameDraftName.text.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        renameDraftName = TextFieldValue("")
                                        runCatching { renameFocusRequester.requestFocus() }
                                    },
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(renameFocusRequester),
                    )
                },
                confirmButton = {
                    Button(
                        enabled = renameDraftName.text.isNotBlank(),
                        onClick = {
                            controller.renameSavedPlace(target.id, renameDraftName.text)
                            placeToRename = null
                        },
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { placeToRename = null }) {
                        Text("Cancel")
                    }
                },
            )
        }

        if (placeToDelete != null) {
            val target = placeToDelete!!
            AlertDialog(
                onDismissRequest = { placeToDelete = null },
                title = { Text("Remove \"${target.name}\"?", fontWeight = FontWeight.SemiBold) },
                text = { Text("This will remove the saved place from your map and Saved Places list.") },
                confirmButton = {
                    Button(
                        onClick = {
                            controller.deleteSavedPlace(target.id)
                            placeToDelete = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFDC2626),
                            contentColor = Color.White,
                        ),
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { placeToDelete = null }) {
                        Text("Cancel")
                    }
                },
            )
        }

        if (showClearRouteConfirm && state.activeRoute != null) {
            val isNavigating = state.isActivelyNavigating
            val hasAlts = state.alternativeRoutes.isNotEmpty()
            AlertDialog(
                onDismissRequest = { showClearRouteConfirm = false },
                title = {
                    Text(
                        text = if (isNavigating) "Exit navigation?" else "Remove planned route${if (hasAlts) "s" else ""}?",
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                text = {
                    Text(
                        text = if (isNavigating) {
                            "Are you sure you want to exit navigation mode and clear the active route?"
                        } else {
                            "Are you sure you want to remove the planned route${if (hasAlts) "s" else ""}?"
                        },
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showClearRouteConfirm = false
                            controller.clearRoute()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFDC2626),
                            contentColor = Color.White,
                        ),
                    ) {
                        Text(if (isNavigating) "Exit & Clear" else "Remove")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showClearRouteConfirm = false }) {
                        Text("Cancel")
                    }
                },
            )
        }

        if (showReplaceRouteConfirm && state.activeRoute != null && state.pendingMapTap != null) {
            val targetName = state.pendingMapTapLabel ?: "this location"
            AlertDialog(
                onDismissRequest = { showReplaceRouteConfirm = false },
                title = {
                    Text(
                        text = "Replace existing route?",
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                text = {
                    Text(
                        text = "Replace your current route with a new route to $targetName, or add it as a stop?",
                    )
                },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                showReplaceRouteConfirm = false
                                controller.addPendingTapAsWaypoint()
                            },
                        ) {
                            Text("Add stop")
                        }
                        Button(
                            onClick = {
                                showReplaceRouteConfirm = false
                                controller.routeToPendingTap()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF0284C7),
                                contentColor = Color.White,
                            ),
                        ) {
                            Text("Replace")
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showReplaceRouteConfirm = false }) {
                        Text("Cancel")
                    }
                },
            )
        }

        // Blocking spinner overlay while route is being computed
        if (state.isRouting) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f))
                    .clickable(enabled = true, onClick = {}),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    shadowElevation = 10.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                        )
                        Text(
                            text = "Calculating route...",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PipNavigationOverlay(state: NavigationUiState) {
    val route = state.activeRoute
    val progressFrac = if (route != null && route.totalDistanceMeters > 1.0) {
        (state.demoProgressMeters / route.totalDistanceMeters).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val remainingSec = if (route != null && route.totalDistanceMeters > 1.0) {
        (route.estimatedDurationSeconds * (1.0 - progressFrac)).toLong().coerceAtLeast(1L)
    } else {
        route?.estimatedDurationSeconds ?: 0L
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(6.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Compact top turn banner
        val instr = state.activeInstruction
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF0F4C45).copy(alpha = 0.94f),
            contentColor = Color.White,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = maneuverIcon(instr?.maneuver ?: ManeuverType.STRAIGHT),
                    contentDescription = null,
                    tint = Color(0xFF99F6E4),
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (instr != null) {
                        "${RouteBarPresentationPolicy.formatTurnDistance(instr.distanceToManeuverMeters)} • ${instr.text}"
                    } else {
                        state.destinationLabel ?: "Navigating"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Compact bottom route progress + speed + remaining time/km
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF0F172A).copy(alpha = 0.90f),
            contentColor = Color.White,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                LinearProgressIndicator(
                    progress = { progressFrac },
                    color = Color(0xFF38BDF8),
                    trackColor = Color.White.copy(alpha = 0.2f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${state.currentSpeedKmh} km/h",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF38BDF8),
                    )
                    Text(
                        text = "${formatDuration(remainingSec)} • ${formatDistance(state.remainingDistanceMeters)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PortraitHudOverlay(
    state: NavigationUiState,
    controller: NavigationController,
    isBottomBarMinimized: Boolean,
    onToggleMinimizeBottomBar: () -> Unit,
    onRequestClearRoute: () -> Unit,
    onRequestRouteToPendingTap: () -> Unit,
    onRequestSavePosition: () -> Unit,
    onRequestRenameSavedPlace: (SavedPlace) -> Unit,
    onRequestDeleteSavedPlace: (SavedPlace) -> Unit,
) {
    var isToolsExpanded by rememberSaveable(state.isActivelyNavigating) {
        mutableStateOf(!state.isActivelyNavigating)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        // 1. Top HUD: Clean Turn/Detour banners + Collapsible Tools toggle (No Offline Ready pill, no speaker in turn card)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val activeInstruction = state.activeInstruction
            if (activeInstruction != null && state.activeRoute != null) {
                TurnGuidanceBanner(
                    instruction = activeInstruction,
                )
            }

            val proposal = state.detourProposal
            if (proposal != null) {
                DetourProposalCard(
                    proposal = proposal,
                    onAccept = controller::acceptDetourProposal,
                    onDismiss = controller::dismissDetourProposal,
                )
            }

            CollapsibleToolsBar(
                state = state,
                controller = controller,
                expanded = isToolsExpanded,
                onToggle = { isToolsExpanded = !isToolsExpanded },
                wrapInFlowRow = true,
                modifier = Modifier.align(Alignment.End),
            )
        }

        // 2. Middle Flex Band:
        //    - Left (weight 1f): Transient warnings at top, No GPS + Speed cluster & Re-center at bottom-left
        //    - Right: TomTom Route Bar stretched 100% height
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 12.dp, end = 8.dp, top = 2.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.Start,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (state.activeRoute != null && state.routingEngineSource == com.veyo.nav.domain.model.RoutingEngineSource.OFFLINE_VALHALLA) {
                        OfflineRoutingWarningPill(
                            onRetryOnline = controller::retryCurrentRouteOnline,
                        )
                    }
                    state.offlineRoutingMissingPackHint?.let { hint ->
                        OfflineNoPackCard(
                            regionHint = hint,
                            onDownloadPack = controller::openOfflineRoutingPacks,
                            onRetryOnline = controller::retryCurrentRouteOnline,
                            onDismiss = controller::dismissOfflineRoutingMissingBanner,
                        )
                    }
                    StatusBannerPill(state.statusBanner, controller::dismissBanner)
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!state.isCameraFollowing) {
                        RecenterPill(onClick = controller::requestCenterOnVehicle)
                    }
                    if (state.positionSource != PositionSource.GNSS) {
                        NoGpsPill(positionSource = state.positionSource)
                    }
                    SpeedHudCluster(
                        currentSpeedKmh = state.currentSpeedKmh,
                        speedLimitKmh = state.currentSpeedLimitKmh,
                    )
                }
            }

            if (state.activeRoute != null && state.activePanel == NavPanel.NONE) {
                CorridorRailOverlay(
                    routeId = state.activeRoute.id,
                    allItems = state.allCorridorItems,
                    enabledTypes = state.effectiveEnabledCorridorTypes,
                    currentRouteDistanceMeters = state.demoProgressMeters,
                    totalRouteLengthMeters = state.activeRoute.totalDistanceMeters,
                    selectedItemId = state.selectedCorridorItem?.id,
                    onItemClick = { controller.focusOnCorridorItem(it, openedFromOverview = false) },
                    modifier = Modifier.fillMaxHeight(),
                )
            }
        }

        // 3. Bottom HUD: Selected Event / Map Tap Menu / Active Panel + Route/Demo Bar + Minimal 5-Icon Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val selectedIncident = state.selectedMapIncident
            val selectedCorridor = state.selectedCorridorItem
            val tapped = state.pendingMapTap
            if (selectedIncident != null) {
                TrafficIncidentDetailCard(
                    incident = selectedIncident,
                    hasActiveRoute = state.activeRoute != null,
                    onAvoid = controller::avoidSelectedMapIncident,
                    onDismiss = controller::dismissSelectedMapIncident,
                )
            } else if (selectedCorridor != null) {
                CorridorEventDetailCard(
                    item = selectedCorridor,
                    distanceAheadMeters = (selectedCorridor.routeDistanceMeters - state.demoProgressMeters).coerceAtLeast(0.0),
                    openedFromOverview = state.selectedCorridorOpenedFromOverview,
                    onAvoidSection = controller::avoidSelectedCorridorItem,
                    onBackToOverview = controller::returnToRouteOverview,
                    onAddStop = controller::addSelectedCorridorItemAsStop,
                    onDismiss = controller::dismissSelectedCorridorItem,
                )
            } else if (tapped != null) {
                MapTapActionMenu(
                    hasActiveRoute = state.activeRoute != null,
                    tappedPoint = tapped,
                    tappedLabel = state.pendingMapTapLabel,
                    tappedPoi = state.pendingMapTapPoi,
                    tappedSavedPlace = state.pendingMapTapSavedPlace,
                    distanceFromVehicleMeters = RouteGeometry.distanceMeters(state.vehiclePosition, tapped),
                    onRouteHere = onRequestRouteToPendingTap,
                    onSetAsStart = controller::setPendingTapAsStart,
                    onAddStop = controller::addPendingTapAsWaypoint,
                    onExtendDestination = controller::extendRouteToPendingTap,
                    onSavePosition = onRequestSavePosition,
                    onRenameSavedPlace = onRequestRenameSavedPlace,
                    onDeleteSavedPlace = onRequestDeleteSavedPlace,
                    onDismiss = controller::dismissMapTapMenu,
                )
            }

            if (isBottomBarMinimized) {
                MinimizedControlsPill(
                    state = state,
                    onExpand = {
                        if (state.activeRoute != null) {
                            controller.centerEntireRoute()
                        }
                        onToggleMinimizeBottomBar()
                    },
                    modifier = Modifier.align(Alignment.End),
                )
            } else {
                if (state.activeRoute != null) {
                    DemoDriveBar(
                        state = state,
                        onStartNavigation = controller::startLiveNavigation,
                        onStopNavigation = controller::stopLiveNavigation,
                        onTogglePlay = controller::toggleDemoDrive,
                        onCycleMultiplier = controller::cycleDemoSpeedMultiplier,
                        onSelectAlternative = controller::selectAlternativeRoute,
                        onToggleTunnel = controller::toggleTunnelDropout,
                        onToggleOffRoute = controller::toggleOffRouteDrift,
                        onSimulateTraffic = controller::simulateTrafficAhead,
                        onBlockRoad = controller::blockRoadAhead,
                        onMaximizeRoute = { controller.togglePanel(NavPanel.ROUTE) },
                        onMinimizeBar = onToggleMinimizeBottomBar,
                        onCenterRoute = controller::centerEntireRoute,
                        onClearRoute = onRequestClearRoute,
                    )
                } else if (state.activePanel == NavPanel.NONE) {
                    TapHintPill(
                        isRouting = state.isRouting,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }

                MinimalIconBar(
                    activePanel = state.activePanel,
                    vehicleType = state.vehicleProfile.type,
                    onSelect = controller::togglePanel,
                    onMinimize = onToggleMinimizeBottomBar,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LandscapeHudOverlay(
    state: NavigationUiState,
    controller: NavigationController,
    isBottomBarMinimized: Boolean,
    onToggleMinimizeBottomBar: () -> Unit,
    onRequestClearRoute: () -> Unit,
    onRequestRouteToPendingTap: () -> Unit,
    onRequestSavePosition: () -> Unit,
    onRequestRenameSavedPlace: (SavedPlace) -> Unit,
    onRequestDeleteSavedPlace: (SavedPlace) -> Unit,
) {
    // HUD Proposal B — 2 clean columns (Option A: inline menu flush with Turn Banner & Speed card):
    // Main highway canvas | Full-height Route Bar.
    var isLandscapeMenuExpanded by rememberSaveable(state.isActivelyNavigating) {
        mutableStateOf(!state.isActivelyNavigating)
    }
    var isToolsExpanded by rememberSaveable(state.isActivelyNavigating) {
        mutableStateOf(!state.isActivelyNavigating)
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .displayCutoutPadding()
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Column 1: Wide open highway canvas (Turn Banner, inline menu pill, and Speed/Limit sit flush left)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Band: Emerald Turn Card (left) + Big ETA Ribbon & Collapsible 7-Icon Tools Drawer (right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val activeInstruction = state.activeInstruction
                    if (activeInstruction != null && state.activeRoute != null) {
                        TurnGuidanceBanner(
                            instruction = activeInstruction,
                        )
                    }
                    val proposal = state.detourProposal
                    if (proposal != null) {
                        DetourProposalCard(
                            proposal = proposal,
                            onAccept = controller::acceptDetourProposal,
                            onDismiss = controller::dismissDetourProposal,
                        )
                    }
                    if (state.activeRoute != null && state.routingEngineSource == com.veyo.nav.domain.model.RoutingEngineSource.OFFLINE_VALHALLA) {
                        OfflineRoutingWarningPill(
                            onRetryOnline = controller::retryCurrentRouteOnline,
                        )
                    }
                    state.offlineRoutingMissingPackHint?.let { hint ->
                        OfflineNoPackCard(
                            regionHint = hint,
                            onDownloadPack = controller::openOfflineRoutingPacks,
                            onRetryOnline = controller::retryCurrentRouteOnline,
                            onDismiss = controller::dismissOfflineRoutingMissingBanner,
                        )
                    }
                    StatusBannerPill(state.statusBanner, controller::dismissBanner)
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (state.activeRoute != null) {
                        TopRightEtaRibbon(
                            state = state,
                            onOpenOverview = { controller.togglePanel(NavPanel.ROUTE) },
                        )
                    }

                    CollapsibleToolsBar(
                        state = state,
                        controller = controller,
                        expanded = isToolsExpanded,
                        onToggle = { isToolsExpanded = !isToolsExpanded },
                        wrapInFlowRow = false,
                    )
                }
            }

            // Middle-Left (same flush column as Turn Banner & Speed card): Inline collapsible 3-icon menu
            LandscapeInlineMenuPill(
                activePanel = state.activePanel,
                vehicleType = state.vehicleProfile.type,
                expanded = isLandscapeMenuExpanded,
                onSelect = controller::togglePanel,
                onToggleExpanded = { isLandscapeMenuExpanded = !isLandscapeMenuExpanded },
                modifier = Modifier.align(Alignment.Start),
            )

            // Bottom Band: Interactive cards + Bottom-left Speed/Limit (+ No GPS) + Center Alts/Hint + Bottom-right thumb Stop/X
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val selectedIncident = state.selectedMapIncident
                val selectedCorridor = state.selectedCorridorItem
                val tapped = state.pendingMapTap
                if (selectedIncident != null) {
                    TrafficIncidentDetailCard(
                        incident = selectedIncident,
                        hasActiveRoute = state.activeRoute != null,
                        onAvoid = controller::avoidSelectedMapIncident,
                        onDismiss = controller::dismissSelectedMapIncident,
                    )
                } else if (selectedCorridor != null) {
                    CorridorEventDetailCard(
                        item = selectedCorridor,
                        distanceAheadMeters = (selectedCorridor.routeDistanceMeters - state.demoProgressMeters).coerceAtLeast(0.0),
                        openedFromOverview = state.selectedCorridorOpenedFromOverview,
                        onAvoidSection = controller::avoidSelectedCorridorItem,
                        onBackToOverview = controller::returnToRouteOverview,
                        onAddStop = controller::addSelectedCorridorItemAsStop,
                        onDismiss = controller::dismissSelectedCorridorItem,
                    )
                } else if (tapped != null) {
                    MapTapActionMenu(
                        hasActiveRoute = state.activeRoute != null,
                        tappedPoint = tapped,
                        tappedLabel = state.pendingMapTapLabel,
                        tappedPoi = state.pendingMapTapPoi,
                        tappedSavedPlace = state.pendingMapTapSavedPlace,
                        distanceFromVehicleMeters = RouteGeometry.distanceMeters(state.vehiclePosition, tapped),
                        onRouteHere = onRequestRouteToPendingTap,
                        onSetAsStart = controller::setPendingTapAsStart,
                        onAddStop = controller::addPendingTapAsWaypoint,
                        onExtendDestination = controller::extendRouteToPendingTap,
                        onSavePosition = onRequestSavePosition,
                        onRenameSavedPlace = onRequestRenameSavedPlace,
                        onDeleteSavedPlace = onRequestDeleteSavedPlace,
                        onDismiss = controller::dismissMapTapMenu,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    // Bottom-Left: Re-center + optional No GPS pill + large Speed & Limit dials
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        if (!state.isCameraFollowing) {
                            RecenterPill(onClick = controller::requestCenterOnVehicle)
                        }
                        if (state.positionSource != PositionSource.GNSS) {
                            NoGpsPill(positionSource = state.positionSource)
                        }
                        SpeedHudCluster(
                            currentSpeedKmh = state.currentSpeedKmh,
                            speedLimitKmh = state.currentSpeedLimitKmh,
                        )
                    }

                    // Bottom-Center: Alternatives during planning, Demo sims, or Tap Hint
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        if (state.activeRoute != null &&
                            !state.isActivelyNavigating &&
                            state.alternativeRoutes.isNotEmpty() &&
                            state.activePanel == NavPanel.NONE
                        ) {
                            RouteAlternativesRow(
                                selectedRoute = state.activeRoute,
                                routeSlots = state.plannedRouteSlots.ifEmpty { listOf(state.activeRoute) + state.alternativeRoutes },
                                onSelectRoute = controller::selectAlternativeRoute,
                            )
                        } else if (state.isDemoDriving) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LandscapeDemoPill(
                                    label = "Traffic",
                                    selected = state.activeTrafficIncidents.isNotEmpty(),
                                    activeColor = Color(0xFFDC2626),
                                    onClick = controller::simulateTrafficAhead,
                                )
                                LandscapeDemoPill(
                                    label = "Block",
                                    selected = false,
                                    onClick = controller::blockRoadAhead,
                                )
                                LandscapeDemoPill(
                                    label = if (state.isTunnelDropoutSimulated) "DR ON" else "Tunnel",
                                    selected = state.isTunnelDropoutSimulated,
                                    activeColor = Color(0xFFD97706),
                                    onClick = controller::toggleTunnelDropout,
                                )
                                LandscapeDemoPill(
                                    label = if (state.isOffRouteDriftSimulated) "Drifting" else "Off-Route",
                                    selected = state.isOffRouteDriftSimulated,
                                    activeColor = Color(0xFFD97706),
                                    onClick = controller::toggleOffRouteDrift,
                                )
                            }
                        } else if (!isBottomBarMinimized && state.activeRoute == null && state.pendingMapTap == null) {
                            TapHintPill(isRouting = state.isRouting)
                        }
                    }

                    // Bottom-Right (thumb reach next to Route Bar): Stop / Start / Demo / Clear
                    if (state.activeRoute != null) {
                        BottomRightThumbActionCluster(
                            state = state,
                            onStartNavigation = controller::startLiveNavigation,
                            onStopNavigation = controller::stopLiveNavigation,
                            onToggleDemo = controller::toggleDemoDrive,
                            onCycleMultiplier = controller::cycleDemoSpeedMultiplier,
                            onClearRoute = onRequestClearRoute,
                        )
                    }
                }
            }
        }

        // Column 3: Landscape Wide Route Bar stretched 100% top-to-bottom on the rightmost edge
        if (state.activeRoute != null) {
            CorridorRailOverlay(
                routeId = state.activeRoute.id,
                allItems = state.allCorridorItems,
                enabledTypes = state.effectiveEnabledCorridorTypes,
                currentRouteDistanceMeters = state.demoProgressMeters,
                totalRouteLengthMeters = state.activeRoute.totalDistanceMeters,
                selectedItemId = state.selectedCorridorItem?.id,
                onItemClick = { controller.focusOnCorridorItem(it, openedFromOverview = false) },
                wideMode = true,
                modifier = Modifier.fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun NoGpsPill(positionSource: PositionSource) {
    val label = if (positionSource == PositionSource.DEAD_RECKONING) "No GPS • DR" else "No GPS"
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = VeyoHudGlassBg,
        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.65f)),
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Default.GpsOff,
                contentDescription = label,
                tint = Color(0xFFFBBF24),
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFDE68A),
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollapsibleToolsBar(
    state: NavigationUiState,
    controller: NavigationController,
    expanded: Boolean,
    onToggle: () -> Unit,
    wrapInFlowRow: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = VeyoHudGlassBg,
        border = BorderStroke(1.2.dp, VeyoHudGlassBorder),
        shadowElevation = 10.dp,
        modifier = modifier,
    ) {
        if (expanded) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(start = 7.dp, end = 5.dp, top = 6.dp, bottom = 6.dp),
            ) {
                if (wrapInFlowRow) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        QuickMapActionButtons(state, controller)
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        QuickMapActionButtons(state, controller)
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = VeyoHudGlassOrb,
                    border = BorderStroke(1.dp, VeyoHudGlassBorder),
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggle),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Hide tools",
                            tint = Color(0xFFE2E8F0),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggle),
            ) {
                Icon(
                    imageVector = Icons.Default.ChevronLeft,
                    contentDescription = "Show tools",
                    tint = Color(0xFFE2E8F0),
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

private fun shortEtaTargetLabel(rawLabel: String?, fallback: String): String {
    val clean = rawLabel?.substringBefore(",")?.trim().orEmpty()
    if (clean.isBlank()) return fallback
    return if (clean.length > 10) clean.take(9) + "…" else clean
}

private fun formatEtaClock(remainingSeconds: Long): String {
    val cal = java.util.Calendar.getInstance().apply {
        add(java.util.Calendar.SECOND, remainingSeconds.toInt())
    }
    return String.format(
        Locale.US,
        "%02d:%02d",
        cal.get(java.util.Calendar.HOUR_OF_DAY),
        cal.get(java.util.Calendar.MINUTE),
    )
}

@Composable
private fun TopRightEtaRibbon(
    state: NavigationUiState,
    onOpenOverview: () -> Unit,
) {
    val activeRoute = state.activeRoute ?: return
    val wpRouteDist = state.nextWaypointRouteDistanceMeters
    val hasWaypoint = state.intermediateWaypoints.isNotEmpty() &&
        wpRouteDist != null &&
        wpRouteDist > state.demoProgressMeters
    var showWaypointEta by rememberSaveable(activeRoute.id) { mutableStateOf(true) }
    val effectiveShowWaypoint = hasWaypoint && showWaypointEta

    val destDistM = state.remainingDistanceMeters.coerceAtLeast(0.0)
    val destDurationSec = if (activeRoute.totalDistanceMeters > 1.0) {
        val ratio = (destDistM / activeRoute.totalDistanceMeters).coerceIn(0.0, 1.0)
        (activeRoute.estimatedDurationSeconds * ratio).toLong().coerceAtLeast(60L)
    } else {
        activeRoute.estimatedDurationSeconds
    }
    val wpDistM = if (hasWaypoint) (wpRouteDist!! - state.demoProgressMeters).coerceAtLeast(0.0) else 0.0
    val wpDurationSec = if (hasWaypoint && activeRoute.totalDistanceMeters > 1.0) {
        val ratio = (wpDistM / activeRoute.totalDistanceMeters).coerceIn(0.0, 1.0)
        (activeRoute.estimatedDurationSeconds * ratio).toLong().coerceAtLeast(60L)
    } else {
        60L
    }

    val primaryDistM = if (effectiveShowWaypoint) wpDistM else destDistM
    val primaryDurationSec = if (effectiveShowWaypoint) wpDurationSec else destDurationSec
    val primaryEtaText = remember(primaryDurationSec) { formatEtaClock(primaryDurationSec) }
    val wpBadgeText = shortEtaTargetLabel(state.intermediateWaypointLabels.firstOrNull(), "STOP 1")
    val destBadgeText = shortEtaTargetLabel(state.destinationLabel, "DEST")
    val primaryBadgeText = if (effectiveShowWaypoint) wpBadgeText else destBadgeText
    val primaryBadgeColor = if (effectiveShowWaypoint) Color(0xFFF59E0B) else Color(0xFF0EA5E9)

    val secondaryLine = if (hasWaypoint) {
        if (effectiveShowWaypoint) {
            "$destBadgeText ${formatEtaClock(destDurationSec)} • ${formatDistance(destDistM)}"
        } else {
            "$wpBadgeText ${formatEtaClock(wpDurationSec)} • ${formatDistance(wpDistM)}"
        }
    } else {
        null
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = VeyoHudGlassBg,
        border = BorderStroke(
            1.2.dp,
            if (effectiveShowWaypoint) Color(0xFFF59E0B).copy(alpha = 0.65f) else VeyoHudGlassBorder,
        ),
        shadowElevation = 10.dp,
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable {
                if (hasWaypoint) {
                    showWaypointEta = !showWaypointEta
                } else {
                    onOpenOverview()
                }
            },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = primaryBadgeColor.copy(alpha = 0.24f),
                    border = BorderStroke(1.dp, primaryBadgeColor.copy(alpha = 0.85f)),
                ) {
                    Text(
                        text = primaryBadgeText.uppercase(Locale.US),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryBadgeColor,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = primaryEtaText,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                )
                Text(
                    text = formatDuration(primaryDurationSec),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (effectiveShowWaypoint) Color(0xFFFBBF24) else Color(0xFF34D399),
                    maxLines = 1,
                )
                Text(
                    text = formatDistance(primaryDistM),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                )
            }
            if (secondaryLine != null) {
                Text(
                    text = "⇄ $secondaryLine",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFCBD5E1),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun BottomRightThumbActionCluster(
    state: NavigationUiState,
    onStartNavigation: () -> Unit,
    onStopNavigation: () -> Unit,
    onToggleDemo: () -> Unit,
    onCycleMultiplier: () -> Unit,
    onClearRoute: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = VeyoHudGlassBg,
        border = BorderStroke(1.2.dp, VeyoHudGlassBorder),
        shadowElevation = 10.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.isActivelyNavigating) {
                if (state.isDemoDriving) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = VeyoHudGlassOrb,
                        border = BorderStroke(1.dp, VeyoHudGlassBorder),
                        modifier = Modifier
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onCycleMultiplier),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp),
                        ) {
                            Text(
                                text = "${state.demoSpeedMultiplier.toInt()}×",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = 74.dp, height = 46.dp)
                        .clip(RoundedCornerShape(23.dp))
                        .background(Color(0xFFB91C1C).copy(alpha = 0.85f))
                        .border(
                            BorderStroke(1.5.dp, Color(0xFFF87171)),
                            RoundedCornerShape(23.dp),
                        )
                        .clickable {
                            if (state.isDemoDriving) onToggleDemo() else onStopNavigation()
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .background(Color.White, RoundedCornerShape(4.dp)),
                    )
                }
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .height(46.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF10B981), Color(0xFF059669)),
                            ),
                        )
                        .border(
                            BorderStroke(1.dp, Color(0xFF6EE7B7).copy(alpha = 0.45f)),
                            RoundedCornerShape(22.dp),
                        )
                        .clickable(onClick = onStartNavigation)
                        .padding(horizontal = 14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Navigation,
                            contentDescription = "Start",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Start",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .height(46.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF0EA5E9), Color(0xFF0284C7)),
                            ),
                        )
                        .border(
                            BorderStroke(1.dp, Color(0xFF7DD3FC).copy(alpha = 0.45f)),
                            RoundedCornerShape(22.dp),
                        )
                        .clickable(onClick = onToggleDemo)
                        .padding(horizontal = 12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Demo",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Demo",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(13.dp),
                color = VeyoHudGlassOrb,
                border = BorderStroke(1.dp, Color(0xFF334155)),
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .clickable(onClick = onClearRoute),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear route",
                        tint = Color(0xFFE2E8F0),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineReadyBadge(
    mapReady: Boolean,
    routingReady: Boolean,
) {
    if (!mapReady && !routingReady) return
    val label = when {
        mapReady && routingReady -> "Offline Ready (Map + Routing)"
        mapReady -> "Offline Map Ready"
        else -> "Offline Routing Ready"
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Default.OfflinePin,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun OfflineRoutingWarningPill(
    onRetryOnline: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF92400E).copy(alpha = 0.95f),
        contentColor = Color.White,
        border = BorderStroke(1.dp, Color(0xFFF59E0B)),
        shadowElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Default.CloudOff,
                contentDescription = "Offline routing",
                tint = Color(0xFFFDE68A),
                modifier = Modifier.size(16.dp),
            )
            Column(modifier = Modifier.widthIn(max = 200.dp)) {
                Text(
                    text = "Offline routing • No live traffic",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    text = "Enable mobile data/Wi-Fi if unintended",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFDE68A),
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFF59E0B),
                contentColor = Color(0xFF1C1917),
                modifier = Modifier.clickable(onClick = onRetryOnline),
            ) {
                Text(
                    text = "Retry Online",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun OfflineNoPackCard(
    regionHint: String,
    onDownloadPack: () -> Unit,
    onRetryOnline: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF7F1D1D).copy(alpha = 0.96f),
        contentColor = Color.White,
        border = BorderStroke(1.dp, Color(0xFFF59E0B)),
        shadowElevation = 4.dp,
        modifier = Modifier.widthIn(max = 310.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = Color(0xFFFDE68A),
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Offline — No routing pack",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss",
                    tint = Color(0xFFFECACA),
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onDismiss),
                )
            }
            Text(
                text = "Turn on internet, or download the offline routing pack ($regionHint).",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFFECACA),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onDownloadPack,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFF59E0B),
                        contentColor = Color(0xFF1C1917),
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text("Download Pack", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onRetryOnline,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text("Retry Online", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StatusBannerPill(banner: String?, onDismiss: () -> Unit) {
    if (banner == null) return
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = VeyoHudGlassBg,
        contentColor = Color.White,
        border = BorderStroke(1.dp, VeyoHudGlassBorder),
        shadowElevation = 6.dp,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onDismiss),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
        ) {
            Text(
                text = banner,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 2,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Dismiss message",
                tint = Color(0xFF94A3B8),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun QuickMapActionButtons(
    state: NavigationUiState,
    controller: NavigationController,
) {
    val keyShape = RoundedCornerShape(14.dp)
    val orbBorder = Color(0xFF64748B).copy(alpha = 0.45f)
    val orbTint = Color(0xFFE2E8F0)

    Surface(
        shape = keyShape,
        color = VeyoHudGlassOrb,
        contentColor = orbTint,
        border = BorderStroke(
            if (state.activePanel == NavPanel.SEARCH) 1.5.dp else 1.1.dp,
            if (state.activePanel == NavPanel.SEARCH) VeyoHudCyanGlow else orbBorder,
        ),
    ) {
        IconButton(
            onClick = { controller.togglePanel(NavPanel.SEARCH) },
            modifier = Modifier.size(46.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = "Search POIs",
                modifier = Modifier.size(25.dp),
                tint = if (state.activePanel == NavPanel.SEARCH) VeyoHudCyanGlow else orbTint,
            )
        }
    }
    val hasSavedOrActive = state.savedPlaces.isNotEmpty() || state.activePanel == NavPanel.SAVED_PLACES
    Surface(
        shape = keyShape,
        color = if (hasSavedOrActive) Color(0xFFF59E0B).copy(alpha = 0.16f) else VeyoHudGlassOrb,
        contentColor = orbTint,
        border = BorderStroke(
            if (hasSavedOrActive) 1.5.dp else 1.1.dp,
            if (hasSavedOrActive) VeyoHudAmberGlow else orbBorder,
        ),
    ) {
        IconButton(
            onClick = { controller.togglePanel(NavPanel.SAVED_PLACES) },
            modifier = Modifier.size(46.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.StarBorder,
                contentDescription = "Saved Places",
                modifier = Modifier.size(26.dp),
                tint = if (hasSavedOrActive) VeyoHudAmberGlow else orbTint,
            )
        }
    }
    Surface(
        shape = keyShape,
        color = VeyoHudGlassOrb,
        contentColor = orbTint,
        border = BorderStroke(1.1.dp, orbBorder),
    ) {
        IconButton(
            onClick = controller::toggleDayNightQuick,
            modifier = Modifier.size(46.dp),
        ) {
            Icon(
                imageVector = if (state.activeStyle.effectiveTheme == MapThemeMode.NIGHT) {
                    Icons.Outlined.LightMode
                } else {
                    Icons.Outlined.DarkMode
                },
                contentDescription = "Toggle Day/Night",
                modifier = Modifier.size(25.dp),
                tint = orbTint,
            )
        }
    }
    Surface(
        shape = keyShape,
        color = VeyoHudGlassOrb,
        contentColor = orbTint,
        border = BorderStroke(1.1.dp, orbBorder),
    ) {
        IconButton(
            onClick = controller::cycleVoiceGuidanceMode,
            modifier = Modifier.size(46.dp),
        ) {
            VoiceModeIcon(
                mode = state.voiceGuidanceMode,
                tint = orbTint,
            )
        }
    }
    if (state.cameraMode == CameraMode.THREE_D) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = 52.dp, height = 46.dp)
                .clip(keyShape)
                .background(Color(0xFF0EA5E9).copy(alpha = 0.22f))
                .border(BorderStroke(1.6.dp, VeyoHudCyanGlow), keyShape)
                .clickable(onClick = controller::toggleCameraMode),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(horizontal = 6.dp, vertical = 7.dp)
                    .fillMaxSize()
                    .border(BorderStroke(1.dp, Color(0xFF7DD3FC)), RoundedCornerShape(7.dp)),
            ) {
                Text(
                    text = "3D",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE0F2FE),
                )
            }
        }
    } else {
        Surface(
            shape = keyShape,
            color = VeyoHudGlassOrb,
            contentColor = orbTint,
            border = BorderStroke(1.1.dp, orbBorder),
        ) {
            IconButton(
                onClick = controller::toggleCameraMode,
                modifier = Modifier.size(46.dp),
            ) {
                Text(
                    text = "2D",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = orbTint,
                )
            }
        }
    }
}

@Composable
private fun RecenterPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = VeyoHudGlassBg,
        contentColor = Color(0xFFE0F2FE),
        border = BorderStroke(1.2.dp, VeyoHudCyanGlow.copy(alpha = 0.65f)),
        shadowElevation = 8.dp,
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Default.MyLocation,
                contentDescription = "Re-center",
                tint = VeyoHudCyanGlow,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Re-center",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFE0F2FE),
            )
        }
    }
}

@Composable
private fun TapHintPill(
    isRouting: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = VeyoHudGlassBg,
        contentColor = Color(0xFFE2E8F0),
        border = BorderStroke(1.2.dp, VeyoHudGlassBorder),
        shadowElevation = 8.dp,
        modifier = modifier,
    ) {
        Text(
            text = if (isRouting) {
                "Calculating road route..."
            } else {
                "Tap map or Search (🔍) to route"
            },
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFFE2E8F0),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun SpeedHudCluster(
    currentSpeedKmh: Int,
    speedLimitKmh: Int?,
) {
    val overspeedKmh = if (speedLimitKmh != null) currentSpeedKmh - speedLimitKmh else 0
    val (cardBg, cardBorder, borderWidth, numberColor, unitColor) = when {
        overspeedKmh >= 5 -> listOf(
            Color(0xFF7F1D1D).copy(alpha = 0.92f),
            Color(0xFFF87171),
            2.dp,
            Color.White,
            Color(0xFFFECACA),
        )
        overspeedKmh in 1..4 -> listOf(
            Color(0xFF451A03).copy(alpha = 0.90f),
            Color(0xFFFACC15),
            1.8.dp,
            Color(0xFFFEF08A),
            Color(0xFFFDE68A),
        )
        else -> listOf(
            VeyoHudGlassBg,
            VeyoHudGlassBorder,
            1.2.dp,
            Color.White,
            Color(0xFF94A3B8),
        )
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cardBg as Color,
        border = BorderStroke(borderWidth as androidx.compose.ui.unit.Dp, cardBorder as Color),
        shadowElevation = 10.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(min = 56.dp),
            ) {
                Text(
                    text = currentSpeedKmh.toString(),
                    fontSize = 42.sp,
                    lineHeight = 44.sp,
                    fontWeight = FontWeight.Black,
                    color = numberColor as Color,
                    maxLines = 1,
                )
                Text(
                    text = "km/h",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = unitColor as Color,
                    maxLines = 1,
                )
            }

            if (speedLimitKmh != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(70.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(BorderStroke(6.dp, Color(0xFFEF4444)), CircleShape),
                ) {
                    Text(
                        text = speedLimitKmh.toString(),
                        fontSize = if (speedLimitKmh >= 100) 30.sp else 36.sp,
                        letterSpacing = (-1).sp,
                        fontWeight = FontWeight.Black,
                        color = Color.Black,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DemoDriveBar(
    state: NavigationUiState,
    onStartNavigation: () -> Unit,
    onStopNavigation: () -> Unit,
    onTogglePlay: () -> Unit,
    onCycleMultiplier: () -> Unit,
    onSelectAlternative: (Route) -> Unit,
    onToggleTunnel: () -> Unit,
    onToggleOffRoute: () -> Unit,
    onSimulateTraffic: () -> Unit,
    onBlockRoad: () -> Unit,
    onMaximizeRoute: () -> Unit,
    onMinimizeBar: () -> Unit,
    onCenterRoute: () -> Unit,
    onClearRoute: () -> Unit,
    compactLandscape: Boolean = false,
) {
    val activeRoute = state.activeRoute ?: return
    val remainingDurationSec = if (activeRoute.totalDistanceMeters > 1.0) {
        val ratio = (state.remainingDistanceMeters / activeRoute.totalDistanceMeters).coerceIn(0.0, 1.0)
        (activeRoute.estimatedDurationSeconds * ratio).toLong().coerceAtLeast(1L)
    } else {
        activeRoute.estimatedDurationSeconds
    }
    val latestOnMaximize by rememberUpdatedState(onMaximizeRoute)
    val latestOnMinimize by rememberUpdatedState(onMinimizeBar)
    val barScope = rememberCoroutineScope()
    val dragOffsetY = remember { Animatable(0f) }
    var barHeightPx by remember { mutableFloatStateOf(160f) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = VeyoHudGlassBg,
        contentColor = Color.White,
        border = BorderStroke(1.2.dp, VeyoHudGlassBorder),
        shadowElevation = 10.dp,
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { barHeightPx = it.height.toFloat().coerceAtLeast(80f) }
            .graphicsLayer { translationY = dragOffsetY.value }
            .pointerInput(Unit) {
                val velocityTracker = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = {
                        velocityTracker.resetTracking()
                        barScope.launch(start = CoroutineStart.UNDISPATCHED) { dragOffsetY.stop() }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        velocityTracker.addPointerInputChange(change)
                        barScope.launch(start = CoroutineStart.UNDISPATCHED) {
                            val next = (dragOffsetY.value + dragAmount).coerceIn(-140f, barHeightPx + 40f)
                            dragOffsetY.snapTo(next)
                        }
                    },
                    onDragCancel = {
                        barScope.launch {
                            dragOffsetY.animateTo(
                                0f,
                                spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
                            )
                        }
                    },
                    onDragEnd = {
                        val velY = velocityTracker.calculateVelocity().y
                        val cur = dragOffsetY.value
                        when {
                            cur < -48f || (velY < -650f && cur < -16f) -> {
                                barScope.launch {
                                    dragOffsetY.animateTo(-barHeightPx * 0.5f, tween(120))
                                    latestOnMaximize()
                                    dragOffsetY.snapTo(0f)
                                }
                            }
                            cur > 48f || (velY > 650f && cur > 16f) -> {
                                barScope.launch {
                                    dragOffsetY.animateTo(barHeightPx, tween(150))
                                    latestOnMinimize()
                                    dragOffsetY.snapTo(0f)
                                }
                            }
                            else -> {
                                barScope.launch {
                                    dragOffsetY.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                            }
                        }
                    },
                )
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 5.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            // Swipe-up / tap drag handle to maximize full Route Overview (swipe down to minimize)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onMaximizeRoute)
                    .padding(vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)),
                )
            }
            if (compactLandscape) {
                // Clean 2-row Landscape layout: zero vertical text wrapping, zero wasted black space!
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onCenterRoute)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = formatDuration(remainingDurationSec),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (state.isLiveDrivingActive) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                        Text(
                            text = "• ${formatDistance(state.remainingDistanceMeters)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    IconButton(
                        onClick = onClearRoute,
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Clear route",
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (state.isLiveDrivingActive) {
                        Button(
                            onClick = onStopNavigation,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFDC2626),
                                contentColor = Color.White,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = "Stop Navigation", modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Stop Navigation", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    } else if (state.isDemoDriving) {
                        Button(
                            onClick = onTogglePlay,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.Pause, contentDescription = "Pause Demo", modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pause", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onCycleMultiplier,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text("${state.demoSpeedMultiplier.toInt()}×", maxLines = 1)
                        }
                    } else {
                        Button(
                            onClick = onStartNavigation,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF059669),
                                contentColor = Color.White,
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1.1f),
                        ) {
                            Icon(Icons.Default.Navigation, contentDescription = "Start Navigation", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Start", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onTogglePlay,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Demo Drive", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("Demo", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onCycleMultiplier,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            Text("${state.demoSpeedMultiplier.toInt()}×", maxLines = 1)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (state.isLiveDrivingActive) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFFDC2626),
                                shadowElevation = 3.dp,
                                modifier = Modifier
                                    .size(width = 48.dp, height = 44.dp)
                                    .clickable(onClick = onStopNavigation),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .background(Color.White, RoundedCornerShape(3.dp)),
                                    )
                                }
                            }
                        } else if (state.isDemoDriving) {
                            Button(
                                onClick = onTogglePlay,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Pause,
                                    contentDescription = "Pause Demo",
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Pause")
                            }
                            OutlinedButton(
                                onClick = onCycleMultiplier,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text("${state.demoSpeedMultiplier.toInt()}×")
                            }
                        } else {
                            // Planning / Preview mode: explicit Start (Google Maps style) + Demo option
                            Button(
                                onClick = onStartNavigation,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF059669),
                                    contentColor = Color.White,
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Navigation,
                                    contentDescription = "Start Navigation",
                                    modifier = Modifier.size(17.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Start", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onTogglePlay,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Demo Drive",
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(2.dp))
                                Text("Demo")
                            }
                            OutlinedButton(
                                onClick = onCycleMultiplier,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                Text("${state.demoSpeedMultiplier.toInt()}×")
                            }
                        }
                    }

                    val wpRouteDistPortrait = state.nextWaypointRouteDistanceMeters
                    val hasWaypointPortrait = state.intermediateWaypoints.isNotEmpty() &&
                        wpRouteDistPortrait != null &&
                        wpRouteDistPortrait > state.demoProgressMeters
                    var showWaypointEtaPortrait by rememberSaveable(activeRoute.id) { mutableStateOf(true) }
                    val showWpPortrait = hasWaypointPortrait && showWaypointEtaPortrait
                    val shownDistM = if (showWpPortrait) {
                        (wpRouteDistPortrait!! - state.demoProgressMeters).coerceAtLeast(0.0)
                    } else {
                        state.remainingDistanceMeters
                    }
                    val shownDurSec = if (showWpPortrait && activeRoute.totalDistanceMeters > 1.0) {
                        val ratio = (shownDistM / activeRoute.totalDistanceMeters).coerceIn(0.0, 1.0)
                        (activeRoute.estimatedDurationSeconds * ratio).toLong().coerceAtLeast(60L)
                    } else {
                        remainingDurationSec
                    }
                    val portraitBadgeText = if (showWpPortrait) {
                        shortEtaTargetLabel(state.intermediateWaypointLabels.firstOrNull(), "STOP 1")
                    } else {
                        shortEtaTargetLabel(state.destinationLabel, "DEST")
                    }
                    val portraitBadgeColor = if (showWpPortrait) Color(0xFFF59E0B) else Color(0xFF0EA5E9)

                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (hasWaypointPortrait) {
                                    showWaypointEtaPortrait = !showWaypointEtaPortrait
                                } else {
                                    onCenterRoute()
                                }
                            }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = portraitBadgeColor.copy(alpha = 0.22f),
                                border = BorderStroke(0.8.dp, portraitBadgeColor.copy(alpha = 0.8f)),
                            ) {
                                Text(
                                    text = portraitBadgeText.uppercase(Locale.US),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = portraitBadgeColor,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                            Text(
                                text = formatDuration(shownDurSec),
                                fontSize = 20.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = when {
                                    showWpPortrait -> Color(0xFFFBBF24)
                                    state.isLiveDrivingActive -> Color(0xFF10B981)
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = if (hasWaypointPortrait) {
                                "⇄ ${formatEtaClock(shownDurSec)} • ${formatDistance(shownDistM)}"
                            } else {
                                formatDistance(shownDistM)
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }

                    IconButton(
                        onClick = onClearRoute,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Clear route",
                            tint = Color(0xFFEF4444),
                        )
                    }
                }
            }

            // Quick color-coded alternative route selector right on the map during preview mode
            if (!state.isActivelyNavigating &&
                state.alternativeRoutes.isNotEmpty() &&
                state.activePanel == NavPanel.NONE
            ) {
                RouteAlternativesRow(
                    selectedRoute = activeRoute,
                    routeSlots = state.plannedRouteSlots.ifEmpty { listOf(activeRoute) + state.alternativeRoutes },
                    onSelectRoute = onSelectAlternative,
                )
            }

            if (state.isDemoDriving) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    VeyoChoicePill(
                        label = "Sim Traffic",
                        selected = state.activeTrafficIncidents.isNotEmpty(),
                        activeColor = Color(0xFFDC2626),
                        onClick = onSimulateTraffic,
                        compact = true,
                    )
                    VeyoChoicePill(
                        label = "Block 500m",
                        selected = false,
                        onClick = onBlockRoad,
                        compact = true,
                    )
                    VeyoChoicePill(
                        label = if (state.isTunnelDropoutSimulated) "Tunnel DR ON" else "Sim Tunnel",
                        selected = state.isTunnelDropoutSimulated,
                        activeColor = Color(0xFFD97706),
                        onClick = onToggleTunnel,
                        compact = true,
                    )
                    VeyoChoicePill(
                        label = if (state.isOffRouteDriftSimulated) "Drifting 90m..." else "Sim Off-Route",
                        selected = state.isOffRouteDriftSimulated,
                        activeColor = Color(0xFFD97706),
                        onClick = onToggleOffRoute,
                        compact = true,
                    )
                }
            }
        }
    }
}

/**
 * Google-Maps-style 3-state speaker icon:
 * - FULL: speaker with 3 sound waves
 * - ALERTS_ONLY: speaker with crisp `!` overlay
 * - MUTED: speaker crossed out
 */
@Composable
private fun VoiceModeIcon(
    mode: VoiceGuidanceMode,
    tint: Color,
) {
    when (mode) {
        VoiceGuidanceMode.FULL -> Icon(
            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = "Voice: Full",
            tint = tint,
        )
        VoiceGuidanceMode.ALERTS_ONLY -> Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.VolumeMute,
                contentDescription = "Voice: Alerts only",
                tint = tint,
                modifier = Modifier.offset(x = (-3).dp),
            )
            Text(
                text = "!",
                color = Color(0xFFF59E0B),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
                modifier = Modifier.offset(x = 7.dp),
            )
        }
        VoiceGuidanceMode.MUTED -> Icon(
            imageVector = Icons.AutoMirrored.Filled.VolumeOff,
            contentDescription = "Voice: Muted",
            tint = tint.copy(alpha = 0.7f),
        )
    }
}

@Composable
private fun DetourProposalCard(
    proposal: DetourProposal,
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF7F1D1D).copy(alpha = 0.96f),
        contentColor = Color.White,
        border = BorderStroke(1.dp, Color(0xFFFCA5A5).copy(alpha = 0.65f)),
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "${proposal.incident.description} • Detour saves ~${(proposal.timeSavedSeconds / 60L).coerceAtLeast(1L)} min",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            LinearProgressIndicator(
                progress = { (proposal.remainingCountdownSeconds / 5f).coerceIn(0f, 1f) },
                color = Color(0xFF34D399),
                trackColor = Color.White.copy(alpha = 0.25f),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onAccept,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Take Detour (${proposal.remainingCountdownSeconds}s)")
                }
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Keep Current", color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun TurnGuidanceBanner(
    instruction: TurnInstruction,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(VeyoHudEmeraldTop, VeyoHudEmeraldBottom),
                ),
            )
            .border(BorderStroke(1.2.dp, VeyoHudEmeraldBorder), RoundedCornerShape(22.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                imageVector = maneuverIcon(instruction.maneuver),
                contentDescription = instruction.maneuver.name,
                tint = Color.White,
                modifier = Modifier.size(46.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = RouteBarPresentationPolicy.formatTurnDistance(instruction.distanceToManeuverMeters),
                    fontSize = 32.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                )
                Text(
                    text = instruction.displayText,
                    fontSize = 17.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFE6FFFA),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun maneuverIcon(maneuver: ManeuverType): ImageVector = when (maneuver) {
    ManeuverType.LEFT, ManeuverType.SHARP_LEFT -> Icons.Default.TurnLeft
    ManeuverType.SLIGHT_LEFT, ManeuverType.KEEP_LEFT -> Icons.Default.TurnSlightLeft
    ManeuverType.RIGHT, ManeuverType.SHARP_RIGHT -> Icons.Default.TurnRight
    ManeuverType.SLIGHT_RIGHT, ManeuverType.KEEP_RIGHT -> Icons.Default.TurnSlightRight
    ManeuverType.UTURN -> Icons.Default.UTurnLeft
    ManeuverType.ROUNDABOUT_ENTER, ManeuverType.ROUNDABOUT_EXIT -> Icons.Default.RoundaboutRight
    ManeuverType.MERGE -> Icons.AutoMirrored.Filled.MergeType
    ManeuverType.ARRIVE -> Icons.Default.Flag
    else -> Icons.Default.Straight
}

@Composable
private fun MinimizedControlsPill(
    state: NavigationUiState,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val route = state.activeRoute
    val summary = if (route != null) {
        val ratio = if (route.totalDistanceMeters > 1.0) {
            (state.remainingDistanceMeters / route.totalDistanceMeters).coerceIn(0.0, 1.0)
        } else {
            1.0
        }
        val remSec = (route.estimatedDurationSeconds * ratio).toLong().coerceAtLeast(1L)
        "${formatDuration(remSec)} • ${formatDistance(state.remainingDistanceMeters)}"
    } else {
        "Controls"
    }
    val latestOnExpand by rememberUpdatedState(onExpand)
    val pillScope = rememberCoroutineScope()
    val dragOffsetY = remember { Animatable(0f) }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        shadowElevation = 6.dp,
        modifier = modifier
            .graphicsLayer { translationY = dragOffsetY.value }
            .pointerInput(Unit) {
                val velocityTracker = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = {
                        velocityTracker.resetTracking()
                        pillScope.launch(start = CoroutineStart.UNDISPATCHED) { dragOffsetY.stop() }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        velocityTracker.addPointerInputChange(change)
                        pillScope.launch(start = CoroutineStart.UNDISPATCHED) {
                            val raw = dragOffsetY.value + dragAmount
                            val next = if (raw <= 0f) {
                                raw.coerceAtLeast(-96f)
                            } else {
                                (dragOffsetY.value + dragAmount * 0.2f).coerceAtMost(18f)
                            }
                            dragOffsetY.snapTo(next)
                        }
                    },
                    onDragCancel = {
                        pillScope.launch {
                            dragOffsetY.animateTo(
                                0f,
                                spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
                            )
                        }
                    },
                    onDragEnd = {
                        val velY = velocityTracker.calculateVelocity().y
                        val cur = dragOffsetY.value
                        if (cur < -36f || (velY < -550f && cur < -12f)) {
                            pillScope.launch {
                                dragOffsetY.animateTo(-72f, tween(110))
                                latestOnExpand()
                                dragOffsetY.snapTo(0f)
                            }
                        } else {
                            pillScope.launch {
                                dragOffsetY.animateTo(
                                    0f,
                                    spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
                                )
                            }
                        }
                    },
                )
            }
            .clickable(onClick = onExpand),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowUp,
                contentDescription = "Expand lower bar",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun MinimalIconBar(
    activePanel: NavPanel,
    vehicleType: VehicleType,
    onSelect: (NavPanel) -> Unit,
    onMinimize: () -> Unit,
    compact: Boolean = false,
) {
    val isCamper = vehicleType == VehicleType.CAMPER
    val vehicleIcon = if (isCamper) Icons.Outlined.AirportShuttle else Icons.Outlined.DirectionsCar
    val vehicleLabel = if (isCamper) "Camper" else "Car"

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = VeyoHudGlassBg,
        contentColor = Color(0xFFE2E8F0),
        border = BorderStroke(1.2.dp, VeyoHudGlassBorder),
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 4.dp else 6.dp, vertical = if (compact) 4.dp else 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            IconBarItem(Icons.AutoMirrored.Filled.AltRoute, "Route", activePanel == NavPanel.ROUTE, compact) {
                onSelect(NavPanel.ROUTE)
            }
            IconBarItem(vehicleIcon, vehicleLabel, activePanel == NavPanel.VEHICLE, compact) {
                onSelect(NavPanel.VEHICLE)
            }
            IconBarItem(Icons.Outlined.Settings, "Settings", activePanel == NavPanel.SETTINGS, compact) {
                onSelect(NavPanel.SETTINGS)
            }
            IconBarItem(Icons.Default.KeyboardArrowDown, "Hide", false, compact) {
                onMinimize()
            }
        }
    }
}

@Composable
private fun LandscapeInlineMenuPill(
    activePanel: NavPanel,
    vehicleType: VehicleType,
    expanded: Boolean,
    onSelect: (NavPanel) -> Unit,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vehicleIcon = if (vehicleType == VehicleType.CAMPER) {
        Icons.Outlined.AirportShuttle
    } else {
        Icons.Outlined.DirectionsCar
    }

    if (!expanded) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = VeyoHudGlassBg,
            contentColor = Color(0xFFE2E8F0),
            border = BorderStroke(1.2.dp, VeyoHudGlassBorder),
            shadowElevation = 8.dp,
            modifier = modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onToggleExpanded),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = "Expand menu",
                    tint = Color(0xFFE2E8F0),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        return
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = VeyoHudGlassBg,
        contentColor = Color(0xFFE2E8F0),
        border = BorderStroke(1.2.dp, VeyoHudGlassBorder),
        shadowElevation = 10.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 5.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconBarItem(Icons.AutoMirrored.Filled.AltRoute, "Route", activePanel == NavPanel.ROUTE, compact = true) {
                onSelect(NavPanel.ROUTE)
            }
            IconBarItem(vehicleIcon, "Vehicle", activePanel == NavPanel.VEHICLE, compact = true) {
                onSelect(NavPanel.VEHICLE)
            }
            IconBarItem(Icons.Outlined.Settings, "Settings", activePanel == NavPanel.SETTINGS, compact = true) {
                onSelect(NavPanel.SETTINGS)
            }
            Surface(
                shape = CircleShape,
                color = VeyoHudGlassOrb,
                border = BorderStroke(1.dp, VeyoHudGlassBorder),
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleExpanded),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.ChevronLeft,
                        contentDescription = "Collapse menu",
                        tint = Color(0xFFE2E8F0),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LandscapeDemoPill(
    label: String,
    selected: Boolean,
    activeColor: Color = Color(0xFF0EA5E9),
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) activeColor.copy(alpha = 0.90f) else VeyoHudGlassBg,
        border = BorderStroke(
            if (selected) 1.4.dp else 1.1.dp,
            if (selected) Color.White.copy(alpha = 0.65f) else VeyoHudGlassBorder,
        ),
        shadowElevation = 6.dp,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else Color(0xFFE2E8F0),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun LandscapeVerticalRouteStrip(
    state: NavigationUiState,
    minimized: Boolean,
    onExpand: () -> Unit,
    onMinimize: () -> Unit,
    onOpenOverview: () -> Unit,
    onStartNavigation: () -> Unit,
    onStopNavigation: () -> Unit,
    onTogglePlay: () -> Unit,
    onCycleMultiplier: () -> Unit,
    onClearRoute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeRoute = state.activeRoute ?: return
    val totalDist = activeRoute.totalDistanceMeters.coerceAtLeast(1.0)
    val remainingDurationSec = (activeRoute.estimatedDurationSeconds * (state.remainingDistanceMeters / totalDist))
        .toLong()
        .coerceAtLeast(1L)

    // Compute ETA to next ahead intermediate waypoint (if any), else final destination
    val nextStopProjection = state.intermediateWaypoints
        .map { wp -> RouteGeometry.projectOntoRoute(activeRoute, wp) }
        .filter { it.alongTrackMeters > state.demoProgressMeters + 120.0 }
        .minByOrNull { it.alongTrackMeters }
    val etaDistanceMeters = if (nextStopProjection != null) {
        (nextStopProjection.alongTrackMeters - state.demoProgressMeters).coerceAtLeast(0.0)
    } else {
        state.remainingDistanceMeters
    }
    val etaSec = (activeRoute.estimatedDurationSeconds * (etaDistanceMeters / totalDist)).toLong().coerceAtLeast(0L)
    val etaEpochMs = System.currentTimeMillis() + etaSec * 1_000L
    val etaText = remember(etaEpochMs / 60_000L) {
        java.text.SimpleDateFormat("HH:mm", Locale.getDefault()).format(java.util.Date(etaEpochMs))
    }

    if (minimized) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.CenterEnd,
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp, topEnd = 8.dp, bottomEnd = 8.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.65f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(width = 44.dp, height = 88.dp)
                    .clickable(onClick = onExpand),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(vertical = 6.dp),
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronLeft,
                        contentDescription = "Expand ETA strip",
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = formatDuration(remainingDurationSec).replace(" ", ""),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF34D399),
                        maxLines = 1,
                    )
                    Text(
                        text = formatShortKm(state.remainingDistanceMeters).replace("km", ""),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
        return
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        shadowElevation = 6.dp,
        modifier = modifier.width(76.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 6.dp, horizontal = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IconButton(
                onClick = onMinimize,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Minimize ETA strip",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenOverview)
                    .padding(vertical = 6.dp),
            ) {
                Text(
                    text = if (nextStopProjection != null) "STOP" else "ETA",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    text = etaText,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp, horizontal = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
                Text(
                    text = formatDuration(remainingDurationSec).replace(" ", ""),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (state.isLiveDrivingActive) Color(0xFF34D399) else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = formatDistance(state.remainingDistanceMeters),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when {
                    state.isLiveDrivingActive -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFFDC2626),
                            border = BorderStroke(1.dp, Color(0xFFFCA5A5).copy(alpha = 0.6f)),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .size(56.dp)
                                .clickable(onClick = onStopNavigation),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .background(Color.White, RoundedCornerShape(3.dp)),
                                )
                            }
                        }
                    }
                    state.isDemoDriving -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF0284C7),
                            modifier = Modifier
                                .size(width = 52.dp, height = 48.dp)
                                .clickable(onClick = onTogglePlay),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Pause,
                                    contentDescription = "Pause Demo",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onCycleMultiplier,
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                            modifier = Modifier.size(width = 52.dp, height = 32.dp),
                        ) {
                            Text("${state.demoSpeedMultiplier.toInt()}×", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    else -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF059669),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .size(width = 54.dp, height = 52.dp)
                                .clickable(onClick = onStartNavigation),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Navigation,
                                    contentDescription = "Start Navigation",
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onTogglePlay,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(width = 52.dp, height = 40.dp),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Demo Drive", modifier = Modifier.size(22.dp))
                        }
                        OutlinedButton(
                            onClick = onCycleMultiplier,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(width = 52.dp, height = 30.dp),
                        ) {
                            Text("${state.demoSpeedMultiplier.toInt()}×", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
                IconButton(
                    onClick = onClearRoute,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear route",
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun IconBarItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val bg = if (selected) Color(0xFF0EA5E9).copy(alpha = 0.30f) else Color.Transparent
    val borderColor = if (selected) VeyoHudCyanGlow.copy(alpha = 0.75f) else Color.Transparent
    val tint = if (selected) Color(0xFFE0F2FE) else Color(0xFFCBD5E1)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(BorderStroke(if (selected) 1.2.dp else 0.dp, borderColor), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = if (compact) 5.dp else 6.dp),
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(if (compact) 25.dp else 27.dp))
        if (!compact) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = tint,
            )
        }
    }
}

@Composable
private fun FullScreenPanelModal(
    state: NavigationUiState,
    controller: NavigationController,
    appVersion: String,
    nativeCoreStatus: String,
    freeStorageGb: Double,
    powerSnapshot: PowerDiagnosticsSnapshot,
    onDumpThreads: () -> Unit,
    onResetNetworkCounters: () -> Unit,
    onRequestClearRoute: () -> Unit,
    onClose: () -> Unit,
) {
    val isSettingsFlow = state.activePanel == NavPanel.SETTINGS ||
        state.activePanel == NavPanel.VEHICLE ||
        state.activePanel == NavPanel.PLANNING_CRITERIA
    val headerTitle = when (state.activePanel) {
        NavPanel.ROUTE -> "Route Overview"
        NavPanel.GUIDANCE -> "Turn List"
        NavPanel.TRAFFIC -> "Traffic & Hazards"
        NavPanel.VEHICLE -> "Vehicle Profile"
        NavPanel.SETTINGS -> "Settings"
        NavPanel.PLANNING_CRITERIA -> "Planning Criteria"
        NavPanel.SEARCH -> "Search Address, POI or Lat/Lon"
        NavPanel.SAVED_PLACES -> "Saved Places"
        NavPanel.PACKS -> "Offline Map Packs"
        NavPanel.NONE -> ""
    }

    val latestOnClose by rememberUpdatedState(onClose)
    val sheetScope = rememberCoroutineScope()
    val sheetDragY = remember(state.activePanel) { Animatable(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(600f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .displayCutoutPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            shadowElevation = 12.dp,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { sheetHeightPx = it.height.toFloat().coerceAtLeast(240f) }
                .graphicsLayer {
                    val y = sheetDragY.value
                    translationY = y
                    alpha = (1f - (y / (sheetHeightPx * 1.6f)).coerceIn(0f, 0.35f))
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                if (isSettingsFlow) {
                    SettingsFlowPanel(
                        state = state,
                        initialScreen = when (state.activePanel) {
                            NavPanel.VEHICLE -> SettingsScreen.VEHICLE
                            NavPanel.PLANNING_CRITERIA -> SettingsScreen.PLANNING
                            else -> SettingsScreen.HUB
                        },
                        appVersion = appVersion,
                        nativeCoreStatus = nativeCoreStatus,
                        powerSnapshot = powerSnapshot,
                        onDumpThreads = onDumpThreads,
                        onResetNetworkCounters = onResetNetworkCounters,
                        onSelectSavedPlace = { controller.onSavedPlaceClicked(it, centerCamera = true) },
                        onRenameSavedPlace = controller::renameSavedPlace,
                        onDeleteSavedPlace = controller::deleteSavedPlace,
                        onOpenOfflinePacks = { controller.togglePanel(NavPanel.PACKS) },
                        onExportSettingsJson = controller::exportSettingsToJson,
                        onImportSettingsJson = controller::importSettingsFromJson,
                        onApplyDraft = controller::applySettingsDraft,
                        onCancelAll = onClose,
                    )
                } else {
                    // Swipe-down drag handle + header (1:1 finger tracking + velocity spring dismiss)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(state.activePanel) {
                                val velocityTracker = VelocityTracker()
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        velocityTracker.resetTracking()
                                        sheetScope.launch(start = CoroutineStart.UNDISPATCHED) { sheetDragY.stop() }
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        velocityTracker.addPointerInputChange(change)
                                        sheetScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            val raw = sheetDragY.value + dragAmount
                                            val next = if (raw >= 0f) {
                                                raw
                                            } else {
                                                (sheetDragY.value + dragAmount * 0.18f).coerceAtLeast(-32f)
                                            }
                                            sheetDragY.snapTo(next)
                                        }
                                    },
                                    onDragCancel = {
                                        sheetScope.launch {
                                            sheetDragY.animateTo(
                                                0f,
                                                spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                                            )
                                        }
                                    },
                                    onDragEnd = {
                                        val velY = velocityTracker.calculateVelocity().y
                                        val cur = sheetDragY.value
                                        if (cur > sheetHeightPx * 0.24f || (velY > 750f && cur > 24f)) {
                                            sheetScope.launch {
                                                sheetDragY.animateTo(sheetHeightPx, tween(180))
                                                latestOnClose()
                                            }
                                        } else {
                                            sheetScope.launch {
                                                sheetDragY.animateTo(
                                                    0f,
                                                    spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                                                )
                                            }
                                        }
                                    },
                                )
                            },
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onClose)
                                .padding(bottom = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(46.dp)
                                    .height(4.5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = headerTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (state.activePanel == NavPanel.ROUTE && state.activeRoute != null) {
                                    // Minimize (chevron down) keeps the route; red X deletes/clears the route with warning
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    ) {
                                        IconButton(
                                            onClick = onClose,
                                            modifier = Modifier.size(36.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.KeyboardArrowDown,
                                                contentDescription = "Minimize Route Overview",
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFFDC2626).copy(alpha = 0.16f),
                                        contentColor = Color(0xFFDC2626),
                                    ) {
                                        IconButton(
                                            onClick = onRequestClearRoute,
                                            modifier = Modifier.size(36.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Clear planned route",
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                } else {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    ) {
                                        IconButton(
                                            onClick = onClose,
                                            modifier = Modifier.size(36.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Close window",
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Spacer(Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        when (state.activePanel) {
                            NavPanel.ROUTE -> RoutePanel(state, controller)
                            NavPanel.GUIDANCE -> GuidancePanel(state)
                            NavPanel.TRAFFIC -> TrafficPanel(state, controller)
                            NavPanel.SEARCH -> SearchPanel(state, controller)
                            NavPanel.SAVED_PLACES -> SavedPlacesPanel(state, controller)
                            NavPanel.PACKS -> OfflinePacksPanel(state, controller, freeStorageGb)
                            else -> Unit
                        }
                    }
                }
            }
        }

        // Bottom 5-icon bar remains accessible inside the modal so switching windows is one tap
        MinimalIconBar(
            activePanel = state.activePanel,
            vehicleType = state.vehicleProfile.type,
            onSelect = controller::togglePanel,
            onMinimize = onClose,
        )
    }
}

@Composable
private fun SavedPlacesPanel(
    state: NavigationUiState,
    controller: NavigationController,
) {
    var placeToRename by remember { mutableStateOf<SavedPlace?>(null) }
    var renameDraft by remember { mutableStateOf(TextFieldValue("")) }
    var placeToDelete by remember { mutableStateOf<SavedPlace?>(null) }

    val sortedPlaces = remember(state.savedPlaces) {
        state.savedPlaces.sortedBy { it.name.lowercase(Locale.getDefault()) }
    }

    if (sortedPlaces.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .background(Color(0xFFF59E0B).copy(alpha = 0.16f), CircleShape)
                    .border(1.5.dp, Color(0xFFF59E0B), CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Default.StarBorder,
                    contentDescription = null,
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(30.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "No saved places yet",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Tap any spot or POI on the map, then press Save to keep it here and always visible on the map.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(sortedPlaces, key = { it.id }) { place ->
                val distMeters = RouteGeometry.distanceMeters(state.vehiclePosition, place.location)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { controller.onSavedPlaceClicked(place, centerCamera = true) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .background(Color(0xFFF59E0B), CircleShape)
                                .border(2.dp, Color.White, CircleShape),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "Saved Place",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = place.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                            val sub = place.address ?: String.format(
                                Locale.US,
                                "%.5f, %.5f",
                                place.location.latitude,
                                place.location.longitude,
                            )
                            Text(
                                text = "${formatDistance(distMeters)} away • $sub",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        IconButton(
                            onClick = {
                                renameDraft = TextFieldValue(place.name, TextRange(0, place.name.length))
                                placeToRename = place
                            },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Rename",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(
                            onClick = { placeToDelete = place },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete",
                                modifier = Modifier.size(18.dp),
                                tint = Color(0xFFDC2626),
                            )
                        }
                    }
                }
            }
        }
    }

    if (placeToRename != null) {
        val target = placeToRename!!
        val renameFocusRequester = remember(target.id) { FocusRequester() }
        LaunchedEffect(target.id) {
            runCatching { renameFocusRequester.requestFocus() }
        }
        AlertDialog(
            onDismissRequest = { placeToRename = null },
            title = { Text("Rename Saved Place", fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text("New name") },
                    singleLine = true,
                    trailingIcon = {
                        if (renameDraft.text.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    renameDraft = TextFieldValue("")
                                    runCatching { renameFocusRequester.requestFocus() }
                                },
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(renameFocusRequester),
                )
            },
            confirmButton = {
                Button(
                    enabled = renameDraft.text.isNotBlank(),
                    onClick = {
                        controller.renameSavedPlace(target.id, renameDraft.text)
                        placeToRename = null
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { placeToRename = null }) { Text("Cancel") }
            },
        )
    }

    if (placeToDelete != null) {
        val target = placeToDelete!!
        AlertDialog(
            onDismissRequest = { placeToDelete = null },
            title = { Text("Remove \"${target.name}\"?", fontWeight = FontWeight.SemiBold) },
            text = { Text("This will remove the saved place from your map and Saved Places list.") },
            confirmButton = {
                Button(
                    onClick = {
                        controller.deleteSavedPlace(target.id)
                        placeToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFDC2626),
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { placeToDelete = null }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchPanel(
    state: NavigationUiState,
    controller: NavigationController,
) {
    val quickCategories = listOf(
        PoiCategory.FUEL to "Fuel",
        PoiCategory.PARKING to "Parkings",
        PoiCategory.CAMPING to "Campings",
        PoiCategory.REST_AREA to "Rest Areas",
        PoiCategory.RESTAURANT to "Restaurants",
        PoiCategory.EV_CHARGING to "EV",
        PoiCategory.CITY_CENTER to "Cities",
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item(key = "search-saved-places") {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF59E0B).copy(alpha = 0.14f),
                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { controller.togglePanel(NavPanel.SAVED_PLACES) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = Color(0xFFF59E0B),
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Saved Places (${state.savedPlaces.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        item(key = "search-caption") {
            Text(
                text = if (state.tomTomApiKey.isNotBlank()) {
                    "TomTom + OpenStreetMap • Tap a result to view on map, then tap pin to route"
                } else {
                    "OpenStreetMap (Nominatim/Photon) • Coordinates work offline"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item(key = "search-input") {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = controller::onSearchQueryChanged,
                placeholder = { Text("Street, city, POI, or 47.5031, 9.7471") },
                singleLine = true,
                trailingIcon = {
                    if (state.isSearching) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { controller.onSearchQueryChanged("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item(key = "search-categories") {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                quickCategories.forEach { (category, label) ->
                    VeyoChoicePill(
                        label = label,
                        selected = state.selectedPoiCategory == category,
                        onClick = { controller.onSearchCategorySelected(category) },
                        compact = true,
                    )
                }
            }
        }
        item(key = "search-radius") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Radius:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                listOf(5, 20, 50).forEach { km ->
                    VeyoChoicePill(
                        label = "$km km",
                        selected = state.searchRadiusKm == km,
                        onClick = { controller.onSearchRadiusSelected(km) },
                        compact = true,
                    )
                }
            }
        }
        if (state.searchResults.isNotEmpty()) {
            item(key = "search-results-header") {
                Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Results (${state.searchResults.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        } else if (state.searchQuery.isNotBlank() && !state.isSearching) {
            item(key = "search-empty-hint") {
                Text(
                    text = "No results found yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }
        items(state.searchResults, key = { it.id }) { poi ->
            val distance = RouteGeometry.distanceMeters(state.vehiclePosition, poi.centroid)
            val resolvedAp = AccessPointResolver.resolve(poi, state.vehicleProfile)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { controller.onPoiSelected(poi) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = poi.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = formatDistance(distance),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                val apHint = resolvedAp?.label?.let { " • Access: $it" }.orEmpty()
                Text(
                    text = "${poi.category.name.lowercase().replace('_', ' ')}$apHint • Tap to view on map",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OfflinePacksPanel(
    state: NavigationUiState,
    controller: NavigationController,
    freeStorageGb: Double,
) {
    val activeTab = state.preferredPacksTab
    val installedMapsCount = state.offlinePacks.count { it.state is PackDownloadState.Installed }
    val installedRoutingCount = state.routingPacks.count { it.state is PackDownloadState.Installed }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (activeTab == 0) {
                "Offline Maps ($installedMapsCount/${state.offlinePacks.size})"
            } else {
                "Offline Routing ($installedRoutingCount/${state.routingPacks.size})"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = String.format(Locale.US, "%.1f GB free", freeStorageGb),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
    }

    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        VeyoChoicePill(
            label = "Offline Maps ($installedMapsCount/${state.offlinePacks.size})",
            selected = activeTab == 0,
            onClick = { controller.selectPacksTab(0) },
            compact = true,
        )
        VeyoChoicePill(
            label = "Offline Routing ($installedRoutingCount/${state.routingPacks.size})",
            selected = activeTab == 1,
            onClick = { controller.selectPacksTab(1) },
            compact = true,
        )
    }

    if (activeTab == 1) {
        Spacer(Modifier.height(8.dp))
        OfflineRoutingPacksSection(
            routingPacks = state.routingPacks,
            onDownload = controller::downloadRoutingPack,
            onPause = controller::pauseRoutingPack,
            onResumeAll = controller::resumeAllPausedRoutingPacks,
            onDelete = controller::deleteRoutingPack,
        )
        return
    }

    val resumableCount = state.offlinePacks.count {
        it.state is PackDownloadState.Paused || it.state is PackDownloadState.Failed
    }
    val groups = remember(state.offlinePacks) {
        state.offlinePacks.map { it.pack.group }.distinct()
    }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    val filteredPacks = remember(state.offlinePacks, selectedGroup) {
        if (selectedGroup == null) {
            state.offlinePacks
        } else {
            state.offlinePacks.filter { it.pack.group == selectedGroup }
        }
    }

    if (resumableCount > 0) {
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = controller::resumeAllPausedPacks,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF059669),
                contentColor = Color.White,
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Resume Interrupted Downloads ($resumableCount)",
                fontWeight = FontWeight.Bold,
            )
        }
    }

    Spacer(Modifier.height(8.dp))
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        VeyoChoicePill(
            label = "All (${state.offlinePacks.size})",
            selected = selectedGroup == null,
            onClick = { selectedGroup = null },
            compact = true,
        )
        groups.forEach { grp ->
            VeyoChoicePill(
                label = grp,
                selected = selectedGroup == grp,
                onClick = { selectedGroup = if (selectedGroup == grp) null else grp },
                compact = true,
            )
        }
    }

    Spacer(Modifier.height(8.dp))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(filteredPacks, key = { it.pack.id }) { status ->
            val dl = status.state
            val flags = status.pack.countryCodes.joinToString("") { countryFlagEmoji(it) }
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$flags ${status.pack.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${status.pack.group} • ${status.pack.subtitle} (~${status.pack.estimatedSizeMb} MB)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    when (dl) {
                        is PackDownloadState.NotInstalled -> {
                            Button(
                                onClick = { controller.downloadRegionPack(status.pack.id) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0284C7),
                                    contentColor = Color.White,
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            ) {
                                Text("Get", fontWeight = FontWeight.Bold)
                            }
                        }
                        is PackDownloadState.Downloading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "${dl.progressPercent}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0284C7),
                                )
                                IconButton(
                                    onClick = { controller.pauseRegionPack(status.pack.id) },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Pause,
                                        contentDescription = "Pause download",
                                        tint = Color(0xFFF59E0B),
                                    )
                                }
                                IconButton(
                                    onClick = { controller.deleteRegionPack(status.pack.id) },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Cancel & delete pack",
                                    )
                                }
                            }
                        }
                        is PackDownloadState.Paused -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Button(
                                    onClick = { controller.downloadRegionPack(status.pack.id) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF059669),
                                        contentColor = Color.White,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Text("Resume ${dl.progressPercent}%", fontWeight = FontWeight.Bold)
                                }
                                IconButton(
                                    onClick = { controller.deleteRegionPack(status.pack.id) },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete partial pack",
                                    )
                                }
                            }
                        }
                        is PackDownloadState.Installed -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "✓ ${(dl.sizeBytes / (1024L * 1024L)).coerceAtLeast(1L)} MB",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF059669),
                                )
                                IconButton(onClick = { controller.deleteRegionPack(status.pack.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete pack")
                                }
                            }
                        }
                        is PackDownloadState.Failed -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Button(
                                    onClick = { controller.downloadRegionPack(status.pack.id) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF059669),
                                        contentColor = Color.White,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text("Resume", fontWeight = FontWeight.Bold)
                                }
                                IconButton(
                                    onClick = { controller.deleteRegionPack(status.pack.id) },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete pack",
                                    )
                                }
                            }
                        }
                    }
                }
                when (dl) {
                    is PackDownloadState.Downloading -> {
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { dl.progressPercent / 100f },
                            color = Color(0xFF0284C7),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    is PackDownloadState.Paused -> {
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { dl.progressPercent / 100f },
                            color = Color(0xFFF59E0B),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "Paused at ${dl.progressPercent}% (already downloaded tiles are saved — tap Resume to continue)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFF59E0B),
                        )
                    }
                    is PackDownloadState.Failed -> {
                        Text(
                            text = dl.reason,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    else -> Unit
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        }
    }
}

@Composable
private fun OfflineRoutingPacksSection(
    routingPacks: List<RegionPackStatus>,
    onDownload: (String) -> Unit,
    onPause: (String) -> Unit,
    onResumeAll: () -> Unit,
    onDelete: (String) -> Unit,
) {
    val resumableCount = routingPacks.count {
        it.state is PackDownloadState.Paused || it.state is PackDownloadState.Failed
    }
    Text(
        text = "On-device Valhalla routing packs for offline turn-by-turn navigation & rerouting (car & campervan).",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (resumableCount > 0) {
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onResumeAll,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF059669),
                contentColor = Color.White,
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Resume Interrupted Routing Downloads ($resumableCount)",
                fontWeight = FontWeight.Bold,
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(routingPacks, key = { "routing-${it.pack.id}" }) { status ->
            val dl = status.state
            val flags = status.pack.countryCodes.joinToString("") { countryFlagEmoji(it) }
            val estMb = status.pack.routingEstimatedSizeMb ?: status.pack.estimatedSizeMb
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$flags ${status.pack.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${status.pack.subtitle} (~$estMb MB)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    when (dl) {
                        is PackDownloadState.NotInstalled -> {
                            Button(
                                onClick = { onDownload(status.pack.id) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0284C7),
                                    contentColor = Color.White,
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            ) {
                                Text("Get", fontWeight = FontWeight.Bold)
                            }
                        }
                        is PackDownloadState.Downloading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "${dl.progressPercent}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0284C7),
                                )
                                IconButton(
                                    onClick = { onPause(status.pack.id) },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Pause,
                                        contentDescription = "Pause download",
                                        tint = Color(0xFFF59E0B),
                                    )
                                }
                                IconButton(
                                    onClick = { onDelete(status.pack.id) },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Cancel & delete routing pack",
                                    )
                                }
                            }
                        }
                        is PackDownloadState.Paused -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Button(
                                    onClick = { onDownload(status.pack.id) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF059669),
                                        contentColor = Color.White,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Text("Resume ${dl.progressPercent}%", fontWeight = FontWeight.Bold)
                                }
                                IconButton(
                                    onClick = { onDelete(status.pack.id) },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete partial routing pack",
                                    )
                                }
                            }
                        }
                        is PackDownloadState.Installed -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "✓ ${(dl.sizeBytes / (1024L * 1024L)).coerceAtLeast(1L)} MB",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF059669),
                                )
                                IconButton(onClick = { onDelete(status.pack.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete routing pack")
                                }
                            }
                        }
                        is PackDownloadState.Failed -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Button(
                                    onClick = { onDownload(status.pack.id) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF059669),
                                        contentColor = Color.White,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text("Resume", fontWeight = FontWeight.Bold)
                                }
                                IconButton(
                                    onClick = { onDelete(status.pack.id) },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete routing pack",
                                    )
                                }
                            }
                        }
                    }
                }
                when (dl) {
                    is PackDownloadState.Downloading -> {
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { dl.progressPercent / 100f },
                            color = Color(0xFF0284C7),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    is PackDownloadState.Paused -> {
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { dl.progressPercent / 100f },
                            color = Color(0xFFF59E0B),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "Paused at ${dl.progressPercent}% (partial file saved — tap Resume to continue)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFF59E0B),
                        )
                    }
                    is PackDownloadState.Failed -> {
                        Text(
                            text = dl.reason,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    else -> Unit
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        }
        item {
            Text(
                text = "More European routing packs will be added automatically as they are published.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutePanel(
    state: NavigationUiState,
    controller: NavigationController,
) {
    val route = state.activeRoute
    if (route == null) {
        Text("Route", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "No active route. Tap anywhere on the map or use Search (🔍) to plan a paved route.",
            style = MaterialTheme.typography.bodySmall,
        )
        return
    }

    var selectedCategory by remember(route.id) { mutableStateOf<CorridorItemType?>(null) }
    val allSections = state.routeDecisionSections
    val tollCount = allSections.count { it.type == CorridorItemType.TOLL }
    val carTrainCount = allSections.count { it.type == CorridorItemType.CAR_TRAIN }
    val ferryCount = allSections.count { it.type == CorridorItemType.FERRY }
    val tunnelCount = allSections.count { it.type == CorridorItemType.TUNNEL }
    val filteredSections = if (selectedCategory == null) {
        allSections
    } else {
        allSections.filter { it.type == selectedCategory }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Route Overview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    VeyoChoicePill(
                        label = "Fastest",
                        selected = state.routeOptimization == RouteOptimization.FASTEST,
                        onClick = {
                            controller.setRouteOptimization(
                                RouteOptimization.FASTEST,
                                recalculateImmediately = true,
                            )
                        },
                        compact = true,
                    )
                    VeyoChoicePill(
                        label = "Shortest",
                        selected = state.routeOptimization == RouteOptimization.SHORTEST,
                        onClick = {
                            controller.setRouteOptimization(
                                RouteOptimization.SHORTEST,
                                recalculateImmediately = true,
                            )
                        },
                        compact = true,
                    )
                    VeyoChoicePill(
                        label = "Criteria",
                        selected = false,
                        leadingIcon = Icons.Default.Settings,
                        onClick = { controller.togglePanel(NavPanel.PLANNING_CRITERIA) },
                        compact = true,
                    )
                }
                state.destinationLabel?.let { label ->
                    Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
                val stopsNote = if (state.intermediateWaypoints.isNotEmpty()) {
                    " • ${state.intermediateWaypoints.size} stop(s)"
                } else {
                    ""
                }
                Text(
                    text = "${route.summary}$stopsNote • ${formatDistance(route.totalDistanceMeters)} • ${formatDuration(route.estimatedDurationSeconds)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val summary = state.routeJurisdictionSummary
                if (summary != null &&
                    (summary.borderCount > 0 ||
                        summary.tollOrVignetteCount > 0 ||
                        summary.ferryCount > 0 ||
                        summary.carTrainCount > 0 ||
                        summary.tunnelCount > 0)
                ) {
                    val parts = buildList {
                        if (summary.borderCount > 0) add("Borders: ${summary.borderCount}")
                        if (summary.tollOrVignetteCount > 0) add("Tolls: ${summary.tollOrVignetteCount}")
                        if (summary.ferryCount > 0) add("Ferries: ${summary.ferryCount}")
                        if (summary.carTrainCount > 0) add("Car Trains: ${summary.carTrainCount}")
                        if (summary.tunnelCount > 0) add("Tunnels: ${summary.tunnelCount}")
                    }.joinToString(" • ")
                    Text(
                        text = "$parts (${state.tollHandling.name.lowercase()})",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFF59E0B),
                    )
                }
            }
        }

        val elev = state.elevationProfile
        if (elev != null) {
            item { ElevationSparkline(profile = elev) }
        }

        val origW = state.originWeather
        val destW = state.destinationWeather
        if (origW != null || destW != null) {
            item {
                val parts = buildList {
                    origW?.let { add("Start: ${it.temperatureCelsius.toInt()}°C ${it.conditionLabel}") }
                    destW?.let { add("Dest: ${it.temperatureCelsius.toInt()}°C ${it.conditionLabel}") }
                }.joinToString(" • ")
                Text(
                    text = parts,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (state.alternativeRoutes.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Route Choices (tap to switch)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    RouteAlternativesRow(
                        selectedRoute = route,
                        routeSlots = state.plannedRouteSlots.ifEmpty { listOf(route) + state.alternativeRoutes },
                        onSelectRoute = controller::selectAlternativeRoute,
                    )
                }
            }
        }

        // Avoided sections: always show avoided car trains/ferries & manual avoidances + top 3 longest auto-avoided closed roads
        if (state.avoidedRouteSections.isNotEmpty()) {
            item {
                var showAllAvoidedClosures by remember(route.id) { mutableStateOf(false) }
                val avoidedCrossings = state.avoidedRouteSections.filter {
                    it.type == CorridorItemType.CAR_TRAIN || it.type == CorridorItemType.FERRY
                }
                val autoClosedRoads = state.avoidedRouteSections
                    .filter { it.isAutoAvoided && it.type == CorridorItemType.CLOSED_LANE }
                    .sortedByDescending { it.lengthMeters }
                val otherAvoided = state.avoidedRouteSections.filter {
                    it.type != CorridorItemType.CAR_TRAIN &&
                        it.type != CorridorItemType.FERRY &&
                        !(it.isAutoAvoided && it.type == CorridorItemType.CLOSED_LANE)
                }
                val visibleClosedRoads = if (showAllAvoidedClosures) {
                    autoClosedRoads
                } else {
                    autoClosedRoads.take(3)
                }
                val hiddenClosedCount = (autoClosedRoads.size - visibleClosedRoads.size).coerceAtLeast(0)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Avoided on this route (tap to restore)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFF43F5E),
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (state.avoidedRouteSections.size > 1) {
                            Text(
                                text = "Reset all",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable(onClick = controller::clearAvoidedSections),
                            )
                        }
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        avoidedCrossings.forEach { avoided ->
                            val chipColor = if (avoided.type == CorridorItemType.CAR_TRAIN) {
                                Color(0xFF4F46E5)
                            } else {
                                Color(0xFF0284C7)
                            }
                            VeyoChoicePill(
                                label = "${avoided.label} ✕",
                                selected = true,
                                activeColor = chipColor,
                                showCheckWhenSelected = false,
                                onClick = { controller.removeAvoidedSection(avoided.id) },
                                compact = true,
                            )
                        }
                        otherAvoided.forEach { avoided ->
                            VeyoChoicePill(
                                label = "${avoided.label} ✕",
                                selected = true,
                                activeColor = Color(0xFFDC2626),
                                showCheckWhenSelected = false,
                                onClick = { controller.removeAvoidedSection(avoided.id) },
                                compact = true,
                            )
                        }
                        visibleClosedRoads.forEach { avoided ->
                            val lenSuffix = if (avoided.lengthMeters >= 1_000.0) {
                                " (${formatDistance(avoided.lengthMeters)})"
                            } else {
                                ""
                            }
                            VeyoChoicePill(
                                label = "⛔ ${avoided.label}$lenSuffix ✕",
                                selected = true,
                                activeColor = Color(0xFFDC2626),
                                showCheckWhenSelected = false,
                                onClick = { controller.removeAvoidedSection(avoided.id) },
                                compact = true,
                            )
                        }
                        if (autoClosedRoads.size > 3) {
                            VeyoChoicePill(
                                label = if (showAllAvoidedClosures) "Show less ▴" else "+$hiddenClosedCount more ▾",
                                selected = false,
                                onClick = { showAllAvoidedClosures = !showAllAvoidedClosures },
                                compact = true,
                            )
                        }
                    }
                }
            }
        }

        // Route decision sections inspector: Tolls, Car Trains, Ferries, Tunnels
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Tolls, Car Trains, Ferries & Tunnels (tap to highlight & avoid)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val filterChips = listOf(
                    null to "All (${allSections.size})",
                    CorridorItemType.TOLL to "Tolls ($tollCount)",
                    CorridorItemType.CAR_TRAIN to "Car Trains ($carTrainCount)",
                    CorridorItemType.FERRY to "Ferries ($ferryCount)",
                    CorridorItemType.TUNNEL to "Tunnels ($tunnelCount)",
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    filterChips.forEach { (cat, label) ->
                        VeyoChoicePill(
                            label = label,
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            compact = true,
                        )
                    }
                }
            }
        }

        if (filteredSections.isEmpty()) {
            item {
                Text(
                    text = if (allSections.isEmpty()) {
                        "No toll stretches, car trains, ferries, or tunnels on this route."
                    } else {
                        "No items in this category on the current route."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(filteredSections, key = { it.id }) { section ->
                RouteDecisionSectionRow(
                    item = section,
                    countryTollOverrides = state.countryTollOverrides,
                    defaultTollHandling = state.tollHandling,
                    onClick = { controller.focusOnCorridorItem(section, openedFromOverview = true) },
                )
            }
        }
        }

        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(Modifier.height(10.dp))

        // Pinned Start / Demo / Map action bar right inside Route Overview (no need to press X first!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.isLiveDrivingActive) {
                Button(
                    onClick = controller::closeActivePanel,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0284C7),
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.3f),
                ) {
                    Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Resume Map", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = controller::stopLiveNavigation,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Stop", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = controller::startLiveNavigation,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF059669),
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
                    modifier = Modifier.weight(1.25f),
                ) {
                    Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Start", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = controller::toggleDemoDrive,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0284C7),
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (state.isDemoDriving) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(if (state.isDemoDriving) "Pause" else "Demo", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = controller::cycleDemoSpeedMultiplier,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 11.dp),
                ) {
                    Text("${state.demoSpeedMultiplier.toInt()}×", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = controller::closeActivePanel,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                ) {
                    Text("Map", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun RouteAlternativesRow(
    selectedRoute: Route,
    routeSlots: List<Route>,
    onSelectRoute: (Route) -> Unit,
) {
    // Exact 1:1 color sync with MapLibreCanvas:
    // Selected = Blue (#0284C7 / #38BDF8), Alt 1 = Teal (#14B8A6), Alt 2 = Violet (#A855F7)
    val selectedBlue = Color(0xFF0284C7)
    val selectedDotBlue = Color(0xFF38BDF8)
    val altColors = listOf(Color(0xFF14B8A6), Color(0xFFA855F7))

    // Assign Alt 1, Alt 2 strictly in fixed slot order to the unselected routes (matching alternativeRoutes order on map)
    val altIndexByRouteId = buildMap {
        var altIdx = 0
        routeSlots.forEach { r ->
            if (r.id != selectedRoute.id) {
                put(r.id, altIdx)
                altIdx++
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        routeSlots.forEach { candidate ->
            val isSelected = candidate.id == selectedRoute.id
            val altIdx = altIndexByRouteId[candidate.id] ?: 0
            val accent = if (isSelected) selectedDotBlue else altColors.getOrElse(altIdx) { Color(0xFF14B8A6) }

            val bgColor = if (isSelected) {
                selectedBlue
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            }
            val titleColor = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
            val subtitleColor = if (isSelected) Color.White.copy(alpha = 0.88f) else MaterialTheme.colorScheme.onSurfaceVariant
            val borderColor = if (isSelected) Color.White.copy(alpha = 0.55f) else accent

            val diffMin = ((candidate.estimatedDurationSeconds - selectedRoute.estimatedDurationSeconds) / 60L)
            val timeDelta = if (isSelected) {
                ""
            } else {
                when {
                    diffMin > 0L -> " (+${diffMin}m)"
                    diffMin < 0L -> " (${diffMin}m)"
                    else -> ""
                }
            }
            val slotLabel = if (isSelected) "Selected" else "Alt ${altIdx + 1}"

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = bgColor,
                contentColor = titleColor,
                border = BorderStroke(if (isSelected) 2.dp else 1.5.dp, borderColor),
                shadowElevation = if (isSelected) 4.dp else 0.dp,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectRoute(candidate) },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) Color.White else accent),
                        )
                        Text(
                            text = if (timeDelta.isNotBlank()) "$slotLabel$timeDelta" else slotLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = titleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = formatDuration(candidate.estimatedDurationSeconds),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = formatDistance(candidate.totalDistanceMeters),
                        style = MaterialTheme.typography.labelSmall,
                        color = subtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun RouteDecisionSectionRow(
    item: CorridorTimelineItem,
    countryTollOverrides: Map<String, TollHandling> = emptyMap(),
    defaultTollHandling: TollHandling = TollHandling.WARN,
    onClick: () -> Unit,
) {
    val countryCode = item.toCountryCode?.uppercase()
    val isVignette = item.type == CorridorItemType.TOLL &&
        EuropeanJurisdictions.isGeneralVignetteCountry(countryCode)
    val explicitOverride = countryCode?.let { countryTollOverrides[it] }
    val effectiveHandling = explicitOverride ?: defaultTollHandling
    val hasVehicleVignette = isVignette && explicitOverride == TollHandling.ALLOW
    val isAvoidedToll = item.type == CorridorItemType.TOLL && effectiveHandling == TollHandling.AVOID
    val isUnownedVignette = isVignette && !hasVehicleVignette && !isAvoidedToll

    val (icon, badgeColor, typeTag) = when (item.type) {
        CorridorItemType.TOLL -> when {
            hasVehicleVignette ->
                Triple(Icons.Default.Check, Color(0xFF059669), "Vignette ✓")
            isAvoidedToll ->
                Triple(Icons.Default.EuroSymbol, Color(0xFFDC2626), "Avoid")
            isUnownedVignette ->
                Triple(Icons.Default.EuroSymbol, Color(0xFFD97706), "Vignette")
            else ->
                Triple(Icons.Default.EuroSymbol, Color(0xFFD97706), "Toll")
        }
        CorridorItemType.CAR_TRAIN -> Triple(Icons.Default.Train, Color(0xFF4F46E5), "Car Train")
        CorridorItemType.FERRY -> Triple(Icons.Default.DirectionsBoat, Color(0xFF0284C7), "Ferry")
        CorridorItemType.TUNNEL -> Triple(Icons.Default.Subway, Color(0xFF0EA5E9), "Tunnel")
        else -> Triple(Icons.Default.Public, Color(0xFF0EA5E9), item.type.name)
    }

    val vignettePillText = when {
        hasVehicleVignette -> "Vignette ✓"
        isUnownedVignette -> "Vignette"
        isAvoidedToll && isVignette -> "Avoid"
        else -> null
    }

    val emphasizeBorder = hasVehicleVignette || isUnownedVignette || isAvoidedToll

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        border = BorderStroke(if (emphasizeBorder) 1.5.dp else 1.dp, badgeColor.copy(alpha = if (emphasizeBorder) 0.7f else 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = badgeColor,
                border = if (item.type == CorridorItemType.TUNNEL) BorderStroke(1.5.dp, Color.White) else null,
                modifier = Modifier.size(30.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (item.type == CorridorItemType.TUNNEL) {
                        TunnelPortalIcon(
                            modifier = Modifier.size(18.dp),
                            portalColor = Color.White,
                            interiorColor = Color(0xFF0EA5E9),
                        )
                    } else {
                        Icon(
                            imageVector = icon,
                            contentDescription = typeTag,
                            tint = Color.White,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (vignettePillText != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = badgeColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.65f)),
                        ) {
                            Text(
                                text = vignettePillText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                val formattedLength = if (item.lengthMeters > 0.0) formatDistance(item.lengthMeters) else null
                val meta = buildList {
                    add("at ${formatDistance(item.routeDistanceMeters)}")
                    if (formattedLength != null) add("Length $formattedLength")
                    item.details?.takeIf { it.isNotBlank() && it != formattedLength }?.let { add(it) }
                }.joinToString(" • ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "View ›",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun GuidancePanel(state: NavigationUiState) {
    Text("Turn List", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(6.dp))
    val steps = state.activeRoute?.steps.orEmpty()
    if (steps.isEmpty()) {
        Text("Plan a route to inspect turn instructions.", style = MaterialTheme.typography.bodySmall)
    } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(steps) { step ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = step.instructionHint ?: step.maneuver.name,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    val limitSuffix = step.speedLimitKmh?.let { " • $it km/h" }.orEmpty()
                    Text(
                        text = "${formatDistance(step.lengthMeters)}$limitSuffix",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ElevationSparkline(profile: RouteElevationProfile) {
    val gradeColor = if (profile.hasSteepCamperGrade) Color(0xFFF43F5E) else Color(0xFF38BDF8)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Elevation ${profile.minAltitudeMeters.toInt()}–${profile.maxAltitudeMeters.toInt()} m (+${profile.totalAscentMeters.toInt()} m)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Max ${String.format(Locale.US, "%.1f%%", profile.maxGradePercent)}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = gradeColor,
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
        ) {
            val samples = profile.samples
            if (samples.size < 2) return@Canvas
            val minAlt = profile.minAltitudeMeters
            val spanAlt = (profile.maxAltitudeMeters - minAlt).coerceAtLeast(10.0)
            for (i in 0 until samples.lastIndex) {
                val x1 = size.width * i / (samples.lastIndex).toFloat()
                val x2 = size.width * (i + 1) / (samples.lastIndex).toFloat()
                val y1 = size.height - ((samples[i].altitudeMeters - minAlt) / spanAlt).toFloat() * size.height
                val y2 = size.height - ((samples[i + 1].altitudeMeters - minAlt) / spanAlt).toFloat() * size.height
                val segColor = if (kotlin.math.abs(samples[i + 1].gradePercent) >= RouteElevationProfile.STEEP_CAMPER_GRADE_PERCENT) {
                    Color(0xFFF43F5E)
                } else {
                    Color(0xFF38BDF8)
                }
                drawLine(
                    color = segColor,
                    start = Offset(x1, y1),
                    end = Offset(x2, y2),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
private fun TrafficPanel(
    state: NavigationUiState,
    controller: NavigationController,
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Traffic & Hazards",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val liveStatus = when {
                        state.tomTomApiKey.isBlank() -> "Add TomTom API key in Settings for live traffic"
                        state.isRefreshingTraffic -> "Scanning full route corridor via TomTom..."
                        state.liveTrafficSummary != null -> state.liveTrafficSummary
                        else -> "TomTom Live ready"
                    }
                    Text(
                        text = liveStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.tomTomApiKey.isNotBlank()) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.tomTomApiKey.isNotBlank()) {
                    OutlinedButton(
                        onClick = controller::refreshLiveTraffic,
                        enabled = !state.isRefreshingTraffic,
                    ) {
                        Text(if (state.isRefreshingTraffic) "..." else "Refresh")
                    }
                }
            }
        }
        if (state.activeRoute != null) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Button(onClick = controller::simulateTrafficAhead) {
                            Text("Sim Traffic + Detour")
                        }
                    }
                    item {
                        OutlinedButton(onClick = controller::blockRoadAhead) {
                            Text("Block 500m Ahead")
                        }
                    }
                }
            }
        }
        val displayedIncidents = state.allDisplayTrafficIncidents
        if (displayedIncidents.isEmpty()) {
            item {
                Text(
                    text = if (state.tomTomApiKey.isNotBlank()) {
                        "No live incidents detected in view or along the route corridor (including 4+ hours ahead)."
                    } else {
                        "No active incidents. Add your TomTom API key in Settings for live European traffic & full-route hazard scanning, or tap 'Sim Traffic + Detour'."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        } else {
            items(displayedIncidents, key = { it.id }) { inc ->
                val badgeColor = when {
                    inc.severity.name == "CLOSED" -> Color(0xFFDC2626)
                    inc.isPersistentHazard -> Color(0xFFF59E0B)
                    else -> Color(0xFFEF4444)
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { controller.onTrafficIncidentSelected(inc.id) },
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = inc.description,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val meta = buildList {
                            inc.routeDistanceMeters?.let { add("at ${formatDistance(it)}") }
                            if (inc.lengthMeters > 0.0) add("Length ${formatDistance(inc.lengthMeters)}")
                            if (inc.isPersistentHazard) add("Hazard / Closure")
                        }.joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Authentic TomTom-style proportional vertical Route Bar:
 * - Sleek dark translucent vertical track with central route spine
 * - Proportional stretch bars on the spine for tunnels, toll stretches, traffic jams, and closed lanes (hatched!)
 * - Crisp circular icon badges (blue petrol pump, emerald parking, paired country flags in driving order, etc.)
 * - Bottom white navigation arrow (YOU) + distance to the closest upcoming event
 * - Tapping any event centers the map directly on it!
 */
@Composable
private fun CorridorRailOverlay(
    routeId: String,
    allItems: List<CorridorTimelineItem>,
    enabledTypes: Set<CorridorItemType>,
    currentRouteDistanceMeters: Double,
    totalRouteLengthMeters: Double,
    selectedItemId: String?,
    onItemClick: (CorridorTimelineItem) -> Unit,
    wideMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val railWidth = if (wideMode) 88.dp else 76.dp
    val spineX = if (wideMode) 18.dp else 15.dp
    val spineWidth = if (wideMode) 8.dp else 6.dp
    val stretchWidth = if (wideMode) 11.dp else 8.dp
    val badgeRadius = if (wideMode) 21f else 18f
    val borderHalfH = if (wideMode) 35f else 30f
    val flagHalfH = if (wideMode) 21f else 18f
    val pointDotRadiusDp = if (wideMode) 5.2f else 4.5f
    val bgColor = Color(0xFF0C1526)

    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val scrollOffsetDp = remember(routeId) { Animatable(0f) }

    val track = remember(allItems, enabledTypes, totalRouteLengthMeters, wideMode) {
        CorridorTimelineBuilder().buildContinuousTrack(
            totalRouteLengthMeters = totalRouteLengthMeters,
            items = allItems,
            enabledTypes = enabledTypes,
            minEventSpacingDp = if (wideMode) 50.0 else 44.0,
            logScaleDp = 28.0,
            maxGapDp = if (wideMode) 140.0 else 128.0,
            gapHintThresholdMeters = 15_000.0,
        )
    }

    val vehicleTrackDp = track.distanceToTrackDp(currentRouteDistanceMeters).toFloat()
    val nearestUpcomingMeters = track.nodes
        .firstOrNull { it.item.routeDistanceMeters >= currentRouteDistanceMeters }
        ?.let { (it.item.routeDistanceMeters - currentRouteDistanceMeters).coerceAtLeast(0.0) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = VeyoHudGlassBg,
        contentColor = Color.White,
        border = BorderStroke(1.2.dp, VeyoHudGlassBorder),
        shadowElevation = 10.dp,
        modifier = modifier
            .width(railWidth)
            .fillMaxHeight(),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 8.dp),
        ) {
            val topCapHeightDp = 26f
            val bottomCapHeightDp = 0f
            val trackAreaHeightDp = (maxHeight.value - topCapHeightDp - bottomCapHeightDp).coerceAtLeast(60f)
            val topPad = if (wideMode) 22f else 18f
            val bottomPad = if (wideMode) 24f else 22f
            val visibleSpanDp = (trackAreaHeightDp - topPad - bottomPad).coerceAtLeast(48f)
            val rawTotalDp = track.totalTrackDp.toFloat().coerceAtLeast(1f)
            val remainingRawDp = (rawTotalDp - vehicleTrackDp).coerceAtLeast(1f)
            val stretchScale = if (remainingRawDp < visibleSpanDp) visibleSpanDp / remainingRawDp else 1f
            val displayTotalTrackDp = rawTotalDp * stretchScale
            val displayVehicleTrackDp = vehicleTrackDp * stretchScale
            val maxScrollDp = (displayTotalTrackDp - displayVehicleTrackDp - visibleSpanDp).coerceAtLeast(0f)
            val latestMaxScrollDp by rememberUpdatedState(maxScrollDp)

            LaunchedEffect(maxScrollDp) {
                scrollOffsetDp.updateBounds(lowerBound = 0f, upperBound = maxScrollDp)
                if (scrollOffsetDp.value > maxScrollDp) {
                    scrollOffsetDp.snapTo(maxScrollDp)
                }
            }

            val clampedScrollDp = scrollOffsetDp.value.coerceIn(0f, maxScrollDp)
            val viewBottomTrackDp = displayVehicleTrackDp + clampedScrollDp
            val viewTopTrackDp = viewBottomTrackDp + visibleSpanDp
            val topRealMeters = track.trackDpToDistanceMeters((viewTopTrackDp / stretchScale).toDouble())
            val aheadAtTopMeters = (topRealMeters - currentRouteDistanceMeters).coerceAtLeast(0.0)
            val atFinishTop = displayTotalTrackDp > 0f && viewTopTrackDp >= (displayTotalTrackDp - 2f)
            val remainingTotalMeters = (totalRouteLengthMeters - currentRouteDistanceMeters).coerceAtLeast(0.0)
            val topLabel = when {
                atFinishTop && remainingTotalMeters < 15.0 -> "Finish"
                atFinishTop -> RouteBarPresentationPolicy.formatDistance(remainingTotalMeters)
                else -> RouteBarPresentationPolicy.formatDistance(aheadAtTopMeters)
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(routeId) {
                        val velocityTracker = VelocityTracker()
                        var flingJob: Job? = null
                        detectVerticalDragGestures(
                            onDragStart = {
                                flingJob?.cancel()
                                flingJob = null
                                coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                    scrollOffsetDp.stop()
                                }
                                velocityTracker.resetTracking()
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                velocityTracker.addPointerInputChange(change)
                                val dragDp = dragAmount / density.density
                                flingJob?.cancel()
                                flingJob = null
                                coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                    scrollOffsetDp.snapTo(
                                        (scrollOffsetDp.value + dragDp).coerceIn(0f, latestMaxScrollDp),
                                    )
                                }
                            },
                            onDragEnd = {
                                val rawVelDpPerSec = velocityTracker.calculateVelocity().y / density.density
                                val speed = kotlin.math.abs(rawVelDpPerSec)
                                if (latestMaxScrollDp > 0f && speed > 30f) {
                                    val accelBoost = 1f + ((speed - 350f).coerceAtLeast(0f) / 650f).coerceAtMost(2.8f)
                                    val boostedVel = (rawVelDpPerSec * accelBoost).coerceIn(-14_000f, 14_000f)
                                    flingJob?.cancel()
                                    flingJob = coroutineScope.launch {
                                        scrollOffsetDp.animateDecay(
                                            initialVelocity = boostedVel,
                                            animationSpec = exponentialDecay(
                                                frictionMultiplier = 0.65f,
                                                absVelocityThreshold = 15f,
                                            ),
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                velocityTracker.resetTracking()
                            },
                        )
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top cap: smooth real km readout corresponding to top of visible rail (or "Finish" at end)
                Box(
                    modifier = Modifier
                        .height(topCapHeightDp.dp)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = topLabel,
                        fontSize = if (wideMode) 15.5.sp else 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFCBD5E1),
                    )
                }

                // Continuous 1:1 scrollable virtual route track with soft top/bottom fades
                val isScrolled = clampedScrollDp > 2f
                val visiblePlacements = track.nodes.mapNotNull { node ->
                    val placement = RouteBarPresentationPolicy.computeNodePlacement(
                        item = node.item,
                        startTrackDp = node.startPositionDp.toFloat() * stretchScale,
                        endTrackDp = node.endPositionDp.toFloat() * stretchScale,
                        currentRouteDistanceMeters = currentRouteDistanceMeters,
                        viewBottomTrackDp = viewBottomTrackDp,
                        viewTopTrackDp = viewTopTrackDp,
                        isScrolled = isScrolled,
                    )
                    if (placement.isVisible) node to placement else null
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds(),
                ) {
                    val bottomAnchorY = trackAreaHeightDp - bottomPad
                    fun screenY(displayTrackDp: Float): Float = bottomAnchorY - (displayTrackDp - viewBottomTrackDp)
                    val finishVisible = displayTotalTrackDp in viewBottomTrackDp..(viewTopTrackDp + 24f)

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = spineX.toPx()
                        val spineTopY = screenY(displayTotalTrackDp).coerceIn(0f, size.height / density.density).dp.toPx()
                        val spineBottomY = screenY(viewBottomTrackDp).coerceIn(0f, size.height / density.density).dp.toPx()

                        if (spineBottomY > spineTopY) {
                            drawLine(
                                color = Color(0xFF64748B).copy(alpha = 0.60f),
                                start = Offset(cx, spineTopY),
                                end = Offset(cx, spineBottomY),
                                strokeWidth = spineWidth.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }

                        // Highlighted unobstructed stretch bars directly on the spine
                        visiblePlacements.forEach { (node, placement) ->
                            val item = node.item
                            if (!RouteBarPresentationPolicy.isStretchEvent(item)) return@forEach

                            val yStart = screenY(placement.visibleStartDp).dp.toPx()
                            val yEnd = screenY(placement.visibleEndDp).dp.toPx().coerceAtMost(yStart - 8.dp.toPx())
                            val barColor = when {
                                item.hazardKind != null -> hazardAccentColor(item.hazardKind!!)
                                item.type == CorridorItemType.TRAFFIC -> Color(0xFFF87171)
                                item.type == CorridorItemType.CLOSED_LANE -> Color.White
                                item.type == CorridorItemType.TOLL -> Color(0xFFF59E0B)
                                item.type == CorridorItemType.TUNNEL -> Color(0xFF64748B)
                                item.type == CorridorItemType.CAR_TRAIN -> Color(0xFF6366F1)
                                item.type == CorridorItemType.FERRY -> Color(0xFF0EA5E9)
                                else -> Color(0xFF38BDF8)
                            }
                            drawLine(
                                color = barColor,
                                start = Offset(cx, yStart),
                                end = Offset(cx, yEnd),
                                strokeWidth = stretchWidth.toPx(),
                                cap = StrokeCap.Round,
                            )
                            if (item.type == CorridorItemType.CLOSED_LANE &&
                                (item.hazardKind == null || item.hazardKind == TrafficHazardKind.ROAD_CLOSED)
                            ) {
                                var y = yEnd + 4.dp.toPx()
                                while (y < yStart - 4.dp.toPx()) {
                                    drawLine(
                                        color = Color.Black,
                                        start = Offset(cx - 4.dp.toPx(), y),
                                        end = Offset(cx + 4.dp.toPx(), y + 4.dp.toPx()),
                                        strokeWidth = 2.dp.toPx(),
                                    )
                                    y += 7.dp.toPx()
                                }
                            }
                        }

                        // Exact anchor dots on the spine for point POIs
                        val dotRadiusPx = pointDotRadiusDp.dp.toPx()
                        visiblePlacements.forEach { (node, placement) ->
                            if (!RouteBarPresentationPolicy.isPointCallout(node.item)) return@forEach
                            val yDot = screenY(placement.anchorTrackDp).dp.toPx()
                            val accent = corridorAccentColor(node.item.type)
                            drawCircle(
                                color = accent.copy(alpha = 0.35f),
                                radius = dotRadiusPx * 1.55f,
                                center = Offset(cx, yDot),
                            )
                            drawCircle(
                                color = Color.White,
                                radius = dotRadiusPx,
                                center = Offset(cx, yDot),
                            )
                            drawCircle(
                                color = accent,
                                radius = dotRadiusPx,
                                center = Offset(cx, yDot),
                                style = Stroke(width = 1.8.dp.toPx()),
                            )
                        }

                        // Crisp white finish dot at the top end of the spine
                        if (finishVisible) {
                            val yFinish = screenY(displayTotalTrackDp).dp.toPx()
                            drawCircle(
                                color = Color(0xFFE2E8F0).copy(alpha = 0.35f),
                                radius = dotRadiusPx * 1.55f,
                                center = Offset(cx, yFinish),
                            )
                            drawCircle(
                                color = Color.White,
                                radius = dotRadiusPx,
                                center = Offset(cx, yFinish),
                            )
                        }
                    }

                    // Subtle km tags inside compressed long empty stretches (> 15 km)
                    val gapMin = viewBottomTrackDp - 24f
                    val gapMax = viewTopTrackDp + 24f
                    track.gapHints.forEach { hint ->
                        val pos = hint.centerPositionDp.toFloat() * stretchScale
                        if (pos < gapMin || pos > gapMax) return@forEach
                        val pillTop = screenY(pos) - 8f
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(x = 6.dp, y = pillTop.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = bgColor.copy(alpha = 0.96f),
                                border = BorderStroke(0.75.dp, Color(0xFF64748B).copy(alpha = 0.6f)),
                            ) {
                                Text(
                                    text = RouteBarPresentationPolicy.formatDistance(hint.distanceMeters),
                                    fontSize = if (wideMode) 9.sp else 8.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF94A3B8),
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }

                    // Right-side triangle callout badges for ALL events (point POIs + stretch events)
                    visiblePlacements.forEach { (node, placement) ->
                        val isSelected = node.item.id == selectedItemId
                        val isStretch = RouteBarPresentationPolicy.isStretchEvent(node.item)
                        val itemHalfH = if (
                            node.item.type == CorridorItemType.BORDER &&
                            node.item.fromCountryCode != null &&
                            node.item.toCountryCode != null
                        ) {
                            borderHalfH
                        } else {
                            badgeRadius
                        }
                        val badgeTopDp = screenY(placement.anchorTrackDp) - itemHalfH
                        val accent = if (isSelected) {
                            Color(0xFF38BDF8)
                        } else {
                            node.item.hazardKind?.let(::hazardAccentColor) ?: corridorAccentColor(node.item.type)
                        }
                        val calloutStartX = spineX + if (isStretch) stretchWidth / 2f + 1.dp else pointDotRadiusDp.dp + 1.dp
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(x = calloutStartX, y = badgeTopDp.dp)
                                .clickable { onItemClick(node.item) },
                        ) {
                            Canvas(
                                modifier = Modifier.size(
                                    width = if (wideMode) 11.dp else 9.dp,
                                    height = if (wideMode) 18.dp else 15.dp,
                                ),
                            ) {
                                val w = size.width + 2.dp.toPx()
                                val h = size.height
                                val triFill = Path().apply {
                                    moveTo(0f, h / 2f)
                                    lineTo(w, 0f)
                                    lineTo(w, h)
                                    close()
                                }
                                val triStroke = Path().apply {
                                    moveTo(w, 0f)
                                    lineTo(0f, h / 2f)
                                    lineTo(w, h)
                                }
                                drawPath(triFill, Color(0xFF15243A).copy(alpha = 0.86f))
                                drawPath(triFill, accent.copy(alpha = 0.22f))
                                drawPath(
                                    triStroke,
                                    accent,
                                    style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round),
                                )
                            }
                            TomTomCorridorBadge(
                                item = node.item,
                                isSelected = isSelected,
                                large = wideMode,
                                modifier = Modifier.offset(x = (-2).dp),
                            )
                        }
                    }

                    // Checkered Finish Flag as a crisp right-side white triangle callout at end of spine
                    if (finishVisible) {
                        val flagTopDp = screenY(displayTotalTrackDp) - flagHalfH
                        val finishAccent = Color(0xFFE2E8F0)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(x = spineX + pointDotRadiusDp.dp + 1.dp, y = flagTopDp.dp),
                        ) {
                            Canvas(
                                modifier = Modifier.size(
                                    width = if (wideMode) 11.dp else 9.dp,
                                    height = if (wideMode) 18.dp else 15.dp,
                                ),
                            ) {
                                val w = size.width + 2.dp.toPx()
                                val h = size.height
                                val triFill = Path().apply {
                                    moveTo(0f, h / 2f)
                                    lineTo(w, 0f)
                                    lineTo(w, h)
                                    close()
                                }
                                val triStroke = Path().apply {
                                    moveTo(w, 0f)
                                    lineTo(0f, h / 2f)
                                    lineTo(w, h)
                                }
                                drawPath(triFill, Color(0xFF15243A).copy(alpha = 0.86f))
                                drawPath(triFill, finishAccent.copy(alpha = 0.20f))
                                drawPath(
                                    triStroke,
                                    finishAccent,
                                    style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round),
                                )
                            }
                            CheckeredFinishFlagBadge(large = wideMode)
                        }
                    }

                    // Soft top edge fade so icons glide gently in/out; keep bottom car & spine crisp
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(14.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(bgColor.copy(alpha = 0.92f), Color.Transparent),
                                ),
                            ),
                    )

                    // Car arrow riding directly ON the vertical route spine + quantized next-event distance beside it
                    val scrolledAheadMeters = (
                        track.trackDpToDistanceMeters((viewBottomTrackDp / stretchScale).toDouble()) -
                            currentRouteDistanceMeters
                        ).coerceAtLeast(0.0)
                    val arrowSize = if (wideMode) 22.dp else 18.dp
                    val carCenterY = bottomAnchorY.dp
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = spineX - arrowSize / 2f, y = carCenterY - arrowSize / 2f)
                            .size(arrowSize)
                            .clickable(enabled = isScrolled) {
                                coroutineScope.launch {
                                    scrollOffsetDp.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                            },
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val arrowPath = Path().apply {
                                moveTo(w / 2f, h * 0.08f)
                                lineTo(w * 0.88f, h * 0.88f)
                                lineTo(w / 2f, h * 0.68f)
                                lineTo(w * 0.12f, h * 0.88f)
                                close()
                            }
                            drawPath(
                                path = arrowPath,
                                color = VeyoHudCyanGlow,
                            )
                            drawPath(
                                path = arrowPath,
                                color = Color(0xFFE0F2FE),
                                style = Stroke(
                                    width = 1.6.dp.toPx(),
                                    join = StrokeJoin.Round,
                                ),
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = bgColor.copy(alpha = 0.88f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = spineX + arrowSize / 2f + 4.dp, y = carCenterY - 10.dp)
                            .clickable(enabled = isScrolled) {
                                coroutineScope.launch {
                                    scrollOffsetDp.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                            },
                    ) {
                        Text(
                            text = if (isScrolled) {
                                "+${RouteBarPresentationPolicy.formatDistance(scrolledAheadMeters)}"
                            } else {
                                nearestUpcomingMeters?.let { RouteBarPresentationPolicy.formatDistance(it) } ?: "—"
                            },
                            fontSize = if (wideMode) 14.sp else 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            color = if (isScrolled) VeyoHudCyanGlow else Color.White,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }
    }
}

private enum class Set3NeonGlyph {
    FUEL,
    PARKING,
    REST_AREA,
    CAMPING,
    EV_CHARGING,
    RESTAURANT,
    SAVED_PLACE,
    TUNNEL,
    TOLL,
    CAR_TRAIN,
    TRAFFIC_HAZARD,
    TRAFFIC_QUEUE,
    ROAD_CLOSED,
    LANE_CLOSED,
    ROADWORKS,
    ICE_SNOW,
    RAIN_FLOOD,
    FOG,
    WIND,
    WAYPOINT,
}

@Composable
private fun Set3NeonGlyphCanvas(
    glyph: Set3NeonGlyph,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 64f
        val cx = size.width / 2f
        val cy = size.height / 2f
        val st = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val thin = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (glyph) {
            Set3NeonGlyph.WAYPOINT -> {
                // Crisp amber Set 3 neon waypoint flag + pole
                val poleX = cx - 10f * u
                drawLine(
                    color = accentColor,
                    start = Offset(poleX, cy + 20f * u),
                    end = Offset(poleX, cy - 18f * u),
                    strokeWidth = 3.2f * u,
                    cap = StrokeCap.Round,
                )
                val flagPath = Path().apply {
                    moveTo(poleX, cy - 17f * u)
                    lineTo(cx + 18f * u, cy - 6f * u)
                    lineTo(poleX, cy + 5f * u)
                    close()
                }
                drawPath(flagPath, accentColor.copy(alpha = 0.28f))
                drawPath(flagPath, accentColor, style = st)
                drawCircle(
                    color = accentColor,
                    radius = 3.5f * u,
                    center = Offset(poleX, cy + 20f * u),
                )
            }
            Set3NeonGlyph.PARKING -> {
                val xL = cx - 18f * u
                val yT = cy - 23f * u
                val yB = cy + 23f * u
                val stemW = 10.5f * u
                val stemR = xL + stemW
                val yMid = cy + 5f * u
                val outerR = (yMid - yT) / 2f
                val arcCx = cx + 4.5f * u
                val outerP = Path().apply {
                    moveTo(xL, yB)
                    lineTo(xL, yT)
                    lineTo(arcCx, yT)
                    arcTo(
                        rect = Rect(arcCx - outerR, yT, arcCx + outerR, yMid),
                        startAngleDegrees = -90f,
                        sweepAngleDegrees = 180f,
                        forceMoveTo = false,
                    )
                    lineTo(stemR, yMid)
                    lineTo(stemR, yB)
                    close()
                }
                val inset = 8.0f * u
                val inT = yT + inset
                val inB = yMid - inset
                val inR = (inB - inT) / 2f
                val innerD = Path().apply {
                    moveTo(stemR, inB)
                    lineTo(stemR, inT)
                    lineTo(arcCx, inT)
                    arcTo(
                        rect = Rect(arcCx - inR, inT, arcCx + inR, inB),
                        startAngleDegrees = -90f,
                        sweepAngleDegrees = 180f,
                        forceMoveTo = false,
                    )
                    close()
                }
                val pStroke = Stroke(
                    width = 1.8.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = PathEffect.cornerPathEffect(1.4f * u),
                )
                drawPath(outerP, accentColor, style = pStroke)
                drawPath(innerD, accentColor, style = pStroke)
            }
            Set3NeonGlyph.TOLL -> {
                drawCircle(accentColor, radius = 28f * u, center = Offset(cx, cy), style = thin)
                val euroCx = cx + 2.5f * u
                val er = 15.5f * u
                drawArc(
                    color = accentColor,
                    startAngle = 46f,
                    sweepAngle = 268f,
                    useCenter = false,
                    topLeft = Offset(euroCx - er, cy - er),
                    size = Size(er * 2f, er * 2f),
                    style = st,
                )
                drawLine(accentColor, Offset(cx - 16.5f * u, cy - 4.0f * u), Offset(cx + 6.0f * u, cy - 4.0f * u), st.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx - 16.5f * u, cy + 4.0f * u), Offset(cx + 3.2f * u, cy + 4.0f * u), st.width, StrokeCap.Round)
            }
            Set3NeonGlyph.TUNNEL -> {
                val outer = Path().apply {
                    moveTo(cx - 22f * u, cy + 20f * u)
                    lineTo(cx - 22f * u, cy - 2f * u)
                    cubicTo(cx - 22f * u, cy - 26f * u, cx + 22f * u, cy - 26f * u, cx + 22f * u, cy - 2f * u)
                    lineTo(cx + 22f * u, cy + 20f * u)
                }
                val inner = Path().apply {
                    moveTo(cx - 13f * u, cy + 20f * u)
                    lineTo(cx - 13f * u, cy + 2f * u)
                    cubicTo(cx - 13f * u, cy - 15f * u, cx + 13f * u, cy - 15f * u, cx + 13f * u, cy + 2f * u)
                    lineTo(cx + 13f * u, cy + 20f * u)
                }
                drawPath(outer, accentColor, style = st)
                drawPath(inner, accentColor, style = st)
                drawLine(accentColor, Offset(cx - 25f * u, cy + 20f * u), Offset(cx + 25f * u, cy + 20f * u), st.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx - 7.5f * u, cy + 20f * u), Offset(cx - 2.8f * u, cy + 3f * u), thin.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx + 7.5f * u, cy + 20f * u), Offset(cx + 2.8f * u, cy + 3f * u), thin.width, StrokeCap.Round)
            }
            Set3NeonGlyph.CAR_TRAIN -> {
                val body = Path().apply {
                    moveTo(cx - 26f * u, cy + 7f * u)
                    lineTo(cx - 26f * u, cy - 10f * u)
                    quadraticTo(cx - 26f * u, cy - 15f * u, cx - 20f * u, cy - 15f * u)
                    lineTo(cx + 7f * u, cy - 15f * u)
                    quadraticTo(cx + 15f * u, cy - 15f * u, cx + 20f * u, cy - 8f * u)
                    lineTo(cx + 27f * u, cy + 1f * u)
                    quadraticTo(cx + 29f * u, cy + 7f * u, cx + 22f * u, cy + 7f * u)
                    close()
                }
                drawPath(body, accentColor, style = st)
                drawRoundRect(accentColor, Offset(cx - 20f * u, cy - 10f * u), Size(10f * u, 7f * u), CornerRadius(1.5f * u), style = thin)
                drawRoundRect(accentColor, Offset(cx - 6f * u, cy - 10f * u), Size(10f * u, 7f * u), CornerRadius(1.5f * u), style = thin)
                val cab = Path().apply {
                    moveTo(cx + 7f * u, cy - 10f * u)
                    lineTo(cx + 14f * u, cy - 10f * u)
                    lineTo(cx + 20f * u, cy - 3f * u)
                    lineTo(cx + 7f * u, cy - 3f * u)
                    close()
                }
                drawPath(cab, accentColor, style = thin)
                drawLine(accentColor, Offset(cx - 25f * u, cy + 1.5f * u), Offset(cx + 25f * u, cy + 1.5f * u), thin.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx - 28f * u, cy + 14f * u), Offset(cx + 28f * u, cy + 14f * u), st.width, StrokeCap.Round)
                drawCircle(accentColor, radius = 2.4f * u, center = Offset(cx - 15f * u, cy + 10.5f * u), style = thin)
                drawCircle(accentColor, radius = 2.4f * u, center = Offset(cx + 13f * u, cy + 10.5f * u), style = thin)
            }
            Set3NeonGlyph.TRAFFIC_HAZARD -> {
                val tri = Path().apply {
                    moveTo(cx, cy - 22f * u)
                    lineTo(cx + 23f * u, cy + 17f * u)
                    lineTo(cx - 23f * u, cy + 17f * u)
                    close()
                }
                drawPath(
                    tri,
                    accentColor,
                    style = Stroke(
                        width = 2.0.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.cornerPathEffect(3.5f * u),
                    ),
                )
                drawLine(accentColor, Offset(cx, cy - 7f * u), Offset(cx, cy + 5.5f * u), st.width, StrokeCap.Round)
                drawCircle(accentColor, radius = 2.6f * u, center = Offset(cx, cy + 11.5f * u))
            }
            Set3NeonGlyph.ROAD_CLOSED -> {
                drawRoundRect(
                    accentColor,
                    Offset(cx - 20f * u, cy - 5.5f * u),
                    Size(40f * u, 11f * u),
                    CornerRadius(3.5f * u),
                    style = st,
                )
            }
            Set3NeonGlyph.LANE_CLOSED -> {
                drawLine(accentColor, Offset(cx - 13f * u, cy - 21f * u), Offset(cx - 13f * u, cy + 21f * u), st.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx, cy - 19f * u), Offset(cx, cy - 10f * u), thin.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx, cy - 4f * u), Offset(cx, cy + 5f * u), thin.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx, cy + 12f * u), Offset(cx, cy + 20f * u), thin.width, StrokeCap.Round)
                val merge = Path().apply {
                    moveTo(cx + 13f * u, cy + 21f * u)
                    lineTo(cx + 13f * u, cy + 6f * u)
                    quadraticTo(cx + 13f * u, cy - 3f * u, cx + 2f * u, cy - 9f * u)
                }
                drawPath(merge, accentColor, style = st)
                drawLine(accentColor, Offset(cx + 7f * u, cy - 20f * u), Offset(cx + 19f * u, cy - 8f * u), st.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx + 19f * u, cy - 20f * u), Offset(cx + 7f * u, cy - 8f * u), st.width, StrokeCap.Round)
            }
            Set3NeonGlyph.ROADWORKS -> {
                val cone = Path().apply {
                    moveTo(cx - 5f * u, cy - 20f * u)
                    lineTo(cx + 5f * u, cy - 20f * u)
                    lineTo(cx + 15f * u, cy + 17f * u)
                    lineTo(cx - 15f * u, cy + 17f * u)
                    close()
                }
                drawPath(cone, accentColor, style = st)
                drawLine(accentColor, Offset(cx - 21f * u, cy + 17f * u), Offset(cx + 21f * u, cy + 17f * u), st.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx - 8f * u, cy - 7f * u), Offset(cx + 8f * u, cy - 7f * u), thin.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx - 11f * u, cy + 3f * u), Offset(cx + 11f * u, cy + 3f * u), thin.width, StrokeCap.Round)
            }
            Set3NeonGlyph.TRAFFIC_QUEUE -> {
                val backCar = Path().apply {
                    moveTo(cx - 11f * u, cy - 10f * u)
                    lineTo(cx - 5f * u, cy - 19f * u)
                    lineTo(cx + 13f * u, cy - 19f * u)
                    lineTo(cx + 19f * u, cy - 10f * u)
                    lineTo(cx + 22f * u, cy - 10f * u)
                    lineTo(cx + 22f * u, cy - 2f * u)
                }
                drawPath(backCar, accentColor, style = thin)
                drawLine(accentColor, Offset(cx - 9f * u, cy - 10f * u), Offset(cx + 18f * u, cy - 10f * u), thin.width, StrokeCap.Round)
                val frontCar = Path().apply {
                    moveTo(cx - 19f * u, cy + 4f * u)
                    lineTo(cx - 12f * u, cy - 5f * u)
                    lineTo(cx + 7f * u, cy - 5f * u)
                    lineTo(cx + 13f * u, cy + 4f * u)
                    lineTo(cx + 18f * u, cy + 4f * u)
                    lineTo(cx + 18f * u, cy + 15f * u)
                    lineTo(cx - 22f * u, cy + 15f * u)
                    lineTo(cx - 22f * u, cy + 4f * u)
                    close()
                }
                drawPath(frontCar, accentColor, style = st)
                drawLine(accentColor, Offset(cx - 18f * u, cy + 4f * u), Offset(cx + 12f * u, cy + 4f * u), thin.width, StrokeCap.Round)
                drawCircle(accentColor, radius = 3.5f * u, center = Offset(cx - 13f * u, cy + 16f * u), style = thin)
                drawCircle(accentColor, radius = 3.5f * u, center = Offset(cx + 7f * u, cy + 16f * u), style = thin)
            }
            Set3NeonGlyph.ICE_SNOW -> {
                val armR = 22f * u
                val branchR = 12.5f * u
                val twigLen = 6f * u
                for (i in 0 until 6) {
                    val angle = Math.toRadians((i * 60).toDouble())
                    val cos = kotlin.math.cos(angle).toFloat()
                    val sin = kotlin.math.sin(angle).toFloat()
                    drawLine(accentColor, Offset(cx, cy), Offset(cx + cos * armR, cy + sin * armR), thin.width, StrokeCap.Round)
                    val bx = cx + cos * branchR
                    val by = cy + sin * branchR
                    val a1 = Math.toRadians((i * 60 + 48).toDouble())
                    val a2 = Math.toRadians((i * 60 - 48).toDouble())
                    drawLine(
                        accentColor,
                        Offset(bx, by),
                        Offset(bx + kotlin.math.cos(a1).toFloat() * twigLen, by + kotlin.math.sin(a1).toFloat() * twigLen),
                        thin.width,
                        StrokeCap.Round,
                    )
                    drawLine(
                        accentColor,
                        Offset(bx, by),
                        Offset(bx + kotlin.math.cos(a2).toFloat() * twigLen, by + kotlin.math.sin(a2).toFloat() * twigLen),
                        thin.width,
                        StrokeCap.Round,
                    )
                }
            }
            Set3NeonGlyph.RAIN_FLOOD -> {
                val cloud = Path().apply {
                    moveTo(cx - 15f * u, cy + 2f * u)
                    quadraticTo(cx - 24f * u, cy + 2f * u, cx - 22f * u, cy - 8f * u)
                    quadraticTo(cx - 19f * u, cy - 15f * u, cx - 9f * u, cy - 14f * u)
                    quadraticTo(cx - 2f * u, cy - 25f * u, cx + 10f * u, cy - 16f * u)
                    quadraticTo(cx + 21f * u, cy - 15f * u, cx + 21f * u, cy - 5f * u)
                    quadraticTo(cx + 22f * u, cy + 2f * u, cx + 13f * u, cy + 2f * u)
                    close()
                }
                drawPath(cloud, accentColor, style = st)
                drawLine(accentColor, Offset(cx - 11f * u, cy + 10f * u), Offset(cx - 15f * u, cy + 20f * u), thin.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx + 1f * u, cy + 10f * u), Offset(cx - 3f * u, cy + 20f * u), thin.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx + 13f * u, cy + 10f * u), Offset(cx + 9f * u, cy + 20f * u), thin.width, StrokeCap.Round)
            }
            Set3NeonGlyph.FOG -> {
                for (dy in listOf(-11f, 0f, 11f)) {
                    val fog = Path().apply {
                        moveTo(cx - 21f * u, cy + dy * u)
                        cubicTo(cx - 9f * u, cy + (dy - 4.5f) * u, cx + 9f * u, cy + (dy + 4.5f) * u, cx + 21f * u, cy + dy * u)
                    }
                    drawPath(fog, accentColor, style = st)
                }
            }
            Set3NeonGlyph.WIND -> {
                val g1 = Path().apply {
                    moveTo(cx - 22f * u, cy - 5f * u)
                    lineTo(cx + 8f * u, cy - 5f * u)
                    cubicTo(cx + 20f * u, cy - 5f * u, cx + 21f * u, cy - 19f * u, cx + 10f * u, cy - 18f * u)
                }
                val g2 = Path().apply {
                    moveTo(cx - 18f * u, cy + 6f * u)
                    lineTo(cx + 11f * u, cy + 6f * u)
                    cubicTo(cx + 23f * u, cy + 6f * u, cx + 22f * u, cy + 19f * u, cx + 11f * u, cy + 18f * u)
                }
                drawPath(g1, accentColor, style = st)
                drawPath(g2, accentColor, style = st)
            }
            Set3NeonGlyph.FUEL -> {
                drawRoundRect(accentColor, Offset(cx - 19f * u, cy - 21f * u), Size(24f * u, 43f * u), CornerRadius(3.5f * u), style = st)
                drawLine(accentColor, Offset(cx - 24f * u, cy + 22f * u), Offset(cx + 10f * u, cy + 22f * u), st.width, StrokeCap.Round)
                drawRoundRect(accentColor, Offset(cx - 13f * u, cy - 15f * u), Size(12f * u, 11f * u), CornerRadius(2f * u), style = thin)
                val hose = Path().apply {
                    moveTo(cx + 5f * u, cy - 7f * u)
                    lineTo(cx + 16f * u, cy - 7f * u)
                    lineTo(cx + 16f * u, cy + 14f * u)
                    quadraticTo(cx + 16f * u, cy + 19f * u, cx + 11f * u, cy + 19f * u)
                    lineTo(cx + 5f * u, cy + 19f * u)
                }
                drawPath(hose, accentColor, style = st)
                drawLine(accentColor, Offset(cx + 12f * u, cy - 17f * u), Offset(cx + 21f * u, cy - 10f * u), st.width, StrokeCap.Round)
            }
            Set3NeonGlyph.REST_AREA -> {
                val tx = cx - 15f * u
                val pine = Path().apply {
                    moveTo(tx, cy - 23f * u)
                    lineTo(tx + 9f * u, cy - 10f * u)
                    lineTo(tx + 4.5f * u, cy - 10f * u)
                    lineTo(tx + 12f * u, cy + 1f * u)
                    lineTo(tx + 6.5f * u, cy + 1f * u)
                    lineTo(tx + 14.5f * u, cy + 13f * u)
                    lineTo(tx - 14.5f * u, cy + 13f * u)
                    lineTo(tx - 6.5f * u, cy + 1f * u)
                    lineTo(tx - 12f * u, cy + 1f * u)
                    lineTo(tx - 4.5f * u, cy - 10f * u)
                    lineTo(tx - 9f * u, cy - 10f * u)
                    close()
                }
                drawPath(pine, accentColor, style = thin)
                drawLine(accentColor, Offset(tx, cy + 13f * u), Offset(tx, cy + 21f * u), thin.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx + 4f * u, cy + 1f * u), Offset(cx + 25f * u, cy + 1f * u), thin.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx + 4f * u, cy + 7f * u), Offset(cx + 25f * u, cy + 7f * u), thin.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx + 2f * u, cy + 13f * u), Offset(cx + 27f * u, cy + 13f * u), thin.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx + 6f * u, cy + 1f * u), Offset(cx + 6f * u, cy + 21f * u), thin.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx + 23f * u, cy + 1f * u), Offset(cx + 23f * u, cy + 21f * u), thin.width, StrokeCap.Round)
            }
            Set3NeonGlyph.CAMPING -> {
                val tent = Path().apply {
                    moveTo(cx - 8f * u, cy - 17f * u)
                    lineTo(cx + 12f * u, cy + 17f * u)
                    lineTo(cx - 27f * u, cy + 17f * u)
                    close()
                }
                val door = Path().apply {
                    moveTo(cx - 15f * u, cy + 17f * u)
                    lineTo(cx - 8f * u, cy + 2f * u)
                    lineTo(cx - 1f * u, cy + 17f * u)
                }
                drawPath(tent, accentColor, style = thin)
                drawPath(door, accentColor, style = thin)
                drawLine(accentColor, Offset(cx - 12f * u, cy - 23f * u), Offset(cx - 4f * u, cy - 13f * u), thin.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx - 4f * u, cy - 23f * u), Offset(cx - 12f * u, cy - 13f * u), thin.width, StrokeCap.Round)
                val flame = Path().apply {
                    moveTo(cx + 20f * u, cy - 9f * u)
                    quadraticTo(cx + 27f * u, cy + 1f * u, cx + 20f * u, cy + 8f * u)
                    quadraticTo(cx + 13f * u, cy + 1f * u, cx + 20f * u, cy - 9f * u)
                    close()
                }
                drawPath(flame, accentColor, style = thin)
                drawLine(accentColor, Offset(cx + 14f * u, cy + 14f * u), Offset(cx + 26f * u, cy + 18f * u), thin.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx + 26f * u, cy + 14f * u), Offset(cx + 14f * u, cy + 18f * u), thin.width, StrokeCap.Round)
            }
            Set3NeonGlyph.EV_CHARGING -> {
                val bolt = Path().apply {
                    moveTo(cx + 5f * u, cy - 24f * u)
                    lineTo(cx - 14f * u, cy + 2f * u)
                    lineTo(cx - 1f * u, cy + 2f * u)
                    lineTo(cx - 6f * u, cy + 24f * u)
                    lineTo(cx + 14f * u, cy - 2f * u)
                    lineTo(cx + 1f * u, cy - 2f * u)
                    close()
                }
                drawPath(bolt, accentColor, style = st)
            }
            Set3NeonGlyph.RESTAURANT -> {
                val fork = Path().apply {
                    moveTo(cx - 18f * u, cy - 21f * u)
                    lineTo(cx - 18f * u, cy - 7f * u)
                    quadraticTo(cx - 18f * u, cy - 2f * u, cx - 14f * u, cy - 1.5f * u)
                    lineTo(cx - 14f * u, cy + 20f * u)
                    quadraticTo(cx - 14f * u, cy + 22.5f * u, cx - 11.5f * u, cy + 22.5f * u)
                    quadraticTo(cx - 9f * u, cy + 22.5f * u, cx - 9f * u, cy + 20f * u)
                    lineTo(cx - 9f * u, cy - 1.5f * u)
                    quadraticTo(cx - 5f * u, cy - 2f * u, cx - 5f * u, cy - 7f * u)
                    lineTo(cx - 5f * u, cy - 21f * u)
                }
                drawPath(fork, accentColor, style = thin)
                drawLine(accentColor, Offset(cx - 13.7f * u, cy - 21f * u), Offset(cx - 13.7f * u, cy - 9f * u), thin.width, StrokeCap.Round)
                drawLine(accentColor, Offset(cx - 9.3f * u, cy - 21f * u), Offset(cx - 9.3f * u, cy - 9f * u), thin.width, StrokeCap.Round)
                val knife = Path().apply {
                    moveTo(cx + 9f * u, cy + 20f * u)
                    lineTo(cx + 9f * u, cy - 21f * u)
                    quadraticTo(cx + 19.5f * u, cy - 13f * u, cx + 18.5f * u, cy - 3f * u)
                    quadraticTo(cx + 18f * u, cy + 1f * u, cx + 14f * u, cy + 1.5f * u)
                    lineTo(cx + 14f * u, cy + 20f * u)
                    quadraticTo(cx + 14f * u, cy + 22.5f * u, cx + 11.5f * u, cy + 22.5f * u)
                    quadraticTo(cx + 9f * u, cy + 22.5f * u, cx + 9f * u, cy + 20f * u)
                    close()
                }
                drawPath(knife, accentColor, style = thin)
            }
            Set3NeonGlyph.SAVED_PLACE -> {
                val starCy = cy + 1.6f * u
                val outerR = 23f * u
                val innerR = 10f * u
                val star = Path()
                for (i in 0 until 10) {
                    val angleRad = Math.toRadians((-90 + i * 36).toDouble())
                    val rad = if (i % 2 == 0) outerR else innerR
                    val x = cx + (kotlin.math.cos(angleRad) * rad).toFloat()
                    val y = starCy + (kotlin.math.sin(angleRad) * rad).toFloat()
                    if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
                }
                star.close()
                drawPath(
                    star,
                    accentColor,
                    style = Stroke(
                        width = 1.9.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.cornerPathEffect(2.8f * u),
                    ),
                )
            }
        }
    }
}

@Composable
private fun CheckeredFinishFlagBadge(large: Boolean) {
    val sz = if (large) 42.dp else 36.dp
    val accent = Color(0xFFE2E8F0)
    Surface(
        shape = CircleShape,
        color = Color(0xFF15243A).copy(alpha = 0.78f),
        border = BorderStroke(1.8.dp, accent),
        shadowElevation = 4.dp,
        modifier = Modifier
            .size(sz)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.34f), Color.Transparent),
                        radius = size.minDimension * 0.64f,
                    ),
                    radius = size.minDimension * 0.64f,
                )
            },
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .background(accent.copy(alpha = 0.14f))
                .padding(if (large) 8.dp else 7.dp),
        ) {
            val w = size.width
            val h = size.height
            val poleX = w * 0.16f
            drawLine(
                color = accent,
                start = Offset(poleX, h * 0.10f),
                end = Offset(poleX, h * 0.94f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            val cols = 4
            val rows = 3
            val flagStartX = poleX + 1.5.dp.toPx()
            val flagW = w * 0.74f
            val flagH = h * 0.56f
            val cellW = flagW / cols
            val cellH = flagH / rows
            fun waveY(colFraction: Float): Float =
                (kotlin.math.sin(colFraction * Math.PI * 1.45) * h * 0.06).toFloat()

            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    if ((r + c) % 2 == 0) {
                        val f0 = c.toFloat() / cols
                        val f1 = (c + 1).toFloat() / cols
                        val x0 = flagStartX + c * cellW
                        val x1 = x0 + cellW
                        val y0Top = h * 0.14f + r * cellH + waveY(f0)
                        val y1Top = h * 0.14f + r * cellH + waveY(f1)
                        val cell = Path().apply {
                            moveTo(x0, y0Top)
                            lineTo(x1, y1Top)
                            lineTo(x1, y1Top + cellH)
                            lineTo(x0, y0Top + cellH)
                            close()
                        }
                        drawPath(cell, accent)
                    }
                }
            }
            val outline = Path().apply {
                moveTo(flagStartX, h * 0.14f + waveY(0f))
                for (i in 1..8) {
                    val f = i / 8f
                    lineTo(flagStartX + flagW * f, h * 0.14f + waveY(f))
                }
                for (i in 8 downTo 0) {
                    val f = i / 8f
                    lineTo(flagStartX + flagW * f, h * 0.14f + flagH + waveY(f))
                }
                close()
            }
            drawPath(outline, accent, style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round))
        }
    }
}

private fun hazardAccentColor(kind: TrafficHazardKind): Color = when (kind) {
    TrafficHazardKind.ROAD_CLOSED,
    TrafficHazardKind.HEAVY_TRAFFIC,
    TrafficHazardKind.ACCIDENT,
    -> Color(0xFFF87171)
    TrafficHazardKind.LANE_CLOSED,
    TrafficHazardKind.ROADWORKS,
    TrafficHazardKind.MODERATE_TRAFFIC,
    TrafficHazardKind.DANGEROUS_CONDITIONS,
    -> Color(0xFFFB923C)
    TrafficHazardKind.ICE_SNOW,
    TrafficHazardKind.RAIN_FLOOD,
    -> Color(0xFF38BDF8)
    TrafficHazardKind.FOG -> Color(0xFFCBD5E1)
    TrafficHazardKind.WIND -> Color(0xFF7DD3FC)
    TrafficHazardKind.LIGHT_TRAFFIC -> Color(0xFFFACC15)
}

private fun hazardGlyph(kind: TrafficHazardKind): Set3NeonGlyph = when (kind) {
    TrafficHazardKind.ROAD_CLOSED -> Set3NeonGlyph.ROAD_CLOSED
    TrafficHazardKind.LANE_CLOSED -> Set3NeonGlyph.LANE_CLOSED
    TrafficHazardKind.ROADWORKS -> Set3NeonGlyph.ROADWORKS
    TrafficHazardKind.HEAVY_TRAFFIC,
    TrafficHazardKind.MODERATE_TRAFFIC,
    TrafficHazardKind.LIGHT_TRAFFIC,
    -> Set3NeonGlyph.TRAFFIC_QUEUE
    TrafficHazardKind.ACCIDENT,
    TrafficHazardKind.DANGEROUS_CONDITIONS,
    -> Set3NeonGlyph.TRAFFIC_HAZARD
    TrafficHazardKind.ICE_SNOW -> Set3NeonGlyph.ICE_SNOW
    TrafficHazardKind.RAIN_FLOOD -> Set3NeonGlyph.RAIN_FLOOD
    TrafficHazardKind.FOG -> Set3NeonGlyph.FOG
    TrafficHazardKind.WIND -> Set3NeonGlyph.WIND
}

private fun corridorAccentColor(type: CorridorItemType): Color = when (type) {
    CorridorItemType.FUEL -> Color(0xFF38BDF8)
    CorridorItemType.PARKING -> Color(0xFF38BDF8)
    CorridorItemType.TOLL -> Color(0xFFFBBF24)
    CorridorItemType.TUNNEL -> Color(0xFFCBD5E1)
    CorridorItemType.CAR_TRAIN -> Color(0xFF818CF8)
    CorridorItemType.FERRY -> Color(0xFF38BDF8)
    CorridorItemType.TRAFFIC -> Color(0xFFF87171)
    CorridorItemType.CLOSED_LANE -> Color(0xFFF87171)
    CorridorItemType.DIVERSION -> Color(0xFF34D399)
    CorridorItemType.BORDER -> Color(0xFF7DD3FC)
    CorridorItemType.WAYPOINT -> Color(0xFFF59E0B)
}

@Composable
private fun TomTomCorridorBadge(
    item: CorridorTimelineItem,
    isSelected: Boolean,
    large: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val fromCode = item.fromCountryCode
    val toCode = item.toCountryCode
    if (item.type == CorridorItemType.WAYPOINT) {
        val stopNumber = item.details?.filter { it.isDigit() }?.takeIf { it.isNotBlank() } ?: "1"
        val badgeSize = if (large) 42.dp else 36.dp
        val amber = Color(0xFFF59E0B)
        val borderColor = if (isSelected) Color(0xFF38BDF8) else amber
        Surface(
            shape = CircleShape,
            color = Color(0xFF15243A).copy(alpha = 0.82f),
            border = BorderStroke(if (isSelected) 2.4.dp else 1.8.dp, borderColor),
            shadowElevation = 4.dp,
            modifier = modifier
                .size(badgeSize)
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(amber.copy(alpha = 0.36f), Color.Transparent),
                            radius = size.minDimension * 0.66f,
                        ),
                        radius = size.minDimension * 0.66f,
                    )
                },
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(amber.copy(alpha = 0.16f)),
            ) {
                Canvas(modifier = Modifier.size(if (large) 30.dp else 25.dp)) {
                    val cx = size.width / 2f
                    val headCy = size.height * 0.40f
                    val r = size.minDimension * 0.30f
                    val tipY = size.height * 0.90f
                    val pinPath = Path().apply {
                        moveTo(cx, tipY)
                        cubicTo(cx - r * 0.46f, headCy + r * 1.15f, cx - r, headCy + r * 0.52f, cx - r, headCy)
                        arcTo(
                            rect = androidx.compose.ui.geometry.Rect(
                                left = cx - r,
                                top = headCy - r,
                                right = cx + r,
                                bottom = headCy + r,
                            ),
                            startAngleDegrees = 180f,
                            sweepAngleDegrees = 180f,
                            forceMoveTo = false,
                        )
                        cubicTo(cx + r, headCy + r * 0.52f, cx + r * 0.46f, headCy + r * 1.15f, cx, tipY)
                        close()
                    }
                    drawPath(pinPath, amber.copy(alpha = 0.30f))
                    drawPath(pinPath, amber, style = Stroke(width = 1.9.dp.toPx(), join = StrokeJoin.Round))
                }
                Text(
                    text = stopNumber,
                    fontSize = if (large) 13.sp else 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFFEF3C7),
                    maxLines = 1,
                    modifier = Modifier.offset(y = if (large) (-3).dp else (-2.5).dp),
                )
            }
        }
        return
    }
    if (item.type == CorridorItemType.BORDER && fromCode != null && toCode != null) {
        val placement = BorderCrossingOrientation.forRouteBar(fromCode, toCode)
        val capsuleWidth = if (large) 42.dp else 36.dp
        val capsuleHeight = if (large) 70.dp else 60.dp
        val cornerRadius = capsuleWidth / 2f
        val borderColor = if (isSelected) Color(0xFF38BDF8) else Color(0xFF7DD3FC)
        Surface(
            shape = RoundedCornerShape(cornerRadius),
            color = Color(0xFF15243A).copy(alpha = 0.78f),
            border = BorderStroke(if (isSelected) 2.4.dp else 1.8.dp, borderColor),
            shadowElevation = 4.dp,
            modifier = modifier
                .size(width = capsuleWidth, height = capsuleHeight)
                .drawBehind {
                    val glowPad = 4.dp.toPx()
                    val cornerPx = cornerRadius.toPx() + glowPad
                    drawRoundRect(
                        color = borderColor.copy(alpha = 0.24f),
                        topLeft = Offset(-glowPad, -glowPad),
                        size = Size(size.width + glowPad * 2f, size.height + glowPad * 2f),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                    )
                },
        ) {
            Column(
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF7DD3FC).copy(alpha = 0.14f)),
            ) {
                Text(
                    text = countryFlagEmoji(placement.firstCountryCode),
                    fontSize = if (large) 16.sp else 13.sp,
                    lineHeight = if (large) 17.sp else 14.sp,
                )
                Text(
                    text = placement.firstCountryCode,
                    fontSize = if (large) 9.sp else 8.sp,
                    lineHeight = if (large) 10.sp else 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE2E8F0),
                )
                HorizontalDivider(
                    color = Color(0xFF94A3B8).copy(alpha = 0.50f),
                    modifier = Modifier
                        .padding(vertical = 2.dp)
                        .width(if (large) 26.dp else 22.dp),
                )
                Text(
                    text = countryFlagEmoji(placement.secondCountryCode),
                    fontSize = if (large) 16.sp else 13.sp,
                    lineHeight = if (large) 17.sp else 14.sp,
                )
                Text(
                    text = placement.secondCountryCode,
                    fontSize = if (large) 9.sp else 8.sp,
                    lineHeight = if (large) 10.sp else 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE2E8F0),
                )
            }
        }
        return
    }

    val (glyph, accentColor) = when {
        item.hazardKind != null -> hazardGlyph(item.hazardKind!!) to hazardAccentColor(item.hazardKind!!)
        else -> when (item.type) {
            CorridorItemType.FUEL -> Set3NeonGlyph.FUEL to Color(0xFF38BDF8)
            CorridorItemType.PARKING -> Set3NeonGlyph.PARKING to Color(0xFF38BDF8)
            CorridorItemType.TOLL -> Set3NeonGlyph.TOLL to Color(0xFFFBBF24)
            CorridorItemType.TUNNEL -> Set3NeonGlyph.TUNNEL to Color(0xFFCBD5E1)
            CorridorItemType.CAR_TRAIN -> Set3NeonGlyph.CAR_TRAIN to Color(0xFF818CF8)
            CorridorItemType.FERRY -> null to Color(0xFF38BDF8)
            CorridorItemType.TRAFFIC -> Set3NeonGlyph.TRAFFIC_QUEUE to Color(0xFFF87171)
            CorridorItemType.CLOSED_LANE -> Set3NeonGlyph.ROAD_CLOSED to Color(0xFFF87171)
            CorridorItemType.DIVERSION -> null to Color(0xFF34D399)
            CorridorItemType.BORDER -> null to Color(0xFF7DD3FC)
            CorridorItemType.WAYPOINT -> Set3NeonGlyph.WAYPOINT to Color(0xFFF59E0B)
        }
    }

    val badgeSize = if (large) 42.dp else 36.dp
    Surface(
        shape = CircleShape,
        color = Color(0xFF15243A).copy(alpha = 0.78f),
        border = BorderStroke(if (isSelected) 2.4.dp else 1.8.dp, if (isSelected) Color(0xFF38BDF8) else accentColor),
        shadowElevation = 4.dp,
        modifier = modifier
            .size(badgeSize)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = 0.34f), Color.Transparent),
                        radius = size.minDimension * 0.64f,
                    ),
                    radius = size.minDimension * 0.64f,
                )
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(accentColor.copy(alpha = 0.16f)),
        ) {
            if (glyph != null) {
                Set3NeonGlyphCanvas(
                    glyph = glyph,
                    accentColor = accentColor,
                    modifier = Modifier.size(if (large) 28.dp else 24.dp),
                )
            } else {
                val fallbackIcon = when (item.type) {
                    CorridorItemType.FERRY -> Icons.Outlined.DirectionsBoat
                    CorridorItemType.DIVERSION -> Icons.AutoMirrored.Filled.AltRoute
                    else -> Icons.Outlined.Public
                }
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = item.label,
                    tint = accentColor,
                    modifier = Modifier.size(if (large) 22.dp else 18.dp),
                )
            }
        }
    }
}

@Composable
private fun TrafficIncidentDetailCard(
    incident: TrafficIncident,
    hasActiveRoute: Boolean,
    onAvoid: () -> Unit,
    onDismiss: () -> Unit,
) {
    val hazardKind = incident.resolvedHazardKind
    val accentColor = hazardAccentColor(hazardKind)
    val categoryTitle = incident.categoryLabel ?: when (incident.severity) {
        TrafficSeverity.CLOSED -> "Road Closed"
        TrafficSeverity.SEVERE -> "Severe Traffic"
        TrafficSeverity.MODERATE -> "Traffic Delay"
        TrafficSeverity.LOW -> "Minor Traffic"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.5.dp, accentColor),
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor,
                        contentColor = if (incident.severity == TrafficSeverity.LOW) Color.Black else Color.White,
                    ) {
                        Text(
                            text = categoryTitle,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    if (incident.delaySeconds >= 60L) {
                        Text(
                            text = "+${incident.delaySeconds / 60L} min",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = accentColor,
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close incident")
                }
            }

            Text(
                text = incident.description,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
            )

            val meta = buildList {
                if (incident.lengthMeters > 0.0) add("Stretch ${formatDistance(incident.lengthMeters)}")
                incident.routeDistanceMeters?.let { add("At ${formatDistance(it)} along route") }
                if (incident.isPersistentHazard) add("Persistent hazard / closure")
            }.joinToString(" • ")
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (hasActiveRoute) {
                Button(
                    onClick = onAvoid,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFDC2626),
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (incident.severity == TrafficSeverity.CLOSED) "Avoid closure" else "Avoid this incident",
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun CorridorEventDetailCard(
    item: CorridorTimelineItem,
    distanceAheadMeters: Double,
    openedFromOverview: Boolean,
    onAvoidSection: () -> Unit,
    onBackToOverview: () -> Unit,
    onAddStop: () -> Unit,
    onDismiss: () -> Unit,
) {
    val canAddAsStop = item.type == CorridorItemType.FUEL || item.type == CorridorItemType.PARKING
    val canAvoidThisSection = item.type.isAvoidableSection
    val avoidButtonLabel = when (item.type) {
        CorridorItemType.TOLL -> "Avoid this toll"
        CorridorItemType.CAR_TRAIN -> "Avoid this car train"
        CorridorItemType.FERRY -> "Avoid this ferry"
        CorridorItemType.TUNNEL -> "Avoid this tunnel"
        CorridorItemType.TRAFFIC -> "Avoid traffic"
        CorridorItemType.CLOSED_LANE -> "Avoid closure"
        else -> "Avoid section"
    }
    val fromCode = item.fromCountryCode
    val toCode = item.toCountryCode
    val titlePrefix = if (item.type == CorridorItemType.BORDER && fromCode != null && toCode != null) {
        "${countryFlagEmoji(fromCode)} → ${countryFlagEmoji(toCode)} "
    } else {
        ""
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$titlePrefix${item.label}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val extra = buildList {
                        add("${formatDistance(distanceAheadMeters)} ahead")
                        if (item.lengthMeters > 0.0) add("Length ${formatDistance(item.lengthMeters)}")
                        item.details?.let { add(it) }
                    }.joinToString(" • ")
                    Text(
                        text = extra,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (canAddAsStop) {
                    OutlinedButton(onClick = onAddStop) {
                        Text("Add stop")
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close event")
                }
            }

            if (canAvoidThisSection || openedFromOverview) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (canAvoidThisSection) {
                        Button(
                            onClick = onAvoidSection,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFDC2626),
                                contentColor = Color.White,
                            ),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(avoidButtonLabel, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (openedFromOverview) {
                        OutlinedButton(onClick = onBackToOverview) {
                            Text("Route list")
                        }
                    }
                }
            }
        }
    }
}

private fun countryFlagEmoji(iso2: String): String {
    val upper = iso2.uppercase()
    if (upper.length != 2) return upper
    val first = Character.toChars(0x1F1E6 + (upper[0] - 'A'))
    val second = Character.toChars(0x1F1E6 + (upper[1] - 'A'))
    return String(first) + String(second)
}

private fun formatShortKm(meters: Double): String =
    if (meters >= 100_000.0) {
        String.format(Locale.US, "%.0fkm", meters / 1_000.0)
    } else if (meters >= 1_000.0) {
        String.format(Locale.US, "%.1fkm", meters / 1_000.0)
    } else {
        "${meters.toInt()}m"
    }

@Composable
private fun PoiSemanticBadge(
    category: PoiCategory,
    sizeDp: Int = 44,
) {
    val (glyph, accentColor) = when (category) {
        PoiCategory.PARKING -> Set3NeonGlyph.PARKING to Color(0xFF38BDF8)
        PoiCategory.FUEL -> Set3NeonGlyph.FUEL to Color(0xFF38BDF8)
        PoiCategory.REST_AREA -> Set3NeonGlyph.REST_AREA to Color(0xFF34D399)
        PoiCategory.RESTAURANT -> Set3NeonGlyph.RESTAURANT to Color(0xFFC4B5FD)
        PoiCategory.CAMPING -> Set3NeonGlyph.CAMPING to Color(0xFF4ADE80)
        PoiCategory.EV_CHARGING -> Set3NeonGlyph.EV_CHARGING to Color(0xFF22D3EE)
        PoiCategory.CITY_CENTER -> null to Color(0xFF94A3B8)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp.dp)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = 0.34f), Color.Transparent),
                        radius = size.minDimension * 0.64f,
                    ),
                    radius = size.minDimension * 0.64f,
                )
            }
            .clip(CircleShape)
            .background(Color(0xFF15243A).copy(alpha = 0.78f))
            .background(accentColor.copy(alpha = 0.16f))
            .border(1.8.dp, accentColor, CircleShape),
    ) {
        if (glyph != null) {
            Set3NeonGlyphCanvas(
                glyph = glyph,
                accentColor = accentColor,
                modifier = Modifier.size((sizeDp * 0.66f).dp),
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.LocationCity,
                contentDescription = category.name,
                tint = accentColor,
                modifier = Modifier.size((sizeDp * 0.54f).dp),
            )
        }
    }
}

private fun poiCategoryDisplayName(category: PoiCategory): String = when (category) {
    PoiCategory.PARKING -> "Parking"
    PoiCategory.FUEL -> "Fuel Station"
    PoiCategory.REST_AREA -> "Highway Rest Area"
    PoiCategory.RESTAURANT -> "Restaurant"
    PoiCategory.CAMPING -> "Camping / Stellplatz"
    PoiCategory.EV_CHARGING -> "EV Charging"
    PoiCategory.CITY_CENTER -> "Place / Town"
}

@Composable
private fun MapTapActionMenu(
    hasActiveRoute: Boolean,
    tappedPoint: com.veyo.nav.domain.model.GeoPoint,
    tappedLabel: String? = null,
    tappedPoi: Poi? = null,
    tappedSavedPlace: SavedPlace? = null,
    distanceFromVehicleMeters: Double? = null,
    onRouteHere: () -> Unit,
    onSetAsStart: () -> Unit,
    onAddStop: () -> Unit,
    onExtendDestination: () -> Unit,
    onSavePosition: () -> Unit = {},
    onRenameSavedPlace: (SavedPlace) -> Unit = {},
    onDeleteSavedPlace: (SavedPlace) -> Unit = {},
    onDismiss: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = VeyoHudGlassBg,
        contentColor = Color(0xFFE2E8F0),
        border = BorderStroke(
            1.2.dp,
            if (tappedSavedPlace != null) VeyoHudAmberGlow.copy(alpha = 0.72f) else VeyoHudCyanGlow.copy(alpha = 0.45f),
        ),
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (tappedSavedPlace != null) {
                    val amber = Color(0xFFFBBF24)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .drawBehind {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(amber.copy(alpha = 0.34f), Color.Transparent),
                                        radius = size.minDimension * 0.64f,
                                    ),
                                    radius = size.minDimension * 0.64f,
                                )
                            }
                            .clip(CircleShape)
                            .background(Color(0xFF15243A).copy(alpha = 0.78f))
                            .background(amber.copy(alpha = 0.16f))
                            .border(1.8.dp, amber, CircleShape),
                    ) {
                        Set3NeonGlyphCanvas(
                            glyph = Set3NeonGlyph.SAVED_PLACE,
                            accentColor = amber,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                } else if (tappedPoi != null) {
                    PoiSemanticBadge(category = tappedPoi.category, sizeDp = 40)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = tappedSavedPlace?.name
                            ?: tappedPoi?.name
                            ?: tappedLabel
                            ?: if (hasActiveRoute) "Modify Route at Point C" else "Selected Map Point",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                    )
                    if (tappedSavedPlace != null) {
                        val distText = distanceFromVehicleMeters?.let { "${formatDistance(it)} away" }
                        Text(
                            text = listOfNotNull("Saved Place", distText).joinToString(" • "),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFD97706),
                            fontWeight = FontWeight.Medium,
                        )
                        val addr = tappedSavedPlace.address ?: String.format(
                            Locale.US,
                            "%.5f, %.5f",
                            tappedSavedPlace.location.latitude,
                            tappedSavedPlace.location.longitude,
                        )
                        Text(
                            text = addr,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                        )
                    } else if (tappedPoi != null) {
                        val distText = distanceFromVehicleMeters?.let { "${formatDistance(it)} away" }
                        val catLine = listOfNotNull(
                            poiCategoryDisplayName(tappedPoi.category),
                            distText,
                        ).joinToString(" • ")
                        Text(
                            text = catLine,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                        val ap = tappedPoi.accessPoints.firstOrNull()
                        val apSummary = ap?.let { point ->
                            val dims = listOfNotNull(
                                point.maxHeightMeters?.let { "max ${String.format(Locale.US, "%.1fm", it)} H" },
                                point.maxLengthMeters?.let { "max ${String.format(Locale.US, "%.1fm", it)} L" },
                            ).joinToString(", ")
                            listOfNotNull(
                                point.label?.takeIf { it.isNotBlank() },
                                dims.takeIf { it.isNotBlank() },
                            ).joinToString(" • ").takeIf { it.isNotBlank() }
                        }
                        val detailLine = listOfNotNull(
                            tappedPoi.address?.takeIf { it.isNotBlank() },
                            tappedPoi.description?.takeIf { it.isNotBlank() },
                            apSummary,
                        ).distinct().joinToString(" • ")
                        if (detailLine.isNotBlank()) {
                            Text(
                                text = detailLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                            )
                        }
                    } else {
                        val distSuffix = distanceFromVehicleMeters?.let { " • ${formatDistance(it)} away" }.orEmpty()
                        Text(
                            text = String.format(
                                Locale.US,
                                "%.5f, %.5f%s",
                                tappedPoint.latitude,
                                tappedPoint.longitude,
                                distSuffix,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (tappedSavedPlace != null) {
                    IconButton(
                        onClick = { onRenameSavedPlace(tappedSavedPlace) },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Rename saved place",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(
                        onClick = { onDeleteSavedPlace(tappedSavedPlace) },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Remove saved place",
                            modifier = Modifier.size(18.dp),
                            tint = Color(0xFFDC2626),
                        )
                    }
                } else {
                    IconButton(
                        onClick = onSavePosition,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.StarBorder,
                            contentDescription = "Save position",
                            modifier = Modifier.size(20.dp),
                            tint = Color(0xFFF59E0B),
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss")
                }
            }

            if (!hasActiveRoute) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onRouteHere,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Route here")
                    }
                    OutlinedButton(
                        onClick = onSetAsStart,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Set as start")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onAddStop,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Add stop (A→C→B)")
                    }
                    Button(
                        onClick = onExtendDestination,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("End here (A→B→C)")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onRouteHere,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Direct (A→C)")
                    }
                    OutlinedButton(
                        onClick = onSetAsStart,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Set as start")
                    }
                }
            }
        }
    }
}

private fun formatDistance(meters: Double): String =
    if (meters >= 1_000.0) {
        String.format(Locale.US, "%.1f km", meters / 1_000.0)
    } else {
        "${meters.toInt()} m"
    }

private fun formatDuration(seconds: Long): String {
    val mins = (seconds / 60L).coerceAtLeast(1L)
    val hours = mins / 60L
    val remMins = mins % 60L
    return if (hours > 0L) "${hours}h ${remMins}m" else "${remMins} min"
}
