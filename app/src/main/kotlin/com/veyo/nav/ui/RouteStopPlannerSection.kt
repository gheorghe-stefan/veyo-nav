package com.veyo.nav.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.RouteStopDraft
import com.veyo.nav.domain.model.RouteStopPlanner
import com.veyo.nav.state.NavigationController
import com.veyo.nav.state.NavigationUiState
import java.util.Locale

private val PLANNER_SKY = Color(0xFF0EA5E9)
private val PLANNER_EMERALD = Color(0xFF10B981)
private val PLANNER_AMBER = Color(0xFFF59E0B)
private val PLANNER_VIOLET = Color(0xFF8B5CF6)

/**
 * Google-Maps-style A→B and Multi-Stop Route Planner (Draft-First → Explicit Calculate).
 *
 * Zero routing requests fire while the user edits, toggles Start between My Location and Custom A,
 * adds stops, reorders with ↑/↓, reverses the route, or optimizes middle stop order.
 * Tapping **Calculate Route** dispatches one clean route calculation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RouteStopPlannerSection(
    state: NavigationUiState,
    controller: NavigationController,
) {
    val gpsPoint = state.lastKnownGnssLocation ?: state.vehiclePosition
    val initialDraft = remember(
        state.activeRoute?.id,
        state.origin,
        state.originLabel,
        state.isCustomStartOrigin,
        state.destination,
        state.destinationLabel,
        state.intermediateWaypoints,
        state.intermediateWaypointLabels,
    ) {
        buildList {
            if (state.isCustomStartOrigin) {
                add(
                    RouteStopDraft(
                        id = "start-custom",
                        label = state.originLabel?.takeIf { it.isNotBlank() } ?: "Custom Start A",
                        subtitle = formatCoordsShort(state.origin.latitude, state.origin.longitude),
                        location = state.origin,
                        isCurrentLocation = false,
                    ),
                )
            } else {
                add(
                    RouteStopDraft(
                        id = "start-gps",
                        label = "My Location",
                        subtitle = "Live GNSS",
                        location = gpsPoint,
                        isCurrentLocation = true,
                    ),
                )
            }
            state.intermediateWaypoints.forEachIndexed { idx, pt ->
                val lbl = state.intermediateWaypointLabels.getOrNull(idx)
                    ?.takeIf { it.isNotBlank() } ?: "Stop ${idx + 1}"
                add(
                    RouteStopDraft(
                        id = "wp-$idx-${pt.latitude}-${pt.longitude}",
                        label = lbl,
                        subtitle = formatCoordsShort(pt.latitude, pt.longitude),
                        location = pt,
                        isCurrentLocation = false,
                    ),
                )
            }
            val dest = state.destination
            if (dest != null) {
                add(
                    RouteStopDraft(
                        id = "dest-${dest.latitude}-${dest.longitude}",
                        label = state.destinationLabel?.takeIf { it.isNotBlank() } ?: "Destination",
                        subtitle = formatCoordsShort(dest.latitude, dest.longitude),
                        location = dest,
                        isCurrentLocation = false,
                    ),
                )
            } else {
                add(
                    RouteStopDraft(
                        id = "dest-empty",
                        label = "Choose destination…",
                        subtitle = "Tap to search or pick a saved place",
                        location = null,
                        isCurrentLocation = false,
                    ),
                )
            }
        }
    }

    var stops by remember(initialDraft) { mutableStateOf(initialDraft) }
    var isDirty by remember(initialDraft) { mutableStateOf(false) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var isAddingNewStop by remember { mutableStateOf(false) }
    var nextDraftSeq by remember { mutableIntStateOf(1) }

    val resolvedCount = stops.count { it.isResolved }
    val canCalculate = stops.size >= 2 && stops.all { it.isResolved }
    val estMeters = remember(stops, gpsPoint) {
        RouteStopPlanner.estimateRoadDistanceMeters(stops, currentGpsFallback = gpsPoint)
    }
    val isGpsStart = stops.firstOrNull()?.isCurrentLocation == true

    // Inline Stop Picker Dialog (Search + Saved Places + Use My Location)
    if (editingIndex != null || isAddingNewStop) {
        val targetSlot = editingIndex
        val canPickMyLocation = targetSlot == 0
        StopPickerDialog(
            title = when {
                isAddingNewStop -> "Add Stop"
                targetSlot == 0 -> "Choose Start Point (A)"
                targetSlot == stops.lastIndex -> "Choose Destination"
                else -> "Edit Stop ${targetSlot ?: 1}"
            },
            allowCurrentLocation = canPickMyLocation,
            state = state,
            controller = controller,
            onPickCurrentLocation = {
                if (targetSlot == 0) {
                    val updated = stops.toMutableList()
                    updated[0] = RouteStopDraft(
                        id = "start-gps-${nextDraftSeq++}",
                        label = "My Location",
                        subtitle = "Live GNSS",
                        location = gpsPoint,
                        isCurrentLocation = true,
                    )
                    stops = updated
                    isDirty = true
                }
                editingIndex = null
                isAddingNewStop = false
                controller.clearStopPickerSearch()
            },
            onPickStop = { chosen ->
                val updated = stops.toMutableList()
                if (isAddingNewStop) {
                    val insertAt = (updated.size - 1).coerceAtLeast(1)
                    updated.add(insertAt, chosen.copy(id = "stop-${nextDraftSeq++}"))
                } else if (targetSlot != null && targetSlot in updated.indices) {
                    updated[targetSlot] = chosen.copy(id = "stop-${nextDraftSeq++}")
                }
                stops = updated
                isDirty = true
                editingIndex = null
                isAddingNewStop = false
                controller.clearStopPickerSearch()
            },
            onDismiss = {
                editingIndex = null
                isAddingNewStop = false
                controller.clearStopPickerSearch()
            },
        )
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header + Quick Actions (Reverse / Optimize)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isDirty) {
                        "Draft • ${stops.size} stops (not routed yet)"
                    } else if (state.activeRoute != null) {
                        "Route synced • ${stops.size} stops"
                    } else {
                        "Plan A → B or multi-stop trip"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isDirty) PLANNER_AMBER else PLANNER_EMERALD,
                )
                if (estMeters > 100.0) {
                    Text(
                        text = "Instant est: ~${formatDistance(estMeters)} (${(stops.size - 1).coerceAtLeast(1)} legs)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VeyoChoicePill(
                    label = "Reverse",
                    selected = false,
                    leadingIcon = Icons.Default.SwapVert,
                    enabled = resolvedCount >= 2,
                    onClick = {
                        stops = RouteStopPlanner.reverse(stops)
                        isDirty = true
                    },
                    compact = true,
                )
                if (stops.size >= 4) {
                    VeyoChoicePill(
                        label = "Optimize",
                        selected = false,
                        activeColor = PLANNER_VIOLET,
                        leadingIcon = Icons.Default.AutoAwesome,
                        enabled = canCalculate,
                        onClick = {
                            stops = RouteStopPlanner.optimizeIntermediateStops(stops, gpsPoint)
                            isDirty = true
                        },
                        compact = true,
                    )
                }
            }
        }

        // Start Mode Toggle: My Location -> B vs Custom A -> B
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            VeyoChoicePill(
                label = "My Location → B",
                selected = isGpsStart,
                leadingIcon = Icons.Default.MyLocation,
                activeColor = PLANNER_SKY,
                showCheckWhenSelected = false,
                compact = true,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (!isGpsStart) {
                        val updated = stops.toMutableList()
                        updated[0] = RouteStopDraft(
                            id = "start-gps-${nextDraftSeq++}",
                            label = "My Location",
                            subtitle = "Live GNSS",
                            location = gpsPoint,
                            isCurrentLocation = true,
                        )
                        stops = updated
                        isDirty = true
                    }
                },
            )
            VeyoChoicePill(
                label = "Custom A → B",
                selected = !isGpsStart,
                leadingIcon = Icons.Default.Place,
                activeColor = PLANNER_AMBER,
                showCheckWhenSelected = false,
                compact = true,
                modifier = Modifier.weight(1f),
                onClick = {
                    editingIndex = 0
                },
            )
        }

        // Scrollable Stop List + Add Stop + Compact Avoided Sections Strip
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            itemsIndexed(stops, key = { _, s -> s.id }) { idx, stop ->
                val isFirst = idx == 0
                val isLast = idx == stops.lastIndex
                val badgeText = when {
                    isFirst && stop.isCurrentLocation -> "●"
                    isFirst -> "A"
                    isLast -> "🏁"
                    else -> "${idx}"
                }
                val badgeColor = when {
                    isFirst && stop.isCurrentLocation -> PLANNER_SKY
                    isFirst -> PLANNER_AMBER
                    isLast -> PLANNER_EMERALD
                    else -> PLANNER_AMBER
                }
                val roleLabel = when {
                    isFirst -> if (stop.isCurrentLocation) "Start • Live GPS" else "Start (Custom A)"
                    isLast -> "Destination"
                    else -> "Stop $idx"
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (stop.isResolved) 0.46f else 0.28f),
                    border = BorderStroke(
                        1.dp,
                        if (!stop.isResolved) PLANNER_SKY.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { editingIndex = idx },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(badgeColor.copy(alpha = 0.2f))
                                .border(1.2.dp, badgeColor.copy(alpha = 0.7f), CircleShape),
                        ) {
                            Text(
                                text = badgeText,
                                color = badgeColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stop.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (stop.isResolved) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    PLANNER_SKY
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    append(roleLabel)
                                    stop.subtitle?.takeIf { it.isNotBlank() && it != "Live GNSS" }?.let {
                                        append(" • $it")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        // Up / Down / Remove reorder buttons
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            IconButton(
                                enabled = !isFirst,
                                onClick = {
                                    stops = RouteStopPlanner.move(stops, idx, idx - 1)
                                    isDirty = true
                                },
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowUpward,
                                    contentDescription = "Move stop up",
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            IconButton(
                                enabled = !isLast,
                                onClick = {
                                    stops = RouteStopPlanner.move(stops, idx, idx + 1)
                                    isDirty = true
                                },
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowDownward,
                                    contentDescription = "Move stop down",
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            if (stops.size > 2) {
                                IconButton(
                                    onClick = {
                                        val next = stops.toMutableList()
                                        next.removeAt(idx)
                                        stops = next
                                        isDirty = true
                                    },
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove stop",
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { isAddingNewStop = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PLANNER_SKY.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp), tint = PLANNER_SKY)
                    Spacer(Modifier.width(6.dp))
                    Text("Add Stop (Search or Saved Place)", color = PLANNER_SKY, fontWeight = FontWeight.SemiBold)
                }
            }

            // Preserve active avoided sections right here too so user always sees what's avoided!
            if (state.avoidedRouteSections.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFDC2626).copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Avoided sections (${state.avoidedRouteSections.size}) — tap to restore",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFF43F5E),
                                    fontWeight = FontWeight.Bold,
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
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                state.avoidedRouteSections.take(5).forEach { avoided ->
                                    val chipColor = when (avoided.type) {
                                        CorridorItemType.CAR_TRAIN -> Color(0xFF4F46E5)
                                        CorridorItemType.FERRY -> Color(0xFF0284C7)
                                        else -> Color(0xFFDC2626)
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
                            }
                        }
                    }
                }
            }
        }

        // Bottom Calculate Route CTA (1 batch calculation when settled!)
        Button(
            enabled = canCalculate && !state.isRouting,
            onClick = {
                isDirty = false
                controller.applyPlannedStops(stops)
            },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isDirty || state.activeRoute == null) PLANNER_EMERALD else PLANNER_SKY,
                contentColor = Color.White,
            ),
            contentPadding = PaddingValues(vertical = 12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = when {
                    state.isRouting -> "Calculating route…"
                    isDirty -> "Calculate Route (${stops.size} stops)"
                    state.activeRoute == null -> "Calculate Route"
                    else -> "Recalculate Route"
                },
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun StopPickerDialog(
    title: String,
    allowCurrentLocation: Boolean,
    state: NavigationUiState,
    controller: NavigationController,
    onPickCurrentLocation: () -> Unit,
    onPickStop: (RouteStopDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val saved = remember(state.savedPlaces, query) {
        val q = query.trim()
        state.savedPlaces
            .filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) || (it.address?.contains(q, ignoreCase = true) == true) }
            .sortedBy { it.name.lowercase(Locale.getDefault()) }
    }

    LaunchedEffect(query) {
        controller.searchPoisForStopPicker(query)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search city, address, or POI…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (allowCurrentLocation) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PLANNER_SKY.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, PLANNER_SKY.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onPickCurrentLocation),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.MyLocation, contentDescription = null, tint = PLANNER_SKY, modifier = Modifier.size(18.dp))
                            Text("Use My Current Location", fontWeight = FontWeight.Bold, color = PLANNER_SKY, fontSize = 13.sp)
                        }
                    }
                }

                if (state.isSearchingStopPicker) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Text("Searching…", style = MaterialTheme.typography.labelSmall)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (saved.isNotEmpty()) {
                        item {
                            Text(
                                text = "SAVED PLACES",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = PLANNER_AMBER,
                            )
                        }
                        items(saved.take(8), key = { "saved-${it.id}" }) { sp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                    .clickable {
                                        onPickStop(
                                            RouteStopDraft(
                                                id = sp.id,
                                                label = sp.name,
                                                subtitle = sp.address,
                                                location = sp.location,
                                                isCurrentLocation = false,
                                            ),
                                        )
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Default.Star, contentDescription = null, tint = PLANNER_AMBER, modifier = Modifier.size(18.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sp.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    sp.address?.let {
                                        Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }

                    if (state.stopPickerSearchResults.isNotEmpty()) {
                        item {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                            Text(
                                text = "SEARCH RESULTS",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = PLANNER_SKY,
                            )
                        }
                        items(state.stopPickerSearchResults, key = { "poi-${it.id}" }) { poi ->
                            val pt = poi.accessPoints.firstOrNull()?.location ?: poi.centroid
                            val dist = RouteGeometry.distanceMeters(state.vehiclePosition, pt)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                    .clickable {
                                        onPickStop(
                                            RouteStopDraft(
                                                id = poi.id,
                                                label = poi.name,
                                                subtitle = poi.address ?: formatDistance(dist),
                                                location = pt,
                                                isCurrentLocation = false,
                                            ),
                                        )
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Default.Place, contentDescription = null, tint = PLANNER_SKY, modifier = Modifier.size(18.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(poi.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${formatDistance(dist)} • ${poi.address ?: poi.category.name.lowercase()}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun formatCoordsShort(lat: Double, lon: Double): String =
    String.format(Locale.US, "%.4f, %.4f", lat, lon)
