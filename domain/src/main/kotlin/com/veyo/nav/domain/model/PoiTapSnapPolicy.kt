package com.veyo.nav.domain.model

data class TapSnapCandidate<T>(
    val item: T,
    val distanceDp: Double,
    val isSavedPlace: Boolean = false,
)

/**
 * Screen-space tap-snapping policy for map POIs and Saved Places.
 * - Within [DIRECT_SNAP_RADIUS_DP], always snaps to the nearest candidate (tie-breaking toward Saved Places).
 * - Between [DIRECT_SNAP_RADIUS_DP] and [ISOLATED_SNAP_RADIUS_DP], snaps only when the nearest
 *   candidate is clearly isolated from the next-closest candidate (ratio >= [ISOLATION_COMPETITOR_RATIO]
 *   and extra margin >= [ISOLATION_COMPETITOR_MARGIN_DP]).
 * - Callers should query candidates out to [ISOLATION_QUERY_RADIUS_DP] so competitors just beyond
 *   [ISOLATED_SNAP_RADIUS_DP] still prevent ambiguous snapping.
 */
object PoiTapSnapPolicy {
    const val DIRECT_SNAP_RADIUS_DP = 44.0
    const val ISOLATED_SNAP_RADIUS_DP = 78.0
    const val ISOLATION_COMPETITOR_RATIO = 1.8
    const val ISOLATION_COMPETITOR_MARGIN_DP = 32.0
    const val ISOLATION_QUERY_RADIUS_DP = 145.0

    fun <T> selectCandidate(candidates: List<TapSnapCandidate<T>>): T? {
        if (candidates.isEmpty()) return null
        val sorted = candidates
            .filter { it.distanceDp.isFinite() && it.distanceDp >= 0.0 }
            .sortedWith(
                compareBy<TapSnapCandidate<T>> { it.distanceDp }
                    .thenByDescending { it.isSavedPlace },
            )
        val best = sorted.firstOrNull() ?: return null
        if (best.distanceDp > ISOLATED_SNAP_RADIUS_DP) return null
        if (best.distanceDp <= DIRECT_SNAP_RADIUS_DP) return best.item

        val second = sorted.getOrNull(1) ?: return best.item
        val ratioOk = second.distanceDp >= best.distanceDp * ISOLATION_COMPETITOR_RATIO
        val marginOk = (second.distanceDp - best.distanceDp) >= ISOLATION_COMPETITOR_MARGIN_DP
        return if (ratioOk && marginOk) best.item else null
    }
}
