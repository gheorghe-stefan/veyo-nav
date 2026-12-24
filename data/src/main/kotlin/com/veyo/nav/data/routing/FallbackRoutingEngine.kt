package com.veyo.nav.data.routing

import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.RouteResult
import com.veyo.nav.domain.port.IRoutingEngine

/**
 * Defense-in-depth [IRoutingEngine] decorator: attempts [primary] (e.g., Valhalla online/offline)
 * and degrades cleanly to [fallback] on any error so routing never crashes.
 */
class FallbackRoutingEngine(
    private val primary: IRoutingEngine,
    private val fallback: IRoutingEngine,
) : IRoutingEngine {

    override suspend fun calculateRoutes(request: RouteRequest): RouteResult =
        runCatching { primary.calculateRoutes(request) }
            .getOrElse { fallback.calculateRoutes(request) }
}
