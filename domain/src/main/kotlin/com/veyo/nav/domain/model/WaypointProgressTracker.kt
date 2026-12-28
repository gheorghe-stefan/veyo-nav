package com.veyo.nav.domain.model

enum class WaypointProximityState {
    EN_ROUTE,
    APPROACHING,
    REACHED,
}

data class WaypointEvaluation(
    val state: WaypointProximityState,
    val distanceMeters: Double,
    val justEnteredApproaching: Boolean,
)

/**
 * Tracks vehicle approach/pass/park progress against the active intermediate waypoint so stops
 * (including large motorway rest areas like Heidiland) clear reliably instead of looping back.
 *
 * A waypoint is considered [WaypointProximityState.REACHED] when any of the following holds:
 * 1. Passing directly within `50 m` at any speed.
 * 2. Stopping or parking (`speed < 20 km/h`) within `120 m`.
 * 3. Coming within `250 m` and subsequently departing beyond `400 m`.
 */
class WaypointProgressTracker {
    private var trackedWaypoint: GeoPoint? = null
    private var closestApproachMeters: Double = Double.POSITIVE_INFINITY
    private var announcedApproaching: Boolean = false

    fun evaluate(
        position: GeoPoint,
        speedKmh: Double,
        waypoint: GeoPoint,
    ): WaypointEvaluation {
        if (waypoint != trackedWaypoint) {
            trackedWaypoint = waypoint
            closestApproachMeters = Double.POSITIVE_INFINITY
            announcedApproaching = false
        }

        val distance = RouteGeometry.distanceMeters(position, waypoint)
        if (distance < closestApproachMeters) {
            closestApproachMeters = distance
        }

        val reached =
            distance <= PASS_DIRECT_METERS ||
                (distance <= STOPPED_REACHED_METERS && speedKmh < STOPPED_MAX_SPEED_KMH) ||
                (closestApproachMeters <= APPROACH_RADIUS_METERS && distance >= DEPART_CLEAR_METERS)

        if (reached) {
            return WaypointEvaluation(
                state = WaypointProximityState.REACHED,
                distanceMeters = distance,
                justEnteredApproaching = false,
            )
        }

        if (distance <= ANNOUNCE_APPROACH_METERS) {
            val justEntered = !announcedApproaching
            announcedApproaching = true
            return WaypointEvaluation(
                state = WaypointProximityState.APPROACHING,
                distanceMeters = distance,
                justEnteredApproaching = justEntered,
            )
        }

        return WaypointEvaluation(
            state = WaypointProximityState.EN_ROUTE,
            distanceMeters = distance,
            justEnteredApproaching = false,
        )
    }

    fun reset() {
        trackedWaypoint = null
        closestApproachMeters = Double.POSITIVE_INFINITY
        announcedApproaching = false
    }

    companion object {
        const val PASS_DIRECT_METERS = 50.0
        const val STOPPED_REACHED_METERS = 120.0
        const val STOPPED_MAX_SPEED_KMH = 20.0
        const val APPROACH_RADIUS_METERS = 250.0
        const val DEPART_CLEAR_METERS = 400.0
        const val ANNOUNCE_APPROACH_METERS = 220.0
    }
}
