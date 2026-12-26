package com.veyo.nav.domain

import com.veyo.nav.domain.model.BaseLayerCategory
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
        assertTrue(highHorizon.tileLodPitchThresholdRadians <= Math.toRadians(30.0))
        assertTrue(highHorizon.tileLodMinRadius <= 1.5)
        assertTrue(highHorizon.tileLodScale >= 1.4)
        assertTrue(highHorizon.tileLodZoomShift >= 1.0)
        assertNotNull(highHorizon.poiCullRadiusMeters)
        assertTrue(highHorizon.poiCullRadiusMeters!! <= 5_000.0)
        assertFalse(highHorizon.show3dBuildings)
        assertFalse(highHorizon.show2dBuildings)
        assertFalse(highHorizon.showMinorBaseLabels)
        assertTrue(highHorizon.showSecondaryBaseLabels)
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
        assertFalse(tier2.showSecondaryBaseLabels)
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

    @Test
    fun classifyBaseLayerHandlesMapTilerAndOpenFreeMapLayersBySourceLayerAndType() {
        assertEquals(
            BaseLayerCategory.POI,
            HorizonLodController.classifyBaseLayer("Public", "poi", isFillExtrusion = false, isFill = false, isSymbol = true),
        )
        assertEquals(
            BaseLayerCategory.POI,
            HorizonLodController.classifyBaseLayer("Transport", "poi", isFillExtrusion = false, isFill = false, isSymbol = true),
        )
        assertEquals(
            BaseLayerCategory.POI,
            HorizonLodController.classifyBaseLayer("Food", "poi", isFillExtrusion = false, isFill = false, isSymbol = true),
        )
        assertEquals(
            BaseLayerCategory.POI,
            HorizonLodController.classifyBaseLayer("Parking", "poi", isFillExtrusion = false, isFill = false, isSymbol = true),
        )
        assertEquals(
            BaseLayerCategory.BUILDING_3D,
            HorizonLodController.classifyBaseLayer("Building 3D", "building", isFillExtrusion = true, isFill = false, isSymbol = false),
        )
        assertEquals(
            BaseLayerCategory.BUILDING_3D,
            HorizonLodController.classifyBaseLayer("building-3d", "building", isFillExtrusion = true, isFill = false, isSymbol = false),
        )
        assertEquals(
            BaseLayerCategory.BUILDING_2D,
            HorizonLodController.classifyBaseLayer("Building", "building", isFillExtrusion = false, isFill = true, isSymbol = false),
        )
        assertEquals(
            BaseLayerCategory.ROAD_SHIELD,
            HorizonLodController.classifyBaseLayer("Highway shield", "transportation_name", isFillExtrusion = false, isFill = false, isSymbol = true),
        )
        assertEquals(
            BaseLayerCategory.MINOR_LABEL,
            HorizonLodController.classifyBaseLayer("Housenumber", "housenumber", isFillExtrusion = false, isFill = false, isSymbol = true),
        )
        assertEquals(
            BaseLayerCategory.MINOR_LABEL,
            HorizonLodController.classifyBaseLayer("Oneway", "transportation", isFillExtrusion = false, isFill = false, isSymbol = true),
        )
        assertEquals(
            BaseLayerCategory.MINOR_LABEL,
            HorizonLodController.classifyBaseLayer("Gondola", "transportation_name", isFillExtrusion = false, isFill = false, isSymbol = true),
        )
        assertEquals(
            BaseLayerCategory.MINOR_LABEL,
            HorizonLodController.classifyBaseLayer("Ferry", "transportation_name", isFillExtrusion = false, isFill = false, isSymbol = true),
        )
        assertEquals(
            BaseLayerCategory.MINOR_LABEL,
            HorizonLodController.classifyBaseLayer("River labels", "waterway", isFillExtrusion = false, isFill = false, isSymbol = true),
        )
        assertEquals(
            BaseLayerCategory.PLACE_OR_ROAD_LABEL,
            HorizonLodController.classifyBaseLayer("Road labels", "transportation_name", isFillExtrusion = false, isFill = false, isSymbol = true),
        )
        assertEquals(
            BaseLayerCategory.PLACE_OR_ROAD_LABEL,
            HorizonLodController.classifyBaseLayer("Place labels", "place", isFillExtrusion = false, isFill = false, isSymbol = true),
        )
        assertEquals(
            BaseLayerCategory.PLACE_OR_ROAD_LABEL,
            HorizonLodController.classifyBaseLayer("Highway junction", "transportation_name", isFillExtrusion = false, isFill = false, isSymbol = true),
        )
        assertEquals(
            BaseLayerCategory.OTHER,
            HorizonLodController.classifyBaseLayer("veyo-pan-poi-symbol-layer", null, isFillExtrusion = false, isFill = false, isSymbol = true),
        )
        assertEquals(
            BaseLayerCategory.OTHER,
            HorizonLodController.classifyBaseLayer("Town labels", "place", isFillExtrusion = false, isFill = false, isSymbol = true),
        )
        assertEquals(
            BaseLayerCategory.OTHER,
            HorizonLodController.classifyBaseLayer("City labels", "place", isFillExtrusion = false, isFill = false, isSymbol = true),
        )
        assertEquals(
            BaseLayerCategory.OTHER,
            HorizonLodController.classifyBaseLayer("Capital city labels", "place", isFillExtrusion = false, isFill = false, isSymbol = true),
        )
    }
}
