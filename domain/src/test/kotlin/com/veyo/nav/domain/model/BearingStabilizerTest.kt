package com.veyo.nav.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test

class BearingStabilizerTest {

    @Test
    fun `moving at speed smoothly blends across 355 to 5 degree wraparound`() {
        val stabilizer = BearingStabilizer(gnssBlendAlpha = 0.5)
        val first = stabilizer.updateFromGnss(355.0, speedMps = 15.0)
        assertEquals(355.0, first, 0.01)

        val blended = stabilizer.updateFromGnss(5.0, speedMps = 15.0)
        assertEquals(0.0, blended, 0.5)
    }

    @Test
    fun `stopped vehicle holds last clean bearing despite noisy gps headings`() {
        val stabilizer = BearingStabilizer()
        val initial = stabilizer.updateFromGnss(120.0, speedMps = 10.0)
        assertEquals(120.0, initial, 0.01)

        assertEquals(120.0, stabilizer.updateFromGnss(15.0, speedMps = 0.3), 0.01)
        assertEquals(120.0, stabilizer.updateFromGnss(250.0, speedMps = 0.2), 0.01)
        assertEquals(120.0, stabilizer.updateFromGnss(340.0, speedMps = 0.4), 0.01)
    }

    @Test
    fun `crawling vehicle integrates steady gyro yaw smoothly`() {
        val stabilizer = BearingStabilizer()
        stabilizer.updateFromGnss(90.0, speedMps = 8.0)

        stabilizer.updateFromGyro(yawRateDegPerSec = 15.0, dtSeconds = 0.5, speedMps = 0.8)
        val rotated = stabilizer.updateFromGyro(yawRateDegPerSec = 15.0, dtSeconds = 0.5, speedMps = 0.8)
        assertNotNull(rotated)
        assertEquals(105.0, rotated!!, 0.1)
    }
}
