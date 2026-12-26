package com.veyo.nav.domain

import com.veyo.nav.domain.model.PoiTapSnapPolicy
import com.veyo.nav.domain.model.TapSnapCandidate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PoiTapSnapPolicyTest {

    @Test
    fun `direct close tap snaps to nearest even in dense cluster`() {
        val candidates = listOf(
            TapSnapCandidate(item = "poi-far", distanceDp = 26.0),
            TapSnapCandidate(item = "poi-near", distanceDp = 18.0),
        )
        assertEquals("poi-near", PoiTapSnapPolicy.selectCandidate(candidates))
    }

    @Test
    fun `direct close tap prefers saved place on exact tie`() {
        val candidates = listOf(
            TapSnapCandidate(item = "map-poi", distanceDp = 20.0, isSavedPlace = false),
            TapSnapCandidate(item = "saved-place", distanceDp = 20.0, isSavedPlace = true),
        )
        assertEquals("saved-place", PoiTapSnapPolicy.selectCandidate(candidates))
    }

    @Test
    fun `isolated poi in broad ring snaps cleanly`() {
        val candidates = listOf(
            TapSnapCandidate(item = "isolated-poi", distanceDp = 64.0),
        )
        assertEquals("isolated-poi", PoiTapSnapPolicy.selectCandidate(candidates))
    }

    @Test
    fun `broad ring tap with well-separated competitor snaps to nearer poi`() {
        val candidates = listOf(
            TapSnapCandidate(item = "near-poi", distanceDp = 52.0),
            TapSnapCandidate(item = "far-poi", distanceDp = 105.0),
        )
        assertEquals("near-poi", PoiTapSnapPolicy.selectCandidate(candidates))
    }

    @Test
    fun `crowded broad ring tap does not snap`() {
        val candidates = listOf(
            TapSnapCandidate(item = "poi-a", distanceDp = 54.0),
            TapSnapCandidate(item = "poi-b", distanceDp = 72.0),
        )
        assertNull(PoiTapSnapPolicy.selectCandidate(candidates))
    }

    @Test
    fun `boundary competitor just outside broad radius still disqualifies crowded tap`() {
        val candidates = listOf(
            TapSnapCandidate(item = "poi-a", distanceDp = 70.0),
            TapSnapCandidate(item = "poi-b", distanceDp = 84.0),
        )
        assertNull(PoiTapSnapPolicy.selectCandidate(candidates))
    }

    @Test
    fun `distant isolated poi beyond broad radius does not snap`() {
        val candidates = listOf(
            TapSnapCandidate(item = "distant-poi", distanceDp = 82.0),
        )
        assertNull(PoiTapSnapPolicy.selectCandidate(candidates))
    }

    @Test
    fun `empty candidate list returns null`() {
        assertNull(PoiTapSnapPolicy.selectCandidate(emptyList<TapSnapCandidate<String>>()))
    }
}
