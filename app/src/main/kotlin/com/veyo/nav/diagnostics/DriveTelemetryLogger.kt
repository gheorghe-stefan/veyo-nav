package com.veyo.nav.diagnostics

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Process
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
    val logFileName: String = "",
    val lastDumpFileName: String? = null,
)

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
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val logDir: File = File(
        appContext.getExternalFilesDir(null) ?: appContext.filesDir,
        "drive_logs",
    ).apply { mkdirs() }

    private val sessionStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    private val logFile = File(logDir, "drive_$sessionStamp.jsonl")

    private val _powerSnapshot = MutableStateFlow(PowerDiagnosticsSnapshot(logFileName = logFile.name))
    val powerSnapshot: StateFlow<PowerDiagnosticsSnapshot> = _powerSnapshot.asStateFlow()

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
        if (samplerJob?.isActive == true) return
        logEvent("SESSION_START", mapOf("logFile" to logFile.name))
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
        logEvent("SESSION_STOP")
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
        // Pixel devices report microamps (positive when charging, negative when discharging)
        val currentMa = if (kotlin.math.abs(rawMicroAmps) > 10_000) rawMicroAmps / 1_000 else rawMicroAmps

        val runtime = Runtime.getRuntime()
        val heapUsedMb = ((runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)).toInt()
        val threadCount = Thread.getAllStackTraces().size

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
