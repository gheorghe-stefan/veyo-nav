package com.veyo.nav.data.session

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.CorridorProximityPreset
import com.veyo.nav.domain.model.DriverLogbook
import com.veyo.nav.domain.model.FerryPreference
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.MapProviderId
import com.veyo.nav.domain.model.MapThemeMode
import com.veyo.nav.domain.model.NavigationSessionSnapshot
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.RouteOptimization
import com.veyo.nav.domain.model.SavedPlace
import com.veyo.nav.domain.model.TollHandling
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.model.VehicleType
import com.veyo.nav.domain.model.VoiceGuidanceMode

sealed class SettingsImportResult {
    data class Success(
        val merged: NavigationSessionSnapshot,
        val appliedKeysCount: Int,
        val importedSavedPlacesCount: Int?,
        val importedLogbook: DriverLogbook? = null,
    ) : SettingsImportResult()

    data class Invalid(val reason: String) : SettingsImportResult()
}

/**
 * Pure JSON codec for clipboard export/import of all locally saved Veyo settings
 * (profiles, vignettes/tolls, saved places, API keys, POI & Route Bar selections, map/HUD prefs).
 *
 * Explicitly excludes active routes and all downloaded binary offline data (map tiles,
 * Valhalla routing .tar packs, and offline POI caches).
 */
object SettingsBackupCodec {
    const val FORMAT_ID = "veyo-settings-v1"
    const val SCHEMA_VERSION = 1

    private val prettyGson = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()

    fun encode(snapshot: NavigationSessionSnapshot, logbook: DriverLogbook? = null): String {
        val root = JsonObject().apply {
            addProperty("format", FORMAT_ID)
            addProperty("schemaVersion", SCHEMA_VERSION)
            addProperty("exportedAtEpochMs", System.currentTimeMillis())

            addProperty("activeVehicleType", snapshot.vehicleProfile.type.name)
            snapshot.carProfile?.let { add("carProfile", encodeProfile(it)) }
            snapshot.camperProfile?.let { add("camperProfile", encodeProfile(it)) }
            if (snapshot.carProfile == null && snapshot.vehicleProfile.type == VehicleType.CAR) {
                add("carProfile", encodeProfile(snapshot.vehicleProfile))
            }
            if (snapshot.camperProfile == null && snapshot.vehicleProfile.type == VehicleType.CAMPER) {
                add("camperProfile", encodeProfile(snapshot.vehicleProfile))
            }

            addProperty("mapTheme", snapshot.mapTheme.name)
            addProperty("preferredProvider", snapshot.preferredProvider.name)
            snapshot.mapTilerApiKey?.takeIf { it.isNotBlank() }?.let { addProperty("mapTilerApiKey", it) }
            snapshot.tomTomApiKey?.takeIf { it.isNotBlank() }?.let { addProperty("tomTomApiKey", it) }

            addProperty("tollHandling", snapshot.tollHandling.name)
            add("countryTollOverrides", encodeTollMap(snapshot.countryTollOverrides))
            addProperty("routeOptimization", snapshot.routeOptimization.name)

            addProperty("corridorLookaheadMeters", snapshot.corridorLookaheadMeters)
            addProperty("corridorProximity", snapshot.corridorProximity.name)
            addProperty("voiceGuidanceMode", snapshot.voiceGuidanceMode.name)
            addProperty("terrainHillshadeEnabled", snapshot.terrainHillshadeEnabled)
            addProperty("autoZoomEnabled", snapshot.autoZoomEnabled)
            addProperty("preferred3dTiltDegrees", snapshot.preferred3dTiltDegrees)

            val poisArr = JsonArray()
            snapshot.panPoiCategories.map { it.name }.sorted().forEach { poisArr.add(it) }
            add("panPoiCategories", poisArr)

            val corridorArr = JsonArray()
            snapshot.enabledCorridorTypes.map { it.name }.sorted().forEach { corridorArr.add(it) }
            add("enabledCorridorTypes", corridorArr)

            val placesArr = JsonArray()
            snapshot.savedPlaces.forEach { sp ->
                placesArr.add(
                    JsonObject().apply {
                        addProperty("id", sp.id)
                        addProperty("name", sp.name)
                        addProperty("latitude", sp.location.latitude)
                        addProperty("longitude", sp.location.longitude)
                        sp.address?.let { addProperty("address", it) }
                        addProperty("createdAtEpochMs", sp.createdAtEpochMs)
                    },
                )
            }
            add("savedPlaces", placesArr)
            logbook?.let { add("driverLogbook", DriverLogbookCodec.toJsonObject(it)) }
        }
        return prettyGson.toJson(root)
    }

    fun applyJson(rawJson: String?, current: NavigationSessionSnapshot): SettingsImportResult {
        val trimmed = rawJson?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return SettingsImportResult.Invalid("No or invalid settings data found in clipboard")
        }
        val obj = runCatching {
            val parsed = JsonParser.parseString(trimmed)
            if (parsed.isJsonObject) parsed.asJsonObject else null
        }.getOrNull() ?: return SettingsImportResult.Invalid("No or invalid settings data found in clipboard")

        var appliedKeys = 0
        var importedPlacesCount: Int? = null

        var activeVehicleType = current.vehicleProfile.type
        var carProfile = current.carProfile ?: if (current.vehicleProfile.type == VehicleType.CAR) current.vehicleProfile else null
        var camperProfile = current.camperProfile ?: if (current.vehicleProfile.type == VehicleType.CAMPER) current.vehicleProfile else null
        var mapTheme = current.mapTheme
        var preferredProvider = current.preferredProvider
        var mapTilerApiKey = current.mapTilerApiKey
        var tomTomApiKey = current.tomTomApiKey
        var tollHandling = current.tollHandling
        var countryTollOverrides = current.countryTollOverrides
        var corridorLookaheadMeters = current.corridorLookaheadMeters
        var corridorProximity = current.corridorProximity
        var voiceGuidanceMode = current.voiceGuidanceMode
        var panPoiCategories = current.panPoiCategories
        var enabledCorridorTypes = current.enabledCorridorTypes
        var terrainHillshadeEnabled = current.terrainHillshadeEnabled
        var autoZoomEnabled = current.autoZoomEnabled
        var preferred3dTiltDegrees = current.preferred3dTiltDegrees
        var routeOptimization = current.routeOptimization
        var savedPlaces = current.savedPlaces
        var importedLogbook: DriverLogbook? = null

        obj.readEnum<VehicleType>("activeVehicleType")?.let {
            activeVehicleType = it
            appliedKeys++
        }
        obj.readObject("carProfile")?.let { pObj ->
            decodeProfile(pObj, VehicleType.CAR)?.let {
                carProfile = it
                appliedKeys++
            }
        }
        obj.readObject("camperProfile")?.let { pObj ->
            decodeProfile(pObj, VehicleType.CAMPER)?.let {
                camperProfile = it
                appliedKeys++
            }
        }
        obj.readEnum<MapThemeMode>("mapTheme")?.let {
            mapTheme = it
            appliedKeys++
        }
        obj.readEnum<MapProviderId>("preferredProvider")?.let {
            preferredProvider = it
            appliedKeys++
        }
        obj.readString("mapTilerApiKey")?.let {
            mapTilerApiKey = it
            appliedKeys++
        }
        obj.readString("tomTomApiKey")?.let {
            tomTomApiKey = it
            appliedKeys++
        }
        obj.readEnum<TollHandling>("tollHandling")?.let {
            tollHandling = it
            appliedKeys++
        }
        obj.readObject("countryTollOverrides")?.let { mapObj ->
            countryTollOverrides = decodeTollMap(mapObj)
            appliedKeys++
        }
        obj.readEnum<RouteOptimization>("routeOptimization")?.let {
            routeOptimization = it
            appliedKeys++
        }
        obj.readDouble("corridorLookaheadMeters")?.takeIf { it.isFinite() && it >= 1_000.0 }?.let {
            corridorLookaheadMeters = it
            appliedKeys++
        }
        obj.readEnum<CorridorProximityPreset>("corridorProximity")?.let {
            corridorProximity = it
            appliedKeys++
        }
        obj.readEnum<VoiceGuidanceMode>("voiceGuidanceMode")?.let {
            voiceGuidanceMode = it
            appliedKeys++
        }
        obj.readBoolean("terrainHillshadeEnabled")?.let {
            terrainHillshadeEnabled = it
            appliedKeys++
        }
        obj.readBoolean("autoZoomEnabled")?.let {
            autoZoomEnabled = it
            appliedKeys++
        }
        obj.readDouble("preferred3dTiltDegrees")?.takeIf { it.isFinite() }?.let {
            preferred3dTiltDegrees = it.coerceIn(0.0, 68.0)
            appliedKeys++
        }
        obj.readEnumSet<PoiCategory>("panPoiCategories")?.let {
            panPoiCategories = it
            appliedKeys++
        }
        obj.readEnumSet<CorridorItemType>("enabledCorridorTypes")?.let {
            enabledCorridorTypes = it + CorridorItemType.WAYPOINT
            appliedKeys++
        }
        obj.readArray("savedPlaces")?.let { arr ->
            val decoded = mutableListOf<SavedPlace>()
            arr.forEach { elem ->
                runCatching {
                    val o = elem.asJsonObject
                    val id = o.readString("id")?.takeIf { it.isNotBlank() } ?: return@forEach
                    val name = o.readString("name")?.takeIf { it.isNotBlank() } ?: return@forEach
                    val lat = o.readDouble("latitude") ?: return@forEach
                    val lon = o.readDouble("longitude") ?: return@forEach
                    decoded += SavedPlace(
                        id = id,
                        name = name,
                        location = GeoPoint(lat, lon),
                        address = o.readString("address"),
                        createdAtEpochMs = o.readLong("createdAtEpochMs") ?: 0L,
                    )
                }
            }
            val (mergedPlaces, addedCount) = mergeSavedPlaces(current.savedPlaces, decoded)
            savedPlaces = mergedPlaces
            importedPlacesCount = addedCount
            appliedKeys++
        }
        obj.readObject("driverLogbook")?.let { lbObj ->
            DriverLogbookCodec.fromJsonObject(lbObj)?.let {
                importedLogbook = it
                appliedKeys++
            }
        }
        if (importedLogbook == null && obj.readString("format") == DriverLogbookCodec.FORMAT_ID) {
            DriverLogbookCodec.fromJsonObject(obj)?.let {
                importedLogbook = it
                appliedKeys++
            }
        }

        if (appliedKeys == 0) {
            return SettingsImportResult.Invalid("No or invalid settings data found in clipboard")
        }

        val resolvedActiveProfile = when (activeVehicleType) {
            VehicleType.CAMPER -> camperProfile ?: VehicleProfile.defaultCamper()
            VehicleType.CAR -> carProfile ?: VehicleProfile.defaultCar()
        }.copy(countryTollOverrides = countryTollOverrides.ifEmpty {
            when (activeVehicleType) {
                VehicleType.CAMPER -> camperProfile?.countryTollOverrides.orEmpty()
                VehicleType.CAR -> carProfile?.countryTollOverrides.orEmpty()
            }
        })

        val merged = current.copy(
            vehicleProfile = resolvedActiveProfile,
            carProfile = carProfile,
            camperProfile = camperProfile,
            mapTheme = mapTheme,
            preferredProvider = preferredProvider,
            mapTilerApiKey = mapTilerApiKey,
            tomTomApiKey = tomTomApiKey,
            tollHandling = tollHandling,
            countryTollOverrides = countryTollOverrides,
            corridorLookaheadMeters = corridorLookaheadMeters,
            corridorProximity = corridorProximity,
            voiceGuidanceMode = voiceGuidanceMode,
            panPoiCategories = panPoiCategories,
            enabledCorridorTypes = enabledCorridorTypes,
            terrainHillshadeEnabled = terrainHillshadeEnabled,
            autoZoomEnabled = autoZoomEnabled,
            preferred3dTiltDegrees = preferred3dTiltDegrees,
            routeOptimization = routeOptimization,
            savedPlaces = savedPlaces,
        )
        return SettingsImportResult.Success(
            merged = merged,
            appliedKeysCount = appliedKeys,
            importedSavedPlacesCount = importedPlacesCount,
            importedLogbook = importedLogbook,
        )
    }

    private fun mergeSavedPlaces(
        existing: List<SavedPlace>,
        imported: List<SavedPlace>,
    ): Pair<List<SavedPlace>, Int> {
        val result = existing.toMutableList()
        var addedCount = 0
        for (candidate in imported) {
            val isDuplicate = result.any { e ->
                if (e.id == candidate.id) return@any true
                val distM = RouteGeometry.distanceMeters(e.location, candidate.location)
                distM <= DUPLICATE_COORDS_METERS ||
                    (e.name.trim().equals(candidate.name.trim(), ignoreCase = true) && distM <= DUPLICATE_NAME_METERS)
            }
            if (!isDuplicate) {
                result += candidate
                addedCount++
            }
        }
        return result to addedCount
    }

    private const val DUPLICATE_COORDS_METERS = 35.0
    private const val DUPLICATE_NAME_METERS = 150.0

    private fun encodeProfile(p: VehicleProfile): JsonObject = JsonObject().apply {
        addProperty("type", p.type.name)
        addProperty("heightMeters", p.heightMeters)
        addProperty("widthMeters", p.widthMeters)
        addProperty("lengthMeters", p.lengthMeters)
        addProperty("weightKg", p.weightKg)
        p.maxSpeedKmh?.let { addProperty("maxSpeedKmh", it) }
        addProperty("ferryPreference", p.ferryPreference.name)
        addProperty("displayName", p.displayName)
        addProperty("vehicleColor", p.vehicleColor)
        addProperty("licensePlate", p.licensePlate)
        add("countryTollOverrides", encodeTollMap(p.countryTollOverrides))
    }

    private fun decodeProfile(obj: JsonObject, fallbackType: VehicleType): VehicleProfile? = runCatching {
        val base = if (fallbackType == VehicleType.CAMPER) VehicleProfile.defaultCamper() else VehicleProfile.defaultCar()
        VehicleProfile(
            type = obj.readEnum<VehicleType>("type") ?: fallbackType,
            heightMeters = obj.readDouble("heightMeters")?.takeIf { it > 0.0 } ?: base.heightMeters,
            widthMeters = obj.readDouble("widthMeters")?.takeIf { it > 0.0 } ?: base.widthMeters,
            lengthMeters = obj.readDouble("lengthMeters")?.takeIf { it > 0.0 } ?: base.lengthMeters,
            weightKg = obj.readDouble("weightKg")?.takeIf { it > 0.0 } ?: base.weightKg,
            maxSpeedKmh = obj.readLong("maxSpeedKmh")?.toInt()?.takeIf { it > 0 } ?: base.maxSpeedKmh,
            ferryPreference = obj.readEnum<FerryPreference>("ferryPreference") ?: base.ferryPreference,
            displayName = obj.readString("displayName") ?: base.displayName,
            vehicleColor = obj.readString("vehicleColor") ?: base.vehicleColor,
            licensePlate = obj.readString("licensePlate") ?: base.licensePlate,
            countryTollOverrides = obj.readObject("countryTollOverrides")?.let(::decodeTollMap) ?: base.countryTollOverrides,
        )
    }.getOrNull()

    private fun encodeTollMap(map: Map<String, TollHandling>): JsonObject = JsonObject().apply {
        map.toSortedMap().forEach { (k, v) -> addProperty(k, v.name) }
    }

    private fun decodeTollMap(obj: JsonObject): Map<String, TollHandling> {
        val out = LinkedHashMap<String, TollHandling>()
        for ((k, v) in obj.entrySet()) {
            val handling = runCatching { TollHandling.valueOf(v.asString) }.getOrNull()
            if (handling != null) {
                out[k.uppercase()] = handling
            }
        }
        return out
    }

    private fun JsonObject.readString(key: String): String? =
        runCatching { get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString }.getOrNull()

    private fun JsonObject.readBoolean(key: String): Boolean? =
        runCatching { get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean }.getOrNull()

    private fun JsonObject.readDouble(key: String): Double? =
        runCatching { get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asDouble }.getOrNull()

    private fun JsonObject.readLong(key: String): Long? =
        runCatching { get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asLong }.getOrNull()

    private fun JsonObject.readObject(key: String): JsonObject? =
        runCatching { get(key)?.takeIf { it.isJsonObject }?.asJsonObject }.getOrNull()

    private fun JsonObject.readArray(key: String): JsonArray? =
        runCatching { get(key)?.takeIf { it.isJsonArray }?.asJsonArray }.getOrNull()

    private inline fun <reified T : Enum<T>> JsonObject.readEnum(key: String): T? =
        readString(key)?.let { raw -> runCatching { enumValueOf<T>(raw) }.getOrNull() }

    private inline fun <reified T : Enum<T>> JsonObject.readEnumSet(key: String): Set<T>? {
        val arr = readArray(key) ?: return null
        val out = LinkedHashSet<T>()
        arr.forEach { elem ->
            runCatching { enumValueOf<T>(elem.asString) }.getOrNull()?.let { out += it }
        }
        return out
    }
}
