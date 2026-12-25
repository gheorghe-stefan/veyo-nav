package com.veyo.nav.domain.port

import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteElevationProfile
import com.veyo.nav.domain.model.WeatherSnapshot

interface IElevationProvider {
    suspend fun fetchProfile(route: Route): RouteElevationProfile?
}

interface IWeatherProvider {
    suspend fun fetchWeather(location: GeoPoint): WeatherSnapshot?
}

data class NextCrossingDeparture(
    val departureTimeLocal: String, // e.g. "05:20"
    val destinationName: String,
    val lineLabel: String? = null,
    val waitMinutes: Int? = null,
    val isClosedAtArrival: Boolean = false,
    val scheduleNote: String? = null,
)

/**
 * Port querying live next departure times for car ferries and car shuttle trains.
 */
interface ICrossingScheduleProvider {
    suspend fun fetchNextDeparture(
        type: CorridorItemType,
        fromTerminal: String,
        toTerminal: String?,
        arrivalEpochSeconds: Long = System.currentTimeMillis() / 1000L,
        crossingName: String = "",
    ): NextCrossingDeparture?
}
