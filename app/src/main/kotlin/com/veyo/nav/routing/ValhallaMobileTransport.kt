package com.veyo.nav.routing

import android.content.Context
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.valhalla.valhalla.Valhalla
import com.veyo.nav.data.routing.ValhallaTransport
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.PackRoutePlan
import com.veyo.nav.domain.model.PolylineDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * On-device native [ValhallaTransport] backed by `io.github.rallista:valhalla-mobile` (Valhalla 3.9.2).
 * Caches a single mmap'd [Valhalla] actor per active `.tar` extract and safely invalidates it
 * whenever a routing pack is updated or deleted.
 */
class ValhallaMobileTransport(
    context: Context,
    private val resolveTarForWaypoints: (List<GeoPoint>) -> File?,
    private val resolveAnyInstalledTar: () -> File?,
    private val planRoutePacks: ((List<GeoPoint>) -> PackRoutePlan)? = null,
    private val resolveTarForPackId: ((String) -> File?)? = null,
) : ValhallaTransport {

    private val appContext = context.applicationContext
    private val lock = Any()
    private val actorMutex = Mutex()
    private var cachedTarPath: String? = null
    private var cachedTarModified: Long = 0L
    private var cachedActor: Valhalla? = null

    override val isOffline: Boolean = true

    override suspend fun route(requestJson: String): String =
        withContext(Dispatchers.IO) {
            actorMutex.withLock {
                val points = parseLocationPoints(requestJson)
                val plan = planRoutePacks?.invoke(points)
                if (plan is PackRoutePlan.MultiPackChain && resolveTarForPackId != null) {
                    return@withLock routeMultiPackChain(requestJson, points, plan, resolveTarForPackId)
                }
                val tarFile = when (plan) {
                    is PackRoutePlan.SinglePack -> resolveTarForPackId?.invoke(plan.pack.id)
                    else -> null
                } ?: resolveTarForWaypoints(points)
                    ?: throw IllegalStateException("No installed offline routing pack covers requested waypoints")
                val actor = getOrOpenActor(tarFile)
                actor.routeRaw(requestJson)
            }
        }

    private fun routeMultiPackChain(
        baseRequestJson: String,
        waypoints: List<GeoPoint>,
        chain: PackRoutePlan.MultiPackChain,
        tarByPackId: (String) -> File?,
    ): String {
        val baseReq = JsonParser.parseString(baseRequestJson).asJsonObject
        val stitchedPoints = mutableListOf<GeoPoint>()
        val stitchedLegs = JsonArray()
        var totalLengthKm = 0.0
        var totalTimeSec = 0.0

        val nodes = buildList {
            add(waypoints.first())
            addAll(chain.bridgePoints)
            add(waypoints.last())
        }
        for (i in chain.packs.indices) {
            val pack = chain.packs[i]
            val tarFile = tarByPackId(pack.id)
                ?: throw IllegalStateException("Missing .tar for chained pack ${pack.id}")
            val legStart = nodes[i]
            val legEnd = nodes[i + 1]
            val legReq = baseReq.deepCopy()
            val locArr = JsonArray().apply {
                add(JsonObject().apply {
                    addProperty("lat", legStart.latitude)
                    addProperty("lon", legStart.longitude)
                })
                add(JsonObject().apply {
                    addProperty("lat", legEnd.latitude)
                    addProperty("lon", legEnd.longitude)
                })
            }
            legReq.add("locations", locArr)
            legReq.remove("alternates")

            val actor = getOrOpenActor(tarFile)
            val legJson = actor.routeRaw(legReq.toString())
            val legTrip = JsonParser.parseString(legJson).asJsonObject.getAsJsonObject("trip")
                ?: throw IllegalStateException("Invalid Valhalla response on chained pack ${pack.id}")
            val summary = legTrip.getAsJsonObject("summary")
            totalLengthKm += summary?.get("length")?.asDouble ?: 0.0
            totalTimeSec += summary?.get("time")?.asDouble ?: 0.0

            val legsArr = legTrip.getAsJsonArray("legs")
            legsArr?.forEach { legElem ->
                val legObj = legElem.asJsonObject
                stitchedLegs.add(legObj)
                val shape = legObj.get("shape")?.asString
                if (!shape.isNullOrEmpty()) {
                    val decoded = PolylineDecoder.decode(shape, precision = 6)
                    if (stitchedPoints.isEmpty()) {
                        stitchedPoints.addAll(decoded)
                    } else if (decoded.isNotEmpty()) {
                        stitchedPoints.addAll(decoded.drop(1))
                    }
                }
            }
        }

        val combinedSummary = JsonObject().apply {
            addProperty("length", totalLengthKm)
            addProperty("time", totalTimeSec)
        }
        val combinedTrip = JsonObject().apply {
            add("legs", stitchedLegs)
            add("summary", combinedSummary)
            addProperty("status", 0)
            addProperty("status_message", "Found route between points (multi-pack offline)")
            addProperty("units", "kilometers")
        }
        return JsonObject().apply { add("trip", combinedTrip) }.toString()
    }

    override suspend fun traceAttributes(requestJson: String): String =
        withContext(Dispatchers.IO) {
            actorMutex.withLock {
                val actor = synchronized(lock) { cachedActor } ?: run {
                    val points = parseTracePoints(requestJson)
                    val tarFile = resolveTarForWaypoints(points)
                        ?: resolveAnyInstalledTar()
                        ?: throw IllegalStateException("No installed offline routing pack available for trace_attributes")
                    getOrOpenActor(tarFile)
                }
                actor.traceAttributesRaw(requestJson)
            }
        }

    fun invalidateCache() {
        synchronized(lock) {
            runCatching { cachedActor?.close() }
            cachedActor = null
            cachedTarPath = null
            cachedTarModified = 0L
        }
    }

    private fun getOrOpenActor(tarFile: File): Valhalla {
        synchronized(lock) {
            val path = tarFile.absolutePath
            val modified = tarFile.lastModified()
            val existing = cachedActor
            if (existing != null && cachedTarPath == path && cachedTarModified == modified) {
                return existing
            }
            runCatching { existing?.close() }
            cachedActor = null
            cachedTarPath = null
            cachedTarModified = 0L

            val configFile = writeActiveConfig(path)
            val actor = Valhalla(configFile.absolutePath)
            cachedActor = actor
            cachedTarPath = path
            cachedTarModified = modified
            return actor
        }
    }

    private fun writeActiveConfig(tileExtractTarPath: String): File {
        val defaultJsonText = Valhalla::class.java
            .getResourceAsStream("/com/valhalla/valhalla/default.json")
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            ?: error("Bundled /com/valhalla/valhalla/default.json not found in valhalla-mobile AAR")
        val root = JsonParser.parseString(defaultJsonText).asJsonObject
        val mjolnir = root.getAsJsonObject("mjolnir") ?: JsonObject().also { root.add("mjolnir", it) }
        mjolnir.addProperty("tile_extract", tileExtractTarPath)
        val serviceLimits = root.getAsJsonObject("service_limits")
            ?: JsonObject().also { root.add("service_limits", it) }
        val traceLimits = serviceLimits.getAsJsonObject("trace")
            ?: JsonObject().also { serviceLimits.add("trace", it) }
        traceLimits.addProperty("max_distance", 5_000_000.0)
        traceLimits.addProperty("max_shape", 200_000)
        val configFile = File(appContext.filesDir, "valhalla_active_config.json")
        configFile.writeText(root.toString(), Charsets.UTF_8)
        return configFile
    }

    private fun parseLocationPoints(requestJson: String): List<GeoPoint> {
        val root = JsonParser.parseString(requestJson).asJsonObject
        val locations = root.getAsJsonArray("locations") ?: return emptyList()
        return locations.mapNotNull { elem ->
            val obj = elem.asJsonObject
            val lat = obj.get("lat")?.asDouble ?: return@mapNotNull null
            val lon = obj.get("lon")?.asDouble ?: return@mapNotNull null
            GeoPoint(lat, lon)
        }
    }

    private fun parseTracePoints(requestJson: String): List<GeoPoint> {
        val root = JsonParser.parseString(requestJson).asJsonObject
        val shape = root.get("encoded_polyline")?.asString ?: return emptyList()
        val decoded = runCatching { PolylineDecoder.decode(shape, precision = 6) }.getOrNull().orEmpty()
        return when {
            decoded.size >= 2 -> listOf(decoded.first(), decoded.last())
            else -> decoded
        }
    }
}
