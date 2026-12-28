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


@Composable
internal fun SavedPlacesPanel(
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
internal fun SearchPanel(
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
internal fun OfflinePacksPanel(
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
internal fun OfflineRoutingPacksSection(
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
internal fun RoutePanel(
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
internal fun RouteAlternativesRow(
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
internal fun RouteDecisionSectionRow(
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
internal fun ElevationSparkline(profile: RouteElevationProfile) {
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

