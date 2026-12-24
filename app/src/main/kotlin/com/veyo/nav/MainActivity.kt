package com.veyo.nav

import android.Manifest
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Bundle
import android.os.StatFs
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import com.veyo.nav.data.map.DefaultMapStyleProvider
import com.veyo.nav.data.poi.HybridPoiRepository
import com.veyo.nav.data.positioning.SimulatedPositioningEngine
import com.veyo.nav.data.routing.FallbackRoutingEngine
import com.veyo.nav.data.routing.StubRoutingEngine
import com.veyo.nav.data.routing.ValhallaOnlineRoutingEngine
import com.veyo.nav.data.session.AtomicFileSessionRepository
import com.veyo.nav.domain.model.DeadReckoningKinematics
import com.veyo.nav.domain.model.DeadReckoningStepResult
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.MapThemeMode
import com.veyo.nav.guidance.VoiceGuidanceSpeaker
import com.veyo.nav.nativecore.NativeCoreBridge
import com.veyo.nav.packs.MapLibreOfflinePackManager
import com.veyo.nav.state.NavigationController
import com.veyo.nav.ui.VeyoNavigationScreen
import java.io.File

/**
 * Minimal Compose shell wiring M3 Voice TTS Guidance, C++17 Tunnel Dead Reckoning,
 * Off-Route Rerouting, Auto 3D Navi Camera, Valhalla road routing, offline packs, and crash recovery.
 */
class MainActivity : ComponentActivity() {

    private lateinit var controller: NavigationController
    private var voiceSpeaker: VoiceGuidanceSpeaker? = null

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            tryUpdateLastKnownOrigin()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val speaker = VoiceGuidanceSpeaker(applicationContext)
        voiceSpeaker = speaker

        val nativeKinematics = DeadReckoningKinematics { dist, speed, accel, dt, outage, total ->
            val res = NativeCoreBridge.advanceDeadReckoning(dist, speed, accel, dt, outage, total)
            DeadReckoningStepResult(
                nextDistanceMeters = res[0],
                nextSpeedMps = res[1],
                confidence = res[2],
            )
        }

        val sessionFile = File(filesDir, "veyo_session.properties")
        val routingEngine = FallbackRoutingEngine(
            primary = ValhallaOnlineRoutingEngine(),
            fallback = StubRoutingEngine(),
        )
        controller = NavigationController(
            routingEngine = routingEngine,
            styleProvider = DefaultMapStyleProvider(),
            sessionRepository = AtomicFileSessionRepository(sessionFile),
            poiRepository = HybridPoiRepository(enableOnlineNominatim = true),
            offlinePackManager = MapLibreOfflinePackManager(applicationContext),
            onSpeakInstruction = { instruction -> speaker.speak(instruction) },
            simulator = SimulatedPositioningEngine(kinematics = nativeKinematics),
        )

        requestOrReadLocation()
        val nativeStatus = NativeCoreBridge.healthCheck()
        val freeStorageGb = computeFreeStorageGb()

        setContent {
            val uiState by controller.uiState.collectAsState()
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
            MaterialTheme(colorScheme = colors) {
                VeyoNavigationScreen(
                    controller = controller,
                    appVersion = BuildConfig.VERSION_NAME,
                    nativeCoreStatus = nativeStatus,
                    freeStorageGb = freeStorageGb,
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::controller.isInitialized) {
            controller.dispose()
        }
        voiceSpeaker?.shutdown()
        voiceSpeaker = null
    }

    private fun computeFreeStorageGb(): Double = runCatching {
        val stat = StatFs(filesDir.absolutePath)
        stat.availableBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
    }.getOrDefault(0.0)

    private fun requestOrReadLocation() {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED) {
            tryUpdateLastKnownOrigin()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    @Suppress("MissingPermission")
    private fun tryUpdateLastKnownOrigin() {
        val lm = getSystemService(LOCATION_SERVICE) as? LocationManager ?: return
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        val best = providers
            .mapNotNull { provider -> runCatching { lm.getLastKnownLocation(provider) }.getOrNull() }
            .maxByOrNull { it.time }
        if (best != null) {
            controller.updateLiveOrigin(GeoPoint(best.latitude, best.longitude))
        }
    }
}
