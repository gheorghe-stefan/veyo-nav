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
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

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
        arrivalEpochSeconds: Long,
        crossingName: String,
    ): NextCrossingDeparture? = withContext(Dispatchers.IO) {
        val arrivalZoned = Instant.ofEpochSecond(arrivalEpochSeconds).atZone(ZURICH_ZONE)

        if (type == CorridorItemType.CAR_TRAIN) {
            val combinedName = "$crossingName $fromTerminal ${toTerminal.orEmpty()}"
            evaluateCarTrainSchedule(combinedName, arrivalZoned)?.let { return@withContext it }
        }

        val stationName = stationAliases[fromTerminal.trim().lowercase()] ?: fromTerminal.trim()
        if (stationName.isBlank()) return@withContext null

        runCatching {
            val encoded = URLEncoder.encode(stationName, "UTF-8")
            val dtParam = URLEncoder.encode(arrivalZoned.format(OPENDATA_DT_FORMAT), "UTF-8")
            val url = URL("https://transport.opendata.ch/v1/stationboard?station=$encoded&datetime=$dtParam&limit=10")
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
                parseStationboard(body, type, toTerminal, arrivalEpochSeconds)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    /**
     * Evaluates ETA-aware timetable operating windows for major European Alpine/Channel car trains.
     * Official live HRDF car-shuttle feeds are not served by `transport.opendata.ch`, so this runs
     * deterministically both online and offline.
     */
    internal fun evaluateCarTrainSchedule(
        crossingName: String,
        arrivalZoned: ZonedDateTime,
    ): NextCrossingDeparture? {
        val lower = crossingName.lowercase()
        val dow = arrivalZoned.dayOfWeek
        val isWeekend = dow == DayOfWeek.FRIDAY || dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY
        val arrMin = arrivalZoned.hour * 60 + arrivalZoned.minute

        data class ShuttleSpec(
            val dest: String,
            val firstMin: Int,
            val lastMin: Int,
            val intervalMin: Int,
            val alwaysOpen24h: Boolean = false,
        )

        val spec = when {
            "vereina" in lower || "klosters" in lower || "sagliains" in lower -> {
                val month = arrivalZoned.monthValue
                val isWinter = month == 12 || month in 1..4
                ShuttleSpec(
                    dest = "Vereina Tunnel",
                    firstMin = 5 * 60 + 20,
                    lastMin = if (isWinter) 23 * 60 + 50 else 20 * 60 + 50,
                    intervalMin = 30,
                )
            }
            "lötschberg" in lower || "loetschberg" in lower || "kandersteg" in lower || "goppenstein" in lower -> {
                ShuttleSpec(
                    dest = "Lötschberg Tunnel",
                    firstMin = 5 * 60 + 50,
                    lastMin = if (isWeekend) 23 * 60 + 50 else 23 * 60 + 20,
                    intervalMin = 30,
                )
            }
            "furka" in lower || "realp" in lower || "oberwald" in lower -> {
                ShuttleSpec(
                    dest = "Furka Tunnel",
                    firstMin = 5 * 60 + 35,
                    lastMin = if (isWeekend) 22 * 60 + 5 else 21 * 60 + 5,
                    intervalMin = 30,
                )
            }
            "simplon" in lower || "brig-iselle" in lower || "iselle" in lower -> {
                ShuttleSpec(
                    dest = "Simplon Tunnel",
                    firstMin = 6 * 60,
                    lastMin = 21 * 60 + 30,
                    intervalMin = 90,
                )
            }
            "tauern" in lower || "mallnitz" in lower || "böckstein" in lower || "bockstein" in lower -> {
                ShuttleSpec(
                    dest = "Tauern Tunnel",
                    firstMin = 5 * 60 + 50,
                    lastMin = 23 * 60 + 20,
                    intervalMin = 60,
                )
            }
            "eurotunnel" in lower || "le shuttle" in lower || "channel tunnel" in lower -> {
                ShuttleSpec(
                    dest = "Channel Tunnel",
                    firstMin = 0,
                    lastMin = 23 * 60 + 59,
                    intervalMin = 30,
                    alwaysOpen24h = true,
                )
            }
            else -> return null
        }

        if (spec.alwaysOpen24h) {
            val rem = arrMin % spec.intervalMin
            val wait = if (rem == 0) 0 else spec.intervalMin - rem
            val nextMin = (arrMin + wait) % (24 * 60)
            return NextCrossingDeparture(
                departureTimeLocal = formatHHmm(nextMin),
                destinationName = spec.dest,
                lineLabel = "ATZ",
                waitMinutes = wait,
                isClosedAtArrival = false,
                scheduleNote = "24/7 Shuttle",
            )
        }

        return if (arrMin in spec.firstMin..spec.lastMin) {
            val slotsSinceFirst = (arrMin - spec.firstMin + spec.intervalMin - 1) / spec.intervalMin
            val nextMin = (spec.firstMin + slotsSinceFirst * spec.intervalMin).coerceAtMost(spec.lastMin)
            val waitMin = (nextMin - arrMin).coerceAtLeast(0)
            NextCrossingDeparture(
                departureTimeLocal = formatHHmm(nextMin),
                destinationName = spec.dest,
                lineLabel = "ATZ",
                waitMinutes = waitMin,
                isClosedAtArrival = false,
                scheduleNote = "Timetable ${formatHHmm(spec.firstMin)}–${formatHHmm(spec.lastMin)}",
            )
        } else {
            val waitMin = if (arrMin < spec.firstMin) {
                spec.firstMin - arrMin
            } else {
                (24 * 60 - arrMin) + spec.firstMin
            }
            val closed = waitMin > 60
            val firstStr = formatHHmm(spec.firstMin)
            NextCrossingDeparture(
                departureTimeLocal = firstStr,
                destinationName = spec.dest,
                lineLabel = "ATZ",
                waitMinutes = waitMin,
                isClosedAtArrival = closed,
                scheduleNote = if (closed) "Closed at ETA • next $firstStr" else "First train $firstStr",
            )
        }
    }

    internal fun parseStationboard(
        json: String,
        type: CorridorItemType,
        toTerminal: String?,
        arrivalEpochSeconds: Long = System.currentTimeMillis() / 1000L,
    ): NextCrossingDeparture? {
        val board = JsonParser.parseString(json).asJsonObject.getAsJsonArray("stationboard")
            ?: return null
        val targetLower = toTerminal?.trim()?.lowercase()

        for (elem in board) {
            val entry = elem.asJsonObject
            val to = entry.get("to")?.asString.orEmpty()
            val category = entry.get("category")?.asString.orEmpty().uppercase()
            val number = entry.get("number")?.asString.orEmpty()
            val stopObj = entry.getAsJsonObject("stop") ?: continue
            val depIso = stopObj.get("departure")?.asString ?: continue
            val depTs = stopObj.get("departureTimestamp")
                ?.takeIf { !it.isJsonNull && it.isJsonPrimitive }
                ?.asLong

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
                val waitMin = depTs?.let { ((it - arrivalEpochSeconds) / 60L).toInt().coerceAtLeast(0) }
                val closed = waitMin != null && waitMin > 120
                return NextCrossingDeparture(
                    departureTimeLocal = hhmm,
                    destinationName = to,
                    lineLabel = "$category$number".takeIf { it.isNotBlank() },
                    waitMinutes = waitMin,
                    isClosedAtArrival = closed,
                    scheduleNote = if (closed) "Closed at ETA • next $hhmm" else "Live",
                )
            }
        }
        return null
    }

    private fun formatHHmm(totalMinutes: Int): String {
        val norm = ((totalMinutes % (24 * 60)) + (24 * 60)) % (24 * 60)
        return "%02d:%02d".format(java.util.Locale.US, norm / 60, norm % 60)
    }

    companion object {
        private val ZURICH_ZONE: ZoneId = ZoneId.of("Europe/Zurich")
        private val OPENDATA_DT_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    }
}
