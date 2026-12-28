package com.veyo.nav.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MultiPackRoutingPlannerTest {

    private val rhine = RegionPack(
        id = "rhine-valley-home",
        name = "Rhine Valley",
        subtitle = "Home",
        countryCodes = listOf("CH", "AT", "LI", "DE"),
        bounds = BoundingBox(GeoPoint(47.15, 9.15), GeoPoint(48.05, 10.35)),
        estimatedSizeMb = 18L,
        routingTarFileName = "rhine-valley-home-valhalla.tar",
        routingEstimatedSizeMb = 28L,
    )
    private val dach = RegionPack(
        id = "dach-core",
        name = "DACH Core",
        subtitle = "CH/AT/South DE",
        countryCodes = listOf("CH", "AT", "DE"),
        bounds = BoundingBox(GeoPoint(45.80, 5.95), GeoPoint(49.00, 14.50)),
        estimatedSizeMb = 420L,
        routingTarFileName = "dach-core-valhalla.tar",
        routingEstimatedSizeMb = 380L,
    )
    private val northItaly = RegionPack(
        id = "northern-italy",
        name = "Northern Italy",
        subtitle = "Milan/Dolomites",
        countryCodes = listOf("IT"),
        bounds = BoundingBox(GeoPoint(44.20, 7.50), GeoPoint(47.10, 13.80)),
        estimatedSizeMb = 310L,
        routingTarFileName = "northern-italy-valhalla.tar",
        routingEstimatedSizeMb = 320L,
    )
    private val nordics = RegionPack(
        id = "nordics-south",
        name = "Southern Norway & Sweden",
        subtitle = "Oslo/Stockholm",
        countryCodes = listOf("NO", "SE"),
        bounds = BoundingBox(GeoPoint(57.50, 4.80), GeoPoint(63.50, 18.50)),
        estimatedSizeMb = 380L,
        routingTarFileName = "nordics-south-valhalla.tar",
        routingEstimatedSizeMb = 260L,
    )

    private val catalog = listOf(rhine, dach, northItaly, nordics)

    @Test
    fun `smallest single installed pack covering all waypoints is selected`() {
        val altstaetten = GeoPoint(47.376, 9.546)
        val bregenz = GeoPoint(47.503, 9.747)

        val plan = MultiPackRoutingPlanner.plan(
            waypoints = listOf(altstaetten, bregenz),
            installedPacks = listOf(dach, rhine),
            allCatalogPacks = catalog,
        )
        assertTrue(plan is PackRoutePlan.SinglePack)
        assertEquals("rhine-valley-home", (plan as PackRoutePlan.SinglePack).pack.id)
    }

    @Test
    fun `two overlapping installed packs form a bridge chain`() {
        val zurich = GeoPoint(47.376, 8.541)
        val milan = GeoPoint(45.464, 9.190)

        val plan = MultiPackRoutingPlanner.plan(
            waypoints = listOf(zurich, milan),
            installedPacks = listOf(dach, northItaly),
            allCatalogPacks = catalog,
        )
        assertTrue(plan is PackRoutePlan.MultiPackChain)
        val chain = plan as PackRoutePlan.MultiPackChain
        assertEquals(listOf("dach-core", "northern-italy"), chain.packs.map { it.id })
        assertEquals(1, chain.bridgePoints.size)
        val bridge = chain.bridgePoints.single()
        assertTrue(dach.bounds.contains(bridge))
        assertTrue(northItaly.bounds.contains(bridge))
    }

    @Test
    fun `uncovered destination suggests missing catalog pack`() {
        val zurich = GeoPoint(47.376, 8.541)
        val milan = GeoPoint(45.464, 9.190)

        val plan = MultiPackRoutingPlanner.plan(
            waypoints = listOf(zurich, milan),
            installedPacks = listOf(dach),
            allCatalogPacks = catalog,
        )
        assertTrue(plan is PackRoutePlan.MissingPacks)
        assertEquals(listOf("northern-italy"), (plan as PackRoutePlan.MissingPacks).missingPackIds)
    }

    @Test
    fun `disconnected installed packs return MissingPacks`() {
        val zurich = GeoPoint(47.376, 8.541)
        val oslo = GeoPoint(59.913, 10.752)

        val plan = MultiPackRoutingPlanner.plan(
            waypoints = listOf(zurich, oslo),
            installedPacks = listOf(dach, nordics),
            allCatalogPacks = catalog,
        )
        assertTrue(plan is PackRoutePlan.MissingPacks)
    }
}
