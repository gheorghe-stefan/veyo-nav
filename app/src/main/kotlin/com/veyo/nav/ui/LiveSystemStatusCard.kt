package com.veyo.nav.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.veyo.nav.diagnostics.PowerDiagnosticsSnapshot
import com.veyo.nav.domain.model.MapProviderId
import com.veyo.nav.domain.model.PackDownloadState
import com.veyo.nav.domain.model.RoutingEngineSource
import com.veyo.nav.state.NavigationUiState

enum class StatusTone {
    LIVE,
    FALLBACK,
    INFO,
    MISSING,
}

data class PrecedenceStep(
    val rank: Int,
    val label: String,
    val isActive: Boolean,
)

data class ServiceLiveStatus(
    val title: String,
    val badgeText: String,
    val badgeTone: StatusTone,
    val steps: List<PrecedenceStep>,
    val footnote: String? = null,
)

data class LiveSystemStatusModel(
    val networkBadge: String,
    val networkTone: StatusTone,
    val routing: ServiceLiveStatus,
    val mapTiles: ServiceLiveStatus,
    val liveTraffic: ServiceLiveStatus,
)

private val STATUS_LIVE = Color(0xFF059669)
private val STATUS_FALLBACK = Color(0xFFD97706)
private val STATUS_INFO = Color(0xFF0284C7)
private val STATUS_MISSING = Color(0xFFDC2626)

private fun StatusTone.color(): Color = when (this) {
    StatusTone.LIVE -> STATUS_LIVE
    StatusTone.FALLBACK -> STATUS_FALLBACK
    StatusTone.INFO -> STATUS_INFO
    StatusTone.MISSING -> STATUS_MISSING
}

/**
 * Computes the live status and exact fallback precedence chain for Routing, Map Tiles,
 * and Live Traffic so the Settings Hub reflects what is currently active.
 */
fun buildLiveSystemStatus(
    state: NavigationUiState,
    powerSnapshot: PowerDiagnosticsSnapshot,
): LiveSystemStatusModel {
    val netUpper = powerSnapshot.networkStatus.trim().uppercase()
    val isOffline = netUpper == "OFFLINE"

    val (networkBadge, networkTone) = when (netUpper) {
        "OFFLINE" -> "OFFLINE" to StatusTone.MISSING
        "WIFI" -> "ONLINE • Wi-Fi" to StatusTone.LIVE
        "CELLULAR" -> "ONLINE • Mobile" to StatusTone.LIVE
        "BLUETOOTH" -> "ONLINE • Bluetooth" to StatusTone.LIVE
        "ETHERNET" -> "ONLINE • Ethernet" to StatusTone.LIVE
        "VPN" -> "ONLINE • VPN" to StatusTone.LIVE
        "UNKNOWN", "" -> "Checking net…" to StatusTone.INFO
        else -> "ONLINE • ${powerSnapshot.networkStatus}" to StatusTone.LIVE
    }

    // 1. Routing
    val installedRoutingPacks = state.routingPacks.filter { it.state is PackDownloadState.Installed }
    val offlinePackLabel = when (installedRoutingPacks.size) {
        0 -> "No pack installed"
        1 -> installedRoutingPacks.first().pack.name
        else -> "${installedRoutingPacks.size} packs"
    }
    val (routingBadge, routingTone, routingActiveRank) = when {
        state.isRouting -> Triple("Calculating…", StatusTone.INFO, if (isOffline) 2 else 1)
        state.routingEngineSource == RoutingEngineSource.ONLINE_VALHALLA ->
            Triple("Online Valhalla", StatusTone.LIVE, 1)
        state.routingEngineSource == RoutingEngineSource.OFFLINE_VALHALLA ->
            Triple("Offline Valhalla", StatusTone.FALLBACK, 2)
        state.routingEngineSource == RoutingEngineSource.STUB_FALLBACK ->
            Triple("Fallback (Line)", StatusTone.MISSING, 0)
        isOffline && installedRoutingPacks.isNotEmpty() ->
            Triple("Ready: Offline", StatusTone.FALLBACK, 2)
        isOffline && installedRoutingPacks.isEmpty() ->
            Triple("Offline (No pack)", StatusTone.MISSING, 0)
        !isOffline && installedRoutingPacks.isNotEmpty() ->
            Triple("Ready: Online", StatusTone.LIVE, 1)
        else ->
            Triple("Ready: Online only", StatusTone.LIVE, 1)
    }
    val routingStatus = ServiceLiveStatus(
        title = "Routing",
        badgeText = routingBadge,
        badgeTone = routingTone,
        steps = listOf(
            PrecedenceStep(rank = 1, label = "Online Valhalla", isActive = routingActiveRank == 1),
            PrecedenceStep(rank = 2, label = "Offline Valhalla ($offlinePackLabel)", isActive = routingActiveRank == 2),
        ),
    )

    // 2. Map Tiles
    val hasMapTilerKey = state.mapTilerApiKey.isNotBlank()
    val installedMapPacks = state.offlinePacks.filter { it.state is PackDownloadState.Installed }
    val offlineMapLabel = if (installedMapPacks.isEmpty()) {
        "Offline (No pack)"
    } else {
        "Offline (${installedMapPacks.size} ${if (installedMapPacks.size == 1) "pack" else "packs"})"
    }

    val mapOrderedProviders: List<Pair<MapProviderId, String>> = when {
        hasMapTilerKey && state.preferredProvider == MapProviderId.OPEN_FREE_MAP -> listOf(
            MapProviderId.OPEN_FREE_MAP to "OpenFreeMap",
            MapProviderId.MAPTILER to "MapTiler",
            MapProviderId.OFFLINE_PACK to offlineMapLabel,
        )
        hasMapTilerKey -> listOf(
            MapProviderId.MAPTILER to "MapTiler",
            MapProviderId.OPEN_FREE_MAP to "OpenFreeMap",
            MapProviderId.OFFLINE_PACK to offlineMapLabel,
        )
        else -> listOf(
            MapProviderId.OPEN_FREE_MAP to "OpenFreeMap",
            MapProviderId.OFFLINE_PACK to offlineMapLabel,
        )
    }

    val (mapBadge, mapTone, mapActiveProvider) = when {
        state.activeStyle.providerId == MapProviderId.OFFLINE_PACK ->
            Triple(state.activeStyle.displayName, StatusTone.FALLBACK, MapProviderId.OFFLINE_PACK)
        isOffline && installedMapPacks.isNotEmpty() ->
            Triple("Offline Cache", StatusTone.FALLBACK, MapProviderId.OFFLINE_PACK)
        isOffline && installedMapPacks.isEmpty() ->
            Triple("Offline (No pack)", StatusTone.MISSING, null)
        state.styleFallbackIndex > 0 ->
            Triple("Fallback: ${state.activeStyle.displayName}", StatusTone.FALLBACK, state.activeStyle.providerId)
        else ->
            Triple(state.activeStyle.displayName, StatusTone.LIVE, state.activeStyle.providerId)
    }

    val terrainNote = when {
        !state.terrainHillshadeEnabled -> "Terrain: OFF"
        state.activeStyle.providerId == MapProviderId.MAPTILER && hasMapTilerKey && !isOffline ->
            "Terrain: ON (MapTiler DEM)"
        else -> "Terrain: Standby (MapTiler only)"
    }
    val mapFootnote = if (!hasMapTilerKey) {
        "MapTiler: no key • $terrainNote"
    } else {
        terrainNote
    }

    val mapTilesStatus = ServiceLiveStatus(
        title = "Map Tiles",
        badgeText = mapBadge,
        badgeTone = mapTone,
        steps = mapOrderedProviders.mapIndexed { index, (providerId, label) ->
            PrecedenceStep(
                rank = index + 1,
                label = label,
                isActive = mapActiveProvider == providerId,
            )
        },
        footnote = mapFootnote,
    )

    // 3. Live Traffic
    val hasTomTomKey = state.tomTomApiKey.isNotBlank()
    val isTrafficUnavailable = state.liveTrafficSummary?.contains("unavailable", ignoreCase = true) == true
    val incidentCount = if (state.activeRoute != null) {
        state.activeTrafficIncidents.size
    } else {
        state.viewportTrafficIncidents.size
    }

    val (trafficBadge, trafficTone, trafficActiveRank) = when {
        !hasTomTomKey -> Triple("Missing (No key)", StatusTone.MISSING, 2)
        isOffline || isTrafficUnavailable -> Triple("Offline (Local only)", StatusTone.FALLBACK, 2)
        state.isRefreshingTraffic -> Triple("Refreshing…", StatusTone.INFO, 1)
        else -> {
            val suffix = when {
                incidentCount > 0 -> " ($incidentCount)"
                state.liveTrafficSummary != null -> " (Clear)"
                else -> ""
            }
            Triple("TomTom Live$suffix", StatusTone.LIVE, 1)
        }
    }
    val liveTrafficStatus = ServiceLiveStatus(
        title = "Live Traffic",
        badgeText = trafficBadge,
        badgeTone = trafficTone,
        steps = listOf(
            PrecedenceStep(
                rank = 1,
                label = if (hasTomTomKey) "TomTom Live" else "TomTom Live (no key)",
                isActive = trafficActiveRank == 1,
            ),
            PrecedenceStep(
                rank = 2,
                label = "Local Corridor Hazards (offline)",
                isActive = trafficActiveRank == 2,
            ),
        ),
    )

    return LiveSystemStatusModel(
        networkBadge = networkBadge,
        networkTone = networkTone,
        routing = routingStatus,
        mapTiles = mapTilesStatus,
        liveTraffic = liveTrafficStatus,
    )
}

@Composable
fun LiveSystemStatusCard(
    state: NavigationUiState,
    powerSnapshot: PowerDiagnosticsSnapshot,
    onOpenRouting: () -> Unit,
    onOpenMapDisplay: () -> Unit,
    onOpenApiKeys: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val model = remember(
        state.routingEngineSource,
        state.routingPacks,
        state.isRouting,
        state.activeStyle,
        state.styleFallbackIndex,
        state.preferredProvider,
        state.mapTilerApiKey,
        state.offlinePacks,
        state.terrainHillshadeEnabled,
        state.tomTomApiKey,
        state.liveTrafficSummary,
        state.isRefreshingTraffic,
        state.activeRoute,
        state.activeTrafficIncidents.size,
        state.viewportTrafficIncidents.size,
        powerSnapshot.networkStatus,
    ) {
        buildLiveSystemStatus(state, powerSnapshot)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Live Status & Precedence",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                StatusPill(
                    text = model.networkBadge,
                    tone = model.networkTone,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            ServiceStatusRow(
                status = model.routing,
                onClick = onOpenRouting,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            ServiceStatusRow(
                status = model.mapTiles,
                onClick = onOpenMapDisplay,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            ServiceStatusRow(
                status = model.liveTraffic,
                onClick = onOpenApiKeys,
            )
        }
    }
}

@Composable
private fun ServiceStatusRow(
    status: ServiceLiveStatus,
    onClick: () -> Unit,
) {
    val activeColor = status.badgeTone.color()
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = status.title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            StatusPill(
                text = status.badgeText,
                tone = status.badgeTone,
            )
        }

        val precedenceText = buildAnnotatedString {
            status.steps.forEachIndexed { idx, step ->
                if (idx > 0) {
                    withStyle(SpanStyle(color = mutedColor.copy(alpha = 0.7f))) {
                        append("  ›  ")
                    }
                }
                if (step.isActive) {
                    withStyle(SpanStyle(color = activeColor, fontWeight = FontWeight.Bold)) {
                        append("${step.rank}. ${step.label}")
                    }
                } else {
                    withStyle(SpanStyle(color = mutedColor, fontWeight = FontWeight.Normal)) {
                        append("${step.rank}. ${step.label}")
                    }
                }
            }
        }
        Text(
            text = precedenceText,
            style = MaterialTheme.typography.labelSmall,
            lineHeight = 14.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        if (!status.footnote.isNullOrBlank()) {
            Text(
                text = status.footnote,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = mutedColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StatusPill(
    text: String,
    tone: StatusTone,
) {
    val accent = tone.color()
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
