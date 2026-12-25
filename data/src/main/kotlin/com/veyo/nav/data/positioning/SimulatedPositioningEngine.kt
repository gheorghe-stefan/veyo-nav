package com.veyo.nav.data.positioning

import com.veyo.nav.domain.model.DeadReckoningKinematics
import com.veyo.nav.domain.model.DefaultDeadReckoningKinematics
import com.veyo.nav.domain.model.FusedPosition
import com.veyo.nav.domain.model.PositionSource
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.RoutePlaybackState
import com.veyo.nav.domain.model.RoutePlaybackStepper
import com.veyo.nav.domain.model.TunnelDeadReckoningEngine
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
import kotlin.math.cos
import kotlin.math.sin

/**
 * Tunable Fake GPS / Demo Drive implementation of [IPositioningEngine].
 * Supports synthetic **Tunnel GPS Dropout** (map-matched dead reckoning) and **Off-Route Drift**
 * fault injection so guidance, dead reckoning, and automatic rerouting can be verified from home.
 */
class SimulatedPositioningEngine(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val stepper: RoutePlaybackStepper = RoutePlaybackStepper(),
    kinematics: DeadReckoningKinematics = DefaultDeadReckoningKinematics,
    private val tickIntervalMs: Long = 33L,
) : IPositioningEngine {

    private val deadReckoningEngine = TunnelDeadReckoningEngine(kinematics = kinematics)

    private val _positions = MutableSharedFlow<FusedPosition>(replay = 1)
    override val positions: Flow<FusedPosition> = _positions.asSharedFlow()

    private val _playbackState = MutableStateFlow<RoutePlaybackState?>(null)
    val playbackState: StateFlow<RoutePlaybackState?> = _playbackState.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private var speedMultiplier: Double = 1.0
    private var tunnelDropoutActive: Boolean = false
    private var offRouteDriftActive: Boolean = false
    private var smoothedBearingDegrees: Double? = null
    private var tickerJob: Job? = null

    fun loadRoute(route: Route, startDistanceMeters: Double = 0.0) {
        deadReckoningEngine.reset()
        tunnelDropoutActive = false
        offRouteDriftActive = false
        smoothedBearingDegrees = null
        val initial = stepper.initialState(route, startDistanceMeters)
        _playbackState.value = initial
        emitGnss(initial)
    }

    fun setSpeedMultiplier(multiplier: Double) {
        require(multiplier.isFinite() && multiplier > 0.0) {
            "multiplier must be > 0, was $multiplier"
        }
        speedMultiplier = multiplier
    }

    fun setTunnelDropoutActive(active: Boolean) {
        tunnelDropoutActive = active
    }

    fun setOffRouteDriftActive(active: Boolean) {
        offRouteDriftActive = active
    }

    fun seekTo(distanceMeters: Double) {
        val current = _playbackState.value ?: return
        smoothedBearingDegrees = null
        val updated = stepper.initialState(current.route, distanceMeters)
        _playbackState.value = updated
        emitGnss(updated)
    }

    private fun smoothBearing(targetDeg: Double, alpha: Double = 0.24): Double {
        val prev = smoothedBearingDegrees
        if (prev == null) {
            val norm = ((targetDeg % 360.0) + 360.0) % 360.0
            smoothedBearingDegrees = norm
            return norm
        }
        val delta = ((targetDeg - prev + 540.0) % 360.0) - 180.0
        val next = ((prev + delta * alpha) % 360.0 + 360.0) % 360.0
        smoothedBearingDegrees = next
        return next
    }

    override fun start() {
        val current = _playbackState.value ?: return
        if (current.isFinished) {
            loadRoute(current.route, 0.0)
        }
        if (tickerJob?.isActive == true) return
        _isPlaying.value = true
        tickerJob = scope.launch {
            var lastTickNanos = System.nanoTime()
            while (isActive) {
                delay(tickIntervalMs)
                val nowNanos = System.nanoTime()
                val deltaSec = ((nowNanos - lastTickNanos) / 1_000_000_000.0).coerceIn(0.005, 0.25)
                lastTickNanos = nowNanos
                val state = _playbackState.value ?: break

                if (tunnelDropoutActive) {
                    val drPos = deadReckoningEngine.onTunnelTick(
                        route = state.route,
                        deltaSeconds = deltaSec * speedMultiplier,
                        imuAccelMps2 = 0.0,
                        nowEpochMs = System.currentTimeMillis(),
                    )
                    if (drPos != null) {
                        val proj = RouteGeometry.projectOntoRoute(state.route, drPos.location)
                        val total = RouteGeometry.polylineLengthMeters(state.route.geometry)
                        val finished = proj.alongTrackMeters >= total
                        val step = RouteGeometry.activeStepAt(state.route, proj.alongTrackMeters)
                        val smoothDrBearing = smoothBearing(drPos.bearingDegrees)
                        _playbackState.value = state.copy(
                            distanceMeters = proj.alongTrackMeters,
                            speedKmh = if (finished) 0.0 else drPos.speedMps * 3.6,
                            speedLimitKmh = state.route.speedLimitAt(proj.alongTrackMeters) ?: step?.speedLimitKmh,
                            location = drPos.location,
                            bearingDegrees = smoothDrBearing,
                            isFinished = finished,
                        )
                        _positions.tryEmit(drPos.copy(bearingDegrees = smoothDrBearing))
                        if (finished) {
                            _isPlaying.value = false
                            break
                        }
                    }
                } else {
                    val next = stepper.advance(
                        state = state,
                        deltaSeconds = deltaSec,
                        speedMultiplier = speedMultiplier,
                    )
                    val smoothedNext = next.copy(bearingDegrees = smoothBearing(next.bearingDegrees))
                    _playbackState.value = smoothedNext
                    emitGnss(smoothedNext)
                    if (smoothedNext.isFinished) {
                        _isPlaying.value = false
                        break
                    }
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
        deadReckoningEngine.reset()
        tunnelDropoutActive = false
        offRouteDriftActive = false
        smoothedBearingDegrees = null
        _playbackState.value = null
    }

    private fun emitGnss(state: RoutePlaybackState) {
        val loc = if (offRouteDriftActive) {
            // Shift ~90 meters perpendicular right of current heading to simulate off-route drift
            val perpRad = Math.toRadians((state.bearingDegrees + 90.0) % 360.0)
            RouteGeometry.offsetPointMeters(
                origin = state.location,
                northMeters = 90.0 * cos(perpRad),
                eastMeters = 90.0 * sin(perpRad),
            )
        } else {
            state.location
        }
        val pos = FusedPosition(
            location = loc,
            speedMps = state.speedKmh / 3.6,
            bearingDegrees = state.bearingDegrees,
            accuracyMeters = 3.5,
            confidence = 1.0,
            source = PositionSource.GNSS,
            timestampEpochMs = System.currentTimeMillis(),
        )
        if (!offRouteDriftActive) {
            deadReckoningEngine.onGnssFix(state.route, pos)
        }
        _positions.tryEmit(pos)
    }
}
