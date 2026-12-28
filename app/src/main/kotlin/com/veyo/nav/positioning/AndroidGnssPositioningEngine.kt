package com.veyo.nav.positioning

import android.annotation.SuppressLint
import android.content.Context
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import android.util.Log
import com.veyo.nav.domain.model.FusedPosition
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.GnssFixAcceptancePolicy
import com.veyo.nav.domain.model.PositionSource
import com.veyo.nav.domain.port.IPositioningEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Hardware-fused Android GNSS [IPositioningEngine].
 * On Android 12+ (API 31+), prefers [LocationManager.FUSED_PROVIDER] (GNSS + IMU fusion,
 * zero Play Services dependency) alongside `minDistanceMeters = 0f` for instant re-lock
 * at tunnel exits. Monitors [GnssStatus] satellite fix count for tunnel-entry awareness.
 */
class AndroidGnssPositioningEngine(
    context: Context,
    private val minTimeMs: Long = 1_000L,
    private val minDistanceMeters: Float = 0f,
) : IPositioningEngine {

    private val locationManager = context.applicationContext
        .getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    val imuTracker = AndroidImuMotionTracker(context)

    private val _positions = MutableSharedFlow<FusedPosition>(replay = 1)
    override val positions: Flow<FusedPosition> = _positions.asSharedFlow()

    private var isStarted = false
    @Volatile
    private var lastUsedSatellites: Int = -1
    @Volatile
    private var lastRealGpsFixMs: Long = 0L
    val currentUsedSatellites: Int
        get() = lastUsedSatellites

    private val listener = LocationListener { location ->
        emitLocation(location)
    }

    private val gnssStatusCallback = object : GnssStatus.Callback() {
        override fun onSatelliteStatusChanged(status: GnssStatus) {
            var usedInFix = 0
            val count = status.satelliteCount
            for (i in 0 until count) {
                if (status.usedInFix(i)) usedInFix++
            }
            if ((usedInFix == 0 && lastUsedSatellites != 0) ||
                (usedInFix > 0 && lastUsedSatellites == 0)
            ) {
                Log.d("VeyoGnss", "GNSS satellites usedInFix: $lastUsedSatellites -> $usedInFix (total=$count)")
            }
            lastUsedSatellites = usedInFix
        }
    }

    @SuppressLint("MissingPermission")
    override fun start() {
        if (isStarted) return
        val lm = locationManager ?: return
        runCatching {
            val providers = buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    add(LocationManager.FUSED_PROVIDER)
                }
                add(LocationManager.GPS_PROVIDER)
                add(LocationManager.NETWORK_PROVIDER)
            }
            val lastBest = providers
                .mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
                .maxByOrNull { it.time }
            if (lastBest != null) {
                emitLocation(lastBest)
            }

            var registered = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                runCatching { lm.allProviders.contains(LocationManager.FUSED_PROVIDER) }.getOrDefault(false)
            ) {
                runCatching {
                    lm.requestLocationUpdates(
                        LocationManager.FUSED_PROVIDER,
                        minTimeMs,
                        minDistanceMeters,
                        listener,
                        Looper.getMainLooper(),
                    )
                    registered = true
                }
            }
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                runCatching {
                    lm.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        minTimeMs,
                        minDistanceMeters,
                        listener,
                        Looper.getMainLooper(),
                    )
                    registered = true
                }
            } else if (!registered && lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    2_000L,
                    5f,
                    listener,
                    Looper.getMainLooper(),
                )
                registered = true
            }
            runCatching {
                lm.registerGnssStatusCallback(gnssStatusCallback, android.os.Handler(Looper.getMainLooper()))
            }
            imuTracker.start()
            isStarted = registered
        }
    }

    override fun stop() {
        if (!isStarted) return
        runCatching { locationManager?.removeUpdates(listener) }
        runCatching { locationManager?.unregisterGnssStatusCallback(gnssStatusCallback) }
        imuTracker.stop()
        lastRealGpsFixMs = 0L
        isStarted = false
    }

    private fun emitLocation(loc: Location) {
        val now = System.currentTimeMillis()
        val isGps = loc.provider == LocationManager.GPS_PROVIDER
        if (!GnssFixAcceptancePolicy.shouldAcceptAsGnss(
                isGpsProvider = isGps,
                usedSatellites = lastUsedSatellites,
                lastRealGpsFixMs = lastRealGpsFixMs,
                nowMs = now,
            )
        ) {
            return
        }
        if (isGps) {
            lastRealGpsFixMs = now
        }
        val fixTimeMs = if (loc.time in (now - 1_500L)..now) loc.time else now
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
                timestampEpochMs = fixTimeMs,
            ),
        )
    }
}
