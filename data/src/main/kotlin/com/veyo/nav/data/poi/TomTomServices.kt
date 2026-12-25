package com.veyo.nav.data.poi

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.veyo.nav.data.network.NetworkTrafficCategory
import com.veyo.nav.data.network.NetworkTrafficTracker
import com.veyo.nav.domain.model.AccessPoint
import com.veyo.nav.domain.model.AccessPointType
import com.veyo.nav.domain.model.BoundingBox
import com.veyo.nav.domain.model.CoordinateParser
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.Poi
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.port.IPoiRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale

/**
 * Reverse geocodes any tapped map coordinate into a clean European street/town label via TomTom
 * Search API v2 (`reverseGeocode`), returning `null` cleanly when no key is set or offline.
 */
class TomTomReverseGeocoder(
    private val apiKeyProvider: () -> String?,
) {
    suspend fun reverseGeocode(point: GeoPoint): String? = withContext(Dispatchers.IO) {
        val key = apiKeyProvider()?.trim().orEmpty()
        if (key.isBlank()) return@withContext null

        val pos = String.format(Locale.US, "%.6f,%.6f", point.latitude, point.longitude)
        val keyEncoded = URLEncoder.encode(key, "UTF-8")
        val url = URL("https://api.tomtom.com/search/2/reverseGeocode/$pos.json?key=$keyEncoded&language=en-GB")

        runCatching {
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3_500
                readTimeout = 4_500
                setRequestProperty("Accept", "application/json")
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
                parseReverseGeocode(body)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    internal fun parseReverseGeocode(json: String): String? {
        val root = JsonParser.parseString(json).asJsonObject
        val first = root.getAsJsonArray("addresses")?.firstOrNull()?.asJsonObject ?: return null
        val addr = first.getAsJsonObject("address") ?: return null
        val freeform = addr.get("freeformAddress")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
        if (freeform != null) return freeform

        val parts = listOfNotNull(
            addr.get("streetName")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() },
            addr.get("municipality")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() },
            addr.get("countryCode")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() },
        )
        return parts.joinToString(", ").takeIf { it.isNotBlank() }
    }
}

/**
 * Decorates any fallback [IPoiRepository] (e.g. [HybridPoiRepository]) with TomTom Fuzzy Search v2
 * when a TomTom API key is configured, seamlessly falling back to offline/Nominatim otherwise.
 */
class TomTomSearchPoiRepository(
    private val apiKeyProvider: () -> String?,
    private val fallback: IPoiRepository,
    private val cacheFile: File? = null,
) : IPoiRepository {

    private val cacheLock = Any()
    private var cacheLoaded = false
    private val poiCache = LinkedHashMap<String, Poi>()
    private val maxCacheEntries = 1_500

    private fun ensureCacheLoaded() {
        synchronized(cacheLock) {
            if (cacheLoaded) return
            cacheLoaded = true
            val file = cacheFile ?: return
            if (!file.exists()) return
            runCatching {
                val array = JsonParser.parseString(file.readText(Charsets.UTF_8)).asJsonArray
                for (elem in array) {
                    val obj = elem.asJsonObject
                    val id = obj.get("id")?.asString ?: continue
                    val name = obj.get("name")?.asString ?: continue
                    val cat = runCatching { PoiCategory.valueOf(obj.get("category")?.asString.orEmpty()) }
                        .getOrNull() ?: continue
                    val lat = obj.get("lat")?.asDouble ?: continue
                    val lon = obj.get("lon")?.asDouble ?: continue
                    val address = obj.get("address")?.takeIf { !it.isJsonNull }?.asString
                    val desc = obj.get("description")?.takeIf { !it.isJsonNull }?.asString
                    poiCache[id] = Poi(
                        id = id,
                        name = name,
                        category = cat,
                        centroid = GeoPoint(lat, lon),
                        address = address,
                        description = desc,
                    )
                }
            }
        }
    }

    private suspend fun recordInCache(pois: List<Poi>) {
        if (pois.isEmpty() || cacheFile == null) return
        val snapshotJson = synchronized(cacheLock) {
            ensureCacheLoaded()
            var changed = false
            for (poi in pois) {
                if (poi.id.startsWith("coord-")) continue
                val prev = poiCache.put(poi.id, poi)
                if (prev != poi) changed = true
            }
            if (!changed) return@synchronized null
            while (poiCache.size > maxCacheEntries) {
                val firstKey = poiCache.keys.firstOrNull() ?: break
                poiCache.remove(firstKey)
            }
            val arr = JsonArray()
            for (poi in poiCache.values) {
                arr.add(
                    JsonObject().apply {
                        addProperty("id", poi.id)
                        addProperty("name", poi.name)
                        addProperty("category", poi.category.name)
                        addProperty("lat", poi.centroid.latitude)
                        addProperty("lon", poi.centroid.longitude)
                        poi.address?.let { addProperty("address", it) }
                        poi.description?.let { addProperty("description", it) }
                    },
                )
            }
            arr.toString()
        } ?: return

        withContext(Dispatchers.IO) {
            runCatching {
                cacheFile.parentFile?.mkdirs()
                val tmp = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
                tmp.writeText(snapshotJson, Charsets.UTF_8)
                try {
                    Files.move(
                        tmp.toPath(),
                        cacheFile.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE,
                    )
                } catch (_: Exception) {
                    Files.move(
                        tmp.toPath(),
                        cacheFile.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                    )
                }
            }
        }
    }

    private fun queryCache(
        query: String,
        bounds: BoundingBox,
        categories: Set<PoiCategory>,
    ): List<Poi> {
        if (cacheFile == null) return emptyList()
        ensureCacheLoaded()
        val normalized = query.trim()
        val hits = synchronized(cacheLock) {
            poiCache.values.filter { poi ->
                val inBounds = poi.centroid.latitude in bounds.southWest.latitude..bounds.northEast.latitude &&
                    poi.centroid.longitude in bounds.southWest.longitude..bounds.northEast.longitude
                val matchesCat = categories.isEmpty() || poi.category in categories
                val matchesQuery = normalized.length < 2 ||
                    poi.name.contains(normalized, ignoreCase = true) ||
                    (poi.address?.contains(normalized, ignoreCase = true) == true)
                inBounds && matchesCat && matchesQuery
            }
        }
        val center = GeoPoint(
            (bounds.southWest.latitude + bounds.northEast.latitude) * 0.5,
            (bounds.southWest.longitude + bounds.northEast.longitude) * 0.5,
        )
        return hits.sortedBy { RouteGeometry.distanceMeters(center, it.centroid) }
    }

    private fun mergePois(primary: List<Poi>, secondary: List<Poi>): List<Poi> {
        val merged = LinkedHashMap<String, Poi>()
        primary.forEach { merged[it.id] = it }
        secondary.forEach { poi ->
            val dup = merged.values.any { existing ->
                existing.id == poi.id ||
                    RouteGeometry.distanceMeters(existing.centroid, poi.centroid) < 120.0
            }
            if (!dup) merged[poi.id] = poi
        }
        return merged.values.toList()
    }

    override suspend fun search(
        query: String,
        bounds: BoundingBox,
        categories: Set<PoiCategory>,
    ): List<Poi> {
        val key = apiKeyProvider()?.trim().orEmpty()
        val trimmed = query.trim()

        // 1. Direct lat/lon coordinate input (works instantly even offline; enriched with address if online)
        val parsedCoord = CoordinateParser.parse(trimmed)
        if (parsedCoord != null) {
            val resolvedAddr = if (key.isNotBlank()) {
                TomTomReverseGeocoder(apiKeyProvider).reverseGeocode(parsedCoord)
            } else {
                null
            }
            val label = if (resolvedAddr != null) {
                "$resolvedAddr (${String.format(Locale.US, "%.5f, %.5f", parsedCoord.latitude, parsedCoord.longitude)})"
            } else {
                String.format(Locale.US, "Coordinates: %.5f, %.5f", parsedCoord.latitude, parsedCoord.longitude)
            }
            return listOf(
                Poi(
                    id = "coord-${parsedCoord.latitude}-${parsedCoord.longitude}",
                    name = label,
                    category = PoiCategory.CITY_CENTER,
                    centroid = parsedCoord,
                ),
            )
        }

        if (key.isBlank()) {
            val localHits = fallback.search(query, bounds, categories)
            val cachedHits = queryCache(query, bounds, categories)
            return if (cachedHits.isEmpty()) localHits else mergePois(cachedHits, localHits)
        }

        // Empty query + selected POI category => TomTom nearby categorySearch within bounds radius!
        if (trimmed.length < 2) {
            if (categories.size == 1) {
                val cat = categories.first()
                val tomTomNearby = queryTomTomCategorySearch(key, cat, bounds)
                val localHits = fallback.search(query, bounds, categories)
                if (tomTomNearby.isEmpty()) {
                    val cachedHits = queryCache(query, bounds, categories)
                    return if (cachedHits.isEmpty()) localHits else mergePois(cachedHits, localHits)
                }
                recordInCache(tomTomNearby)
                return mergePois(tomTomNearby, localHits)
            }
            val localHits = fallback.search(query, bounds, categories)
            val cachedHits = queryCache(query, bounds, categories)
            return if (cachedHits.isEmpty()) localHits else mergePois(cachedHits, localHits)
        }

        val tomTomHits = queryTomTomSearch(key, trimmed, bounds, categories)
        val openHits = fallback.search(query, bounds, categories)
        if (tomTomHits.isEmpty()) {
            val cachedHits = queryCache(query, bounds, categories)
            return if (cachedHits.isEmpty()) openHits else mergePois(cachedHits, openHits)
        }
        recordInCache(tomTomHits)

        val merged = LinkedHashMap<String, Poi>()
        tomTomHits.forEach { merged[it.id] = it }
        openHits.forEach { poi ->
            val duplicate = merged.values.any { existing ->
                existing.name.equals(poi.name, ignoreCase = true) ||
                    RouteGeometry.distanceMeters(existing.centroid, poi.centroid) < 120.0
            }
            if (!duplicate) {
                merged[poi.id] = poi
            }
        }
        return merged.values.toList()
    }

    override suspend fun resolveAccessPoint(poi: Poi, vehicleProfile: VehicleProfile): AccessPoint? =
        fallback.resolveAccessPoint(poi, vehicleProfile)

    private suspend fun queryTomTomCategorySearch(
        apiKey: String,
        category: PoiCategory,
        bounds: BoundingBox,
    ): List<Poi> = withContext(Dispatchers.IO) {
        val centerLat = (bounds.southWest.latitude + bounds.northEast.latitude) * 0.5
        val centerLon = (bounds.southWest.longitude + bounds.northEast.longitude) * 0.5
        val radiusMeters = (
            RouteGeometry.distanceMeters(
                GeoPoint(centerLat, centerLon),
                bounds.northEast,
            )
            ).toInt().coerceIn(800, 50_000)

        val categoryQuery = when (category) {
            PoiCategory.FUEL -> "petrol station"
            PoiCategory.PARKING -> "parking"
            PoiCategory.CAMPING -> "camping ground"
            PoiCategory.REST_AREA -> "rest area"
            PoiCategory.RESTAURANT -> "restaurant"
            PoiCategory.EV_CHARGING -> "electric vehicle station"
            PoiCategory.CITY_CENTER -> "city center"
        }
        val encodedCat = URLEncoder.encode(categoryQuery, "UTF-8")
        val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
        val url = URL(
            String.format(
                Locale.US,
                "https://api.tomtom.com/search/2/categorySearch/%s.json?key=%s&lat=%.5f&lon=%.5f&radius=%d&limit=40&language=en-GB",
                encodedCat,
                encodedKey,
                centerLat,
                centerLon,
                radiusMeters,
            ),
        )

        runCatching {
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4_000
                readTimeout = 5_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "VeyoNav/0.9.5")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    NetworkTrafficTracker.recordHttpExchange(NetworkTrafficCategory.OTHER, url.toString())
                    return@runCatching emptyList()
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                NetworkTrafficTracker.recordHttpExchange(
                    category = NetworkTrafficCategory.OTHER,
                    urlString = url.toString(),
                    responseBodyBytes = body.toByteArray(Charsets.UTF_8).size.toLong(),
                )
                parseSearchResponse(body, setOf(category))
            } finally {
                conn.disconnect()
            }
        }.getOrElse { emptyList() }
    }

    private suspend fun queryTomTomSearch(
        apiKey: String,
        query: String,
        bounds: BoundingBox,
        categories: Set<PoiCategory>,
    ): List<Poi> = withContext(Dispatchers.IO) {
        val centerLat = (bounds.southWest.latitude + bounds.northEast.latitude) * 0.5
        val centerLon = (bounds.southWest.longitude + bounds.northEast.longitude) * 0.5
        val encodedQuery = URLEncoder.encode(query, "UTF-8")
        val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
        val url = URL(
            String.format(
                Locale.US,
                "https://api.tomtom.com/search/2/search/%s.json?key=%s&lat=%.5f&lon=%.5f&limit=10&typeahead=true&language=en-GB",
                encodedQuery,
                encodedKey,
                centerLat,
                centerLon,
            ),
        )

        runCatching {
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4_000
                readTimeout = 5_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "VeyoNav/0.9.5")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    NetworkTrafficTracker.recordHttpExchange(NetworkTrafficCategory.OTHER, url.toString())
                    return@runCatching emptyList()
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                NetworkTrafficTracker.recordHttpExchange(
                    category = NetworkTrafficCategory.OTHER,
                    urlString = url.toString(),
                    responseBodyBytes = body.toByteArray(Charsets.UTF_8).size.toLong(),
                )
                parseSearchResponse(body, categories)
            } finally {
                conn.disconnect()
            }
        }.getOrElse { emptyList() }
    }

    internal fun parseSearchResponse(
        json: String,
        categories: Set<PoiCategory>,
    ): List<Poi> {
        val root = JsonParser.parseString(json).asJsonObject
        val results = root.getAsJsonArray("results") ?: return emptyList()
        val pois = mutableListOf<Poi>()

        for (elem in results) {
            val obj = elem.asJsonObject
            val id = obj.get("id")?.asString ?: continue
            val pos = obj.getAsJsonObject("position") ?: continue
            val lat = pos.get("lat")?.asDouble ?: continue
            val lon = pos.get("lon")?.asDouble ?: continue
            val centroid = GeoPoint(lat, lon)

            val poiObj = obj.getAsJsonObject("poi")
            val addrObj = obj.getAsJsonObject("address")
            val name = poiObj?.get("name")?.takeIf { !it.isJsonNull }?.asString
                ?: addrObj?.get("freeformAddress")?.takeIf { !it.isJsonNull }?.asString
                ?: continue
            val addrHint = addrObj?.get("municipality")?.takeIf { !it.isJsonNull }?.asString
            val displayName = if (poiObj != null && addrHint != null && addrHint !in name) {
                "$name, $addrHint"
            } else {
                name
            }

            val catStr = poiObj?.getAsJsonArray("categories")
                ?.joinToString(" ") { it.asString.lowercase() }
                .orEmpty()
            val mappedCategory = when {
                "camp" in catStr || "caravan" in catStr -> PoiCategory.CAMPING
                "petrol" in catStr || "fuel" in catStr || "gas" in catStr -> PoiCategory.FUEL
                "electric" in catStr || "charging" in catStr -> PoiCategory.EV_CHARGING
                "rest area" in catStr || "service" in catStr -> PoiCategory.REST_AREA
                "parking" in catStr -> PoiCategory.PARKING
                "restaurant" in catStr || "cafe" in catStr || "food" in catStr -> PoiCategory.RESTAURANT
                else -> PoiCategory.CITY_CENTER
            }
            if (categories.isNotEmpty() && mappedCategory !in categories) continue

            val entryPoints = obj.getAsJsonArray("entryPoints")
            val accessPoints = buildList {
                if (entryPoints != null && entryPoints.size() > 0) {
                    val epPos = entryPoints[0].asJsonObject.getAsJsonObject("position")
                    val epLat = epPos?.get("lat")?.asDouble
                    val epLon = epPos?.get("lon")?.asDouble
                    if (epLat != null && epLon != null) {
                        add(
                            AccessPoint(
                                location = GeoPoint(epLat, epLon),
                                type = AccessPointType.ENTRANCE,
                                label = "Main Entrance",
                            ),
                        )
                    }
                }
            }

            val freeformAddress = addrObj?.get("freeformAddress")
                ?.takeIf { !it.isJsonNull }
                ?.asString
                ?.takeIf { it.isNotBlank() }
            val rawCategories = poiObj?.getAsJsonArray("categories")
                ?.mapNotNull { it.takeIf { !it.isJsonNull }?.asString?.trim() }
                ?.filter { it.isNotBlank() }
                ?.distinct()
                ?.take(2)
                .orEmpty()
            val phone = poiObj?.get("phone")
                ?.takeIf { !it.isJsonNull }
                ?.asString
                ?.takeIf { it.isNotBlank() }
            val detailParts = buildList {
                if (rawCategories.isNotEmpty()) {
                    add(
                        rawCategories.joinToString(" · ") { cat ->
                            cat.replaceFirstChar { ch -> ch.uppercaseChar() }
                        },
                    )
                }
                if (phone != null) add(phone)
            }
            val poiDescription = detailParts.joinToString(" • ").takeIf { it.isNotBlank() }

            pois += Poi(
                id = "tt-poi-$id",
                name = displayName,
                category = mappedCategory,
                centroid = centroid,
                accessPoints = accessPoints,
                address = freeformAddress,
                description = poiDescription,
            )
        }
        return pois
    }
}
