package com.veyo.nav.domain.model

data class Waypoint(
    val location: GeoPoint,
    val label: String? = null,
)

enum class RouteOptimization {
    /** Minimize travel time (default). */
    FASTEST,

    /** Minimize travel distance. */
    SHORTEST,
}

/**
 * Input contract for route calculation.
 */
data class RouteRequest(
    val vehicleProfile: VehicleProfile,
    val waypoints: List<Waypoint>,
    val jurisdictionPolicy: JurisdictionPolicy = JurisdictionPolicy(),
    val allowFerries: Boolean = vehicleProfile.ferryPreference != FerryPreference.AVOID,
    val allowRailFerries: Boolean = allowFerries,
    val maxAlternatives: Int = MAX_ALTERNATIVES,
    val excludedLocations: List<GeoPoint> = emptyList(),
    val optimization: RouteOptimization = RouteOptimization.FASTEST,
    val originHeadingDegrees: Double? = null,
) {
    init {
        require(waypoints.size >= 2) {
            "RouteRequest requires at least 2 waypoints, was ${waypoints.size}"
        }
        require(maxAlternatives in 0..MAX_ALTERNATIVES) {
            "maxAlternatives must be in 0..$MAX_ALTERNATIVES, was $maxAlternatives"
        }
    }

    companion object {
        const val MAX_ALTERNATIVES: Int = 2
    }
}

enum class ManeuverType {
    DEPART,
    STRAIGHT,
    SLIGHT_LEFT,
    LEFT,
    SHARP_LEFT,
    SLIGHT_RIGHT,
    RIGHT,
    SHARP_RIGHT,
    UTURN,
    ROUNDABOUT_ENTER,
    ROUNDABOUT_EXIT,
    MERGE,
    KEEP_LEFT,
    KEEP_RIGHT,
    FERRY_BOARD,
    FERRY_EXIT,
    ARRIVE,
}

data class RouteStep(
    val distanceFromStartMeters: Double,
    val lengthMeters: Double,
    val maneuver: ManeuverType,
    val roadName: String? = null,
    val instructionHint: String? = null,
    val speedLimitKmh: Int? = null,
) {
    init {
        require(distanceFromStartMeters.isFinite() && distanceFromStartMeters >= 0.0) {
            "distanceFromStartMeters must be >= 0, was $distanceFromStartMeters"
        }
        require(lengthMeters.isFinite() && lengthMeters >= 0.0) {
            "lengthMeters must be >= 0, was $lengthMeters"
        }
        if (speedLimitKmh != null) {
            require(speedLimitKmh > 0) {
                "speedLimitKmh must be positive when specified, was $speedLimitKmh"
            }
        }
    }
}

data class SpeedLimitSegment(
    val startDistanceMeters: Double,
    val endDistanceMeters: Double,
    val speedLimitKmh: Int,
) {
    init {
        require(startDistanceMeters.isFinite() && startDistanceMeters >= 0.0) {
            "startDistanceMeters must be >= 0, was $startDistanceMeters"
        }
        require(endDistanceMeters.isFinite() && endDistanceMeters >= startDistanceMeters) {
            "endDistanceMeters must be >= startDistanceMeters, was $endDistanceMeters"
        }
        require(speedLimitKmh > 0) {
            "speedLimitKmh must be positive, was $speedLimitKmh"
        }
    }
}

data class Route(
    val id: String,
    val geometry: List<GeoPoint>,
    val totalDistanceMeters: Double,
    val estimatedDurationSeconds: Long,
    val steps: List<RouteStep>,
    val summary: String = "",
    val dynamicCorridorItems: List<CorridorTimelineItem> = emptyList(),
    val speedLimits: List<SpeedLimitSegment> = emptyList(),
) {
    init {
        require(id.isNotBlank()) { "Route id must not be blank" }
        require(totalDistanceMeters.isFinite() && totalDistanceMeters >= 0.0) {
            "totalDistanceMeters must be >= 0, was $totalDistanceMeters"
        }
        require(estimatedDurationSeconds >= 0L) {
            "estimatedDurationSeconds must be >= 0, was $estimatedDurationSeconds"
        }
    }

    fun speedLimitAt(distanceMeters: Double): Int? =
        speedLimits.firstOrNull {
            distanceMeters >= it.startDistanceMeters && distanceMeters <= it.endDistanceMeters
        }?.speedLimitKmh
}

enum class RoutingEngineSource {
    ONLINE_VALHALLA,
    OFFLINE_VALHALLA,
    STUB_FALLBACK,
}

class OfflineRoutingUnavailableException(
    val missingRegionHint: String?,
    cause: Throwable? = null,
) : RuntimeException(
    if (missingRegionHint != null) {
        "Offline and no routing pack installed covering $missingRegionHint"
    } else {
        "Offline and no routing pack installed for this route"
    },
    cause,
)

class OnlineRoutingServerException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

/**
 * Primary route plus up to 2 alternatives.
 */
data class RouteResult(
    val primary: Route,
    val alternatives: List<Route> = emptyList(),
    val source: RoutingEngineSource = RoutingEngineSource.ONLINE_VALHALLA,
) {
    init {
        require(alternatives.size <= RouteRequest.MAX_ALTERNATIVES) {
            "RouteResult allows at most ${RouteRequest.MAX_ALTERNATIVES} alternatives, was ${alternatives.size}"
        }
    }
}
