package com.veyo.nav

import android.app.Application
import com.veyo.nav.data.environment.OpenMeteoWeatherProvider
import com.veyo.nav.data.environment.SwissOpenDataCrossingScheduleProvider
import com.veyo.nav.data.environment.ValhallaElevationProvider
import com.veyo.nav.data.map.DefaultMapStyleProvider
import com.veyo.nav.data.poi.HybridPoiRepository
import com.veyo.nav.data.poi.TomTomReverseGeocoder
import com.veyo.nav.data.poi.TomTomSearchPoiRepository
import com.veyo.nav.data.positioning.SimulatedPositioningEngine
import com.veyo.nav.data.routing.HybridValhallaRoutingEngine
import com.veyo.nav.data.routing.ValhallaOnlineRoutingEngine
import com.veyo.nav.data.session.AtomicFileSessionRepository
import com.veyo.nav.data.traffic.TomTomTrafficProvider
import com.veyo.nav.diagnostics.DriveTelemetryLogger
import com.veyo.nav.domain.model.DeadReckoningKinematics
import com.veyo.nav.domain.model.DeadReckoningStepResult
import com.veyo.nav.domain.model.RouteMotionSmoother
import com.veyo.nav.domain.model.RoutingEngineSource
import com.veyo.nav.guidance.VoiceGuidanceSpeaker
import com.veyo.nav.nativecore.NativeCoreBridge
import com.veyo.nav.packs.MapLibreOfflinePackManager
import com.veyo.nav.packs.RoutingPackDownloadManager
import com.veyo.nav.positioning.AndroidGnssPositioningEngine
import com.veyo.nav.routing.ValhallaMobileTransport
import com.veyo.nav.service.NavigationForegroundService
import com.veyo.nav.state.NavigationController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import org.maplibre.android.offline.OfflineManager
import java.io.File

/**
 * Process-scoped holder for Veyo's live navigation session (controller, GNSS engine, TTS voice,
 * telemetry logger) so minimizing, phone calls, PiP mode, or future Android Auto binding never
 * interrupt active navigation or reset a planned route.
 */
class VeyoApplication : Application() {

    lateinit var controller: NavigationController
        private set
    lateinit var telemetryLogger: DriveTelemetryLogger
        private set
    lateinit var liveGnssEngine: AndroidGnssPositioningEngine
        private set
    lateinit var nativeCoreStatus: String
        private set

    private var voiceSpeaker: VoiceGuidanceSpeaker? = null
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()

        telemetryLogger = DriveTelemetryLogger(applicationContext).also {
            it.installCrashHandler()
        }
        // Keep downloaded Terrarium DEM terrain tiles cached persistently (256 MB) so Alpine
        // hillshade stays available offline forever without re-downloading.
        runCatching {
            MapLibre.getInstance(applicationContext)
            OfflineManager.getInstance(applicationContext)
                .setMaximumAmbientCacheSize(256L * 1024L * 1024L, null)
        }
        liveGnssEngine = AndroidGnssPositioningEngine(applicationContext)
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
        var offlineTransportRef: ValhallaMobileTransport? = null
        val routingPackManager = RoutingPackDownloadManager(
            context = applicationContext,
            onPacksChanged = { offlineTransportRef?.invalidateCache() },
        )
        val offlineTransport = ValhallaMobileTransport(
            context = applicationContext,
            resolveTarForWaypoints = { pts ->
                routingPackManager.findBestInstalledPackId(pts)?.let { packId ->
                    routingPackManager.getInstalledTarFile(packId)
                }
            },
            resolveAnyInstalledTar = {
                routingPackManager.getAnyInstalledTarFile()
            },
            planRoutePacks = { pts ->
                routingPackManager.planOfflineRoute(pts)
            },
            resolveTarForPackId = { packId ->
                routingPackManager.getInstalledTarFile(packId)
            },
        )
        offlineTransportRef = offlineTransport
        val onlineEngine = ValhallaOnlineRoutingEngine()
        val offlineEngine = ValhallaOnlineRoutingEngine(
            transport = offlineTransport,
            engineSource = RoutingEngineSource.OFFLINE_VALHALLA,
        )
        val routingEngine = HybridValhallaRoutingEngine(
            onlineEngine = onlineEngine,
            offlineEngine = offlineEngine,
            isOfflinePackAvailable = { pts -> routingPackManager.isRouteCoveredOffline(pts) },
            suggestPackName = { pts -> routingPackManager.findSuggestedPackName(pts) },
        )
        val tomTomKeyProvider: () -> String? = {
            if (::controller.isInitialized) {
                controller.uiState.value.tomTomApiKey.takeIf { it.isNotBlank() }
            } else {
                null
            }
        }
        val tomTomTraffic = TomTomTrafficProvider(apiKeyProvider = tomTomKeyProvider)
        val tomTomGeocoder = TomTomReverseGeocoder(apiKeyProvider = tomTomKeyProvider)
        val poiRepo = TomTomSearchPoiRepository(
            apiKeyProvider = tomTomKeyProvider,
            fallback = HybridPoiRepository(enableOnlineNominatim = true),
            cacheFile = File(filesDir, "offline_poi_cache.json"),
        )

        controller = NavigationController(
            routingEngine = routingEngine,
            styleProvider = DefaultMapStyleProvider(),
            sessionRepository = AtomicFileSessionRepository(sessionFile),
            poiRepository = poiRepo,
            offlinePackManager = MapLibreOfflinePackManager(applicationContext),
            routingPackManager = routingPackManager,
            livePositioningEngine = liveGnssEngine,
            elevationProvider = ValhallaElevationProvider(),
            weatherProvider = OpenMeteoWeatherProvider(),
            crossingScheduleProvider = SwissOpenDataCrossingScheduleProvider(),
            trafficProvider = tomTomTraffic,
            reverseGeocode = { pt -> tomTomGeocoder.reverseGeocode(pt) },
            defaultMapTilerApiKey = BuildConfig.DEFAULT_MAPTILER_API_KEY,
            defaultTomTomApiKey = BuildConfig.DEFAULT_TOMTOM_API_KEY,
            onSpeakInstruction = { instruction -> speaker.speak(instruction) },
            onLogEvent = { event, extras -> telemetryLogger.logEvent(event, extras) },
            onRecordGnssTrace = { pos ->
                telemetryLogger.recordGnssTrace(pos, liveGnssEngine.currentUsedSatellites)
            },
            motionSmoother = RouteMotionSmoother(pipelineLatencySeconds = 0.45),
            imuMotionCueProvider = { liveGnssEngine.imuTracker.currentMotionCue },
            imuYawRateProvider = { liveGnssEngine.imuTracker.currentYawRateDegPerSec },
            simulator = SimulatedPositioningEngine(kinematics = nativeKinematics),
        )

        telemetryLogger.start { controller.telemetrySnapshot() }
        nativeCoreStatus = NativeCoreBridge.healthCheck()

        // Automatically switch map tiles to installed offline OpenFreeMap pack when offline
        appScope.launch {
            telemetryLogger.powerSnapshot
                .map { it.networkStatus.equals("OFFLINE", ignoreCase = true) }
                .distinctUntilChanged()
                .collect { isOffline ->
                    controller.setNetworkOffline(isOffline)
                }
        }

        // Automatically start/stop the Foreground Service as routes become active or cleared
        appScope.launch {
            controller.uiState
                .map { it.activeRoute != null }
                .distinctUntilChanged()
                .collect { hasRoute ->
                    NavigationForegroundService.syncWithRouteState(applicationContext, hasRoute)
                }
        }
    }
}
