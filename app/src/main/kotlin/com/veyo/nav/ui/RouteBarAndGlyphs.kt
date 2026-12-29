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


/**
 * Authentic TomTom-style proportional vertical Route Bar:
 * - Sleek dark translucent vertical track with central route spine
 * - Proportional stretch bars on the spine for tunnels, toll stretches, traffic jams, and closed lanes (hatched!)
 * - Crisp circular icon badges (blue petrol pump, emerald parking, paired country flags in driving order, etc.)
 * - Bottom white navigation arrow (YOU) + distance to the closest upcoming event
 * - Tapping any event centers the map directly on it!
 */
@Composable
internal fun CorridorRailOverlay(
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
    val nextRelevantNode = track.nodes.firstOrNull { node ->
        val endM = node.item.routeDistanceMeters + node.item.lengthMeters.coerceAtLeast(0.0)
        endM > currentRouteDistanceMeters
    }
    val bottomDistanceMeters: Double = if (nextRelevantNode != null) {
        val startM = nextRelevantNode.item.routeDistanceMeters
        val endM = startM + nextRelevantNode.item.lengthMeters.coerceAtLeast(0.0)
        if (currentRouteDistanceMeters >= startM && endM > currentRouteDistanceMeters) {
            (endM - currentRouteDistanceMeters).coerceAtLeast(0.0)
        } else {
            (startM - currentRouteDistanceMeters).coerceAtLeast(0.0)
        }
    } else {
        (totalRouteLengthMeters - currentRouteDistanceMeters).coerceAtLeast(0.0)
    }
    val bottomIndicatorColor: Color? = nextRelevantNode?.let { corridorAccentColor(it.item.type) }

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
                        // Hide once the car enters this gap — the bottom readout already live-counts it down.
                        if (currentRouteDistanceMeters >= hint.startDistanceMeters) return@forEach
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        ) {
                            if (!isScrolled && bottomIndicatorColor != null) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(bottomIndicatorColor),
                                )
                            }
                            Text(
                                text = if (isScrolled) {
                                    "+${RouteBarPresentationPolicy.formatDistance(scrolledAheadMeters)}"
                                } else {
                                    RouteBarPresentationPolicy.formatDistance(bottomDistanceMeters)
                                },
                                fontSize = if (wideMode) 13.sp else 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                color = if (isScrolled) VeyoHudCyanGlow else Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

internal enum class Set3NeonGlyph {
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
internal fun Set3NeonGlyphCanvas(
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
internal fun CheckeredFinishFlagBadge(large: Boolean) {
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

internal fun hazardAccentColor(kind: TrafficHazardKind): Color = when (kind) {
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

internal fun hazardGlyph(kind: TrafficHazardKind): Set3NeonGlyph = when (kind) {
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

internal fun corridorAccentColor(type: CorridorItemType): Color = when (type) {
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
internal fun TomTomCorridorBadge(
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
/**
 * Semi-permanent HUD pill displayed while driving inside a Tunnel, Traffic/Roadworks stretch,
 * Ferry, or Car Train — shows name, remaining distance, and live progress bar, and disappears
 * automatically upon exiting the stretch.
 */
internal fun ActiveStretchBanner(
    allCorridorItems: List<CorridorTimelineItem>,
    currentProgressMeters: Double,
    modifier: Modifier = Modifier,
) {
    val activeItem = allCorridorItems.firstOrNull { item ->
        val isStretchType = item.type == CorridorItemType.TUNNEL ||
            item.type == CorridorItemType.TRAFFIC ||
            item.type == CorridorItemType.CLOSED_LANE ||
            item.type == CorridorItemType.FERRY ||
            item.type == CorridorItemType.CAR_TRAIN
        isStretchType &&
            item.lengthMeters >= 50.0 &&
            currentProgressMeters >= item.routeDistanceMeters &&
            currentProgressMeters < (item.routeDistanceMeters + item.lengthMeters)
    } ?: return

    val remainingMeters = (activeItem.routeDistanceMeters + activeItem.lengthMeters - currentProgressMeters)
        .coerceAtLeast(0.0)
    val fraction = ((currentProgressMeters - activeItem.routeDistanceMeters) / activeItem.lengthMeters)
        .toFloat()
        .coerceIn(0f, 1f)
    val accent = activeItem.hazardKind?.let { hazardAccentColor(it) } ?: corridorAccentColor(activeItem.type)
    val glyph = activeItem.hazardKind?.let { hazardGlyph(it) } ?: when (activeItem.type) {
        CorridorItemType.TUNNEL -> Set3NeonGlyph.TUNNEL
        CorridorItemType.CAR_TRAIN, CorridorItemType.FERRY -> Set3NeonGlyph.CAR_TRAIN
        CorridorItemType.CLOSED_LANE -> Set3NeonGlyph.ROAD_CLOSED
        else -> Set3NeonGlyph.TRAFFIC_QUEUE
    }
    val title = activeItem.label.takeIf { it.isNotBlank() } ?: when (activeItem.type) {
        CorridorItemType.TUNNEL -> "Tunnel"
        CorridorItemType.CAR_TRAIN -> "Car Train"
        CorridorItemType.FERRY -> "Ferry"
        CorridorItemType.CLOSED_LANE -> "Roadworks"
        else -> "Traffic"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = VeyoHudGlassBg,
        contentColor = Color.White,
        border = BorderStroke(1.1.dp, accent.copy(alpha = 0.65f)),
        shadowElevation = 8.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Set3NeonGlyphCanvas(
                        glyph = glyph,
                        accentColor = accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "${formatDistance(remainingMeters)} left",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent,
                    maxLines = 1,
                )
            }
            LinearProgressIndicator(
                progress = { fraction },
                color = accent,
                trackColor = Color.White.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp)),
            )
        }
    }
}

@Composable
internal fun TrafficIncidentDetailCard(
    incident: TrafficIncident,
    hasActiveRoute: Boolean,
    onAvoid: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hazardKind = incident.resolvedHazardKind
    val accentColor = hazardAccentColor(hazardKind)
    val title = incident.categoryLabel ?: incident.description.take(26)
    val meta = buildList {
        if (incident.lengthMeters > 0.0) add(formatDistance(incident.lengthMeters))
        if (incident.delaySeconds >= 60L) add("+${incident.delaySeconds / 60L} min")
    }.joinToString(" • ").ifBlank { incident.description.take(32) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = VeyoHudGlassBg,
        contentColor = Color.White,
        border = BorderStroke(1.3.dp, accentColor.copy(alpha = 0.75f)),
        shadowElevation = 10.dp,
        modifier = modifier.widthIn(max = 310.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Set3NeonGlyphCanvas(
                glyph = hazardGlyph(hazardKind),
                accentColor = accentColor,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = meta,
                    fontSize = 11.sp,
                    color = Color(0xFFCBD5E1),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (hasActiveRoute) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor.copy(alpha = 0.24f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onAvoid),
                ) {
                    Text(
                        text = "Avoid?",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss",
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
internal fun CorridorEventDetailCard(
    item: CorridorTimelineItem,
    distanceAheadMeters: Double,
    openedFromOverview: Boolean,
    onAvoidSection: () -> Unit,
    onBackToOverview: () -> Unit,
    onAddStop: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val canAddAsStop = item.type == CorridorItemType.FUEL || item.type == CorridorItemType.PARKING
    val canAvoidThisSection = item.type.isAvoidableSection
    val accent = item.hazardKind?.let { hazardAccentColor(it) } ?: corridorAccentColor(item.type)
    val fromCode = item.fromCountryCode
    val toCode = item.toCountryCode
    val titlePrefix = if (item.type == CorridorItemType.BORDER && fromCode != null && toCode != null) {
        "${countryFlagEmoji(fromCode)} → ${countryFlagEmoji(toCode)} "
    } else {
        ""
    }
    val sub = buildList {
        add("${formatDistance(distanceAheadMeters)} ahead")
        if (item.lengthMeters > 0.0) add(formatDistance(item.lengthMeters))
    }.joinToString(" • ")

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = VeyoHudGlassBg,
        contentColor = Color.White,
        border = BorderStroke(1.3.dp, accent.copy(alpha = 0.72f)),
        shadowElevation = 10.dp,
        modifier = modifier.widthIn(max = 320.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = "$titlePrefix${item.label}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = sub,
                    fontSize = 11.sp,
                    color = Color(0xFFCBD5E1),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (canAvoidThisSection) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.24f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onAvoidSection),
                ) {
                    Text(
                        text = "Avoid?",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            } else if (canAddAsStop) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = VeyoHudCyanGlow.copy(alpha = 0.20f),
                    border = BorderStroke(1.dp, VeyoHudCyanGlow.copy(alpha = 0.75f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onAddStop),
                ) {
                    Text(
                        text = "Add stop",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    )
                }
            }
            if (openedFromOverview) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = VeyoHudGlassOrb,
                    border = BorderStroke(1.dp, VeyoHudGlassBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onBackToOverview),
                ) {
                    Text(
                        text = "List",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFE2E8F0),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss",
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

internal fun countryFlagEmoji(iso2: String): String {
    val upper = iso2.uppercase()
    if (upper.length != 2) return upper
    val first = Character.toChars(0x1F1E6 + (upper[0] - 'A'))
    val second = Character.toChars(0x1F1E6 + (upper[1] - 'A'))
    return String(first) + String(second)
}

internal fun formatShortKm(meters: Double): String =
    if (meters >= 100_000.0) {
        String.format(Locale.US, "%.0fkm", meters / 1_000.0)
    } else if (meters >= 1_000.0) {
        String.format(Locale.US, "%.1fkm", meters / 1_000.0)
    } else {
        "${meters.toInt()}m"
    }

@Composable
internal fun PoiSemanticBadge(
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

internal fun poiCategoryDisplayName(category: PoiCategory): String = when (category) {
    PoiCategory.PARKING -> "Parking"
    PoiCategory.FUEL -> "Fuel Station"
    PoiCategory.REST_AREA -> "Highway Rest Area"
    PoiCategory.RESTAURANT -> "Restaurant"
    PoiCategory.CAMPING -> "Camping / Stellplatz"
    PoiCategory.EV_CHARGING -> "EV Charging"
    PoiCategory.CITY_CENTER -> "Place / Town"
}

