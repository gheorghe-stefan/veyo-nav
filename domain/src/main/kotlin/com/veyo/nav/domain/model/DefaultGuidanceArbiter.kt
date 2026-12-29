package com.veyo.nav.domain.model

import com.veyo.nav.domain.port.IGuidanceArbiter
import kotlin.math.roundToInt

/**
 * Pure domain [IGuidanceArbiter] with staged approach prompts (1 km / 300 m / 80 m / arrival),
 * cooldown throttling, deduplication, and close-maneuver merging.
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

        // Find the next upcoming maneuver ahead of our current along-track position.
        val nextIndex = route.steps.indexOfFirst { step ->
            step.distanceFromStartMeters > alongMeters + 12.0 ||
                step.maneuver == ManeuverType.ARRIVE
        }.takeIf { it >= 0 } ?: route.steps.lastIndex

        val step = route.steps[nextIndex]
        val distanceToManeuver = (step.distanceFromStartMeters - alongMeters).coerceAtLeast(0.0)
        val stage = classifyStage(step.maneuver, distanceToManeuver)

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

        val text = formatInstruction(step, distanceToManeuver, stage, mergedHint, landmarkCue)
        val displayText = formatDisplayText(step, stage, mergedHint, landmarkCue)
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
        )
    }

    override fun reset() {
        lastRouteId = null
        spokenStages.clear()
        lastSpokenEpochMs = null
    }

    private fun classifyStage(maneuver: ManeuverType, distanceMeters: Double): PromptStage =
        when {
            maneuver == ManeuverType.ARRIVE && distanceMeters <= 35.0 -> PromptStage.ARRIVE
            distanceMeters <= 80.0 -> PromptStage.ACTION_80M
            distanceMeters <= 300.0 -> PromptStage.PREPARE_300M
            distanceMeters <= 1_000.0 -> PromptStage.FAR_1000M
            else -> PromptStage.HUD_ONLY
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
        distanceMeters: Double,
        stage: PromptStage,
        mergedSuffix: String?,
        landmarkCue: LandmarkCue?,
    ): String {
        val core = step.instructionHint?.takeIf { it.isNotBlank() } ?: shortPhrase(step)
        val enrichedCore = if (landmarkCue != null && stage != PromptStage.ARRIVE) {
            "$core, ${landmarkCue.voicePhrase}"
        } else {
            core
        }
        val base = when (stage) {
            PromptStage.ARRIVE -> "You have arrived at your destination"
            PromptStage.ACTION_80M -> {
                val rounded = ((distanceMeters / 10.0).roundToInt() * 10).coerceAtLeast(10)
                "In $rounded meters, $enrichedCore"
            }
            PromptStage.PREPARE_300M -> {
                val rounded = ((distanceMeters / 50.0).roundToInt() * 50).coerceAtLeast(50)
                "In $rounded meters, $enrichedCore"
            }
            PromptStage.FAR_1000M -> {
                val rounded = ((distanceMeters / 100.0).roundToInt() * 100).coerceAtLeast(100)
                "In $rounded meters, $enrichedCore"
            }
            PromptStage.HUD_ONLY -> enrichedCore
        }
        return if (mergedSuffix != null && stage != PromptStage.ARRIVE) {
            "$base, $mergedSuffix"
        } else {
            base
        }
    }

    private fun formatDisplayText(
        step: RouteStep,
        stage: PromptStage,
        mergedSuffix: String?,
        landmarkCue: LandmarkCue?,
    ): String {
        if (stage == PromptStage.ARRIVE) return "Arrive at destination"
        val core = step.instructionHint
            ?.takeIf { it.isNotBlank() }
            ?.replace(Regex("^In \\d+ (meters|m|km),\\s*", RegexOption.IGNORE_CASE), "")
            ?.replace(Regex("\\.\\s*$"), "")
            ?: shortPhrase(step)
        val capitalized = core.replaceFirstChar { it.uppercaseChar() }
        val withLandmark = if (landmarkCue != null) {
            "$capitalized • ${landmarkCue.displayPhrase}"
        } else {
            capitalized
        }
        return if (mergedSuffix != null) "$withLandmark, $mergedSuffix" else withLandmark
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
