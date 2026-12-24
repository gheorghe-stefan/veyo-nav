package com.veyo.nav.data.routing

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.domain.model.PolylineDecoder
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.RouteResult
import com.veyo.nav.domain.model.RouteStep
import com.veyo.nav.domain.model.VehicleType
import com.veyo.nav.domain.port.IRoutingEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToLong

/**
 * Online paved-road [IRoutingEngine] backed by a Valhalla HTTP endpoint (defaults to FOSSGIS's
 * public European Valhalla server). Supports car (`auto`) and campervan (`truck` with physical
 * height/width/length/weight constraints) plus up to 2 alternative routes.
 */
class ValhallaOnlineRoutingEngine(
    private val endpointUrl: String = DEFAULT_VALHALLA_ENDPOINT,
    private val connectTimeoutMs: Int = 6_000,
    private val readTimeoutMs: Int = 10_000,
) : IRoutingEngine {

    override suspend fun calculateRoutes(request: RouteRequest): RouteResult =
        withContext(Dispatchers.IO) {
            val payload = buildRequestPayload(request)
            val connection = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "VeyoNav/0.0.3")
            }

            try {
                OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload)
                    writer.flush()
                }
                val code = connection.responseCode
                if (code !in 200..299) {
                    val err = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    throw IllegalStateException("Valhalla HTTP $code: ${err.take(200)}")
                }
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                parseResponse(body, request.vehicleProfile.type)
            } finally {
                connection.disconnect()
            }
        }

    internal fun buildRequestPayload(request: RouteRequest): String {
        val root = JsonObject()
        val locations = JsonArray()
        request.waypoints.forEach { wp ->
            locations.add(
                JsonObject().apply {
                    addProperty("lat", wp.location.latitude)
                    addProperty("lon", wp.location.longitude)
                },
            )
        }
        root.add("locations", locations)

        val isCamper = request.vehicleProfile.type == VehicleType.CAMPER
        val costing = if (isCamper) "truck" else "auto"
        root.addProperty("costing", costing)

        val costingOpts = JsonObject()
        val profileOpts = JsonObject().apply {
            addProperty("use_ferry", if (request.allowFerries) 0.5 else 0.0)
            if (isCamper) {
                addProperty("height", request.vehicleProfile.heightMeters)
                addProperty("width", request.vehicleProfile.widthMeters)
                addProperty("length", request.vehicleProfile.lengthMeters)
                addProperty("weight", request.vehicleProfile.weightKg / 1_000.0)
            }
            request.vehicleProfile.maxSpeedKmh?.let { addProperty("top_speed", it) }
        }
        costingOpts.add(costing, profileOpts)
        root.add("costing_options", costingOpts)

        root.addProperty("units", "kilometers")
        if (request.maxAlternatives > 0) {
            root.addProperty("alternates", request.maxAlternatives)
        }
        return root.toString()
    }

    internal fun parseResponse(json: String, vehicleType: VehicleType): RouteResult {
        val root = JsonParser.parseString(json).asJsonObject
        val trip = root.getAsJsonObject("trip")
            ?: throw IllegalStateException("Missing 'trip' object in Valhalla response")

        val primary = parseTrip(
            trip = trip,
            id = "valhalla-primary",
            vehicleType = vehicleType,
            summaryPrefix = "Paved (${vehicleType.name.lowercase()})",
        )

        val alternatives = mutableListOf<Route>()
        val alternatesArray = root.getAsJsonArray("alternates")
        if (alternatesArray != null) {
            for (i in 0 until alternatesArray.size().coerceAtMost(RouteRequest.MAX_ALTERNATIVES)) {
                val altTrip = alternatesArray[i].asJsonObject.getAsJsonObject("trip") ?: continue
                alternatives += parseTrip(
                    trip = altTrip,
                    id = "valhalla-alt-${i + 1}",
                    vehicleType = vehicleType,
                    summaryPrefix = "Alternative ${i + 1}",
                )
            }
        }

        return RouteResult(primary = primary, alternatives = alternatives)
    }

    private fun parseTrip(
        trip: JsonObject,
        id: String,
        vehicleType: VehicleType,
        summaryPrefix: String,
    ): Route {
        val summaryObj = trip.getAsJsonObject("summary")
        val totalDistanceMeters = (summaryObj?.get("length")?.asDouble ?: 0.0) * 1_000.0
        val estimatedDurationSeconds = summaryObj?.get("time")?.asDouble?.roundToLong() ?: 0L

        val geometry = mutableListOf<GeoPoint>()
        val steps = mutableListOf<RouteStep>()
        var cumulativeMeters = 0.0

        val legs = trip.getAsJsonArray("legs") ?: JsonArray()
        for (legElem in legs) {
            val leg = legElem.asJsonObject
            val shape = leg.get("shape")?.asString.orEmpty()
            val decoded = PolylineDecoder.decode(shape, precision = 6)
            if (geometry.isNotEmpty() && decoded.isNotEmpty() && geometry.last() == decoded.first()) {
                geometry.addAll(decoded.drop(1))
            } else {
                geometry.addAll(decoded)
            }

            val maneuvers = leg.getAsJsonArray("maneuvers") ?: JsonArray()
            for (mElem in maneuvers) {
                val m = mElem.asJsonObject
                val lengthMeters = (m.get("length")?.asDouble ?: 0.0) * 1_000.0
                val timeSeconds = m.get("time")?.asDouble ?: 0.0
                val typeCode = m.get("type")?.asInt ?: 8
                val instruction = m.get("instruction")?.asString
                val streetName = m.getAsJsonArray("street_names")?.firstOrNull()?.asString
                val estimatedSpeedKmh = estimateSpeedLimitKmh(
                    lengthMeters = lengthMeters,
                    timeSeconds = timeSeconds,
                    vehicleType = vehicleType,
                )

                steps += RouteStep(
                    distanceFromStartMeters = cumulativeMeters,
                    lengthMeters = lengthMeters,
                    maneuver = mapValhallaManeuver(typeCode),
                    roadName = streetName,
                    instructionHint = instruction,
                    speedLimitKmh = estimatedSpeedKmh,
                )
                cumulativeMeters += lengthMeters
            }
        }

        require(geometry.size >= 2) { "Valhalla returned fewer than 2 geometry points" }

        return Route(
            id = id,
            geometry = geometry,
            totalDistanceMeters = totalDistanceMeters.coerceAtLeast(cumulativeMeters),
            estimatedDurationSeconds = estimatedDurationSeconds.coerceAtLeast(1L),
            steps = steps,
            summary = summaryPrefix,
        )
    }

    private fun estimateSpeedLimitKmh(
        lengthMeters: Double,
        timeSeconds: Double,
        vehicleType: VehicleType,
    ): Int {
        if (lengthMeters <= 5.0 || timeSeconds <= 0.5) return 30
        val avgKmh = (lengthMeters / timeSeconds) * 3.6
        val cap = if (vehicleType == VehicleType.CAMPER) 100 else 120
        return when {
            avgKmh >= 95.0 -> cap
            avgKmh >= 70.0 -> 80
            avgKmh >= 42.0 -> 50
            else -> 30
        }
    }

    private fun mapValhallaManeuver(code: Int): ManeuverType = when (code) {
        1, 2, 3 -> ManeuverType.DEPART
        4, 5, 6 -> ManeuverType.ARRIVE
        7, 8 -> ManeuverType.STRAIGHT
        9 -> ManeuverType.SLIGHT_RIGHT
        10 -> ManeuverType.RIGHT
        11 -> ManeuverType.SHARP_RIGHT
        12, 13 -> ManeuverType.UTURN
        14 -> ManeuverType.SHARP_LEFT
        15 -> ManeuverType.LEFT
        16 -> ManeuverType.SLIGHT_LEFT
        18, 20, 23 -> ManeuverType.KEEP_RIGHT
        19, 21, 24 -> ManeuverType.KEEP_LEFT
        25 -> ManeuverType.MERGE
        26 -> ManeuverType.ROUNDABOUT_ENTER
        27 -> ManeuverType.ROUNDABOUT_EXIT
        28 -> ManeuverType.FERRY_BOARD
        29 -> ManeuverType.FERRY_EXIT
        else -> ManeuverType.STRAIGHT
    }

    companion object {
        const val DEFAULT_VALHALLA_ENDPOINT = "https://valhalla1.openstreetmap.de/route"
    }
}
