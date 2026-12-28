package com.veyo.nav.domain.model

sealed class PackRoutePlan {
    data class SinglePack(val pack: RegionPack) : PackRoutePlan()
    data class MultiPackChain(
        val packs: List<RegionPack>,
        val bridgePoints: List<GeoPoint>,
    ) : PackRoutePlan()
    data class MissingPacks(val missingPackIds: List<String>) : PackRoutePlan()
}

/**
 * Pure planner selecting the smallest single installed routing pack or a shortest overlapping
 * chain of installed packs (up to 3 packs) to route across regional pack boundaries offline.
 */
object MultiPackRoutingPlanner {

    private const val MAX_CHAIN_LENGTH = 3

    fun plan(
        waypoints: List<GeoPoint>,
        installedPacks: List<RegionPack>,
        allCatalogPacks: List<RegionPack>,
    ): PackRoutePlan {
        if (waypoints.isEmpty()) return PackRoutePlan.MissingPacks(emptyList())

        // 1. Prefer smallest single installed pack covering all waypoints
        val singleMatch = installedPacks
            .filter { pack -> waypoints.all { wp -> pack.bounds.contains(wp) } }
            .minByOrNull { packAreaScore(it) }
        if (singleMatch != null) {
            return PackRoutePlan.SinglePack(singleMatch)
        }

        // 2. Try BFS shortest overlapping chain of installed packs from start to end
        val start = waypoints.first()
        val end = waypoints.last()
        val startCandidates = installedPacks.filter { it.bounds.contains(start) }
            .sortedBy { packAreaScore(it) }
        val endCandidateIds = installedPacks.filter { it.bounds.contains(end) }.map { it.id }.toSet()

        if (startCandidates.isNotEmpty() && endCandidateIds.isNotEmpty()) {
            val queue = ArrayDeque<List<RegionPack>>()
            val visited = HashSet<String>()
            for (p in startCandidates) {
                queue.addLast(listOf(p))
                visited += p.id
            }
            while (queue.isNotEmpty()) {
                val chain = queue.removeFirst()
                val last = chain.last()
                if (last.id in endCandidateIds && chain.size >= 2) {
                    val bridges = chain.zipWithNext().mapNotNull { (a, b) -> overlapCenter(a.bounds, b.bounds) }
                    if (bridges.size == chain.size - 1) {
                        return PackRoutePlan.MultiPackChain(chain, bridges)
                    }
                }
                if (chain.size >= MAX_CHAIN_LENGTH) continue
                for (next in installedPacks) {
                    if (next.id in visited) continue
                    if (overlapCenter(last.bounds, next.bounds) != null) {
                        visited += next.id
                        queue.addLast(chain + next)
                    }
                }
            }
        }

        // 3. Identify missing catalog packs for uncovered waypoints (or spanning gap)
        val missing = LinkedHashSet<String>()
        for (wp in waypoints) {
            val coveredInstalled = installedPacks.any { it.bounds.contains(wp) }
            if (!coveredInstalled) {
                allCatalogPacks
                    .filter { it.routingTarFileName != null && it.bounds.contains(wp) }
                    .minByOrNull { packAreaScore(it) }
                    ?.let { missing += it.id }
            }
        }
        return PackRoutePlan.MissingPacks(missing.toList())
    }

    private fun packAreaScore(pack: RegionPack): Double {
        val dLat = (pack.bounds.northEast.latitude - pack.bounds.southWest.latitude).coerceAtLeast(0.0)
        val dLon = (pack.bounds.northEast.longitude - pack.bounds.southWest.longitude).coerceAtLeast(0.0)
        return dLat * dLon
    }

    private fun overlapCenter(a: BoundingBox, b: BoundingBox): GeoPoint? {
        val minLat = maxOf(a.southWest.latitude, b.southWest.latitude)
        val maxLat = minOf(a.northEast.latitude, b.northEast.latitude)
        val minLon = maxOf(a.southWest.longitude, b.southWest.longitude)
        val maxLon = minOf(a.northEast.longitude, b.northEast.longitude)
        if (minLat >= maxLat || minLon >= maxLon) return null
        return GeoPoint((minLat + maxLat) / 2.0, (minLon + maxLon) / 2.0)
    }
}
