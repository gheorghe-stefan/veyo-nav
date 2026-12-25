package com.veyo.nav.domain.port

import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.RegionPackStatus
import kotlinx.coroutines.flow.StateFlow

/**
 * Port managing downloadable regional offline packs (tiles, routing chunks, POIs).
 */
interface IOfflinePackManager {
    val packs: StateFlow<List<RegionPackStatus>>

    suspend fun downloadPack(packId: String)

    suspend fun pausePack(packId: String)

    suspend fun resumeAllPaused()

    suspend fun deletePack(packId: String)

    fun isPointCoveredOffline(point: GeoPoint): Boolean
}
