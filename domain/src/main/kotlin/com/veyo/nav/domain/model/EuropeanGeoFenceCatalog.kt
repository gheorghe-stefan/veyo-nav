package com.veyo.nav.domain.model

import kotlin.math.cos

/**
 * Offline geographic polygon used for both real-time geofencing (country & sub-region km
 * attribution + border crossing detection) and rendering the Europe / CH / AT / DE heatmap.
 *
 * Vertices are ordered `(latitude, longitude)` pairs in WGS84 degrees.
 */
data class GeoPolygonRegion(
    val code: String,
    val name: String,
    val parentCountryCode: String? = null,
    val isMicrostate: Boolean = false,
    val hasSubRegions: Boolean = false,
    val labelPoint: GeoPoint,
    val vertices: List<Pair<Double, Double>>,
) {
    val minLat: Double = vertices.minOf { it.first }
    val maxLat: Double = vertices.maxOf { it.first }
    val minLon: Double = vertices.minOf { it.second }
    val maxLon: Double = vertices.maxOf { it.second }

    /**
     * Full storage key used in subRegionDistanceMeters (e.g. `"CH:SG"`, `"AT:TIR"`, `"DE:BY"`).
     */
    val storageKey: String
        get() = if (parentCountryCode != null) "$parentCountryCode:$code" else code

    fun contains(point: GeoPoint): Boolean {
        val lat = point.latitude
        val lon = point.longitude
        if (lat < minLat || lat > maxLat || lon < minLon || lon > maxLon) return false
        var inside = false
        var j = vertices.lastIndex
        for (i in vertices.indices) {
            val yi = vertices[i].first
            val xi = vertices[i].second
            val yj = vertices[j].first
            val xj = vertices[j].second
            val intersects = ((yi > lat) != (yj > lat)) &&
                (lon < (xj - xi) * (lat - yi) / ((yj - yi).takeIf { it != 0.0 } ?: 1e-12) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }
}

data class ResolvedJurisdiction(
    val countryCode: String,
    val countryName: String,
    val isMicrostate: Boolean,
    val subRegionCode: String? = null,
    val subRegionName: String? = null,
) {
    val subRegionKey: String?
        get() = subRegionCode?.let { "$countryCode:$it" }
}

/**
 * 100% offline European country & sub-region geofencing catalog.
 *
 * Includes:
 * - 35 European countries (with microstates LI, AD, MC, SM, LU checked first)
 * - Switzerland: 26 Cantons (CH)
 * - Austria: 9 Bundesländer (AT)
 * - Germany: 16 Bundesländer (DE)
 */
object EuropeanGeoFenceCatalog {

    val microstateCodes: Set<String> = setOf("LI", "AD", "MC", "SM", "LU")

    // Microstates are listed first so ray-casting prioritizes them over enclosing neighbors.
    val countries: List<GeoPolygonRegion> = listOf(
        // ==================== MICROSTATES ====================
        GeoPolygonRegion(
            code = "LI", name = "Liechtenstein", isMicrostate = true,
            labelPoint = GeoPoint(47.15, 9.55),
            vertices = listOf(
                47.270 to 9.530,
                47.235 to 9.565,
                47.175 to 9.575,
                47.055 to 9.630,
                47.055 to 9.485,
                47.100 to 9.500,
                47.145 to 9.502,
                47.210 to 9.502,
            ),
        ),
        GeoPolygonRegion(
            code = "AD", name = "Andorra", isMicrostate = true,
            labelPoint = GeoPoint(42.54, 1.56),
            vertices = listOf(42.66 to 1.44, 42.65 to 1.78, 42.43 to 1.74, 42.43 to 1.41),
        ),
        GeoPolygonRegion(
            code = "MC", name = "Monaco", isMicrostate = true,
            labelPoint = GeoPoint(43.738, 7.425),
            vertices = listOf(43.76 to 7.40, 43.76 to 7.45, 43.72 to 7.45, 43.72 to 7.40),
        ),
        GeoPolygonRegion(
            code = "SM", name = "San Marino", isMicrostate = true,
            labelPoint = GeoPoint(43.94, 12.46),
            vertices = listOf(43.99 to 12.40, 43.99 to 12.52, 43.89 to 12.52, 43.89 to 12.40),
        ),
        GeoPolygonRegion(
            code = "LU", name = "Luxembourg", isMicrostate = true,
            labelPoint = GeoPoint(49.81, 6.13),
            vertices = listOf(50.18 to 5.85, 50.15 to 6.20, 49.45 to 6.53, 49.45 to 5.80, 49.82 to 5.73),
        ),

        // ==================== CORE ALPINE & DACH ====================
        GeoPolygonRegion(
            code = "CH", name = "Switzerland", hasSubRegions = true,
            labelPoint = GeoPoint(46.82, 8.22),
            vertices = listOf(
                47.55 to 7.58, 47.80 to 8.60, 47.50 to 9.60, 47.02 to 9.52,
                46.92 to 10.48, 46.50 to 10.46, 46.23 to 10.08, 46.46 to 9.35,
                45.82 to 9.02, 46.02 to 8.40, 45.86 to 7.12, 46.18 to 5.96,
                46.55 to 6.08, 47.12 to 6.80, 47.45 to 7.10,
            ),
        ),
        GeoPolygonRegion(
            code = "AT", name = "Austria", hasSubRegions = true,
            labelPoint = GeoPoint(47.52, 13.70),
            vertices = listOf(
                47.55 to 9.56, 47.58 to 10.60, 47.62 to 12.15, 48.55 to 13.70,
                49.02 to 15.05, 48.62 to 16.95, 47.72 to 17.16, 46.85 to 16.05,
                46.50 to 14.55, 46.65 to 12.35, 46.92 to 10.48, 47.05 to 9.55,
            ),
        ),
        GeoPolygonRegion(
            code = "DE", name = "Germany", hasSubRegions = true,
            labelPoint = GeoPoint(51.15, 10.35),
            vertices = listOf(
                54.90 to 8.40, 54.45 to 11.15, 54.05 to 14.25, 52.55 to 14.70,
                51.25 to 15.04, 50.25 to 12.20, 48.80 to 13.85, 47.55 to 13.00,
                47.42 to 10.25, 47.56 to 7.58, 49.02 to 8.20, 49.45 to 6.38,
                50.85 to 5.95, 51.85 to 5.92, 53.40 to 7.05,
            ),
        ),

        // ==================== WESTERN & SOUTHERN EUROPE ====================
        GeoPolygonRegion(
            code = "IT", name = "Italy",
            labelPoint = GeoPoint(42.90, 12.50),
            vertices = listOf(
                45.85 to 6.80, 46.50 to 8.45, 46.46 to 9.35, 46.52 to 10.45,
                47.08 to 12.20, 46.52 to 13.70, 45.60 to 13.85, 44.40 to 12.40,
                42.50 to 14.20, 40.30 to 18.50, 38.00 to 15.70, 36.70 to 15.10,
                37.90 to 12.45, 39.80 to 15.70, 41.80 to 12.20, 44.40 to 8.90,
                43.75 to 7.48, 44.45 to 6.80,
            ),
        ),
        GeoPolygonRegion(
            code = "FR", name = "France",
            labelPoint = GeoPoint(46.70, 2.40),
            vertices = listOf(
                51.08 to 2.55, 49.55 to 5.82, 49.02 to 8.20, 47.56 to 7.58,
                46.18 to 5.96, 45.85 to 6.85, 43.75 to 7.48, 43.20 to 5.30,
                42.45 to 3.15, 42.65 to 1.65, 43.35 to -1.78, 45.55 to -1.25,
                47.75 to -4.75, 49.65 to -1.90, 50.95 to 1.60,
            ),
        ),
        GeoPolygonRegion(
            code = "ES", name = "Spain",
            labelPoint = GeoPoint(40.25, -3.70),
            vertices = listOf(
                43.35 to -1.78, 42.45 to 3.15, 40.80 to 0.85, 38.60 to 0.15,
                36.02 to -5.60, 37.20 to -7.40, 41.85 to -6.50, 41.90 to -8.90,
                43.75 to -7.90, 43.55 to -5.00,
            ),
        ),
        GeoPolygonRegion(
            code = "PT", name = "Portugal",
            labelPoint = GeoPoint(39.65, -8.10),
            vertices = listOf(
                42.15 to -8.85, 41.85 to -6.50, 37.20 to -7.40, 37.00 to -8.98, 39.50 to -9.45,
            ),
        ),
        GeoPolygonRegion(
            code = "BE", name = "Belgium",
            labelPoint = GeoPoint(50.65, 4.65),
            vertices = listOf(
                51.48 to 4.25, 51.20 to 5.85, 50.18 to 6.15, 49.55 to 5.80,
                50.00 to 4.20, 51.08 to 2.55,
            ),
        ),
        GeoPolygonRegion(
            code = "NL", name = "Netherlands",
            labelPoint = GeoPoint(52.35, 5.45),
            vertices = listOf(
                53.50 to 4.75, 53.40 to 7.05, 51.85 to 5.95, 50.85 to 5.95,
                51.35 to 3.40, 52.50 to 4.55,
            ),
        ),
        GeoPolygonRegion(
            code = "GB", name = "United Kingdom",
            labelPoint = GeoPoint(54.20, -2.40),
            vertices = listOf(
                58.65 to -3.10, 57.60 to -1.75, 53.00 to 1.75, 50.10 to -5.65,
                53.40 to -4.60, 55.30 to -5.80, 58.50 to -5.20,
            ),
        ),
        GeoPolygonRegion(
            code = "IE", name = "Ireland",
            labelPoint = GeoPoint(53.30, -8.10),
            vertices = listOf(
                55.35 to -7.40, 53.40 to -6.00, 51.50 to -9.50, 54.20 to -10.10,
            ),
        ),

        // ==================== NORDICS ====================
        GeoPolygonRegion(
            code = "DK", name = "Denmark",
            labelPoint = GeoPoint(56.05, 10.10),
            vertices = listOf(
                57.75 to 10.60, 56.10 to 12.60, 55.62 to 12.82, 55.45 to 12.70,
                54.60 to 11.95, 54.90 to 8.40, 57.10 to 8.60,
            ),
        ),
        GeoPolygonRegion(
            code = "NO", name = "Norway",
            labelPoint = GeoPoint(63.40, 10.30),
            vertices = listOf(
                71.15 to 25.80, 70.10 to 31.10, 68.43 to 18.10, 66.50 to 15.40,
                64.50 to 13.80, 63.32 to 12.05, 61.50 to 12.20, 60.00 to 12.40,
                59.10 to 11.25, 58.00 to 7.10, 61.90 to 4.90,
                65.80 to 11.50, 69.60 to 17.50,
            ),
        ),
        GeoPolygonRegion(
            code = "SE", name = "Sweden",
            labelPoint = GeoPoint(62.20, 15.60),
            vertices = listOf(
                69.05 to 20.55, 65.80 to 24.15, 60.50 to 18.50, 55.35 to 13.15,
                55.45 to 12.84, 55.62 to 12.84, 56.08 to 12.64, 57.70 to 11.80,
                59.10 to 11.28, 60.00 to 12.43, 61.50 to 12.23, 63.32 to 12.08,
                64.50 to 13.85, 66.50 to 15.45, 68.43 to 18.15,
            ),
        ),
        GeoPolygonRegion(
            code = "FI", name = "Finland",
            labelPoint = GeoPoint(64.50, 26.00),
            vertices = listOf(
                70.05 to 27.90, 68.50 to 29.80, 60.50 to 27.80, 59.80 to 21.50,
                63.80 to 22.80, 65.80 to 24.20, 69.05 to 20.60,
            ),
        ),

        // ==================== CENTRAL, EASTERN & ADRIATIC ====================
        GeoPolygonRegion(
            code = "PL", name = "Poland",
            labelPoint = GeoPoint(52.10, 19.30),
            vertices = listOf(
                54.80 to 18.40, 54.35 to 22.80, 51.20 to 23.90, 49.05 to 22.70,
                49.55 to 18.85, 51.20 to 15.05, 54.05 to 14.25,
            ),
        ),
        GeoPolygonRegion(
            code = "CZ", name = "Czechia",
            labelPoint = GeoPoint(49.80, 15.40),
            vertices = listOf(
                51.05 to 14.50, 50.20 to 17.70, 49.55 to 18.85, 48.62 to 16.95,
                49.02 to 15.05, 48.80 to 13.85, 50.25 to 12.20,
            ),
        ),
        GeoPolygonRegion(
            code = "SK", name = "Slovakia",
            labelPoint = GeoPoint(48.72, 19.50),
            vertices = listOf(
                49.55 to 18.85, 49.05 to 22.55, 48.40 to 22.15, 47.80 to 18.00,
                48.15 to 17.00, 48.62 to 16.95,
            ),
        ),
        GeoPolygonRegion(
            code = "HU", name = "Hungary",
            labelPoint = GeoPoint(47.15, 19.45),
            vertices = listOf(
                48.45 to 22.20, 46.15 to 20.90, 45.75 to 18.40, 46.50 to 16.50,
                47.72 to 17.16, 48.05 to 18.80,
            ),
        ),
        GeoPolygonRegion(
            code = "SI", name = "Slovenia",
            labelPoint = GeoPoint(46.12, 14.82),
            vertices = listOf(
                46.85 to 16.05, 46.50 to 16.50, 45.55 to 15.35, 45.48 to 13.60,
                46.50 to 13.70, 46.65 to 14.60,
            ),
        ),
        GeoPolygonRegion(
            code = "HR", name = "Croatia",
            labelPoint = GeoPoint(45.25, 15.70),
            vertices = listOf(
                46.50 to 16.50, 45.80 to 18.95, 44.85 to 19.15, 45.00 to 16.20,
                43.50 to 17.40, 42.45 to 18.50, 44.10 to 15.20, 45.45 to 13.55,
            ),
        ),
        GeoPolygonRegion(
            code = "BA", name = "Bosnia & Herz.",
            labelPoint = GeoPoint(44.15, 17.75),
            vertices = listOf(
                45.20 to 16.25, 44.85 to 19.15, 42.65 to 18.55, 43.50 to 17.40, 44.80 to 15.80,
            ),
        ),
        GeoPolygonRegion(
            code = "ME", name = "Montenegro",
            labelPoint = GeoPoint(42.75, 19.25),
            vertices = listOf(
                43.55 to 19.00, 42.85 to 20.30, 41.85 to 19.35, 42.45 to 18.50,
            ),
        ),
        GeoPolygonRegion(
            code = "RS", name = "Serbia",
            labelPoint = GeoPoint(44.15, 20.85),
            vertices = listOf(
                46.15 to 20.15, 44.70 to 22.65, 42.30 to 22.35, 42.90 to 20.30, 44.85 to 19.15,
            ),
        ),
        GeoPolygonRegion(
            code = "RO", name = "Romania",
            labelPoint = GeoPoint(45.85, 24.95),
            vertices = listOf(
                48.20 to 26.65, 45.20 to 29.70, 43.75 to 28.55, 43.85 to 22.70,
                46.15 to 20.90, 48.00 to 22.90,
            ),
        ),
        GeoPolygonRegion(
            code = "BG", name = "Bulgaria",
            labelPoint = GeoPoint(42.75, 25.45),
            vertices = listOf(
                44.15 to 22.70, 43.75 to 28.55, 41.95 to 28.00, 41.35 to 23.00, 42.30 to 22.35,
            ),
        ),
        GeoPolygonRegion(
            code = "GR", name = "Greece",
            labelPoint = GeoPoint(39.40, 22.30),
            vertices = listOf(
                41.50 to 26.50, 40.90 to 26.00, 37.00 to 23.10, 36.40 to 22.40,
                39.80 to 20.00, 41.30 to 22.90,
            ),
        ),
        GeoPolygonRegion(
            code = "AL", name = "Albania",
            labelPoint = GeoPoint(41.15, 20.05),
            vertices = listOf(
                42.55 to 19.60, 41.80 to 20.60, 39.70 to 20.00, 40.40 to 19.35, 41.85 to 19.35,
            ),
        ),
        GeoPolygonRegion(
            code = "EE", name = "Estonia",
            labelPoint = GeoPoint(58.75, 25.45),
            vertices = listOf(59.65 to 24.50, 59.45 to 28.10, 57.55 to 27.35, 57.85 to 23.50),
        ),
        GeoPolygonRegion(
            code = "LV", name = "Latvia",
            labelPoint = GeoPoint(56.90, 24.60),
            vertices = listOf(57.85 to 21.80, 57.55 to 27.80, 55.70 to 26.80, 56.10 to 21.05),
        ),
        GeoPolygonRegion(
            code = "LT", name = "Lithuania",
            labelPoint = GeoPoint(55.35, 23.90),
            vertices = listOf(56.35 to 21.10, 55.70 to 26.60, 53.95 to 23.60, 54.40 to 22.80, 55.70 to 21.05),
        ),
    )

    // ==================== SWITZERLAND — 26 CANTONS ====================
    val chCantons: List<GeoPolygonRegion> = listOf(
        GeoPolygonRegion("SG", "St. Gallen", "CH", labelPoint = GeoPoint(47.24, 9.28),
            vertices = listOf(47.49 to 9.57, 47.02 to 9.52, 46.88 to 9.35, 47.14 to 8.95, 47.48 to 9.05)),
        GeoPolygonRegion("AR", "Appenzell AR", "CH", labelPoint = GeoPoint(47.37, 9.36),
            vertices = listOf(47.44 to 9.24, 47.44 to 9.54, 47.31 to 9.50, 47.31 to 9.24)),
        GeoPolygonRegion("AI", "Appenzell AI", "CH", labelPoint = GeoPoint(47.31, 9.41),
            vertices = listOf(47.36 to 9.34, 47.36 to 9.49, 47.25 to 9.47, 47.25 to 9.34)),
        GeoPolygonRegion("TG", "Thurgau", "CH", labelPoint = GeoPoint(47.57, 9.08),
            vertices = listOf(47.69 to 8.70, 47.65 to 9.45, 47.47 to 9.45, 47.45 to 8.85)),
        GeoPolygonRegion("SH", "Schaffhausen", "CH", labelPoint = GeoPoint(47.72, 8.63),
            vertices = listOf(47.80 to 8.45, 47.80 to 8.86, 47.66 to 8.84, 47.66 to 8.44)),
        GeoPolygonRegion("ZH", "Zürich", "CH", labelPoint = GeoPoint(47.41, 8.65),
            vertices = listOf(47.68 to 8.38, 47.66 to 8.94, 47.22 to 8.95, 47.22 to 8.40)),
        GeoPolygonRegion("GR", "Graubünden", "CH", labelPoint = GeoPoint(46.66, 9.65),
            vertices = listOf(47.02 to 9.52, 46.92 to 10.48, 46.23 to 10.08, 46.30 to 9.15, 46.72 to 8.78)),
        GeoPolygonRegion("GL", "Glarus", "CH", labelPoint = GeoPoint(47.00, 9.06),
            vertices = listOf(47.16 to 8.95, 47.15 to 9.24, 46.81 to 9.20, 46.82 to 8.90)),
        GeoPolygonRegion("SZ", "Schwyz", "CH", labelPoint = GeoPoint(47.07, 8.74),
            vertices = listOf(47.22 to 8.45, 47.22 to 8.98, 46.92 to 8.94, 46.94 to 8.45)),
        GeoPolygonRegion("ZG", "Zug", "CH", labelPoint = GeoPoint(47.16, 8.53),
            vertices = listOf(47.24 to 8.41, 47.23 to 8.66, 47.09 to 8.65, 47.09 to 8.41)),
        GeoPolygonRegion("UR", "Uri", "CH", labelPoint = GeoPoint(46.78, 8.63),
            vertices = listOf(46.95 to 8.44, 46.94 to 8.88, 46.55 to 8.82, 46.55 to 8.40)),
        GeoPolygonRegion("NW", "Nidwalden", "CH", labelPoint = GeoPoint(46.93, 8.39),
            vertices = listOf(47.00 to 8.28, 47.00 to 8.50, 46.85 to 8.49, 46.85 to 8.28)),
        GeoPolygonRegion("OW", "Obwalden", "CH", labelPoint = GeoPoint(46.87, 8.24),
            vertices = listOf(46.98 to 8.05, 46.98 to 8.32, 46.76 to 8.34, 46.76 to 8.06)),
        GeoPolygonRegion("LU", "Luzern", "CH", labelPoint = GeoPoint(47.07, 8.11),
            vertices = listOf(47.28 to 7.86, 47.26 to 8.44, 46.82 to 8.35, 46.82 to 7.85)),
        GeoPolygonRegion("AG", "Aargau", "CH", labelPoint = GeoPoint(47.41, 8.16),
            vertices = listOf(47.62 to 7.75, 47.60 to 8.42, 47.22 to 8.40, 47.22 to 7.76)),
        GeoPolygonRegion("BS", "Basel-Stadt", "CH", labelPoint = GeoPoint(47.56, 7.60),
            vertices = listOf(47.60 to 7.55, 47.60 to 7.68, 47.52 to 7.68, 47.52 to 7.55)),
        GeoPolygonRegion("BL", "Basel-Landschaft", "CH", labelPoint = GeoPoint(47.45, 7.74),
            vertices = listOf(47.56 to 7.42, 47.56 to 7.94, 47.34 to 7.92, 47.34 to 7.42)),
        GeoPolygonRegion("SO", "Solothurn", "CH", labelPoint = GeoPoint(47.28, 7.64),
            vertices = listOf(47.42 to 7.36, 47.42 to 7.96, 47.14 to 7.94, 47.14 to 7.36)),
        GeoPolygonRegion("JU", "Jura", "CH", labelPoint = GeoPoint(47.36, 7.16),
            vertices = listOf(47.50 to 6.84, 47.48 to 7.52, 47.18 to 7.48, 47.20 to 6.84)),
        GeoPolygonRegion("NE", "Neuchâtel", "CH", labelPoint = GeoPoint(46.99, 6.78),
            vertices = listOf(47.16 to 6.46, 47.16 to 7.06, 46.84 to 7.04, 46.84 to 6.46)),
        GeoPolygonRegion("BE", "Bern", "CH", labelPoint = GeoPoint(46.82, 7.62),
            vertices = listOf(47.28 to 7.02, 47.25 to 7.90, 46.55 to 8.42, 46.40 to 7.20, 46.92 to 7.02)),
        GeoPolygonRegion("FR", "Fribourg", "CH", labelPoint = GeoPoint(46.71, 7.08),
            vertices = listOf(46.98 to 6.80, 46.96 to 7.34, 46.44 to 7.32, 46.46 to 6.78)),
        GeoPolygonRegion("VD", "Vaud", "CH", labelPoint = GeoPoint(46.56, 6.64),
            vertices = listOf(46.92 to 6.08, 46.92 to 7.15, 46.22 to 7.15, 46.28 to 6.06)),
        GeoPolygonRegion("GE", "Genève", "CH", labelPoint = GeoPoint(46.21, 6.13),
            vertices = listOf(46.36 to 5.96, 46.36 to 6.31, 46.12 to 6.30, 46.12 to 5.96)),
        GeoPolygonRegion("VS", "Valais", "CH", labelPoint = GeoPoint(46.22, 7.60),
            vertices = listOf(46.56 to 6.82, 46.58 to 8.42, 46.10 to 8.38, 45.84 to 7.12, 46.15 to 6.80)),
        GeoPolygonRegion("TI", "Ticino", "CH", labelPoint = GeoPoint(46.26, 8.85),
            vertices = listOf(46.60 to 8.40, 46.58 to 9.15, 45.82 to 9.04, 45.95 to 8.40)),
    )

    // ==================== AUSTRIA — 9 BUNDESLÄNDER ====================
    val atStates: List<GeoPolygonRegion> = listOf(
        GeoPolygonRegion("VBG", "Vorarlberg", "AT", labelPoint = GeoPoint(47.24, 9.90),
            vertices = listOf(47.58 to 9.54, 47.55 to 10.22, 46.86 to 10.18, 47.04 to 9.54)),
        GeoPolygonRegion("TIR", "Tirol", "AT", labelPoint = GeoPoint(47.24, 11.40),
            vertices = listOf(47.62 to 10.20, 47.65 to 12.65, 46.68 to 12.75, 46.86 to 10.18)),
        GeoPolygonRegion("SBG", "Salzburg", "AT", labelPoint = GeoPoint(47.42, 13.15),
            vertices = listOf(48.02 to 12.65, 47.92 to 13.95, 47.00 to 13.95, 47.02 to 12.15)),
        GeoPolygonRegion("KTN", "Kärnten", "AT", labelPoint = GeoPoint(46.76, 13.85),
            vertices = listOf(47.08 to 12.70, 47.05 to 15.05, 46.38 to 15.05, 46.55 to 12.70)),
        GeoPolygonRegion("OOE", "Oberösterreich", "AT", labelPoint = GeoPoint(48.14, 13.95),
            vertices = listOf(48.78 to 13.55, 48.62 to 14.95, 47.48 to 14.85, 47.50 to 12.75)),
        GeoPolygonRegion("STM", "Steiermark", "AT", labelPoint = GeoPoint(47.24, 15.05),
            vertices = listOf(47.82 to 13.85, 47.78 to 16.10, 46.62 to 16.05, 46.62 to 14.40)),
        GeoPolygonRegion("NOE", "Niederösterreich", "AT", labelPoint = GeoPoint(48.30, 15.80),
            vertices = listOf(49.02 to 14.95, 48.75 to 16.95, 47.52 to 16.45, 47.58 to 14.75)),
        GeoPolygonRegion("W", "Wien", "AT", labelPoint = GeoPoint(48.21, 16.37),
            vertices = listOf(48.32 to 16.18, 48.32 to 16.58, 48.11 to 16.58, 48.11 to 16.18)),
        GeoPolygonRegion("BGL", "Burgenland", "AT", labelPoint = GeoPoint(47.48, 16.42),
            vertices = listOf(48.10 to 16.75, 47.75 to 17.16, 46.85 to 16.10, 47.25 to 16.05)),
    )

    // ==================== GERMANY — 16 BUNDESLÄNDER ====================
    val deStates: List<GeoPolygonRegion> = listOf(
        GeoPolygonRegion("BY", "Bayern", "DE", labelPoint = GeoPoint(48.92, 11.45),
            vertices = listOf(50.55 to 9.05, 50.30 to 12.25, 48.75 to 13.85, 47.30 to 13.05, 47.42 to 9.65, 49.50 to 9.85)),
        GeoPolygonRegion("BW", "Baden-Württemberg", "DE", labelPoint = GeoPoint(48.62, 9.05),
            vertices = listOf(49.78 to 8.45, 49.65 to 10.45, 47.52 to 9.75, 47.56 to 7.52, 49.02 to 8.20)),
        GeoPolygonRegion("SL", "Saarland", "DE", labelPoint = GeoPoint(49.38, 6.95),
            vertices = listOf(49.64 to 6.36, 49.64 to 7.40, 49.12 to 7.40, 49.12 to 6.36)),
        GeoPolygonRegion("RP", "Rheinland-Pfalz", "DE", labelPoint = GeoPoint(50.00, 7.35),
            vertices = listOf(50.90 to 6.12, 50.85 to 8.25, 49.00 to 8.50, 49.12 to 6.36)),
        GeoPolygonRegion("HE", "Hessen", "DE", labelPoint = GeoPoint(50.62, 9.02),
            vertices = listOf(51.65 to 8.20, 51.55 to 10.15, 49.45 to 9.85, 49.65 to 7.80)),
        GeoPolygonRegion("NW", "Nordrhein-Westfalen", "DE", labelPoint = GeoPoint(51.48, 7.55),
            vertices = listOf(52.52 to 6.75, 52.45 to 9.45, 50.35 to 8.35, 50.60 to 5.90, 51.85 to 5.92)),
        GeoPolygonRegion("TH", "Thüringen", "DE", labelPoint = GeoPoint(50.86, 11.02),
            vertices = listOf(51.62 to 9.90, 51.50 to 12.60, 50.22 to 12.15, 50.30 to 9.90)),
        GeoPolygonRegion("SN", "Sachsen", "DE", labelPoint = GeoPoint(51.02, 13.40),
            vertices = listOf(51.68 to 12.00, 51.55 to 15.04, 50.20 to 14.85, 50.20 to 11.95)),
        GeoPolygonRegion("ST", "Sachsen-Anhalt", "DE", labelPoint = GeoPoint(52.00, 11.72),
            vertices = listOf(53.05 to 10.60, 52.85 to 13.15, 51.05 to 12.65, 51.25 to 10.55)),
        GeoPolygonRegion("BE", "Berlin", "DE", labelPoint = GeoPoint(52.52, 13.40),
            vertices = listOf(52.67 to 13.09, 52.67 to 13.76, 52.34 to 13.76, 52.34 to 13.09)),
        GeoPolygonRegion("BB", "Brandenburg", "DE", labelPoint = GeoPoint(52.42, 13.45),
            vertices = listOf(53.55 to 11.30, 53.35 to 14.70, 51.40 to 14.75, 51.55 to 12.40)),
        GeoPolygonRegion("MV", "Mecklenburg-Vorp.", "DE", labelPoint = GeoPoint(53.75, 12.65),
            vertices = listOf(54.65 to 10.70, 54.45 to 14.40, 53.15 to 14.35, 53.25 to 10.65)),
        GeoPolygonRegion("NI", "Niedersachsen", "DE", labelPoint = GeoPoint(52.82, 9.25),
            vertices = listOf(53.85 to 7.05, 53.65 to 11.55, 51.35 to 10.75, 51.80 to 6.75, 53.40 to 7.05)),
        GeoPolygonRegion("HB", "Bremen", "DE", labelPoint = GeoPoint(53.12, 8.78),
            vertices = listOf(53.60 to 8.48, 53.60 to 9.00, 53.01 to 9.00, 53.01 to 8.48)),
        GeoPolygonRegion("HH", "Hamburg", "DE", labelPoint = GeoPoint(53.55, 10.00),
            vertices = listOf(53.73 to 9.73, 53.73 to 10.32, 53.39 to 10.32, 53.39 to 9.73)),
        GeoPolygonRegion("SH", "Schleswig-Holstein", "DE", labelPoint = GeoPoint(54.18, 9.75),
            vertices = listOf(55.05 to 8.35, 54.65 to 11.30, 53.40 to 10.90, 53.75 to 8.50)),
    )

    val subRegionsByCountry: Map<String, List<GeoPolygonRegion>> = mapOf(
        "CH" to chCantons,
        "AT" to atStates,
        "DE" to deStates,
    )

    private val countryByCode: Map<String, GeoPolygonRegion> = countries.associateBy { it.code }

    fun countryName(code: String): String = countryByCode[code]?.name ?: code

    fun subRegionName(storageKey: String): String {
        val parts = storageKey.split(":")
        if (parts.size != 2) return storageKey
        return subRegionsByCountry[parts[0]]?.firstOrNull { it.code == parts[1] }?.name ?: parts[1]
    }

    /**
     * Resolves a WGS84 [GeoPoint] to its European country and (for CH, AT, DE) its exact
     * canton / Bundesland, with nearest-centroid fallback inside the matched country so
     * simplified polygon seams never drop kilometers.
     */
    fun resolve(point: GeoPoint): ResolvedJurisdiction? {
        val matchedCountry = countries.firstOrNull { it.contains(point) } ?: return null
        val subRegions = subRegionsByCountry[matchedCountry.code]
        if (subRegions == null) {
            return ResolvedJurisdiction(
                countryCode = matchedCountry.code,
                countryName = matchedCountry.name,
                isMicrostate = matchedCountry.isMicrostate,
            )
        }
        val exactSub = subRegions.firstOrNull { it.contains(point) }
            ?: subRegions.minByOrNull { squaredApproxDegrees(point, it.labelPoint) }
        return ResolvedJurisdiction(
            countryCode = matchedCountry.code,
            countryName = matchedCountry.name,
            isMicrostate = matchedCountry.isMicrostate,
            subRegionCode = exactSub?.code,
            subRegionName = exactSub?.name,
        )
    }

    private fun squaredApproxDegrees(a: GeoPoint, b: GeoPoint): Double {
        val dLat = a.latitude - b.latitude
        val cosLat = cos(Math.toRadians((a.latitude + b.latitude) * 0.5))
        val dLon = (a.longitude - b.longitude) * cosLat
        return dLat * dLat + dLon * dLon
    }
}
