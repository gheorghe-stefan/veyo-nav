package com.veyo.nav.ui

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RoundaboutRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Straight
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.TurnLeft
import androidx.compose.material.icons.filled.TurnRight
import androidx.compose.material.icons.filled.TurnSlightLeft
import androidx.compose.material.icons.filled.TurnSlightRight
import androidx.compose.material.icons.filled.UTurnLeft
import androidx.compose.material3.Button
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.veyo.nav.domain.model.AccessPointResolver
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.domain.model.MapProviderId
import com.veyo.nav.domain.model.MapThemeMode
import com.veyo.nav.domain.model.PackDownloadState
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.PositionSource
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.TurnInstruction
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.model.VehicleType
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
) {
    val state by controller.uiState.collectAsState()
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Full-screen MapLibre canvas (auto 3D navi camera <-> 2D pan mode + 3D buildings + DEM hillshade)
        MapLibreCanvas(
            styleUri = state.activeStyle.styleUri,
            isNightTheme = state.activeStyle.effectiveTheme == MapThemeMode.NIGHT,
            terrainHillshadeEnabled = state.terrainHillshadeEnabled,
            origin = state.origin,
            destination = state.destination,
            intermediateWaypoints = state.intermediateWaypoints,
            pendingMapTap = state.pendingMapTap,
            activeRoute = state.activeRoute,
            vehiclePosition = state.vehiclePosition,
            vehicleBearingDegrees = state.vehicleBearingDegrees,
            positionSource = state.positionSource,
            isDemoDriving = state.isDemoDriving,
            isCameraFollowing = state.isCameraFollowing,
            cameraCenterRequestId = state.cameraCenterRequestId,
            onMapClick = controller::onMapTapped,
            onUserPannedMap = controller::onUserPannedMap,
            onStyleLoadFailed = controller::onStyleLoadFailed,
            modifier = Modifier.fillMaxSize(),
        )

        if (isLandscape) {
            LandscapeHudOverlay(
                state = state,
                controller = controller,
                appVersion = appVersion,
                nativeCoreStatus = nativeCoreStatus,
                freeStorageGb = freeStorageGb,
            )
        } else {
            PortraitHudOverlay(
                state = state,
                controller = controller,
                appVersion = appVersion,
                nativeCoreStatus = nativeCoreStatus,
                freeStorageGb = freeStorageGb,
            )
        }
    }
}

@Composable
private fun PortraitHudOverlay(
    state: NavigationUiState,
    controller: NavigationController,
    appVersion: String,
    nativeCoreStatus: String,
    freeStorageGb: Double,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Top Stack: Live Turn-by-Turn Guidance Banner + Speed / Controls HUD
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val activeInstruction = state.activeInstruction
            if (activeInstruction != null && state.activeRoute != null) {
                TurnGuidanceBanner(
                    instruction = activeInstruction,
                    positionSource = state.positionSource,
                    positionConfidence = state.positionConfidence,
                    isVoiceMuted = state.isVoiceMuted,
                    onToggleMute = controller::toggleVoiceMute,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SpeedHudCluster(
                        currentSpeedKmh = state.currentSpeedKmh,
                        speedLimitKmh = state.currentSpeedLimitKmh,
                    )
                    OfflineReadyBadge(state.isOriginCoveredOffline)
                    StatusBannerPill(state.statusBanner, controller::dismissBanner)
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    QuickMapActionButtons(state, controller)
                }
            }
        }

        // Bottom Stack: Re-center Pill + Map Tap Menu / Active Panel + Demo Drive Bar + Minimal 5-Icon Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!state.isCameraFollowing) {
                RecenterPill(
                    onClick = controller::requestCenterOnVehicle,
                    modifier = Modifier.align(Alignment.Start),
                )
            }

            val tapped = state.pendingMapTap
            if (tapped != null) {
                MapTapActionMenu(
                    hasActiveRoute = state.activeRoute != null,
                    tappedPoint = tapped,
                    onRouteHere = controller::routeToPendingTap,
                    onSetAsStart = controller::setPendingTapAsStart,
                    onAddStop = controller::addPendingTapAsWaypoint,
                    onExtendDestination = controller::extendRouteToPendingTap,
                    onDismiss = controller::dismissMapTapMenu,
                )
            } else if (state.activePanel != NavPanel.NONE) {
                ActivePanelCard(
                    state = state,
                    controller = controller,
                    appVersion = appVersion,
                    nativeCoreStatus = nativeCoreStatus,
                    freeStorageGb = freeStorageGb,
                )
            }

            if (state.activeRoute != null) {
                DemoDriveBar(
                    state = state,
                    onTogglePlay = controller::toggleDemoDrive,
                    onCycleMultiplier = controller::cycleDemoSpeedMultiplier,
                    onToggleTunnel = controller::toggleTunnelDropout,
                    onToggleOffRoute = controller::toggleOffRouteDrift,
                    onClearRoute = controller::clearRoute,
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
            )
        }
    }
}

@Composable
private fun LandscapeHudOverlay(
    state: NavigationUiState,
    controller: NavigationController,
    appVersion: String,
    nativeCoreStatus: String,
    freeStorageGb: Double,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        // Left driving area: compact Turn Banner + Speed HUD top-left; Re-center pill bottom-left
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .widthIn(max = 310.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val activeInstruction = state.activeInstruction
            if (activeInstruction != null && state.activeRoute != null) {
                TurnGuidanceBanner(
                    instruction = activeInstruction,
                    positionSource = state.positionSource,
                    positionConfidence = state.positionConfidence,
                    isVoiceMuted = state.isVoiceMuted,
                    onToggleMute = controller::toggleVoiceMute,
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
            RecenterPill(
                onClick = controller::requestCenterOnVehicle,
                modifier = Modifier.align(Alignment.BottomStart),
            )
        }

        // Right-side HUD dock: Quick controls + Panel / Map Tap Menu + Demo Drive + 5-Icon bar
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(276.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            ) {
                QuickMapActionButtons(state, controller)
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val tapped = state.pendingMapTap
                if (tapped != null) {
                    MapTapActionMenu(
                        hasActiveRoute = state.activeRoute != null,
                        tappedPoint = tapped,
                        onRouteHere = controller::routeToPendingTap,
                        onSetAsStart = controller::setPendingTapAsStart,
                        onAddStop = controller::addPendingTapAsWaypoint,
                        onExtendDestination = controller::extendRouteToPendingTap,
                        onDismiss = controller::dismissMapTapMenu,
                    )
                } else if (state.activePanel != NavPanel.NONE) {
                    ActivePanelCard(
                        state = state,
                        controller = controller,
                        appVersion = appVersion,
                        nativeCoreStatus = nativeCoreStatus,
                        freeStorageGb = freeStorageGb,
                        maxHeightDp = 175,
                    )
                }

                if (state.activeRoute != null) {
                    DemoDriveBar(
                        state = state,
                        onTogglePlay = controller::toggleDemoDrive,
                        onCycleMultiplier = controller::cycleDemoSpeedMultiplier,
                        onToggleTunnel = controller::toggleTunnelDropout,
                        onToggleOffRoute = controller::toggleOffRouteDrift,
                        onClearRoute = controller::clearRoute,
                    )
                } else if (state.activePanel == NavPanel.NONE && state.pendingMapTap == null) {
                    TapHintPill(
                        isRouting = state.isRouting,
                        modifier = Modifier.align(Alignment.End),
                    )
                }

                MinimalIconBar(
                    activePanel = state.activePanel,
                    onSelect = controller::togglePanel,
                    compact = true,
                )
            }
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
        IconButton(onClick = { controller.togglePanel(NavPanel.SEARCH) }) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search POIs",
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
        IconButton(onClick = { controller.togglePanel(NavPanel.PACKS) }) {
            Icon(
                imageVector = Icons.Default.CloudDownload,
                contentDescription = "Offline Packs",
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
        IconButton(onClick = controller::toggleDayNightQuick) {
            Icon(
                imageVector = if (state.activeStyle.effectiveTheme == MapThemeMode.NIGHT) {
                    Icons.Default.LightMode
                } else {
                    Icons.Default.DarkMode
                },
                contentDescription = "Toggle Day/Night",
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
        IconButton(onClick = controller::requestCenterOnVehicle) {
            Icon(
                imageVector = Icons.Default.MyLocation,
                contentDescription = "Center map",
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
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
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
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "km/h",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    onTogglePlay: () -> Unit,
    onCycleMultiplier: () -> Unit,
    onToggleTunnel: () -> Unit,
    onToggleOffRoute: () -> Unit,
    onClearRoute: () -> Unit,
) {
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(onClick = onTogglePlay) {
                        Icon(
                            imageVector = if (state.isDemoDriving) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (state.isDemoDriving) "Pause Demo" else "Play Demo",
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (state.isDemoDriving) "Pause" else "Demo")
                    }

                    OutlinedButton(onClick = onCycleMultiplier) {
                        Text("${state.demoSpeedMultiplier.toInt()}×")
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatDistance(state.remainingDistanceMeters),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = state.vehicleProfile.type.name.lowercase()
                            .replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                IconButton(onClick = onClearRoute) {
                    Icon(Icons.Default.Close, contentDescription = "Clear route")
                }
            }

            if (state.isDemoDriving) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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

@Composable
private fun TurnGuidanceBanner(
    instruction: TurnInstruction,
    positionSource: PositionSource,
    positionConfidence: Double,
    isVoiceMuted: Boolean,
    onToggleMute: () -> Unit,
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
            IconButton(onClick = onToggleMute) {
                Icon(
                    imageVector = if (isVoiceMuted) {
                        Icons.AutoMirrored.Filled.VolumeOff
                    } else {
                        Icons.AutoMirrored.Filled.VolumeUp
                    },
                    contentDescription = if (isVoiceMuted) "Unmute voice" else "Mute voice",
                    tint = Color.White,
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
private fun MinimalIconBar(
    activePanel: NavPanel,
    onSelect: (NavPanel) -> Unit,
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
private fun ActivePanelCard(
    state: NavigationUiState,
    controller: NavigationController,
    appVersion: String,
    nativeCoreStatus: String,
    freeStorageGb: Double,
    maxHeightDp: Int = 320,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeightDp.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            when (state.activePanel) {
                NavPanel.ROUTE -> RoutePanel(state, controller)
                NavPanel.GUIDANCE -> GuidancePanel(state)
                NavPanel.TRAFFIC -> TrafficPanel()
                NavPanel.VEHICLE -> VehiclePanel(state, controller)
                NavPanel.SETTINGS -> SettingsPanel(state, controller, appVersion, nativeCoreStatus)
                NavPanel.SEARCH -> SearchPanel(state, controller)
                NavPanel.PACKS -> OfflinePacksPanel(state, controller, freeStorageGb)
                NavPanel.NONE -> Unit
            }
        }
    }
}

@Composable
private fun SearchPanel(
    state: NavigationUiState,
    controller: NavigationController,
) {
    Text("Search POIs & Places", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(6.dp))
    OutlinedTextField(
        value = state.searchQuery,
        onValueChange = controller::onSearchQueryChanged,
        placeholder = { Text("Camping, parking, restaurant, city...") },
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
        PoiCategory.CAMPING to "Campings",
        PoiCategory.PARKING to "Parkings",
        PoiCategory.RESTAURANT to "Restaurants",
        PoiCategory.CITY_CENTER to "Cities",
        PoiCategory.REST_AREA to "Rest Areas",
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
    Spacer(Modifier.height(6.dp))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(state.searchResults, key = { it.id }) { poi ->
            val distance = RouteGeometry.distanceMeters(state.vehiclePosition, poi.centroid)
            val resolvedAp = AccessPointResolver.resolve(poi, state.vehicleProfile)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { controller.onPoiSelected(poi) }
                    .padding(vertical = 6.dp, horizontal = 4.dp),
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
                    text = "${poi.category.name.lowercase().replace('_', ' ')}$apHint",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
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
    Text("Route", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(6.dp))
    val route = state.activeRoute
    if (route == null) {
        Text(
            text = "No active route. Tap anywhere on the map or use Search (🔍) to plan a paved route.",
            style = MaterialTheme.typography.bodySmall,
        )
    } else {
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
        if (state.alternativeRoutes.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.alternativeRoutes.forEachIndexed { idx, alt ->
                    OutlinedButton(onClick = { controller.selectAlternativeRoute(alt) }) {
                        Text("Alt ${idx + 1}: ${formatDistance(alt.totalDistanceMeters)}")
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Saved atomically for automatic crash recovery.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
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
private fun TrafficPanel() {
    Text("Traffic", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(6.dp))
    Text(
        text = "ITrafficProvider stub active. 0 incidents reported — live DATEX II / traffic feeds land in M5.",
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun VehiclePanel(
    state: NavigationUiState,
    controller: NavigationController,
) {
    Text("Vehicle Profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = state.vehicleProfile.type == VehicleType.CAR,
            onClick = { controller.selectVehicleProfile(VehicleProfile.defaultCar()) },
            label = { Text("Car (Auto)") },
        )
        FilterChip(
            selected = state.vehicleProfile.type == VehicleType.CAMPER,
            onClick = { controller.selectVehicleProfile(VehicleProfile.defaultCamper()) },
            label = { Text("Camper (6.2m / 2.5m / 3.5t)") },
        )
    }
    Spacer(Modifier.height(6.dp))
    Text(
        text = "Dimensions: L ${state.vehicleProfile.lengthMeters}m • H ${state.vehicleProfile.heightMeters}m • W ${state.vehicleProfile.widthMeters}m • ${state.vehicleProfile.weightKg.toInt()} kg",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SettingsPanel(
    state: NavigationUiState,
    controller: NavigationController,
    appVersion: String,
    nativeCoreStatus: String,
) {
    var apiKeyDraft by remember(state.mapTilerApiKey) { mutableStateOf(state.mapTilerApiKey) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = "Active map: ${state.activeStyle.displayName}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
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
                Column {
                    Text(
                        text = if (hasActiveRoute) "Modify Route at Point C" else "Selected Map Point",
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
