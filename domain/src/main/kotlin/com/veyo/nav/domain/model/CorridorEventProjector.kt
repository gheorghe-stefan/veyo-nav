package com.veyo.nav.domain.model

/**
 * Geo-located European corridor event (border, toll, tunnel, camper parking/rest area)
 * that can be projected onto any active [Route] polyline to populate the Corridor Rail.
 */
data class CorridorLandmark(
    val id: String,
    val type: CorridorItemType,
    val location: GeoPoint,
    val label: String,
    val details: String? = null,
    val countryCode: String? = null,
    val lengthMeters: Double = 0.0,
    val sideACountryCode: String? = null,
    val sideBCountryCode: String? = null,
    val sideABearingFromLocationDegrees: Double? = null,
)

/**
 * High-level summary of borders, tolls, and tunnels encountered along a [Route].
 */
data class RouteJurisdictionSummary(
    val borderCount: Int,
    val tollOrVignetteCount: Int,
    val tunnelCount: Int,
    val countries: List<String>,
) {
    val hasTaxOrTollWarning: Boolean
        get() = tollOrVignetteCount > 0 || countries.any {
            val p = EuropeanJurisdictions.profiles[it]
            p != null && (p.requiresVignette || p.hasDistanceTolls || p.hasAlpineTunnelTolls)
        }
}

/**
 * Projects geo-located [CorridorLandmark]s and [TrafficIncident]s onto a [Route]'s distance `s`
 * (keeping only events within [maxLateralDistanceMeters] of the route geometry).
 */
class CorridorEventProjector(
    private val maxLateralDistanceMeters: Double = 2_500.0,
) {
    init {
        require(maxLateralDistanceMeters > 0.0) {
            "maxLateralDistanceMeters must be > 0, was $maxLateralDistanceMeters"
        }
    }

    fun projectOntoRoute(
        route: Route,
        landmarks: Iterable<CorridorLandmark>,
        trafficIncidents: Iterable<TrafficIncident> = emptyList(),
    ): List<CorridorTimelineItem> {
        if (route.geometry.size < 2) return emptyList()
        val projected = mutableListOf<CorridorTimelineItem>()

        for (landmark in landmarks) {
            val proj = RouteGeometry.projectOntoRoute(route, landmark.location)
            if (proj.crossTrackMeters <= maxLateralDistanceMeters) {
                val (fromCountry, toCountry) = resolveBorderDirection(landmark, proj.segmentBearingDegrees)
                projected += CorridorTimelineItem(
                    id = landmark.id,
                    type = landmark.type,
                    routeDistanceMeters = proj.alongTrackMeters,
                    label = landmark.label,
                    details = landmark.details,
                    location = landmark.location,
                    lengthMeters = landmark.lengthMeters,
                    fromCountryCode = fromCountry,
                    toCountryCode = toCountry,
                )
            }
        }

        for (incident in trafficIncidents) {
            val dist = incident.routeDistanceMeters ?: run {
                val proj = RouteGeometry.projectOntoRoute(route, incident.location)
                if (proj.crossTrackMeters <= maxLateralDistanceMeters) proj.alongTrackMeters else null
            }
            if (dist != null) {
                val itemType = if (incident.severity == TrafficSeverity.CLOSED) {
                    CorridorItemType.CLOSED_LANE
                } else {
                    CorridorItemType.TRAFFIC
                }
                projected += CorridorTimelineItem(
                    id = incident.id,
                    type = itemType,
                    routeDistanceMeters = dist,
                    label = incident.description,
                    details = "+${(incident.delaySeconds / 60L).coerceAtLeast(1L)} min",
                    location = incident.location,
                    lengthMeters = incident.lengthMeters,
                )
            }
        }

        return projected.sortedWith(
            compareBy<CorridorTimelineItem> { it.routeDistanceMeters }.thenBy { it.id },
        )
    }

    private fun resolveBorderDirection(
        landmark: CorridorLandmark,
        travelBearingDegrees: Double,
    ): Pair<String?, String?> {
        val a = landmark.sideACountryCode ?: return null to landmark.countryCode
        val b = landmark.sideBCountryCode ?: return null to landmark.countryCode
        val aToBBearing = landmark.sideABearingFromLocationDegrees ?: return a to b
        val diff = kotlin.math.abs(((travelBearingDegrees - aToBBearing + 540.0) % 360.0) - 180.0)
        return if (diff <= 90.0) a to b else b to a
    }

    fun summarizeJurisdictions(
        route: Route,
        landmarks: Iterable<CorridorLandmark>,
    ): RouteJurisdictionSummary {
        if (route.geometry.size < 2) {
            return RouteJurisdictionSummary(0, 0, 0, emptyList())
        }
        var borders = 0
        var tolls = 0
        var tunnels = 0
        val countries = LinkedHashSet<String>()

        for (landmark in landmarks) {
            val proj = RouteGeometry.projectOntoRoute(route, landmark.location)
            if (proj.crossTrackMeters <= maxLateralDistanceMeters) {
                when (landmark.type) {
                    CorridorItemType.BORDER -> borders++
                    CorridorItemType.TOLL -> tolls++
                    CorridorItemType.TUNNEL -> tunnels++
                    else -> Unit
                }
                landmark.countryCode?.uppercase()?.let { countries += it }
            }
        }
        return RouteJurisdictionSummary(
            borderCount = borders,
            tollOrVignetteCount = tolls,
            tunnelCount = tunnels,
            countries = countries.toList(),
        )
    }
}
