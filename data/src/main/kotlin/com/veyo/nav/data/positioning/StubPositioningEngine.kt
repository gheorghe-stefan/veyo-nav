package com.veyo.nav.data.positioning

import com.veyo.nav.domain.model.FusedPosition
import com.veyo.nav.domain.port.IPositioningEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * In-memory stub [IPositioningEngine] allowing deterministic position injection in tests and demos.
 */
class StubPositioningEngine : IPositioningEngine {

    private val _positions = MutableSharedFlow<FusedPosition>(replay = 1)
    override val positions: Flow<FusedPosition> = _positions.asSharedFlow()

    var isRunning: Boolean = false
        private set

    override fun start() {
        isRunning = true
    }

    override fun stop() {
        isRunning = false
    }

    fun emit(position: FusedPosition) {
        if (isRunning) {
            _positions.tryEmit(position)
        }
    }
}
