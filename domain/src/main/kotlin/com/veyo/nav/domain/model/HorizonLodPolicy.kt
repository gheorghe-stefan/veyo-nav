package com.veyo.nav.domain.model

/**
 * Pure-Kotlin snapshot of MapLibre rendering & Horizon Tile LOD parameters computed from
 * current camera tilt, navigation state, terrain setting, and adaptive quality tier.
 */
data class HorizonRenderConfig(
    val qualityTier: Int = 0,
    val isHighHorizon: Boolean = false,
    val tileLodPitchThresholdRadians: Double = Math.toRadians(60.0),
    val tileLodMinRadius: Double = 3.0,
    val tileLodScale: Double = 1.0,
    val tileLodZoomShift: Double = 0.0,
    val prefetchesTiles: Boolean = true,
    val poiCullRadiusMeters: Double? = null,
    val show3dBuildings: Boolean = true,
    val show2dBuildings: Boolean = true,
    val showHillshade: Boolean = true,
    val showPoiLabels: Boolean = true,
    val showNonRoutePois: Boolean = true,
    val showMinorBaseLabels: Boolean = true,
    val animateTrafficChevrons: Boolean = true,
    val showHorizonMist: Boolean = false,
)

/**
 * Adaptive Horizon Tile LOD & aggressive FPS guard controller (`< 28` / `< 20` fps).
 * Keeps full crisp detail around the vehicle while stepping down distant horizon tiles,
 * buildings, minor labels, and non-route POIs to sustain smooth 30-60 FPS navigation.
 */
class HorizonLodController {
    var currentTier: Int = 0
        private set

    private var lowTier1Seconds: Int = 0
    private var lowTier2Seconds: Int = 0
    private var recoverSeconds: Int = 0

    fun reset() {
        currentTier = 0
        lowTier1Seconds = 0
        lowTier2Seconds = 0
        recoverSeconds = 0
    }

    fun evaluate(
        tiltDegrees: Double,
        isActivelyNavigating: Boolean,
        terrainEnabled: Boolean,
    ): HorizonRenderConfig {
        val isHighHorizon = isActivelyNavigating && tiltDegrees >= HIGH_HORIZON_TILT_DEGREES
        val activeTier = if (isActivelyNavigating) currentTier else 0
        return HorizonRenderConfig(
            qualityTier = activeTier,
            isHighHorizon = isHighHorizon,
            tileLodPitchThresholdRadians = if (isHighHorizon || activeTier >= 1) {
                Math.toRadians(35.0)
            } else {
                Math.toRadians(50.0)
            },
            tileLodMinRadius = when {
                activeTier >= 2 -> 1.2
                activeTier == 1 -> 1.5
                isHighHorizon -> 1.8
                else -> 3.0
            },
            tileLodScale = when {
                activeTier >= 2 -> 1.8
                activeTier == 1 -> 1.6
                isHighHorizon -> 1.5
                else -> 1.0
            },
            tileLodZoomShift = when {
                activeTier >= 2 -> 3.0
                activeTier == 1 -> 2.0
                isHighHorizon -> 1.0
                else -> 0.0
            },
            prefetchesTiles = (activeTier == 0 && !isHighHorizon),
            poiCullRadiusMeters = when {
                activeTier >= 2 -> 2_000.0
                activeTier == 1 -> 2_500.0
                isHighHorizon -> 4_500.0
                else -> null
            },
            show3dBuildings = (activeTier == 0 && !isHighHorizon),
            show2dBuildings = (activeTier == 0 && !isHighHorizon),
            showHillshade = (terrainEnabled && activeTier < 2),
            showPoiLabels = (activeTier == 0 && !isHighHorizon),
            showNonRoutePois = (activeTier < 2),
            showMinorBaseLabels = (activeTier == 0 && !isHighHorizon),
            animateTrafficChevrons = (activeTier == 0),
            showHorizonMist = isHighHorizon,
        )
    }

    fun onFpsSample(
        mapFps: Int,
        isActivelyNavigating: Boolean,
        tiltDegrees: Double,
        terrainEnabled: Boolean,
    ): HorizonRenderConfig {
        if (!isActivelyNavigating) {
            reset()
            return evaluate(tiltDegrees, false, terrainEnabled)
        }

        if (mapFps in 1 until TIER1_DROP_FPS) {
            lowTier1Seconds++
            recoverSeconds = 0
        } else {
            lowTier1Seconds = 0
        }

        if (mapFps in 1 until TIER2_DROP_FPS) {
            lowTier2Seconds++
        } else {
            lowTier2Seconds = 0
        }

        if (mapFps >= RECOVER_FPS) {
            recoverSeconds++
        } else {
            recoverSeconds = 0
        }

        if (currentTier == 0 && lowTier1Seconds >= DOWNGRADE_HOLD_SECONDS) {
            currentTier = 1
            lowTier1Seconds = 0
        } else if (currentTier == 1 && lowTier2Seconds >= DOWNGRADE_HOLD_SECONDS) {
            currentTier = 2
            lowTier2Seconds = 0
        } else if (currentTier > 0 && recoverSeconds >= RECOVER_HOLD_SECONDS) {
            currentTier -= 1
            recoverSeconds = 0
        }

        return evaluate(tiltDegrees, true, terrainEnabled)
    }

    fun shouldIgnorePanAfterShove(
        nowMs: Long,
        lastShoveEndMs: Long,
    ): Boolean = lastShoveEndMs > 0L && nowMs >= lastShoveEndMs && (nowMs - lastShoveEndMs) <= POST_SHOVE_PAN_GRACE_MS

    companion object {
        const val TIER1_DROP_FPS = 28
        const val TIER2_DROP_FPS = 20
        const val RECOVER_FPS = 36
        const val DOWNGRADE_HOLD_SECONDS = 2
        const val RECOVER_HOLD_SECONDS = 10
        const val HIGH_HORIZON_TILT_DEGREES = 52.0
        const val POST_SHOVE_PAN_GRACE_MS = 350L
    }
}
