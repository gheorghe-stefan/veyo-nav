package com.veyo.nav.positioning

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log
import com.veyo.nav.domain.model.ImuTunnelMotionClassifier
import com.veyo.nav.domain.model.VehicleMotionCue
import kotlin.math.sqrt

/**
 * Lightweight, allocation-free hardware IMU tracker for tunnel dead reckoning and low-speed
 * heading stabilization. Uses orientation-independent acceleration RMS and gyro magnitude
 * so it works identically whether the phone is mounted in portrait or landscape.
 */
class AndroidImuMotionTracker(context: Context) : SensorEventListener {
    private val sensorManager = context.applicationContext
        .getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val linearAccelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val gyroSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val classifier = ImuTunnelMotionClassifier()

    private var isStarted = false
    private var smoothedAccelRmsSq = 0.0
    private var smoothedGyroMagDegPerSec = 0.0
    private var lastUpdateMs = 0L

    @Volatile
    var currentMotionCue: VehicleMotionCue = VehicleMotionCue.NORMAL
        private set

    @Volatile
    var currentYawRateDegPerSec: Double = 0.0
        private set

    fun start() {
        if (isStarted) return
        val sm = sensorManager ?: return
        runCatching {
            if (linearAccelSensor != null) {
                sm.registerListener(this, linearAccelSensor, SensorManager.SENSOR_DELAY_GAME)
            }
            if (gyroSensor != null) {
                sm.registerListener(this, gyroSensor, SensorManager.SENSOR_DELAY_GAME)
            }
            isStarted = linearAccelSensor != null || gyroSensor != null
            Log.d("VeyoImu", "IMU tracker started (accel=${linearAccelSensor != null}, gyro=${gyroSensor != null})")
        }
    }

    fun stop() {
        if (!isStarted) return
        runCatching { sensorManager?.unregisterListener(this) }
        classifier.reset()
        smoothedAccelRmsSq = 0.0
        smoothedGyroMagDegPerSec = 0.0
        currentMotionCue = VehicleMotionCue.NORMAL
        currentYawRateDegPerSec = 0.0
        isStarted = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        val now = System.currentTimeMillis()
        when (event.sensor.type) {
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                val ax = event.values[0].toDouble()
                val ay = event.values[1].toDouble()
                val az = event.values[2].toDouble()
                val magSq = ax * ax + ay * ay + az * az
                smoothedAccelRmsSq = smoothedAccelRmsSq * 0.90 + magSq * 0.10
                if (now - lastUpdateMs >= 100L) {
                    lastUpdateMs = now
                    currentMotionCue = classifier.update(
                        linearAccelRmsMps2 = sqrt(smoothedAccelRmsSq),
                        yawRateDegPerSec = smoothedGyroMagDegPerSec,
                        nowEpochMs = now,
                    )
                }
            }
            Sensor.TYPE_GYROSCOPE -> {
                val gx = event.values[0].toDouble()
                val gy = event.values[1].toDouble()
                val gz = event.values[2].toDouble()
                val magDegPerSec = Math.toDegrees(sqrt(gx * gx + gy * gy + gz * gz))
                smoothedGyroMagDegPerSec = smoothedGyroMagDegPerSec * 0.85 + magDegPerSec * 0.15
                currentYawRateDegPerSec = Math.toDegrees(-gz)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
