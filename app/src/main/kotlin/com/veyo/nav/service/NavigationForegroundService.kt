package com.veyo.nav.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.veyo.nav.MainActivity
import com.veyo.nav.R
import com.veyo.nav.VeyoApplication
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.state.NavigationUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Ongoing Android Foreground Service (`foregroundServiceType="location"`) that keeps Veyo's
 * GNSS tracking, voice guidance, off-route rerouting, and drive telemetry alive in the background
 * across phone calls, app switches, and screen-off states.
 *
 * On Android 16+ (API 36+, e.g. Pixel 8 Pro), renders a native **Live Updates** navigation card
 * using `Notification.ProgressStyle` with:
 * - Next turn instruction + `Arrive HH:mm` ETA
 * - Directional maneuver arrow on the right
 * - Blue route progress track with a sliding circular navigation-arrow tracker
 * - `Exit navigation` action button
 * Degrades cleanly to standard progress notification on API 26–35.
 */
class NavigationForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null
    private var lastNotificationUpdateMs: Long = 0L
    private var lastRenderedKey: String = ""
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val trackerBitmap: Bitmap by lazy { createTrackerArrowBitmap() }

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as VeyoApplication
        when (intent?.action) {
            ACTION_STOP_NAVI -> {
                if (app.controller.uiState.value.isDemoDriving) {
                    app.controller.toggleDemoDrive()
                } else {
                    app.controller.stopLiveNavigation()
                }
            }
            ACTION_EXIT_ROUTE -> {
                app.controller.clearRoute()
                stopServiceCleanly()
                return START_NOT_STICKY
            }
        }

        val state = app.controller.uiState.value
        if (state.activeRoute == null) {
            stopServiceCleanly()
            return START_NOT_STICKY
        }

        val initialNotif = buildNotification(state)
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    initialNotif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
                )
            } else {
                startForeground(NOTIFICATION_ID, initialNotif)
            }
            true
        }.getOrDefault(false)

        if (!started) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (observerJob == null) {
            observerJob = serviceScope.launch {
                app.controller.uiState.collect { current ->
                    if (current.activeRoute == null) {
                        stopServiceCleanly()
                        return@collect
                    }
                    maybeUpdateNotification(current)
                }
            }
        }

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun stopServiceCleanly() {
        observerJob?.cancel()
        observerJob = null
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
        stopSelf()
    }

    private fun maybeUpdateNotification(state: NavigationUiState) {
        val now = System.currentTimeMillis()
        val route = state.activeRoute ?: return
        val progressPct = computeProgressPercent(state)
        val instrId = state.activeInstruction?.id.orEmpty()
        val key = "${state.isActivelyNavigating}|$instrId|$progressPct|${route.id}"
        val prevInstrId = lastRenderedKey.substringAfter("|").substringBefore("|")
        val urgentChange = instrId != prevInstrId
        if (!urgentChange && key == lastRenderedKey && (now - lastNotificationUpdateMs) < 1_000L) {
            return
        }
        if (!urgentChange && (now - lastNotificationUpdateMs) < 950L) {
            return
        }
        lastRenderedKey = key
        lastNotificationUpdateMs = now
        val nm = getSystemService(NotificationManager::class.java)
        runCatching { nm.notify(NOTIFICATION_ID, buildNotification(state)) }
    }

    private fun buildNotification(state: NavigationUiState): Notification {
        val route = state.activeRoute
        val progressPct = computeProgressPercent(state)
        val remainingMeters = state.remainingDistanceMeters
        val totalMeters = route?.totalDistanceMeters ?: 0.0
        val remainingSec = if (route != null && totalMeters > 1.0) {
            val ratio = (remainingMeters / totalMeters).coerceIn(0.0, 1.0)
            (route.estimatedDurationSeconds * ratio).toLong().coerceAtLeast(1L)
        } else {
            route?.estimatedDurationSeconds ?: 0L
        }
        val etaClock = timeFormat.format(Date(System.currentTimeMillis() + remainingSec * 1_000L))

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val exitIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, NavigationForegroundService::class.java).apply {
                action = ACTION_EXIT_ROUTE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val instr = state.activeInstruction
        val title: String
        val subtitle: String
        val shortChip: String
        val maneuverType = instr?.maneuver ?: ManeuverType.STRAIGHT

        if (state.isActivelyNavigating) {
            title = if (instr != null) {
                instr.text
            } else {
                val dest = state.destinationLabel?.let { " to $it" }.orEmpty()
                if (state.isDemoDriving) "Demo Drive$dest" else "Navigating$dest"
            }
            val distPrefix = instr?.let { "${formatDist(it.distanceToManeuverMeters)} • " }.orEmpty()
            subtitle = "${distPrefix}Arrive $etaClock • ${formatDist(remainingMeters)}"
            shortChip = instr?.let { formatDist(it.distanceToManeuverMeters) } ?: etaClock
        } else {
            val dest = state.destinationLabel ?: "destination"
            title = "Route ready: $dest"
            subtitle = "Arrive $etaClock • ${formatDist(totalMeters)} — Tap to start"
            shortChip = formatDist(totalMeters)
        }

        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setLargeIcon(createManeuverArrowBitmap(maneuverType))
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_NAVIGATION)
            .setVisibility(Notification.VISIBILITY_PUBLIC)

        if (Build.VERSION.SDK_INT >= 36) {
            val progressStyle = Notification.ProgressStyle()
                .setProgress(progressPct)
                .setStyledByProgress(true)
                .setProgressTrackerIcon(Icon.createWithBitmap(trackerBitmap))
                .addProgressSegment(
                    Notification.ProgressStyle.Segment(100)
                        .setColor(Color.parseColor("#2563EB")),
                )
            builder.setStyle(progressStyle)
            builder.setShortCriticalText(shortChip)
            builder.addExtras(
                Bundle().apply {
                    putBoolean("android.requestPromotedOngoing", true)
                },
            )
        } else {
            builder.setProgress(100, progressPct, false)
        }

        if (state.isActivelyNavigating) {
            builder.addAction(
                Notification.Action.Builder(null, "Exit navigation", exitIntent).build(),
            )
        } else {
            builder.addAction(
                Notification.Action.Builder(null, "Clear route", exitIntent).build(),
            )
        }

        return builder.build()
    }

    private fun computeProgressPercent(state: NavigationUiState): Int {
        val total = state.activeRoute?.totalDistanceMeters ?: return 0
        if (total <= 1.0) return 0
        return ((state.demoProgressMeters / total) * 100.0).toInt().coerceIn(0, 100)
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Active Navigation",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Live turn-by-turn guidance, route progress bar, and arrival time."
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    /**
     * Circular blue badge with white rim & crisp white forward chevron for the ProgressStyle tracker.
     */
    private fun createTrackerArrowBitmap(): Bitmap {
        val size = 64
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = size / 2f
        val cy = size / 2f

        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, 30f, rimPaint)

        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2563EB")
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, 24f, bluePaint)

        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val arrow = Path().apply {
            moveTo(cx + 13f, cy)
            lineTo(cx - 9f, cy - 10f)
            lineTo(cx - 4f, cy)
            lineTo(cx - 9f, cy + 10f)
            close()
        }
        canvas.drawPath(arrow, arrowPaint)
        return bmp
    }

    /**
     * Crisp directional turn arrow bitmap displayed on the right side of the Live Update notification.
     */
    private fun createManeuverArrowBitmap(maneuver: ManeuverType): Bitmap {
        val size = 96
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F4C45")
            style = Paint.Style.FILL
        }
        canvas.drawCircle(48f, 48f, 44f, bgPaint)

        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 9.5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val headFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }

        when (maneuver) {
            ManeuverType.RIGHT, ManeuverType.SHARP_RIGHT, ManeuverType.SLIGHT_RIGHT, ManeuverType.KEEP_RIGHT -> {
                val p = Path().apply {
                    moveTo(30f, 80f)
                    lineTo(30f, 44f)
                    quadTo(30f, 32f, 42f, 32f)
                    lineTo(66f, 32f)
                }
                canvas.drawPath(p, stroke)
                val head = Path().apply {
                    moveTo(84f, 32f)
                    lineTo(60f, 16f)
                    lineTo(60f, 48f)
                    close()
                }
                canvas.drawPath(head, headFill)
            }
            ManeuverType.LEFT, ManeuverType.SHARP_LEFT, ManeuverType.SLIGHT_LEFT, ManeuverType.KEEP_LEFT -> {
                val p = Path().apply {
                    moveTo(66f, 80f)
                    lineTo(66f, 44f)
                    quadTo(66f, 32f, 54f, 32f)
                    lineTo(30f, 32f)
                }
                canvas.drawPath(p, stroke)
                val head = Path().apply {
                    moveTo(12f, 32f)
                    lineTo(36f, 16f)
                    lineTo(36f, 48f)
                    close()
                }
                canvas.drawPath(head, headFill)
            }
            ManeuverType.UTURN -> {
                val p = Path().apply {
                    moveTo(62f, 78f)
                    lineTo(62f, 36f)
                    quadTo(62f, 18f, 46f, 18f)
                    quadTo(30f, 18f, 30f, 36f)
                    lineTo(30f, 56f)
                }
                canvas.drawPath(p, stroke)
                val head = Path().apply {
                    moveTo(30f, 74f)
                    lineTo(16f, 52f)
                    lineTo(44f, 52f)
                    close()
                }
                canvas.drawPath(head, headFill)
            }
            ManeuverType.ROUNDABOUT_ENTER, ManeuverType.ROUNDABOUT_EXIT -> {
                canvas.drawCircle(48f, 48f, 18f, stroke)
                canvas.drawLine(48f, 82f, 48f, 66f, stroke)
                canvas.drawLine(48f, 30f, 48f, 18f, stroke)
                val head = Path().apply {
                    moveTo(48f, 8f)
                    lineTo(35f, 24f)
                    lineTo(61f, 24f)
                    close()
                }
                canvas.drawPath(head, headFill)
            }
            else -> {
                canvas.drawLine(48f, 82f, 48f, 28f, stroke)
                val head = Path().apply {
                    moveTo(48f, 10f)
                    lineTo(30f, 34f)
                    lineTo(66f, 34f)
                    close()
                }
                canvas.drawPath(head, headFill)
            }
        }
        return bmp
    }

    private fun formatDist(meters: Double): String =
        if (meters >= 1_000.0) {
            String.format(Locale.US, "%.1f km", meters / 1_000.0)
        } else {
            "${meters.toInt()} m"
        }

    companion object {
        private const val CHANNEL_ID = "veyo_live_navigation_v2"
        private const val NOTIFICATION_ID = 4701
        private const val ACTION_STOP_NAVI = "com.veyo.nav.action.STOP_NAVI"
        private const val ACTION_EXIT_ROUTE = "com.veyo.nav.action.EXIT_ROUTE"

        fun syncWithRouteState(context: Context, hasActiveRoute: Boolean) {
            if (!hasActiveRoute) {
                runCatching {
                    context.stopService(Intent(context, NavigationForegroundService::class.java))
                }
                return
            }
            val hasLoc = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ) == PackageManager.PERMISSION_GRANTED
            if (!hasLoc) return

            val intent = Intent(context, NavigationForegroundService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }
    }
}
