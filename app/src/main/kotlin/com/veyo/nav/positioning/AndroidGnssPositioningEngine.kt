package com.veyo.nav.positioning

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import com.veyo.nav.domain.model.FusedPosition
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.PositionSource
import com.veyo.nav.domain.port.IPositioningEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Low-power live Android GNSS [IPositioningEngine] using 1 Hz / 2 m updates for real road drives.
 * Degrades cleanly if location permission or GPS provider is unavailable.
 */
class AndroidGnssPositioningEngine(
    context: Context,
    private val minTimeMs: Long = 1_000L,
    private val minDistanceMeters: Float = 2f,
) : IPositioningEngine {

    private val locationManager = context.applicationContext
        .getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private val _positions = MutableSharedFlow<FusedPosition>(replay = 1)
    override val positions: Flow<FusedPosition> = _positions.asSharedFlow()

    private var isStarted = false

    private val listener = LocationListener { location ->
        emitLocation(location)
    }

    @SuppressLint("MissingPermission")
    override fun start() {
        if (isStarted) return
        val lm = locationManager ?: return
        runCatching {
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            val lastBest = providers
                .mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
                .maxByOrNull { it.time }
            if (lastBest != null) {
                emitLocation(lastBest)
            }
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    minTimeMs,
                    minDistanceMeters,
                    listener,
                    Looper.getMainLooper(),
                )
                isStarted = true
            } else if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    2_000L,
                    5f,
                    listener,
                    Looper.getMainLooper(),
                )
                isStarted = true
            }
        }
    }

    override fun stop() {
        if (!isStarted) return
        runCatching { locationManager?.removeUpdates(listener) }
        isStarted = false
    }

    private fun emitLocation(loc: Location) {
        val acc = loc.accuracy.toDouble().coerceAtLeast(1.0)
        val confidence = (1.0 - (acc / 100.0)).coerceIn(0.3, 1.0)
        _positions.tryEmit(
            FusedPosition(
                location = GeoPoint(loc.latitude, loc.longitude, if (loc.hasAltitude()) loc.altitude else null),
                speedMps = if (loc.hasSpeed()) loc.speed.toDouble().coerceAtLeast(0.0) else 0.0,
                bearingDegrees = if (loc.hasBearing()) loc.bearing.toDouble() else 0.0,
                accuracyMeters = acc,
                confidence = confidence,
                source = PositionSource.GNSS,
                timestampEpochMs = System.currentTimeMillis(),
            ),
        )
    }
}
