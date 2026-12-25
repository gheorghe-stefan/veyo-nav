package com.veyo.nav

import android.Manifest
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.StatFs
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.isSpecified
import androidx.core.content.ContextCompat
import com.veyo.nav.domain.model.MapThemeMode
import com.veyo.nav.service.NavigationForegroundService
import com.veyo.nav.ui.VeyoNavigationScreen
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Thin Compose viewport bound to the process-scoped [VeyoApplication] navigation session.
 * Supports Android Picture-in-Picture (window-in-window) during active navigation and delegates
 * background survival + taskbar route progress summary to [NavigationForegroundService].
 */
class MainActivity : ComponentActivity() {

    private val isInPipMode = MutableStateFlow(false)

    private val veyoApp: VeyoApplication
        get() = application as VeyoApplication

    private val runtimePermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val locationGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (locationGranted) {
            veyoApp.liveGnssEngine.start()
            if (veyoApp.controller.uiState.value.activeRoute != null) {
                NavigationForegroundService.syncWithRouteState(applicationContext, hasActiveRoute = true)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestRuntimePermissions()
        val freeStorageGb = computeFreeStorageGb()

        setContent {
            val controller = veyoApp.controller
            val uiState by controller.uiState.collectAsState()
            val powerState by veyoApp.telemetryLogger.powerSnapshot.collectAsState()
            val pipActive by isInPipMode.collectAsState()

            // Keep screen awake automatically while a route is active
            LaunchedEffect(uiState.activeRoute != null) {
                if (uiState.activeRoute != null) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            // Configure seamless Android 12+ auto-PiP whenever actively navigating (Start or Demo)
            LaunchedEffect(uiState.isActivelyNavigating) {
                updatePipParams(autoEnter = uiState.isActivelyNavigating)
            }

            val colors = if (uiState.activeStyle.effectiveTheme == MapThemeMode.NIGHT) {
                darkColorScheme(
                    primary = Color(0xFF38BDF8),
                    onPrimary = Color(0xFF06202E),
                    primaryContainer = Color(0xFF1E3A5F),
                    onPrimaryContainer = Color(0xFFE0F2FE),
                    secondaryContainer = Color(0xFF1F2937),
                    onSecondaryContainer = Color(0xFFE2E8F0),
                    surface = Color(0xFF161E2B),
                    onSurface = Color(0xFFE2E8F0),
                    onSurfaceVariant = Color(0xFFCBD5E1),
                    outlineVariant = Color(0xFF334155),
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF0F766E),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFCCFBF1),
                    onPrimaryContainer = Color(0xFF0F3D39),
                    surface = Color(0xFFFAFAFA),
                    onSurface = Color(0xFF0F172A),
                    onSurfaceVariant = Color(0xFF475569),
                    outlineVariant = Color(0xFFCBD5E1),
                )
            }
            val typography = remember { veyoScaledTypography(1.22f) }
            MaterialTheme(colorScheme = colors, typography = typography) {
                VeyoNavigationScreen(
                    controller = controller,
                    appVersion = BuildConfig.VERSION_NAME,
                    nativeCoreStatus = veyoApp.nativeCoreStatus,
                    freeStorageGb = freeStorageGb,
                    powerSnapshot = powerState,
                    isInPipMode = pipActive,
                    onDumpThreads = { veyoApp.telemetryLogger.dumpThreadsNow("manual") },
                    onResetNetworkCounters = { veyoApp.telemetryLogger.resetNetworkCounters() },
                )
            }
        }
    }

    private fun veyoScaledTypography(scale: Float = 1.22f): Typography {
        val base = Typography()
        fun TextStyle.scaled(): TextStyle = copy(
            fontSize = if (fontSize.isSpecified) fontSize * scale else fontSize,
            lineHeight = if (lineHeight.isSpecified) lineHeight * scale else lineHeight,
        )
        return Typography(
            displayLarge = base.displayLarge.scaled(),
            displayMedium = base.displayMedium.scaled(),
            displaySmall = base.displaySmall.scaled(),
            headlineLarge = base.headlineLarge.scaled(),
            headlineMedium = base.headlineMedium.scaled(),
            headlineSmall = base.headlineSmall.scaled(),
            titleLarge = base.titleLarge.scaled(),
            titleMedium = base.titleMedium.scaled(),
            titleSmall = base.titleSmall.scaled(),
            bodyLarge = base.bodyLarge.scaled(),
            bodyMedium = base.bodyMedium.scaled(),
            bodySmall = base.bodySmall.scaled(),
            labelLarge = base.labelLarge.scaled(),
            labelMedium = base.labelMedium.scaled(),
            labelSmall = base.labelSmall.scaled(),
        )
    }

    override fun onStart() {
        super.onStart()
        if (hasLocationPermission()) {
            veyoApp.liveGnssEngine.start()
            if (veyoApp.controller.uiState.value.activeRoute != null) {
                NavigationForegroundService.syncWithRouteState(applicationContext, hasActiveRoute = true)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Keep GNSS running in the background during active navigation (backed by NavigationForegroundService);
        // pause GNSS when idle or merely previewing a route in the background to conserve battery.
        if (!veyoApp.controller.uiState.value.isActivelyNavigating) {
            veyoApp.liveGnssEngine.stop()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Fallback PiP trigger for gestures/devices where autoEnterEnabled isn't used
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            veyoApp.controller.uiState.value.isActivelyNavigating &&
            !isInPictureInPictureMode
        ) {
            runCatching {
                enterPictureInPictureMode(buildPipParams(autoEnter = true))
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode.value = isInPictureInPictureMode
    }

    private fun updatePipParams(autoEnter: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                setPictureInPictureParams(buildPipParams(autoEnter))
            }
        }
    }

    private fun buildPipParams(autoEnter: Boolean): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 10))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnter)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun computeFreeStorageGb(): Double = runCatching {
        val stat = StatFs(filesDir.absolutePath)
        stat.availableBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
    }.getOrDefault(0.0)

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    private fun requestRuntimePermissions() {
        val missing = mutableListOf<String>()
        if (!hasLocationPermission()) {
            missing += Manifest.permission.ACCESS_FINE_LOCATION
            missing += Manifest.permission.ACCESS_COARSE_LOCATION
        } else {
            veyoApp.liveGnssEngine.start()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasNotif = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasNotif) {
                missing += Manifest.permission.POST_NOTIFICATIONS
            }
        }
        if (missing.isNotEmpty()) {
            runtimePermissionsLauncher.launch(missing.toTypedArray())
        }
    }
}
