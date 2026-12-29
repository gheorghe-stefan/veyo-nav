package com.veyo.nav.domain.model

enum class GuidancePriority {
    LOW,
    NORMAL,
    HIGH,
    CRITICAL,
}

/**
 * Google-Maps-style 3-state voice instruction control:
 * - [FULL]: Speaker with 3 waves — speaks all staged turn prompts and alerts.
 * - [ALERTS_ONLY]: Speaker with `!` — speaks only HIGH / CRITICAL alerts (imminent turns, detours, arrival).
 * - [MUTED]: Crossed-out speaker — completely silent.
 */
enum class VoiceGuidanceMode {
    FULL,
    ALERTS_ONLY,
    MUTED;

    fun shouldSpeak(priority: GuidancePriority): Boolean = when (this) {
        FULL -> true
        ALERTS_ONLY -> priority == GuidancePriority.HIGH || priority == GuidancePriority.CRITICAL
        MUTED -> false
    }

    fun next(): VoiceGuidanceMode = when (this) {
        FULL -> ALERTS_ONLY
        ALERTS_ONLY -> MUTED
        MUTED -> FULL
    }
}

/**
 * Throttled turn instruction produced by an [com.veyo.nav.domain.port.IGuidanceArbiter].
 */
data class TurnInstruction(
    val id: String,
    val distanceToManeuverMeters: Double,
    val maneuver: ManeuverType,
    val text: String,
    val priority: GuidancePriority = GuidancePriority.NORMAL,
    val shouldSpeak: Boolean = true,
    val displayText: String = text,
    val roadName: String? = null,
    val localCountryCode: String? = null,
    val nextManeuver: ManeuverType? = null,
) {
    init {
        require(id.isNotBlank()) { "TurnInstruction id must not be blank" }
        require(distanceToManeuverMeters.isFinite() && distanceToManeuverMeters >= 0.0) {
            "distanceToManeuverMeters must be >= 0, was $distanceToManeuverMeters"
        }
        require(text.isNotBlank()) { "TurnInstruction text must not be blank" }
    }
}
