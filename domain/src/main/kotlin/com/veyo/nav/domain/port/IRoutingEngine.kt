package com.veyo.nav.domain.port

import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.RouteResult

/**
 * Port for paved-road route calculation (primary route + up to 2 alternatives).
 */
interface IRoutingEngine {
    suspend fun calculateRoutes(request: RouteRequest): RouteResult
}
