package com.veyo.nav.domain.model

enum class GuidancePriority {
    LOW,
    NORMAL,
    HIGH,
    CRITICAL,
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
) {
    init {
        require(id.isNotBlank()) { "TurnInstruction id must not be blank" }
        require(distanceToManeuverMeters.isFinite() && distanceToManeuverMeters >= 0.0) {
            "distanceToManeuverMeters must be >= 0, was $distanceToManeuverMeters"
        }
        require(text.isNotBlank()) { "TurnInstruction text must not be blank" }
    }
}
