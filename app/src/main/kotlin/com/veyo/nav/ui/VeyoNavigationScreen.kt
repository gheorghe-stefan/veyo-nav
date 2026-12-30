package com.veyo.nav.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RoundaboutRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Straight
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.TurnLeft
import androidx.compose.material.icons.filled.TurnRight
import androidx.compose.material.icons.filled.TurnSlightLeft
import androidx.compose.material.icons.filled.TurnSlightRight
import androidx.compose.material.icons.filled.UTurnLeft
import androidx.compose.material.icons.outlined.AirportShuttle
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarBorder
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.veyo.nav.diagnostics.PowerDiagnosticsSnapshot
import com.veyo.nav.domain.model.CameraMode
import com.veyo.nav.domain.model.DetourProposal
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.domain.model.MapThemeMode
import com.veyo.nav.domain.model.Poi
import com.veyo.nav.domain.model.PositionSource
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteBarPresentationPolicy
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.SavedPlace
import com.veyo.nav.domain.model.TurnInstruction
import com.veyo.nav.domain.model.VehicleType
import com.veyo.nav.domain.model.VoiceGuidanceMode
import com.veyo.nav.state.NavPanel
import com.veyo.nav.state.NavigationController
import com.veyo.nav.state.NavigationUiState
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import java.util.Locale

internal val VeyoHudGlassBg = Color(0xFF131D30).copy(alpha = 0.84f)
internal val VeyoHudGlassOrb = Color(0xFF1B2840).copy(alpha = 0.78f)
internal val VeyoHudGlassBorder = Color(0xFF64748B).copy(alpha = 0.45f)
internal val VeyoHudCyanGlow = Color(0xFF38BDF8)
internal val VeyoHudEmeraldTop = Color(0xFF126158)
internal val VeyoHudEmeraldBottom = Color(0xFF0A3D38)
internal val VeyoHudEmeraldBorder = Color(0xFF2DD4BF).copy(alpha = 0.62f)
internal val VeyoHudCrimsonTop = Color(0xFFEF4444)
internal val VeyoHudCrimsonBottom = Color(0xFFDC2626)
internal val VeyoHudAmberGlow = Color(0xFFFBBF24)

@Composable
fun VeyoNavigationScreen(
    controller: NavigationController,
    appVersion: String,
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

    LaunchedEffect(state.activePanel, state.isDemoDriving) {
        if (state.activePanel != NavPanel.NONE || state.isDemoDriving) {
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
                alternativeRoutes = state.detourProposal?.detourRoute?.let { listOf(it) } ?: state.alternativeRoutes,
                detourProposal = state.detourProposal,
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

        // In-drive Badge Unlock celebration overlay (1st-time unlocks only: full screen -> minimized side pill -> auto-vanish 5s)
        if (!isInPipMode && !hasModalPanel && state.activeBadgeUnlockToast != null) {
            val toastEvent = state.activeBadgeUnlockToast!!
            BadgeUnlockHudOverlay(
                event = toastEvent,
                earnCount = state.driverLogbook.eventsForBadge(toastEvent.badgeId).size,
                onDismiss = controller::dismissBadgeUnlockToast,
                onOpenBadge = controller::openBadgeFromUnlockToast,
            )
        } else if (!isInPipMode && !hasModalPanel && state.activeLogbookMoment != null) {
            // Subtle disappearing +1 micro-pill for repeat badge earns & live logbook moments
            LogbookMomentPillOverlay(
                moment = state.activeLogbookMoment,
                onDismiss = controller::dismissLogbookMoment,
            )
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

        if (state.pendingCustomStartLiveNavConfirm && state.activeRoute != null) {
            val gps = state.lastKnownGnssLocation
            val distFromStart = gps?.let { RouteGeometry.distanceMeters(it, state.origin) } ?: 0.0
            val startName = state.originLabel?.takeIf { it.isNotBlank() } ?: "Point A"
            AlertDialog(
                onDismissRequest = controller::dismissCustomStartLiveNavConfirm,
                title = {
                    Text(
                        text = "Start from My Location?",
                        fontWeight = FontWeight.Bold,
                    )
                },
                text = {
                    Text(
                        text = "This route starts at $startName (${formatDistance(distFromStart)} away from your current GPS position). How would you like to drive?",
                    )
                },
                confirmButton = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Button(
                            onClick = controller::confirmLiveNavigationPrependingGps,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF059669),
                                contentColor = Color.White,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Drive My Location → $startName → Dest", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = controller::confirmLiveNavigationReplacingStartWithGps,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Start from My Location instead")
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = controller::dismissCustomStartLiveNavConfirm) {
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
                        val d = RouteBarPresentationPolicy.formatTurnDistance(instr.distanceToManeuverMeters)
                        if (d.isNotEmpty()) "$d • ${instr.text}" else instr.text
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

            if (state.activeRoute != null && state.isActivelyNavigating) {
                ActiveStretchBanner(
                    allCorridorItems = state.allCorridorItems,
                    currentProgressMeters = state.demoProgressMeters,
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

            UnifiedCornerMenu(
                state = state,
                controller = controller,
                expanded = isToolsExpanded,
                onToggle = { isToolsExpanded = !isToolsExpanded },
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
                val isInRouteBar = state.activeRoute != null &&
                    state.activeTrafficIncidents.any { it.id == selectedIncident.id }
                TrafficIncidentDetailCard(
                    incident = selectedIncident,
                    hasActiveRoute = isInRouteBar,
                    onAvoid = controller::avoidSelectedMapIncident,
                    onDismiss = controller::dismissSelectedMapIncident,
                    modifier = Modifier.align(Alignment.End),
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
                    modifier = Modifier.align(Alignment.End),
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
    // HUD Proposal B — 2 clean columns with unified top-right L-shaped corner menu:
    // Main highway canvas | Full-height Route Bar.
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
                    if (state.activeRoute != null && state.isActivelyNavigating) {
                        ActiveStretchBanner(
                            allCorridorItems = state.allCorridorItems,
                            currentProgressMeters = state.demoProgressMeters,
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

                    UnifiedCornerMenu(
                        state = state,
                        controller = controller,
                        expanded = isToolsExpanded,
                        onToggle = { isToolsExpanded = !isToolsExpanded },
                    )
                }
            }

            // Bottom Band: Interactive cards + Bottom-left Speed/Limit (+ No GPS) + Center Alts/Hint + Bottom-right thumb Stop/X
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val selectedIncident = state.selectedMapIncident
                val selectedCorridor = state.selectedCorridorItem
                val tapped = state.pendingMapTap
                if (selectedIncident != null) {
                    val isInRouteBar = state.activeRoute != null &&
                        state.activeTrafficIncidents.any { it.id == selectedIncident.id }
                    TrafficIncidentDetailCard(
                        incident = selectedIncident,
                        hasActiveRoute = isInRouteBar,
                        onAvoid = controller::avoidSelectedMapIncident,
                        onDismiss = controller::dismissSelectedMapIncident,
                        modifier = Modifier.align(Alignment.End),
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
                        modifier = Modifier.align(Alignment.End),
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

@Composable
private fun UnifiedCornerMenu(
    state: NavigationUiState,
    controller: NavigationController,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!expanded) {
        Surface(
            shape = CircleShape,
            color = VeyoHudGlassBg,
            border = BorderStroke(1.2.dp, VeyoHudGlassBorder),
            shadowElevation = 10.dp,
            modifier = modifier
                .size(46.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggle),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.ChevronLeft,
                    contentDescription = "Show menus",
                    tint = Color(0xFFE2E8F0),
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        return
    }

    val keyShape = RoundedCornerShape(14.dp)
    val orbBorder = Color(0xFF64748B).copy(alpha = 0.45f)
    val orbTint = Color(0xFFE2E8F0)
    val vehicleIcon = if (state.vehicleProfile.type == VehicleType.CAMPER) {
        Icons.Outlined.AirportShuttle
    } else {
        Icons.Outlined.DirectionsCar
    }
    val vehicleLabel = if (state.vehicleProfile.type == VehicleType.CAMPER) "Camper" else "Car"

    var topRowHeightPx by remember { mutableFloatStateOf(0f) }
    var rightColWidthPx by remember { mutableFloatStateOf(0f) }

    Column(
        horizontalAlignment = Alignment.End,
        modifier = modifier.drawBehind {
            val w = size.width
            val h = size.height
            val padPx = 6.dp.toPx()
            val topH = (topRowHeightPx + padPx).coerceIn(1f, h)
            val rightW = (rightColWidthPx + padPx).coerceIn(1f, w)
            val r = minOf(20.dp.toPx(), topH / 2f, rightW / 2f)
            val ri = minOf(14.dp.toPx(), (w - rightW) / 2f, (h - topH) / 2f).coerceAtLeast(2f)

            val path = Path().apply {
                moveTo(r, 0f)
                lineTo(w - r, 0f)
                quadraticTo(w, 0f, w, r)
                lineTo(w, h - r)
                quadraticTo(w, h, w - r, h)
                lineTo(w - rightW + r, h)
                quadraticTo(w - rightW, h, w - rightW, h - r)
                lineTo(w - rightW, topH + ri)
                quadraticTo(w - rightW, topH, w - rightW - ri, topH)
                lineTo(r, topH)
                quadraticTo(0f, topH, 0f, topH - r)
                lineTo(0f, r)
                quadraticTo(0f, 0f, r, 0f)
                close()
            }
            drawPath(path = path, color = VeyoHudGlassBg)
            drawPath(
                path = path,
                color = VeyoHudGlassBorder,
                style = Stroke(width = 1.2.dp.toPx()),
            )
        },
    ) {
        // Horizontal arm: 5 quick UI options + corner '>' hide toggle
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .onSizeChanged { topRowHeightPx = it.height.toFloat() }
                .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 0.dp),
        ) {
            QuickMapActionButtons(state, controller)
            Surface(
                shape = keyShape,
                color = VeyoHudGlassOrb,
                border = BorderStroke(1.2.dp, VeyoHudCyanGlow.copy(alpha = 0.65f)),
                modifier = Modifier
                    .size(46.dp)
                    .clip(keyShape)
                    .clickable(onClick = onToggle),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Hide menus",
                        tint = orbTint,
                        modifier = Modifier.size(25.dp),
                    )
                }
            }
        }

        // Vertical arm: 3 app menu buttons (Route, Car/Camper, Settings)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .onSizeChanged { rightColWidthPx = it.width.toFloat() }
                .padding(start = 0.dp, end = 6.dp, top = 5.dp, bottom = 6.dp),
        ) {
            listOf(
                Triple(NavPanel.ROUTE, Icons.AutoMirrored.Filled.AltRoute, "Route"),
                Triple(NavPanel.VEHICLE, vehicleIcon, vehicleLabel),
                Triple(NavPanel.SETTINGS, Icons.Outlined.Settings, "Settings"),
            ).forEach { (panel, icon, desc) ->
                val isSelected = state.activePanel == panel
                Surface(
                    shape = keyShape,
                    color = if (isSelected) VeyoHudCyanGlow.copy(alpha = 0.18f) else VeyoHudGlassOrb,
                    contentColor = orbTint,
                    border = BorderStroke(
                        if (isSelected) 1.5.dp else 1.1.dp,
                        if (isSelected) VeyoHudCyanGlow else orbBorder,
                    ),
                ) {
                    IconButton(
                        onClick = { controller.togglePanel(panel) },
                        modifier = Modifier.size(46.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = desc,
                            modifier = Modifier.size(24.dp),
                            tint = if (isSelected) VeyoHudCyanGlow else orbTint,
                        )
                    }
                }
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
    val allWaypointDistances = remember(activeRoute.id, state.intermediateWaypoints) {
        state.intermediateWaypoints.mapIndexed { idx, wp ->
            val dist = RouteGeometry.projectOntoRoute(activeRoute, wp).alongTrackMeters
            val label = state.intermediateWaypointLabels.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: "Stop ${idx + 1}"
            Triple(idx + 1, label, dist)
        }
    }
    val aheadWaypoints = allWaypointDistances.filter { it.third > state.demoProgressMeters + 30.0 }
    val hasWaypoints = aheadWaypoints.isNotEmpty()
    // Target index: 0..aheadWaypoints.lastIndex = waypoints, aheadWaypoints.size = Final Destination
    var etaTargetIdx by rememberSaveable(activeRoute.id) { mutableIntStateOf(0) }
    val totalTargets = aheadWaypoints.size + 1
    val safeIdx = etaTargetIdx.coerceIn(0, aheadWaypoints.size)
    val showingWaypoint = hasWaypoints && safeIdx < aheadWaypoints.size

    fun durationForMeters(meters: Double): Long = if (activeRoute.totalDistanceMeters > 1.0) {
        val ratio = (meters / activeRoute.totalDistanceMeters).coerceIn(0.0, 1.0)
        (activeRoute.estimatedDurationSeconds * ratio).toLong().coerceAtLeast(60L)
    } else {
        activeRoute.estimatedDurationSeconds
    }

    val destDistM = state.remainingDistanceMeters.coerceAtLeast(0.0)
    val destDurationSec = durationForMeters(destDistM)
    val destBadgeText = shortEtaTargetLabel(state.destinationLabel, "DEST")

    val primaryDistM: Double
    val primaryDurationSec: Long
    val primaryBadgeText: String
    if (showingWaypoint) {
        val (_, wpLabel, wpRouteDist) = aheadWaypoints[safeIdx]
        primaryDistM = (wpRouteDist - state.demoProgressMeters).coerceAtLeast(0.0)
        primaryDurationSec = durationForMeters(primaryDistM)
        val shortName = shortEtaTargetLabel(wpLabel, "STOP ${safeIdx + 1}")
        primaryBadgeText = if (aheadWaypoints.size > 1) {
            "WP ${safeIdx + 1}/${aheadWaypoints.size} • $shortName"
        } else {
            shortName
        }
    } else {
        primaryDistM = destDistM
        primaryDurationSec = destDurationSec
        primaryBadgeText = if (hasWaypoints) "FINAL • $destBadgeText" else destBadgeText
    }
    val primaryEtaText = remember(primaryDurationSec) { formatEtaClock(primaryDurationSec) }
    val primaryBadgeColor = if (showingWaypoint) Color(0xFFF59E0B) else Color(0xFF0EA5E9)

    val secondaryLine = if (hasWaypoints) {
        val nextIdx = (safeIdx + 1) % totalTargets
        if (nextIdx < aheadWaypoints.size) {
            val (_, nextLabel, nextRouteDist) = aheadWaypoints[nextIdx]
            val nextDistM = (nextRouteDist - state.demoProgressMeters).coerceAtLeast(0.0)
            val nextDur = durationForMeters(nextDistM)
            val shortNext = shortEtaTargetLabel(nextLabel, "STOP ${nextIdx + 1}")
            "WP ${nextIdx + 1}/${aheadWaypoints.size} $shortNext • ${formatEtaClock(nextDur)} • ${formatDistance(nextDistM)}"
        } else {
            "$destBadgeText ${formatEtaClock(destDurationSec)} • ${formatDistance(destDistM)}"
        }
    } else {
        null
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = VeyoHudGlassBg,
        border = BorderStroke(
            1.2.dp,
            if (showingWaypoint) Color(0xFFF59E0B).copy(alpha = 0.65f) else VeyoHudGlassBorder,
        ),
        shadowElevation = 10.dp,
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable {
                if (hasWaypoints) {
                    etaTargetIdx = (safeIdx + 1) % totalTargets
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
                    color = if (showingWaypoint) Color(0xFFFBBF24) else Color(0xFF34D399),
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
    val isLoading = banner.endsWith("...") || banner.endsWith("…")
    val dragX = remember(banner) { Animatable(0f) }
    val dragScope = rememberCoroutineScope()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = VeyoHudGlassBg,
        contentColor = Color.White,
        border = BorderStroke(
            1.dp,
            if (isLoading) VeyoHudCyanGlow.copy(alpha = 0.55f) else VeyoHudGlassBorder,
        ),
        shadowElevation = 6.dp,
        modifier = Modifier
            .graphicsLayer {
                translationX = dragX.value
                alpha = (1f - (kotlin.math.abs(dragX.value) / 260f)).coerceIn(0.25f, 1f)
            }
            .clip(RoundedCornerShape(18.dp))
            .pointerInput(banner) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (kotlin.math.abs(dragX.value) > 72f) {
                            onDismiss()
                        } else {
                            dragScope.launch { dragX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                        }
                    },
                    onDragCancel = {
                        dragScope.launch { dragX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragScope.launch(start = CoroutineStart.UNDISPATCHED) {
                            dragX.snapTo(dragX.value + dragAmount)
                        }
                    },
                )
            }
            .clickable(onClick = onDismiss),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = VeyoHudCyanGlow,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(14.dp),
                )
            }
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
                            (cur < -48f && velY <= 200f) || (velY < -650f && cur < -16f) -> {
                                barScope.launch {
                                    dragOffsetY.animateTo(-barHeightPx * 0.5f, tween(120))
                                    latestOnMaximize()
                                    dragOffsetY.snapTo(0f)
                                }
                            }
                            (cur > 48f && velY >= -200f) || (velY > 650f && cur > 16f) -> {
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

                if (state.isDemoDriving || state.isLiveDrivingActive) {
                    // Active Demo / Live Navi in Portrait: ETA on left (weight 1f) + sleek [Nx] [Red Stop] [X] controls on right (matches Landscape!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.Start,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    if (hasWaypointPortrait) {
                                        showWaypointEtaPortrait = !showWaypointEtaPortrait
                                    } else {
                                        onCenterRoute()
                                    }
                                }
                                .padding(horizontal = 2.dp, vertical = 2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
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
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                                Text(
                                    text = formatDuration(shownDurSec),
                                    fontSize = 18.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = when {
                                        showWpPortrait -> Color(0xFFFBBF24)
                                        state.isLiveDrivingActive -> Color(0xFF10B981)
                                        else -> Color.White
                                    },
                                    maxLines = 1,
                                )
                            }
                            Text(
                                text = if (hasWaypointPortrait) {
                                    "⇄ ${formatEtaClock(shownDurSec)} • ${formatDistance(shownDistM)}"
                                } else {
                                    "${formatEtaClock(shownDurSec)} • ${formatDistance(shownDistM)}"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFCBD5E1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        // Sleek [10×] + [■ Red Stop] + [✕] controls (identical visual language to Landscape!)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (state.isDemoDriving) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = VeyoHudGlassOrb,
                                    border = BorderStroke(1.dp, VeyoHudGlassBorder),
                                    modifier = Modifier
                                        .height(42.dp)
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
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(width = 58.dp, height = 42.dp)
                                    .clip(RoundedCornerShape(21.dp))
                                    .background(Color(0xFFB91C1C).copy(alpha = 0.88f))
                                    .border(
                                        BorderStroke(1.4.dp, Color(0xFFF87171)),
                                        RoundedCornerShape(21.dp),
                                    )
                                    .clickable {
                                        if (state.isDemoDriving) onTogglePlay() else onStopNavigation()
                                    },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(15.dp)
                                        .background(Color.White, RoundedCornerShape(3.dp)),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = VeyoHudGlassOrb,
                                border = BorderStroke(1.dp, VeyoHudGlassBorder),
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onClearRoute),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear route",
                                        tint = Color(0xFFE2E8F0),
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Portrait Route Preview: clean 2-row header so ETA & red X close button NEVER clip off-screen!
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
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
                                    .clickable {
                                        if (hasWaypointPortrait) {
                                            showWaypointEtaPortrait = !showWaypointEtaPortrait
                                        } else {
                                            onCenterRoute()
                                        }
                                    }
                                    .padding(horizontal = 2.dp, vertical = 2.dp),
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
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                                Text(
                                    text = formatDuration(shownDurSec),
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (showWpPortrait) Color(0xFFFBBF24) else Color.White,
                                    maxLines = 1,
                                )
                                Text(
                                    text = "• ${formatDistance(shownDistM)}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFCBD5E1),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = onClearRoute,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Clear route",
                                    tint = Color(0xFFEF4444),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onStartNavigation,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF059669),
                                    contentColor = Color.White,
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1.25f),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Navigation,
                                    contentDescription = "Start Navigation",
                                    modifier = Modifier.size(17.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Start", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onTogglePlay,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Demo Drive",
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(2.dp))
                                Text("Demo", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onCycleMultiplier,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Text("${state.demoSpeedMultiplier.toInt()}×", maxLines = 1)
                            }
                        }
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
                        label = "Block 10km",
                        selected = false,
                        onClick = onBlockRoad,
                        compact = true,
                    )
                    VeyoChoicePill(
                        label = if (state.isTunnelDropoutSimulated) "Sim Tunnel ON" else "Sim Tunnel",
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
    val savedMin = (proposal.timeSavedSeconds / 60L).coerceAtLeast(1L)
    val progress = (proposal.remainingCountdownSeconds / 30f).coerceIn(0f, 1f)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = VeyoHudGlassBg,
        contentColor = Color.White,
        border = BorderStroke(1.3.dp, Color(0xFF34D399).copy(alpha = 0.65f)),
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = proposal.incident.description,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFBBF24),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Detour saves ~$savedMin min • auto-OK in ${proposal.remainingCountdownSeconds}s",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF34D399),
                        maxLines = 1,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                color = Color(0xFF34D399),
                trackColor = Color.White.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp)),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onAccept,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF059669),
                        contentColor = Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("OK (${proposal.remainingCountdownSeconds}s)", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, VeyoHudGlassBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(0.85f),
                ) {
                    Text("Cancel", color = Color(0xFFE2E8F0))
                }
            }
        }
    }
}

@Composable
private fun TurnGuidanceBanner(
    instruction: TurnInstruction,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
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
                    val formattedDist = RouteBarPresentationPolicy.formatTurnDistance(instruction.distanceToManeuverMeters)
                    if (formattedDist.isNotEmpty()) {
                        Text(
                            text = formattedDist,
                            fontSize = 32.sp,
                            lineHeight = 34.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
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

        // Compact secondary "Then [icon]" green shield when a 2nd maneuver follows closely
        instruction.nextManeuver?.let { secondManeuver ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VeyoHudEmeraldBottom.copy(alpha = 0.94f),
                contentColor = Color.White,
                border = BorderStroke(1.1.dp, VeyoHudEmeraldBorder),
                shadowElevation = 6.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Then",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF99F6E4),
                    )
                    Icon(
                        imageVector = maneuverIcon(secondManeuver),
                        contentDescription = "Then ${secondManeuver.name}",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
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
                        if ((cur < -36f && velY <= 200f) || (velY < -550f && cur < -12f)) {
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
                        initialScreen = when {
                            state.pendingLogbookBadgeHighlight != null -> SettingsScreen.LOGBOOK_BADGES
                            state.activePanel == NavPanel.VEHICLE -> SettingsScreen.VEHICLE
                            state.activePanel == NavPanel.PLANNING_CRITERIA -> SettingsScreen.PLANNING
                            else -> SettingsScreen.HUB
                        },
                        appVersion = appVersion,
                        powerSnapshot = powerSnapshot,
                        onDumpThreads = onDumpThreads,
                        onResetNetworkCounters = onResetNetworkCounters,
                        onSelectSavedPlace = { controller.onSavedPlaceClicked(it, centerCamera = true) },
                        onRenameSavedPlace = controller::renameSavedPlace,
                        onDeleteSavedPlace = controller::deleteSavedPlace,
                        onOpenOfflinePacks = { controller.togglePanel(NavPanel.PACKS) },
                        onExportSettingsJson = controller::exportSettingsToJson,
                        onImportSettingsJson = controller::importSettingsFromJson,
                        onExportLogbookJson = controller::exportLogbookToJson,
                        onImportLogbookJson = controller::importLogbookFromJson,
                        onUpdateShareCode = controller::updateDriverShareCode,
                        onConsumePendingBadgeHighlight = controller::consumePendingLogbookBadgeHighlight,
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
                                        if ((cur > sheetHeightPx * 0.24f && velY >= -200f) || (velY > 750f && cur > 24f)) {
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
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val btnPadding = if (isLandscape) {
        PaddingValues(horizontal = 10.dp, vertical = 4.dp)
    } else {
        ButtonDefaults.ContentPadding
    }
    val btnHeightMod = if (isLandscape) Modifier.heightIn(min = 34.dp) else Modifier

    Surface(
        shape = RoundedCornerShape(if (isLandscape) 16.dp else 22.dp),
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
            modifier = Modifier.padding(
                horizontal = if (isLandscape) 10.dp else 12.dp,
                vertical = if (isLandscape) 7.dp else 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 5.dp else 8.dp),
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
                        contentPadding = btnPadding,
                        modifier = Modifier.weight(1f).then(btnHeightMod),
                    ) {
                        Text("Route here", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onSetAsStart,
                        contentPadding = btnPadding,
                        modifier = Modifier.weight(1f).then(btnHeightMod),
                    ) {
                        Text("Set as start", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else if (isLandscape) {
                // Single crisp row of 4 buttons in landscape so nothing is ever vertically clipped
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Button(
                        onClick = onAddStop,
                        contentPadding = btnPadding,
                        modifier = Modifier.weight(1.2f).then(btnHeightMod),
                    ) {
                        Text("Add stop (A→C→B)", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = onExtendDestination,
                        contentPadding = btnPadding,
                        modifier = Modifier.weight(1.2f).then(btnHeightMod),
                    ) {
                        Text("End here (A→B→C)", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onRouteHere,
                        contentPadding = btnPadding,
                        modifier = Modifier.weight(0.95f).then(btnHeightMod),
                    ) {
                        Text("Direct (A→C)", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onSetAsStart,
                        contentPadding = btnPadding,
                        modifier = Modifier.weight(0.85f).then(btnHeightMod),
                    ) {
                        Text("Start here", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                        Text("Add stop (A→C→B)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = onExtendDestination,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("End here (A→B→C)", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                        Text("Direct (A→C)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onSetAsStart,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Set as start", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

internal fun formatDistance(meters: Double): String =
    if (meters >= 1_000.0) {
        String.format(Locale.US, "%.1f km", meters / 1_000.0)
    } else {
        "${meters.toInt()} m"
    }

internal fun formatDuration(seconds: Long): String {
    val mins = (seconds / 60L).coerceAtLeast(1L)
    val hours = mins / 60L
    val remMins = mins % 60L
    return if (hours > 0L) "${hours}h ${remMins}m" else "${remMins} min"
}
