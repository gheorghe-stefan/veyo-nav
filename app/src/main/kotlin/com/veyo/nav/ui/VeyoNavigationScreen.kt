package com.veyo.nav.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EuroSymbol
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RemoveRoad
import androidx.compose.material.icons.filled.RoundaboutRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.veyo.nav.diagnostics.PowerDiagnosticsSnapshot
import com.veyo.nav.domain.model.AccessPointResolver
import com.veyo.nav.domain.model.CameraMode
import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.CorridorProximityPreset
import com.veyo.nav.domain.model.CorridorTimelineItem
import com.veyo.nav.domain.model.DetourProposal
import com.veyo.nav.domain.model.FerryPreference
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.domain.model.MapProviderId
import com.veyo.nav.domain.model.MapThemeMode
import com.veyo.nav.domain.model.PackDownloadState
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.PositionSource
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteElevationProfile
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.RouteOptimization
import com.veyo.nav.domain.model.TollHandling
import com.veyo.nav.domain.model.TrafficIncident
import com.veyo.nav.domain.model.TrafficSeverity
import com.veyo.nav.domain.model.TurnInstruction
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.model.VehicleType
import com.veyo.nav.domain.model.VoiceGuidanceMode
import com.veyo.nav.state.NavPanel
import com.veyo.nav.state.NavigationController
import com.veyo.nav.state.NavigationUiState
import java.util.Locale

@Composable
fun VeyoNavigationScreen(
    controller: NavigationController,
    appVersion: String,
    nativeCoreStatus: String,
    freeStorageGb: Double,
    powerSnapshot: PowerDiagnosticsSnapshot,
    isInPipMode: Boolean = false,
    onDumpThreads: () -> Unit,
) {
    val state by controller.uiState.collectAsState()
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var showClearRouteConfirm by remember(state.activeRoute != null) { mutableStateOf(false) }
    var isBottomBarMinimized by remember { mutableStateOf(false) }
    val hasModalPanel = !isInPipMode && state.activePanel != NavPanel.NONE

    LaunchedEffect(state.activePanel) {
        if (state.activePanel != NavPanel.NONE) {
            isBottomBarMinimized = false
        }
    }

    BackHandler(enabled = hasModalPanel) {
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
                activeRoute = state.activeRoute,
                alternativeRoutes = state.alternativeRoutes,
                trafficIncidents = state.allDisplayTrafficIncidents,
                panPois = state.mapPanPois,
                selectedCorridorItem = state.selectedCorridorItem,
                selectedMapIncident = state.selectedMapIncident,
                previewedSearchPoi = state.previewedSearchPoi,
                vehiclePosition = state.vehiclePosition,
                vehicleBearingDegrees = state.vehicleBearingDegrees,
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
                onSearchPoiPinClick = controller::onPreviewedSearchPoiTapped,
                onTrafficIncidentClick = controller::onTrafficIncidentSelected,
                onViewportIdle = controller::onMapViewportIdle,
                onUserPannedMap = controller::onUserPannedMap,
                onStyleLoadFailed = controller::onStyleLoadFailed,
                modifier = Modifier.fillMaxSize(),
            )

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
                )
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
                    onClose = controller::closeActivePanel,
                )
            }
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
                        "${formatDistance(instr.distanceToManeuverMeters)} • ${instr.text}"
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

@Composable
private fun PortraitHudOverlay(
    state: NavigationUiState,
    controller: NavigationController,
    isBottomBarMinimized: Boolean,
    onToggleMinimizeBottomBar: () -> Unit,
    onRequestClearRoute: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        // 1. Top HUD: Full-width Turn/Detour banners + single-height Speed & Quick Action Row
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val activeInstruction = state.activeInstruction
            if (activeInstruction != null && state.activeRoute != null) {
                TurnGuidanceBanner(
                    instruction = activeInstruction,
                    positionSource = state.positionSource,
                    positionConfidence = state.positionConfidence,
                    voiceMode = state.voiceGuidanceMode,
                    onCycleVoiceMode = controller::cycleVoiceGuidanceMode,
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SpeedHudCluster(
                    currentSpeedKmh = state.currentSpeedKmh,
                    speedLimitKmh = state.currentSpeedLimitKmh,
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QuickMapActionButtons(state, controller)
                }
            }
        }

        // 2. Middle Flex Band:
        //    - Left (weight 1f): Offline badge + Status banner at top, Re-center pill at bottom
        //    - Right: TomTom Route Bar stretched 100% from directly below the Current Position icon
        //      all the way down to directly above the next bottom control (Demo/Route bar or Icon bar)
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
                    OfflineReadyBadge(state.isOriginCoveredOffline)
                    StatusBannerPill(state.statusBanner, controller::dismissBanner)
                }

                if (!state.isCameraFollowing) {
                    RecenterPill(onClick = controller::requestCenterOnVehicle)
                }
            }

            if (state.activeRoute != null && state.activePanel == NavPanel.NONE) {
                CorridorRailOverlay(
                    items = state.visibleCorridorItems,
                    windowStartMeters = state.corridorWindowStartMeters,
                    scrollOffsetMeters = state.corridorScrollOffsetMeters,
                    adaptiveHorizonMeters = state.corridorAdaptiveHorizonMeters,
                    totalRouteLengthMeters = state.activeRoute.totalDistanceMeters,
                    selectedItemId = state.selectedCorridorItem?.id,
                    onItemClick = { controller.focusOnCorridorItem(it, openedFromOverview = false) },
                    onScrollDeltaMeters = controller::scrollCorridorBy,
                    onResetScroll = controller::resetCorridorScroll,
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
                    onRouteHere = controller::routeToPendingTap,
                    onSetAsStart = controller::setPendingTapAsStart,
                    onAddStop = controller::addPendingTapAsWaypoint,
                    onExtendDestination = controller::extendRouteToPendingTap,
                    onDismiss = controller::dismissMapTapMenu,
                )
            }

            if (isBottomBarMinimized) {
                MinimizedControlsPill(
                    state = state,
                    onExpand = onToggleMinimizeBottomBar,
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
                    onSelect = controller::togglePanel,
                    onMinimize = onToggleMinimizeBottomBar,
                )
            }
        }
    }
}

@Composable
private fun LandscapeHudOverlay(
    state: NavigationUiState,
    controller: NavigationController,
    isBottomBarMinimized: Boolean,
    onToggleMinimizeBottomBar: () -> Unit,
    onRequestClearRoute: () -> Unit,
) {
    // Strictly partitioned 3-column Row: Left driving HUD | Right HUD dock | Rightmost full-height Route Bar.
    // Zero overlapping controls are possible across any screen size or panel state.
    Row(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .displayCutoutPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Column 1: Left driving area (Turn Banner + Detour + Speed top-left; Re-center pill bottom-left)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val activeInstruction = state.activeInstruction
                if (activeInstruction != null && state.activeRoute != null) {
                    TurnGuidanceBanner(
                        instruction = activeInstruction,
                        positionSource = state.positionSource,
                        positionConfidence = state.positionConfidence,
                        voiceMode = state.voiceGuidanceMode,
                        onCycleVoiceMode = controller::cycleVoiceGuidanceMode,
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SpeedHudCluster(
                        currentSpeedKmh = state.currentSpeedKmh,
                        speedLimitKmh = state.currentSpeedLimitKmh,
                    )
                    OfflineReadyBadge(state.isOriginCoveredOffline)
                }
                StatusBannerPill(state.statusBanner, controller::dismissBanner)
            }

            if (!state.isCameraFollowing) {
                RecenterPill(onClick = controller::requestCenterOnVehicle)
            }
        }

        // Column 2: Right-side HUD dock (Top Quick Buttons | Middle Flexible Panel | Bottom Route & Icon Bars)
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(268.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
            ) {
                QuickMapActionButtons(state, controller)
            }

            // Flexible middle slot guarantees panels/cards never overlap top Quick Buttons or bottom bars
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.BottomEnd,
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
                        onRouteHere = controller::routeToPendingTap,
                        onSetAsStart = controller::setPendingTapAsStart,
                        onAddStop = controller::addPendingTapAsWaypoint,
                        onExtendDestination = controller::extendRouteToPendingTap,
                        onDismiss = controller::dismissMapTapMenu,
                    )
                } else if (!isBottomBarMinimized && state.activeRoute == null) {
                    TapHintPill(isRouting = state.isRouting)
                }
            }

            if (isBottomBarMinimized) {
                MinimizedControlsPill(
                    state = state,
                    onExpand = onToggleMinimizeBottomBar,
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
                        onClearRoute = onRequestClearRoute,
                    )
                }

                MinimalIconBar(
                    activePanel = state.activePanel,
                    onSelect = controller::togglePanel,
                    onMinimize = onToggleMinimizeBottomBar,
                    compact = true,
                )
            }
        }

        // Column 3: Landscape Wide Route Bar stretched 100% top-to-bottom on the rightmost edge
        if (state.activeRoute != null) {
            CorridorRailOverlay(
                items = state.visibleCorridorItems,
                windowStartMeters = state.corridorWindowStartMeters,
                scrollOffsetMeters = state.corridorScrollOffsetMeters,
                adaptiveHorizonMeters = state.corridorAdaptiveHorizonMeters,
                totalRouteLengthMeters = state.activeRoute.totalDistanceMeters,
                selectedItemId = state.selectedCorridorItem?.id,
                onItemClick = { controller.focusOnCorridorItem(it, openedFromOverview = false) },
                onScrollDeltaMeters = controller::scrollCorridorBy,
                onResetScroll = controller::resetCorridorScroll,
                wideMode = true,
                modifier = Modifier.fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun OfflineReadyBadge(visible: Boolean) {
    if (!visible) return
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
                contentDescription = "Offline Ready",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = "Offline Ready",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun StatusBannerPill(banner: String?, onDismiss: () -> Unit) {
    if (banner == null) return
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        shadowElevation = 3.dp,
        modifier = Modifier.clickable(onClick = onDismiss),
    ) {
        Text(
            text = banner,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun QuickMapActionButtons(
    state: NavigationUiState,
    controller: NavigationController,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        shadowElevation = 4.dp,
    ) {
        IconButton(
            onClick = { controller.togglePanel(NavPanel.SEARCH) },
            modifier = Modifier.size(38.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search POIs",
                modifier = Modifier.size(20.dp),
                tint = if (state.activePanel == NavPanel.SEARCH) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        shadowElevation = 4.dp,
    ) {
        IconButton(
            onClick = { controller.togglePanel(NavPanel.PACKS) },
            modifier = Modifier.size(38.dp),
        ) {
            Icon(
                imageVector = Icons.Default.CloudDownload,
                contentDescription = "Offline Packs",
                modifier = Modifier.size(20.dp),
                tint = if (state.activePanel == NavPanel.PACKS) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        shadowElevation = 4.dp,
    ) {
        IconButton(
            onClick = controller::toggleDayNightQuick,
            modifier = Modifier.size(38.dp),
        ) {
            Icon(
                imageVector = if (state.activeStyle.effectiveTheme == MapThemeMode.NIGHT) {
                    Icons.Default.LightMode
                } else {
                    Icons.Default.DarkMode
                },
                contentDescription = "Toggle Day/Night",
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        shadowElevation = 4.dp,
    ) {
        IconButton(
            onClick = controller::cycleVoiceGuidanceMode,
            modifier = Modifier.size(38.dp),
        ) {
            VoiceModeIcon(
                mode = state.voiceGuidanceMode,
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
    Surface(
        shape = CircleShape,
        color = if (state.cameraMode == CameraMode.THREE_D) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
        },
        contentColor = if (state.cameraMode == CameraMode.THREE_D) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        border = BorderStroke(
            1.dp,
            if (state.cameraMode == CameraMode.THREE_D) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            },
        ),
        shadowElevation = 4.dp,
    ) {
        IconButton(
            onClick = controller::toggleCameraMode,
            modifier = Modifier.size(38.dp),
        ) {
            Text(
                text = if (state.cameraMode == CameraMode.THREE_D) "3D" else "2D",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        shadowElevation = 4.dp,
    ) {
        IconButton(
            onClick = controller::requestCenterOnVehicle,
            modifier = Modifier.size(38.dp),
        ) {
            Icon(
                imageVector = Icons.Default.MyLocation,
                contentDescription = "Center map",
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun RecenterPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.primary,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        shadowElevation = 6.dp,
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
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Re-center",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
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
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        shadowElevation = 3.dp,
        modifier = modifier,
    ) {
        Text(
            text = if (isRouting) {
                "Calculating road route..."
            } else {
                "Tap map or Search (🔍) to route"
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun SpeedHudCluster(
    currentSpeedKmh: Int,
    speedLimitKmh: Int?,
) {
    val overspeedKmh = if (speedLimitKmh != null) currentSpeedKmh - speedLimitKmh else 0
    val (bgColor, borderColor, numberColor, unitColor) = when {
        overspeedKmh >= 5 -> listOf(
            Color(0xFFDC2626),
            Color(0xFFFCA5A5),
            Color.White,
            Color.White.copy(alpha = 0.9f),
        )
        overspeedKmh in 1..4 -> listOf(
            Color(0xFFFACC15),
            Color(0xFFB45309),
            Color(0xFF0F172A),
            Color(0xFF1E293B),
        )
        else -> listOf(
            MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            MaterialTheme.colorScheme.onSurface,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = bgColor,
            contentColor = numberColor,
            border = BorderStroke(if (overspeedKmh > 0) 2.dp else 1.dp, borderColor),
            shadowElevation = 4.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = currentSpeedKmh.toString(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = numberColor,
                )
                Text(
                    text = "km/h",
                    style = MaterialTheme.typography.labelSmall,
                    color = unitColor,
                )
            }
        }

        if (speedLimitKmh != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(BorderStroke(5.dp, Color(0xFFDC2626)), CircleShape),
            ) {
                Text(
                    text = speedLimitKmh.toString(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.Black,
                )
            }
        }
    }
}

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
    onClearRoute: () -> Unit,
) {
    val activeRoute = state.activeRoute ?: return
    val remainingDurationSec = if (activeRoute.totalDistanceMeters > 1.0) {
        val ratio = (state.remainingDistanceMeters / activeRoute.totalDistanceMeters).coerceIn(0.0, 1.0)
        (activeRoute.estimatedDurationSeconds * ratio).toLong().coerceAtLeast(1L)
    } else {
        activeRoute.estimatedDurationSeconds
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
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
                        Button(
                            onClick = onStopNavigation,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFDC2626),
                                contentColor = Color.White,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = "Stop Navigation",
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Stop", fontWeight = FontWeight.SemiBold)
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

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatDuration(remainingDurationSec),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (state.isLiveDrivingActive) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = formatDistance(state.remainingDistanceMeters),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                IconButton(
                    onClick = onClearRoute,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Clear route")
                }
            }

            // Quick color-coded alternative route selector right on the map during preview mode
            if (!state.isActivelyNavigating &&
                state.alternativeRoutes.isNotEmpty() &&
                state.activePanel == NavPanel.NONE
            ) {
                RouteAlternativesRow(
                    primary = activeRoute,
                    alternatives = state.alternativeRoutes,
                    onSelectAlternative = onSelectAlternative,
                )
            }

            if (state.isDemoDriving) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item {
                        FilterChip(
                            selected = state.activeTrafficIncidents.isNotEmpty(),
                            onClick = onSimulateTraffic,
                            label = { Text("Sim Traffic", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = onBlockRoad,
                            label = { Text("Block 500m", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.isTunnelDropoutSimulated,
                            onClick = onToggleTunnel,
                            label = {
                                Text(
                                    if (state.isTunnelDropoutSimulated) "Tunnel DR ON" else "Sim Tunnel",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.isOffRouteDriftSimulated,
                            onClick = onToggleOffRoute,
                            label = {
                                Text(
                                    if (state.isOffRouteDriftSimulated) "Drifting 90m..." else "Sim Off-Route",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                        )
                    }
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
    positionSource: PositionSource,
    positionConfidence: Double,
    voiceMode: VoiceGuidanceMode,
    onCycleVoiceMode: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0F4C45).copy(alpha = 0.96f),
        contentColor = Color.White,
        border = BorderStroke(1.dp, Color(0xFF2DD4BF).copy(alpha = 0.5f)),
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = maneuverIcon(instruction.maneuver),
                contentDescription = instruction.maneuver.name,
                tint = Color(0xFF99F6E4),
                modifier = Modifier.size(32.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = formatDistance(instruction.distanceToManeuverMeters),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    if (positionSource != PositionSource.GNSS) {
                        val badgeColor = if (positionSource == PositionSource.DEAD_RECKONING) {
                            Color(0xFFF59E0B)
                        } else {
                            Color(0xFFEF4444)
                        }
                        val badgeText = if (positionSource == PositionSource.DEAD_RECKONING) {
                            "DR ${(positionConfidence * 100).toInt()}%"
                        } else {
                            "GPS LOST"
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = badgeColor,
                            contentColor = Color.Black,
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = instruction.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFE2E8F0),
                    maxLines = 2,
                )
            }
            IconButton(onClick = onCycleVoiceMode) {
                VoiceModeIcon(mode = voiceMode, tint = Color.White)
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
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        shadowElevation = 6.dp,
        modifier = modifier.clickable(onClick = onExpand),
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
    onSelect: (NavPanel) -> Unit,
    onMinimize: () -> Unit,
    compact: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        shadowElevation = 6.dp,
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
            IconBarItem(Icons.Default.Navigation, "Turns", activePanel == NavPanel.GUIDANCE, compact) {
                onSelect(NavPanel.GUIDANCE)
            }
            IconBarItem(Icons.Default.Traffic, "Traffic", activePanel == NavPanel.TRAFFIC, compact) {
                onSelect(NavPanel.TRAFFIC)
            }
            IconBarItem(Icons.Default.DirectionsCar, "Vehicle", activePanel == NavPanel.VEHICLE, compact) {
                onSelect(NavPanel.VEHICLE)
            }
            IconBarItem(Icons.Default.Settings, "Settings", activePanel == NavPanel.SETTINGS, compact) {
                onSelect(NavPanel.SETTINGS)
            }
            IconBarItem(Icons.Default.KeyboardArrowDown, "Hide", false, compact) {
                onMinimize()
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
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val tint = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = if (compact) 5.dp else 6.dp),
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(if (compact) 20.dp else 22.dp))
        if (!compact) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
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
    onClose: () -> Unit,
) {
    val headerTitle = when (state.activePanel) {
        NavPanel.ROUTE -> "Route Overview"
        NavPanel.GUIDANCE -> "Turn List"
        NavPanel.TRAFFIC -> "Traffic & Hazards"
        NavPanel.VEHICLE -> "Vehicle & Toll Policy"
        NavPanel.SETTINGS -> "Settings & Diagnostics"
        NavPanel.SEARCH -> "Search Address, POI or Lat/Lon"
        NavPanel.PACKS -> "Offline Map Packs"
        NavPanel.NONE -> ""
    }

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
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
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
                        NavPanel.VEHICLE -> VehiclePanel(state, controller)
                        NavPanel.SETTINGS -> SettingsPanel(
                            state = state,
                            controller = controller,
                            appVersion = appVersion,
                            nativeCoreStatus = nativeCoreStatus,
                            powerSnapshot = powerSnapshot,
                            onDumpThreads = onDumpThreads,
                        )
                        NavPanel.SEARCH -> SearchPanel(state, controller)
                        NavPanel.PACKS -> OfflinePacksPanel(state, controller, freeStorageGb)
                        NavPanel.NONE -> Unit
                    }
                }
            }
        }

        // Bottom 5-icon bar remains accessible inside the modal so switching windows is one tap
        MinimalIconBar(
            activePanel = state.activePanel,
            onSelect = controller::togglePanel,
            onMinimize = onClose,
        )
    }
}

@Composable
private fun SearchPanel(
    state: NavigationUiState,
    controller: NavigationController,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = if (state.tomTomApiKey.isNotBlank()) {
                "TomTom + OpenStreetMap • Tap a result to view on map, then tap pin to route"
            } else {
                "OpenStreetMap (Nominatim/Photon) • Coordinates work offline"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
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
        Spacer(Modifier.height(6.dp))
        val quickCategories = listOf(
            PoiCategory.FUEL to "Fuel",
            PoiCategory.PARKING to "Parkings",
            PoiCategory.CAMPING to "Campings",
            PoiCategory.REST_AREA to "Rest Areas",
            PoiCategory.RESTAURANT to "Restaurants",
            PoiCategory.EV_CHARGING to "EV",
            PoiCategory.CITY_CENTER to "Cities",
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(quickCategories) { (category, label) ->
                FilterChip(
                    selected = state.selectedPoiCategory == category,
                    onClick = { controller.onSearchCategorySelected(category) },
                    label = { Text(label) },
                )
            }
        }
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
                FilterChip(
                    selected = state.searchRadiusKm == km,
                    onClick = { controller.onSearchRadiusSelected(km) },
                    label = { Text("$km km", style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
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
}

@Composable
private fun OfflinePacksPanel(
    state: NavigationUiState,
    controller: NavigationController,
    freeStorageGb: Double,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Offline Map Packs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            text = String.format(Locale.US, "%.1f GB free", freeStorageGb),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    Spacer(Modifier.height(6.dp))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(state.offlinePacks, key = { it.pack.id }) { status ->
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = status.pack.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "${status.pack.subtitle} (~${status.pack.estimatedSizeMb} MB)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    when (val dl = status.state) {
                        is PackDownloadState.NotInstalled -> {
                            OutlinedButton(onClick = { controller.downloadRegionPack(status.pack.id) }) {
                                Text("Get")
                            }
                        }
                        is PackDownloadState.Downloading -> {
                            Text(
                                text = "${dl.progressPercent}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        is PackDownloadState.Installed -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${(dl.sizeBytes / (1024L * 1024L)).coerceAtLeast(1L)} MB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                IconButton(onClick = { controller.deleteRegionPack(status.pack.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete pack")
                                }
                            }
                        }
                        is PackDownloadState.Failed -> {
                            OutlinedButton(onClick = { controller.downloadRegionPack(status.pack.id) }) {
                                Text("Retry")
                            }
                        }
                    }
                }
                val dlState = status.state
                if (dlState is PackDownloadState.Downloading) {
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { dlState.progressPercent / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (dlState is PackDownloadState.Failed) {
                    Text(
                        text = dlState.reason,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        }
    }
}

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

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Route Overview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = state.routeOptimization == RouteOptimization.FASTEST,
                            onClick = {
                                controller.setRouteOptimization(
                                    RouteOptimization.FASTEST,
                                    recalculateImmediately = true,
                                )
                            },
                            label = { Text("Fastest", style = MaterialTheme.typography.labelSmall) },
                        )
                        FilterChip(
                            selected = state.routeOptimization == RouteOptimization.SHORTEST,
                            onClick = {
                                controller.setRouteOptimization(
                                    RouteOptimization.SHORTEST,
                                    recalculateImmediately = true,
                                )
                            },
                            label = { Text("Shortest", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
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
                if (summary != null && (summary.borderCount > 0 || summary.tollOrVignetteCount > 0 || summary.tunnelCount > 0)) {
                    val parts = buildList {
                        if (summary.borderCount > 0) add("Borders: ${summary.borderCount}")
                        if (summary.tollOrVignetteCount > 0) add("Tolls: ${summary.tollOrVignetteCount}")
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
                        primary = route,
                        alternatives = state.alternativeRoutes,
                        onSelectAlternative = controller::selectAlternativeRoute,
                    )
                }
            }
        }

        // User-avoided individual sections (tap chip to restore)
        if (state.avoidedRouteSections.isNotEmpty()) {
            item {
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
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.avoidedRouteSections, key = { it.id }) { avoided ->
                            FilterChip(
                                selected = true,
                                onClick = { controller.removeAvoidedSection(avoided.id) },
                                label = {
                                    Text(
                                        text = "${avoided.label} ✕",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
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
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filterChips) { (cat, label) ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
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
                    onClick = { controller.focusOnCorridorItem(section, openedFromOverview = true) },
                )
            }
        }
    }
}

@Composable
private fun RouteAlternativesRow(
    primary: Route,
    alternatives: List<Route>,
    onSelectAlternative: (Route) -> Unit,
) {
    val primaryColor = Color(0xFF38BDF8)
    val altColors = listOf(Color(0xFF14B8A6), Color(0xFFA855F7))

    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = primaryColor.copy(alpha = 0.22f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.5.dp, primaryColor),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(primaryColor),
                    )
                    Column {
                        Text(
                            text = "Main • ${formatDuration(primary.estimatedDurationSeconds)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = formatDistance(primary.totalDistanceMeters),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        items(alternatives.withIndex().toList(), key = { it.value.id }) { (idx, alt) ->
            val accent = altColors.getOrElse(idx) { Color(0xFF14B8A6) }
            val diffMin = ((alt.estimatedDurationSeconds - primary.estimatedDurationSeconds) / 60L)
            val timeDelta = when {
                diffMin > 0L -> " (+${diffMin}m)"
                diffMin < 0L -> " (${diffMin}m)"
                else -> ""
            }
            val diffKm = (alt.totalDistanceMeters - primary.totalDistanceMeters) / 1_000.0
            val distDelta = when {
                diffKm >= 0.5 -> String.format(Locale.US, " (+%.1f km)", diffKm)
                diffKm <= -0.5 -> String.format(Locale.US, " (%.1f km)", diffKm)
                else -> ""
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                border = BorderStroke(1.5.dp, accent),
                modifier = Modifier.clickable { onSelectAlternative(alt) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                    Column {
                        Text(
                            text = "Alt ${idx + 1} • ${formatDuration(alt.estimatedDurationSeconds)}$timeDelta",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${formatDistance(alt.totalDistanceMeters)}$distDelta",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteDecisionSectionRow(
    item: CorridorTimelineItem,
    onClick: () -> Unit,
) {
    val (icon, badgeColor, typeTag) = when (item.type) {
        CorridorItemType.TOLL -> Triple(Icons.Default.EuroSymbol, Color(0xFFD97706), "Toll")
        CorridorItemType.CAR_TRAIN -> Triple(Icons.Default.Train, Color(0xFF4F46E5), "Car Train")
        CorridorItemType.FERRY -> Triple(Icons.Default.DirectionsBoat, Color(0xFF0284C7), "Ferry")
        CorridorItemType.TUNNEL -> Triple(Icons.Default.Subway, Color(0xFF7C3AED), "Tunnel")
        else -> Triple(Icons.Default.Public, Color(0xFF0EA5E9), item.type.name)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f)),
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
                modifier = Modifier.size(30.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = typeTag,
                        tint = Color.White,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val meta = buildList {
                    add("at ${formatDistance(item.routeDistanceMeters)}")
                    if (item.lengthMeters > 0.0) add("Length ${formatDistance(item.lengthMeters)}")
                    item.details?.let { add(it) }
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

@Composable
private fun VehiclePanel(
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
                Text("Vehicle & Toll Policy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Button(
                    onClick = controller::applyRouteSettings,
                    enabled = !state.isRouting,
                ) {
                    Text(if (state.hasPendingRouteSettings) "OK • Recalculate" else "OK")
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.vehicleProfile.type == VehicleType.CAR,
                    onClick = { controller.selectVehicleProfile(VehicleProfile.defaultCar()) },
                    label = { Text("Car (Auto)") },
                )
                FilterChip(
                    selected = state.vehicleProfile.type == VehicleType.CAMPER,
                    onClick = { controller.selectVehicleProfile(VehicleProfile.defaultCamper()) },
                    label = { Text("Camper") },
                )
            }
        }
        if (state.vehicleProfile.type == VehicleType.CAMPER) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DimensionStepper(
                        label = "H ${state.vehicleProfile.heightMeters}m",
                        onMinus = { controller.adjustVehicleDimensions(heightDeltaMeters = -0.1) },
                        onPlus = { controller.adjustVehicleDimensions(heightDeltaMeters = 0.1) },
                        modifier = Modifier.weight(1f),
                    )
                    DimensionStepper(
                        label = "L ${state.vehicleProfile.lengthMeters}m",
                        onMinus = { controller.adjustVehicleDimensions(lengthDeltaMeters = -0.2) },
                        onPlus = { controller.adjustVehicleDimensions(lengthDeltaMeters = 0.2) },
                        modifier = Modifier.weight(1f),
                    )
                    DimensionStepper(
                        label = "${String.format(Locale.US, "%.1ft", state.vehicleProfile.weightKg / 1000.0)}",
                        onMinus = { controller.adjustVehicleDimensions(weightDeltaKg = -250.0) },
                        onPlus = { controller.adjustVehicleDimensions(weightDeltaKg = 250.0) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        item {
            Text(
                text = "Route Optimization",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = state.routeOptimization == RouteOptimization.FASTEST,
                    onClick = { controller.setRouteOptimization(RouteOptimization.FASTEST, recalculateImmediately = false) },
                    label = { Text("Fastest (time)") },
                )
                FilterChip(
                    selected = state.routeOptimization == RouteOptimization.SHORTEST,
                    onClick = { controller.setRouteOptimization(RouteOptimization.SHORTEST, recalculateImmediately = false) },
                    label = { Text("Shortest (distance)") },
                )
            }
        }
        item {
            Text(
                text = "Default Tolls & Vignettes",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(TollHandling.WARN, TollHandling.PENALIZE, TollHandling.AVOID).forEach { mode ->
                    FilterChip(
                        selected = state.tollHandling == mode,
                        onClick = { controller.setTollHandling(mode) },
                        label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
        }
        item {
            Text(
                text = "Per-Country Vignettes & Tolls (tap: Pass ✓ → Avoid ✕ → Default)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val countries = listOf("CH", "AT", "IT", "FR", "SI", "HU", "RO", "NO", "SE", "DE")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(countries) { code ->
                    val override = state.countryTollOverrides[code]
                    val badge = when (override) {
                        TollHandling.ALLOW -> "$code ✓"
                        TollHandling.AVOID -> "$code ✕"
                        else -> code
                    }
                    FilterChip(
                        selected = override != null,
                        onClick = { controller.cycleCountryTollHandling(code) },
                        label = {
                            Text(
                                text = badge,
                                color = when (override) {
                                    TollHandling.ALLOW -> Color(0xFF10B981)
                                    TollHandling.AVOID -> Color(0xFFF43F5E)
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                fontWeight = if (override != null) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                    )
                }
            }
        }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Ferries:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilterChip(
                    selected = state.vehicleProfile.ferryPreference != FerryPreference.AVOID,
                    onClick = { controller.setFerryPreference(FerryPreference.ALLOW) },
                    label = { Text("Allow") },
                )
                FilterChip(
                    selected = state.vehicleProfile.ferryPreference == FerryPreference.AVOID,
                    onClick = { controller.setFerryPreference(FerryPreference.AVOID) },
                    label = { Text("Avoid") },
                )
            }
        }
    }
}

@Composable
private fun DimensionStepper(
    label: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "−",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier
                    .clickable(onClick = onMinus)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
            Text(text = label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            Text(
                text = "+",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier
                    .clickable(onClick = onPlus)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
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
    items: List<CorridorTimelineItem>,
    windowStartMeters: Double,
    scrollOffsetMeters: Double,
    adaptiveHorizonMeters: Double,
    totalRouteLengthMeters: Double,
    selectedItemId: String?,
    onItemClick: (CorridorTimelineItem) -> Unit,
    onScrollDeltaMeters: (Double) -> Unit,
    onResetScroll: () -> Unit,
    wideMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val safeHorizon = adaptiveHorizonMeters.coerceAtLeast(1_000.0)
    val visible = items.take(5)
    val nearestMeters = visible.firstOrNull()?.let {
        (it.routeDistanceMeters - windowStartMeters).coerceAtLeast(0.0)
    }
    val reachesDestination = totalRouteLengthMeters > 0.0 &&
        (windowStartMeters + safeHorizon) >= (totalRouteLengthMeters - 150.0)
    val railWidth = if (wideMode) 78.dp else 56.dp
    val spineWidth = if (wideMode) 8.dp else 6.dp
    val stretchWidth = if (wideMode) 11.dp else 8.dp
    val badgeRadius = if (wideMode) 18f else 15f

    val latestSafeHorizon by rememberUpdatedState(safeHorizon)
    val latestOnScrollDelta by rememberUpdatedState(onScrollDeltaMeters)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF1F242D).copy(alpha = 0.90f),
        contentColor = Color.White,
        border = BorderStroke(1.dp, Color(0xFF475569).copy(alpha = 0.65f)),
        shadowElevation = 6.dp,
        modifier = modifier
            .width(railWidth)
            .fillMaxHeight()
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    // Dragging down pulls future route events (and the finish flag) down into view;
                    // dragging up returns back toward your live vehicle position (never < 0).
                    val metersPerPx = (latestSafeHorizon / size.height.coerceAtLeast(1)).coerceAtLeast(22.0)
                    latestOnScrollDelta(dragAmount * metersPerPx)
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top cap: black-and-white checkered finish flag when destination is reached, plus horizon km
            if (reachesDestination) {
                CheckeredFinishFlagBadge(large = wideMode)
                Spacer(Modifier.height(3.dp))
            }
            Text(
                text = if (reachesDestination) {
                    formatShortKm((totalRouteLengthMeters - windowStartMeters).coerceAtLeast(0.0))
                } else {
                    formatShortKm(safeHorizon)
                },
                fontSize = if (wideMode) 12.sp else 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFCBD5E1),
            )

            // Proportional vertical route track
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clipToBounds(),
            ) {
                val trackHeight = maxHeight
                val topPad = if (wideMode) 22.dp else 18.dp
                val bottomPad = if (wideMode) 24.dp else 22.dp
                val usableHeight = (trackHeight - topPad - bottomPad).coerceAtLeast(36.dp)

                // Draw vertical spine + proportional stretch bars (tunnels, tolls, traffic, hatched closed lanes)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val topY = topPad.toPx()
                    val bottomY = size.height - bottomPad.toPx()
                    val spanPx = (bottomY - topY).coerceAtLeast(1f)

                    drawLine(
                        color = Color(0xFF64748B).copy(alpha = 0.65f),
                        start = Offset(cx, topY),
                        end = Offset(cx, bottomY),
                        strokeWidth = spineWidth.toPx(),
                        cap = StrokeCap.Round,
                    )

                    visible.filter { it.lengthMeters > 0.0 }.forEach { item ->
                        val startFrac = ((item.routeDistanceMeters - windowStartMeters) / safeHorizon)
                            .coerceIn(0.0, 1.0)
                        val endFrac = ((item.routeDistanceMeters + item.lengthMeters - windowStartMeters) / safeHorizon)
                            .coerceIn(0.0, 1.0)
                        val yStart = bottomY - (startFrac * spanPx).toFloat()
                        val yEnd = (bottomY - (endFrac * spanPx).toFloat()).coerceAtMost(yStart - 10.dp.toPx())
                        val barColor = when (item.type) {
                            CorridorItemType.TRAFFIC -> Color(0xFFEF4444)
                            CorridorItemType.CLOSED_LANE -> Color.White
                            CorridorItemType.TOLL -> Color(0xFFF59E0B)
                            CorridorItemType.TUNNEL -> Color(0xFF8B5CF6)
                            CorridorItemType.CAR_TRAIN -> Color(0xFF4F46E5)
                            CorridorItemType.FERRY -> Color(0xFF0284C7)
                            else -> Color(0xFF38BDF8)
                        }
                        drawLine(
                            color = barColor,
                            start = Offset(cx, yStart),
                            end = Offset(cx, yEnd),
                            strokeWidth = stretchWidth.toPx(),
                            cap = StrokeCap.Round,
                        )
                        if (item.type == CorridorItemType.CLOSED_LANE) {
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
                }

                // Place clickable TomTom circular event badges proportionally (avoiding overlaps & clipping)
                val maxBadgeTop = (trackHeight.value - (badgeRadius * 2f + 6f)).coerceAtLeast(0f)
                var lastPlacedY = Float.POSITIVE_INFINITY
                val minGapDp = if (wideMode) 40f else 34f
                visible.forEach { item ->
                    val frac = ((item.routeDistanceMeters - windowStartMeters) / safeHorizon)
                        .coerceIn(0.0, 1.0)
                    val idealY = topPad.value + usableHeight.value * (1f - frac.toFloat())
                    val placedY = if (lastPlacedY - idealY < minGapDp) {
                        (lastPlacedY - minGapDp).coerceAtLeast(topPad.value)
                    } else {
                        idealY
                    }
                    lastPlacedY = placedY

                    val isSelected = item.id == selectedItemId
                    val badgeTopDp = (placedY - badgeRadius).coerceIn(0f, maxBadgeTop)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = badgeTopDp.dp)
                            .clickable { onItemClick(item) },
                        contentAlignment = Alignment.Center,
                    ) {
                        TomTomCorridorBadge(
                            item = item,
                            isSelected = isSelected,
                            large = wideMode,
                        )
                    }
                }
            }

            // Bottom TomTom arrow (or scrolled offset pill; tap to snap back to live vehicle position)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable(enabled = scrollOffsetMeters > 0.0, onClick = onResetScroll),
            ) {
                Icon(
                    imageVector = Icons.Default.Navigation,
                    contentDescription = "Vehicle position",
                    tint = if (scrollOffsetMeters > 0.0) Color(0xFF38BDF8) else Color.White,
                    modifier = Modifier.size(if (wideMode) 22.dp else 18.dp),
                )
                Text(
                    text = if (scrollOffsetMeters > 0.0) {
                        "+${formatShortKm(scrollOffsetMeters)}"
                    } else {
                        nearestMeters?.let { formatShortKm(it) } ?: "—"
                    },
                    fontSize = if (wideMode) 12.sp else 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (scrollOffsetMeters > 0.0) Color(0xFF38BDF8) else Color.White,
                )
            }
        }
    }
}

@Composable
private fun CheckeredFinishFlagBadge(large: Boolean) {
    val w = if (large) 34.dp else 26.dp
    val h = if (large) 20.dp else 16.dp
    Surface(
        shape = RoundedCornerShape(5.dp),
        border = BorderStroke(1.5.dp, Color.White),
        shadowElevation = 3.dp,
        modifier = Modifier.size(width = w, height = h),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cols = 6
            val rows = 3
            val cellW = size.width / cols
            val cellH = size.height / rows
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val isBlack = (r + c) % 2 == 0
                    drawRect(
                        color = if (isBlack) Color(0xFF0F172A) else Color.White,
                        topLeft = Offset(c * cellW, r * cellH),
                        size = Size(cellW + 0.5f, cellH + 0.5f),
                    )
                }
            }
        }
    }
}

@Composable
private fun TomTomCorridorBadge(
    item: CorridorTimelineItem,
    isSelected: Boolean,
    large: Boolean = false,
) {
    val ringBorder = if (isSelected) {
        BorderStroke(2.5.dp, Color(0xFF38BDF8))
    } else {
        BorderStroke(1.5.dp, Color.White)
    }

    val fromCode = item.fromCountryCode
    val toCode = item.toCountryCode
    if (item.type == CorridorItemType.BORDER && fromCode != null && toCode != null) {
        // Vertical driving order along the upward spine: entering flag on TOP, leaving flag on BOTTOM
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF0F172A),
            border = ringBorder,
            shadowElevation = 4.dp,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = if (large) 7.dp else 5.dp, vertical = 2.dp),
            ) {
                Text(
                    text = countryFlagEmoji(toCode),
                    fontSize = if (large) 13.sp else 11.sp,
                    lineHeight = if (large) 14.sp else 12.sp,
                )
                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.35f),
                    modifier = Modifier.width(if (large) 18.dp else 14.dp),
                )
                Text(
                    text = countryFlagEmoji(fromCode),
                    fontSize = if (large) 13.sp else 11.sp,
                    lineHeight = if (large) 14.sp else 12.sp,
                )
            }
        }
        return
    }

    val (icon, bgColor, iconTint) = when (item.type) {
        CorridorItemType.FUEL -> Triple(Icons.Default.LocalGasStation, Color(0xFF1D4ED8), Color.White)
        CorridorItemType.PARKING -> Triple(Icons.Default.LocalParking, Color(0xFF059669), Color.White)
        CorridorItemType.TOLL -> Triple(Icons.Default.EuroSymbol, Color(0xFFD97706), Color.White)
        CorridorItemType.TUNNEL -> Triple(Icons.Default.Subway, Color(0xFF7C3AED), Color.White)
        CorridorItemType.CAR_TRAIN -> Triple(Icons.Default.Train, Color(0xFF4F46E5), Color.White)
        CorridorItemType.FERRY -> Triple(Icons.Default.DirectionsBoat, Color(0xFF0284C7), Color.White)
        CorridorItemType.TRAFFIC -> Triple(Icons.Default.Warning, Color(0xFFDC2626), Color.White)
        CorridorItemType.CLOSED_LANE -> Triple(Icons.Default.RemoveRoad, Color.White, Color(0xFF0F172A))
        CorridorItemType.DIVERSION -> Triple(Icons.AutoMirrored.Filled.AltRoute, Color(0xFF10B981), Color.White)
        CorridorItemType.BORDER -> Triple(Icons.Default.Public, Color(0xFF0284C7), Color.White)
    }

    Surface(
        shape = CircleShape,
        color = bgColor,
        border = ringBorder,
        shadowElevation = 4.dp,
        modifier = Modifier.size(if (large) 36.dp else 30.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = item.label,
                tint = iconTint,
                modifier = Modifier.size(if (large) 21.dp else 17.dp),
            )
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
    val accentColor = when (incident.severity) {
        TrafficSeverity.CLOSED -> Color(0xFFDC2626)
        TrafficSeverity.SEVERE -> Color(0xFFEF4444)
        TrafficSeverity.MODERATE -> Color(0xFFF97316)
        TrafficSeverity.LOW -> Color(0xFFEAB308)
    }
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
    if (meters >= 10_000.0) {
        String.format(Locale.US, "%.0fkm", meters / 1_000.0)
    } else if (meters >= 1_000.0) {
        String.format(Locale.US, "%.1fkm", meters / 1_000.0)
    } else {
        "${meters.toInt()}m"
    }

@Composable
private fun SettingsPanel(
    state: NavigationUiState,
    controller: NavigationController,
    appVersion: String,
    nativeCoreStatus: String,
    powerSnapshot: PowerDiagnosticsSnapshot,
    onDumpThreads: () -> Unit,
) {
    var apiKeyDraft by remember(state.mapTilerApiKey) { mutableStateOf(state.mapTilerApiKey) }
    var tomTomKeyDraft by remember(state.tomTomApiKey) { mutableStateOf(state.tomTomApiKey) }
    var showTomTomKeyEditor by remember(state.tomTomApiKey.isBlank()) {
        mutableStateOf(state.tomTomApiKey.isBlank())
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("Settings & Diagnostics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            val ttBadge = if (state.tomTomApiKey.isNotBlank()) {
                "TomTom Live: Active ✓"
            } else {
                "TomTom Live: Tap to add key"
            }
            Text(
                text = "Map: ${state.activeStyle.displayName} • $ttBadge",
                style = MaterialTheme.typography.labelSmall,
                color = if (state.tomTomApiKey.isNotBlank()) Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { showTomTomKeyEditor = !showTomTomKeyEditor }
                    .padding(vertical = 2.dp),
            )
        }
        if (showTomTomKeyEditor) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = tomTomKeyDraft,
                        onValueChange = { tomTomKeyDraft = it },
                        label = { Text("TomTom API Key (Traffic & POIs)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            controller.setTomTomApiKey(tomTomKeyDraft)
                            if (tomTomKeyDraft.isNotBlank()) {
                                showTomTomKeyEditor = false
                            }
                        },
                    ) {
                        Text("Save")
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MapThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.mapTheme == mode,
                        onClick = { controller.setMapTheme(mode) },
                        label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = state.preferredProvider == MapProviderId.MAPTILER,
                    onClick = { controller.setPreferredProvider(MapProviderId.MAPTILER) },
                    label = { Text("MapTiler") },
                )
                FilterChip(
                    selected = state.preferredProvider == MapProviderId.OPEN_FREE_MAP,
                    onClick = { controller.setPreferredProvider(MapProviderId.OPEN_FREE_MAP) },
                    label = { Text("OpenFreeMap") },
                )
                FilterChip(
                    selected = state.terrainHillshadeEnabled,
                    onClick = controller::toggleTerrainHillshade,
                    label = { Text("Relief") },
                )
            }
        }
        item {
            Text(
                text = "Map & Route Bar POIs (tap to toggle)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(PoiCategory.entries) { cat ->
                    FilterChip(
                        selected = cat in state.panPoiCategories,
                        onClick = { controller.togglePanPoiCategory(cat) },
                        label = {
                            Text(
                                cat.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() },
                            )
                        },
                    )
                }
            }
        }
        item {
            Text(
                text = "Route Bar POI Proximity (no-detour radius)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    CorridorProximityPreset.TIGHT to "Tight (250m)",
                    CorridorProximityPreset.NORMAL to "Normal",
                    CorridorProximityPreset.WIDE to "Wide",
                ).forEach { (preset, label) ->
                    FilterChip(
                        selected = state.corridorProximity == preset,
                        onClick = { controller.setCorridorProximity(preset) },
                        label = { Text(label) },
                    )
                }
            }
        }
        item {
            Text(
                text = "Corridor Rail Lookahead & Event Types",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(50_000.0 to "50 km", 100_000.0 to "100 km", 200_000.0 to "200 km").forEach { (meters, label) ->
                    FilterChip(
                        selected = state.corridorLookaheadMeters == meters,
                        onClick = { controller.setCorridorLookaheadMeters(meters) },
                        label = { Text(label) },
                    )
                }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CorridorItemType.entries) { type ->
                    FilterChip(
                        selected = type in state.enabledCorridorTypes,
                        onClick = { controller.toggleCorridorItemType(type) },
                        label = {
                            Text(
                                type.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() },
                            )
                        },
                    )
                }
            }
        }
        item {
            // Live Power, Thermal & Thread Diagnostics for tomorrow's real car drive
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val sign = if (powerSnapshot.currentMa >= 0) "+" else ""
                        Text(
                            text = "Power: ${powerSnapshot.batteryPercent}% (${powerSnapshot.chargeSource}) • ${sign}${powerSnapshot.currentMa} mA • ${String.format(Locale.US, "%.1f°C", powerSnapshot.temperatureC)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Threads: ${powerSnapshot.threadCount} • Heap: ${powerSnapshot.heapUsedMb} MB • Log: ${powerSnapshot.logFileName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(onClick = onDumpThreads) {
                        Text("Dump")
                    }
                }
            }
        }
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = apiKeyDraft,
                    onValueChange = { apiKeyDraft = it },
                    label = { Text("MapTiler API Key (optional)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { controller.setMapTilerApiKey(apiKeyDraft) }) {
                    Text("Apply")
                }
            }
        }
        item {
            Text(
                text = "Veyo v$appVersion • $nativeCoreStatus",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MapTapActionMenu(
    hasActiveRoute: Boolean,
    tappedPoint: com.veyo.nav.domain.model.GeoPoint,
    tappedLabel: String? = null,
    onRouteHere: () -> Unit,
    onSetAsStart: () -> Unit,
    onAddStop: () -> Unit,
    onExtendDestination: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tappedLabel ?: if (hasActiveRoute) "Modify Route at Point C" else "Selected Map Point",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.5f, %.5f",
                            tappedPoint.latitude,
                            tappedPoint.longitude,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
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
