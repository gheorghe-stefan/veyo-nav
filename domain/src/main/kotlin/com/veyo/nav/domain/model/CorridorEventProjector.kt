package com.veyo.nav.domain.model

/**
 * Road-class-aware lateral distance limits for projecting corridor POIs onto a route
 * so highway petrol stations / rest areas never imply huge detours.
 */
enum class CorridorProximityPreset(
    val highwayPoiMeters: Double,
    val localPoiMeters: Double,
    val infrastructureMeters: Double,
) {
    TIGHT(highwayPoiMeters = 250.0, localPoiMeters = 550.0, infrastructureMeters = 450.0),
    NORMAL(highwayPoiMeters = 450.0, localPoiMeters = 900.0, infrastructureMeters = 750.0),
    WIDE(highwayPoiMeters = 1_200.0, localPoiMeters = 2_200.0, infrastructureMeters = 1_800.0),
}

/**
 * Geo-located European corridor event (border, toll, tunnel, car train, ferry, camper parking/fuel)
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
    val sideATerminalName: String? = null,
    val sideBTerminalName: String? = null,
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
    val ferryCount: Int = 0,
    val carTrainCount: Int = 0,
) {
    val hasTaxOrTollWarning: Boolean
        get() = tollOrVignetteCount > 0 || countries.any {
            val p = EuropeanJurisdictions.profiles[it]
            p != null && (p.requiresVignette || p.hasDistanceTolls || p.hasAlpineTunnelTolls)
        }
}

/**
 * Projects geo-located [CorridorLandmark]s and [TrafficIncident]s onto a [Route]'s distance `s`,
 * applying road-class-aware lateral proximity limits (tighter on motorways to avoid detours).
 */
class CorridorEventProjector(
    private val maxLateralDistanceMeters: Double? = null,
) {
    init {
        if (maxLateralDistanceMeters != null) {
            require(maxLateralDistanceMeters > 0.0) {
                "maxLateralDistanceMeters must be > 0, was $maxLateralDistanceMeters"
            }
        }
    }

    fun projectOntoRoute(
        route: Route,
        landmarks: Iterable<CorridorLandmark>,
        trafficIncidents: Iterable<TrafficIncident> = emptyList(),
        proximityPreset: CorridorProximityPreset = CorridorProximityPreset.NORMAL,
        waypoints: List<Pair<GeoPoint, String>> = emptyList(),
    ): List<CorridorTimelineItem> {
        if (route.geometry.size < 2) return emptyList()
        val projected = mutableListOf<CorridorTimelineItem>()

        // 1. Include dynamic route-level items (e.g., extracted directly from Valhalla /trace_attributes)
        projected.addAll(route.dynamicCorridorItems)

        // 2. Project geo-located landmarks with road-class-aware lateral limits
        for (landmark in landmarks) {
            val proj = RouteGeometry.projectOntoRoute(route, landmark.location)
            val activeStep = RouteGeometry.activeStepAt(route, proj.alongTrackMeters)
            val isHighway = (activeStep?.speedLimitKmh ?: 0) >= 100
            val allowedLateral = maxLateralDistanceMeters ?: when (landmark.type) {
                CorridorItemType.FUEL, CorridorItemType.PARKING ->
                    if (isHighway) proximityPreset.highwayPoiMeters else proximityPreset.localPoiMeters
                else -> proximityPreset.infrastructureMeters
            }
            if (proj.crossTrackMeters <= allowedLateral) {
                val (fromCountry, toCountry) = resolveBorderDirection(landmark, proj.segmentBearingDegrees)
                val directionalLabel = resolveDirectionalLabel(landmark, proj.segmentBearingDegrees)
                val alreadyDynamic = route.dynamicCorridorItems.any { existing ->
                    existing.type == landmark.type &&
                        kotlin.math.abs(existing.routeDistanceMeters - proj.alongTrackMeters) < 1_500.0
                }
                if (!alreadyDynamic) {
                    projected += CorridorTimelineItem(
                        id = landmark.id,
                        type = landmark.type,
                        routeDistanceMeters = proj.alongTrackMeters,
                        label = directionalLabel,
                        details = landmark.details,
                        location = landmark.location,
                        lengthMeters = landmark.lengthMeters,
                        fromCountryCode = fromCountry,
                        toCountryCode = toCountry,
                    )
                }
            }
        }

        // 3. Project active traffic incidents / lane closures strictly on the active route
        for (incident in trafficIncidents) {
            val dist = OnRouteTrafficMatcher.matchAlongTrackMeters(route, incident)
            if (dist != null) {
                val hazardKind = incident.resolvedHazardKind
                val itemType = if (
                    hazardKind == TrafficHazardKind.ROAD_CLOSED ||
                    hazardKind == TrafficHazardKind.LANE_CLOSED
                ) {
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
                    hazardKind = hazardKind,
                )
            }
        }

        // 4. Project intermediate waypoints (stops) onto the Route Bar
        for ((idx, wpEntry) in waypoints.withIndex()) {
            val (wpPoint, wpLabel) = wpEntry
            val proj = RouteGeometry.projectOntoRoute(route, wpPoint)
            projected += CorridorTimelineItem(
                id = "waypoint-$idx-${wpPoint.latitude}-${wpPoint.longitude}",
                type = CorridorItemType.WAYPOINT,
                routeDistanceMeters = proj.alongTrackMeters,
                label = wpLabel.ifBlank { "Waypoint ${idx + 1}" },
                details = "Stop ${idx + 1}",
                location = wpPoint,
            )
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

    private fun resolveDirectionalLabel(
        landmark: CorridorLandmark,
        travelBearingDegrees: Double,
    ): String {
        val termA = landmark.sideATerminalName ?: return landmark.label
        val termB = landmark.sideBTerminalName ?: return landmark.label
        val aToBBearing = landmark.sideABearingFromLocationDegrees ?: return "${landmark.label} ($termA → $termB)"
        val diff = kotlin.math.abs(((travelBearingDegrees - aToBBearing + 540.0) % 360.0) - 180.0)
        val (from, to) = if (diff <= 90.0) termA to termB else termB to termA
        return "${landmark.label} ($from → $to)"
    }

    fun summarizeJurisdictions(
        route: Route,
        landmarks: Iterable<CorridorLandmark>,
    ): RouteJurisdictionSummary {
        if (route.geometry.size < 2) {
            return RouteJurisdictionSummary(0, 0, 0, emptyList())
        }
        val items = projectOntoRoute(route, landmarks)
        var borders = 0
        var tolls = 0
        var tunnels = 0
        var ferries = 0
        var carTrains = 0
        val countries = LinkedHashSet<String>()

        for (item in items) {
            when (item.type) {
                CorridorItemType.BORDER -> borders++
                CorridorItemType.TOLL -> tolls++
                CorridorItemType.TUNNEL -> tunnels++
                CorridorItemType.FERRY -> ferries++
                CorridorItemType.CAR_TRAIN -> carTrains++
                else -> Unit
            }
            item.toCountryCode?.uppercase()?.let { countries += it }
        }
        return RouteJurisdictionSummary(
            borderCount = borders,
            tollOrVignetteCount = tolls,
            tunnelCount = tunnels,
            countries = countries.toList(),
            ferryCount = ferries,
            carTrainCount = carTrains,
        )
    }
}
