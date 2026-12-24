package com.veyo.nav.domain.port

import com.veyo.nav.domain.model.BoundingBox
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.TrafficIncident
import kotlinx.coroutines.flow.Flow

/**
 * Port emitting traffic incidents and congestion segments along a route or within a bounding box.
 */
interface ITrafficProvider {
    fun observeAlongRoute(route: Route): Flow<List<TrafficIncident>>

    fun observeInBounds(bounds: BoundingBox): Flow<List<TrafficIncident>>
}
