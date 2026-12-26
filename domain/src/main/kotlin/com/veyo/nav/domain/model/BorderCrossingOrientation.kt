package com.veyo.nav.domain.model

enum class BorderCrossingLayout {
    TOP_BOTTOM,
    LEFT_RIGHT,
}

/**
 * Flag placement order for a country border crossing badge:
 * - [BorderCrossingLayout.TOP_BOTTOM]: [firstCountryCode] on TOP, [secondCountryCode] on BOTTOM.
 * - [BorderCrossingLayout.LEFT_RIGHT]: [firstCountryCode] on LEFT, [secondCountryCode] on RIGHT.
 */
data class BorderFlagPlacement(
    val layout: BorderCrossingLayout,
    val firstCountryCode: String,
    val secondCountryCode: String,
)

/**
 * Computes screen-relative flag placement for country border crossing badges so drivers
 * immediately see which country they are leaving and entering along the actual crossing direction.
 */
object BorderCrossingOrientation {
    fun forRouteBar(
        fromCountryCode: String,
        toCountryCode: String,
    ): BorderFlagPlacement = BorderFlagPlacement(
        layout = BorderCrossingLayout.TOP_BOTTOM,
        firstCountryCode = toCountryCode.uppercase(),
        secondCountryCode = fromCountryCode.uppercase(),
    )

    fun forMap(
        fromCountryCode: String,
        toCountryCode: String,
        crossingBearingDegrees: Double,
        cameraBearingDegrees: Double,
    ): BorderFlagPlacement {
        val from = fromCountryCode.uppercase()
        val to = toCountryCode.uppercase()
        val rel = (((crossingBearingDegrees - cameraBearingDegrees) % 360.0) + 360.0) % 360.0
        return when {
            rel < 45.0 || rel >= 315.0 -> BorderFlagPlacement(BorderCrossingLayout.TOP_BOTTOM, to, from)
            rel < 135.0 -> BorderFlagPlacement(BorderCrossingLayout.LEFT_RIGHT, from, to)
            rel < 225.0 -> BorderFlagPlacement(BorderCrossingLayout.TOP_BOTTOM, from, to)
            else -> BorderFlagPlacement(BorderCrossingLayout.LEFT_RIGHT, to, from)
        }
    }
}
