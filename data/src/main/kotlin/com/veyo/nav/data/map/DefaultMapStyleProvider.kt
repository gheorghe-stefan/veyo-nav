package com.veyo.nav.data.map

import com.veyo.nav.domain.model.MapProviderId
import com.veyo.nav.domain.model.MapStyleSpec
import com.veyo.nav.domain.model.MapThemeMode
import com.veyo.nav.domain.port.IMapStyleProvider

/**
 * Generic map style resolver with layered fallbacks:
 * Offline Pack (when available) -> MapTiler (when API key present) -> OpenFreeMap (free fallback).
 */
class DefaultMapStyleProvider : IMapStyleProvider {

    override fun fallbackChain(
        theme: MapThemeMode,
        isNightNow: Boolean,
        preferredProvider: MapProviderId?,
        mapTilerApiKey: String?,
        offlineStyleUri: String?,
    ): List<MapStyleSpec> {
        val effectiveTheme = when (theme) {
            MapThemeMode.DAY -> MapThemeMode.DAY
            MapThemeMode.NIGHT -> MapThemeMode.NIGHT
            MapThemeMode.AUTO -> if (isNightNow) MapThemeMode.NIGHT else MapThemeMode.DAY
        }

        val candidates = mutableListOf<MapStyleSpec>()

        val offlineSpec = offlineStyleUri?.takeIf { it.isNotBlank() }?.let { uri ->
            MapStyleSpec(
                providerId = MapProviderId.OFFLINE_PACK,
                effectiveTheme = effectiveTheme,
                styleUri = uri,
                displayName = "Offline Pack (${effectiveTheme.label()})",
            )
        }

        val mapTilerSpec = mapTilerApiKey?.trim()?.takeIf { it.isNotEmpty() }?.let { key ->
            val stylePath = if (effectiveTheme == MapThemeMode.NIGHT) "streets-v2-dark" else "streets-v2"
            MapStyleSpec(
                providerId = MapProviderId.MAPTILER,
                effectiveTheme = effectiveTheme,
                styleUri = "https://api.maptiler.com/maps/$stylePath/style.json?key=$key",
                displayName = "MapTiler (${effectiveTheme.label()})",
            )
        }

        val openFreeMapSpec = MapStyleSpec(
            providerId = MapProviderId.OPEN_FREE_MAP,
            effectiveTheme = effectiveTheme,
            styleUri = if (effectiveTheme == MapThemeMode.NIGHT) {
                OPEN_FREE_MAP_NIGHT_STYLE
            } else {
                OPEN_FREE_MAP_DAY_STYLE
            },
            displayName = "OpenFreeMap (${effectiveTheme.label()})",
        )

        val defaultOrder = listOfNotNull(offlineSpec, mapTilerSpec, openFreeMapSpec)
        if (preferredProvider != null) {
            val preferred = defaultOrder.firstOrNull { it.providerId == preferredProvider }
            if (preferred != null) {
                candidates += preferred
            }
        }
        defaultOrder.forEach { spec ->
            if (candidates.none { it.providerId == spec.providerId }) {
                candidates += spec
            }
        }
        return candidates
    }

    private fun MapThemeMode.label(): String =
        if (this == MapThemeMode.NIGHT) "Night" else "Day"

    companion object {
        const val OPEN_FREE_MAP_DAY_STYLE = "https://tiles.openfreemap.org/styles/liberty"
        const val OPEN_FREE_MAP_NIGHT_STYLE = "https://tiles.openfreemap.org/styles/fiord"
    }
}
