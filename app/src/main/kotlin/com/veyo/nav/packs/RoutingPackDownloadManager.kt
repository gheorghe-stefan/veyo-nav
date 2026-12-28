package com.veyo.nav.packs

import android.content.Context
import com.google.gson.JsonParser
import com.veyo.nav.data.network.NetworkTrafficCategory
import com.veyo.nav.data.network.NetworkTrafficTracker
import com.veyo.nav.data.packs.EuropeanRegionCatalog
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.MultiPackRoutingPlanner
import com.veyo.nav.domain.model.PackDownloadState
import com.veyo.nav.domain.model.PackRoutePlan
import com.veyo.nav.domain.model.RegionPack
import com.veyo.nav.domain.model.RegionPackStatus
import com.veyo.nav.domain.port.IRoutingPackManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Android [IRoutingPackManager] that downloads, resumes, verifies (SHA-256 via `manifest.json`),
 * and deletes on-device Valhalla `.tar` routing tile packs published to GitHub Releases.
 */
class RoutingPackDownloadManager(
    context: Context,
    catalog: List<RegionPack> = EuropeanRegionCatalog.defaultPacks,
    private val baseUrl: String = DEFAULT_RELEASE_BASE_URL,
    private val onPacksChanged: () -> Unit = {},
) : IRoutingPackManager {

    private val appContext = context.applicationContext
    private val packsDir = File(appContext.filesDir, "routing_packs").apply { mkdirs() }
    private val routingCatalog: List<RegionPack> = catalog.filter { it.routingTarFileName != null }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val manifestCache = ConcurrentHashMap<String, ManifestEntry>()

    private val _routingPacks = MutableStateFlow(
        routingCatalog.map { pack -> RegionPackStatus(pack, initialPackState(pack)) },
    )
    override val routingPacks: StateFlow<List<RegionPackStatus>> = _routingPacks.asStateFlow()

    private data class ManifestEntry(
        val fileName: String,
        val sizeBytes: Long,
        val sha256: String?,
    )

    private fun initialPackState(pack: RegionPack): PackDownloadState {
        val fileName = pack.routingTarFileName ?: return PackDownloadState.NotInstalled
        val tarFile = File(packsDir, fileName)
        if (tarFile.exists() && tarFile.length() > MIN_VALID_TAR_BYTES) {
            return PackDownloadState.Installed(
                sizeBytes = tarFile.length(),
                updatedAtEpochMs = tarFile.lastModified(),
            )
        }
        val partFile = File(packsDir, "$fileName.part")
        if (partFile.exists() && partFile.length() > 0L) {
            val estTotal = ((pack.routingEstimatedSizeMb ?: pack.estimatedSizeMb) * 1_024L * 1_024L)
                .coerceAtLeast(1L)
            val pct = ((partFile.length() * 100L) / estTotal).toInt().coerceIn(0, 99)
            return PackDownloadState.Paused(pct)
        }
        return PackDownloadState.NotInstalled
    }

    override suspend fun downloadRoutingPack(packId: String) {
        val pack = routingCatalog.firstOrNull { it.id == packId } ?: return
        val fileName = pack.routingTarFileName ?: return

        activeJobs.remove(packId)?.cancel()
        val job = scope.launch {
            val tarFile = File(packsDir, fileName)
            val partFile = File(packsDir, "$fileName.part")
            var lastPct = currentPercentOf(packId)
            updateState(packId, PackDownloadState.Downloading(lastPct))

            try {
                val manifestEntry = fetchManifestEntry(packId)
                val downloadUrl = "$baseUrl/$fileName"
                var retriedAfter416 = false

                while (true) {
                    val existingLen = if (partFile.exists()) partFile.length() else 0L
                    val conn = openWithRedirects(downloadUrl, existingLen)
                    try {
                        val code = conn.responseCode
                        if (code == 416 && !retriedAfter416) {
                            retriedAfter416 = true
                            partFile.delete()
                            continue
                        }
                        if (code == 404) {
                            updateState(
                                packId,
                                PackDownloadState.Failed("Routing pack not yet published on server (404)"),
                            )
                            return@launch
                        }
                        if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
                            updateState(
                                packId,
                                PackDownloadState.Failed("Download failed (HTTP $code)"),
                            )
                            return@launch
                        }

                        val append = code == HttpURLConnection.HTTP_PARTIAL && existingLen > 0L
                        val startBytes = if (append) existingLen else 0L
                        val contentLen = conn.contentLengthLong
                        val estimatedTotal = (manifestEntry?.sizeBytes ?: 0L)
                            .takeIf { it > 0L }
                            ?: if (contentLen > 0L) {
                                startBytes + contentLen
                            } else {
                                (pack.routingEstimatedSizeMb ?: pack.estimatedSizeMb) * 1_024L * 1_024L
                            }

                        var downloadedBytes = startBytes
                        var sessionBytes = 0L
                        val buffer = ByteArray(64 * 1024)

                        FileOutputStream(partFile, append).use { out ->
                            conn.inputStream.use { input ->
                                while (true) {
                                    if (!isActive) {
                                        throw CancellationException("Download paused")
                                    }
                                    val read = input.read(buffer)
                                    if (read == -1) break
                                    out.write(buffer, 0, read)
                                    downloadedBytes += read
                                    sessionBytes += read
                                    if (estimatedTotal > 0L) {
                                        val pct = ((downloadedBytes * 100L) / estimatedTotal)
                                            .toInt()
                                            .coerceIn(0, 99)
                                        if (pct != lastPct) {
                                            lastPct = pct
                                            updateState(packId, PackDownloadState.Downloading(pct))
                                        }
                                    }
                                }
                                out.flush()
                            }
                        }

                        NetworkTrafficTracker.recordHttpExchange(
                            category = NetworkTrafficCategory.MAP,
                            urlString = downloadUrl,
                            requestBodyBytes = 0L,
                            responseBodyBytes = sessionBytes,
                        )
                        break
                    } finally {
                        conn.disconnect()
                    }
                }

                if (partFile.length() <= MIN_VALID_TAR_BYTES) {
                    updateState(
                        packId,
                        PackDownloadState.Failed("Downloaded file too small — tap Resume to retry"),
                    )
                    return@launch
                }

                val expectedSha = manifestEntry?.sha256?.takeIf { it.isNotBlank() }
                if (expectedSha != null) {
                    val actualSha = computeSha256(partFile)
                    if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                        partFile.delete()
                        updateState(
                            packId,
                            PackDownloadState.Failed("Checksum mismatch — tap Resume to retry"),
                        )
                        return@launch
                    }
                }

                onPacksChanged()
                if (tarFile.exists()) {
                    tarFile.delete()
                }
                if (!partFile.renameTo(tarFile)) {
                    partFile.copyTo(tarFile, overwrite = true)
                    partFile.delete()
                }
                updateState(
                    packId,
                    PackDownloadState.Installed(
                        sizeBytes = tarFile.length(),
                        updatedAtEpochMs = tarFile.lastModified(),
                    ),
                )
                onPacksChanged()
            } catch (cancel: CancellationException) {
                updateState(packId, PackDownloadState.Paused(lastPct))
                throw cancel
            } catch (err: Throwable) {
                updateState(
                    packId,
                    PackDownloadState.Failed(err.message ?: "Download error"),
                )
            } finally {
                activeJobs.remove(packId)
            }
        }
        activeJobs[packId] = job
    }

    override suspend fun pauseRoutingPack(packId: String) {
        activeJobs.remove(packId)?.cancel()
        val pct = currentPercentOf(packId)
        val cur = _routingPacks.value.firstOrNull { it.pack.id == packId }?.state
        if (cur is PackDownloadState.Downloading || cur is PackDownloadState.Paused) {
            updateState(packId, PackDownloadState.Paused(pct))
        }
    }

    override suspend fun resumeAllPausedRoutingPacks() {
        val ids = _routingPacks.value
            .filter { it.state is PackDownloadState.Paused || it.state is PackDownloadState.Failed }
            .map { it.pack.id }
        ids.forEach { downloadRoutingPack(it) }
    }

    override suspend fun deleteRoutingPack(packId: String) {
        val pack = routingCatalog.firstOrNull { it.id == packId } ?: return
        val fileName = pack.routingTarFileName ?: return
        activeJobs.remove(packId)?.cancel()
        onPacksChanged()
        File(packsDir, fileName).delete()
        File(packsDir, "$fileName.part").delete()
        updateState(packId, PackDownloadState.NotInstalled)
        onPacksChanged()
    }

    fun getInstalledTarFile(packId: String): File? {
        val fileName = routingCatalog.firstOrNull { it.id == packId }?.routingTarFileName ?: return null
        return File(packsDir, fileName).takeIf { it.exists() && it.length() > MIN_VALID_TAR_BYTES }
    }

    fun getAnyInstalledTarFile(): File? =
        _routingPacks.value
            .filter { it.state is PackDownloadState.Installed }
            .sortedBy { it.pack.routingEstimatedSizeMb ?: Long.MAX_VALUE }
            .firstNotNullOfOrNull { getInstalledTarFile(it.pack.id) }

    override fun isPointCoveredOffline(point: GeoPoint): Boolean =
        _routingPacks.value.any { status ->
            status.state is PackDownloadState.Installed && status.pack.bounds.contains(point)
        }

    fun planOfflineRoute(waypoints: List<GeoPoint>): PackRoutePlan {
        val installed = _routingPacks.value
            .filter { it.state is PackDownloadState.Installed && getInstalledTarFile(it.pack.id) != null }
            .map { it.pack }
        return MultiPackRoutingPlanner.plan(
            waypoints = waypoints,
            installedPacks = installed,
            allCatalogPacks = routingCatalog,
        )
    }

    override fun isRouteCoveredOffline(waypoints: List<GeoPoint>): Boolean =
        when (planOfflineRoute(waypoints)) {
            is PackRoutePlan.SinglePack, is PackRoutePlan.MultiPackChain -> true
            is PackRoutePlan.MissingPacks -> false
        }

    override fun findBestInstalledPackId(waypoints: List<GeoPoint>): String? =
        when (val plan = planOfflineRoute(waypoints)) {
            is PackRoutePlan.SinglePack -> plan.pack.id
            is PackRoutePlan.MultiPackChain -> plan.packs.firstOrNull()?.id
            is PackRoutePlan.MissingPacks -> null
        }

    override fun findSuggestedPackName(waypoints: List<GeoPoint>): String? {
        if (waypoints.isEmpty()) return null
        return when (val plan = planOfflineRoute(waypoints)) {
            is PackRoutePlan.MissingPacks -> plan.missingPackIds.firstOrNull()?.let { id ->
                routingCatalog.firstOrNull { it.id == id }?.name
            }
            else -> null
        } ?: _routingPacks.value
            .filter { status -> waypoints.all { wp -> status.pack.bounds.contains(wp) } }
            .minByOrNull { it.pack.routingEstimatedSizeMb ?: Long.MAX_VALUE }
            ?.pack
            ?.name
    }

    private fun fetchManifestEntry(packId: String): ManifestEntry? {
        manifestCache[packId]?.let { return it }
        return runCatching {
            val conn = openWithRedirects("$baseUrl/manifest.json", rangeStartBytes = 0L, readTimeoutMs = 4_000)
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val root = JsonParser.parseString(body).asJsonObject
                val packsArr = root.getAsJsonArray("packs") ?: return@runCatching null
                for (elem in packsArr) {
                    val obj = elem.asJsonObject
                    val id = obj.get("packId")?.asString ?: continue
                    val fileName = obj.get("fileName")?.asString ?: continue
                    val sizeBytes = obj.get("sizeBytes")?.asLong ?: 0L
                    val sha256 = obj.get("sha256")?.takeIf { !it.isJsonNull }?.asString
                    manifestCache[id] = ManifestEntry(fileName, sizeBytes, sha256)
                }
                manifestCache[packId]
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun openWithRedirects(
        initialUrl: String,
        rangeStartBytes: Long,
        connectTimeoutMs: Int = 8_000,
        readTimeoutMs: Int = 30_000,
    ): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("User-Agent", "VeyoNav/1.0.0")
                if (rangeStartBytes > 0L) {
                    setRequestProperty("Range", "bytes=$rangeStartBytes-")
                }
            }
            val code = conn.responseCode
            if (code in setOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirect without Location header (HTTP $code)")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects downloading routing pack")
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        file.inputStream().use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun currentPercentOf(packId: String): Int =
        when (val cur = _routingPacks.value.firstOrNull { it.pack.id == packId }?.state) {
            is PackDownloadState.Downloading -> cur.progressPercent
            is PackDownloadState.Paused -> cur.progressPercent
            else -> 0
        }

    private fun updateState(packId: String, newState: PackDownloadState) {
        _routingPacks.update { list ->
            list.map { item ->
                if (item.pack.id == packId) item.copy(state = newState) else item
            }
        }
    }

    companion object {
        const val DEFAULT_RELEASE_BASE_URL =
            "https://github.com/gheorghe-stefan/veyo-nav/releases/download/routing-tiles-v1"
        private const val MIN_VALID_TAR_BYTES = 100_000L
    }
}
