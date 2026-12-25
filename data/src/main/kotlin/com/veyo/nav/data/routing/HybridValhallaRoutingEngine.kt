package com.veyo.nav.data.routing

import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.OfflineRoutingUnavailableException
import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.RouteResult
import com.veyo.nav.domain.model.RoutingEngineSource
import com.veyo.nav.domain.port.IRoutingEngine

/**
 * Production online-first routing engine:
 * 1. Tries [onlineEngine] (live Valhalla HTTP).
 * 2. On failure, if an installed on-device routing pack covers the waypoints, falls back cleanly
 *    to [offlineEngine] (native `valhalla-mobile`) and tags the result [RoutingEngineSource.OFFLINE_VALHALLA].
 * 3. Otherwise throws [OfflineRoutingUnavailableException] with a human-readable pack suggestion
 *    instead of silently drawing a useless straight-line stub.
 */
class HybridValhallaRoutingEngine(
    private val onlineEngine: IRoutingEngine,
    private val offlineEngine: IRoutingEngine,
    private val isOfflinePackAvailable: (List<GeoPoint>) -> Boolean,
    private val suggestPackName: (List<GeoPoint>) -> String?,
) : IRoutingEngine {

    override suspend fun calculateRoutes(request: RouteRequest): RouteResult {
        val onlineError = try {
            return onlineEngine.calculateRoutes(request)
                .copy(source = RoutingEngineSource.ONLINE_VALHALLA)
        } catch (err: Throwable) {
            err
        }

        val points = request.waypoints.map { it.location }
        if (isOfflinePackAvailable(points)) {
            val offlineError = try {
                return offlineEngine.calculateRoutes(request)
                    .copy(source = RoutingEngineSource.OFFLINE_VALHALLA)
            } catch (err: Throwable) {
                err
            }
            throw OfflineRoutingUnavailableException(
                missingRegionHint = suggestPackName(points),
                cause = offlineError,
            )
        }

        throw OfflineRoutingUnavailableException(
            missingRegionHint = suggestPackName(points),
            cause = onlineError,
        )
    }
}
