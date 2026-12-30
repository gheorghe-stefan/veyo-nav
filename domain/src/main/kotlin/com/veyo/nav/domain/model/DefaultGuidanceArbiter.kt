package com.veyo.nav.domain.model

import com.veyo.nav.domain.port.IGuidanceArbiter
import kotlin.math.roundToInt

/**
 * Pure domain [IGuidanceArbiter] with speed-adaptive staged approach prompts
 * (motorway 2.5 km / 1 km / 300 m; rural 1.5 km / 500 m / 150 m; city 400 m / 180 m / 70 m),
 * cooldown throttling, deduplication, close-maneuver merging, and landmark enrichment.
 */
class DefaultGuidanceArbiter(
    private val spokenCooldownMs: Long = 4_000L,
    private val mergeWindowMeters: Double = 120.0,
    private val minSpeakLeadSeconds: Double = 1.5,
    var nearbyPoisProvider: () -> List<Poi> = { emptyList() },
    var defaultCountryCodeProvider: () -> String? = { null },
) : IGuidanceArbiter {

    private enum class PromptStage {
        HUD_ONLY,
        FAR_1000M,
        PREPARE_300M,
        ACTION_80M,
        ARRIVE,
    }

    private var lastRouteId: String? = null
    private val spokenStages = mutableSetOf<Pair<Int, PromptStage>>()
    private var lastSpokenEpochMs: Long? = null

    override fun evaluate(
        route: Route,
        position: FusedPosition,
        nowEpochMs: Long,
    ): TurnInstruction? {
        if (route.geometry.isEmpty() || route.steps.isEmpty()) return null
        if (lastRouteId != route.id) {
            reset()
            lastRouteId = route.id
        }

        val projection = RouteGeometry.projectOntoRoute(route, position.location)
        val alongMeters = projection.alongTrackMeters

        // Find the next upcoming maneuver strictly ahead of our current along-track position.
        // Do NOT stop on intermediate leg ARRIVE steps from multi-waypoint routes.
        val nextIndex = route.steps.indexOfFirst { step ->
            step.distanceFromStartMeters > alongMeters + 12.0
        }.takeIf { it >= 0 } ?: route.steps.lastIndex

        val step = route.steps[nextIndex]
        val isFinalStep = nextIndex == route.steps.lastIndex
        val distanceToManeuver = (step.distanceFromStartMeters - alongMeters).coerceAtLeast(0.0)
        // Use the approach road's speed limit (the road we are currently driving on), not the road we turn onto.
        val approachStep = route.steps.getOrNull(nextIndex - 1)
        val roadSpeedKmh = approachStep?.speedLimitKmh?.toDouble() ?: (position.speedMps * 3.6)
        val stage = classifyStage(step.maneuver, distanceToManeuver, roadSpeedKmh, isFinalStep)

        val nextStep = route.steps.getOrNull(nextIndex + 1)
        val mergedHint = if (
            nextStep != null &&
            step.maneuver != ManeuverType.ARRIVE &&
            (nextStep.distanceFromStartMeters - step.distanceFromStartMeters) <= mergeWindowMeters
        ) {
            "then ${shortPhrase(nextStep)}"
        } else {
            null
        }

        val landmarkCue = LandmarkInstructionEnricher.findCue(
            route = route,
            step = step,
            nearbyPois = nearbyPoisProvider(),
            speedKmh = position.speedMps * 3.6,
        )

        val text = formatInstruction(step, nextStep, distanceToManeuver, stage, mergedHint, landmarkCue)
        val displayText = formatDisplayText(step, stage, landmarkCue)
        val nextManeuverForShield = if (mergedHint != null) nextStep?.maneuver else null
        val priority = when (stage) {
            PromptStage.ARRIVE -> GuidancePriority.CRITICAL
            PromptStage.ACTION_80M -> GuidancePriority.HIGH
            PromptStage.PREPARE_300M -> GuidancePriority.NORMAL
            PromptStage.FAR_1000M -> GuidancePriority.LOW
            PromptStage.HUD_ONLY -> GuidancePriority.LOW
        }

        val shouldSpeak = shouldTriggerVoice(
            stepIndex = nextIndex,
            stage = stage,
            priority = priority,
            distanceToManeuverMeters = distanceToManeuver,
            speedMps = position.speedMps,
            nowEpochMs = nowEpochMs,
        )

        if (shouldSpeak) {
            spokenStages += (nextIndex to stage)
            lastSpokenEpochMs = nowEpochMs
        }

        val localCountry = LocalizedSpeechSegmenter.resolveCountryCodeAt(
            route = route,
            alongTrackMeters = step.distanceFromStartMeters,
            fallbackCountryCode = defaultCountryCodeProvider(),
        )

        return TurnInstruction(
            id = "${route.id}-step-$nextIndex-${stage.name.lowercase()}",
            distanceToManeuverMeters = distanceToManeuver,
            maneuver = step.maneuver,
            text = text,
            priority = priority,
            shouldSpeak = shouldSpeak,
            displayText = displayText,
            roadName = step.roadName,
            localCountryCode = localCountry,
            nextManeuver = nextManeuverForShield,
        )
    }

    override fun reset() {
        lastRouteId = null
        spokenStages.clear()
        lastSpokenEpochMs = null
    }

    private data class PromptThresholds(
        val farMeters: Double,
        val prepareMeters: Double,
        val actionMeters: Double,
    )

    private fun thresholdsForSpeed(speedKmh: Double): PromptThresholds = when {
        speedKmh >= 100.0 -> PromptThresholds(farMeters = 2_500.0, prepareMeters = 1_000.0, actionMeters = 300.0)
        speedKmh >= 70.0 -> PromptThresholds(farMeters = 1_500.0, prepareMeters = 500.0, actionMeters = 150.0)
        else -> PromptThresholds(farMeters = 400.0, prepareMeters = 180.0, actionMeters = 70.0)
    }

    private fun classifyStage(
        maneuver: ManeuverType,
        distanceMeters: Double,
        roadSpeedKmh: Double,
        isFinalStep: Boolean,
    ): PromptStage {
        if (isFinalStep && maneuver == ManeuverType.ARRIVE && distanceMeters <= 35.0) return PromptStage.ARRIVE
        val t = thresholdsForSpeed(roadSpeedKmh)
        return when {
            distanceMeters <= t.actionMeters -> PromptStage.ACTION_80M
            distanceMeters <= t.prepareMeters -> PromptStage.PREPARE_300M
            distanceMeters <= t.farMeters -> PromptStage.FAR_1000M
            else -> PromptStage.HUD_ONLY
        }
    }

    private fun shouldTriggerVoice(
        stepIndex: Int,
        stage: PromptStage,
        priority: GuidancePriority,
        distanceToManeuverMeters: Double,
        speedMps: Double,
        nowEpochMs: Long,
    ): Boolean {
        if (stage == PromptStage.HUD_ONLY) return false
        if ((stepIndex to stage) in spokenStages) return false
        // Skip impossible-to-finish prompts when moving fast (e.g. 5x/10x demo mode or highway fork)
        if (stage != PromptStage.ARRIVE && priority != GuidancePriority.CRITICAL && speedMps >= 3.0) {
            val timeToManeuverSec = distanceToManeuverMeters / speedMps
            if (timeToManeuverSec < minSpeakLeadSeconds) {
                return false
            }
        }
        val previous = lastSpokenEpochMs
        if (previous != null && priority != GuidancePriority.CRITICAL &&
            nowEpochMs - previous < spokenCooldownMs
        ) {
            return false
        }
        return true
    }

    private fun formatInstruction(
        step: RouteStep,
        nextStep: RouteStep?,
        distanceMeters: Double,
        stage: PromptStage,
        mergedSuffix: String?,
        landmarkCue: LandmarkCue?,
    ): String {
        if (stage == PromptStage.ARRIVE) return "You have arrived at your destination"
        // Final execution prompt (right before the turn): keep it ultra-short & instant
        // (e.g. "Turn left" or "Turn left, then turn right") so the driver never passes the turn mid-sentence!
        if (stage == PromptStage.ACTION_80M) {
            val action = shortActionPhrase(step).replaceFirstChar { it.uppercaseChar() }
            return if (mergedSuffix != null && nextStep != null) {
                "$action, then ${shortActionPhrase(nextStep)}"
            } else {
                action
            }
        }

        val rawCore = step.instructionHint?.takeIf { it.isNotBlank() } ?: shortPhrase(step)
        val core = rawCore.replace(Regex("[.,;\\s]+$"), "").trim()
        val enrichedCore = if (landmarkCue != null) {
            "$core, ${landmarkCue.voicePhrase}"
        } else {
            core
        }
        val base = when (stage) {
            PromptStage.PREPARE_300M -> "In ${formatSpokenDistance(distanceMeters, stepMeters = 50.0)}, $enrichedCore"
            PromptStage.FAR_1000M -> "In ${formatSpokenDistance(distanceMeters, stepMeters = 100.0)}, $enrichedCore"
            PromptStage.HUD_ONLY -> enrichedCore
            else -> enrichedCore
        }
        return if (mergedSuffix != null) "$base, $mergedSuffix" else base
    }

    private fun formatSpokenDistance(distanceMeters: Double, stepMeters: Double): String {
        if (distanceMeters >= 950.0) {
            val halfKm = (distanceMeters / 500.0).roundToInt() * 0.5
            return when {
                halfKm == 1.0 -> "1 kilometer"
                halfKm % 1.0 == 0.0 -> "${halfKm.toInt()} kilometers"
                else -> "${String.format(java.util.Locale.US, "%.1f", halfKm)} kilometers"
            }
        }
        val rounded = ((distanceMeters / stepMeters).roundToInt() * stepMeters.toInt()).coerceAtLeast(stepMeters.toInt())
        return "$rounded meters"
    }

    private fun formatDisplayText(
        step: RouteStep,
        stage: PromptStage,
        landmarkCue: LandmarkCue?,
    ): String {
        if (stage == PromptStage.ARRIVE) return "Arrive at destination"
        val core = step.instructionHint
            ?.takeIf { it.isNotBlank() }
            ?.replace(Regex("^In \\d+ (meters|m|km),\\s*", RegexOption.IGNORE_CASE), "")
            ?.replace(Regex("[.,;\\s]+$"), "")
            ?: shortPhrase(step)
        val capitalized = core.replaceFirstChar { it.uppercaseChar() }
        return if (landmarkCue != null) {
            "$capitalized • ${landmarkCue.displayPhrase}"
        } else {
            capitalized
        }
    }

    /** Ultra-short verb-only action for final execution prompts (no road name / distance bloat). */
    private fun shortActionPhrase(step: RouteStep): String = when (step.maneuver) {
        ManeuverType.DEPART -> "depart"
        ManeuverType.STRAIGHT -> "continue straight"
        ManeuverType.SLIGHT_LEFT -> "bear left"
        ManeuverType.LEFT -> "turn left"
        ManeuverType.SHARP_LEFT -> "sharp left"
        ManeuverType.SLIGHT_RIGHT -> "bear right"
        ManeuverType.RIGHT -> "turn right"
        ManeuverType.SHARP_RIGHT -> "sharp right"
        ManeuverType.UTURN -> "make a U-turn"
        ManeuverType.ROUNDABOUT_ENTER -> "enter the roundabout"
        ManeuverType.ROUNDABOUT_EXIT -> "exit the roundabout"
        ManeuverType.MERGE -> "merge"
        ManeuverType.KEEP_LEFT -> "keep left"
        ManeuverType.KEEP_RIGHT -> "keep right"
        ManeuverType.FERRY_BOARD -> "board the ferry"
        ManeuverType.FERRY_EXIT -> "exit the ferry"
        ManeuverType.ARRIVE -> "arrive at destination"
    }

    private fun shortPhrase(step: RouteStep): String {
        val road = step.roadName?.let { " onto $it" }.orEmpty()
        return when (step.maneuver) {
            ManeuverType.DEPART -> "depart$road"
            ManeuverType.STRAIGHT -> "continue straight$road"
            ManeuverType.SLIGHT_LEFT -> "bear left$road"
            ManeuverType.LEFT -> "turn left$road"
            ManeuverType.SHARP_LEFT -> "make a sharp left$road"
            ManeuverType.SLIGHT_RIGHT -> "bear right$road"
            ManeuverType.RIGHT -> "turn right$road"
            ManeuverType.SHARP_RIGHT -> "make a sharp right$road"
            ManeuverType.UTURN -> "make a U-turn$road"
            ManeuverType.ROUNDABOUT_ENTER -> "enter the roundabout$road"
            ManeuverType.ROUNDABOUT_EXIT -> "exit the roundabout$road"
            ManeuverType.MERGE -> "merge$road"
            ManeuverType.KEEP_LEFT -> "keep left$road"
            ManeuverType.KEEP_RIGHT -> "keep right$road"
            ManeuverType.FERRY_BOARD -> "board the ferry$road"
            ManeuverType.FERRY_EXIT -> "exit the ferry$road"
            ManeuverType.ARRIVE -> "arrive at destination"
        }
    }
}
