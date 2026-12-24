package com.veyo.nav.domain.port

import com.veyo.nav.domain.model.MapProviderId
import com.veyo.nav.domain.model.MapStyleSpec
import com.veyo.nav.domain.model.MapThemeMode

/**
 * Generic map provider port abstracting online/offline vector tile styles and fallback ordering.
 */
interface IMapStyleProvider {
    /**
     * Returns an ordered fallback chain of candidate styles (highest priority first)
     * for the requested [theme], optional [preferredProvider], optional [mapTilerApiKey],
     * and optional [offlineStyleUri].
     */
    fun fallbackChain(
        theme: MapThemeMode,
        isNightNow: Boolean,
        preferredProvider: MapProviderId? = null,
        mapTilerApiKey: String? = null,
        offlineStyleUri: String? = null,
    ): List<MapStyleSpec>

    fun primaryStyle(
        theme: MapThemeMode,
        isNightNow: Boolean,
        preferredProvider: MapProviderId? = null,
        mapTilerApiKey: String? = null,
        offlineStyleUri: String? = null,
    ): MapStyleSpec = fallbackChain(
        theme = theme,
        isNightNow = isNightNow,
        preferredProvider = preferredProvider,
        mapTilerApiKey = mapTilerApiKey,
        offlineStyleUri = offlineStyleUri,
    ).first()
}
