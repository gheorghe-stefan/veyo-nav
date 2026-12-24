package com.veyo.nav.nativecore

import kotlin.math.exp

/**
 * JNI bridge to the C++17 `veyo_native_core` library (health check + tunnel dead-reckoning kinematics).
 * Always falls back safely to pure Kotlin if the native shared library is unavailable.
 */
object NativeCoreBridge {

    private val libraryLoaded: Boolean = try {
        System.loadLibrary("veyo_native_core")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }

    fun healthCheck(): String =
        if (libraryLoaded) nativeHealthCheck() else "veyo-native-core unavailable (library not loaded)"

    /**
     * Advances map-matched dead-reckoning kinematics in C++17.
     * Returns `[nextDistanceMeters, nextSpeedMps, confidence]`.
     */
    fun advanceDeadReckoning(
        currentDistanceMeters: Double,
        speedMps: Double,
        accelMps2: Double,
        deltaSeconds: Double,
        elapsedOutageSeconds: Double,
        totalRouteLengthMeters: Double,
    ): DoubleArray {
        if (libraryLoaded) {
            val nativeResult = runCatching {
                nativeAdvanceDeadReckoning(
                    currentDistanceMeters,
                    speedMps,
                    accelMps2,
                    deltaSeconds,
                    elapsedOutageSeconds,
                    totalRouteLengthMeters,
                )
            }.getOrNull()
            if (nativeResult != null && nativeResult.size == 3) {
                return nativeResult
            }
        }
        val dt = deltaSeconds.coerceAtLeast(0.0)
        val nextSpeed = (speedMps + accelMps2 * dt).coerceIn(0.0, 55.0)
        val avgSpeed = (speedMps + nextSpeed) * 0.5
        val nextDist = (currentDistanceMeters + avgSpeed * dt)
            .coerceIn(0.0, totalRouteLengthMeters.coerceAtLeast(0.0))
        val confidence = exp(-elapsedOutageSeconds.coerceAtLeast(0.0) / 45.0).coerceIn(0.0, 1.0)
        return doubleArrayOf(nextDist, nextSpeed, confidence)
    }

    private external fun nativeHealthCheck(): String

    private external fun nativeAdvanceDeadReckoning(
        currentDistanceMeters: Double,
        speedMps: Double,
        accelMps2: Double,
        deltaSeconds: Double,
        elapsedOutageSeconds: Double,
        totalRouteLengthMeters: Double,
    ): DoubleArray
}
