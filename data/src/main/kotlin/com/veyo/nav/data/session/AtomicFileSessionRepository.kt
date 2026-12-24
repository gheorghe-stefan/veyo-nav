package com.veyo.nav.data.session

import com.veyo.nav.domain.model.CorridorProximityPreset
import com.veyo.nav.domain.model.FerryPreference
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.domain.model.MapProviderId
import com.veyo.nav.domain.model.MapThemeMode
import com.veyo.nav.domain.model.NavigationSessionSnapshot
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteOptimization
import com.veyo.nav.domain.model.RouteStep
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
        setProperty("route.optimization", s.routeOptimization.name)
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
            setProperty("route.geom.count", r.geometry.size.toString())
            r.geometry.forEachIndexed { i, pt ->
                setProperty("route.geom.$i.lat", pt.latitude.toString())
                setProperty("route.geom.$i.lon", pt.longitude.toString())
            }
            setProperty("route.steps.count", r.steps.size.toString())
            r.steps.forEachIndexed { i, step ->
                setProperty("route.step.$i.dist", step.distanceFromStartMeters.toString())
                setProperty("route.step.$i.len", step.lengthMeters.toString())
                setProperty("route.step.$i.maneuver", step.maneuver.name)
                step.roadName?.let { setProperty("route.step.$i.road", it) }
                step.instructionHint?.let { setProperty("route.step.$i.hint", it) }
                step.speedLimitKmh?.let { setProperty("route.step.$i.limit", it.toString()) }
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

        val vehicle = VehicleProfile(
            type = VehicleType.valueOf(p.getProperty("vehicle.type", VehicleType.CAR.name)),
            heightMeters = p.getProperty("vehicle.height", "1.5").toDouble(),
            widthMeters = p.getProperty("vehicle.width", "1.85").toDouble(),
            lengthMeters = p.getProperty("vehicle.length", "4.5").toDouble(),
            weightKg = p.getProperty("vehicle.weight", "1800.0").toDouble(),
            maxSpeedKmh = p.getProperty("vehicle.maxSpeed")?.toIntOrNull(),
            ferryPreference = FerryPreference.valueOf(
                p.getProperty("vehicle.ferry", FerryPreference.ALLOW.name),
            ),
        )

        val route = if (p.containsKey("route.id")) {
            val geomCount = p.getProperty("route.geom.count", "0").toInt()
            val geometry = (0 until geomCount).map { i ->
                GeoPoint(
                    latitude = p.getProperty("route.geom.$i.lat").toDouble(),
                    longitude = p.getProperty("route.geom.$i.lon").toDouble(),
                )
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
            Route(
                id = p.getProperty("route.id"),
                geometry = geometry,
                totalDistanceMeters = p.getProperty("route.distance").toDouble(),
                estimatedDurationSeconds = p.getProperty("route.duration").toLong(),
                steps = steps,
                summary = p.getProperty("route.summary", ""),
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

        val countryCount = p.getProperty("policy.countryCount", "0").toInt()
        val countryOverrides = buildMap {
            for (i in 0 until countryCount) {
                val code = p.getProperty("policy.country.$i.code") ?: continue
                val handlingStr = p.getProperty("policy.country.$i.handling") ?: continue
                runCatching { TollHandling.valueOf(handlingStr) }.getOrNull()?.let {
                    put(code.uppercase(), it)
                }
            }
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

        return NavigationSessionSnapshot(
            origin = origin,
            destination = destination,
            intermediateWaypoints = intermediateWaypoints,
            activeRoute = route,
            vehicleProfile = vehicle,
            mapTheme = MapThemeMode.valueOf(p.getProperty("map.theme", MapThemeMode.AUTO.name)),
            preferredProvider = MapProviderId.valueOf(
                p.getProperty("map.provider", MapProviderId.MAPTILER.name),
            ),
            mapTilerApiKey = p.getProperty("map.maptilerKey"),
            tomTomApiKey = p.getProperty("api.tomtomKey"),
            tollHandling = TollHandling.valueOf(
                p.getProperty("policy.tollHandling", TollHandling.WARN.name),
            ),
            countryTollOverrides = countryOverrides,
            corridorLookaheadMeters = p.getProperty("corridor.lookaheadMeters", "100000.0").toDouble(),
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
            routeOptimization = runCatching {
                RouteOptimization.valueOf(
                    p.getProperty("route.optimization", RouteOptimization.FASTEST.name),
                )
            }.getOrDefault(RouteOptimization.FASTEST),
            isLiveNavigationActive = p.getProperty("navi.liveActive", "false").toBoolean(),
            isDemoDriving = p.getProperty("demo.driving", "false").toBoolean(),
            demoProgressMeters = p.getProperty("demo.progress", "0.0").toDouble(),
            demoSpeedMultiplier = p.getProperty("demo.multiplier", "1.0").toDouble(),
            savedAtEpochMs = p.getProperty("savedAt", "0").toLong(),
        )
    }
}
