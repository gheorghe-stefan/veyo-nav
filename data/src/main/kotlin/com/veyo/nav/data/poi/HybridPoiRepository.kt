package com.veyo.nav.data.poi

import com.google.gson.JsonParser
import com.veyo.nav.data.network.NetworkTrafficCategory
import com.veyo.nav.data.network.NetworkTrafficTracker
import com.veyo.nav.domain.model.AccessPoint
import com.veyo.nav.domain.model.AccessPointResolver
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
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Curated offline European touring POI seed dataset (campings, camper parkings, restaurants,
 * city centers) with separate vehicle-usable [AccessPoint] entrance/parking coordinates.
 */
object SeededEuropeanPoiCatalog {
    val pois: List<Poi> = listOf(
        Poi(
            id = "camping-seecamping-bregenz",
            name = "Seecamping Bregenz",
            category = PoiCategory.CAMPING,
            centroid = GeoPoint(47.4985, 9.7135),
            accessPoints = listOf(
                AccessPoint(
                    location = GeoPoint(47.4979, 9.7146),
                    type = AccessPointType.GATE,
                    label = "Camper Check-in Gate",
                    maxHeightMeters = 3.8,
                    maxLengthMeters = 9.0,
                ),
            ),
        ),
        Poi(
            id = "camping-altenrhein",
            name = "Camping Altenrhein (Bodensee)",
            category = PoiCategory.CAMPING,
            centroid = GeoPoint(47.4912, 9.5468),
            accessPoints = listOf(
                AccessPoint(
                    location = GeoPoint(47.4906, 9.5459),
                    type = AccessPointType.GATE,
                    label = "Main Campsite Entrance",
                    maxHeightMeters = 3.6,
                    maxLengthMeters = 8.5,
                ),
            ),
        ),
        Poi(
            id = "camping-appenzell-eischen",
            name = "Camping Eischen Appenzell",
            category = PoiCategory.CAMPING,
            centroid = GeoPoint(47.3340, 9.4182),
            accessPoints = listOf(
                AccessPoint(
                    location = GeoPoint(47.3335, 9.4176),
                    type = AccessPointType.GATE,
                    label = "Camper Driveway",
                    maxHeightMeters = 3.5,
                    maxLengthMeters = 8.0,
                ),
            ),
        ),
        Poi(
            id = "parking-stgallen-center",
            name = "St. Gallen City Parking & Camper Lot",
            category = PoiCategory.PARKING,
            centroid = GeoPoint(47.4245, 9.3767),
            accessPoints = listOf(
                AccessPoint(
                    location = GeoPoint(47.4238, 9.3752),
                    type = AccessPointType.PARKING,
                    label = "Underground Garage (2.0m max)",
                    maxHeightMeters = 2.0,
                    maxLengthMeters = 5.2,
                ),
                AccessPoint(
                    location = GeoPoint(47.4272, 9.3814),
                    type = AccessPointType.PARKING,
                    label = "Surface Camper Parking (3.8m)",
                    maxHeightMeters = 3.8,
                    maxLengthMeters = 8.5,
                ),
            ),
        ),
        Poi(
            id = "parking-altstaetten-camper",
            name = "Altstätten Stellplatz & Parking",
            category = PoiCategory.PARKING,
            centroid = GeoPoint(47.3782, 9.5464),
            accessPoints = listOf(
                AccessPoint(
                    location = GeoPoint(47.3779, 9.5471),
                    type = AccessPointType.PARKING,
                    label = "Open Camper Bays",
                    maxHeightMeters = 4.0,
                    maxLengthMeters = 9.0,
                ),
            ),
        ),
        Poi(
            id = "rest-area-rheintal-a13",
            name = "A13 Raststätte Rheintal",
            category = PoiCategory.REST_AREA,
            centroid = GeoPoint(47.2584, 9.5122),
            accessPoints = listOf(
                AccessPoint(
                    location = GeoPoint(47.2580, 9.5128),
                    type = AccessPointType.PARKING,
                    label = "Camper & Coach Lane",
                    maxHeightMeters = 4.2,
                    maxLengthMeters = 12.0,
                ),
            ),
        ),
        Poi(
            id = "restaurant-sonne-altstaetten",
            name = "Gasthof Sonne Altstätten",
            category = PoiCategory.RESTAURANT,
            centroid = GeoPoint(47.3774, 9.5450),
            accessPoints = listOf(
                AccessPoint(
                    location = GeoPoint(47.3771, 9.5458),
                    type = AccessPointType.PARKING,
                    label = "Guest Parking Lot",
                    maxHeightMeters = 3.2,
                    maxLengthMeters = 7.0,
                ),
            ),
        ),
        Poi(
            id = "restaurant-kornhaus-rorschach",
            name = "Kornhaus Restaurant Rorschach",
            category = PoiCategory.RESTAURANT,
            centroid = GeoPoint(47.4796, 9.4910),
            accessPoints = listOf(
                AccessPoint(
                    location = GeoPoint(47.4790, 9.4895),
                    type = AccessPointType.PARKING,
                    label = "Harbor Surface Parking",
                    maxHeightMeters = 3.5,
                    maxLengthMeters = 7.5,
                ),
            ),
        ),
        Poi(
            id = "city-stgallen",
            name = "St. Gallen City Center",
            category = PoiCategory.CITY_CENTER,
            centroid = GeoPoint(47.4245, 9.3767),
            accessPoints = listOf(
                AccessPoint(
                    location = GeoPoint(47.4258, 9.3792),
                    type = AccessPointType.PARKING,
                    label = "Ring Road Arrival Lot",
                    maxHeightMeters = 3.5,
                    maxLengthMeters = 7.5,
                ),
            ),
        ),
        Poi(
            id = "city-bregenz",
            name = "Bregenz City Center",
            category = PoiCategory.CITY_CENTER,
            centroid = GeoPoint(47.5031, 9.7471),
            accessPoints = listOf(
                AccessPoint(
                    location = GeoPoint(47.5042, 9.7438),
                    type = AccessPointType.PARKING,
                    label = "West Harbor Lot",
                    maxHeightMeters = 3.5,
                    maxLengthMeters = 7.5,
                ),
            ),
        ),
        Poi(
            id = "city-zurich",
            name = "Zurich City Center",
            category = PoiCategory.CITY_CENTER,
            centroid = GeoPoint(47.3769, 8.5417),
            accessPoints = listOf(
                AccessPoint(
                    location = GeoPoint(47.3782, 8.5380),
                    type = AccessPointType.PARKING,
                    label = "Park & Ride Surface Lot",
                    maxHeightMeters = 3.2,
                    maxLengthMeters = 7.0,
                ),
            ),
        ),
        Poi(
            id = "city-chur",
            name = "Chur City Center",
            category = PoiCategory.CITY_CENTER,
            centroid = GeoPoint(46.8508, 9.5320),
            accessPoints = listOf(
                AccessPoint(
                    location = GeoPoint(46.8524, 9.5292),
                    type = AccessPointType.PARKING,
                    label = "Obere Au Camper Parking",
                    maxHeightMeters = 3.8,
                    maxLengthMeters = 9.0,
                ),
            ),
        ),
    )
}

/**
 * Offline-first [IPoiRepository] combining instant local search with optional Nominatim online
 * fallback when a non-empty text query is entered and network is reachable.
 */
class HybridPoiRepository(
    private val offlinePois: List<Poi> = SeededEuropeanPoiCatalog.pois,
    private val enableOnlineNominatim: Boolean = true,
    private val connectTimeoutMs: Int = 3_500,
    private val readTimeoutMs: Int = 4_500,
) : IPoiRepository {

    override suspend fun search(
        query: String,
        bounds: BoundingBox,
        categories: Set<PoiCategory>,
    ): List<Poi> {
        val normalized = query.trim()

        // Direct lat/lon coordinate entry works 100% offline
        val coord = CoordinateParser.parse(normalized)
        if (coord != null) {
            return listOf(
                Poi(
                    id = "coord-${coord.latitude}-${coord.longitude}",
                    name = String.format(java.util.Locale.US, "Coordinates: %.5f, %.5f", coord.latitude, coord.longitude),
                    category = PoiCategory.CITY_CENTER,
                    centroid = coord,
                ),
            )
        }

        val center = GeoPoint(
            latitude = (bounds.southWest.latitude + bounds.northEast.latitude) / 2.0,
            longitude = (bounds.southWest.longitude + bounds.northEast.longitude) / 2.0,
        )

        val localMatches = offlinePois
            .filter { poi ->
                val matchesCategory = categories.isEmpty() || poi.category in categories
                val matchesQuery = normalized.isEmpty() ||
                    poi.name.contains(normalized, ignoreCase = true) ||
                    poi.category.name.contains(normalized, ignoreCase = true)
                matchesCategory && matchesQuery
            }
            .sortedBy { RouteGeometry.distanceMeters(center, it.centroid) }

        if (!enableOnlineNominatim || normalized.length < 2) {
            return localMatches
        }

        val nominatimMatches = runCatching { queryNominatim(normalized, bounds, categories) }
            .getOrElse { emptyList() }
        val onlineMatches = if (nominatimMatches.isNotEmpty()) {
            nominatimMatches
        } else {
            runCatching { queryPhoton(normalized, center, categories) }.getOrElse { emptyList() }
        }

        val merged = LinkedHashMap<String, Poi>()
        localMatches.forEach { merged[it.id] = it }
        onlineMatches.forEach { poi ->
            val duplicate = merged.values.any { existing ->
                existing.name.equals(poi.name, ignoreCase = true) ||
                    RouteGeometry.distanceMeters(existing.centroid, poi.centroid) < 120.0
            }
            if (!duplicate) {
                merged[poi.id] = poi
            }
        }
        return merged.values.sortedBy { RouteGeometry.distanceMeters(center, it.centroid) }
    }

    override suspend fun resolveAccessPoint(
        poi: Poi,
        vehicleProfile: VehicleProfile,
    ): AccessPoint? = AccessPointResolver.resolve(poi, vehicleProfile)

    private suspend fun queryNominatim(
        query: String,
        bounds: BoundingBox,
        categories: Set<PoiCategory>,
    ): List<Poi> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val viewbox = "${bounds.southWest.longitude},${bounds.northEast.latitude}," +
            "${bounds.northEast.longitude},${bounds.southWest.latitude}"
        val url = URL(
            "https://nominatim.openstreetmap.org/search?q=$encoded&format=jsonv2&limit=8&viewbox=$viewbox",
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            setRequestProperty("User-Agent", "VeyoNav/0.9.5 (Android)")
            setRequestProperty("Accept", "application/json")
        }

        try {
            if (conn.responseCode !in 200..299) {
                NetworkTrafficTracker.recordHttpExchange(NetworkTrafficCategory.OTHER, url.toString())
                return@withContext emptyList()
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            NetworkTrafficTracker.recordHttpExchange(
                category = NetworkTrafficCategory.OTHER,
                urlString = url.toString(),
                responseBodyBytes = body.toByteArray(Charsets.UTF_8).size.toLong(),
            )
            val array = JsonParser.parseString(body).asJsonArray
            val results = mutableListOf<Poi>()
            for (elem in array) {
                val obj = elem.asJsonObject
                val lat = obj.get("lat")?.asString?.toDoubleOrNull() ?: continue
                val lon = obj.get("lon")?.asString?.toDoubleOrNull() ?: continue
                val fullDisplay = obj.get("display_name")?.asString?.trim().orEmpty()
                val displayName = if (fullDisplay.isNotBlank()) {
                    fullDisplay.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(3).joinToString(", ")
                } else {
                    obj.get("name")?.asString?.takeIf { it.isNotBlank() } ?: continue
                }
                val osmType = obj.get("type")?.asString.orEmpty().lowercase()
                val category = inferCategory(osmType, categories)
                if (categories.isNotEmpty() && category !in categories) continue
                results += Poi(
                    id = "osm-${obj.get("place_id")?.asString ?: "$lat-$lon"}",
                    name = displayName,
                    category = category,
                    centroid = GeoPoint(lat, lon),
                )
            }
            results
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun queryPhoton(
        query: String,
        center: GeoPoint,
        categories: Set<PoiCategory>,
    ): List<Poi> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = URL(
            String.format(
                java.util.Locale.US,
                "https://photon.komoot.io/api/?q=%s&lat=%.5f&lon=%.5f&limit=8",
                encoded,
                center.latitude,
                center.longitude,
            ),
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            setRequestProperty("User-Agent", "VeyoNav/0.9.5 (Android)")
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (conn.responseCode !in 200..299) {
                NetworkTrafficTracker.recordHttpExchange(NetworkTrafficCategory.OTHER, url.toString())
                return@withContext emptyList()
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            NetworkTrafficTracker.recordHttpExchange(
                category = NetworkTrafficCategory.OTHER,
                urlString = url.toString(),
                responseBodyBytes = body.toByteArray(Charsets.UTF_8).size.toLong(),
            )
            val features = JsonParser.parseString(body).asJsonObject.getAsJsonArray("features")
                ?: return@withContext emptyList()
            val results = mutableListOf<Poi>()
            for (elem in features) {
                val obj = elem.asJsonObject
                val coords = obj.getAsJsonObject("geometry")?.getAsJsonArray("coordinates") ?: continue
                if (coords.size() < 2) continue
                val lon = coords[0].asDouble
                val lat = coords[1].asDouble
                val props = obj.getAsJsonObject("properties") ?: continue
                val parts = listOfNotNull(
                    props.get("name")?.takeIf { !it.isJsonNull }?.asString,
                    props.get("street")?.takeIf { !it.isJsonNull }?.asString?.let { st ->
                        val hn = props.get("housenumber")?.takeIf { !it.isJsonNull }?.asString
                        if (hn != null) "$st $hn" else st
                    },
                    props.get("city")?.takeIf { !it.isJsonNull }?.asString,
                    props.get("country")?.takeIf { !it.isJsonNull }?.asString,
                ).distinct()
                val label = parts.joinToString(", ").takeIf { it.isNotBlank() } ?: continue
                val osmVal = props.get("osm_value")?.takeIf { !it.isJsonNull }?.asString.orEmpty().lowercase()
                val category = inferCategory(osmVal, categories)
                if (categories.isNotEmpty() && category !in categories) continue
                results += Poi(
                    id = "photon-${props.get("osm_id")?.asString ?: "$lat-$lon"}",
                    name = label,
                    category = category,
                    centroid = GeoPoint(lat, lon),
                )
            }
            results
        } finally {
            conn.disconnect()
        }
    }

    private fun inferCategory(osmType: String, requestedCategories: Set<PoiCategory>): PoiCategory =
        when {
            osmType.contains("camp") || osmType.contains("caravan") -> PoiCategory.CAMPING
            osmType.contains("parking") -> PoiCategory.PARKING
            osmType.contains("restaurant") || osmType.contains("cafe") -> PoiCategory.RESTAURANT
            osmType.contains("fuel") -> PoiCategory.FUEL
            osmType.contains("city") || osmType.contains("town") || osmType.contains("village") ->
                PoiCategory.CITY_CENTER
            requestedCategories.size == 1 -> requestedCategories.first()
            else -> PoiCategory.CITY_CENTER
        }
}
