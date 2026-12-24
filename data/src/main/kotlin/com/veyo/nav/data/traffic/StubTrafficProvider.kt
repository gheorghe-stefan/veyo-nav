package com.veyo.nav.data.traffic

import com.veyo.nav.domain.model.BoundingBox
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.TrafficIncident
import com.veyo.nav.domain.port.ITrafficProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * In-memory stub [ITrafficProvider] returning configured static incidents without network calls.
 */
class StubTrafficProvider(
    private val incidents: List<TrafficIncident> = emptyList(),
) : ITrafficProvider {

    override fun observeAlongRoute(route: Route): Flow<List<TrafficIncident>> =
        flowOf(incidents.filter { it.routeDistanceMeters != null })

    override fun observeInBounds(bounds: BoundingBox): Flow<List<TrafficIncident>> =
        flowOf(
            incidents.filter { incident ->
                val lat = incident.location.latitude
                val lon = incident.location.longitude
                lat in bounds.southWest.latitude..bounds.northEast.latitude &&
                    lon in bounds.southWest.longitude..bounds.northEast.longitude
            },
        )
}
