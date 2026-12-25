package com.veyo.nav.data.environment

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.veyo.nav.data.network.NetworkTrafficCategory
import com.veyo.nav.data.network.NetworkTrafficTracker
import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteElevationProfile
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.WeatherSnapshot
import com.veyo.nav.domain.port.ICrossingScheduleProvider
import com.veyo.nav.domain.port.IElevationProvider
import com.veyo.nav.domain.port.IWeatherProvider
import com.veyo.nav.domain.port.NextCrossingDeparture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Queries Valhalla's `/height` endpoint (Skadi DEM) for route elevation & steep grade (%) sampling.
 * Degrades cleanly to `null` when offline so routing never fails.
 */
class ValhallaElevationProvider(
    private val endpointUrl: String = "https://valhalla1.openstreetmap.de/height",
    private val sampleCount: Int = 36,
) : IElevationProvider {

    override suspend fun fetchProfile(route: Route): RouteElevationProfile? =
        withContext(Dispatchers.IO) {
            if (route.geometry.size < 2) return@withContext null
            val totalLen = RouteGeometry.polylineLengthMeters(route.geometry)
            if (totalLen < 100.0) return@withContext null

            val tunnelSpans = route.dynamicCorridorItems
                .filter {
                    (it.type == CorridorItemType.TUNNEL || it.type == CorridorItemType.CAR_TRAIN) &&
                        it.lengthMeters >= 250.0
                }
                .map { item ->
                    val start = item.routeDistanceMeters.coerceIn(0.0, totalLen)
                    val end = (item.routeDistanceMeters + item.lengthMeters).coerceIn(start, totalLen)
                    start..end
                }

            val rawDistances = mutableListOf<Double>()
            for (i in 0 until sampleCount) {
                rawDistances += totalLen * i.toDouble() / (sampleCount - 1).toDouble()
            }
            // Include explicit portal boundary points so tunnel portal-to-portal interpolation is accurate
            for (span in tunnelSpans) {
                rawDistances += (span.start - 180.0).coerceIn(0.0, totalLen)
                rawDistances += (span.endInclusive + 180.0).coerceIn(0.0, totalLen)
            }
            val distances = rawDistances
                .sorted()
                .fold(mutableListOf<Double>()) { acc, d ->
                    if (acc.isEmpty() || d - acc.last() >= 40.0) acc += d
                    acc
                }
            val shape = JsonArray()
            distances.forEach { d ->
                val pt = RouteGeometry.sampleAlongRoute(route, d).location
                shape.add(
                    JsonObject().apply {
                        addProperty("lat", pt.latitude)
                        addProperty("lon", pt.longitude)
                    },
                )
            }
            val payload = JsonObject().apply {
                add("shape", shape)
                addProperty("range", false)
            }.toString()

            runCatching {
                val conn = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 4_000
                    readTimeout = 6_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("User-Agent", "VeyoNav/0.9.5")
                }
                try {
                    val reqBytes = payload.toByteArray(Charsets.UTF_8).size.toLong()
                    OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }
                    if (conn.responseCode !in 200..299) {
                        NetworkTrafficTracker.recordHttpExchange(NetworkTrafficCategory.OTHER, endpointUrl, reqBytes)
                        return@runCatching null
                    }
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    NetworkTrafficTracker.recordHttpExchange(
                        category = NetworkTrafficCategory.OTHER,
                        urlString = endpointUrl,
                        requestBodyBytes = reqBytes,
                        responseBodyBytes = body.toByteArray(Charsets.UTF_8).size.toLong(),
                    )
                    val heights = JsonParser.parseString(body).asJsonObject.getAsJsonArray("height")
                        ?: return@runCatching null
                    val altitudes = (0 until heights.size()).map { i ->
                        if (heights[i].isJsonNull) 0.0 else heights[i].asDouble
                    }
                    RouteElevationProfile.fromRawAltitudes(
                        distancesMeters = distances,
                        altitudesMeters = altitudes,
                        tunnelSpans = tunnelSpans,
                    )
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }
}

/**
 * Free, zero-API-key weather provider backed by Open-Meteo.
 */
class OpenMeteoWeatherProvider : IWeatherProvider {

    override suspend fun fetchWeather(location: GeoPoint): WeatherSnapshot? =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = URL(
                    "https://api.open-meteo.com/v1/forecast?" +
                        "latitude=${location.latitude}&longitude=${location.longitude}" +
                        "&current=temperature_2m,weather_code,wind_speed_10m",
                )
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 3_500
                    readTimeout = 4_500
                    setRequestProperty("User-Agent", "VeyoNav/0.9.5")
                }
                try {
                    if (conn.responseCode !in 200..299) {
                        NetworkTrafficTracker.recordHttpExchange(NetworkTrafficCategory.OTHER, url.toString())
                        return@runCatching null
                    }
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    NetworkTrafficTracker.recordHttpExchange(
                        category = NetworkTrafficCategory.OTHER,
                        urlString = url.toString(),
                        responseBodyBytes = body.toByteArray(Charsets.UTF_8).size.toLong(),
                    )
                    parseResponse(body)
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }

    internal fun parseResponse(json: String): WeatherSnapshot? {
        val current = JsonParser.parseString(json).asJsonObject.getAsJsonObject("current")
            ?: return null
        val temp = current.get("temperature_2m")?.asDouble ?: return null
        val wind = current.get("wind_speed_10m")?.asDouble ?: 0.0
        val code = current.get("weather_code")?.asInt ?: 0
        val (label, precip) = interpretWmoCode(code)
        return WeatherSnapshot(
            temperatureCelsius = temp,
            windSpeedKmh = wind,
            conditionLabel = label,
            isPrecipitation = precip,
        )
    }

    private fun interpretWmoCode(code: Int): Pair<String, Boolean> = when (code) {
        0 -> "Clear" to false
        1, 2, 3 -> "Cloudy" to false
        45, 48 -> "Fog" to false
        51, 53, 55, 61, 63, 65, 80, 81, 82 -> "Rain" to true
        71, 73, 75, 77, 85, 86 -> "Snow" to true
        95, 96, 99 -> "Storm" to true
        else -> "Mixed" to false
    }
}

/**
 * Live next-departure lookup for Swiss/Alpine car ferries & car trains via Switzerland's free
 * OpenData transport API (`transport.opendata.ch/v1/stationboard`, zero API key required).
 */
class SwissOpenDataCrossingScheduleProvider : ICrossingScheduleProvider {

    private val stationAliases = mapOf(
        "romanshorn" to "Romanshorn Autoquai",
        "friedrichshafen" to "Friedrichshafen Fähre",
        "beckenried" to "Beckenried (See)",
        "gersau" to "Gersau (See)",
        "klosters" to "Klosters Selfranga",
        "susch" to "Sagliains",
        "kandersteg" to "Kandersteg",
        "goppenstein" to "Goppenstein",
        "realp" to "Realp",
        "oberwald" to "Oberwald",
    )

    override suspend fun fetchNextDeparture(
        type: CorridorItemType,
        fromTerminal: String,
        toTerminal: String?,
    ): NextCrossingDeparture? = withContext(Dispatchers.IO) {
        val stationName = stationAliases[fromTerminal.trim().lowercase()] ?: fromTerminal.trim()
        if (stationName.isBlank()) return@withContext null

        runCatching {
            val encoded = URLEncoder.encode(stationName, "UTF-8")
            val url = URL("https://transport.opendata.ch/v1/stationboard?station=$encoded&limit=10")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3_500
                readTimeout = 4_500
                setRequestProperty("User-Agent", "VeyoNav/0.9.5")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    NetworkTrafficTracker.recordHttpExchange(NetworkTrafficCategory.OTHER, url.toString())
                    return@runCatching null
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                NetworkTrafficTracker.recordHttpExchange(
                    category = NetworkTrafficCategory.OTHER,
                    urlString = url.toString(),
                    responseBodyBytes = body.toByteArray(Charsets.UTF_8).size.toLong(),
                )
                parseStationboard(body, type, toTerminal)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    internal fun parseStationboard(
        json: String,
        type: CorridorItemType,
        toTerminal: String?,
    ): NextCrossingDeparture? {
        val board = JsonParser.parseString(json).asJsonObject.getAsJsonArray("stationboard")
            ?: return null
        val targetLower = toTerminal?.trim()?.lowercase()

        for (elem in board) {
            val entry = elem.asJsonObject
            val to = entry.get("to")?.asString.orEmpty()
            val category = entry.get("category")?.asString.orEmpty().uppercase()
            val number = entry.get("number")?.asString.orEmpty()
            val depIso = entry.getAsJsonObject("stop")?.get("departure")?.asString ?: continue

            val matchesDest = targetLower == null || to.lowercase().contains(targetLower)
            val matchesMode = when (type) {
                CorridorItemType.FERRY -> category == "FAE" || category == "BAT" || to.contains("Fähre", ignoreCase = true) || matchesDest
                CorridorItemType.CAR_TRAIN -> category == "ATZ" || matchesDest
                else -> matchesDest
            }
            if (!matchesDest || !matchesMode) continue

            // Extract HH:mm from ISO-8601 timestamp like "2026-12-26T09:22:00+0100"
            val hhmm = depIso.substringAfter("T", "").take(5)
            if (hhmm.length == 5) {
                return NextCrossingDeparture(
                    departureTimeLocal = hhmm,
                    destinationName = to,
                    lineLabel = "$category$number".takeIf { it.isNotBlank() },
                )
            }
        }
        return null
    }
}
