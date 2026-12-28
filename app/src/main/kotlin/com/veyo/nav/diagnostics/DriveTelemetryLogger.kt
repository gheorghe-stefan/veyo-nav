package com.veyo.nav.diagnostics

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Process
import com.veyo.nav.data.network.NetworkTrafficTracker
import com.veyo.nav.domain.model.DriveTraceCsvCodec
import com.veyo.nav.domain.model.FusedPosition
import com.veyo.nav.domain.model.RouteGeometry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PowerDiagnosticsSnapshot(
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val chargeSource: String = "NONE",
    val currentMa: Int = 0,
    val temperatureC: Double = 0.0,
    val voltageMv: Int = 0,
    val threadCount: Int = 0,
    val heapUsedMb: Int = 0,
    val cpuElapsedMs: Long = 0L,
    val trafficTxBytes: Long = 0L,
    val trafficRxBytes: Long = 0L,
    val mapTxBytes: Long = 0L,
    val mapRxBytes: Long = 0L,
    val otherTxBytes: Long = 0L,
    val otherRxBytes: Long = 0L,
    val networkStatus: String = "UNKNOWN",
    val logFileName: String = "",
    val lastDumpFileName: String? = null,
) {
    val totalTxBytes: Long get() = trafficTxBytes + mapTxBytes + otherTxBytes
    val totalRxBytes: Long get() = trafficRxBytes + mapRxBytes + otherRxBytes
}

/**
 * Low-overhead drive telemetry, battery/power current, and thread-dump logger for real road tests.
 * Writes JSONL logs and thread dumps into `Android/data/com.veyo.nav/files/drive_logs/`
 * so they can be pulled directly via `adb pull` without root.
 */
class DriveTelemetryLogger(
    context: Context,
    private val sampleIntervalMs: Long = 10_000L,
) {
    private val appContext = context.applicationContext
    private val batteryManager = appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    private val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val logDir: File = File(
        appContext.getExternalFilesDir(null) ?: appContext.filesDir,
        "drive_logs",
    ).apply { mkdirs() }

    private val sessionStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    private val logFile = File(logDir, "drive_$sessionStamp.jsonl")
    private val traceFile = File(logDir, "trace_$sessionStamp.csv")
    private var traceInitialized = false
    private var lastTracePosition: FusedPosition? = null
    private var lastTraceSats: Int = -1

    private val _powerSnapshot = MutableStateFlow(PowerDiagnosticsSnapshot(logFileName = logFile.name))
    val powerSnapshot: StateFlow<PowerDiagnosticsSnapshot> = _powerSnapshot.asStateFlow()

    private val uid = Process.myUid()
    @Volatile
    private var baselineUidTxBytes: Long = TrafficStats.getUidTxBytes(uid).takeIf { it >= 0L } ?: 0L
    @Volatile
    private var baselineUidRxBytes: Long = TrafficStats.getUidRxBytes(uid).takeIf { it >= 0L } ?: 0L
    @Volatile
    private var lastLoggedNetworkState: String? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private var samplerJob: Job? = null
    private var lastAutoDrainDumpMs: Long = 0L
    private var telemetryProvider: () -> Map<String, Any?> = { emptyMap() }

    fun installCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val crashFile = File(logDir, "crash_${System.currentTimeMillis()}.txt")
                crashFile.writeText(
                    buildString {
                        appendLine("Veyo Uncaught Crash at ${Date()}")
                        appendLine("Thread: ${thread.name} (state=${thread.state})")
                        appendLine(throwable.stackTraceToString())
                        appendLine()
                        appendLine("=== ALL THREADS ===")
                        append(formatAllThreadsDump())
                    },
                )
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun start(navTelemetryProvider: () -> Map<String, Any?>) {
        telemetryProvider = navTelemetryProvider
        registerNetworkMonitor()
        if (samplerJob?.isActive == true) return
        val netDesc = currentNetworkDescriptor()
        lastLoggedNetworkState = netDesc.label
        _powerSnapshot.value = _powerSnapshot.value.copy(networkStatus = netDesc.label)
        logEvent(
            "SESSION_START",
            mapOf(
                "logFile" to logFile.name,
                "netStatus" to netDesc.status,
                "netTransport" to netDesc.label,
                "netValidated" to netDesc.validated,
                "netMetered" to netDesc.metered,
            ),
        )
        samplerJob = scope.launch {
            while (isActive) {
                sampleAndRecord()
                delay(sampleIntervalMs)
            }
        }
    }

    fun stop() {
        samplerJob?.cancel()
        samplerJob = null
        networkCallback?.let { cb ->
            runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
        logEvent("SESSION_STOP")
    }

    /**
     * Resets session upload/download counters (Traffic, Map, Other, Total) to zero immediately.
     */
    fun resetNetworkCounters() {
        NetworkTrafficTracker.reset()
        baselineUidTxBytes = TrafficStats.getUidTxBytes(uid).takeIf { it >= 0L } ?: 0L
        baselineUidRxBytes = TrafficStats.getUidRxBytes(uid).takeIf { it >= 0L } ?: 0L
        _powerSnapshot.value = capturePowerSnapshot()
        logEvent("NET_COUNTERS_RESET")
    }

    private data class NetworkDescriptor(
        val status: String,
        val label: String,
        val validated: Boolean,
        val metered: Boolean,
    )

    private fun currentNetworkDescriptor(): NetworkDescriptor {
        val cm = connectivityManager ?: return NetworkDescriptor("UNKNOWN", "UNKNOWN", false, false)
        val caps = runCatching { cm.getNetworkCapabilities(cm.activeNetwork) }.getOrNull()
        return describeCapabilities(caps)
    }

    private fun describeCapabilities(caps: NetworkCapabilities?): NetworkDescriptor {
        if (caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            return NetworkDescriptor(status = "OFFLINE", label = "OFFLINE", validated = false, metered = false)
        }
        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WIFI"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) -> "BLUETOOTH"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "CELLULAR"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ETHERNET"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "OTHER"
        }
        val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        return NetworkDescriptor(
            status = "ONLINE",
            label = transport,
            validated = validated,
            metered = metered,
        )
    }

    private fun registerNetworkMonitor() {
        if (networkCallback != null) return
        val cm = connectivityManager ?: return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                reportNetworkTransition(describeCapabilities(runCatching { cm.getNetworkCapabilities(network) }.getOrNull()))
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                reportNetworkTransition(describeCapabilities(networkCapabilities))
            }

            override fun onLost(network: Network) {
                reportNetworkTransition(currentNetworkDescriptor())
            }
        }
        runCatching {
            cm.registerDefaultNetworkCallback(cb)
            networkCallback = cb
        }
    }

    private fun reportNetworkTransition(desc: NetworkDescriptor) {
        val prev = lastLoggedNetworkState
        if (prev == desc.label) return
        lastLoggedNetworkState = desc.label
        _powerSnapshot.value = _powerSnapshot.value.copy(networkStatus = desc.label)
        logEvent(
            "NET_STATE_CHANGED",
            mapOf(
                "from" to (prev ?: "UNKNOWN"),
                "status" to desc.status,
                "transport" to desc.label,
                "validated" to desc.validated,
                "metered" to desc.metered,
            ),
        )
    }

    fun logEvent(event: String, extras: Map<String, Any?> = emptyMap()) {
        scope.launch {
            val snap = capturePowerSnapshot()
            val payload = LinkedHashMap<String, Any?>()
            payload["ts"] = System.currentTimeMillis()
            payload["event"] = event
            payload["battPct"] = snap.batteryPercent
            payload["charging"] = snap.isCharging
            payload["chargeSrc"] = snap.chargeSource
            payload["currentMa"] = snap.currentMa
            payload["tempC"] = snap.temperatureC
            payload["heapMb"] = snap.heapUsedMb
            payload["threads"] = snap.threadCount
            payload["cpuMs"] = snap.cpuElapsedMs
            payload.putAll(extras)
            appendJsonLine(payload)
        }
    }

    /**
     * Records a compact (~55 byte) CSV row to a separate rolling `trace_*.csv` file ONLY during
     * active live drives. Deduplicates stationary points and retains only the 5 most recent drives.
     */
    fun recordGnssTrace(position: FusedPosition, satellitesUsed: Int = -1) {
        val prev = lastTracePosition
        if (prev != null &&
            position.speedMps < 0.8 &&
            prev.source == position.source &&
            lastTraceSats == satellitesUsed &&
            RouteGeometry.distanceMeters(prev.location, position.location) < 3.0
        ) {
            return
        }
        lastTracePosition = position
        lastTraceSats = satellitesUsed
        scope.launch {
            runCatching {
                if (!traceInitialized) {
                    traceInitialized = true
                    val existing = logDir.listFiles { f ->
                        f.isFile && f.name.startsWith("trace_") && f.name.endsWith(".csv")
                    }?.sortedByDescending { it.lastModified() }.orEmpty()
                    existing.drop(4).forEach { old -> runCatching { old.delete() } }
                    if (!traceFile.exists()) {
                        traceFile.appendText("${DriveTraceCsvCodec.HEADER}\n")
                    }
                }
                traceFile.appendText("${DriveTraceCsvCodec.formatRow(position, satellitesUsed)}\n")
            }
        }
    }

    fun dumpThreadsNow(reason: String = "manual"): String {
        val fileName = "threads_${System.currentTimeMillis()}_$reason.txt"
        scope.launch {
            runCatching {
                val snap = capturePowerSnapshot()
                val file = File(logDir, fileName)
                file.writeText(
                    buildString {
                        appendLine("Veyo Thread & Power Dump ($reason) at ${Date()}")
                        appendLine("Battery: ${snap.batteryPercent}% charging=${snap.isCharging} (${snap.chargeSource}) current=${snap.currentMa}mA temp=${snap.temperatureC}C voltage=${snap.voltageMv}mV")
                        appendLine("Process: cpuMs=${snap.cpuElapsedMs} heapMb=${snap.heapUsedMb} threads=${snap.threadCount}")
                        appendLine()
                        append(formatAllThreadsDump())
                    },
                )
                _powerSnapshot.value = snap.copy(lastDumpFileName = fileName)
            }
        }
        return fileName
    }

    private fun sampleAndRecord() {
        val snap = capturePowerSnapshot()
        _powerSnapshot.value = snap

        val navData = runCatching { telemetryProvider() }.getOrElse { emptyMap() }
        val payload = LinkedHashMap<String, Any?>()
        payload["ts"] = System.currentTimeMillis()
        payload["event"] = "TELEMETRY"
        payload["battPct"] = snap.batteryPercent
        payload["charging"] = snap.isCharging
        payload["chargeSrc"] = snap.chargeSource
        payload["currentMa"] = snap.currentMa
        payload["tempC"] = snap.temperatureC
        payload["voltageMv"] = snap.voltageMv
        payload["threads"] = snap.threadCount
        payload["heapMb"] = snap.heapUsedMb
        payload["cpuMs"] = snap.cpuElapsedMs
        payload["netTxKb"] = snap.totalTxBytes / 1024L
        payload["netRxKb"] = snap.totalRxBytes / 1024L
        payload["netTrafficRxKb"] = snap.trafficRxBytes / 1024L
        payload["netMapRxKb"] = snap.mapRxBytes / 1024L
        payload["netOtherRxKb"] = snap.otherRxBytes / 1024L
        payload["netConn"] = snap.networkStatus
        payload.putAll(navData)
        appendJsonLine(payload)

        // Automatically capture a thread dump if net battery drain > 150 mA while plugged into USB/AC!
        val now = System.currentTimeMillis()
        if (snap.isCharging && snap.currentMa < -150 && (now - lastAutoDrainDumpMs) > 120_000L) {
            lastAutoDrainDumpMs = now
            dumpThreadsNow("charging_drain")
        }
    }

    private fun capturePowerSnapshot(): PowerDiagnosticsSnapshot {
        val intent = runCatching {
            appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()

        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        val battPct = if (level >= 0) (level * 100) / scale else 0

        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL ||
            plugged != 0
        val chargeSource = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "WIRELESS"
            else -> "NONE"
        }
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0

        val rawMicroAmps = runCatching {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
        }.getOrDefault(0)
        // Android devices typically report microamps (positive when charging, negative when discharging)
        val currentMa = if (kotlin.math.abs(rawMicroAmps) > 10_000) rawMicroAmps / 1_000 else rawMicroAmps

        val runtime = Runtime.getRuntime()
        val heapUsedMb = ((runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)).toInt()
        val threadCount = Thread.getAllStackTraces().size

        val uidTxDelta = (TrafficStats.getUidTxBytes(uid).takeIf { it >= 0L } ?: baselineUidTxBytes)
            .let { (it - baselineUidTxBytes).coerceAtLeast(0L) }
        val uidRxDelta = (TrafficStats.getUidRxBytes(uid).takeIf { it >= 0L } ?: baselineUidRxBytes)
            .let { (it - baselineUidRxBytes).coerceAtLeast(0L) }
        val tracked = NetworkTrafficTracker.snapshot()
        val mapTxBytes = (uidTxDelta - tracked.trafficTxBytes - tracked.otherTxBytes).coerceAtLeast(0L)
        val mapRxBytes = (uidRxDelta - tracked.trafficRxBytes - tracked.otherRxBytes).coerceAtLeast(0L)
        val netLabel = currentNetworkDescriptor().label

        return PowerDiagnosticsSnapshot(
            batteryPercent = battPct,
            isCharging = isCharging,
            chargeSource = chargeSource,
            currentMa = currentMa,
            temperatureC = tempTenths / 10.0,
            voltageMv = voltageMv,
            threadCount = threadCount,
            heapUsedMb = heapUsedMb,
            cpuElapsedMs = Process.getElapsedCpuTime(),
            trafficTxBytes = tracked.trafficTxBytes,
            trafficRxBytes = tracked.trafficRxBytes,
            mapTxBytes = mapTxBytes,
            mapRxBytes = mapRxBytes,
            otherTxBytes = tracked.otherTxBytes,
            otherRxBytes = tracked.otherRxBytes,
            networkStatus = netLabel,
            logFileName = logFile.name,
            lastDumpFileName = _powerSnapshot.value.lastDumpFileName,
        )
    }

    private fun formatAllThreadsDump(): String {
        val traces = Thread.getAllStackTraces()
        val stateCounts = traces.keys.groupingBy { it.state }.eachCount()
        return buildString {
            appendLine("Summary: total=${traces.size} states=$stateCounts")
            traces.entries
                .sortedBy { it.key.name }
                .forEach { (thread, frames) ->
                    appendLine("--- ${thread.name} [${thread.state}] prio=${thread.priority} ---")
                    frames.take(12).forEach { frame ->
                        appendLine("    at $frame")
                    }
                }
        }
    }

    @Synchronized
    private fun appendJsonLine(map: Map<String, Any?>) {
        runCatching {
            val json = map.entries.joinToString(prefix = "{", postfix = "}") { (k, v) ->
                val valueStr = when (v) {
                    null -> "null"
                    is Number, is Boolean -> v.toString()
                    else -> "\"${v.toString().replace("\\", "\\\\").replace("\"", "\\\"")}\""
                }
                "\"$k\":$valueStr"
            }
            logFile.appendText("$json\n")
        }
    }
}
