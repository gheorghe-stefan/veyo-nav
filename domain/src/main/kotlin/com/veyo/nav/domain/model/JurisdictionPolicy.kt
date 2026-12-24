package com.veyo.nav.domain.model

/**
 * How a routing engine should handle a toll or tax category.
 */
enum class TollHandling {
    ALLOW,
    PENALIZE,
    AVOID,
    WARN,
}

/**
 * Data-driven road tax and toll policy for a single jurisdiction (ISO 3166-1 alpha-2 country code).
 */
data class JurisdictionRule(
    val countryCode: String,
    val vignettes: TollHandling = TollHandling.ALLOW,
    val distanceTolls: TollHandling = TollHandling.ALLOW,
    val tunnelTolls: TollHandling = TollHandling.ALLOW,
    val specialTaxRoads: TollHandling = TollHandling.ALLOW,
) {
    init {
        require(countryCode.isNotBlank()) { "countryCode must not be blank" }
    }
}

/**
 * European-wide policy table with per-country overrides.
 */
data class JurisdictionPolicy(
    val defaultRule: JurisdictionRule = JurisdictionRule(countryCode = "DEFAULT"),
    val countryOverrides: Map<String, JurisdictionRule> = emptyMap(),
) {
    fun ruleFor(countryCode: String): JurisdictionRule =
        countryOverrides[countryCode.uppercase()] ?: defaultRule
}
