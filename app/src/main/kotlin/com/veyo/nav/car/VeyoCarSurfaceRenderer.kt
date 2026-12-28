package com.veyo.nav.car

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Typeface
import android.view.Surface
import androidx.car.app.CarContext
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.PositionSource
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.state.NavigationController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lightweight, high-contrast dark-mode Android Auto head-unit `Surface` renderer driven directly
 * by [NavigationController.uiState] and [NavigationController.motionFrameFlow].
 * Avoids dual MapLibre OpenGL context contention while the phone screen is simultaneously active.
 */
class VeyoCarSurfaceRenderer(
    private val carContext: CarContext,
    private val controller: NavigationController,
) : SurfaceCallback, DefaultLifecycleObserver {

    private var surface: Surface? = null
    private var visibleArea: Rect? = null
    private var renderScope: CoroutineScope? = null
    private var renderJob: Job? = null

    private val bgPaint = Paint().apply { color = Color.parseColor("#0B1220") }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#18243A")
        strokeWidth = 2f
    }
    private val routeGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 28f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.argb(90, 14, 165, 233)
    }
    private val routePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 14f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.parseColor("#38BDF8")
    }
    private val arrowFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val arrowStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        strokeJoin = Paint.Join.ROUND
        color = Color.parseColor("#E0F2FE")
    }
    private val speedBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(225, 15, 23, 42)
    }
    private val speedTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 46f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val limitRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 8f
        color = Color.parseColor("#EF4444")
    }
    private val limitBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }
    private val limitTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 32f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val routePath = Path()
    private val arrowPath = Path()

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        surface = surfaceContainer.surface
        startCollecting()
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        this.visibleArea = visibleArea
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        stopCollecting()
        surface = null
    }

    override fun onDestroy(owner: LifecycleOwner) {
        stopCollecting()
        surface = null
    }

    private fun startCollecting() {
        stopCollecting()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        renderScope = scope
        renderJob = scope.launch {
            combine(controller.uiState, controller.motionFrame) { ui, motion ->
                ui to motion
            }.collect { (ui, motion) ->
                val activeSurface = surface ?: return@collect
                if (!activeSurface.isValid) return@collect
                val canvas = runCatching { activeSurface.lockCanvas(null) }.getOrNull() ?: return@collect
                try {
                    drawFrame(
                        canvas = canvas,
                        center = motion.position,
                        bearingDeg = motion.bearingDegrees,
                        source = motion.positionSource,
                        speedKmh = ui.currentSpeedKmh,
                        speedLimitKmh = ui.currentSpeedLimitKmh,
                        geometry = ui.activeRoute?.geometry.orEmpty(),
                    )
                } finally {
                    runCatching { activeSurface.unlockCanvasAndPost(canvas) }
                }
            }
        }
    }

    private fun stopCollecting() {
        renderJob?.cancel()
        renderJob = null
        renderScope?.cancel()
        renderScope = null
    }

    private fun drawFrame(
        canvas: Canvas,
        center: GeoPoint,
        bearingDeg: Double,
        source: PositionSource,
        speedKmh: Int,
        speedLimitKmh: Int?,
        geometry: List<GeoPoint>,
    ) {
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        val safeBottom = visibleArea?.bottom?.toFloat() ?: h
        val anchorX = w * 0.5f
        val anchorY = safeBottom * 0.76f

        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // Subtle perspective reference grid
        val step = 120f
        var x = anchorX % step
        while (x < w) {
            canvas.drawLine(x, 0f, x, h, gridPaint)
            x += step
        }
        var y = anchorY % step
        while (y < h) {
            canvas.drawLine(0f, y, w, y, gridPaint)
            y += step
        }

        // Heading-up route polyline
        if (geometry.size >= 2) {
            val metersPerPx = (if (speedKmh >= 90) 2.2 else if (speedKmh >= 50) 1.4 else 0.85)
            val cosLat = cos(Math.toRadians(center.latitude)).coerceAtLeast(1e-5)
            val rotRad = Math.toRadians(-bearingDeg)
            val cosR = cos(rotRad)
            val sinR = sin(rotRad)

            routePath.reset()
            var started = false
            for (pt in geometry) {
                val dNorth = (pt.latitude - center.latitude) * 111_320.0
                val dEast = (pt.longitude - center.longitude) * 111_320.0 * cosLat
                // Rotate heading-up so vehicle heading points straight up (-Y)
                val rx = (dEast * cosR + dNorth * sinR) / metersPerPx
                val ry = (-dEast * sinR + dNorth * cosR) / metersPerPx
                val sx = (anchorX + rx).toFloat()
                val sy = (anchorY - ry).toFloat()
                if (!started) {
                    routePath.moveTo(sx, sy)
                    started = true
                } else {
                    routePath.lineTo(sx, sy)
                }
            }
            if (started) {
                canvas.drawPath(routePath, routeGlowPaint)
                canvas.drawPath(routePath, routePaint)
            }
        }

        // Vehicle arrow cursor (cyan for GNSS, metallic gray for DR/No-GPS)
        arrowPath.reset()
        arrowPath.moveTo(anchorX, anchorY - 30f)
        arrowPath.lineTo(anchorX + 22f, anchorY + 24f)
        arrowPath.lineTo(anchorX, anchorY + 12f)
        arrowPath.lineTo(anchorX - 22f, anchorY + 24f)
        arrowPath.close()
        arrowFillPaint.color = if (source == PositionSource.GNSS) {
            Color.parseColor("#38BDF8")
        } else {
            Color.parseColor("#94A3B8")
        }
        canvas.drawPath(arrowPath, arrowFillPaint)
        canvas.drawPath(arrowPath, arrowStrokePaint)
        if (source != PositionSource.GNSS) {
            val qPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 26f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("?", anchorX, anchorY + 10f, qPaint)
        }

        // Corner speed & speed limit badge
        val badgeCx = (visibleArea?.left?.toFloat() ?: 0f) + 92f
        val badgeCy = safeBottom - 76f
        canvas.drawCircle(badgeCx, badgeCy, 48f, speedBgPaint)
        canvas.drawText("$speedKmh", badgeCx, badgeCy + 16f, speedTextPaint)
        if (speedLimitKmh != null && speedLimitKmh > 0) {
            val lx = badgeCx + 86f
            canvas.drawCircle(lx, badgeCy, 36f, limitBgPaint)
            canvas.drawCircle(lx, badgeCy, 36f, limitRingPaint)
            canvas.drawText("$speedLimitKmh", lx, badgeCy + 11f, limitTextPaint)
        }
    }
}
