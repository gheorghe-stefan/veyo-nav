package com.veyo.nav.data.guidance

import com.veyo.nav.domain.model.FusedPosition
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.TurnInstruction
import com.veyo.nav.domain.port.IGuidanceArbiter

/**
 * Minimal stub [IGuidanceArbiter] enforcing a basic cooldown window between emitted instructions.
 */
class StubGuidanceArbiter(
    private val cooldownMs: Long = 5_000L,
) : IGuidanceArbiter {

    private var lastEmissionEpochMs: Long? = null

    override fun evaluate(
        route: Route,
        position: FusedPosition,
        nowEpochMs: Long,
    ): TurnInstruction? {
        val nextStep = route.steps.firstOrNull() ?: return null
        val previous = lastEmissionEpochMs
        if (previous != null && nowEpochMs - previous < cooldownMs) {
            return null
        }

        lastEmissionEpochMs = nowEpochMs
        return TurnInstruction(
            id = "${route.id}-step-0",
            distanceToManeuverMeters = nextStep.lengthMeters,
            maneuver = nextStep.maneuver,
            text = nextStep.instructionHint ?: "Continue on route",
        )
    }

    override fun reset() {
        lastEmissionEpochMs = null
    }
}
