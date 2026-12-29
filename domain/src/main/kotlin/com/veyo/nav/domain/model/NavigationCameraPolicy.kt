package com.veyo.nav.domain.model

import kotlin.math.abs

/**
 * Desired navigation camera zoom & tilt computed by [NavigationCameraPolicy].
 */
data class CameraTargetState(
    val zoom: Double,
    val tiltDegrees: Double,
)

/**
 * Pure-Kotlin speed-adaptive & maneuver-approach navigation camera policy (active in Navi/Demo mode).
 *
 * - Smoothly zooms out with speed so motorways show ~1.3 km ahead while city streets show crisp turns.
 * - Smoothly zooms in (and gently softens 3D tilt) when approaching important maneuvers such as
 *   roundabouts, turns, U-turns, highway forks, and arrival.
 * - Ignores trivial `STRAIGHT` / `DEPART` steps and uses exponential damping + deadband to prevent
 *   camera "breathing" or unnecessary tile churn.
 */
object NavigationCameraPolicy {

    const val MIN_3D_TILT_DEGREES = 0.0
    const val MAX_3D_TILT_DEGREES = 65.0
    const val DEFAULT_3D_TILT_DEGREES = 58.0
    const val MIN_ZOOM_BIAS = -3.5
    const val MAX_ZOOM_BIAS = 2.5
    const val MIN_NAV_ZOOM = 11.5
    const val MAX_NAV_ZOOM = 19.5

    private val SPEED_KNOTS_KMH = doubleArrayOf(30.0, 50.0, 80.0, 100.0, 120.0)
    private val ZOOM_3D_KNOTS = doubleArrayOf(17.7, 17.1, 16.4, 15.8, 15.2)
    private val ZOOM_2D_KNOTS = doubleArrayOf(16.8, 16.2, 15.4, 14.8, 14.2)
    private val TILT_3D_KNOTS = doubleArrayOf(54.0, 58.0, 60.0, 61.0, 62.0)

    fun isImportantManeuver(maneuver: ManeuverType?): Boolean = when (maneuver) {
        null, ManeuverType.DEPART, ManeuverType.STRAIGHT -> false
        else -> true
    }

    fun computeTarget(
        cameraMode: CameraMode,
        speedKmh: Double,
        upcomingManeuver: ManeuverType?,
        distanceToManeuverMeters: Double?,
        autoZoomEnabled: Boolean = true,
        preferred3dTiltDegrees: Double? = null,
        zoomBias: Double = 0.0,
    ): CameraTargetState {
        val is3d = cameraMode == CameraMode.THREE_D
        val clampedPreferred = preferred3dTiltDegrees?.coerceIn(MIN_3D_TILT_DEGREES, MAX_3D_TILT_DEGREES)
        val clampedBias = zoomBias.coerceIn(MIN_ZOOM_BIAS, MAX_ZOOM_BIAS)
        if (!autoZoomEnabled) {
            return CameraTargetState(
                zoom = ((if (is3d) 16.9 else 15.9) + clampedBias).coerceIn(MIN_NAV_ZOOM, MAX_NAV_ZOOM),
                tiltDegrees = if (is3d) (clampedPreferred ?: 60.0) else 0.0,
            )
        }

        val clampedSpeed = speedKmh.coerceIn(0.0, 180.0)
        val baseZoom = interpolatePiecewise(
            x = clampedSpeed,
            xs = SPEED_KNOTS_KMH,
            ys = if (is3d) ZOOM_3D_KNOTS else ZOOM_2D_KNOTS,
        )
        val baseTilt = if (is3d) {
            clampedPreferred ?: interpolatePiecewise(clampedSpeed, SPEED_KNOTS_KMH, TILT_3D_KNOTS)
        } else {
            0.0
        }

        if (!isImportantManeuver(upcomingManeuver) || distanceToManeuverMeters == null) {
            return CameraTargetState(
                zoom = (baseZoom + clampedBias).coerceIn(MIN_NAV_ZOOM, MAX_NAV_ZOOM),
                tiltDegrees = baseTilt,
            )
        }

        val (windowStartM, windowEndM, maneuverZoom3d, maneuverZoom2d, maneuverTilt3d) = when (upcomingManeuver) {
            ManeuverType.ROUNDABOUT_ENTER,
            ManeuverType.ROUNDABOUT_EXIT,
            ManeuverType.SHARP_LEFT,
            ManeuverType.SHARP_RIGHT,
            ManeuverType.UTURN,
            ManeuverType.ARRIVE,
            -> ManeuverZoomSpec(260.0, 35.0, 17.9, 17.2, 48.0)

            ManeuverType.LEFT,
            ManeuverType.RIGHT,
            -> ManeuverZoomSpec(260.0, 40.0, 17.5, 16.8, 52.0)

            ManeuverType.SLIGHT_LEFT,
            ManeuverType.SLIGHT_RIGHT,
            ManeuverType.KEEP_LEFT,
            ManeuverType.KEEP_RIGHT,
            ManeuverType.MERGE,
            -> ManeuverZoomSpec(500.0, 100.0, 16.2, 15.4, 56.0)

            else -> return CameraTargetState(
                zoom = (baseZoom + clampedBias).coerceIn(MIN_NAV_ZOOM, MAX_NAV_ZOOM),
                tiltDegrees = baseTilt,
            )
        }

        if (distanceToManeuverMeters > windowStartM || distanceToManeuverMeters < -15.0) {
            return CameraTargetState(
                zoom = (baseZoom + clampedBias).coerceIn(MIN_NAV_ZOOM, MAX_NAV_ZOOM),
                tiltDegrees = baseTilt,
            )
        }

        val blend = ((windowStartM - distanceToManeuverMeters) / (windowStartM - windowEndM))
            .coerceIn(0.0, 1.0)
        val desiredManeuverZoom = if (is3d) maneuverZoom3d else maneuverZoom2d
        val rawZoom = if (desiredManeuverZoom > baseZoom) {
            baseZoom + (desiredManeuverZoom - baseZoom) * blend
        } else {
            baseZoom
        }
        val finalZoom = (rawZoom + clampedBias).coerceIn(MIN_NAV_ZOOM, MAX_NAV_ZOOM)
        val finalTilt = if (is3d) {
            val targetManeuverTilt = minOf(baseTilt, maneuverTilt3d)
            baseTilt + (targetManeuverTilt - baseTilt) * blend
        } else {
            0.0
        }

        return CameraTargetState(zoom = finalZoom, tiltDegrees = finalTilt)
    }

    /**
     * Exponentially damps camera transitions and suppresses micro-oscillations below [zoomDeadband].
     */
    fun smoothTowards(
        current: CameraTargetState?,
        target: CameraTargetState,
        alpha: Double = 0.28,
        zoomDeadband: Double = 0.08,
    ): CameraTargetState {
        if (current == null) return target
        val clampedAlpha = alpha.coerceIn(0.05, 1.0)
        val nextZoom = if (abs(target.zoom - current.zoom) < zoomDeadband) {
            current.zoom
        } else {
            current.zoom + (target.zoom - current.zoom) * clampedAlpha
        }
        val nextTilt = if (abs(target.tiltDegrees - current.tiltDegrees) < 0.8) {
            current.tiltDegrees
        } else {
            current.tiltDegrees + (target.tiltDegrees - current.tiltDegrees) * clampedAlpha
        }
        return CameraTargetState(zoom = nextZoom, tiltDegrees = nextTilt)
    }

    private fun interpolatePiecewise(x: Double, xs: DoubleArray, ys: DoubleArray): Double {
        if (x <= xs.first()) return ys.first()
        if (x >= xs.last()) return ys.last()
        for (i in 0 until xs.lastIndex) {
            val x0 = xs[i]
            val x1 = xs[i + 1]
            if (x in x0..x1) {
                val t = (x - x0) / (x1 - x0)
                return ys[i] + (ys[i + 1] - ys[i]) * t
            }
        }
        return ys.last()
    }

    private data class ManeuverZoomSpec(
        val windowStartMeters: Double,
        val windowEndMeters: Double,
        val zoom3d: Double,
        val zoom2d: Double,
        val tilt3d: Double,
    )
}
