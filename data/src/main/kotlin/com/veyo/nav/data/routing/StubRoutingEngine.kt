package com.veyo.nav.data.routing

import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.RouteResult
import com.veyo.nav.domain.model.RouteStep
import com.veyo.nav.domain.port.IRoutingEngine

/**
 * In-memory stub [IRoutingEngine] for M0 contract wiring and offline tests.
 * Produces a deterministic straight-line primary route connecting the requested waypoints.
 */
class StubRoutingEngine : IRoutingEngine {

    override suspend fun calculateRoutes(request: RouteRequest): RouteResult {
        val geometry = request.waypoints.map { it.location }
        val steps = listOf(
            RouteStep(
                distanceFromStartMeters = 0.0,
                lengthMeters = STUB_ROUTE_DISTANCE_METERS,
                maneuver = ManeuverType.DEPART,
                instructionHint = "Head toward destination (stub route)",
            ),
            RouteStep(
                distanceFromStartMeters = STUB_ROUTE_DISTANCE_METERS,
                lengthMeters = 0.0,
                maneuver = ManeuverType.ARRIVE,
                instructionHint = "Arrive at destination",
            ),
        )

        val primary = Route(
            id = "stub-primary",
            geometry = geometry,
            totalDistanceMeters = STUB_ROUTE_DISTANCE_METERS,
            estimatedDurationSeconds = STUB_ROUTE_DURATION_SECONDS,
            steps = steps,
            summary = "Stub route (${request.vehicleProfile.type.name.lowercase()})",
        )

        val alternatives = (1..request.maxAlternatives).map { index ->
            primary.copy(
                id = "stub-alt-$index",
                totalDistanceMeters = STUB_ROUTE_DISTANCE_METERS + index * 2_500.0,
                estimatedDurationSeconds = STUB_ROUTE_DURATION_SECONDS + index * 180L,
                summary = "Stub alternative $index",
            )
        }

        return RouteResult(primary = primary, alternatives = alternatives)
    }

    private companion object {
        const val STUB_ROUTE_DISTANCE_METERS = 10_000.0
        const val STUB_ROUTE_DURATION_SECONDS = 600L
    }
}
