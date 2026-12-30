package com.veyo.nav.data.session

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.veyo.nav.domain.model.BadgeId
import com.veyo.nav.domain.model.BadgeUnlockEvent
import com.veyo.nav.domain.model.DriverLogbook
import com.veyo.nav.domain.model.DriverShareCodeGenerator
import com.veyo.nav.domain.model.PassCrossingRecord
import com.veyo.nav.domain.model.ProfileStatsBucket
import com.veyo.nav.domain.model.VehicleType

/**
 * Pure JSON codec for [DriverLogbook] used both for local atomic file storage
 * (`driver_logbook.json`) and for embedding inside clipboard settings backups.
 */
object DriverLogbookCodec {
    const val FORMAT_ID = "veyo-logbook-v1"

    private val prettyGson = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()

    fun encodeToString(logbook: DriverLogbook): String = prettyGson.toJson(toJsonObject(logbook))

    fun decodeFromString(rawJson: String?): DriverLogbook? {
        val trimmed = rawJson?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val obj = runCatching {
            val parsed = JsonParser.parseString(trimmed)
            if (parsed.isJsonObject) parsed.asJsonObject else null
        }.getOrNull() ?: return null
        // Support both standalone logbook JSON and full settings JSON containing "driverLogbook"
        val logbookObj = obj.get("driverLogbook")?.takeIf { it.isJsonObject }?.asJsonObject ?: obj
        return fromJsonObject(logbookObj)
    }

    fun toJsonObject(logbook: DriverLogbook): JsonObject = JsonObject().apply {
        addProperty("format", FORMAT_ID)
        addProperty("shareCode", logbook.shareCode)
        addProperty("updatedAtEpochMs", logbook.updatedAtEpochMs)

        val devicesObj = JsonObject()
        logbook.deviceBuckets.toSortedMap().forEach { (devCode, perVehicle) ->
            val vehObj = JsonObject()
            perVehicle.forEach { (vt, bucket) ->
                vehObj.add(vt.name, encodeBucket(bucket))
            }
            devicesObj.add(devCode, vehObj)
        }
        add("deviceBuckets", devicesObj)

        val passesArr = JsonArray()
        logbook.passCrossings.values
            .sortedByDescending { it.altitudeMeters }
            .forEach { rec ->
                passesArr.add(
                    JsonObject().apply {
                        addProperty("passId", rec.passId)
                        addProperty("passName", rec.passName)
                        addProperty("altitudeMeters", rec.altitudeMeters)
                        addProperty("countryCode", rec.countryCode)
                        addProperty("firstCrossedEpochMs", rec.firstCrossedEpochMs)
                        addProperty("lastCrossedEpochMs", rec.lastCrossedEpochMs)
                        addProperty("crossingCount", rec.crossingCount)
                        val byVehObj = JsonObject()
                        rec.countByVehicle.forEach { (vt, cnt) -> byVehObj.addProperty(vt.name, cnt) }
                        add("countByVehicle", byVehObj)
                    },
                )
            }
        add("passCrossings", passesArr)

        val eventsArr = JsonArray()
        logbook.badgeEvents.forEach { ev ->
            eventsArr.add(
                JsonObject().apply {
                    addProperty("id", ev.id)
                    addProperty("badgeId", ev.badgeId.name)
                    addProperty("timestampEpochMs", ev.timestampEpochMs)
                    ev.latitude?.let { addProperty("latitude", it) }
                    ev.longitude?.let { addProperty("longitude", it) }
                    addProperty("placeLabel", ev.placeLabel)
                    addProperty("vehicleType", ev.vehicleType.name)
                    addProperty("detail", ev.detail)
                },
            )
        }
        add("badgeEvents", eventsArr)
    }

    fun fromJsonObject(obj: JsonObject): DriverLogbook? {
        val rawCode = obj.readString("shareCode")
        val hasLogbookStructure = rawCode != null ||
            obj.has("deviceBuckets") ||
            obj.has("passCrossings") ||
            obj.has("badgeEvents")
        if (!hasLogbookStructure) return null

        val shareCode = DriverShareCodeGenerator.normalizeOrGenerate(rawCode)
        val updatedAt = obj.readLong("updatedAtEpochMs") ?: 0L

        val deviceBuckets = LinkedHashMap<String, Map<VehicleType, ProfileStatsBucket>>()
        obj.readObject("deviceBuckets")?.entrySet()?.forEach { (devCode, elem) ->
            if (!elem.isJsonObject) return@forEach
            val vehMap = LinkedHashMap<VehicleType, ProfileStatsBucket>()
            elem.asJsonObject.entrySet().forEach { (vtName, bElem) ->
                val vt = runCatching { VehicleType.valueOf(vtName) }.getOrNull() ?: return@forEach
                if (bElem.isJsonObject) {
                    vehMap[vt] = decodeBucket(bElem.asJsonObject)
                }
            }
            if (vehMap.isNotEmpty()) {
                deviceBuckets[devCode.trim().uppercase()] = vehMap
            }
        }

        val passCrossings = LinkedHashMap<String, PassCrossingRecord>()
        obj.readArray("passCrossings")?.forEach { elem ->
            runCatching {
                val o = elem.asJsonObject
                val id = o.readString("passId")?.takeIf { it.isNotBlank() } ?: return@forEach
                val name = o.readString("passName")?.takeIf { it.isNotBlank() } ?: return@forEach
                val alt = o.readLong("altitudeMeters")?.toInt() ?: return@forEach
                val country = o.readString("countryCode") ?: ""
                val first = o.readLong("firstCrossedEpochMs") ?: 0L
                val last = o.readLong("lastCrossedEpochMs") ?: first
                val count = o.readLong("crossingCount")?.toInt()?.coerceAtLeast(1) ?: 1
                val byVeh = LinkedHashMap<VehicleType, Int>()
                o.readObject("countByVehicle")?.entrySet()?.forEach { (vtName, cElem) ->
                    val vt = runCatching { VehicleType.valueOf(vtName) }.getOrNull() ?: return@forEach
                    val c = runCatching { cElem.asInt }.getOrNull() ?: return@forEach
                    if (c > 0) byVeh[vt] = c
                }
                passCrossings[id] = PassCrossingRecord(
                    passId = id,
                    passName = name,
                    altitudeMeters = alt,
                    countryCode = country,
                    firstCrossedEpochMs = first,
                    lastCrossedEpochMs = last,
                    crossingCount = count,
                    countByVehicle = byVeh,
                )
            }
        }

        val badgeEvents = mutableListOf<BadgeUnlockEvent>()
        obj.readArray("badgeEvents")?.forEach { elem ->
            runCatching {
                val o = elem.asJsonObject
                val id = o.readString("id")?.takeIf { it.isNotBlank() } ?: return@forEach
                val badgeId = o.readString("badgeId")?.let { BadgeId.valueOf(it) } ?: return@forEach
                val ts = o.readLong("timestampEpochMs") ?: 0L
                val lat = o.readDouble("latitude")
                val lon = o.readDouble("longitude")
                val place = o.readString("placeLabel") ?: ""
                val vt = o.readString("vehicleType")?.let { VehicleType.valueOf(it) } ?: VehicleType.CAR
                val detail = o.readString("detail") ?: ""
                badgeEvents += BadgeUnlockEvent(
                    id = id,
                    badgeId = badgeId,
                    timestampEpochMs = ts,
                    latitude = lat,
                    longitude = lon,
                    placeLabel = place,
                    vehicleType = vt,
                    detail = detail,
                )
            }
        }

        return DriverLogbook(
            shareCode = shareCode,
            deviceBuckets = deviceBuckets,
            passCrossings = passCrossings,
            badgeEvents = badgeEvents.sortedByDescending { it.timestampEpochMs },
            updatedAtEpochMs = updatedAt,
        )
    }

    private fun encodeBucket(b: ProfileStatsBucket): JsonObject = JsonObject().apply {
        addProperty("guidedDistanceMeters", b.guidedDistanceMeters)
        addProperty("freeDriveDistanceMeters", b.freeDriveDistanceMeters)
        addProperty("totalDurationSeconds", b.totalDurationSeconds)
        addProperty("tripsCount", b.tripsCount)
        addProperty("longestTripMeters", b.longestTripMeters)
        addProperty("borderCrossingsCount", b.borderCrossingsCount)
        add("borderPairs", encodeIntMap(b.borderPairs))
        add("countryDistanceMeters", encodeDoubleMap(b.countryDistanceMeters))
        add("subRegionDistanceMeters", encodeDoubleMap(b.subRegionDistanceMeters))
        addProperty("highestElevationMeters", b.highestElevationMeters)
        b.highestElevationLabel?.let { addProperty("highestElevationLabel", it) }
        addProperty("totalClimbMeters", b.totalClimbMeters)
        addProperty("maxLatitudeDegrees", b.maxLatitudeDegrees)
        addProperty("tunnelsCount", b.tunnelsCount)
        addProperty("tunnelDistanceMeters", b.tunnelDistanceMeters)
        addProperty("longestTunnelMeters", b.longestTunnelMeters)
        addProperty("roundaboutsCount", b.roundaboutsCount)
        addProperty("trafficTimeSavedSeconds", b.trafficTimeSavedSeconds)
        addProperty("detoursAcceptedCount", b.detoursAcceptedCount)
        addProperty("ferriesAndCarTrainsCount", b.ferriesAndCarTrainsCount)
        addProperty("maxSpeedKmh", b.maxSpeedKmh)
        add("poiVisits", encodeIntMap(b.poiVisits))
    }

    private fun decodeBucket(o: JsonObject): ProfileStatsBucket = ProfileStatsBucket(
        guidedDistanceMeters = o.readDouble("guidedDistanceMeters")?.coerceAtLeast(0.0) ?: 0.0,
        freeDriveDistanceMeters = o.readDouble("freeDriveDistanceMeters")?.coerceAtLeast(0.0) ?: 0.0,
        totalDurationSeconds = o.readLong("totalDurationSeconds")?.coerceAtLeast(0L) ?: 0L,
        tripsCount = o.readLong("tripsCount")?.toInt()?.coerceAtLeast(0) ?: 0,
        longestTripMeters = o.readDouble("longestTripMeters")?.coerceAtLeast(0.0) ?: 0.0,
        borderCrossingsCount = o.readLong("borderCrossingsCount")?.toInt()?.coerceAtLeast(0) ?: 0,
        borderPairs = o.readObject("borderPairs")?.let(::decodeIntMap).orEmpty(),
        countryDistanceMeters = o.readObject("countryDistanceMeters")?.let(::decodeDoubleMap).orEmpty(),
        subRegionDistanceMeters = o.readObject("subRegionDistanceMeters")?.let(::decodeDoubleMap).orEmpty(),
        highestElevationMeters = o.readLong("highestElevationMeters")?.toInt()?.coerceAtLeast(0) ?: 0,
        highestElevationLabel = o.readString("highestElevationLabel"),
        totalClimbMeters = o.readDouble("totalClimbMeters")?.coerceAtLeast(0.0) ?: 0.0,
        maxLatitudeDegrees = o.readDouble("maxLatitudeDegrees") ?: 0.0,
        tunnelsCount = o.readLong("tunnelsCount")?.toInt()?.coerceAtLeast(0) ?: 0,
        tunnelDistanceMeters = o.readDouble("tunnelDistanceMeters")?.coerceAtLeast(0.0) ?: 0.0,
        longestTunnelMeters = o.readDouble("longestTunnelMeters")?.coerceAtLeast(0.0) ?: 0.0,
        roundaboutsCount = o.readLong("roundaboutsCount")?.toInt()?.coerceAtLeast(0) ?: 0,
        trafficTimeSavedSeconds = o.readLong("trafficTimeSavedSeconds")?.coerceAtLeast(0L) ?: 0L,
        detoursAcceptedCount = o.readLong("detoursAcceptedCount")?.toInt()?.coerceAtLeast(0) ?: 0,
        ferriesAndCarTrainsCount = o.readLong("ferriesAndCarTrainsCount")?.toInt()?.coerceAtLeast(0) ?: 0,
        maxSpeedKmh = o.readLong("maxSpeedKmh")?.toInt()?.coerceAtLeast(0) ?: 0,
        poiVisits = o.readObject("poiVisits")?.let(::decodeIntMap).orEmpty(),
    )

    private fun encodeIntMap(m: Map<String, Int>): JsonObject = JsonObject().apply {
        m.toSortedMap().forEach { (k, v) -> addProperty(k, v) }
    }

    private fun encodeDoubleMap(m: Map<String, Double>): JsonObject = JsonObject().apply {
        m.toSortedMap().forEach { (k, v) -> addProperty(k, v) }
    }

    private fun decodeIntMap(o: JsonObject): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        for ((k, v) in o.entrySet()) {
            val n = runCatching { v.asInt }.getOrNull() ?: continue
            if (n > 0) out[k] = n
        }
        return out
    }

    private fun decodeDoubleMap(o: JsonObject): Map<String, Double> {
        val out = LinkedHashMap<String, Double>()
        for ((k, v) in o.entrySet()) {
            val d = runCatching { v.asDouble }.getOrNull() ?: continue
            if (d.isFinite() && d > 0.0) out[k] = d
        }
        return out
    }

    private fun JsonObject.readString(key: String): String? =
        runCatching { get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString }.getOrNull()

    private fun JsonObject.readDouble(key: String): Double? =
        runCatching { get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asDouble }.getOrNull()

    private fun JsonObject.readLong(key: String): Long? =
        runCatching { get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asLong }.getOrNull()

    private fun JsonObject.readObject(key: String): JsonObject? =
        runCatching { get(key)?.takeIf { it.isJsonObject }?.asJsonObject }.getOrNull()

    private fun JsonObject.readArray(key: String): JsonArray? =
        runCatching { get(key)?.takeIf { it.isJsonArray }?.asJsonArray }.getOrNull()
}
