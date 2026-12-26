package com.veyo.nav.data.session

import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.CorridorProximityPreset
import com.veyo.nav.domain.model.CorridorTimelineItem
import com.veyo.nav.domain.model.FerryPreference
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.domain.model.MapProviderId
import com.veyo.nav.domain.model.MapThemeMode
import com.veyo.nav.domain.model.NavigationCameraPolicy
import com.veyo.nav.domain.model.NavigationSessionSnapshot
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.PolylineDecoder
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteOptimization
import com.veyo.nav.domain.model.RouteStep
import com.veyo.nav.domain.model.SavedPlace
import com.veyo.nav.domain.model.SpeedLimitSegment
import com.veyo.nav.domain.model.TollHandling
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.model.VehicleType
import com.veyo.nav.domain.model.VoiceGuidanceMode
import com.veyo.nav.domain.port.ISessionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Properties

/**
 * Crash-resilient [ISessionRepository] backed by atomic temp-file + rename persistence.
 * Zero Android SDK or third-party serialization dependencies; safe against mid-write crashes.
 */
class AtomicFileSessionRepository(
    private val targetFile: File,
) : ISessionRepository {

    private val mutex = Mutex()

    override suspend fun load(): NavigationSessionSnapshot? = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!targetFile.exists()) return@withContext null
            runCatching {
                val props = Properties()
                targetFile.inputStream().use { props.load(it) }
                decode(props)
            }.getOrNull()
        }
    }

    override suspend fun save(snapshot: NavigationSessionSnapshot) = mutex.withLock {
        withContext(Dispatchers.IO) {
            targetFile.parentFile?.mkdirs()
            val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
            val props = encode(snapshot)
            tempFile.outputStream().use { out ->
                props.store(out, "Veyo NavigationSessionSnapshot v1")
                out.fd.sync()
            }
            try {
                Files.move(
                    tempFile.toPath(),
                    targetFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: Exception) {
                Files.move(
                    tempFile.toPath(),
                    targetFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }
            Unit
        }
    }

    override suspend fun clear() = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (targetFile.exists()) {
                targetFile.delete()
            }
            Unit
        }
    }

    private fun encode(s: NavigationSessionSnapshot): Properties = Properties().apply {
        setProperty("origin.lat", s.origin.latitude.toString())
        setProperty("origin.lon", s.origin.longitude.toString())
        s.destination?.let {
            setProperty("dest.lat", it.latitude.toString())
            setProperty("dest.lon", it.longitude.toString())
        }
        setProperty("via.count", s.intermediateWaypoints.size.toString())
        s.intermediateWaypoints.forEachIndexed { i, pt ->
            setProperty("via.$i.lat", pt.latitude.toString())
            setProperty("via.$i.lon", pt.longitude.toString())
        }
        setProperty("vehicle.type", s.vehicleProfile.type.name)
        setProperty("vehicle.height", s.vehicleProfile.heightMeters.toString())
        setProperty("vehicle.width", s.vehicleProfile.widthMeters.toString())
        setProperty("vehicle.length", s.vehicleProfile.lengthMeters.toString())
        setProperty("vehicle.weight", s.vehicleProfile.weightKg.toString())
        s.vehicleProfile.maxSpeedKmh?.let { setProperty("vehicle.maxSpeed", it.toString()) }
        setProperty("vehicle.ferry", s.vehicleProfile.ferryPreference.name)
        setProperty("vehicle.name", s.vehicleProfile.displayName)
        setProperty("vehicle.color", s.vehicleProfile.vehicleColor)
        setProperty("vehicle.plate", s.vehicleProfile.licensePlate)

        val resolvedCar = (s.carProfile ?: if (s.vehicleProfile.type == VehicleType.CAR) s.vehicleProfile else VehicleProfile.defaultCar())
        val resolvedCamper = (s.camperProfile ?: if (s.vehicleProfile.type == VehicleType.CAMPER) s.vehicleProfile else VehicleProfile.defaultCamper())
        encodeProfile(this, "profile.car", resolvedCar)
        encodeProfile(this, "profile.camper", resolvedCamper)

        setProperty("map.theme", s.mapTheme.name)
        setProperty("map.provider", s.preferredProvider.name)
        s.mapTilerApiKey?.let { setProperty("map.maptilerKey", it) }
        s.tomTomApiKey?.let { setProperty("api.tomtomKey", it) }
        setProperty("policy.tollHandling", s.tollHandling.name)
        setProperty("policy.countryCount", s.countryTollOverrides.size.toString())
        s.countryTollOverrides.entries.forEachIndexed { idx, (code, handling) ->
            setProperty("policy.country.$idx.code", code)
            setProperty("policy.country.$idx.handling", handling.name)
        }
        setProperty("corridor.lookaheadMeters", s.corridorLookaheadMeters.toString())
        setProperty("corridor.proximity", s.corridorProximity.name)
        setProperty("voice.mode", s.voiceGuidanceMode.name)
        setProperty("map.panPois", s.panPoiCategories.joinToString(",") { it.name })
        setProperty("corridor.enabledTypes", s.enabledCorridorTypes.joinToString(",") { it.name })
        setProperty("map.terrainHillshade", s.terrainHillshadeEnabled.toString())
        setProperty("camera.autoZoom", s.autoZoomEnabled.toString())
        setProperty("camera.preferred3dTiltDegrees", s.preferred3dTiltDegrees.toString())
        setProperty("route.optimization", s.routeOptimization.name)
        setProperty("savedPlace.count", s.savedPlaces.size.toString())
        s.savedPlaces.forEachIndexed { idx, place ->
            setProperty("savedPlace.$idx.id", place.id)
            setProperty("savedPlace.$idx.name", place.name)
            setProperty("savedPlace.$idx.lat", place.location.latitude.toString())
            setProperty("savedPlace.$idx.lon", place.location.longitude.toString())
            place.address?.let { setProperty("savedPlace.$idx.address", it) }
            setProperty("savedPlace.$idx.createdAt", place.createdAtEpochMs.toString())
        }
        setProperty("navi.liveActive", s.isLiveNavigationActive.toString())

        setProperty("demo.driving", s.isDemoDriving.toString())
        setProperty("demo.progress", s.demoProgressMeters.toString())
        setProperty("demo.multiplier", s.demoSpeedMultiplier.toString())
        setProperty("savedAt", s.savedAtEpochMs.toString())

        s.activeRoute?.let { r ->
            setProperty("route.id", r.id)
            setProperty("route.distance", r.totalDistanceMeters.toString())
            setProperty("route.duration", r.estimatedDurationSeconds.toString())
            setProperty("route.summary", r.summary)
            setProperty("route.geom.polyline6", PolylineDecoder.encode(r.geometry, precision = 6))
            setProperty("route.steps.count", r.steps.size.toString())
            r.steps.forEachIndexed { i, step ->
                setProperty("route.step.$i.dist", step.distanceFromStartMeters.toString())
                setProperty("route.step.$i.len", step.lengthMeters.toString())
                setProperty("route.step.$i.maneuver", step.maneuver.name)
                step.roadName?.let { setProperty("route.step.$i.road", it) }
                step.instructionHint?.let { setProperty("route.step.$i.hint", it) }
                step.speedLimitKmh?.let { setProperty("route.step.$i.limit", it.toString()) }
            }
            setProperty("route.dynCorridor.count", r.dynamicCorridorItems.size.toString())
            r.dynamicCorridorItems.forEachIndexed { i, item ->
                setProperty("route.dynCorridor.$i.id", item.id)
                setProperty("route.dynCorridor.$i.type", item.type.name)
                setProperty("route.dynCorridor.$i.dist", item.routeDistanceMeters.toString())
                setProperty("route.dynCorridor.$i.label", item.label)
                item.details?.let { setProperty("route.dynCorridor.$i.details", it) }
                item.location?.let {
                    setProperty("route.dynCorridor.$i.lat", it.latitude.toString())
                    setProperty("route.dynCorridor.$i.lon", it.longitude.toString())
                }
                setProperty("route.dynCorridor.$i.len", item.lengthMeters.toString())
                item.fromCountryCode?.let { setProperty("route.dynCorridor.$i.from", it) }
                item.toCountryCode?.let { setProperty("route.dynCorridor.$i.to", it) }
            }
            setProperty("route.speedLimit.count", r.speedLimits.size.toString())
            r.speedLimits.forEachIndexed { i, seg ->
                setProperty("route.speedLimit.$i.start", seg.startDistanceMeters.toString())
                setProperty("route.speedLimit.$i.end", seg.endDistanceMeters.toString())
                setProperty("route.speedLimit.$i.limit", seg.speedLimitKmh.toString())
            }
        }
    }

    private fun decode(p: Properties): NavigationSessionSnapshot {
        val origin = GeoPoint(
            latitude = p.getProperty("origin.lat").toDouble(),
            longitude = p.getProperty("origin.lon").toDouble(),
        )
        val destination = if (p.containsKey("dest.lat") && p.containsKey("dest.lon")) {
            GeoPoint(
                latitude = p.getProperty("dest.lat").toDouble(),
                longitude = p.getProperty("dest.lon").toDouble(),
            )
        } else {
            null
        }

        val countryCount = p.getProperty("policy.countryCount", "0").toInt()
        val legacyCountryOverrides = buildMap {
            for (i in 0 until countryCount) {
                val code = p.getProperty("policy.country.$i.code") ?: continue
                val handlingStr = p.getProperty("policy.country.$i.handling") ?: continue
                runCatching { TollHandling.valueOf(handlingStr) }.getOrNull()?.let {
                    put(code.uppercase(), it)
                }
            }
        }

        val activeType = VehicleType.valueOf(p.getProperty("vehicle.type", VehicleType.CAR.name))
        val legacyActiveProfile = VehicleProfile(
            type = activeType,
            heightMeters = p.getProperty("vehicle.height", if (activeType == VehicleType.CAMPER) "2.5" else "1.5").toDouble(),
            widthMeters = p.getProperty("vehicle.width", if (activeType == VehicleType.CAMPER) "2.05" else "1.85").toDouble(),
            lengthMeters = p.getProperty("vehicle.length", if (activeType == VehicleType.CAMPER) "6.2" else "4.5").toDouble(),
            weightKg = p.getProperty("vehicle.weight", if (activeType == VehicleType.CAMPER) "3500.0" else "1800.0").toDouble(),
            maxSpeedKmh = p.getProperty("vehicle.maxSpeed")?.toIntOrNull(),
            ferryPreference = FerryPreference.valueOf(
                p.getProperty("vehicle.ferry", FerryPreference.ALLOW.name),
            ),
            displayName = p.getProperty("vehicle.name", ""),
            vehicleColor = p.getProperty("vehicle.color", ""),
            licensePlate = p.getProperty("vehicle.plate", ""),
            countryTollOverrides = legacyCountryOverrides,
        )

        val decodedCar = if (p.containsKey("profile.car.height")) {
            decodeProfile(p, "profile.car", VehicleProfile.defaultCar())
        } else if (activeType == VehicleType.CAR) {
            legacyActiveProfile
        } else {
            VehicleProfile.defaultCar()
        }
        val decodedCamper = if (p.containsKey("profile.camper.height")) {
            decodeProfile(p, "profile.camper", VehicleProfile.defaultCamper())
        } else if (activeType == VehicleType.CAMPER) {
            legacyActiveProfile
        } else {
            VehicleProfile.defaultCamper()
        }
        val vehicle = if (activeType == VehicleType.CAMPER) decodedCamper else decodedCar
        val effectiveCountryOverrides = vehicle.countryTollOverrides.ifEmpty { legacyCountryOverrides }

        val route = if (p.containsKey("route.id")) {
            val encodedPolyline = p.getProperty("route.geom.polyline6")
            val geometry = if (!encodedPolyline.isNullOrEmpty()) {
                PolylineDecoder.decode(encodedPolyline, precision = 6)
            } else {
                val geomCount = p.getProperty("route.geom.count", "0").toInt()
                (0 until geomCount).map { i ->
                    GeoPoint(
                        latitude = p.getProperty("route.geom.$i.lat").toDouble(),
                        longitude = p.getProperty("route.geom.$i.lon").toDouble(),
                    )
                }
            }
            val stepCount = p.getProperty("route.steps.count", "0").toInt()
            val steps = (0 until stepCount).map { i ->
                RouteStep(
                    distanceFromStartMeters = p.getProperty("route.step.$i.dist").toDouble(),
                    lengthMeters = p.getProperty("route.step.$i.len").toDouble(),
                    maneuver = ManeuverType.valueOf(p.getProperty("route.step.$i.maneuver")),
                    roadName = p.getProperty("route.step.$i.road"),
                    instructionHint = p.getProperty("route.step.$i.hint"),
                    speedLimitKmh = p.getProperty("route.step.$i.limit")?.toIntOrNull(),
                )
            }
            val dynCorridorCount = p.getProperty("route.dynCorridor.count", "0").toIntOrNull() ?: 0
            val dynamicCorridorItems = (0 until dynCorridorCount).mapNotNull { i ->
                val id = p.getProperty("route.dynCorridor.$i.id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val type = runCatching {
                    CorridorItemType.valueOf(p.getProperty("route.dynCorridor.$i.type"))
                }.getOrNull() ?: return@mapNotNull null
                val dist = p.getProperty("route.dynCorridor.$i.dist")?.toDoubleOrNull() ?: return@mapNotNull null
                val label = p.getProperty("route.dynCorridor.$i.label")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val lat = p.getProperty("route.dynCorridor.$i.lat")?.toDoubleOrNull()
                val lon = p.getProperty("route.dynCorridor.$i.lon")?.toDoubleOrNull()
                val len = p.getProperty("route.dynCorridor.$i.len")?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                CorridorTimelineItem(
                    id = id,
                    type = type,
                    routeDistanceMeters = dist.coerceAtLeast(0.0),
                    label = label,
                    details = p.getProperty("route.dynCorridor.$i.details"),
                    location = if (lat != null && lon != null) GeoPoint(lat, lon) else null,
                    lengthMeters = len,
                    fromCountryCode = p.getProperty("route.dynCorridor.$i.from"),
                    toCountryCode = p.getProperty("route.dynCorridor.$i.to"),
                )
            }
            val speedLimitCount = p.getProperty("route.speedLimit.count", "0").toIntOrNull() ?: 0
            val speedLimits = (0 until speedLimitCount).mapNotNull { i ->
                val start = p.getProperty("route.speedLimit.$i.start")?.toDoubleOrNull() ?: return@mapNotNull null
                val end = p.getProperty("route.speedLimit.$i.end")?.toDoubleOrNull() ?: return@mapNotNull null
                val limit = p.getProperty("route.speedLimit.$i.limit")?.toIntOrNull() ?: return@mapNotNull null
                if (end < start) return@mapNotNull null
                SpeedLimitSegment(
                    startDistanceMeters = start.coerceAtLeast(0.0),
                    endDistanceMeters = end.coerceAtLeast(start.coerceAtLeast(0.0)),
                    speedLimitKmh = limit,
                )
            }
            Route(
                id = p.getProperty("route.id"),
                geometry = geometry,
                totalDistanceMeters = p.getProperty("route.distance").toDouble(),
                estimatedDurationSeconds = p.getProperty("route.duration").toLong(),
                steps = steps,
                summary = p.getProperty("route.summary", ""),
                dynamicCorridorItems = dynamicCorridorItems,
                speedLimits = speedLimits,
            )
        } else {
            null
        }

        val viaCount = p.getProperty("via.count", "0").toInt()
        val intermediateWaypoints = (0 until viaCount).map { i ->
            GeoPoint(
                latitude = p.getProperty("via.$i.lat").toDouble(),
                longitude = p.getProperty("via.$i.lon").toDouble(),
            )
        }

        val panPoisRaw = p.getProperty("map.panPois")
        val panPoiCategories = if (panPoisRaw == null) {
            setOf(PoiCategory.CAMPING, PoiCategory.PARKING, PoiCategory.FUEL, PoiCategory.REST_AREA)
        } else {
            panPoisRaw.split(",")
                .filter { it.isNotBlank() }
                .mapNotNull { runCatching { PoiCategory.valueOf(it) }.getOrNull() }
                .toSet()
        }

        val corridorTypesRaw = p.getProperty("corridor.enabledTypes")
        val enabledCorridorTypes = if (corridorTypesRaw == null) {
            CorridorItemType.entries.toSet()
        } else {
            corridorTypesRaw.split(",")
                .filter { it.isNotBlank() }
                .mapNotNull { runCatching { CorridorItemType.valueOf(it) }.getOrNull() }
                .toSet()
        }

        val savedPlacesCount = p.getProperty("savedPlace.count", "0").toIntOrNull() ?: 0
        val savedPlaces = (0 until savedPlacesCount).mapNotNull { idx ->
            val id = p.getProperty("savedPlace.$idx.id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val name = p.getProperty("savedPlace.$idx.name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val lat = p.getProperty("savedPlace.$idx.lat")?.toDoubleOrNull() ?: return@mapNotNull null
            val lon = p.getProperty("savedPlace.$idx.lon")?.toDoubleOrNull() ?: return@mapNotNull null
            val address = p.getProperty("savedPlace.$idx.address")?.takeIf { it.isNotBlank() }
            val createdAt = p.getProperty("savedPlace.$idx.createdAt")?.toLongOrNull() ?: 0L
            SavedPlace(
                id = id,
                name = name,
                location = GeoPoint(lat, lon),
                address = address,
                createdAtEpochMs = createdAt,
            )
        }

        return NavigationSessionSnapshot(
            origin = origin,
            destination = destination,
            intermediateWaypoints = intermediateWaypoints,
            activeRoute = route,
            vehicleProfile = vehicle.copy(countryTollOverrides = effectiveCountryOverrides),
            carProfile = decodedCar.let {
                if (activeType == VehicleType.CAR && it.countryTollOverrides.isEmpty()) {
                    it.copy(countryTollOverrides = effectiveCountryOverrides)
                } else {
                    it
                }
            },
            camperProfile = decodedCamper.let {
                if (activeType == VehicleType.CAMPER && it.countryTollOverrides.isEmpty()) {
                    it.copy(countryTollOverrides = effectiveCountryOverrides)
                } else {
                    it
                }
            },
            mapTheme = MapThemeMode.valueOf(p.getProperty("map.theme", MapThemeMode.AUTO.name)),
            preferredProvider = MapProviderId.valueOf(
                p.getProperty("map.provider", MapProviderId.MAPTILER.name),
            ),
            mapTilerApiKey = p.getProperty("map.maptilerKey"),
            tomTomApiKey = p.getProperty("api.tomtomKey"),
            tollHandling = TollHandling.valueOf(
                p.getProperty("policy.tollHandling", TollHandling.WARN.name),
            ),
            countryTollOverrides = effectiveCountryOverrides,
            corridorLookaheadMeters = p.getProperty("corridor.lookaheadMeters", "25000.0").toDouble(),
            corridorProximity = runCatching {
                CorridorProximityPreset.valueOf(
                    p.getProperty("corridor.proximity", CorridorProximityPreset.TIGHT.name),
                )
            }.getOrDefault(CorridorProximityPreset.TIGHT),
            voiceGuidanceMode = runCatching {
                VoiceGuidanceMode.valueOf(
                    p.getProperty("voice.mode", VoiceGuidanceMode.FULL.name),
                )
            }.getOrDefault(VoiceGuidanceMode.FULL),
            panPoiCategories = panPoiCategories,
            enabledCorridorTypes = enabledCorridorTypes,
            terrainHillshadeEnabled = p.getProperty("map.terrainHillshade", "true").toBoolean(),
            autoZoomEnabled = p.getProperty("camera.autoZoom", "true").toBoolean(),
            preferred3dTiltDegrees = (p.getProperty("camera.preferred3dTiltDegrees")?.toDoubleOrNull()
                ?: NavigationCameraPolicy.DEFAULT_3D_TILT_DEGREES)
                .coerceIn(
                    NavigationCameraPolicy.MIN_3D_TILT_DEGREES,
                    NavigationCameraPolicy.MAX_3D_TILT_DEGREES,
                ),
            routeOptimization = runCatching {
                RouteOptimization.valueOf(
                    p.getProperty("route.optimization", RouteOptimization.FASTEST.name),
                )
            }.getOrDefault(RouteOptimization.FASTEST),
            savedPlaces = savedPlaces,
            isLiveNavigationActive = p.getProperty("navi.liveActive", "false").toBoolean(),
            isDemoDriving = p.getProperty("demo.driving", "false").toBoolean(),
            demoProgressMeters = p.getProperty("demo.progress", "0.0").toDouble(),
            demoSpeedMultiplier = p.getProperty("demo.multiplier", "1.0").toDouble(),
            savedAtEpochMs = p.getProperty("savedAt", "0").toLong(),
        )
    }

    private fun encodeProfile(props: Properties, prefix: String, profile: VehicleProfile) {
        props.setProperty("$prefix.height", profile.heightMeters.toString())
        props.setProperty("$prefix.width", profile.widthMeters.toString())
        props.setProperty("$prefix.length", profile.lengthMeters.toString())
        props.setProperty("$prefix.weight", profile.weightKg.toString())
        profile.maxSpeedKmh?.let { props.setProperty("$prefix.maxSpeed", it.toString()) }
        props.setProperty("$prefix.ferry", profile.ferryPreference.name)
        props.setProperty("$prefix.name", profile.displayName)
        props.setProperty("$prefix.color", profile.vehicleColor)
        props.setProperty("$prefix.plate", profile.licensePlate)
        props.setProperty("$prefix.countryCount", profile.countryTollOverrides.size.toString())
        profile.countryTollOverrides.entries.forEachIndexed { idx, (code, handling) ->
            props.setProperty("$prefix.country.$idx.code", code)
            props.setProperty("$prefix.country.$idx.handling", handling.name)
        }
    }

    private fun decodeProfile(
        p: Properties,
        prefix: String,
        fallback: VehicleProfile,
    ): VehicleProfile {
        val count = p.getProperty("$prefix.countryCount", "0").toInt()
        val overrides = buildMap {
            for (i in 0 until count) {
                val code = p.getProperty("$prefix.country.$i.code") ?: continue
                val handlingStr = p.getProperty("$prefix.country.$i.handling") ?: continue
                runCatching { TollHandling.valueOf(handlingStr) }.getOrNull()?.let {
                    put(code.uppercase(), it)
                }
            }
        }
        return VehicleProfile(
            type = fallback.type,
            heightMeters = p.getProperty("$prefix.height", fallback.heightMeters.toString()).toDouble(),
            widthMeters = p.getProperty("$prefix.width", fallback.widthMeters.toString()).toDouble(),
            lengthMeters = p.getProperty("$prefix.length", fallback.lengthMeters.toString()).toDouble(),
            weightKg = p.getProperty("$prefix.weight", fallback.weightKg.toString()).toDouble(),
            maxSpeedKmh = p.getProperty("$prefix.maxSpeed")?.toIntOrNull() ?: fallback.maxSpeedKmh,
            ferryPreference = runCatching {
                FerryPreference.valueOf(p.getProperty("$prefix.ferry", fallback.ferryPreference.name))
            }.getOrDefault(fallback.ferryPreference),
            displayName = p.getProperty("$prefix.name", ""),
            vehicleColor = p.getProperty("$prefix.color", ""),
            licensePlate = p.getProperty("$prefix.plate", ""),
            countryTollOverrides = overrides,
        )
    }
}
