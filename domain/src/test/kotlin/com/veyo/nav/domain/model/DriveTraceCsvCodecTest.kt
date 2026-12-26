package com.veyo.nav.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DriveTraceCsvCodecTest {

    @Test
    fun `formatRow produces compact CSV under 65 bytes and round-trips cleanly`() {
        val original = listOf(
            FusedPosition(
                location = GeoPoint(47.386051, 9.517826),
                speedMps = 22.22,
                bearingDegrees = 178.4,
                accuracyMeters = 4.2,
                confidence = 0.96,
                source = PositionSource.GNSS,
                timestampEpochMs = 1_798_309_000_000L,
            ),
            FusedPosition(
                location = GeoPoint(46.872100, 9.865400),
                speedMps = 19.50,
                bearingDegrees = 152.0,
                accuracyMeters = 25.0,
                confidence = 0.75,
                source = PositionSource.DEAD_RECKONING,
                timestampEpochMs = 1_798_309_010_000L,
            ),
        )

        val rows = original.mapIndexed { idx, pos ->
            val r = DriveTraceCsvCodec.formatRow(pos, satellitesUsed = if (idx == 0) 18 else 0)
            assertTrue(r.length <= 65, "Expected compact CSV row, got ${r.length}: $r")
            r
        }
        val csv = buildString {
            appendLine(DriveTraceCsvCodec.HEADER)
            rows.forEach { appendLine(it) }
            appendLine("malformed,row")
        }

        val parsed = DriveTraceCsvCodec.parseRows(csv)
        assertEquals(2, parsed.size)
        assertEquals(original[0].timestampEpochMs, parsed[0].timestampEpochMs)
        assertEquals(original[0].location.latitude, parsed[0].location.latitude, 1e-6)
        assertEquals(original[0].location.longitude, parsed[0].location.longitude, 1e-6)
        assertEquals(PositionSource.GNSS, parsed[0].source)
        assertEquals(PositionSource.DEAD_RECKONING, parsed[1].source)
    }

    @Test
    fun `parsed trace replays cleanly through RouteMotionSmoother`() {
        val route = Route(
            id = "replay-r1",
            geometry = listOf(GeoPoint(47.3860, 9.5180), GeoPoint(47.3950, 9.5180)),
            totalDistanceMeters = 1_000.0,
            estimatedDurationSeconds = 100L,
            steps = emptyList(),
        )
        val csv = buildString {
            appendLine(DriveTraceCsvCodec.HEADER)
            appendLine("1000,47.386900,9.518000,10.00,0.0,4.0,16,G")
            appendLine("2000,47.386990,9.518000,10.00,0.0,4.0,16,G")
        }
        val fixes = DriveTraceCsvCodec.parseRows(csv)
        val smoother = RouteMotionSmoother()
        val firstOut = smoother.onGnssFix(route, fixes[0], route.geometry.last(), fixes[0].timestampEpochMs)
        assertTrue(firstOut.isSnappedToRoute)
        val midTick = smoother.tick(route, 1_500L)!!
        assertTrue(midTick.alongTrackMeters > firstOut.alongTrackMeters)
        val secondOut = smoother.onGnssFix(route, fixes[1], route.geometry.last(), fixes[1].timestampEpochMs)
        assertTrue(secondOut.isSnappedToRoute)
        assertTrue(secondOut.alongTrackMeters >= midTick.alongTrackMeters)
    }
}
