package com.veyo.nav.data.corridor

import com.veyo.nav.data.poi.SeededEuropeanPoiCatalog
import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.CorridorLandmark
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.PoiCategory

/**
 * M4 European touring seed catalog (borders with directional flag order, toll/vignette stretches,
 * Alpine tunnels with lengths, fuel stations, and camper parkings/rest areas).
 * Replaced/supplemented dynamically by Valhalla route edge attributes & SQLite R-tree packs in M5+.
 */
object EuropeanCorridorCatalog {
    private val infrastructureLandmarks: List<CorridorLandmark> = listOf(
        // Borders with directional driving bearings (sideA -> sideB bearing)
        CorridorLandmark(
            id = "border-au-lustenau",
            type = CorridorItemType.BORDER,
            location = GeoPoint(47.4347, 9.6486),
            label = "Border Au–Lustenau",
            details = "Customs crossing",
            countryCode = "AT",
            sideACountryCode = "CH",
            sideBCountryCode = "AT",
            sideABearingFromLocationDegrees = 90.0, // Eastbound: CH -> AT; Westbound: AT -> CH
        ),
        CorridorLandmark(
            id = "border-stmargrethen-hoechst",
            type = CorridorItemType.BORDER,
            location = GeoPoint(47.4547, 9.6410),
            label = "Border St. Margrethen–Höchst",
            details = "Customs crossing",
            countryCode = "AT",
            sideACountryCode = "CH",
            sideBCountryCode = "AT",
            sideABearingFromLocationDegrees = 70.0,
        ),
        CorridorLandmark(
            id = "border-kriessern-maeder",
            type = CorridorItemType.BORDER,
            location = GeoPoint(47.3728, 9.6075),
            label = "Border Kriessern–Mäder",
            details = "Rhine bridge crossing",
            countryCode = "AT",
            sideACountryCode = "CH",
            sideBCountryCode = "AT",
            sideABearingFromLocationDegrees = 95.0,
        ),
        CorridorLandmark(
            id = "border-schaanwald-tisis",
            type = CorridorItemType.BORDER,
            location = GeoPoint(47.2188, 9.5750),
            label = "Border Schaanwald–Feldkirch",
            details = "AT Vignette corridor",
            countryCode = "AT",
            sideACountryCode = "LI",
            sideBCountryCode = "AT",
            sideABearingFromLocationDegrees = 45.0,
        ),
        CorridorLandmark(
            id = "border-hoerbranz-lindau",
            type = CorridorItemType.BORDER,
            location = GeoPoint(47.5475, 9.7495),
            label = "Border Hörbranz–Lindau",
            details = "DE Autobahn (<=3.5t toll-free)",
            countryCode = "DE",
            sideACountryCode = "AT",
            sideBCountryCode = "DE",
            sideABearingFromLocationDegrees = 0.0,
        ),
        CorridorLandmark(
            id = "border-chiasso-como",
            type = CorridorItemType.BORDER,
            location = GeoPoint(45.8330, 9.0355),
            label = "Border Chiasso–Como",
            details = "IT Autostrada toll ahead",
            countryCode = "IT",
            sideACountryCode = "CH",
            sideBCountryCode = "IT",
            sideABearingFromLocationDegrees = 170.0,
        ),
        CorridorLandmark(
            id = "border-nickelsdorf",
            type = CorridorItemType.BORDER,
            location = GeoPoint(47.9245, 17.0920),
            label = "Border Nickelsdorf–Hegyeshalom",
            details = "HU e-Matrica vignette",
            countryCode = "HU",
            sideACountryCode = "AT",
            sideBCountryCode = "HU",
            sideABearingFromLocationDegrees = 115.0,
        ),
        CorridorLandmark(
            id = "border-nadlac",
            type = CorridorItemType.BORDER,
            location = GeoPoint(46.1650, 20.7300),
            label = "Border Nădlac",
            details = "RO Rovinieta required",
            countryCode = "RO",
            sideACountryCode = "HU",
            sideBCountryCode = "RO",
            sideABearingFromLocationDegrees = 120.0,
        ),
        // Alpine tunnels with real lengths (render as proportional stretch bars on the Route Bar!)
        CorridorLandmark(
            id = "tunnel-pfaender",
            type = CorridorItemType.TUNNEL,
            location = GeoPoint(47.5150, 9.7570),
            label = "Pfändertunnel (6.7 km)",
            details = "A14 Bregenz",
            countryCode = "AT",
            lengthMeters = 6_700.0,
        ),
        CorridorLandmark(
            id = "tunnel-arlberg",
            type = CorridorItemType.TUNNEL,
            location = GeoPoint(47.1292, 10.2140),
            label = "Arlberg Tunnel (14.0 km)",
            details = "S16 Alpine tunnel",
            countryCode = "AT",
            lengthMeters = 14_000.0,
        ),
        CorridorLandmark(
            id = "tunnel-san-bernardino",
            type = CorridorItemType.TUNNEL,
            location = GeoPoint(46.5010, 9.1880),
            label = "San Bernardino Tunnel (6.6 km)",
            details = "A13 Alpine pass tunnel",
            countryCode = "CH",
            lengthMeters = 6_600.0,
        ),
        CorridorLandmark(
            id = "tunnel-gotthard",
            type = CorridorItemType.TUNNEL,
            location = GeoPoint(46.6000, 8.5900),
            label = "Gotthard Tunnel (16.9 km)",
            details = "A2 North–South tunnel",
            countryCode = "CH",
            lengthMeters = 16_900.0,
        ),
        // Toll & vignette stretches
        CorridorLandmark(
            id = "toll-at-vignette-a14-south",
            type = CorridorItemType.TOLL,
            location = GeoPoint(47.3450, 9.6620),
            label = "AT Vignette Stretch (A14 South)",
            details = "Hohenems → Bludenz vignette zone",
            countryCode = "AT",
            lengthMeters = 18_000.0,
        ),
        CorridorLandmark(
            id = "toll-ch-vignette-a13",
            type = CorridorItemType.TOLL,
            location = GeoPoint(47.3450, 9.5700),
            label = "CH Motorway Vignette (A13)",
            details = "40 CHF annual vignette",
            countryCode = "CH",
            lengthMeters = 15_000.0,
        ),
        CorridorLandmark(
            id = "toll-ch-vignette-a1",
            type = CorridorItemType.TOLL,
            location = GeoPoint(47.4360, 9.3920),
            label = "CH Motorway Vignette (A1)",
            details = "St. Gallen–Zurich motorway",
            countryCode = "CH",
            lengthMeters = 15_000.0,
        ),
        CorridorLandmark(
            id = "toll-arlberg-special",
            type = CorridorItemType.TOLL,
            location = GeoPoint(47.1310, 10.2580),
            label = "Arlberg Tunnel Toll",
            details = "Special section toll",
            countryCode = "AT",
            lengthMeters = 14_000.0,
        ),
        CorridorLandmark(
            id = "toll-brenner-pass",
            type = CorridorItemType.TOLL,
            location = GeoPoint(47.0030, 11.5060),
            label = "Brenner Pass Toll (A13/A22)",
            details = "Special Alpine toll",
            countryCode = "AT",
            lengthMeters = 12_000.0,
        ),
        // Petrol / Fuel stations along local & Alpine corridors
        CorridorLandmark(
            id = "fuel-altstaetten-shell",
            type = CorridorItemType.FUEL,
            location = GeoPoint(47.3812, 9.5520),
            label = "Shell Altstätten",
            details = "24h Fuel & Diesel",
            countryCode = "CH",
        ),
        CorridorLandmark(
            id = "fuel-stmargrethen-socar",
            type = CorridorItemType.FUEL,
            location = GeoPoint(47.4525, 9.6215),
            label = "SOCAR St. Margrethen (A13)",
            details = "Motorway Fuel & Shop",
            countryCode = "CH",
        ),
        CorridorLandmark(
            id = "fuel-rheintal-a13",
            type = CorridorItemType.FUEL,
            location = GeoPoint(47.2586, 9.5126),
            label = "A13 Raststätte Rheintal Fuel",
            details = "Highway Service & Diesel",
            countryCode = "CH",
        ),
        CorridorLandmark(
            id = "fuel-hohenems-omv",
            type = CorridorItemType.FUEL,
            location = GeoPoint(47.3720, 9.6740),
            label = "OMV Hohenems",
            details = "Fuel & Vignette point",
            countryCode = "AT",
        ),
        CorridorLandmark(
            id = "fuel-bregenz-bp",
            type = CorridorItemType.FUEL,
            location = GeoPoint(47.4920, 9.7280),
            label = "BP Bregenz West",
            details = "Fuel & Camper Diesel",
            countryCode = "AT",
        ),
    )

    val allLandmarks: List<CorridorLandmark> by lazy {
        val parkingAndRest = SeededEuropeanPoiCatalog.pois
            .filter {
                it.category == PoiCategory.PARKING ||
                    it.category == PoiCategory.REST_AREA ||
                    it.category == PoiCategory.CAMPING
            }
            .map { poi ->
                CorridorLandmark(
                    id = "corridor-${poi.id}",
                    type = CorridorItemType.PARKING,
                    location = poi.accessPoints.firstOrNull()?.location ?: poi.centroid,
                    label = poi.name,
                    details = poi.accessPoints.firstOrNull()?.label,
                )
            }
        infrastructureLandmarks + parkingAndRest
    }
}
