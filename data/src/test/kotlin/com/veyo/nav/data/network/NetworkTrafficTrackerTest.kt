package com.veyo.nav.data.network

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class NetworkTrafficTrackerTest {

    @BeforeEach
    fun setUp() {
        NetworkTrafficTracker.reset()
    }

    @Test
    fun `accumulates traffic and other bytes separately`() {
        NetworkTrafficTracker.recordHttpExchange(
            category = NetworkTrafficCategory.TRAFFIC,
            urlString = "https://api.tomtom.com/traffic/services/5/incidentDetails",
            responseBodyBytes = 4_096L,
        )
        NetworkTrafficTracker.recordHttpExchange(
            category = NetworkTrafficCategory.OTHER,
            urlString = "https://valhalla1.openstreetmap.de/route",
            requestBodyBytes = 512L,
            responseBodyBytes = 12_288L,
        )

        val snap = NetworkTrafficTracker.snapshot()
        assertTrue(snap.trafficTxBytes > 0L)
        assertTrue(snap.trafficRxBytes >= 4_096L)
        assertTrue(snap.otherTxBytes >= 512L)
        assertTrue(snap.otherRxBytes >= 12_288L)

        NetworkTrafficTracker.reset()
        val cleared = NetworkTrafficTracker.snapshot()
        assertEquals(0L, cleared.trafficTxBytes)
        assertEquals(0L, cleared.trafficRxBytes)
        assertEquals(0L, cleared.otherTxBytes)
        assertEquals(0L, cleared.otherRxBytes)
    }
}
