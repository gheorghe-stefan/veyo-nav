package com.veyo.nav.domain.model

/**
 * Data-driven European road tax/toll profile for a single country.
 */
data class CountryTaxProfile(
    val countryCode: String,
    val countryName: String,
    val requiresVignette: Boolean,
    val hasDistanceTolls: Boolean,
    val hasAlpineTunnelTolls: Boolean,
    val note: String,
)

/**
 * Data-driven European jurisdiction table (no hardcoded country flags in routing logic).
 */
object EuropeanJurisdictions {
    val profiles: Map<String, CountryTaxProfile> = listOf(
        CountryTaxProfile("CH", "Switzerland", true, false, false, "Annual motorway vignette (40 CHF)"),
        CountryTaxProfile("AT", "Austria", true, false, true, "Vignette + special tunnel tolls (Arlberg/Brenner)"),
        CountryTaxProfile("DE", "Germany", false, false, false, "No passenger/<=3.5t camper motorway toll"),
        CountryTaxProfile("IT", "Italy", false, true, true, "Distance motorway tolls + alpine tunnels"),
        CountryTaxProfile("FR", "France", false, true, true, "Péage distance tolls + alpine tunnels"),
        CountryTaxProfile("SI", "Slovenia", true, false, true, "e-Vignette + Karawanks tunnel"),
        CountryTaxProfile("HU", "Hungary", true, false, false, "e-Matrica motorway vignette"),
        CountryTaxProfile("RO", "Romania", true, false, false, "Rovinieta road tax"),
        CountryTaxProfile("CZ", "Czechia", true, false, false, "e-Vignette (eDalnice)"),
        CountryTaxProfile("SK", "Slovakia", true, false, false, "e-Vignette (eZnamka)"),
        CountryTaxProfile("BG", "Bulgaria", true, false, false, "e-Vignette (BG Toll)"),
        CountryTaxProfile("HR", "Croatia", false, true, false, "Distance motorway tolls"),
        CountryTaxProfile("ES", "Spain", false, true, false, "Distance motorway tolls (selected autopistas)"),
        CountryTaxProfile("PT", "Portugal", false, true, false, "Distance & electronic motorway tolls"),
        CountryTaxProfile("PL", "Poland", false, true, false, "Distance motorway tolls (selected sections)"),
        CountryTaxProfile("GR", "Greece", false, true, false, "Distance motorway tolls"),
        CountryTaxProfile("DK", "Denmark", false, true, false, "Bridge tolls (Great Belt / Øresund)"),
        CountryTaxProfile("NO", "Norway", false, true, false, "AutoPASS road/bridge tolls & ferries"),
        CountryTaxProfile("SE", "Sweden", false, true, false, "Bridge & urban congestion charges"),
    ).associateBy { it.countryCode }

    fun isGeneralVignetteCountry(countryCode: String?): Boolean {
        val code = countryCode?.trim()?.uppercase() ?: return false
        val profile = profiles[code] ?: return false
        return profile.requiresVignette && !profile.hasDistanceTolls
    }

    fun policyFor(
        defaultHandling: TollHandling = TollHandling.WARN,
        countryOverrides: Map<String, TollHandling> = emptyMap(),
    ): JurisdictionPolicy {
        val defaultRule = JurisdictionRule(
            countryCode = "DEFAULT",
            vignettes = defaultHandling,
            distanceTolls = defaultHandling,
            tunnelTolls = defaultHandling,
            specialTaxRoads = defaultHandling,
        )
        val normalizedOverrides = countryOverrides.mapKeys { it.key.uppercase() }
        val overrides = profiles.mapValues { (code, profile) ->
            val handling = normalizedOverrides[code] ?: defaultHandling
            JurisdictionRule(
                countryCode = code,
                vignettes = if (profile.requiresVignette) handling else TollHandling.ALLOW,
                distanceTolls = if (profile.hasDistanceTolls) handling else TollHandling.ALLOW,
                tunnelTolls = if (profile.hasAlpineTunnelTolls) handling else TollHandling.ALLOW,
                specialTaxRoads = handling,
            )
        }
        return JurisdictionPolicy(defaultRule = defaultRule, countryOverrides = overrides)
    }
}
