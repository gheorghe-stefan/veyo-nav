package com.veyo.nav.data.traffic

import com.google.gson.JsonParser
import com.veyo.nav.data.network.NetworkTrafficCategory
import com.veyo.nav.data.network.NetworkTrafficTracker
import com.veyo.nav.domain.model.BoundingBox
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.OnRouteTrafficMatcher
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.TrafficHazardClassifier
import com.veyo.nav.domain.model.TrafficIncident
import com.veyo.nav.domain.model.TrafficSeverity
import com.veyo.nav.domain.port.ITrafficProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Live European [ITrafficProvider] backed by TomTom's Traffic Incident Details v5 API.
 *
 * Supports:
 * - **Full-route corridor scanning** (even 4+ hours / 500+ km ahead) by splitting the route into
 *   padded bounding boxes safely under TomTom's 10,000 km² per-request limit.
 * - **Persistent hazard visibility from km 0** (Road Closed, Accidents, Roadworks, Lane Closures,
 *   Ice, Fog, Rain, Wind, Flooding) alongside near-term & far-ahead traffic jams.
 * - **Zero-key / offline graceful degradation**: returns an empty list cleanly without throwing.
 */
class TomTomTrafficProvider(
    private val apiKeyProvider: () -> String?,
    private val pollIntervalMs: Long = 240_000L, // 4 min battery & quota friendly cadence
    private val maxRouteCrossTrackMeters: Double = 350.0,
) : ITrafficProvider {

    override fun observeAlongRoute(route: Route): Flow<List<TrafficIncident>> = flow {
        while (currentCoroutineContext().isActive) {
            emit(fetchAlongRoute(route))
            delay(pollIntervalMs)
        }
    }

    override fun observeInBounds(bounds: BoundingBox): Flow<List<TrafficIncident>> = flow {
        while (currentCoroutineContext().isActive) {
            emit(fetchInBounds(bounds))
            delay(pollIntervalMs)
        }
    }

    suspend fun fetchAlongRoute(route: Route): List<TrafficIncident> = withContext(Dispatchers.IO) {
        val key = apiKeyProvider()?.trim().orEmpty()
        if (key.isBlank() || route.geometry.size < 2) return@withContext emptyList()

        val chunks = RouteGeometry.corridorBoundingBoxes(route).take(MAX_CORRIDOR_TRAFFIC_BOXES)
        val rawById = LinkedHashMap<String, TrafficIncident>()

        // Fetch corridor bounding boxes in parallel batches of 5 so continental routes scan in ~2-3s
        // instead of 18+ seconds sequentially.
        for (batch in chunks.chunked(5)) {
            val batchResults = coroutineScope {
                batch.map { box -> async(Dispatchers.IO) { fetchInBounds(box) } }.awaitAll()
            }
            for (chunkIncidents in batchResults) {
                for (inc in chunkIncidents) {
                    rawById.putIfAbsent(inc.id, inc)
                }
            }
        }

        val projected = mutableListOf<TrafficIncident>()
        for (inc in rawById.values) {
            val alongTrack = OnRouteTrafficMatcher.matchAlongTrackMeters(route, inc)
            if (alongTrack != null) {
                val isFarTransientJam = !inc.isPersistentHazard && alongTrack > 120_000.0
                val finalDesc = if (isFarTransientJam && "(far ahead" !in inc.description) {
                    "${inc.description} (far ahead — may change)"
                } else {
                    inc.description
                }
                projected += inc.copy(
                    routeDistanceMeters = alongTrack,
                    description = finalDesc,
                )
            }
        }

        projected.sortedBy { it.routeDistanceMeters ?: Double.MAX_VALUE }
    }

    suspend fun fetchInBounds(bounds: BoundingBox): List<TrafficIncident> = withContext(Dispatchers.IO) {
        val key = apiKeyProvider()?.trim().orEmpty()
        if (key.isBlank()) return@withContext emptyList()

        val bbox = String.format(
            Locale.US,
            "%.5f,%.5f,%.5f,%.5f",
            bounds.southWest.longitude,
            bounds.southWest.latitude,
            bounds.northEast.longitude,
            bounds.northEast.latitude,
        )
        val fieldsEncoded = URLEncoder.encode(INCIDENT_FIELDS, "UTF-8")
        val keyEncoded = URLEncoder.encode(key, "UTF-8")
        val url = URL(
            "https://api.tomtom.com/traffic/services/5/incidentDetails" +
                "?key=$keyEncoded&bbox=$bbox&fields=$fieldsEncoded" +
                "&language=en-GB&timeValidityFilter=present",
        )

        runCatching {
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5_000
                readTimeout = 7_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "VeyoNav/1.0.0")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    NetworkTrafficTracker.recordHttpExchange(NetworkTrafficCategory.TRAFFIC, url.toString())
                    return@runCatching emptyList()
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                NetworkTrafficTracker.recordHttpExchange(
                    category = NetworkTrafficCategory.TRAFFIC,
                    urlString = url.toString(),
                    responseBodyBytes = body.toByteArray(Charsets.UTF_8).size.toLong(),
                )
                parseIncidentsResponse(body)
            } finally {
                conn.disconnect()
            }
        }.getOrElse { emptyList() }
    }

    internal fun parseIncidentsResponse(json: String): List<TrafficIncident> {
        val root = JsonParser.parseString(json).asJsonObject
        val array = root.getAsJsonArray("incidents") ?: return emptyList()
        val result = mutableListOf<TrafficIncident>()

        for (elem in array) {
            val obj = elem.asJsonObject
            val props = obj.getAsJsonObject("properties") ?: continue
            val geom = obj.getAsJsonObject("geometry") ?: continue
            val points = extractGeometryPoints(geom)
            if (points.isEmpty()) continue
            val location = points[points.size / 2]

            val id = props.get("id")?.asString?.takeIf { it.isNotBlank() } ?: continue
            val iconCategory = props.get("iconCategory")?.asInt ?: 0
            val magnitude = props.get("magnitudeOfDelay")?.asInt ?: 0
            val delaySec = props.get("delay")?.takeIf { !it.isJsonNull }?.asLong?.coerceAtLeast(0L) ?: 0L
            val lengthMeters = props.get("length")?.takeIf { !it.isJsonNull }?.asDouble?.coerceAtLeast(0.0) ?: 0.0
            val roadNumber = props.getAsJsonArray("roadNumbers")?.firstOrNull()?.asString?.takeIf { it.isNotBlank() }
            val fromStr = props.get("from")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
            val toStr = props.get("to")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
            val eventDesc = props.getAsJsonArray("events")
                ?.firstOrNull()
                ?.asJsonObject
                ?.get("description")
                ?.takeIf { !it.isJsonNull }
                ?.asString
                ?.takeIf { it.isNotBlank() }

            val (categoryLabel, isPersistent) = interpretIconCategory(iconCategory)
            val severity = mapSeverity(iconCategory, magnitude, delaySec)

            val headline = buildString {
                if (roadNumber != null) append("$roadNumber ")
                append(eventDesc ?: categoryLabel)
                when {
                    fromStr != null && toStr != null -> append(" ($fromStr → $toStr)")
                    fromStr != null -> append(" near $fromStr")
                }
                if (delaySec >= 60L) append(" (+${delaySec / 60L} min)")
            }

            val hazardKind = TrafficHazardClassifier.classify(
                iconCategory = iconCategory,
                severity = severity,
                categoryLabel = categoryLabel,
                description = headline,
            )

            result += TrafficIncident(
                id = "tt-$id",
                location = location,
                geometry = points,
                lengthMeters = lengthMeters,
                delaySeconds = delaySec,
                severity = severity,
                description = headline.trim(),
                categoryLabel = categoryLabel,
                isPersistentHazard = isPersistent,
                hazardKind = hazardKind,
            )
        }
        return result
    }

    private fun extractGeometryPoints(geom: com.google.gson.JsonObject): List<GeoPoint> {
        val type = geom.get("type")?.asString.orEmpty()
        val coords = geom.getAsJsonArray("coordinates") ?: return emptyList()
        return when (type) {
            "Point" -> {
                if (coords.size() < 2) return emptyList()
                listOf(GeoPoint(latitude = coords[1].asDouble, longitude = coords[0].asDouble))
            }
            "LineString" -> {
                val list = mutableListOf<GeoPoint>()
                for (i in 0 until coords.size()) {
                    val pt = coords[i].asJsonArray
                    if (pt.size() >= 2) {
                        list += GeoPoint(latitude = pt[1].asDouble, longitude = pt[0].asDouble)
                    }
                }
                list
            }
            else -> emptyList()
        }
    }

    private fun interpretIconCategory(code: Int): Pair<String, Boolean> = when (code) {
        1 -> "Accident" to true
        2 -> "Fog" to true
        3 -> "Dangerous Conditions" to true
        4 -> "Heavy Rain" to true
        5 -> "Ice" to true
        6 -> "Traffic Jam" to false
        7 -> "Lane Closed" to true
        8 -> "Road Closed" to true
        9 -> "Roadworks" to true
        10 -> "High Wind" to true
        11 -> "Flooding" to true
        14 -> "Broken Down Vehicle" to false
        else -> "Traffic Incident" to false
    }

    private fun mapSeverity(iconCategory: Int, magnitude: Int, delaySec: Long): TrafficSeverity = when {
        iconCategory == 8 -> TrafficSeverity.CLOSED
        magnitude >= 3 || delaySec >= 600L || iconCategory in setOf(1, 5, 11) -> TrafficSeverity.SEVERE
        magnitude == 2 || delaySec >= 180L || iconCategory in setOf(2, 3, 7, 9, 10) -> TrafficSeverity.MODERATE
        else -> TrafficSeverity.LOW
    }

    companion object {
        private const val MAX_CORRIDOR_TRAFFIC_BOXES = 18
        private const val INCIDENT_FIELDS =
            "{incidents{type,geometry{type,coordinates},properties{id,iconCategory,magnitudeOfDelay,events{description},from,to,length,delay,roadNumbers}}}"
    }
}
