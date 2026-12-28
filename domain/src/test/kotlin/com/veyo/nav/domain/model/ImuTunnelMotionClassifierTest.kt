package com.veyo.nav.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ImuTunnelMotionClassifierTest {

    @Test
    fun `rolling road vibration stays NORMAL`() {
        val classifier = ImuTunnelMotionClassifier()
        assertEquals(VehicleMotionCue.NORMAL, classifier.update(0.85, 1.2, 1_000L))
        assertEquals(VehicleMotionCue.NORMAL, classifier.update(0.75, 0.8, 4_000L))
    }

    @Test
    fun `stationary tunnel jam sustained over 2s transitions to STOPPED`() {
        val classifier = ImuTunnelMotionClassifier()
        assertEquals(VehicleMotionCue.NORMAL, classifier.update(0.08, 0.3, 1_000L))
        assertEquals(VehicleMotionCue.NORMAL, classifier.update(0.09, 0.2, 2_500L))
        assertEquals(VehicleMotionCue.STOPPED, classifier.update(0.07, 0.2, 3_100L))
    }

    @Test
    fun `brief smooth patch below 2s stays NORMAL`() {
        val classifier = ImuTunnelMotionClassifier()
        assertEquals(VehicleMotionCue.NORMAL, classifier.update(0.08, 0.3, 1_000L))
        assertEquals(VehicleMotionCue.NORMAL, classifier.update(0.08, 0.3, 1_800L))
        assertEquals(VehicleMotionCue.NORMAL, classifier.update(0.70, 0.5, 2_000L))
    }

    @Test
    fun `resuming vibration over 800ms transitions from STOPPED back to NORMAL`() {
        val classifier = ImuTunnelMotionClassifier()
        classifier.update(0.08, 0.2, 1_000L)
        assertEquals(VehicleMotionCue.STOPPED, classifier.update(0.08, 0.2, 3_500L))
        assertEquals(VehicleMotionCue.STOPPED, classifier.update(0.65, 0.5, 4_000L))
        assertEquals(VehicleMotionCue.NORMAL, classifier.update(0.65, 0.5, 4_900L))
    }
}
