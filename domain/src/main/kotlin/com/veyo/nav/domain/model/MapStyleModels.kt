package com.veyo.nav.domain.model

enum class MapThemeMode {
    DAY,
    NIGHT,
    AUTO,
}

enum class MapProviderId {
    OFFLINE_PACK,
    MAPTILER,
    OPEN_FREE_MAP,
}

/**
 * Resolved map style specification consumed by a map renderer adapter.
 */
data class MapStyleSpec(
    val providerId: MapProviderId,
    val effectiveTheme: MapThemeMode,
    val styleUri: String,
    val displayName: String,
) {
    init {
        require(effectiveTheme == MapThemeMode.DAY || effectiveTheme == MapThemeMode.NIGHT) {
            "effectiveTheme must be DAY or NIGHT, was $effectiveTheme"
        }
        require(styleUri.isNotBlank()) { "styleUri must not be blank" }
        require(displayName.isNotBlank()) { "displayName must not be blank" }
    }
}
