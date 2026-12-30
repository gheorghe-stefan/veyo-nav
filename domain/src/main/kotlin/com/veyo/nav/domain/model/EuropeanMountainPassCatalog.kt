package com.veyo.nav.domain.model

/**
 * Curated offline catalog of paved European mountain passes at or above 1,700 m elevation.
 * Coordinates target the paved road summit so real GNSS fixes crossing within ~260 m
 * automatically log pass crossings and unlock/increment the Alpine Pass Conqueror badge.
 */
data class MountainPass(
    val id: String,
    val name: String,
    val altitudeMeters: Int,
    val countryCode: String,
    val region: String,
    val location: GeoPoint,
)

object EuropeanMountainPassCatalog {
    const val MIN_ALTITUDE_METERS = 1_700

    val passes: List<MountainPass> = listOf(
        // ==================== SWITZERLAND (CH) ====================
        MountainPass("ch-umbrail", "Umbrail Pass", 2501, "CH", "Graubünden", GeoPoint(46.5419, 10.4333)),
        MountainPass("ch-nufenen", "Nufenen Pass", 2478, "CH", "Valais / Ticino", GeoPoint(46.4778, 8.3872)),
        MountainPass("ch-great-st-bernard", "Great St. Bernard Pass", 2469, "CH", "Valais / Aosta", GeoPoint(45.8689, 7.1706)),
        MountainPass("ch-furka", "Furka Pass", 2429, "CH", "Uri / Valais", GeoPoint(46.5726, 8.4150)),
        MountainPass("ch-fluela", "Flüela Pass", 2383, "CH", "Graubünden", GeoPoint(46.7503, 9.9475)),
        MountainPass("ch-bernina", "Bernina Pass", 2328, "CH", "Graubünden", GeoPoint(46.4108, 10.0278)),
        MountainPass("ch-forcola-livigno", "Forcola di Livigno", 2315, "CH", "Graubünden / IT", GeoPoint(46.4408, 10.0564)),
        MountainPass("ch-albula", "Albula Pass", 2312, "CH", "Graubünden", GeoPoint(46.5825, 9.8378)),
        MountainPass("ch-julier", "Julier Pass", 2284, "CH", "Graubünden", GeoPoint(46.4722, 9.7278)),
        MountainPass("ch-sanetsch", "Col du Sanetsch", 2252, "CH", "Valais", GeoPoint(46.3314, 7.2875)),
        MountainPass("ch-susten", "Susten Pass", 2224, "CH", "Uri / Bern", GeoPoint(46.7294, 8.4478)),
        MountainPass("ch-grimsel", "Grimsel Pass", 2164, "CH", "Bern / Valais", GeoPoint(46.5614, 8.3375)),
        MountainPass("ch-ofenpass", "Ofenpass (Pass dal Fuorn)", 2149, "CH", "Graubünden", GeoPoint(46.6397, 10.2925)),
        MountainPass("ch-splugen", "Splügen Pass", 2114, "CH", "Graubünden / IT", GeoPoint(46.5056, 9.3303)),
        MountainPass("ch-gotthard", "Gotthard Pass", 2106, "CH", "Uri / Ticino", GeoPoint(46.5564, 8.5667)),
        MountainPass("ch-san-bernardino", "San Bernardino Pass", 2065, "CH", "Graubünden", GeoPoint(46.4961, 9.1708)),
        MountainPass("ch-oberalp", "Oberalp Pass", 2044, "CH", "Uri / Graubünden", GeoPoint(46.6589, 8.6714)),
        MountainPass("ch-simplon", "Simplon Pass", 2005, "CH", "Valais", GeoPoint(46.2508, 8.0331)),
        MountainPass("ch-klausen", "Klausen Pass", 1948, "CH", "Uri / Glarus", GeoPoint(46.8683, 8.8556)),
        MountainPass("ch-lukmanier", "Lukmanier Pass", 1915, "CH", "Graubünden / Ticino", GeoPoint(46.5631, 8.8011)),
        MountainPass("ch-glaspass", "Glaspass", 1846, "CH", "Graubünden", GeoPoint(46.6872, 9.3544)),
        MountainPass("ch-maloja", "Maloja Pass", 1815, "CH", "Graubünden", GeoPoint(46.4000, 9.6958)),
        MountainPass("ch-col-de-la-croix", "Col de la Croix", 1778, "CH", "Vaud", GeoPoint(46.3228, 7.1278)),
        MountainPass("ch-col-du-pillon", "Col du Pillon (Glacier)", 1700, "CH", "Vaud / Bern", GeoPoint(46.3536, 7.2067)),

        // ==================== AUSTRIA (AT) ====================
        MountainPass("at-oetztal-glacier", "Ötztal Glacier Road", 2829, "AT", "Tirol", GeoPoint(46.9250, 10.9469)),
        MountainPass("at-kaunertal", "Kaunertal Glacier Road", 2750, "AT", "Tirol", GeoPoint(46.8669, 10.7131)),
        MountainPass("at-edelweissspitze", "Edelweissspitze (Grossglockner)", 2571, "AT", "Salzburg", GeoPoint(47.1236, 12.8311)),
        MountainPass("at-timmelsjoch", "Timmelsjoch (Passo Rombo)", 2509, "AT", "Tirol / South Tyrol", GeoPoint(46.9053, 11.0975)),
        MountainPass("at-hochtor", "Hochtor (Grossglockner)", 2504, "AT", "Salzburg / Kärnten", GeoPoint(47.0811, 12.8428)),
        MountainPass("at-fuscher-toerl", "Fuscher Törl (Grossglockner)", 2428, "AT", "Salzburg", GeoPoint(47.1189, 12.8317)),
        MountainPass("at-staller-sattel", "Staller Sattel (Passo Stalle)", 2052, "AT", "Tirol / South Tyrol", GeoPoint(46.8878, 12.1994)),
        MountainPass("at-eisentalhoehe", "Eisentalhöhe (Nockalm)", 2042, "AT", "Kärnten", GeoPoint(46.9397, 13.7603)),
        MountainPass("at-bielerhoehe", "Bielerhöhe (Silvretta)", 2037, "AT", "Vorarlberg / Tirol", GeoPoint(46.9175, 10.0919)),
        MountainPass("at-schiestelscharte", "Schiestelscharte (Nockalm)", 2024, "AT", "Kärnten", GeoPoint(46.8781, 13.7972)),
        MountainPass("at-zillertaler-hoehen", "Zillertaler Höhenstrasse", 2020, "AT", "Tirol", GeoPoint(47.2531, 11.8397)),
        MountainPass("at-kuehtai", "Kühtaisattel", 2017, "AT", "Tirol", GeoPoint(47.2133, 11.0211)),
        MountainPass("at-hahntennjoch", "Hahntennjoch", 1894, "AT", "Tirol", GeoPoint(47.2878, 10.6519)),
        MountainPass("at-turracher-hoehe", "Turracher Höhe", 1795, "AT", "Kärnten / Steiermark", GeoPoint(46.9144, 13.8750)),
        MountainPass("at-arlberg", "Arlberg Pass", 1793, "AT", "Vorarlberg / Tirol", GeoPoint(47.1297, 10.2111)),
        MountainPass("at-soelkpass", "Sölkpass", 1790, "AT", "Steiermark", GeoPoint(47.2747, 14.0825)),
        MountainPass("at-flexenpass", "Flexen Pass", 1773, "AT", "Vorarlberg", GeoPoint(47.1578, 10.1653)),
        MountainPass("at-obertauern", "Radstädter Tauernpass (Obertauern)", 1738, "AT", "Salzburg", GeoPoint(47.2486, 13.5594)),
        MountainPass("at-villacher-alpen", "Villacher Alpenstrasse (Rosstratte)", 1732, "AT", "Kärnten", GeoPoint(46.5947, 13.7114)),

        // ==================== ITALY (IT — ALPS & DOLOMITES) ====================
        MountainPass("it-stelvio", "Passo dello Stelvio", 2757, "IT", "Lombardia / South Tyrol", GeoPoint(46.5286, 10.4533)),
        MountainPass("it-agnello", "Colle dell'Agnello (Col Agnel)", 2744, "IT", "Piemonte / FR", GeoPoint(44.6839, 6.9794)),
        MountainPass("it-gavia", "Passo di Gavia", 2621, "IT", "Lombardia", GeoPoint(46.3436, 10.4875)),
        MountainPass("it-nivolet", "Colle del Nivolet", 2612, "IT", "Piemonte / Aosta", GeoPoint(45.4797, 7.1436)),
        MountainPass("it-fauniera", "Colle Fauniera (dei Morti)", 2481, "IT", "Piemonte", GeoPoint(44.3858, 7.1219)),
        MountainPass("it-lombarda", "Colle della Lombarda", 2350, "IT", "Piemonte / FR", GeoPoint(44.2028, 7.1500)),
        MountainPass("it-foscagno", "Passo di Foscagno", 2291, "IT", "Lombardia", GeoPoint(46.4956, 10.2089)),
        MountainPass("it-sampeyre", "Colle di Sampeyre", 2284, "IT", "Piemonte", GeoPoint(44.5494, 7.1186)),
        MountainPass("it-sella", "Passo Sella", 2240, "IT", "Dolomites", GeoPoint(46.5086, 11.7572)),
        MountainPass("it-pordoi", "Passo Pordoi", 2239, "IT", "Dolomites", GeoPoint(46.4875, 11.8125)),
        MountainPass("it-giau", "Passo Giau", 2236, "IT", "Dolomites", GeoPoint(46.4828, 12.0539)),
        MountainPass("it-pennes", "Passo di Pennes (Penser Joch)", 2211, "IT", "South Tyrol", GeoPoint(46.8186, 11.4425)),
        MountainPass("it-eira", "Passo d'Eira", 2208, "IT", "Lombardia", GeoPoint(46.5397, 10.1656)),
        MountainPass("it-valparola", "Passo Valparola", 2192, "IT", "Dolomites", GeoPoint(46.5297, 11.9922)),
        MountainPass("it-campo-imperatore", "Campo Imperatore", 2130, "IT", "Abruzzo", GeoPoint(42.4436, 13.5586)),
        MountainPass("it-gardena", "Passo Gardena", 2121, "IT", "Dolomites", GeoPoint(46.5497, 11.8086)),
        MountainPass("it-falzarego", "Passo Falzarego", 2105, "IT", "Dolomites", GeoPoint(46.5189, 12.0094)),
        MountainPass("it-giovo", "Passo di Monte Giovo (Jaufenpass)", 2094, "IT", "South Tyrol", GeoPoint(46.8406, 11.3219)),
        MountainPass("it-fedaia", "Passo Fedaia", 2057, "IT", "Dolomites", GeoPoint(46.4536, 11.8886)),
        MountainPass("it-manghen", "Passo Manghen", 2047, "IT", "Trentino", GeoPoint(46.1753, 11.4394)),
        MountainPass("it-sestriere", "Colle del Sestriere", 2035, "IT", "Piemonte", GeoPoint(44.9583, 6.8794)),
        MountainPass("it-valles", "Passo Valles", 2032, "IT", "Dolomites", GeoPoint(46.3389, 11.8006)),
        MountainPass("it-erbe", "Passo delle Erbe (Würzjoch)", 2003, "IT", "South Tyrol", GeoPoint(46.6750, 11.8136)),
        MountainPass("it-maddalena", "Colle della Maddalena (Larche)", 1996, "IT", "Piemonte / FR", GeoPoint(44.4219, 6.8986)),
        MountainPass("it-san-marco", "Passo San Marco", 1992, "IT", "Lombardia", GeoPoint(46.0469, 9.6228)),
        MountainPass("it-rolle", "Passo Rolle", 1984, "IT", "Dolomites", GeoPoint(46.2967, 11.7872)),
        MountainPass("it-san-pellegrino", "Passo San Pellegrino", 1918, "IT", "Dolomites", GeoPoint(46.3786, 11.7914)),
        MountainPass("it-croce-domini", "Passo di Croce Domini", 1892, "IT", "Lombardia", GeoPoint(45.9089, 10.4106)),
        MountainPass("it-tonale", "Passo del Tonale", 1883, "IT", "Lombardia / Trentino", GeoPoint(46.2581, 10.5806)),
        MountainPass("it-campolongo", "Passo Campolongo", 1875, "IT", "Dolomites", GeoPoint(46.5197, 11.8739)),
        MountainPass("it-mortirolo", "Passo del Mortirolo", 1852, "IT", "Lombardia", GeoPoint(46.2481, 10.2994)),
        MountainPass("it-vivione", "Passo del Vivione", 1828, "IT", "Lombardia", GeoPoint(46.0444, 10.1978)),
        MountainPass("it-lavaze", "Passo di Lavazè", 1808, "IT", "Trentino", GeoPoint(46.3547, 11.4919)),
        MountainPass("it-tre-croci", "Passo Tre Croci", 1805, "IT", "Dolomites", GeoPoint(46.5558, 12.2036)),
        MountainPass("it-furcia", "Passo Furcia (Furkelpass)", 1759, "IT", "South Tyrol", GeoPoint(46.7161, 11.9708)),
        MountainPass("it-costa-lunga", "Passo di Costalunga (Karerpass)", 1752, "IT", "Dolomites", GeoPoint(46.4050, 11.6083)),

        // ==================== FRANCE (FR — ALPS & PYRENEES) ====================
        MountainPass("fr-bonette", "Cime de la Bonette", 2802, "FR", "Alpes-Maritimes", GeoPoint(44.3211, 6.8075)),
        MountainPass("fr-iseran", "Col de l'Iseran", 2770, "FR", "Savoie", GeoPoint(45.4169, 7.0308)),
        MountainPass("fr-galibier", "Col du Galibier", 2642, "FR", "Savoie / Hautes-Alpes", GeoPoint(45.0642, 6.4078)),
        MountainPass("fr-granon", "Col du Granon", 2413, "FR", "Hautes-Alpes", GeoPoint(44.9628, 6.6114)),
        MountainPass("fr-izoard", "Col d'Izoard", 2360, "FR", "Hautes-Alpes", GeoPoint(44.8200, 6.7350)),
        MountainPass("fr-cayolle", "Col de la Cayolle", 2326, "FR", "Alpes-de-Haute-Provence", GeoPoint(44.2592, 6.7439)),
        MountainPass("fr-loze", "Col de la Loze", 2304, "FR", "Savoie", GeoPoint(45.4164, 6.6003)),
        MountainPass("fr-allos", "Col d'Allos", 2247, "FR", "Alpes-de-Haute-Provence", GeoPoint(44.2972, 6.5944)),
        MountainPass("fr-petit-st-bernard", "Col du Petit Saint-Bernard", 2188, "FR", "Savoie / IT", GeoPoint(45.6803, 6.8839)),
        MountainPass("fr-tourmalet", "Col du Tourmalet", 2115, "FR", "Pyrenees", GeoPoint(42.9083, 0.1453)),
        MountainPass("fr-vars", "Col de Vars", 2108, "FR", "Hautes-Alpes", GeoPoint(44.5392, 6.7028)),
        MountainPass("fr-champs", "Col des Champs", 2087, "FR", "Alpes-Maritimes", GeoPoint(44.1764, 6.7022)),
        MountainPass("fr-mont-cenis", "Col du Mont Cenis", 2083, "FR", "Savoie / IT", GeoPoint(45.2597, 6.9006)),
        MountainPass("fr-croix-de-fer", "Col de la Croix-de-Fer", 2067, "FR", "Savoie", GeoPoint(45.2275, 6.2031)),
        MountainPass("fr-lautaret", "Col du Lautaret", 2058, "FR", "Hautes-Alpes", GeoPoint(45.0353, 6.4056)),
        MountainPass("fr-pailheres", "Port de Pailhères", 2001, "FR", "Pyrenees", GeoPoint(42.7336, 1.9922)),
        MountainPass("fr-madeleine", "Col de la Madeleine", 1993, "FR", "Savoie", GeoPoint(45.4350, 6.3756)),
        MountainPass("fr-roselend", "Cormet de Roselend", 1968, "FR", "Savoie", GeoPoint(45.6914, 6.6908)),
        MountainPass("fr-glandon", "Col du Glandon", 1924, "FR", "Savoie", GeoPoint(45.2397, 6.1758)),
        MountainPass("fr-puymorens", "Col du Puymorens", 1915, "FR", "Pyrenees", GeoPoint(42.5597, 1.8108)),
        MountainPass("fr-ventoux", "Mont Ventoux (Col des Tempêtes)", 1909, "FR", "Vaucluse", GeoPoint(44.1736, 5.2786)),
        MountainPass("fr-montgenevre", "Col de Montgenèvre", 1850, "FR", "Hautes-Alpes", GeoPoint(44.9311, 6.7236)),
        MountainPass("fr-echelle", "Col de l'Échelle", 1762, "FR", "Hautes-Alpes", GeoPoint(45.0267, 6.6567)),
        MountainPass("fr-aubisque", "Col d'Aubisque", 1709, "FR", "Pyrenees", GeoPoint(42.9767, -0.3397)),

        // ==================== ANDORRA (AD) & SPAIN (ES) ====================
        MountainPass("ad-envalira", "Port d'Envalira", 2408, "AD", "Andorra", GeoPoint(42.5403, 1.7194)),
        MountainPass("ad-ordino", "Coll d'Ordino", 1980, "AD", "Andorra", GeoPoint(42.5561, 1.5719)),
        MountainPass("es-veleta", "Sierra Nevada (Hoya de la Mora)", 2500, "ES", "Andalusia", GeoPoint(37.0933, -3.3869)),
        MountainPass("es-bonaigua", "Port de la Bonaigua", 2072, "ES", "Catalonia / Pyrenees", GeoPoint(42.6639, 0.9808)),
        MountainPass("es-creueta", "Coll de la Creueta", 1888, "ES", "Catalonia", GeoPoint(42.3011, 1.9917)),
        MountainPass("es-navacerrada", "Puerto de Navacerrada", 1858, "ES", "Madrid / Segovia", GeoPoint(40.7886, -4.0036)),
        MountainPass("es-cotos", "Puerto de Cotos", 1830, "ES", "Guadarrama", GeoPoint(40.8222, -3.9617)),
        MountainPass("es-navafria", "Puerto de Navafría", 1778, "ES", "Guadarrama", GeoPoint(41.0017, -3.8228)),
        MountainPass("es-portalet", "Col du Pourtalet (Portalet)", 1794, "ES", "Pyrenees / FR", GeoPoint(42.8056, -0.4183)),

        // ==================== ROMANIA (RO), BALKANS & NORDICS ====================
        MountainPass("ro-transalpina", "Transalpina (Pasul Urdele)", 2145, "RO", "Carpathians", GeoPoint(45.3444, 23.6533)),
        MountainPass("ro-transfagarasan", "Transfăgărășan (Bâlea Lac)", 2042, "RO", "Carpathians", GeoPoint(45.6039, 24.6169)),
        MountainPass("me-sedlo", "Sedlo Pass (Durmitor)", 1907, "ME", "Montenegro", GeoPoint(43.0994, 19.0511)),
        MountainPass("no-juvasshytta", "Juvasshytta Road (Jotunheimen)", 1841, "NO", "Innlandet", GeoPoint(61.6761, 8.3694)),
        MountainPass("gr-katara", "Katara Pass (Pindus)", 1705, "GR", "Epirus / Thessaly", GeoPoint(39.7964, 21.2292)),
    )

    private val byId: Map<String, MountainPass> = passes.associateBy { it.id }

    fun findById(id: String): MountainPass? = byId[id]

    /**
     * Fast nearest-pass lookup with coarse degree bounding rejection (~0.005° ≈ 550 m)
     * before computing Haversine distance.
     */
    fun findNearbyPass(location: GeoPoint, maxRadiusMeters: Double = 260.0): MountainPass? {
        var best: MountainPass? = null
        var bestDist = maxRadiusMeters
        for (pass in passes) {
            if (kotlin.math.abs(pass.location.latitude - location.latitude) > 0.006) continue
            if (kotlin.math.abs(pass.location.longitude - location.longitude) > 0.009) continue
            val d = RouteGeometry.distanceMeters(location, pass.location)
            if (d <= bestDist) {
                bestDist = d
                best = pass
            }
        }
        return best
    }
}
