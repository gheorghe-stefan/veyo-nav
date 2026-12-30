package com.veyo.nav.domain

import com.veyo.nav.domain.model.DefaultGuidanceArbiter
import com.veyo.nav.domain.model.FusedPosition
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.domain.model.PositionSource
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.RouteStep
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DefaultGuidanceArbiterTest {

    private fun testRoute(): Route {
        val start = GeoPoint(47.3860, 9.5178)
        val turn = RouteGeometry.offsetPointMeters(start, northMeters = 500.0, eastMeters = 0.0)
        val end = RouteGeometry.offsetPointMeters(turn, northMeters = 0.0, eastMeters = 500.0)
        return Route(
            id = "voice-test",
            summary = "Voice timing test",
            totalDistanceMeters = 1_000.0,
            estimatedDurationSeconds = 60L,
            geometry = listOf(start, turn, end),
            steps = listOf(
                RouteStep(
                    distanceFromStartMeters = 0.0,
                    lengthMeters = 500.0,
                    maneuver = ManeuverType.DEPART,
                    instructionHint = "Head north",
                ),
                RouteStep(
                    distanceFromStartMeters = 500.0,
                    lengthMeters = 500.0,
                    maneuver = ManeuverType.RIGHT,
                    instructionHint = "Turn right",
                ),
                RouteStep(
                    distanceFromStartMeters = 1_000.0,
                    lengthMeters = 0.0,
                    maneuver = ManeuverType.ARRIVE,
                    instructionHint = "Arrive",
                ),
            ),
        )
    }

    @Test
    fun `skips speaking when effective speed leaves less than lead time before maneuver`() {
        val arbiter = DefaultGuidanceArbiter(minSpeakLeadSeconds = 1.5)
        val route = testRoute()
        val loc70mBeforeTurn = RouteGeometry.offsetPointMeters(route.geometry.first(), northMeters = 430.0, eastMeters = 0.0)

        // 10x demo speed on a 100 km/h road (~278 m/s): 70 m left = 0.25 s -> must NOT speak
        val tooFast = arbiter.evaluate(
            route = route,
            position = FusedPosition(
                location = loc70mBeforeTurn,
                speedMps = 278.0,
                bearingDegrees = 0.0,
                accuracyMeters = 5.0,
                confidence = 1.0,
                source = PositionSource.GNSS,
                timestampEpochMs = 1_000L,
            ),
            nowEpochMs = 1_000L,
        )
        assertNotNull(tooFast)
        assertFalse(tooFast!!.shouldSpeak)

        // Normal city speed (~10 m/s): 70 m left = 7.0 s -> SHOULD speak
        val normalSpeed = arbiter.evaluate(
            route = route,
            position = FusedPosition(
                location = loc70mBeforeTurn,
                speedMps = 10.0,
                bearingDegrees = 0.0,
                accuracyMeters = 5.0,
                confidence = 1.0,
                source = PositionSource.GNSS,
                timestampEpochMs = 2_000L,
            ),
            nowEpochMs = 2_000L,
        )
        assertNotNull(normalSpeed)
        assertTrue(normalSpeed!!.shouldSpeak)
    }

    @Test
    fun `motorway warns at 2_5km and speaks kilometers naturally while city stays tight`() {
        val start = GeoPoint(47.3860, 9.5178)
        val exit = RouteGeometry.offsetPointMeters(start, northMeters = 3_000.0, eastMeters = 0.0)
        val end = RouteGeometry.offsetPointMeters(exit, northMeters = 0.0, eastMeters = 500.0)
        val motorwayRoute = Route(
            id = "mw-test",
            summary = "Motorway test",
            totalDistanceMeters = 3_500.0,
            estimatedDurationSeconds = 120L,
            geometry = listOf(start, exit, end),
            steps = listOf(
                RouteStep(0.0, 3_000.0, ManeuverType.DEPART, speedLimitKmh = 120),
                RouteStep(3_000.0, 500.0, ManeuverType.SLIGHT_RIGHT, instructionHint = "Take exit 5", speedLimitKmh = 120),
            ),
        )
        val arbiter = DefaultGuidanceArbiter()
        val at2400m = RouteGeometry.offsetPointMeters(start, northMeters = 600.0, eastMeters = 0.0)
        val mwPreWarn = arbiter.evaluate(
            route = motorwayRoute,
            position = FusedPosition(at2400m, 33.0, 0.0, 5.0, 1.0, PositionSource.GNSS, 1_000L),
            nowEpochMs = 1_000L,
        )
        assertNotNull(mwPreWarn)
        assertTrue(mwPreWarn!!.shouldSpeak)
        assertTrue(mwPreWarn.text.startsWith("In 2.5 kilometers"), "Got: ${mwPreWarn.text}")

        val cityRoute = motorwayRoute.copy(
            id = "city-test",
            steps = listOf(
                RouteStep(0.0, 3_000.0, ManeuverType.DEPART, speedLimitKmh = 50),
                RouteStep(3_000.0, 500.0, ManeuverType.RIGHT, instructionHint = "Turn right", speedLimitKmh = 50),
            ),
        )
        val cityArbiter = DefaultGuidanceArbiter()
        val cityFar = cityArbiter.evaluate(
            route = cityRoute,
            position = FusedPosition(at2400m, 14.0, 0.0, 5.0, 1.0, PositionSource.GNSS, 1_000L),
            nowEpochMs = 1_000L,
        )
        assertNotNull(cityFar)
        assertFalse(cityFar!!.shouldSpeak)
    }

    @Test
    fun `does not get stuck on intermediate ARRIVE step in multi-waypoint route`() {
        val start = GeoPoint(47.3860, 9.5178)
        val wp = RouteGeometry.offsetPointMeters(start, northMeters = 500.0, eastMeters = 0.0)
        val nextTurn = RouteGeometry.offsetPointMeters(wp, northMeters = 500.0, eastMeters = 0.0)
        val end = RouteGeometry.offsetPointMeters(nextTurn, northMeters = 0.0, eastMeters = 500.0)
        val route = Route(
            id = "multi-leg",
            summary = "Multi-leg route",
            totalDistanceMeters = 1_500.0,
            estimatedDurationSeconds = 120L,
            geometry = listOf(start, wp, nextTurn, end),
            steps = listOf(
                RouteStep(0.0, 500.0, ManeuverType.DEPART, speedLimitKmh = 50),
                RouteStep(500.0, 0.0, ManeuverType.ARRIVE, instructionHint = "Arrive at waypoint", speedLimitKmh = 50),
                RouteStep(500.0, 500.0, ManeuverType.DEPART, speedLimitKmh = 50),
                RouteStep(1_000.0, 500.0, ManeuverType.RIGHT, instructionHint = "Turn right onto Main St", speedLimitKmh = 50),
                RouteStep(1_500.0, 0.0, ManeuverType.ARRIVE, instructionHint = "Arrive", speedLimitKmh = 50),
            ),
        )
        val arbiter = DefaultGuidanceArbiter()
        val pastWaypoint = RouteGeometry.offsetPointMeters(start, northMeters = 650.0, eastMeters = 0.0)
        val instr = arbiter.evaluate(
            route = route,
            position = FusedPosition(pastWaypoint, 14.0, 0.0, 5.0, 1.0, PositionSource.GNSS, 1_000L),
            nowEpochMs = 1_000L,
        )
        assertNotNull(instr)
        assertTrue(instr!!.maneuver == ManeuverType.RIGHT, "Expected RIGHT after waypoint, got: ${instr.maneuver} (${instr.displayText})")
        assertTrue(instr.displayText.contains("Main St"), "Got: ${instr.displayText}")
    }

    @Test
    fun `linked maneuver speaks both without stray period and exposes nextManeuver for secondary shield`() {
        val start = GeoPoint(47.3860, 9.5178)
        val turnA = RouteGeometry.offsetPointMeters(start, northMeters = 200.0, eastMeters = 0.0)
        val turnB = RouteGeometry.offsetPointMeters(turnA, northMeters = 0.0, eastMeters = 80.0)
        val end = RouteGeometry.offsetPointMeters(turnB, northMeters = 200.0, eastMeters = 0.0)
        val route = Route(
            id = "linked-turns",
            summary = "Linked turns",
            totalDistanceMeters = 480.0,
            estimatedDurationSeconds = 40L,
            geometry = listOf(start, turnA, turnB, end),
            steps = listOf(
                RouteStep(0.0, 200.0, ManeuverType.DEPART, speedLimitKmh = 50),
                RouteStep(200.0, 80.0, ManeuverType.RIGHT, roadName = "Trogenerstrasse", instructionHint = "Turn right onto Trogenerstrasse.", speedLimitKmh = 50),
                RouteStep(280.0, 200.0, ManeuverType.LEFT, instructionHint = "Turn left.", speedLimitKmh = 50),
            ),
        )
        val arbiter = DefaultGuidanceArbiter()
        val approach = RouteGeometry.offsetPointMeters(start, northMeters = 120.0, eastMeters = 0.0)
        val instr = arbiter.evaluate(
            route = route,
            position = FusedPosition(approach, 12.0, 0.0, 5.0, 1.0, PositionSource.GNSS, 1_000L),
            nowEpochMs = 1_000L,
        )
        assertNotNull(instr)
        assertTrue(instr!!.text.contains("then turn left"), "Voice should link both: ${instr.text}")
        assertFalse(instr.text.contains(".,"), "No stray period before comma: ${instr.text}")
        assertFalse(instr.displayText.contains("then", ignoreCase = true), "Main banner should stay concise: ${instr.displayText}")
        assertTrue(instr.nextManeuver == ManeuverType.LEFT, "Secondary shield should carry LEFT maneuver")

        // Right at the turn (ACTION stage, 50m away on 50 km/h road): ultra-short action without distance or street name
        val closeApproach = RouteGeometry.offsetPointMeters(start, northMeters = 150.0, eastMeters = 0.0)
        val actionInstr = arbiter.evaluate(
            route = route,
            position = FusedPosition(closeApproach, 10.0, 0.0, 5.0, 1.0, PositionSource.GNSS, 10_000L),
            nowEpochMs = 10_000L,
        )
        assertNotNull(actionInstr)
        assertTrue(actionInstr!!.text == "Turn right, then turn left", "Expected concise action prompt, got: ${actionInstr.text}")
    }
}
