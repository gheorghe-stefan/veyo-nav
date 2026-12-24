package com.veyo.nav.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.veyo.nav.domain.model.MapProviderId
import com.veyo.nav.domain.model.MapThemeMode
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
) {
    val state by controller.uiState.collectAsState()

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Full-screen MapLibre 2D canvas
        MapLibreCanvas(
            styleUri = state.activeStyle.styleUri,
            origin = state.origin,
            destination = state.destination,
            activeRoute = state.activeRoute,
            vehiclePosition = state.vehiclePosition,
            isDemoDriving = state.isDemoDriving,
            isCameraFollowing = state.isCameraFollowing,
            cameraCenterRequestId = state.cameraCenterRequestId,
            onMapClick = controller::onMapTapped,
            onUserPannedMap = controller::onUserPannedMap,
            onStyleLoadFailed = controller::onStyleLoadFailed,
            modifier = Modifier.fillMaxSize(),
        )

        // 2. Top HUD: Speed + European Speed Limit Sign (left) and Day/Night + Center buttons (right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SpeedHudCluster(
                    currentSpeedKmh = state.currentSpeedKmh,
                    speedLimitKmh = state.currentSpeedLimitKmh,
                )
                if (state.statusBanner != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f),
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        shadowElevation = 3.dp,
                        modifier = Modifier.clickable { controller.dismissBanner() },
                    ) {
                        Text(
                            text = state.statusBanner!!,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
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
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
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
        }

        // 3. Bottom Stack: Re-center Pill + Active Panel + Demo Drive Bar + Minimal 5-Icon Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!state.isCameraFollowing) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    contentColor = MaterialTheme.colorScheme.primary,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.Start)
                        .clickable { controller.requestCenterOnVehicle() },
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

            if (state.activePanel != NavPanel.NONE) {
                ActivePanelCard(
                    state = state,
                    controller = controller,
                    appVersion = appVersion,
                    nativeCoreStatus = nativeCoreStatus,
                )
            }

            if (state.activeRoute != null) {
                DemoDriveBar(
                    state = state,
                    onTogglePlay = controller::toggleDemoDrive,
                    onCycleMultiplier = controller::cycleDemoSpeedMultiplier,
                    onClearRoute = controller::clearRoute,
                )
            } else if (state.activePanel == NavPanel.NONE) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    shadowElevation = 3.dp,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(
                        text = "Tap anywhere on the map to route from current origin",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }

            MinimalIconBar(
                activePanel = state.activePanel,
                onSelect = controller::togglePanel,
            )
        }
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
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
    }
}

@Composable
private fun MinimalIconBar(
    activePanel: NavPanel,
    onSelect: (NavPanel) -> Unit,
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
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            IconBarItem(Icons.AutoMirrored.Filled.AltRoute, "Route", activePanel == NavPanel.ROUTE) {
                onSelect(NavPanel.ROUTE)
            }
            IconBarItem(Icons.Default.Navigation, "Turns", activePanel == NavPanel.GUIDANCE) {
                onSelect(NavPanel.GUIDANCE)
            }
            IconBarItem(Icons.Default.Traffic, "Traffic", activePanel == NavPanel.TRAFFIC) {
                onSelect(NavPanel.TRAFFIC)
            }
            IconBarItem(Icons.Default.DirectionsCar, "Vehicle", activePanel == NavPanel.VEHICLE) {
                onSelect(NavPanel.VEHICLE)
            }
            IconBarItem(Icons.Default.Settings, "Settings", activePanel == NavPanel.SETTINGS) {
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
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

@Composable
private fun ActivePanelCard(
    state: NavigationUiState,
    controller: NavigationController,
    appVersion: String,
    nativeCoreStatus: String,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            when (state.activePanel) {
                NavPanel.ROUTE -> RoutePanel(state)
                NavPanel.GUIDANCE -> GuidancePanel(state)
                NavPanel.TRAFFIC -> TrafficPanel()
                NavPanel.VEHICLE -> VehiclePanel(state, controller)
                NavPanel.SETTINGS -> SettingsPanel(state, controller, appVersion, nativeCoreStatus)
                NavPanel.NONE -> Unit
            }
        }
    }
}

@Composable
private fun RoutePanel(state: NavigationUiState) {
    Text("Route", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(6.dp))
    val route = state.activeRoute
    if (route == null) {
        Text(
            text = "No active route. Tap anywhere on the map to plan an A→B route from your origin.",
            style = MaterialTheme.typography.bodySmall,
        )
    } else {
        Text(route.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Text(
            text = "Distance: ${formatDistance(route.totalDistanceMeters)} • ETA: ${formatDuration(route.estimatedDurationSeconds)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "Session persisted automatically for crash recovery.",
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
        text = "ITrafficProvider stub active (M1). 0 incidents reported — live DATEX II / traffic feeds land in M5.",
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
