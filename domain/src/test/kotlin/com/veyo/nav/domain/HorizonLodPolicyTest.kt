package com.veyo.nav.domain

import com.veyo.nav.domain.model.HorizonLodController
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HorizonLodPolicyTest {

    @Test
    fun highHorizonTiltImmediatelyTightensTileLodCullsFarPoisHidesBuildingsAndEnablesMist() {
        val controller = HorizonLodController()

        val normalTilt = controller.evaluate(
            tiltDegrees = 35.0,
            isActivelyNavigating = true,
            terrainEnabled = true,
        )
        assertFalse(normalTilt.isHighHorizon)
        assertTrue(normalTilt.show3dBuildings)
        assertTrue(normalTilt.show2dBuildings)
        assertFalse(normalTilt.showHorizonMist)
        assertNull(normalTilt.poiCullRadiusMeters)

        val highHorizon = controller.evaluate(
            tiltDegrees = 60.0,
            isActivelyNavigating = true,
            terrainEnabled = true,
        )
        assertTrue(highHorizon.isHighHorizon)
        assertTrue(highHorizon.tileLodPitchThresholdRadians <= Math.toRadians(40.0))
        assertTrue(highHorizon.tileLodMinRadius <= 2.0)
        assertTrue(highHorizon.tileLodScale >= 1.4)
        assertTrue(highHorizon.tileLodZoomShift >= 1.0)
        assertNotNull(highHorizon.poiCullRadiusMeters)
        assertTrue(highHorizon.poiCullRadiusMeters!! <= 5_000.0)
        assertFalse(highHorizon.show3dBuildings)
        assertFalse(highHorizon.show2dBuildings)
        assertFalse(highHorizon.showMinorBaseLabels)
        assertTrue(highHorizon.showHorizonMist)
        assertTrue(highHorizon.showHillshade)
    }

    @Test
    fun fpsBelow28ForTwoSecondsDropsToTier1AndBelow20ForTwoSecondsDropsToTier2() {
        val controller = HorizonLodController()

        val firstBlip = controller.onFpsSample(
            mapFps = 25,
            isActivelyNavigating = true,
            tiltDegrees = 60.0,
            terrainEnabled = true,
        )
        assertEquals(0, firstBlip.qualityTier)

        val tier1 = controller.onFpsSample(
            mapFps = 24,
            isActivelyNavigating = true,
            tiltDegrees = 60.0,
            terrainEnabled = true,
        )
        assertEquals(1, tier1.qualityTier)
        assertFalse(tier1.prefetchesTiles)
        assertFalse(tier1.showPoiLabels)
        assertFalse(tier1.animateTrafficChevrons)
        assertFalse(tier1.show3dBuildings)
        assertFalse(tier1.show2dBuildings)
        assertNotNull(tier1.poiCullRadiusMeters)
        assertTrue(tier1.poiCullRadiusMeters!! <= 2_500.0)
        assertTrue(tier1.tileLodZoomShift >= 2.0)
        assertTrue(tier1.showHillshade)

        val singleLow = controller.onFpsSample(
            mapFps = 18,
            isActivelyNavigating = true,
            tiltDegrees = 60.0,
            terrainEnabled = true,
        )
        assertEquals(1, singleLow.qualityTier)

        val tier2 = controller.onFpsSample(
            mapFps = 17,
            isActivelyNavigating = true,
            tiltDegrees = 60.0,
            terrainEnabled = true,
        )
        assertEquals(2, tier2.qualityTier)
        assertFalse(tier2.showHillshade)
        assertFalse(tier2.showNonRoutePois)
        assertTrue(tier2.tileLodZoomShift >= 3.0)
    }

    @Test
    fun fpsAtOrAbove36ForTenSecondsStepsBackUpOneTierAtATimeWithoutFlapping() {
        val controller = HorizonLodController()

        // Drive to Tier 2: 2 samples < 28, then 2 samples < 20
        controller.onFpsSample(24, true, 60.0, true)
        controller.onFpsSample(24, true, 60.0, true)
        controller.onFpsSample(15, true, 60.0, true)
        val atTier2 = controller.onFpsSample(15, true, 60.0, true)
        assertEquals(2, atTier2.qualityTier)

        // 9 samples at 40 fps remain in Tier 2
        repeat(9) {
            val cfg = controller.onFpsSample(40, true, 60.0, true)
            assertEquals(2, cfg.qualityTier)
        }

        // 10th sample steps up to Tier 1 (not straight to Tier 0)
        val recoveredToTier1 = controller.onFpsSample(40, true, 60.0, true)
        assertEquals(1, recoveredToTier1.qualityTier)

        // 9 more samples stay in Tier 1, 10th steps up to Tier 0
        repeat(9) {
            val cfg = controller.onFpsSample(40, true, 60.0, true)
            assertEquals(1, cfg.qualityTier)
        }
        val recoveredToTier0 = controller.onFpsSample(40, true, 60.0, true)
        assertEquals(0, recoveredToTier0.qualityTier)
    }

    @Test
    fun postShoveGraceWindowSuppressesAccidentalPanWhenLiftingFingersAfter3dTilt() {
        val controller = HorizonLodController()

        assertTrue(controller.shouldIgnorePanAfterShove(nowMs = 1_150L, lastShoveEndMs = 1_000L))
        assertFalse(controller.shouldIgnorePanAfterShove(nowMs = 1_500L, lastShoveEndMs = 1_000L))
        assertFalse(controller.shouldIgnorePanAfterShove(nowMs = 1_000L, lastShoveEndMs = 0L))
    }
}
