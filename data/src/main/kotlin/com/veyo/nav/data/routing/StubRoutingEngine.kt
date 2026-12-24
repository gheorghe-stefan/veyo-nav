package com.veyo.nav.data.routing

import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.RouteResult
import com.veyo.nav.domain.model.RouteStep
import com.veyo.nav.domain.model.VehicleType
import com.veyo.nav.domain.port.IRoutingEngine
import kotlin.math.roundToLong

/**
 * Deterministic stub [IRoutingEngine] for M0/M1 offline UI and Demo Drive testing.
 * Generates a realistic multi-segment paved-road polyline with European speed limits.
 */
class StubRoutingEngine : IRoutingEngine {

    override suspend fun calculateRoutes(request: RouteRequest): RouteResult {
        val points = request.waypoints.map { it.location }
        val highwaySpeed = if (request.vehicleProfile.type == VehicleType.CAMPER) 100 else 120

        val primary = buildMultiLegRoute(
            id = "stub-primary",
            waypoints = points,
            curveOffsetFactor = 0.06,
            highwaySpeedKmh = highwaySpeed,
            summary = "Paved route (${request.vehicleProfile.type.name.lowercase()})",
        )

        val alternatives = (1..request.maxAlternatives).map { index ->
            val sign = if (index % 2 == 1) -1.0 else 1.0
            buildMultiLegRoute(
                id = "stub-alt-$index",
                waypoints = points,
                curveOffsetFactor = sign * (0.12 + index * 0.04),
                highwaySpeedKmh = (highwaySpeed - 10).coerceAtLeast(80),
                summary = "Alternative $index",
            )
        }

        return RouteResult(primary = primary, alternatives = alternatives)
    }

    private fun buildMultiLegRoute(
        id: String,
        waypoints: List<GeoPoint>,
        curveOffsetFactor: Double,
        highwaySpeedKmh: Int,
        summary: String,
    ): Route {
        val fullGeometry = mutableListOf<GeoPoint>()
        val fullSteps = mutableListOf<RouteStep>()
        var cumulativeDistance = 0.0
        var totalDuration = 0L

        for (legIndex in 0 until waypoints.lastIndex) {
            val leg = buildSyntheticLeg(
                origin = waypoints[legIndex],
                destination = waypoints[legIndex + 1],
                curveOffsetFactor = curveOffsetFactor,
                highwaySpeedKmh = highwaySpeedKmh,
                legNumber = legIndex + 1,
                totalLegs = waypoints.lastIndex,
                startDistanceOffset = cumulativeDistance,
            )
            if (fullGeometry.isNotEmpty() && leg.geometry.isNotEmpty() && fullGeometry.last() == leg.geometry.first()) {
                fullGeometry.addAll(leg.geometry.drop(1))
            } else {
                fullGeometry.addAll(leg.geometry)
            }
            fullSteps.addAll(leg.steps)
            cumulativeDistance += leg.totalDistanceMeters
            totalDuration += leg.estimatedDurationSeconds
        }

        fullSteps += RouteStep(
            distanceFromStartMeters = cumulativeDistance,
            lengthMeters = 0.0,
            maneuver = ManeuverType.ARRIVE,
            roadName = null,
            instructionHint = "Arrive at destination",
            speedLimitKmh = 30,
        )

        return Route(
            id = id,
            geometry = fullGeometry,
            totalDistanceMeters = cumulativeDistance,
            estimatedDurationSeconds = totalDuration.coerceAtLeast(1L),
            steps = fullSteps,
            summary = summary,
        )
    }

    private fun buildSyntheticLeg(
        origin: GeoPoint,
        destination: GeoPoint,
        curveOffsetFactor: Double,
        highwaySpeedKmh: Int,
        legNumber: Int,
        totalLegs: Int,
        startDistanceOffset: Double,
    ): Route {
        val dLat = destination.latitude - origin.latitude
        val dLon = destination.longitude - origin.longitude
        val perpLat = -dLon * curveOffsetFactor
        val perpLon = dLat * curveOffsetFactor

        val p1 = GeoPoint(
            latitude = (origin.latitude + dLat * 0.20 + perpLat * 0.4).coerceIn(-89.9, 89.9),
            longitude = (origin.longitude + dLon * 0.20 + perpLon * 0.4).coerceIn(-179.9, 179.9),
        )
        val p2 = GeoPoint(
            latitude = (origin.latitude + dLat * 0.55 + perpLat).coerceIn(-89.9, 89.9),
            longitude = (origin.longitude + dLon * 0.55 + perpLon).coerceIn(-179.9, 179.9),
        )
        val p3 = GeoPoint(
            latitude = (origin.latitude + dLat * 0.85 + perpLat * 0.35).coerceIn(-89.9, 89.9),
            longitude = (origin.longitude + dLon * 0.85 + perpLon * 0.35).coerceIn(-179.9, 179.9),
        )

        val geometry = listOf(origin, p1, p2, p3, destination)
        val s1 = RouteGeometry.distanceMeters(origin, p1)
        val s2 = RouteGeometry.distanceMeters(p1, p2)
        val s3 = RouteGeometry.distanceMeters(p2, p3)
        val s4 = RouteGeometry.distanceMeters(p3, destination)
        val legDistance = s1 + s2 + s3 + s4
        val legTag = if (totalLegs > 1) " (Leg $legNumber)" else ""

        val steps = listOf(
            RouteStep(
                distanceFromStartMeters = startDistanceOffset,
                lengthMeters = s1,
                maneuver = if (legNumber == 1) ManeuverType.DEPART else ManeuverType.STRAIGHT,
                roadName = "Local Access Road",
                instructionHint = "Head onto Local Access Road$legTag",
                speedLimitKmh = 50,
            ),
            RouteStep(
                distanceFromStartMeters = startDistanceOffset + s1,
                lengthMeters = s2,
                maneuver = ManeuverType.SLIGHT_RIGHT,
                roadName = "Regional Connector",
                instructionHint = "Keep right onto Regional Connector$legTag",
                speedLimitKmh = 80,
            ),
            RouteStep(
                distanceFromStartMeters = startDistanceOffset + s1 + s2,
                lengthMeters = s3,
                maneuver = ManeuverType.MERGE,
                roadName = "European Motorway",
                instructionHint = "Merge onto European Motorway$legTag",
                speedLimitKmh = highwaySpeedKmh,
            ),
            RouteStep(
                distanceFromStartMeters = startDistanceOffset + s1 + s2 + s3,
                lengthMeters = s4,
                maneuver = ManeuverType.RIGHT,
                roadName = "Approach Road",
                instructionHint = if (legNumber < totalLegs) {
                    "Continue to stop $legNumber"
                } else {
                    "Exit right toward destination"
                },
                speedLimitKmh = 50,
            ),
        )

        val durationSeconds = (
            s1 / (50.0 / 3.6) +
                s2 / (80.0 / 3.6) +
                s3 / (highwaySpeedKmh / 3.6) +
                s4 / (50.0 / 3.6)
            ).roundToLong().coerceAtLeast(1L)

        return Route(
            id = "leg-$legNumber",
            geometry = geometry,
            totalDistanceMeters = legDistance,
            estimatedDurationSeconds = durationSeconds,
            steps = steps,
        )
    }
}
