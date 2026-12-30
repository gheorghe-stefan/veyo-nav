package com.veyo.nav.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeMute
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AirportShuttle
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EuroSymbol
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HolidayVillage
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RemoveRoad
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Subway
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ZoomInMap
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.veyo.nav.data.update.AppReleaseInfo
import com.veyo.nav.data.update.GitHubAppUpdateChecker
import com.veyo.nav.data.update.UpdateCheckOutcome
import com.veyo.nav.diagnostics.PowerDiagnosticsSnapshot
import com.veyo.nav.update.ApkDownloadResult
import com.veyo.nav.update.ApkInstallLaunchResult
import com.veyo.nav.update.AppUpdateInstaller
import kotlinx.coroutines.launch
import java.io.File
import com.veyo.nav.domain.model.BadgeCatalog
import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.CorridorProximityPreset
import com.veyo.nav.domain.model.FerryPreference
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.MapProviderId
import com.veyo.nav.domain.model.MapThemeMode
import com.veyo.nav.domain.model.PackDownloadState
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.RouteOptimization
import com.veyo.nav.domain.model.SavedPlace
import com.veyo.nav.domain.model.TollHandling
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.model.VehicleType
import com.veyo.nav.domain.model.VoiceGuidanceMode
import com.veyo.nav.state.NavigationUiState
import com.veyo.nav.state.SettingsDraft
import java.util.Locale

enum class SettingsScreen {
    HUB,
    PLANNING,
    PLANNING_COUNTRIES,
    POIS_AND_BAR,
    POIS_MAP,
    POIS_ROUTE_BAR,
    SAVED_PLACES,
    VEHICLE,
    MAP_DISPLAY,
    SERVICES_OTHER,
    SERVICES_KEYS,
    LOGBOOK_STATS,
    LOGBOOK_BADGES,
    LOGBOOK_HEATMAP,
}

private data class SettingsStackEntry(
    val screen: SettingsScreen,
    val entrySnapshot: SettingsDraft,
)

private val ACCENT_BLUE = Color(0xFF0284C7)
private val ACCENT_SKY = Color(0xFF0EA5E9)
private val ACCENT_EMERALD = Color(0xFF059669)
private val ACCENT_CRIMSON = Color(0xFFDC2626)

/**
 * High-contrast selectable pill button used across the entire app (replaces low-contrast Material3 FilterChip).
 * - Selected: vivid solid fill + leading checkmark + bold white text + elevation
 * - Unselected: flat muted surface + thin hairline border + muted text
 * - Disabled: 38% opacity
 */
@Composable
fun VeyoChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    activeColor: Color = ACCENT_BLUE,
    leadingIcon: ImageVector? = null,
    showCheckWhenSelected: Boolean = true,
    compact: Boolean = false,
) {
    val bgColor = if (selected) {
        activeColor
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    val contentColor = if (selected) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = if (selected) {
        Color.White.copy(alpha = 0.42f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        contentColor = contentColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        shadowElevation = if (selected && enabled) 3.dp else 0.dp,
        modifier = modifier
            .alpha(if (enabled) 1f else 0.38f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 10.dp else 12.dp,
                vertical = if (compact) 8.dp else 10.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        ) {
            if (selected && showCheckWhenSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(if (compact) 17.dp else 19.dp),
                )
            } else if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(if (compact) 17.dp else 19.dp),
                )
            }
            Text(
                text = label,
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Stylized European road-sign tunnel portal icon (white portal facade with clean empty/hollow arched
 * tunnel interior showing the light-blue circle background underneath).
 */
@Composable
fun TunnelPortalIcon(
    modifier: Modifier = Modifier,
    portalColor: Color = Color.White,
    interiorColor: Color = ACCENT_SKY,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val padX = w * 0.10f
        val topY = h * 0.14f
        val botY = h * 0.88f

        // Outer stylized white tunnel facade (rounded hill/portal top, flat base)
        val outer = Path().apply {
            moveTo(padX, botY)
            lineTo(padX, h * 0.50f)
            cubicTo(
                padX, topY,
                w - padX, topY,
                w - padX, h * 0.50f,
            )
            lineTo(w - padX, botY)
            close()
        }
        drawPath(path = outer, color = portalColor)

        // Clean empty/hollow tunnel opening inside showing the light-blue interior
        val archHalfW = w * 0.23f
        val archTopY = h * 0.36f
        val archSpringY = h * 0.58f
        val cx = w * 0.5f
        val hollow = Path().apply {
            moveTo(cx - archHalfW, botY + 0.5f)
            lineTo(cx - archHalfW, archSpringY)
            cubicTo(
                cx - archHalfW, archTopY,
                cx + archHalfW, archTopY,
                cx + archHalfW, archSpringY,
            )
            lineTo(cx + archHalfW, botY + 0.5f)
            close()
        }
        drawPath(path = hollow, color = interiorColor)

        // Subtle crisp white road baseline framing the portal entrance
        drawLine(
            color = portalColor,
            start = Offset(padX * 0.8f, botY),
            end = Offset(w - padX * 0.8f, botY),
            strokeWidth = (h * 0.08f).coerceAtLeast(1.2f),
            cap = StrokeCap.Round,
        )
    }
}

/**
 * High-contrast binary ON/OFF row with a clear circular icon badge, accented border when ON,
 * and a vivid blue/slate Material3 Switch.
 */
@Composable
fun VeyoToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconBadgeColor: Color = ACCENT_SKY,
    customIconContent: (@Composable (checked: Boolean) -> Unit)? = null,
    enabled: Boolean = true,
) {
    val bgColor = if (checked) {
        ACCENT_BLUE.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
    }
    val borderColor = if (checked) {
        ACCENT_BLUE.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(if (checked) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.38f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (icon != null || customIconContent != null) {
                Surface(
                    shape = CircleShape,
                    color = if (checked) iconBadgeColor else MaterialTheme.colorScheme.surfaceVariant,
                    border = if (checked) BorderStroke(1.5.dp, Color.White) else null,
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (customIconContent != null) {
                            customIconContent(checked)
                        } else if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (checked) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                    color = if (checked) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = if (enabled) onCheckedChange else null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = ACCENT_BLUE,
                    checkedBorderColor = ACCENT_BLUE,
                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                    uncheckedBorderColor = MaterialTheme.colorScheme.outline,
                ),
            )
        }
    }
}

/**
 * Hierarchical Settings modal content:
 * - Level 1: Settings Hub (5 categories + final OK • Apply)
 * - Level 2: Category screen (Planning Criteria, POIs & Route Bar, Vehicle Profile, Map & Display, Services & Other)
 * - Level 3: Dedicated option screen (Country Vignettes grid, Map POIs toggles, Route Bar Events toggles, Live API Keys)
 *
 * Sub-screen OK keeps changes in the draft and steps back up one level.
 * Sub-screen Cancel reverts that sub-screen's changes and steps back up one level.
 * Hub OK commits all accumulated draft changes atomically and closes Settings.
 */
@Composable
fun SettingsFlowPanel(
    state: NavigationUiState,
    initialScreen: SettingsScreen,
    appVersion: String,
    powerSnapshot: PowerDiagnosticsSnapshot,
    onDumpThreads: () -> Unit,
    onResetNetworkCounters: () -> Unit = {},
    onSelectSavedPlace: (SavedPlace) -> Unit = {},
    onRenameSavedPlace: (String, String) -> Unit = { _, _ -> },
    onDeleteSavedPlace: (String) -> Unit = {},
    onOpenOfflinePacks: () -> Unit = {},
    onExportSettingsJson: () -> String = { "" },
    onImportSettingsJson: (String?) -> Boolean = { false },
    onExportLogbookJson: () -> String = { "" },
    onImportLogbookJson: (String?) -> Boolean = { false },
    onUpdateShareCode: (String) -> Boolean = { false },
    onConsumePendingBadgeHighlight: () -> Unit = {},
    onApplyDraft: (SettingsDraft) -> Unit,
    onCancelAll: () -> Unit,
) {
    var baseDraft by remember(initialScreen) { mutableStateOf(state.toSettingsDraft()) }
    var draft by remember(initialScreen) { mutableStateOf(baseDraft) }
    val stack = remember(initialScreen) {
        mutableStateListOf<SettingsStackEntry>().apply {
            add(SettingsStackEntry(SettingsScreen.HUB, baseDraft))
            if (initialScreen != SettingsScreen.HUB) {
                add(SettingsStackEntry(initialScreen, baseDraft))
            }
        }
    }

    LaunchedEffect(
        state.mapTilerApiKey,
        state.tomTomApiKey,
        state.mapTheme,
        state.preferredProvider,
        state.savedPlaces,
        state.tollHandling,
        state.countryTollOverrides,
        state.corridorLookaheadMeters,
        state.corridorProximity,
        state.voiceGuidanceMode,
        state.panPoiCategories,
        state.enabledCorridorTypes,
        state.terrainHillshadeEnabled,
        state.autoZoomEnabled,
        state.preferred3dTiltDegrees,
        state.routeOptimization,
        state.carProfile,
        state.camperProfile,
        state.vehicleProfile,
    ) {
        val fresh = state.toSettingsDraft()
        if (fresh != baseDraft && draft == baseDraft) {
            baseDraft = fresh
            draft = fresh
            for (i in stack.indices) {
                stack[i] = stack[i].copy(entrySnapshot = fresh)
            }
        }
    }

    val currentEntry = stack.last()
    val currentScreen = currentEntry.screen
    val isHub = currentScreen == SettingsScreen.HUB
    val totalChanges = draft.changeCountFrom(baseDraft)
    val subScreenChanges = draft.changeCountFrom(currentEntry.entrySnapshot)

    fun pushScreen(next: SettingsScreen) {
        stack.add(SettingsStackEntry(next, draft))
    }

    fun popKeepingChanges() {
        if (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
        }
    }

    fun popRevertingSubScreen() {
        if (stack.size > 1) {
            val popped = stack.removeAt(stack.lastIndex)
            draft = popped.entrySnapshot
        } else {
            onCancelAll()
        }
    }

    BackHandler(enabled = true) {
        if (isHub) {
            onCancelAll()
        } else {
            popRevertingSubScreen()
        }
    }

    val screenTitle = when (currentScreen) {
        SettingsScreen.HUB -> "Settings"
        SettingsScreen.PLANNING -> "Planning Criteria"
        SettingsScreen.PLANNING_COUNTRIES -> "Country Vignettes & Tolls"
        SettingsScreen.POIS_AND_BAR -> "POIs & Route Bar"
        SettingsScreen.POIS_MAP -> "Map & Corridor POIs"
        SettingsScreen.POIS_ROUTE_BAR -> "Route Bar Events"
        SettingsScreen.SAVED_PLACES -> "Saved Places"
        SettingsScreen.VEHICLE -> "Vehicle Profile"
        SettingsScreen.MAP_DISPLAY -> "Map & Display"
        SettingsScreen.SERVICES_OTHER -> "Services & Diagnostics"
        SettingsScreen.SERVICES_KEYS -> "Live API Keys"
        SettingsScreen.LOGBOOK_STATS -> "Statistics & Passes"
        SettingsScreen.LOGBOOK_BADGES -> "Badges & Achievements"
        SettingsScreen.LOGBOOK_HEATMAP -> "Europe & Region Heatmap"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header with Back button on sub-screens and Close on Hub
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (!isHub) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        IconButton(
                            onClick = { popRevertingSubScreen() },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                Column {
                    Text(
                        text = screenTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!isHub) {
                        val breadcrumb = when (currentScreen) {
                            SettingsScreen.PLANNING_COUNTRIES -> "Settings › Planning Criteria"
                            SettingsScreen.POIS_MAP,
                            SettingsScreen.POIS_ROUTE_BAR,
                            SettingsScreen.SAVED_PLACES -> "Settings › POIs & Route Bar"
                            SettingsScreen.SERVICES_KEYS -> "Settings › Services & Diagnostics"
                            SettingsScreen.LOGBOOK_STATS,
                            SettingsScreen.LOGBOOK_BADGES,
                            SettingsScreen.LOGBOOK_HEATMAP -> "Settings › Driver Logbook"
                            else -> "Settings"
                        }
                        Text(
                            text = breadcrumb,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                IconButton(
                    onClick = onCancelAll,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Settings",
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(Modifier.height(10.dp))

        // Active Settings Screen Body
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when (currentScreen) {
                SettingsScreen.HUB -> SettingsHubScreen(
                    state = state,
                    draft = draft,
                    baseDraft = baseDraft,
                    powerSnapshot = powerSnapshot,
                    onOpen = ::pushScreen,
                    onOpenOfflinePacks = onOpenOfflinePacks,
                )
                SettingsScreen.PLANNING -> PlanningCriteriaScreen(
                    draft = draft,
                    onUpdate = { draft = it },
                    onOpenCountries = { pushScreen(SettingsScreen.PLANNING_COUNTRIES) },
                )
                SettingsScreen.PLANNING_COUNTRIES -> CountryVignettesScreen(
                    draft = draft,
                    onUpdate = { draft = it },
                )
                SettingsScreen.POIS_AND_BAR -> PoisAndRouteBarScreen(
                    draft = draft,
                    savedPlacesCount = state.savedPlaces.size,
                    onUpdate = { draft = it },
                    onOpenMapPois = { pushScreen(SettingsScreen.POIS_MAP) },
                    onOpenRouteBarEvents = { pushScreen(SettingsScreen.POIS_ROUTE_BAR) },
                    onOpenSavedPlaces = { pushScreen(SettingsScreen.SAVED_PLACES) },
                )
                SettingsScreen.SAVED_PLACES -> SavedPlacesSettingsList(
                    savedPlaces = state.savedPlaces,
                    vehiclePosition = state.vehiclePosition,
                    onSelectPlace = onSelectSavedPlace,
                    onRenamePlace = onRenameSavedPlace,
                    onDeletePlace = onDeleteSavedPlace,
                )
                SettingsScreen.POIS_MAP -> MapPoisSelectionScreen(
                    draft = draft,
                    onUpdate = { draft = it },
                )
                SettingsScreen.POIS_ROUTE_BAR -> RouteBarEventsSelectionScreen(
                    draft = draft,
                    onUpdate = { draft = it },
                )
                SettingsScreen.VEHICLE -> VehicleProfileScreen(
                    draft = draft,
                    onUpdate = { draft = it },
                    onOpenCountries = { pushScreen(SettingsScreen.PLANNING_COUNTRIES) },
                )
                SettingsScreen.MAP_DISPLAY -> MapDisplayScreen(
                    draft = draft,
                    onUpdate = { draft = it },
                )
                SettingsScreen.SERVICES_OTHER -> ServicesAndOtherScreen(
                    state = state,
                    draft = draft,
                    appVersion = appVersion,
                    powerSnapshot = powerSnapshot,
                    onDumpThreads = onDumpThreads,
                    onResetNetworkCounters = onResetNetworkCounters,
                    onExportSettingsJson = onExportSettingsJson,
                    onImportSettingsJson = { raw ->
                        val ok = onImportSettingsJson(raw)
                        if (ok) {
                            // Clear local draft diff so LaunchedEffect syncs cleanly to imported state
                            draft = baseDraft
                        }
                        ok
                    },
                    onOpenRouting = { pushScreen(SettingsScreen.PLANNING) },
                    onOpenMapDisplay = { pushScreen(SettingsScreen.MAP_DISPLAY) },
                    onOpenApiKeys = { pushScreen(SettingsScreen.SERVICES_KEYS) },
                )
                SettingsScreen.SERVICES_KEYS -> LiveApiKeysScreen(
                    draft = draft,
                    onUpdate = { draft = it },
                )
                SettingsScreen.LOGBOOK_STATS -> LogbookStatisticsScreen(
                    logbook = state.driverLogbook,
                    onExportLogbookJson = onExportLogbookJson,
                    onImportLogbookJson = onImportLogbookJson,
                    onUpdateShareCode = onUpdateShareCode,
                )
                SettingsScreen.LOGBOOK_BADGES -> LogbookBadgesScreen(
                    logbook = state.driverLogbook,
                    initialHighlightBadgeId = state.pendingLogbookBadgeHighlight,
                    onHighlightConsumed = onConsumePendingBadgeHighlight,
                )
                SettingsScreen.LOGBOOK_HEATMAP -> LogbookEuropeHeatmapScreen(
                    logbook = state.driverLogbook,
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(Modifier.height(10.dp))

        // Pinned bottom Cancel / OK action bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = {
                    if (isHub) onCancelAll() else popRevertingSubScreen()
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = if (isHub && totalChanges > 0) "Discard" else "Cancel",
                    fontWeight = FontWeight.SemiBold,
                )
            }

            val okBg = when {
                isHub && totalChanges > 0 -> ACCENT_EMERALD
                else -> ACCENT_BLUE
            }
            val okLabel = when {
                isHub && totalChanges > 0 && draft.affectsRouting(baseDraft) && state.destination != null ->
                    "OK • Recalculate ($totalChanges)"
                isHub && totalChanges > 0 ->
                    "OK • Apply ($totalChanges)"
                isHub ->
                    "OK"
                subScreenChanges > 0 ->
                    "OK ($subScreenChanges)"
                else ->
                    "OK"
            }

            Button(
                onClick = {
                    if (isHub) {
                        onApplyDraft(draft)
                    } else {
                        popKeepingChanges()
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = okBg,
                    contentColor = Color.White,
                ),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier.weight(1.35f),
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = okLabel,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SettingsHubScreen(
    state: NavigationUiState,
    draft: SettingsDraft,
    baseDraft: SettingsDraft,
    powerSnapshot: PowerDiagnosticsSnapshot,
    onOpen: (SettingsScreen) -> Unit,
    onOpenOfflinePacks: () -> Unit,
) {
    val planningChanged = draft.routeOptimization != baseDraft.routeOptimization ||
        draft.tollHandling != baseDraft.tollHandling ||
        draft.countryTollOverrides != baseDraft.countryTollOverrides ||
        draft.vehicleProfile.ferryPreference != baseDraft.vehicleProfile.ferryPreference
    val poisChanged = draft.panPoiCategories != baseDraft.panPoiCategories ||
        draft.enabledCorridorTypes != baseDraft.enabledCorridorTypes ||
        draft.corridorProximity != baseDraft.corridorProximity ||
        draft.corridorLookaheadMeters != baseDraft.corridorLookaheadMeters
    val vehicleChanged = draft.activeVehicleType != baseDraft.activeVehicleType ||
        draft.carProfile != baseDraft.carProfile ||
        draft.camperProfile != baseDraft.camperProfile
    val mapChanged = draft.mapTheme != baseDraft.mapTheme ||
        draft.preferredProvider != baseDraft.preferredProvider ||
        draft.terrainHillshadeEnabled != baseDraft.terrainHillshadeEnabled ||
        draft.autoZoomEnabled != baseDraft.autoZoomEnabled ||
        draft.voiceGuidanceMode != baseDraft.voiceGuidanceMode
    val keysChanged = draft.tomTomApiKey.trim() != baseDraft.tomTomApiKey.trim() ||
        draft.mapTilerApiKey.trim() != baseDraft.mapTilerApiKey.trim()

    val countrySummary = draft.countryTollOverrides.entries
        .take(3)
        .joinToString(" ") { (code, mode) ->
            when (mode) {
                TollHandling.ALLOW -> "$code✓"
                TollHandling.AVOID -> "$code✕"
                else -> code
            }
        }
    val planningSubtitle = buildList {
        add(if (draft.routeOptimization == RouteOptimization.FASTEST) "Fastest" else "Shortest")
        add("Tolls: ${draft.tollHandling.name.lowercase()}")
        if (countrySummary.isNotBlank()) add(countrySummary)
        if (draft.vehicleProfile.ferryPreference == FerryPreference.AVOID) add("No ferries")
    }.joinToString(" • ")

    val poisSubtitle = "${draft.panPoiCategories.size} map POIs • ${draft.enabledCorridorTypes.size} bar events • ${(draft.corridorLookaheadMeters / 1000.0).toInt()} km"

    val vehicleIcon = if (draft.vehicleProfile.type == VehicleType.CAMPER) {
        Icons.Default.AirportShuttle
    } else {
        Icons.Default.DirectionsCar
    }
    val vehicleTitleLabel = draft.vehicleProfile.displayName.takeIf { it.isNotBlank() }
        ?: if (draft.vehicleProfile.type == VehicleType.CAMPER) "Campervan" else "Car"
    val platePart = draft.vehicleProfile.licensePlate.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
    val vehicleSubtitle = if (draft.vehicleProfile.type == VehicleType.CAMPER) {
        String.format(
            Locale.US,
            "$vehicleTitleLabel$platePart • H %.1fm • W %.2fm • L %.1fm • %.1ft",
            draft.vehicleProfile.heightMeters,
            draft.vehicleProfile.widthMeters,
            draft.vehicleProfile.lengthMeters,
            draft.vehicleProfile.weightKg / 1000.0,
        )
    } else {
        val colorPart = draft.vehicleProfile.vehicleColor.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
        "$vehicleTitleLabel$platePart$colorPart"
    }

    val mapSubtitle = buildList {
        add("${draft.mapTheme.name.lowercase().replaceFirstChar { it.uppercase() }} theme")
        add(if (draft.preferredProvider == MapProviderId.MAPTILER) "MapTiler" else "OpenFreeMap")
        add(if (draft.autoZoomEnabled) "Auto-Zoom ON" else "Fixed Zoom")
    }.joinToString(" • ")

    val mapReadyCount = state.offlinePacks.count { it.state is PackDownloadState.Installed }
    val routingReadyCount = state.routingPacks.count { it.state is PackDownloadState.Installed }
    val hasDownloadingPacks = state.offlinePacks.any { it.state is PackDownloadState.Downloading } ||
        state.routingPacks.any { it.state is PackDownloadState.Downloading }
    val hasPausedPacks = state.offlinePacks.any {
        it.state is PackDownloadState.Paused || it.state is PackDownloadState.Failed
    } || state.routingPacks.any {
        it.state is PackDownloadState.Paused || it.state is PackDownloadState.Failed
    }
    val offlineSubtitle = buildList {
        add("$mapReadyCount map • $routingReadyCount routing packs")
        when {
            hasDownloadingPacks -> add("Downloading...")
            hasPausedPacks -> add("Paused")
        }
    }.joinToString(" • ")

    val servicesSubtitle = buildList {
        add("Live Status")
        add(if (draft.tomTomApiKey.isNotBlank()) "TomTom ✓" else "TomTom off")
        add("Nerd Stats")
    }.joinToString(" • ")

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            SettingsMenuCard(
                icon = Icons.AutoMirrored.Filled.AltRoute,
                accentColor = ACCENT_BLUE,
                title = "Planning Criteria",
                subtitle = planningSubtitle,
                modified = planningChanged,
                onClick = { onOpen(SettingsScreen.PLANNING) },
            )
        }
        item {
            SettingsMenuCard(
                icon = Icons.Default.Place,
                accentColor = ACCENT_SKY,
                title = "POIs & Route Bar",
                subtitle = poisSubtitle,
                modified = poisChanged,
                onClick = { onOpen(SettingsScreen.POIS_AND_BAR) },
            )
        }
        item {
            SettingsMenuCard(
                icon = vehicleIcon,
                accentColor = Color(0xFF0D9488),
                title = "Vehicle Profile",
                subtitle = vehicleSubtitle,
                modified = vehicleChanged,
                onClick = { onOpen(SettingsScreen.VEHICLE) },
            )
        }
        item {
            SettingsMenuCard(
                icon = Icons.Default.Map,
                accentColor = Color(0xFF6366F1),
                title = "Map & Display",
                subtitle = mapSubtitle,
                modified = mapChanged,
                onClick = { onOpen(SettingsScreen.MAP_DISPLAY) },
            )
        }
        item {
            SettingsMenuCard(
                icon = Icons.Outlined.CloudDownload,
                accentColor = if (hasPausedPacks) Color(0xFFF59E0B) else ACCENT_SKY,
                title = "Offline Maps & Routing",
                subtitle = offlineSubtitle,
                modified = hasPausedPacks || hasDownloadingPacks,
                onClick = onOpenOfflinePacks,
            )
        }
        item {
            SettingsMenuCard(
                icon = Icons.Default.Tune,
                accentColor = Color(0xFFD97706),
                title = "Services & Diagnostics",
                subtitle = servicesSubtitle,
                modified = keysChanged,
                onClick = { onOpen(SettingsScreen.SERVICES_OTHER) },
            )
        }
        item {
            val allStats = state.driverLogbook.aggregatedStats(null)
            val totalKm = (allStats.totalDistanceMeters / 1_000.0).toInt()
            val passesCount = state.driverLogbook.passCrossings.size
            val unlockedBadges = state.driverLogbook.unlockedBadgeCount(null)
            val totalEarns = state.driverLogbook.totalBadgeEarns(null)
            val countriesCount = allStats.countryDistanceMeters.count { it.value > 0.0 }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, start = 4.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "DRIVER LOGBOOK",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.9.sp,
                        color = ACCENT_SKY,
                    )
                    Text(
                        text = state.driverLogbook.shareCode,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SettingsMenuCard(
                    icon = Icons.Default.BarChart,
                    accentColor = ACCENT_SKY,
                    title = "Statistics & Passes",
                    subtitle = "$totalKm km • $passesCount passes • ${allStats.borderCrossingsCount} borders",
                    modified = false,
                    onClick = { onOpen(SettingsScreen.LOGBOOK_STATS) },
                )
                SettingsMenuCard(
                    icon = Icons.Default.EmojiEvents,
                    accentColor = Color(0xFFF59E0B),
                    title = "Badges & Achievements",
                    subtitle = "$unlockedBadges / ${BadgeCatalog.all.size} unlocked • $totalEarns total earns",
                    modified = false,
                    onClick = { onOpen(SettingsScreen.LOGBOOK_BADGES) },
                )
                SettingsMenuCard(
                    icon = Icons.Default.Public,
                    accentColor = ACCENT_EMERALD,
                    title = "Europe & Region Heatmap",
                    subtitle = "$countriesCount countries • CH / AT / DE sub-regions",
                    modified = false,
                    onClick = { onOpen(SettingsScreen.LOGBOOK_HEATMAP) },
                )
            }
        }
    }
}

@Composable
private fun PlanningCriteriaScreen(
    draft: SettingsDraft,
    onUpdate: (SettingsDraft) -> Unit,
    onOpenCountries: () -> Unit,
) {
    val activeOverrides = draft.countryTollOverrides.entries.joinToString("  ") { (code, mode) ->
        val flag = countryFlag(code)
        when (mode) {
            TollHandling.ALLOW -> "$flag $code ✓"
            TollHandling.AVOID -> "$flag $code ✕"
            else -> "$flag $code"
        }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            SectionTitle("Route Mode")
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VeyoChoicePill(
                    label = "Fastest (Time)",
                    selected = draft.routeOptimization == RouteOptimization.FASTEST,
                    onClick = { onUpdate(draft.copy(routeOptimization = RouteOptimization.FASTEST)) },
                    modifier = Modifier.weight(1f),
                )
                VeyoChoicePill(
                    label = "Shortest (Km)",
                    selected = draft.routeOptimization == RouteOptimization.SHORTEST,
                    onClick = { onUpdate(draft.copy(routeOptimization = RouteOptimization.SHORTEST)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            SectionTitle("Default Tolls & Vignettes")
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    TollHandling.WARN to "Allow & Warn",
                    TollHandling.PENALIZE to "Penalize",
                    TollHandling.AVOID to "Avoid All",
                ).forEach { (mode, label) ->
                    VeyoChoicePill(
                        label = label,
                        selected = draft.tollHandling == mode,
                        activeColor = if (mode == TollHandling.AVOID) ACCENT_CRIMSON else ACCENT_BLUE,
                        onClick = { onUpdate(draft.copy(tollHandling = mode)) },
                        modifier = Modifier.weight(1f),
                        compact = true,
                    )
                }
            }
        }

        item {
            val activeLabel = draft.vehicleProfile.displayName.takeIf { it.isNotBlank() }
                ?: if (draft.activeVehicleType == VehicleType.CAMPER) "Campervan" else "Car"
            SectionTitle("Per-Country Vignettes & Tolls ($activeLabel)")
            Spacer(Modifier.height(6.dp))
            SettingsMenuCard(
                icon = Icons.Default.EuroSymbol,
                accentColor = Color(0xFFD97706),
                title = "Vignettes & Tolls per Vehicle",
                subtitle = if (activeOverrides.isNotBlank()) {
                    "$activeLabel: $activeOverrides"
                } else {
                    "Set owned vignettes (✓) or countries to avoid (✕) per vehicle"
                },
                modified = draft.countryTollOverrides.isNotEmpty(),
                onClick = onOpenCountries,
            )
        }

        item {
            SectionTitle("Crossings & Avoidances")
            Spacer(Modifier.height(6.dp))
            VeyoToggleRow(
                title = "Avoid Ferries",
                subtitle = if (draft.vehicleProfile.ferryPreference == FerryPreference.AVOID) {
                    "Routes will detour around car ferries"
                } else {
                    "Car ferries allowed when faster"
                },
                icon = Icons.Default.DirectionsBoat,
                iconBadgeColor = ACCENT_BLUE,
                checked = draft.vehicleProfile.ferryPreference == FerryPreference.AVOID,
                onCheckedChange = { avoid ->
                    onUpdate(
                        draft.updateActiveProfile { cur ->
                            cur.copy(
                                ferryPreference = if (avoid) FerryPreference.AVOID else FerryPreference.ALLOW,
                            )
                        },
                    )
                },
            )
        }
    }
}

@Composable
private fun CountryVignettesScreen(
    draft: SettingsDraft,
    onUpdate: (SettingsDraft) -> Unit,
) {
    var editingType by remember { mutableStateOf(draft.activeVehicleType) }
    val targetProfile = draft.profileFor(editingType)
    val overrides = targetProfile.countryTollOverrides

    val countries = listOf(
        "CH" to "Switzerland",
        "AT" to "Austria",
        "IT" to "Italy",
        "FR" to "France",
        "SI" to "Slovenia",
        "HU" to "Hungary",
        "RO" to "Romania",
        "NO" to "Norway",
        "SE" to "Sweden",
        "DE" to "Germany",
    )

    fun cycle(code: String) {
        val next = overrides.toMutableMap()
        when (next[code]) {
            null -> next[code] = TollHandling.ALLOW
            TollHandling.ALLOW -> next[code] = TollHandling.AVOID
            else -> next.remove(code)
        }
        onUpdate(draft.updateProfile(editingType) { it.copy(countryTollOverrides = next) })
    }

    val carTabLabel = draft.carProfile.displayName.takeIf { it.isNotBlank() }?.let { "Car ($it)" }
        ?: draft.carProfile.licensePlate.takeIf { it.isNotBlank() }?.let { "Car ($it)" }
        ?: "Car"
    val camperTabLabel = draft.camperProfile.displayName.takeIf { it.isNotBlank() }?.let { "Camper ($it)" }
        ?: draft.camperProfile.licensePlate.takeIf { it.isNotBlank() }?.let { "Camper ($it)" }
        ?: "Campervan"

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VeyoChoicePill(
                    label = carTabLabel,
                    selected = editingType == VehicleType.CAR,
                    leadingIcon = Icons.Default.DirectionsCar,
                    onClick = { editingType = VehicleType.CAR },
                    modifier = Modifier.weight(1f),
                    compact = true,
                )
                VeyoChoicePill(
                    label = camperTabLabel,
                    selected = editingType == VehicleType.CAMPER,
                    leadingIcon = Icons.Default.AirportShuttle,
                    onClick = { editingType = VehicleType.CAMPER },
                    modifier = Modifier.weight(1f),
                    compact = true,
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Saved per vehicle • Tap: ✓ Pass → ✕ Avoid → Default",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (overrides.isNotEmpty()) {
                    VeyoChoicePill(
                        label = "Reset",
                        selected = false,
                        onClick = {
                            onUpdate(draft.updateProfile(editingType) { it.copy(countryTollOverrides = emptyMap()) })
                        },
                        compact = true,
                    )
                }
            }
        }

        items(countries.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pair.forEach { (code, name) ->
                    val mode = overrides[code]
                    CountryTollCard(
                        code = code,
                        name = name,
                        mode = mode,
                        onClick = { cycle(code) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CountryTollCard(
    code: String,
    name: String,
    mode: TollHandling?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = when (mode) {
        TollHandling.ALLOW -> ACCENT_EMERALD
        TollHandling.AVOID -> ACCENT_CRIMSON
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
    }
    val fgColor = if (mode != null) Color.White else MaterialTheme.colorScheme.onSurface
    val subColor = if (mode != null) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
    val statusText = when (mode) {
        TollHandling.ALLOW -> "✓ HAVE PASS"
        TollHandling.AVOID -> "✕ AVOID TOLLS"
        else -> "— Default"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        contentColor = fgColor,
        border = BorderStroke(
            if (mode != null) 1.5.dp else 1.dp,
            if (mode != null) Color.White.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        ),
        shadowElevation = if (mode != null) 3.dp else 0.dp,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(text = countryFlag(code), fontSize = 18.sp)
                Text(
                    text = "$code • $name",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = fgColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (mode != null) FontWeight.ExtraBold else FontWeight.Medium,
                color = subColor,
            )
        }
    }
}

@Composable
private fun SavedPlacesSettingsList(
    savedPlaces: List<SavedPlace>,
    vehiclePosition: GeoPoint,
    onSelectPlace: (SavedPlace) -> Unit,
    onRenamePlace: (String, String) -> Unit,
    onDeletePlace: (String) -> Unit,
) {
    var placeToRename by remember { mutableStateOf<SavedPlace?>(null) }
    var renameDraft by remember { mutableStateOf(TextFieldValue("")) }
    var placeToDelete by remember { mutableStateOf<SavedPlace?>(null) }

    val sorted = remember(savedPlaces) {
        savedPlaces.sortedBy { it.name.lowercase(Locale.getDefault()) }
    }

    if (sorted.isEmpty()) {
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
                text = "Tap any spot or POI on the map, then press Save to keep it here and always shown on the map with its name.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(sorted, key = { it.id }) { place ->
                val distMeters = RouteGeometry.distanceMeters(vehiclePosition, place.location)
                val distLabel = if (distMeters >= 1_000.0) {
                    String.format(Locale.US, "%.1f km", distMeters / 1_000.0)
                } else {
                    "${distMeters.toInt()} m"
                }
                val sub = place.address ?: String.format(
                    Locale.US,
                    "%.5f, %.5f",
                    place.location.latitude,
                    place.location.longitude,
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectPlace(place) },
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
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "$distLabel away • $sub",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
                                tint = ACCENT_BLUE,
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
                        onRenamePlace(target.id, renameDraft.text)
                        placeToRename = null
                    },
                ) { Text("Save") }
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
                        onDeletePlace(target.id)
                        placeToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFDC2626),
                        contentColor = Color.White,
                    ),
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { placeToDelete = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun PoisAndRouteBarScreen(
    draft: SettingsDraft,
    savedPlacesCount: Int,
    onUpdate: (SettingsDraft) -> Unit,
    onOpenMapPois: () -> Unit,
    onOpenRouteBarEvents: () -> Unit,
    onOpenSavedPlaces: () -> Unit,
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            SettingsMenuCard(
                icon = Icons.Default.Star,
                accentColor = Color(0xFFF59E0B),
                title = "Saved Places",
                subtitle = if (savedPlacesCount == 0) {
                    "No saved places yet • Tap map & press Save"
                } else {
                    "$savedPlacesCount saved place(s) • Always shown on map"
                },
                modified = false,
                onClick = onOpenSavedPlaces,
            )
        }

        item {
            SettingsMenuCard(
                icon = Icons.Default.Place,
                accentColor = ACCENT_SKY,
                title = "Map & Corridor POIs",
                subtitle = "${draft.panPoiCategories.size} of ${PoiCategory.entries.size} categories shown on map",
                modified = false,
                onClick = onOpenMapPois,
            )
        }

        item {
            SettingsMenuCard(
                icon = Icons.Default.Warning,
                accentColor = Color(0xFFF59E0B),
                title = "Route Bar Events",
                subtitle = "${draft.enabledCorridorTypes.size} of ${CorridorItemType.entries.size} event types enabled",
                modified = false,
                onClick = onOpenRouteBarEvents,
            )
        }

        item {
            SectionTitle("Route Bar POI Proximity (No-Detour Band)")
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    CorridorProximityPreset.TIGHT to "Tight (250m)",
                    CorridorProximityPreset.NORMAL to "Normal",
                    CorridorProximityPreset.WIDE to "Wide",
                ).forEach { (preset, label) ->
                    VeyoChoicePill(
                        label = label,
                        selected = draft.corridorProximity == preset,
                        onClick = { onUpdate(draft.copy(corridorProximity = preset)) },
                        modifier = Modifier.weight(1f),
                        compact = true,
                    )
                }
            }
        }

        item {
            SectionTitle("Route Bar Sliding Window Length")
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    25_000.0 to "25 km",
                    50_000.0 to "50 km",
                    100_000.0 to "100 km",
                    200_000.0 to "200 km",
                ).forEach { (meters, label) ->
                    VeyoChoicePill(
                        label = label,
                        selected = draft.corridorLookaheadMeters == meters,
                        onClick = { onUpdate(draft.copy(corridorLookaheadMeters = meters)) },
                        modifier = Modifier.weight(1f),
                        compact = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun MapPoisSelectionScreen(
    draft: SettingsDraft,
    onUpdate: (SettingsDraft) -> Unit,
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VeyoChoicePill(
                    label = "Show All",
                    selected = draft.panPoiCategories.size == PoiCategory.entries.size,
                    onClick = { onUpdate(draft.copy(panPoiCategories = PoiCategory.entries.toSet())) },
                    modifier = Modifier.weight(1f),
                    compact = true,
                )
                VeyoChoicePill(
                    label = "Hide All",
                    selected = draft.panPoiCategories.isEmpty(),
                    activeColor = ACCENT_CRIMSON,
                    onClick = { onUpdate(draft.copy(panPoiCategories = emptySet())) },
                    modifier = Modifier.weight(1f),
                    compact = true,
                )
            }
        }

        items(PoiCategory.entries) { cat ->
            val enabled = cat in draft.panPoiCategories
            val (label, icon, badgeColor) = when (cat) {
                PoiCategory.FUEL -> Triple("Fuel Stations", Icons.Default.LocalGasStation, Color(0xFF0EA5E9))
                PoiCategory.PARKING -> Triple("Parking", Icons.Default.LocalParking, Color(0xFF0284C7))
                PoiCategory.REST_AREA -> Triple("Highway Rest Areas", Icons.Default.Park, Color(0xFF059669))
                PoiCategory.RESTAURANT -> Triple("Restaurants", Icons.Default.Restaurant, Color(0xFF9333EA))
                PoiCategory.CAMPING -> Triple("Campings & Stellplätze", Icons.Default.HolidayVillage, Color(0xFF10B981))
                PoiCategory.EV_CHARGING -> Triple("EV Charging", Icons.Default.EvStation, Color(0xFF06B6D4))
                PoiCategory.CITY_CENTER -> Triple("City Centers", Icons.Default.LocationCity, Color(0xFF475569))
            }
            VeyoToggleRow(
                title = label,
                icon = icon,
                iconBadgeColor = badgeColor,
                checked = enabled,
                onCheckedChange = { checked ->
                    val next = if (checked) draft.panPoiCategories + cat else draft.panPoiCategories - cat
                    onUpdate(draft.copy(panPoiCategories = next))
                },
            )
        }
    }
}

@Composable
private fun RouteBarEventsSelectionScreen(
    draft: SettingsDraft,
    onUpdate: (SettingsDraft) -> Unit,
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VeyoChoicePill(
                    label = "Enable All",
                    selected = draft.enabledCorridorTypes.size == CorridorItemType.entries.size,
                    onClick = { onUpdate(draft.copy(enabledCorridorTypes = CorridorItemType.entries.toSet())) },
                    modifier = Modifier.weight(1f),
                    compact = true,
                )
                VeyoChoicePill(
                    label = "Clear All",
                    selected = draft.enabledCorridorTypes.isEmpty(),
                    activeColor = ACCENT_CRIMSON,
                    onClick = { onUpdate(draft.copy(enabledCorridorTypes = emptySet())) },
                    modifier = Modifier.weight(1f),
                    compact = true,
                )
            }
        }

        items(CorridorItemType.entries) { type ->
            val enabled = type in draft.enabledCorridorTypes
            val (label, icon, color) = when (type) {
                CorridorItemType.BORDER -> Triple("Country Borders", Icons.Default.Public, Color(0xFF0284C7))
                CorridorItemType.TOLL -> Triple("Toll Stretches & Vignettes", Icons.Default.EuroSymbol, Color(0xFFD97706))
                CorridorItemType.TUNNEL -> Triple("Tunnels", Icons.Default.Subway, ACCENT_SKY)
                CorridorItemType.CAR_TRAIN -> Triple("Car Trains (Autoverlad)", Icons.Default.Train, Color(0xFF4F46E5))
                CorridorItemType.FERRY -> Triple("Car Ferries", Icons.Default.DirectionsBoat, Color(0xFF0284C7))
                CorridorItemType.FUEL -> Triple("Fuel Stations", Icons.Default.LocalGasStation, Color(0xFF0EA5E9))
                CorridorItemType.PARKING -> Triple("Parking & Rest Areas", Icons.Default.LocalParking, Color(0xFF0284C7))
                CorridorItemType.TRAFFIC -> Triple("Traffic Jams", Icons.Default.Warning, Color(0xFFDC2626))
                CorridorItemType.CLOSED_LANE -> Triple("Closed Lanes & Roadworks", Icons.Default.RemoveRoad, Color(0xFF334155))
                CorridorItemType.DIVERSION -> Triple("Route Diversions", Icons.AutoMirrored.Filled.AltRoute, Color(0xFF10B981))
                CorridorItemType.WAYPOINT -> Triple("Waypoints (Stops)", Icons.Default.Flag, Color(0xFFF59E0B))
            }
            VeyoToggleRow(
                title = label,
                icon = icon,
                iconBadgeColor = color,
                customIconContent = if (type == CorridorItemType.TUNNEL) {
                    { isOn ->
                        TunnelPortalIcon(
                            modifier = Modifier.size(20.dp),
                            portalColor = if (isOn) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            interiorColor = if (isOn) ACCENT_SKY else MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }
                } else {
                    null
                },
                checked = enabled,
                onCheckedChange = { checked ->
                    val next = if (checked) draft.enabledCorridorTypes + type else draft.enabledCorridorTypes - type
                    onUpdate(draft.copy(enabledCorridorTypes = next))
                },
            )
        }
    }
}

@Composable
private fun VehicleProfileScreen(
    draft: SettingsDraft,
    onUpdate: (SettingsDraft) -> Unit,
    onOpenCountries: () -> Unit,
) {
    val profile = draft.vehicleProfile
    val isCamper = draft.activeVehicleType == VehicleType.CAMPER

    fun adjust(
        hDelta: Double = 0.0,
        widthDelta: Double = 0.0,
        lDelta: Double = 0.0,
        weightDelta: Double = 0.0,
    ) {
        onUpdate(
            draft.updateActiveProfile { cur ->
                cur.copy(
                    heightMeters = ((cur.heightMeters + hDelta) * 10.0).toInt().coerceIn(12, 42) / 10.0,
                    widthMeters = (kotlin.math.round((cur.widthMeters + widthDelta) * 20.0) / 20.0).coerceIn(1.50, 2.65),
                    lengthMeters = ((cur.lengthMeters + lDelta) * 10.0).toInt().coerceIn(30, 120) / 10.0,
                    weightKg = (cur.weightKg + weightDelta).coerceIn(1_000.0, 12_000.0),
                )
            },
        )
    }

    val carCardSub = buildList {
        draft.carProfile.displayName.takeIf { it.isNotBlank() }?.let { add(it) }
        draft.carProfile.licensePlate.takeIf { it.isNotBlank() }?.let { add(it) }
    }.joinToString(" • ").ifBlank { "Standard passenger car" }

    val camperCardSub = buildList {
        draft.camperProfile.displayName.takeIf { it.isNotBlank() }?.let { add(it) }
        draft.camperProfile.licensePlate.takeIf { it.isNotBlank() }?.let { add(it) }
    }.joinToString(" • ").ifBlank { "Height, width, length & weight" }

    val activeTollSummary = profile.countryTollOverrides.entries.joinToString("  ") { (code, mode) ->
        val flag = countryFlag(code)
        when (mode) {
            TollHandling.ALLOW -> "$flag $code ✓"
            TollHandling.AVOID -> "$flag $code ✕"
            else -> "$flag $code"
        }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            SectionTitle("Active Vehicle")
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                VehicleTypeCard(
                    title = "Car",
                    subtitle = carCardSub,
                    icon = Icons.Default.DirectionsCar,
                    selected = !isCamper,
                    onClick = { onUpdate(draft.copy(activeVehicleType = VehicleType.CAR)) },
                    modifier = Modifier.weight(1f),
                )
                VehicleTypeCard(
                    title = "Campervan",
                    subtitle = camperCardSub,
                    icon = Icons.Default.AirportShuttle,
                    selected = isCamper,
                    onClick = { onUpdate(draft.copy(activeVehicleType = VehicleType.CAMPER)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            SectionTitle(if (isCamper) "Campervan Details (Optional)" else "Car Details (Optional)")
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = profile.displayName,
                    onValueChange = { v -> onUpdate(draft.updateActiveProfile { it.copy(displayName = v) }) },
                    label = { Text(if (isCamper) "Campervan Name (e.g. Grand California)" else "Car Name (e.g. Daily Car)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = profile.vehicleColor,
                        onValueChange = { v -> onUpdate(draft.updateActiveProfile { it.copy(vehicleColor = v) }) },
                        label = { Text("Color") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = profile.licensePlate,
                        onValueChange = { v -> onUpdate(draft.updateActiveProfile { it.copy(licensePlate = v.uppercase()) }) },
                        label = { Text("Number Plate") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            SectionTitle("Vignettes & Country Tolls for This Vehicle")
            Spacer(Modifier.height(6.dp))
            SettingsMenuCard(
                icon = Icons.Default.EuroSymbol,
                accentColor = Color(0xFFD97706),
                title = if (isCamper) "Campervan Vignettes & Tolls" else "Car Vignettes & Tolls",
                subtitle = activeTollSummary.ifBlank { "No country overrides set — tap to configure" },
                modified = profile.countryTollOverrides.isNotEmpty(),
                onClick = onOpenCountries,
            )
        }

        if (isCamper) {
            item {
                SectionTitle("Campervan Dimensions")
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VehicleDimensionRow(
                        label = "Height",
                        value = String.format(Locale.US, "%.1f m", profile.heightMeters),
                        onMinus = { adjust(hDelta = -0.1) },
                        onPlus = { adjust(hDelta = 0.1) },
                    )
                    VehicleDimensionRow(
                        label = "Width",
                        value = String.format(Locale.US, "%.2f m", profile.widthMeters),
                        onMinus = { adjust(widthDelta = -0.05) },
                        onPlus = { adjust(widthDelta = 0.05) },
                    )
                    VehicleDimensionRow(
                        label = "Length",
                        value = String.format(Locale.US, "%.1f m", profile.lengthMeters),
                        onMinus = { adjust(lDelta = -0.2) },
                        onPlus = { adjust(lDelta = 0.2) },
                    )
                    VehicleDimensionRow(
                        label = "Weight",
                        value = String.format(Locale.US, "%.2f t", profile.weightKg / 1000.0),
                        onMinus = { adjust(weightDelta = -250.0) },
                        onPlus = { adjust(weightDelta = 250.0) },
                    )
                }
            }
        }
    }
}

@Composable
private fun VehicleTypeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (selected) ACCENT_BLUE else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
    val fgColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
    val subColor = if (selected) Color.White.copy(alpha = 0.88f) else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        contentColor = fgColor,
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) Color.White.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        ),
        shadowElevation = if (selected) 4.dp else 0.dp,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = fgColor,
                modifier = Modifier.size(34.dp),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = fgColor,
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = subColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun VehicleDimensionRow(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = ACCENT_BLUE,
                    contentColor = Color.White,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onMinus),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("−", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Surface(
                    shape = CircleShape,
                    color = ACCENT_BLUE,
                    contentColor = Color.White,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onPlus),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("+", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun MapDisplayScreen(
    draft: SettingsDraft,
    onUpdate: (SettingsDraft) -> Unit,
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            SectionTitle("Map Theme")
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MapThemeMode.entries.forEach { mode ->
                    VeyoChoicePill(
                        label = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                        selected = draft.mapTheme == mode,
                        onClick = { onUpdate(draft.copy(mapTheme = mode)) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            SectionTitle("Map Tile Provider")
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VeyoChoicePill(
                    label = "MapTiler",
                    selected = draft.preferredProvider == MapProviderId.MAPTILER,
                    onClick = { onUpdate(draft.copy(preferredProvider = MapProviderId.MAPTILER)) },
                    modifier = Modifier.weight(1f),
                )
                VeyoChoicePill(
                    label = "OpenFreeMap",
                    selected = draft.preferredProvider == MapProviderId.OPEN_FREE_MAP,
                    onClick = { onUpdate(draft.copy(preferredProvider = MapProviderId.OPEN_FREE_MAP)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            SectionTitle("Terrain & Navigation Camera")
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                VeyoToggleRow(
                    title = "Auto-Zoom (Speed & Turns)",
                    subtitle = "Zooms out on highways and zooms in for upcoming turns & roundabouts",
                    icon = Icons.Default.ZoomInMap,
                    iconBadgeColor = ACCENT_BLUE,
                    checked = draft.autoZoomEnabled,
                    onCheckedChange = { onUpdate(draft.copy(autoZoomEnabled = it)) },
                )
                VeyoToggleRow(
                    title = "3D Mountain Relief / Hillshade",
                    subtitle = "Shaded Alpine terrain & elevation contours",
                    icon = Icons.Default.Terrain,
                    iconBadgeColor = Color(0xFF059669),
                    checked = draft.terrainHillshadeEnabled,
                    onCheckedChange = { onUpdate(draft.copy(terrainHillshadeEnabled = it)) },
                )
            }
        }

        item {
            SectionTitle("Voice Guidance Mode")
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    Triple(VoiceGuidanceMode.FULL, "Full", Icons.AutoMirrored.Filled.VolumeUp),
                    Triple(VoiceGuidanceMode.ALERTS_ONLY, "Alerts", Icons.AutoMirrored.Filled.VolumeMute),
                    Triple(VoiceGuidanceMode.MUTED, "Muted", Icons.AutoMirrored.Filled.VolumeOff),
                ).forEach { (mode, label, icon) ->
                    VeyoChoicePill(
                        label = label,
                        selected = draft.voiceGuidanceMode == mode,
                        leadingIcon = icon,
                        onClick = { onUpdate(draft.copy(voiceGuidanceMode = mode)) },
                        modifier = Modifier.weight(1f),
                        compact = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun ServicesAndOtherScreen(
    state: NavigationUiState,
    draft: SettingsDraft,
    appVersion: String,
    powerSnapshot: PowerDiagnosticsSnapshot,
    onDumpThreads: () -> Unit,
    onResetNetworkCounters: () -> Unit,
    onExportSettingsJson: () -> String,
    onImportSettingsJson: (String?) -> Boolean,
    onOpenRouting: () -> Unit,
    onOpenMapDisplay: () -> Unit,
    onOpenApiKeys: () -> Unit,
) {
    var showNerdStats by remember { mutableStateOf(false) }
    var backupStatus by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val updateScope = rememberCoroutineScope()
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var availableRelease by remember { mutableStateOf<AppReleaseInfo?>(null) }
    var isDownloadingApk by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var downloadedApkFile by remember { mutableStateOf<File?>(null) }
    var updateDialogError by remember { mutableStateOf<String?>(null) }
    var needsInstallPermissionHint by remember { mutableStateOf(false) }

    availableRelease?.let { release ->
        val sizeMb = if (release.apkSizeBytes > 0L) {
            String.format(Locale.US, "%.1f MB", release.apkSizeBytes / (1024.0 * 1024.0))
        } else {
            ""
        }
        AlertDialog(
            onDismissRequest = {
                if (!isDownloadingApk) {
                    availableRelease = null
                    updateDialogError = null
                    needsInstallPermissionHint = false
                }
            },
            title = {
                Text(
                    text = "Update Veyo to v${release.versionName}?",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = buildString {
                            append("Current: v$appVersion → New: v${release.versionName}")
                            if (sizeMb.isNotBlank()) append(" ($sizeMb)")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ACCENT_SKY,
                    )
                    if (release.changelogLines.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            release.changelogLines.take(6).forEach { line ->
                                Text(
                                    text = "• $line",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Text(
                        text = "Your offline maps, routing packs, settings, and Driver Logbook are kept intact.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (isDownloadingApk) {
                        val (dl, tot) = downloadProgress ?: (0L to release.apkSizeBytes)
                        val frac = if (tot > 0L) (dl.toFloat() / tot.toFloat()).coerceIn(0f, 1f) else 0f
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (tot > 0L) {
                                LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = ACCENT_EMERALD,
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "Downloading & verifying SHA-256… %.1f / %.1f MB",
                                        dl / (1024.0 * 1024.0),
                                        tot / (1024.0 * 1024.0),
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ACCENT_EMERALD,
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ACCENT_EMERALD)
                                Text(
                                    text = "Downloading APK…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ACCENT_EMERALD,
                                )
                            }
                        }
                    }
                    if (needsInstallPermissionHint) {
                        Text(
                            text = "Allow 'Install unknown apps' for Veyo in the Android Settings screen that opened, then tap Install Now.",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFF59E0B),
                        )
                    }
                    updateDialogError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ACCENT_CRIMSON,
                        )
                    }
                }
            },
            confirmButton = {
                val readyFile = downloadedApkFile
                Button(
                    enabled = !isDownloadingApk,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ACCENT_EMERALD,
                        contentColor = Color.White,
                    ),
                    onClick = {
                        updateDialogError = null
                        if (readyFile != null && readyFile.exists()) {
                            when (val launch = AppUpdateInstaller.launchApkInstall(context, readyFile)) {
                                ApkInstallLaunchResult.LaunchedInstaller -> {
                                    needsInstallPermissionHint = false
                                    availableRelease = null
                                }
                                ApkInstallLaunchResult.NeedsUnknownSourcesPermission -> {
                                    needsInstallPermissionHint = true
                                }
                                is ApkInstallLaunchResult.Failed -> {
                                    updateDialogError = launch.message
                                }
                            }
                            return@Button
                        }
                        isDownloadingApk = true
                        downloadProgress = 0L to release.apkSizeBytes
                        updateScope.launch {
                            val result = AppUpdateInstaller.downloadAndVerifyApk(
                                context = context,
                                release = release,
                                onProgress = { dl, tot -> downloadProgress = dl to tot },
                            )
                            isDownloadingApk = false
                            when (result) {
                                is ApkDownloadResult.Failed -> {
                                    updateDialogError = result.message
                                }
                                is ApkDownloadResult.Ready -> {
                                    downloadedApkFile = result.apkFile
                                    when (val launch = AppUpdateInstaller.launchApkInstall(context, result.apkFile)) {
                                        ApkInstallLaunchResult.LaunchedInstaller -> {
                                            needsInstallPermissionHint = false
                                            availableRelease = null
                                        }
                                        ApkInstallLaunchResult.NeedsUnknownSourcesPermission -> {
                                            needsInstallPermissionHint = true
                                        }
                                        is ApkInstallLaunchResult.Failed -> {
                                            updateDialogError = launch.message
                                        }
                                    }
                                }
                            }
                        }
                    },
                ) {
                    Text(
                        text = when {
                            isDownloadingApk -> "Downloading…"
                            readyFile != null && readyFile.exists() -> "Install Now"
                            else -> "Yes, Update"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDownloadingApk,
                    onClick = {
                        availableRelease = null
                        updateDialogError = null
                        needsInstallPermissionHint = false
                    },
                ) {
                    Text("No, Later")
                }
            },
        )
    }

    val keysSubtitle = buildList {
        add(if (draft.tomTomApiKey.isNotBlank()) "TomTom: Configured ✓" else "TomTom: Not set")
        add(if (draft.mapTilerApiKey.isNotBlank()) "MapTiler: Configured ✓" else "MapTiler: Default")
    }.joinToString(" • ")

    val sign = if (powerSnapshot.currentMa >= 0) "+" else ""
    val totalNetBytes = powerSnapshot.totalTxBytes + powerSnapshot.totalRxBytes

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            LiveSystemStatusCard(
                state = state,
                powerSnapshot = powerSnapshot,
                onOpenRouting = onOpenRouting,
                onOpenMapDisplay = onOpenMapDisplay,
                onOpenApiKeys = onOpenApiKeys,
            )
        }
        item {
            SettingsMenuCard(
                icon = Icons.Default.Key,
                accentColor = ACCENT_EMERALD,
                title = "Live API Keys",
                subtitle = keysSubtitle,
                modified = false,
                onClick = onOpenApiKeys,
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Backup & Transfer (Clipboard JSON)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Exports profiles, saved places, API keys, POIs, vignettes & Route Bar. Offline maps and routing packs stay untouched.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Button(
                            onClick = {
                                val json = onExportSettingsJson()
                                val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                                cm?.setPrimaryClip(android.content.ClipData.newPlainText("Veyo Settings JSON", json))
                                backupStatus = true to "Copied settings JSON to clipboard"
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ACCENT_BLUE),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Export JSON", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                                val clipText = cm?.primaryClip
                                    ?.takeIf { it.itemCount > 0 }
                                    ?.getItemAt(0)
                                    ?.coerceToText(context)
                                    ?.toString()
                                val ok = onImportSettingsJson(clipText)
                                backupStatus = if (ok) {
                                    true to "Settings imported from clipboard"
                                } else {
                                    false to "No or invalid data found in clipboard"
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Import JSON", maxLines = 1)
                        }
                    }
                    backupStatus?.let { (isSuccess, msg) ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSuccess) ACCENT_EMERALD else ACCENT_CRIMSON,
                        )
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (showNerdStats) {
                    ACCENT_BLUE.copy(alpha = 0.10f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                },
                border = BorderStroke(
                    if (showNerdStats) 1.5.dp else 1.dp,
                    if (showNerdStats) ACCENT_BLUE.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showNerdStats = !showNerdStats },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Nerd Stats",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${powerSnapshot.networkStatus} • ${powerSnapshot.batteryPercent}% ($sign${powerSnapshot.currentMa} mA) • ${formatDataBytes(totalNetBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (showNerdStats) ACCENT_BLUE else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (showNerdStats) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = if (showNerdStats) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (showNerdStats) "Hide" else "Show",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    if (showNerdStats) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        // 1. Internet Traffic Breakdown (Sent / Received by category) + small Reset button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "Internet Traffic (This Session)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "Connection: ${powerSnapshot.networkStatus}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (powerSnapshot.networkStatus == "OFFLINE") ACCENT_CRIMSON else ACCENT_EMERALD,
                                )
                            }
                            OutlinedButton(
                                onClick = onResetNetworkCounters,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text("Reset", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            TrafficUsageRow(
                                label = "Category",
                                sent = "Sent ↑",
                                recv = "Recv ↓",
                                isHeader = true,
                            )
                            TrafficUsageRow(
                                label = "Traffic data",
                                sent = formatDataBytes(powerSnapshot.trafficTxBytes),
                                recv = formatDataBytes(powerSnapshot.trafficRxBytes),
                            )
                            TrafficUsageRow(
                                label = "Map data",
                                sent = formatDataBytes(powerSnapshot.mapTxBytes),
                                recv = formatDataBytes(powerSnapshot.mapRxBytes),
                            )
                            TrafficUsageRow(
                                label = "Other (Routes/POIs)",
                                sent = formatDataBytes(powerSnapshot.otherTxBytes),
                                recv = formatDataBytes(powerSnapshot.otherRxBytes),
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                modifier = Modifier.padding(vertical = 2.dp),
                            )
                            TrafficUsageRow(
                                label = "Total",
                                sent = formatDataBytes(powerSnapshot.totalTxBytes),
                                recv = formatDataBytes(powerSnapshot.totalRxBytes),
                                bold = true,
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        // 2. Power, Thermal, Threads & Dump Logs
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = "Power & Process",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "Battery: ${powerSnapshot.batteryPercent}% (${powerSnapshot.chargeSource}) • $sign${powerSnapshot.currentMa} mA • ${String.format(Locale.US, "%.1f°C", powerSnapshot.temperatureC)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Threads: ${powerSnapshot.threadCount} • Heap: ${powerSnapshot.heapUsedMb} MB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Log: ${powerSnapshot.logFileName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                powerSnapshot.lastDumpFileName?.let { dump ->
                                    Text(
                                        text = "Last dump: $dump",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ACCENT_EMERALD,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = onDumpThreads,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ACCENT_BLUE,
                                    contentColor = Color.White,
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text("Dump Logs", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionTitle("App Updates & About")
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = "Veyo v$appVersion",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        val (isOk, msg) = updateStatusText ?: (true to "Manual check via GitHub Releases")
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                updateStatusText == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                isOk -> ACCENT_EMERALD
                                else -> ACCENT_CRIMSON
                            },
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        enabled = !isCheckingUpdate,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ACCENT_BLUE,
                            contentColor = Color.White,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        onClick = {
                            isCheckingUpdate = true
                            updateStatusText = null
                            downloadedApkFile = null
                            updateDialogError = null
                            needsInstallPermissionHint = false
                            updateScope.launch {
                                when (val res = GitHubAppUpdateChecker.checkForUpdate(appVersion)) {
                                    is UpdateCheckOutcome.UpdateAvailable -> {
                                        updateStatusText = true to "Update v${res.release.versionName} available"
                                        availableRelease = res.release
                                    }
                                    is UpdateCheckOutcome.UpToDate -> {
                                        updateStatusText = true to "Up to date (latest v${res.latestVersion})"
                                    }
                                    is UpdateCheckOutcome.Error -> {
                                        updateStatusText = false to res.message
                                    }
                                }
                                isCheckingUpdate = false
                            }
                        },
                    ) {
                        if (isCheckingUpdate) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Text("Check for Updates", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrafficUsageRow(
    label: String,
    sent: String,
    recv: String,
    isHeader: Boolean = false,
    bold: Boolean = false,
) {
    val style = MaterialTheme.typography.labelSmall
    val weight = if (isHeader || bold) FontWeight.Bold else FontWeight.Medium
    val color = when {
        isHeader -> MaterialTheme.colorScheme.onSurfaceVariant
        bold -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = style,
            fontWeight = weight,
            color = color,
            modifier = Modifier.weight(1.35f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = sent,
            style = style,
            fontWeight = weight,
            color = if (isHeader) color else ACCENT_SKY,
            modifier = Modifier.weight(0.8f),
        )
        Text(
            text = recv,
            style = style,
            fontWeight = weight,
            color = if (isHeader) color else ACCENT_EMERALD,
            modifier = Modifier.weight(0.85f),
        )
    }
}

private fun formatDataBytes(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
        safe >= 1_048_576L -> String.format(Locale.US, "%.2f MB", safe / 1_048_576.0)
        safe >= 1_024L -> String.format(Locale.US, "%.1f KB", safe / 1_024.0)
        else -> "$safe B"
    }
}

@Composable
private fun LiveApiKeysScreen(
    draft: SettingsDraft,
    onUpdate: (SettingsDraft) -> Unit,
) {
    var showTomTomEditor by remember { mutableStateOf(false) }
    var showMapTilerEditor by remember { mutableStateOf(false) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            CollapsibleApiKeyCard(
                title = "TomTom Live API Key",
                description = "Powers live European traffic, flow arrows, and POI search",
                isConfigured = draft.tomTomApiKey.isNotBlank(),
                isExpanded = showTomTomEditor,
                value = draft.tomTomApiKey,
                placeholder = "Paste TomTom Developer API key",
                onToggleExpanded = { showTomTomEditor = !showTomTomEditor },
                onValueChange = { onUpdate(draft.copy(tomTomApiKey = it)) },
            )
        }
        item {
            CollapsibleApiKeyCard(
                title = "MapTiler API Key (Optional)",
                description = "High-detail vector tiles & terrain hillshade (OpenFreeMap fallback always active)",
                isConfigured = draft.mapTilerApiKey.isNotBlank(),
                isExpanded = showMapTilerEditor,
                value = draft.mapTilerApiKey,
                placeholder = "Paste MapTiler API key",
                onToggleExpanded = { showMapTilerEditor = !showMapTilerEditor },
                onValueChange = { onUpdate(draft.copy(mapTilerApiKey = it)) },
            )
        }
        item {
            Text(
                text = "Keys are stored locally and backed up with your Android app data. Tap OK here, then final OK on Settings to apply.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CollapsibleApiKeyCard(
    title: String,
    description: String,
    isConfigured: Boolean,
    isExpanded: Boolean,
    value: String,
    placeholder: String,
    onToggleExpanded: () -> Unit,
    onValueChange: (String) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isConfigured) {
            ACCENT_EMERALD.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        },
        border = BorderStroke(
            if (isConfigured) 1.5.dp else 1.dp,
            if (isConfigured) ACCENT_EMERALD.copy(alpha = 0.75f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggleExpanded),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isConfigured) "Key saved ✓ • Tap to ${if (isExpanded) "hide" else "edit"}" else "Not set • Tap to ${if (isExpanded) "hide" else "add key"}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isConfigured) ACCENT_EMERALD else ACCENT_BLUE,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isExpanded) ACCENT_BLUE else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (isExpanded) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isExpanded) "Hide" else "Show",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (isExpanded) {
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    placeholder = { Text(placeholder) },
                    singleLine = true,
                    trailingIcon = {
                        if (value.isNotEmpty()) {
                            IconButton(onClick = { onValueChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear key")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun SettingsMenuCard(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    subtitle: String,
    modified: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (modified) {
            accentColor.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
        },
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            if (modified) 1.5.dp else 1.dp,
            if (modified) accentColor.copy(alpha = 0.8f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = accentColor,
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    if (modified) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(ACCENT_EMERALD),
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
    )
}

private fun countryFlag(iso2: String): String {
    val upper = iso2.uppercase()
    if (upper.length != 2) return upper
    val first = Character.toChars(0x1F1E6 + (upper[0] - 'A'))
    val second = Character.toChars(0x1F1E6 + (upper[1] - 'A'))
    return String(first) + String(second)
}
