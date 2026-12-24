package com.veyo.nav.domain.port

import com.veyo.nav.domain.model.FusedPosition
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.TurnInstruction

/**
 * Port turning active route geometry and fused vehicle position into throttled turn instructions.
 */
interface IGuidanceArbiter {
    fun evaluate(
        route: Route,
        position: FusedPosition,
        nowEpochMs: Long,
    ): TurnInstruction?

    fun reset()
}
