package com.veyo.nav.data.positioning

import com.veyo.nav.domain.model.FusedPosition
import com.veyo.nav.domain.model.PositionSource
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RoutePlaybackState
import com.veyo.nav.domain.model.RoutePlaybackStepper
import com.veyo.nav.domain.port.IPositioningEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Tunable Fake GPS / Demo Drive implementation of [IPositioningEngine].
 * Advances smoothly along any planned [Route] at each segment's speed limit times [speedMultiplier].
 */
class SimulatedPositioningEngine(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val stepper: RoutePlaybackStepper = RoutePlaybackStepper(),
    private val tickIntervalMs: Long = 200L,
) : IPositioningEngine {

    private val _positions = MutableSharedFlow<FusedPosition>(replay = 1)
    override val positions: Flow<FusedPosition> = _positions.asSharedFlow()

    private val _playbackState = MutableStateFlow<RoutePlaybackState?>(null)
    val playbackState: StateFlow<RoutePlaybackState?> = _playbackState.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private var speedMultiplier: Double = 1.0
    private var tickerJob: Job? = null

    fun loadRoute(route: Route, startDistanceMeters: Double = 0.0) {
        val initial = stepper.initialState(route, startDistanceMeters)
        _playbackState.value = initial
        emitFrom(initial)
    }

    fun setSpeedMultiplier(multiplier: Double) {
        require(multiplier.isFinite() && multiplier > 0.0) {
            "multiplier must be > 0, was $multiplier"
        }
        speedMultiplier = multiplier
    }

    fun seekTo(distanceMeters: Double) {
        val current = _playbackState.value ?: return
        val updated = stepper.initialState(current.route, distanceMeters)
        _playbackState.value = updated
        emitFrom(updated)
    }

    override fun start() {
        val current = _playbackState.value ?: return
        if (current.isFinished) {
            loadRoute(current.route, 0.0)
        }
        if (tickerJob?.isActive == true) return
        _isPlaying.value = true
        tickerJob = scope.launch {
            while (isActive) {
                delay(tickIntervalMs)
                val state = _playbackState.value ?: break
                val next = stepper.advance(
                    state = state,
                    deltaSeconds = tickIntervalMs / 1000.0,
                    speedMultiplier = speedMultiplier,
                )
                _playbackState.value = next
                emitFrom(next)
                if (next.isFinished) {
                    _isPlaying.value = false
                    break
                }
            }
        }
    }

    override fun stop() {
        tickerJob?.cancel()
        tickerJob = null
        _isPlaying.value = false
    }

    fun clear() {
        stop()
        _playbackState.value = null
    }

    private fun emitFrom(state: RoutePlaybackState) {
        _positions.tryEmit(
            FusedPosition(
                location = state.location,
                speedMps = state.speedKmh / 3.6,
                bearingDegrees = state.bearingDegrees,
                accuracyMeters = 3.0,
                confidence = 1.0,
                source = PositionSource.GNSS,
                timestampEpochMs = System.currentTimeMillis(),
            ),
        )
    }
}
