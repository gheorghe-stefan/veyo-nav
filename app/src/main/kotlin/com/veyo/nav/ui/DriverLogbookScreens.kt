package com.veyo.nav.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.veyo.nav.domain.model.BadgeCatalog
import com.veyo.nav.domain.model.BadgeCategory
import com.veyo.nav.domain.model.BadgeDefinition
import com.veyo.nav.domain.model.BadgeId
import com.veyo.nav.domain.model.BadgeTier
import com.veyo.nav.domain.model.DriverLogbook
import com.veyo.nav.domain.model.DriverLogbookTracker
import com.veyo.nav.domain.model.DriverShareCodeGenerator
import com.veyo.nav.domain.model.EuropeanGeoFenceCatalog
import com.veyo.nav.domain.model.EuropeanMountainPassCatalog
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.GeoPolygonRegion
import com.veyo.nav.domain.model.VehicleType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt

private val LOGBOOK_SKY = Color(0xFF38BDF8)
private val LOGBOOK_EMERALD = Color(0xFF10B981)
private val LOGBOOK_AMBER = Color(0xFFF59E0B)
private val LOGBOOK_VIOLET = Color(0xFFA78BFA)
private val LOGBOOK_SLATE_CARD = Color(0xFF0F172A)

@Composable
private fun VehicleProfileFilterBar(
    selected: VehicleType?,
    onSelect: (VehicleType?) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val options = listOf(
            null to "All Vehicles",
            VehicleType.CAR to "Daily Car",
            VehicleType.CAMPER to "Campervan",
        )
        options.forEach { (vt, label) ->
            val active = selected == vt
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (active) LOGBOOK_SKY.copy(alpha = 0.22f) else Color.Transparent,
                border = if (active) BorderStroke(1.dp, LOGBOOK_SKY.copy(alpha = 0.55f)) else null,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelect(vt) },
            ) {
                Text(
                    text = label,
                    color = if (active) LOGBOOK_SKY else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

// =========================================================================
// SCREEN 1: STATISTICS & CURATED MOUNTAIN PASSES (>= 1,700 m)
// =========================================================================

@Composable
fun LogbookStatisticsScreen(
    logbook: DriverLogbook,
    onExportLogbookJson: () -> String,
    onImportLogbookJson: (String?) -> Boolean,
    onUpdateShareCode: (String) -> Boolean,
) {
    val clipboard = LocalClipboardManager.current
    var vehicleFilter by remember { mutableStateOf<VehicleType?>(null) }
    var showAllCuratedPasses by remember { mutableStateOf(false) }
    var showCodeDialog by remember { mutableStateOf(false) }
    var codeDraft by remember(logbook.shareCode) { mutableStateOf(logbook.shareCode) }
    var copiedNotice by remember { mutableStateOf(false) }

    val stats = remember(logbook, vehicleFilter) { logbook.aggregatedStats(vehicleFilter) }
    val crossedPasses = remember(logbook, vehicleFilter) { logbook.passesForVehicle(vehicleFilter) }
    val crossedIds = remember(crossedPasses) { crossedPasses.map { it.passId }.toSet() }

    val totalKm = stats.totalDistanceMeters / 1_000.0
    val guidedKm = stats.guidedDistanceMeters / 1_000.0
    val freeKm = stats.freeDriveDistanceMeters / 1_000.0
    val guidedFraction = if (totalKm > 0.01) (guidedKm / totalKm).toFloat().coerceIn(0f, 1f) else 0.5f
    val guidedPct = (guidedFraction * 100f).roundToInt()
    val freePct = 100 - guidedPct

    val topBorderPair = stats.borderPairs.maxByOrNull { it.value }
    val topPoi = stats.poiVisits.maxByOrNull { it.value }
    val visitedCountries = stats.countryDistanceMeters.entries
        .filter { it.value > 0.0 }
        .sortedByDescending { it.value }
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface

    if (showCodeDialog) {
        AlertDialog(
            onDismissRequest = { showCodeDialog = false },
            title = { Text("Driver Share Code", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Format VEYO-ABCDE. Generated codes include at least 2 vowels between consonants so they're easy to remember across your phones.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = codeDraft,
                        onValueChange = { codeDraft = it.uppercase().take(10) },
                        singleLine = true,
                        label = { Text("Share Code") },
                        supportingText = {
                            val ok = DriverShareCodeGenerator.isValid(codeDraft)
                            Text(if (ok) "Valid VEYO-ABCDE code ✓" else "Must match VEYO-ABCDE")
                        },
                    )
                    OutlinedButton(
                        onClick = { codeDraft = DriverShareCodeGenerator.generate() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Generate Pronounceable Code")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (onUpdateShareCode(codeDraft)) {
                            showCodeDialog = false
                        }
                    },
                    enabled = DriverShareCodeGenerator.isValid(codeDraft),
                ) {
                    Text("Save Code")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCodeDialog = false }) { Text("Cancel") }
            },
        )
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            VehicleProfileFilterBar(selected = vehicleFilter, onSelect = { vehicleFilter = it })
        }

        // Hero Distance Card (Guided vs. Free-Drive split)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "TOTAL DISTANCE DRIVEN",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = LOGBOOK_SKY.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = when (vehicleFilter) {
                                    VehicleType.CAR -> "Daily Car"
                                    VehicleType.CAMPER -> "Campervan"
                                    null -> "All Vehicles"
                                },
                                color = LOGBOOK_SKY,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = formatKmWhole(totalKm),
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = formatDurationHm(stats.totalDurationSeconds),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = LOGBOOK_EMERALD,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }

                    // Dual split bar: Guided Navigation vs Free-Drive
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Guided: ${formatKmWhole(guidedKm)} ($guidedPct%)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LOGBOOK_SKY,
                            )
                            Text(
                                text = "Free-Drive: ${formatKmWhole(freeKm)} ($freePct%)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LOGBOOK_VIOLET,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.surface),
                        ) {
                            if (guidedFraction > 0f) {
                                Box(
                                    modifier = Modifier
                                        .weight(guidedFraction.coerceAtLeast(0.01f))
                                        .fillMaxHeight()
                                        .background(LOGBOOK_SKY),
                                )
                            }
                            if (guidedFraction < 1f) {
                                Box(
                                    modifier = Modifier
                                        .weight((1f - guidedFraction).coerceAtLeast(0.01f))
                                        .fillMaxHeight()
                                        .background(LOGBOOK_VIOLET),
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                    Row(modifier = Modifier.fillMaxWidth()) {
                        HeroSubMetric("Trips Logged", "${stats.tripsCount}", Modifier.weight(1f))
                        HeroSubMetric("Longest Trip", formatKmWhole(stats.longestTripMeters / 1_000.0), Modifier.weight(1f))
                        HeroSubMetric(
                            "Avg Speed",
                            String.format(Locale.US, "%.1f km/h", stats.averageSpeedKmh),
                            Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Option A Local-First Share Code & Clipboard Merge Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                border = BorderStroke(1.dp, LOGBOOK_SKY.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "DEVICE SHARE CODE & MERGE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = LOGBOOK_EMERALD.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = "Local-First",
                                color = LOGBOOK_EMERALD,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Your Share Code", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = logbook.shareCode,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.5.sp,
                                color = LOGBOOK_SKY,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(logbook.shareCode))
                                    copiedNotice = true
                                },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(if (copiedNotice) "Copied ✓" else "Copy", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    codeDraft = logbook.shareCode
                                    showCodeDialog = true
                                },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text("Edit", fontSize = 12.sp)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                val json = onExportLogbookJson()
                                clipboard.setText(AnnotatedString(json))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7), contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Export Logbook JSON", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val clip = clipboard.getText()?.text
                                onImportLogbookJson(clip)
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Import & Merge", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }

                    val linked = logbook.linkedDeviceCodes().joinToString(", ")
                    Text(
                        text = "Merged device codes: $linked • Never double-counts on re-import",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // KPI Cards Grid (2 columns)
        val kpiCards = listOf(
            KpiCardData(
                title = "Countries Visited",
                value = "${visitedCountries.size}",
                sub = visitedCountries.take(6).joinToString(", ") { it.key }.ifBlank { "Drive across Europe!" },
                accent = LOGBOOK_EMERALD,
            ),
            KpiCardData(
                title = "Borders Crossed",
                value = "${stats.borderCrossingsCount}",
                sub = topBorderPair?.let { "Top: ${it.key} (${it.value}×)" } ?: "No border crossed yet",
                accent = LOGBOOK_SKY,
            ),
            KpiCardData(
                title = "Highest Elevation",
                value = if (stats.highestElevationMeters > 0) "${stats.highestElevationMeters} m" else "—",
                sub = buildString {
                    stats.highestElevationLabel?.let { append("$it • ") }
                    append(String.format(Locale.US, "%.1f km climbed", stats.totalClimbMeters / 1_000.0))
                },
                accent = LOGBOOK_AMBER,
            ),
            KpiCardData(
                title = "Passes (≥ 1,700 m)",
                value = "${crossedPasses.size}",
                sub = "of ${EuropeanMountainPassCatalog.passes.size} curated passes",
                accent = Color(0xFFFBBF24),
            ),
            KpiCardData(
                title = "Tunnels Driven",
                value = "${stats.tunnelsCount}",
                sub = String.format(
                    Locale.US,
                    "%.1f km underground • Max %.1f km",
                    stats.tunnelDistanceMeters / 1_000.0,
                    stats.longestTunnelMeters / 1_000.0,
                ),
                accent = LOGBOOK_VIOLET,
            ),
            KpiCardData(
                title = "Roundabouts",
                value = "${stats.roundaboutsCount}",
                sub = "${logbook.eventsForBadge(BadgeId.MERRY_GO_ROUND, vehicleFilter).size} full 360° loops",
                accent = Color(0xFF22D3EE),
            ),
            KpiCardData(
                title = "Traffic Saved",
                value = formatDurationHm(stats.trafficTimeSavedSeconds),
                sub = "${stats.detoursAcceptedCount} accepted detours",
                accent = LOGBOOK_EMERALD,
            ),
            KpiCardData(
                title = "Ferries & Car-Trains",
                value = "${stats.ferriesAndCarTrainsCount}",
                sub = "Repeatable Trainspotter crossings",
                accent = Color(0xFF34D399),
            ),
            KpiCardData(
                title = "Max Speed (Stat)",
                value = if (stats.maxSpeedKmh > 0) "${stats.maxSpeedKmh} km/h" else "—",
                sub = "GPS-filtered • never a badge",
                accent = onSurfaceColor,
            ),
            KpiCardData(
                title = "Top Destination",
                value = topPoi?.let { "${it.value}×" } ?: "—",
                sub = topPoi?.key ?: "Complete trips to track",
                accent = LOGBOOK_SKY,
            ),
        )

        items(kpiCards.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pair.forEach { card ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = card.title,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = card.value,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Black,
                                color = card.accent,
                                maxLines = 1,
                            )
                            Text(
                                text = card.sub,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        // Curated Mountain Passes (>= 1,700 m) Section
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Alpine & Mountain Passes (≥ 1,700 m)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Detected automatically offline on real drives",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = LOGBOOK_AMBER.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, LOGBOOK_AMBER.copy(alpha = 0.4f)),
                        ) {
                            Text(
                                text = "${crossedPasses.size} / ${EuropeanMountainPassCatalog.passes.size}",
                                color = LOGBOOK_AMBER,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }

                    if (crossedPasses.isEmpty()) {
                        Text(
                            text = "No passes crossed yet — drive over any paved European pass ≥ 1,700 m (e.g. Arlberg, Flüela, Furka, Umbrail, Stelvio) to log it here!",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        crossedPasses.forEach { rec ->
                            val countForFilter = if (vehicleFilter == null) {
                                rec.crossingCount
                            } else {
                                rec.countByVehicle[vehicleFilter] ?: rec.crossingCount
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${rec.passName} (${rec.countryCode})",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "Last: ${formatDateShort(rec.lastCrossedEpochMs)} • Crossed ${countForFilter}×",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${rec.altitudeMeters} m",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Black,
                                        color = LOGBOOK_AMBER,
                                    )
                                    Text("Conquered ✓", fontSize = 10.sp, color = LOGBOOK_EMERALD, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    TextButton(
                        onClick = { showAllCuratedPasses = !showAllCuratedPasses },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(
                            if (showAllCuratedPasses) "Hide Curated Pass Catalog"
                            else "Browse All ${EuropeanMountainPassCatalog.passes.size} Curated Passes ≥ 1,700 m",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    if (showAllCuratedPasses) {
                        val sortedCatalog = remember {
                            EuropeanMountainPassCatalog.passes.sortedByDescending { it.altitudeMeters }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            sortedCatalog.forEach { pass ->
                                val conquered = pass.id in crossedIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (conquered) LOGBOOK_EMERALD.copy(alpha = 0.12f)
                                            else MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                                        )
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${pass.name} (${pass.countryCode})",
                                            fontSize = 12.sp,
                                            fontWeight = if (conquered) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = pass.region,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = if (conquered) "${pass.altitudeMeters} m ✓" else "${pass.altitudeMeters} m",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (conquered) LOGBOOK_EMERALD else LOGBOOK_AMBER,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class KpiCardData(
    val title: String,
    val value: String,
    val sub: String,
    val accent: Color,
)

@Composable
private fun HeroSubMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

// =========================================================================
// SCREEN 2: BADGES DASHBOARD, CUSTOM ARTWORK & REPEATABLE EARN LOG
// =========================================================================

@Composable
fun LogbookBadgesScreen(
    logbook: DriverLogbook,
    initialHighlightBadgeId: BadgeId? = null,
    onHighlightConsumed: () -> Unit = {},
) {
    var vehicleFilter by remember { mutableStateOf<VehicleType?>(null) }
    var categoryFilter by remember { mutableStateOf("ALL") }
    var selectedBadgeId by remember(initialHighlightBadgeId) { mutableStateOf(initialHighlightBadgeId) }

    LaunchedEffect(initialHighlightBadgeId) {
        if (initialHighlightBadgeId != null) {
            selectedBadgeId = initialHighlightBadgeId
            onHighlightConsumed()
        }
    }

    val stats = remember(logbook, vehicleFilter) { logbook.aggregatedStats(vehicleFilter) }
    val unlockedCount = remember(logbook, vehicleFilter) { logbook.unlockedBadgeCount(vehicleFilter) }
    val totalEarns = remember(logbook, vehicleFilter) { logbook.totalBadgeEarns(vehicleFilter) }

    val visibleBadges = remember(logbook, vehicleFilter, categoryFilter) {
        BadgeCatalog.all.filter { def ->
            val events = logbook.eventsForBadge(def.id, vehicleFilter)
            val unlocked = events.isNotEmpty()
            when (categoryFilter) {
                "UNLOCKED" -> unlocked
                "QUIRKY" -> def.category == BadgeCategory.QUIRKY
                "EXPLORER" -> def.category == BadgeCategory.EXPLORER
                "LOCKED" -> !unlocked
                else -> true
            }
        }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            VehicleProfileFilterBar(selected = vehicleFilter, onSelect = { vehicleFilter = it })
        }

        // Collection Summary & Filter Chips
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Collection Progress", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("$unlockedCount", fontSize = 24.sp, fontWeight = FontWeight.Black, color = LOGBOOK_AMBER)
                                Text(
                                    "/ ${BadgeCatalog.all.size} Badges",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 3.dp),
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = LOGBOOK_EMERALD.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, LOGBOOK_EMERALD.copy(alpha = 0.4f)),
                        ) {
                            Text(
                                text = "$totalEarns total earns",
                                color = LOGBOOK_EMERALD,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val filters = listOf(
                            "ALL" to "All",
                            "UNLOCKED" to "Unlocked",
                            "QUIRKY" to "Quirky",
                            "EXPLORER" to "Explorer",
                            "LOCKED" to "Locked / Secret",
                        )
                        filters.forEach { (key, label) ->
                            VeyoChoicePill(
                                label = label,
                                selected = categoryFilter == key,
                                onClick = { categoryFilter = key },
                                compact = true,
                                showCheckWhenSelected = false,
                            )
                        }
                    }
                }
            }
        }

        // Selected Badge Detail Inspector (shows full earn history for repeatable badges!)
        selectedBadgeId?.let { inspectedId ->
            item {
                val def = BadgeCatalog.definition(inspectedId)
                val events = logbook.eventsForBadge(inspectedId, vehicleFilter)
                val unlocked = events.isNotEmpty()
                val displayTitle = if (def.isSecret && !unlocked) "??? (Hidden Badge)" else def.title
                val displayDesc = if (def.isSecret && !unlocked) {
                    "A rare European road-trip surprise. Revealed when earned."
                } else {
                    def.description
                }
                val displayRule = if (def.isSecret && !unlocked) "Rule: Hidden until unlocked" else def.ruleText

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = LOGBOOK_SLATE_CARD.copy(alpha = 0.92f),
                    border = BorderStroke(1.5.dp, LOGBOOK_SKY.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            BadgeEmblemCanvas(
                                badgeId = inspectedId,
                                unlocked = unlocked,
                                modifier = Modifier.size(76.dp),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = displayTitle,
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (events.size > 1) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = LOGBOOK_EMERALD.copy(alpha = 0.25f),
                                        ) {
                                            Text(
                                                text = "×${events.size}",
                                                color = Color(0xFF6EE7B7),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Text(displayDesc, color = Color(0xFFCBD5E1), fontSize = 12.sp)
                                Text(displayRule, color = LOGBOOK_SKY, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        if (events.isNotEmpty()) {
                            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                            Text(
                                text = if (def.repeatable) "EARN HISTORY (${events.size}×)" else "UNLOCK RECORD",
                                color = Color(0xFF94A3B8),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                            )
                            events.take(8).forEach { ev ->
                                val coords = if (ev.latitude != null && ev.longitude != null) {
                                    String.format(Locale.US, "%.3f°N, %.3f°E", ev.latitude, ev.longitude)
                                } else {
                                    ""
                                }
                                val veh = if (ev.vehicleType == VehicleType.CAMPER) "Campervan" else "Daily Car"
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.06f))
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(ev.placeLabel, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Text(veh, color = LOGBOOK_SKY, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Text(ev.detail, color = Color(0xFFCBD5E1), fontSize = 11.sp)
                                    Text(
                                        text = buildString {
                                            append(formatDateTime(ev.timestampEpochMs))
                                            if (coords.isNotBlank()) append("  •  $coords")
                                        },
                                        color = Color(0xFF6EE7B7),
                                        fontSize = 10.sp,
                                    )
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { selectedBadgeId = null }) {
                                Text("Close Details", color = LOGBOOK_SKY)
                            }
                        }
                    }
                }
            }
        }

        // Badge Cards
        items(visibleBadges, key = { it.id.name }) { def ->
            val events = logbook.eventsForBadge(def.id, vehicleFilter)
            val unlocked = events.isNotEmpty()
            val isSelected = selectedBadgeId == def.id
            val progressInfo = badgeMilestoneProgress(def, logbook, stats)
            BadgeListCard(
                def = def,
                unlocked = unlocked,
                earnCount = events.size,
                latestTimestampMs = events.firstOrNull()?.timestampEpochMs,
                latestVehicle = events.firstOrNull()?.vehicleType,
                progressFraction = progressInfo?.first,
                progressLabel = progressInfo?.second,
                highlighted = isSelected,
                onClick = { selectedBadgeId = if (isSelected) null else def.id },
            )
        }
    }
}

@Composable
private fun BadgeListCard(
    def: BadgeDefinition,
    unlocked: Boolean,
    earnCount: Int,
    latestTimestampMs: Long?,
    latestVehicle: VehicleType?,
    progressFraction: Float?,
    progressLabel: String?,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val tierColor = when (def.tier) {
        BadgeTier.GOLD -> LOGBOOK_AMBER
        BadgeTier.SILVER -> Color(0xFF94A3B8)
        BadgeTier.QUIRKY -> LOGBOOK_VIOLET
        BadgeTier.BRONZE -> Color(0xFFD97706)
        BadgeTier.SECRET -> Color(0xFF818CF8)
    }
    val title = if (def.isSecret && !unlocked) "??? (Hidden Badge)" else def.title
    val desc = if (def.isSecret && !unlocked) "A rare European road-trip surprise. Revealed when earned." else def.description

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (unlocked) 0.46f else 0.28f),
        border = BorderStroke(
            width = if (highlighted) 1.8.dp else 1.dp,
            color = if (highlighted) LOGBOOK_SKY else MaterialTheme.colorScheme.outline.copy(alpha = if (unlocked) 0.4f else 0.22f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BadgeEmblemCanvas(
                badgeId = def.id,
                unlocked = unlocked,
                modifier = Modifier.size(62.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (earnCount > 1) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = LOGBOOK_EMERALD.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, LOGBOOK_EMERALD.copy(alpha = 0.5f)),
                            ) {
                                Text(
                                    text = "×$earnCount",
                                    color = LOGBOOK_EMERALD,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = tierColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, tierColor.copy(alpha = 0.4f)),
                        ) {
                            Text(
                                text = def.tier.label,
                                color = tierColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Text(
                    text = desc,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (unlocked && latestTimestampMs != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatDateShort(latestTimestampMs),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LOGBOOK_EMERALD,
                        )
                        val vLabel = if (latestVehicle == VehicleType.CAMPER) "Campervan" else "Daily Car"
                        Text(
                            text = if (def.repeatable) "$vLabel • Repeatable" else vLabel,
                            fontSize = 11.sp,
                            color = LOGBOOK_SKY,
                        )
                    }
                } else if (progressFraction != null && progressLabel != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.surface),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .background(LOGBOOK_SKY),
                            )
                        }
                        Text(progressLabel, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Text(
                        text = if (def.isSecret) "Mystery condition" else def.ruleText,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun badgeMilestoneProgress(
    def: BadgeDefinition,
    logbook: DriverLogbook,
    stats: com.veyo.nav.domain.model.ProfileStatsBucket,
): Pair<Float, String>? = when (def.id) {
    BadgeId.CAMPERVAN_NOMAD -> {
        val km = logbook.aggregatedStats(VehicleType.CAMPER).totalDistanceMeters / 1_000.0
        val frac = (km / DriverLogbookTracker.CAMPER_NOMAD_KM).toFloat().coerceIn(0f, 1f)
        frac to "${km.toInt()} / ${DriverLogbookTracker.CAMPER_NOMAD_KM.toInt()} km on Campervan"
    }
    BadgeId.TRAFFIC_DODGER -> {
        val min = logbook.aggregatedStats(null).trafficTimeSavedSeconds / 60L
        val targetMin = DriverLogbookTracker.TRAFFIC_DODGER_SECONDS / 60L
        val frac = (min.toDouble() / targetMin.toDouble()).toFloat().coerceIn(0f, 1f)
        frac to "$min / $targetMin min saved via detours"
    }
    BadgeId.ARCTIC_CIRCLE -> {
        val maxLat = stats.maxLatitudeDegrees
        val frac = ((maxLat - 45.0) / (DriverLogbookTracker.ARCTIC_CIRCLE_LAT - 45.0)).toFloat().coerceIn(0f, 1f)
        val txt = if (maxLat > 0.0) {
            String.format(Locale.US, "Max %.1f°N / 66.56°N", maxLat)
        } else {
            "Cross 66.56°N (Tromsø / Lofoten)"
        }
        frac to txt
    }
    else -> null
}

// =========================================================================
// SCREEN 3: EUROPE & SUB-REGION (CH / AT / DE) INTERACTIVE HEATMAP
// =========================================================================

@Composable
fun LogbookEuropeHeatmapScreen(
    logbook: DriverLogbook,
) {
    var vehicleFilter by remember { mutableStateOf<VehicleType?>(null) }
    var mapMode by remember { mutableStateOf("EUROPE") } // EUROPE, CH, AT, DE
    var selectedRegion by remember { mutableStateOf<GeoPolygonRegion?>(null) }

    val stats = remember(logbook, vehicleFilter) { logbook.aggregatedStats(vehicleFilter) }
    val regions = remember(mapMode) {
        when (mapMode) {
            "CH" -> EuropeanGeoFenceCatalog.chCantons
            "AT" -> EuropeanGeoFenceCatalog.atStates
            "DE" -> EuropeanGeoFenceCatalog.deStates
            else -> EuropeanGeoFenceCatalog.countries
        }
    }

    val kmByRegion = remember(regions, stats, mapMode) {
        regions.associate { reg ->
            val meters = if (mapMode == "EUROPE") {
                stats.countryDistanceMeters[reg.code] ?: 0.0
            } else {
                stats.subRegionDistanceMeters[reg.storageKey] ?: 0.0
            }
            reg.storageKey to (meters / 1_000.0)
        }
    }

    val visitedCount = kmByRegion.values.count { it > 0.0 }
    val rankedItems = remember(regions, kmByRegion) {
        regions
            .map { it to (kmByRegion[it.storageKey] ?: 0.0) }
            .filter { it.second > 0.0 }
            .sortedByDescending { it.second }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            VehicleProfileFilterBar(selected = vehicleFilter, onSelect = { vehicleFilter = it })
        }

        // Map Scope Toggle (Europe / CH Cantons / AT States / DE States)
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    "EUROPE" to "Europe",
                    "CH" to "CH Cantons",
                    "AT" to "AT States",
                    "DE" to "DE States",
                ).forEach { (mode, label) ->
                    VeyoChoicePill(
                        label = label,
                        selected = mapMode == mode,
                        onClick = {
                            mapMode = mode
                            selectedRegion = null
                        },
                        compact = true,
                        showCheckWhenSelected = false,
                    )
                }
            }
        }

        // Interactive Vector Geographic Heatmap Canvas
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF0B1320),
                border = BorderStroke(1.dp, Color(0xFF334155)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when (mapMode) {
                                "CH" -> "Switzerland Cantons ($visitedCount / ${regions.size})"
                                "AT" -> "Austria Bundesländer ($visitedCount / ${regions.size})"
                                "DE" -> "Germany Bundesländer ($visitedCount / ${regions.size})"
                                else -> "Europe Countries ($visitedCount / ${regions.size})"
                            },
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (mapMode != "EUROPE") {
                            Text(
                                text = "← Europe",
                                color = LOGBOOK_SKY,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable {
                                    mapMode = "EUROPE"
                                    selectedRegion = null
                                },
                            )
                        }
                    }

                    VectorGeoHeatmapCanvas(
                        regions = regions,
                        kmByKey = kmByRegion,
                        selectedKey = selectedRegion?.storageKey,
                        onSelectRegion = { selectedRegion = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(if (mapMode == "EUROPE") 1.05f else 1.32f),
                    )

                    // Interactive Selection Readout + Drill-Down
                    val sel = selectedRegion
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF0F172A),
                        border = BorderStroke(1.dp, Color(0xFF334155)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (sel != null) {
                                val km = kmByRegion[sel.storageKey] ?: 0.0
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${sel.name} (${sel.code})",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (km > 0.0) "${formatKmWhole(km)} driven" else "Not visited yet",
                                        color = if (km > 0.0) LOGBOOK_EMERALD else Color(0xFF94A3B8),
                                        fontSize = 11.sp,
                                    )
                                }
                                if (mapMode == "EUROPE" && sel.hasSubRegions) {
                                    Button(
                                        onClick = {
                                            mapMode = sel.code
                                            selectedRegion = null
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Text("Open ${sel.code} →", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else {
                                Text(
                                    text = if (mapMode == "EUROPE") {
                                        "Tap any country to inspect km • Tap CH, AT, or DE for sub-regions"
                                    } else {
                                        "Tap any canton or state to inspect distance driven"
                                    },
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }

                    // 5-Step Heatmap Scale Legend
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LegendSwatch(Color(0xFF1E293B), "0 km")
                        LegendSwatch(Color(0xFF0F4C5C), "< 300")
                        LegendSwatch(Color(0xFF0284C7), "300–1.5k")
                        LegendSwatch(Color(0xFF10B981), "1.5k–3k")
                        LegendSwatch(Color(0xFFF59E0B), "3k+ km")
                    }
                }
            }
        }

        // Ranked Distance Breakdown
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (mapMode == "EUROPE") "Top Countries by Distance" else "$mapMode Sub-Regions by Distance",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        val sumKm = rankedItems.sumOf { it.second }
                        Text(
                            text = formatKmWhole(sumKm),
                            color = LOGBOOK_SKY,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    if (rankedItems.isEmpty()) {
                        Text(
                            text = "No real driving distance logged in this region yet. Both active navigation and free-drive (> 15 km/h) automatically fill your heatmap!",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val maxKm = rankedItems.first().second.coerceAtLeast(1.0)
                        rankedItems.forEach { (reg, km) ->
                            val frac = (km / maxKm).toFloat().coerceIn(0.05f, 1f)
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (mapMode == "EUROPE" && reg.hasSubRegions) {
                                            mapMode = reg.code
                                            selectedRegion = null
                                        } else {
                                            selectedRegion = reg
                                        }
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "${reg.name} (${reg.code})",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = formatKmWhole(km),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(MaterialTheme.colorScheme.surface),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(frac)
                                            .fillMaxHeight()
                                            .background(heatmapColorForKm(km)),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VectorGeoHeatmapCanvas(
    regions: List<GeoPolygonRegion>,
    kmByKey: Map<String, Double>,
    selectedKey: String?,
    onSelectRegion: (GeoPolygonRegion) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Compute geographic bounds with cosine longitude scaling for authentic European proportions
    val bounds = remember(regions) {
        val minLat = regions.minOf { it.minLat }
        val maxLat = regions.maxOf { it.maxLat }
        val minLon = regions.minOf { it.minLon }
        val maxLon = regions.maxOf { it.maxLon }
        val midLatRad = Math.toRadians((minLat + maxLat) * 0.5)
        val lonScale = cos(midLatRad).coerceIn(0.35, 1.0)
        GeoMapProjection(minLat, maxLat, minLon, maxLon, lonScale)
    }

    val codePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val kmPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
    }

    Canvas(
        modifier = modifier.pointerInput(regions, bounds) {
            detectTapGestures { offset ->
                val geo = bounds.unproject(offset.x, offset.y, size.width.toFloat(), size.height.toFloat())
                // Hit-test polygons (microstates/small cantons first)
                val hit = regions.firstOrNull { it.contains(geo) }
                    ?: regions.minByOrNull { reg ->
                        val p = bounds.project(reg.labelPoint.latitude, reg.labelPoint.longitude, size.width.toFloat(), size.height.toFloat())
                        val dx = p.x - offset.x
                        val dy = p.y - offset.y
                        dx * dx + dy * dy
                    }
                if (hit != null) onSelectRegion(hit)
            }
        },
    ) {
        val w = size.width
        val h = size.height
        // Draw larger countries first, microstates on top so they remain clickable & visible
        val drawOrder = regions.sortedBy { if (it.isMicrostate) 1 else 0 }

        for (reg in drawOrder) {
            val km = kmByKey[reg.storageKey] ?: 0.0
            val fillColor = heatmapColorForKm(km)
            val isSelected = reg.storageKey == selectedKey

            val path = Path()
            reg.vertices.forEachIndexed { idx, (lat, lon) ->
                val pt = bounds.project(lat, lon, w, h)
                if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
            }
            path.close()

            drawPath(path = path, color = fillColor)
            drawPath(
                path = path,
                color = if (isSelected) Color.White else Color(0xFF0F172A),
                style = Stroke(width = if (isSelected) 2.5.dp.toPx() else 1.2.dp.toPx()),
            )
        }

        // Draw code + km text labels directly on visited (and major) polygons
        val codeTextPx = (minOf(w, h) * 0.031f).coerceIn(22f, 34f)
        val kmTextPx = (minOf(w, h) * 0.025f).coerceIn(18f, 27f)
        codePaint.textSize = codeTextPx
        kmPaint.textSize = kmTextPx

        for (reg in drawOrder) {
            val km = kmByKey[reg.storageKey] ?: 0.0
            if (reg.isMicrostate && km <= 0.0) continue
            val pt = bounds.project(reg.labelPoint.latitude, reg.labelPoint.longitude, w, h)
            codePaint.color = if (km > 0.0) android.graphics.Color.WHITE else android.graphics.Color.argb(140, 148, 163, 184)
            drawContext.canvas.nativeCanvas.drawText(
                reg.code,
                pt.x,
                if (km > 0.0) pt.y - 2f else pt.y + codeTextPx * 0.35f,
                codePaint,
            )
            if (km > 0.0) {
                kmPaint.color = android.graphics.Color.argb(235, 226, 232, 240)
                val kmStr = if (km >= 1000.0) {
                    String.format(Locale.US, "%.1fk", km / 1000.0)
                } else {
                    "${km.roundToInt()}"
                }
                drawContext.canvas.nativeCanvas.drawText(
                    kmStr,
                    pt.x,
                    pt.y + kmTextPx * 0.95f,
                    kmPaint,
                )
            }
        }
    }
}

private data class GeoMapProjection(
    val minLat: Double,
    val maxLat: Double,
    val minLon: Double,
    val maxLon: Double,
    val lonScale: Double,
) {
    private val geoW = ((maxLon - minLon) * lonScale).coerceAtLeast(0.01)
    private val geoH = (maxLat - minLat).coerceAtLeast(0.01)

    fun project(lat: Double, lon: Double, canvasW: Float, canvasH: Float): Offset {
        val pad = minOf(canvasW, canvasH) * 0.05f
        val availW = (canvasW - pad * 2f).coerceAtLeast(1f)
        val availH = (canvasH - pad * 2f).coerceAtLeast(1f)
        val scale = minOf(availW / geoW, availH / geoH)
        val drawnW = (geoW * scale).toFloat()
        val drawnH = (geoH * scale).toFloat()
        val offsetX = (canvasW - drawnW) * 0.5f
        val offsetY = (canvasH - drawnH) * 0.5f

        val x = offsetX + (((lon - minLon) * lonScale) * scale).toFloat()
        val y = offsetY + ((maxLat - lat) * scale).toFloat()
        return Offset(x, y)
    }

    fun unproject(px: Float, py: Float, canvasW: Float, canvasH: Float): GeoPoint {
        val pad = minOf(canvasW, canvasH) * 0.05f
        val availW = (canvasW - pad * 2f).coerceAtLeast(1f)
        val availH = (canvasH - pad * 2f).coerceAtLeast(1f)
        val scale = minOf(availW / geoW, availH / geoH)
        val drawnW = (geoW * scale).toFloat()
        val drawnH = (geoH * scale).toFloat()
        val offsetX = (canvasW - drawnW) * 0.5f
        val offsetY = (canvasH - drawnH) * 0.5f

        val lon = minLon + ((px - offsetX) / scale) / lonScale
        val lat = maxLat - ((py - offsetY) / scale)
        return GeoPoint(lat, lon)
    }
}

@Composable
private fun LegendSwatch(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(11.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
                .border(0.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(3.dp)),
        )
        Text(label, color = Color(0xFF94A3B8), fontSize = 11.sp)
    }
}

private fun heatmapColorForKm(km: Double): Color = when {
    km <= 0.0 -> Color(0xFF1E293B)
    km < 300.0 -> Color(0xFF0F4C5C)
    km < 1_500.0 -> Color(0xFF0284C7)
    km < 3_000.0 -> Color(0xFF10B981)
    else -> Color(0xFFF59E0B)
}

private fun formatKmWhole(km: Double): String =
    if (km >= 100.0) {
        String.format(Locale.US, "%,d km", km.roundToInt())
    } else if (km > 0.0) {
        String.format(Locale.US, "%.1f km", km)
    } else {
        "0 km"
    }

private fun formatDurationHm(seconds: Long): String {
    if (seconds <= 0L) return "0 m"
    val totalMin = seconds / 60L
    val h = totalMin / 60L
    val m = totalMin % 60L
    return if (h > 0L) "${h} h ${m} m" else "${m} m"
}

private fun formatDateShort(epochMs: Long): String =
    SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(epochMs))

private fun formatDateTime(epochMs: Long): String =
    SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.US).format(Date(epochMs))
