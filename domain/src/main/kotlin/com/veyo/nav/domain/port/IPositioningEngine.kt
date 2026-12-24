package com.veyo.nav.domain.port

import com.veyo.nav.domain.model.FusedPosition
import kotlinx.coroutines.flow.Flow

/**
 * Port emitting fused vehicle positions along with source state (`GNSS`, `DEAD_RECKONING`, `LOST`)
 * and confidence score.
 */
interface IPositioningEngine {
    val positions: Flow<FusedPosition>

    fun start()

    fun stop()
}
