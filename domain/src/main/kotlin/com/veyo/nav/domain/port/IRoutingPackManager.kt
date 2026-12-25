package com.veyo.nav.domain.port

import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.RegionPackStatus
import kotlinx.coroutines.flow.StateFlow

/**
 * Port managing downloadable on-device Valhalla routing tile packs (`.tar`).
 */
interface IRoutingPackManager {
    val routingPacks: StateFlow<List<RegionPackStatus>>

    suspend fun downloadRoutingPack(packId: String)

    suspend fun pauseRoutingPack(packId: String)

    suspend fun resumeAllPausedRoutingPacks()

    suspend fun deleteRoutingPack(packId: String)

    fun isPointCoveredOffline(point: GeoPoint): Boolean

    fun isRouteCoveredOffline(waypoints: List<GeoPoint>): Boolean

    /** Smallest installed pack covering all [waypoints], or null if none covers them. */
    fun findBestInstalledPackId(waypoints: List<GeoPoint>): String?

    /** Human-readable name of the smallest catalog routing pack covering [waypoints], or null. */
    fun findSuggestedPackName(waypoints: List<GeoPoint>): String?
}
