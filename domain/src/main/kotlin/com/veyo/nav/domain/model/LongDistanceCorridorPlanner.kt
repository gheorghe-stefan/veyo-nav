package com.veyo.nav.domain.model

import java.util.PriorityQueue
import kotlin.math.min

/**
 * Automatic continental corridor planner for routes exceeding public Valhalla's
 * 1,500 km single-request path distance limit (e.g. Switzerland → Tromsø ~3,400 km,
 * or Lisbon → Nordkapp ~5,200 km).
 *
 * Uses a curated European Strategic Highway Hub Graph (major motorway interchanges
 * connected along real paved-road/ferry corridors) so intermediate leg anchors ALWAYS
 * sit on real European highways — never in the Baltic Sea, Adriatic Sea, or off-road
 * mountain peaks — and stitches the sub-legs back into one seamless [Route].
 */
object LongDistanceCorridorPlanner {

    /**
     * Public FOSSGIS Valhalla rejects routes whose road length exceeds 1,500 km (`error_code: 154`).
     * Since road distance is typically 1.25–1.45× straight-line distance, splitting any trip
     * above ~1,000 km total air distance (or any leg above ~850 km air distance) guarantees
     * every sub-leg stays comfortably inside the 1,500 km cap.
     */
    const val MAX_SINGLE_REQUEST_TOTAL_AIR_METERS = 1_000_000.0
    const val MAX_SUB_LEG_AIR_METERS = 820_000.0

    data class HighwayHub(
        val id: String,
        val name: String,
        val location: GeoPoint,
    )

    data class PlannedCorridor(
        val legs: List<List<Waypoint>>,
        val intermediateHubIds: Set<String>,
    )

    val hubs: List<HighwayHub> = listOf(
        // DACH & Alpine
        HighwayHub("zurich", "Zurich", GeoPoint(47.412, 8.545)),
        HighwayHub("basel", "Basel", GeoPoint(47.548, 7.612)),
        HighwayHub("munich", "Munich", GeoPoint(48.185, 11.615)),
        HighwayHub("vienna", "Vienna", GeoPoint(48.165, 16.380)),
        HighwayHub("innsbruck", "Innsbruck", GeoPoint(47.255, 11.395)),
        HighwayHub("stuttgart", "Stuttgart", GeoPoint(48.725, 9.115)),
        HighwayHub("frankfurt", "Frankfurt", GeoPoint(50.052, 8.590)),
        HighwayHub("nuremberg", "Nuremberg", GeoPoint(49.405, 11.155)),
        HighwayHub("hanover", "Hanover", GeoPoint(52.425, 9.765)),
        HighwayHub("hamburg", "Hamburg", GeoPoint(53.525, 10.065)),
        HighwayHub("berlin", "Berlin", GeoPoint(52.490, 13.285)),
        HighwayHub("cologne", "Cologne", GeoPoint(50.945, 7.055)),

        // Benelux, France, UK
        HighwayHub("amsterdam", "Amsterdam", GeoPoint(52.338, 4.915)),
        HighwayHub("brussels", "Brussels", GeoPoint(50.885, 4.440)),
        HighwayHub("paris", "Paris", GeoPoint(48.820, 2.350)),
        HighwayHub("lyon", "Lyon", GeoPoint(45.735, 4.865)),
        HighwayHub("marseille", "Marseille", GeoPoint(43.345, 5.385)),
        HighwayHub("bordeaux", "Bordeaux", GeoPoint(44.825, -0.530)),
        HighwayHub("toulouse", "Toulouse", GeoPoint(43.625, 1.440)),
        HighwayHub("calais", "Calais", GeoPoint(50.940, 1.885)),
        HighwayHub("london", "London", GeoPoint(51.515, -0.250)),
        HighwayHub("edinburgh", "Edinburgh", GeoPoint(55.915, -3.285)),

        // Iberia & Italy
        HighwayHub("barcelona", "Barcelona", GeoPoint(41.435, 2.185)),
        HighwayHub("madrid", "Madrid", GeoPoint(40.445, -3.665)),
        HighwayHub("valencia", "Valencia", GeoPoint(39.465, -0.435)),
        HighwayHub("seville", "Seville", GeoPoint(37.390, -5.945)),
        HighwayHub("lisbon", "Lisbon", GeoPoint(38.765, -9.165)),
        HighwayHub("milan", "Milan", GeoPoint(45.515, 9.155)),
        HighwayHub("bologna", "Bologna", GeoPoint(44.525, 11.355)),
        HighwayHub("rome", "Rome", GeoPoint(41.945, 12.605)),
        HighwayHub("naples", "Naples", GeoPoint(40.880, 14.310)),
        HighwayHub("bari", "Bari", GeoPoint(41.105, 16.845)),

        // Nordics (Denmark, Sweden, Norway, Finland)
        HighwayHub("kolding", "Kolding", GeoPoint(55.505, 9.475)),
        HighwayHub("copenhagen", "Copenhagen", GeoPoint(55.635, 12.485)),
        HighwayHub("malmo", "Malmö", GeoPoint(55.585, 13.065)),
        HighwayHub("gothenburg", "Gothenburg", GeoPoint(57.715, 12.015)),
        HighwayHub("jonkoping", "Jönköping", GeoPoint(57.775, 14.195)),
        HighwayHub("stockholm", "Stockholm", GeoPoint(59.355, 17.995)),
        HighwayHub("oslo", "Oslo", GeoPoint(59.925, 10.815)),
        HighwayHub("trondheim", "Trondheim", GeoPoint(63.415, 10.425)),
        HighwayHub("sundsvall", "Sundsvall", GeoPoint(62.390, 17.310)),
        HighwayHub("umea", "Umeå", GeoPoint(63.835, 20.265)),
        HighwayHub("lulea", "Luleå", GeoPoint(65.615, 22.135)),
        HighwayHub("mo_i_rana", "Mo i Rana", GeoPoint(66.315, 14.145)),
        HighwayHub("narvik", "Narvik", GeoPoint(68.438, 17.427)),
        HighwayHub("tromso", "Tromsø", GeoPoint(69.649, 18.955)),
        HighwayHub("alta", "Alta", GeoPoint(69.968, 23.271)),
        HighwayHub("rovaniemi", "Rovaniemi", GeoPoint(66.503, 25.729)),
        HighwayHub("oulu", "Oulu", GeoPoint(65.012, 25.495)),
        HighwayHub("helsinki", "Helsinki", GeoPoint(60.225, 24.945)),

        // Central, Eastern & Balkan Corridors
        HighwayHub("prague", "Prague", GeoPoint(50.065, 14.515)),
        HighwayHub("warsaw", "Warsaw", GeoPoint(52.215, 20.955)),
        HighwayHub("krakow", "Krakow", GeoPoint(50.025, 19.935)),
        HighwayHub("budapest", "Budapest", GeoPoint(47.435, 19.095)),
        HighwayHub("ljubljana", "Ljubljana", GeoPoint(46.075, 14.545)),
        HighwayHub("zagreb", "Zagreb", GeoPoint(45.775, 15.985)),
        HighwayHub("belgrade", "Belgrade", GeoPoint(44.815, 20.415)),
        HighwayHub("bucharest", "Bucharest", GeoPoint(44.435, 25.985)),
        HighwayHub("sofia", "Sofia", GeoPoint(42.715, 23.325)),
        HighwayHub("thessaloniki", "Thessaloniki", GeoPoint(40.675, 22.945)),
        HighwayHub("athens", "Athens", GeoPoint(38.055, 23.755)),
        HighwayHub("vilnius", "Vilnius", GeoPoint(54.685, 25.245)),
        HighwayHub("riga", "Riga", GeoPoint(56.945, 24.145)),
        HighwayHub("tallinn", "Tallinn", GeoPoint(59.415, 24.755)),
    )

    private val hubById: Map<String, HighwayHub> = hubs.associateBy { it.id }

    private val rawEdges: List<Pair<String, String>> = listOf(
        // DACH internal & cross-Alpine
        "zurich" to "basel", "zurich" to "stuttgart", "zurich" to "munich", "zurich" to "innsbruck", "zurich" to "milan",
        "basel" to "stuttgart", "basel" to "frankfurt", "basel" to "lyon", "basel" to "paris",
        "stuttgart" to "frankfurt", "stuttgart" to "munich", "stuttgart" to "nuremberg",
        "munich" to "innsbruck", "munich" to "nuremberg", "munich" to "vienna", "munich" to "prague", "munich" to "ljubljana",
        "innsbruck" to "milan", "innsbruck" to "bologna", "innsbruck" to "vienna",
        "nuremberg" to "frankfurt", "nuremberg" to "berlin", "nuremberg" to "prague", "nuremberg" to "hanover",
        "frankfurt" to "cologne", "frankfurt" to "hanover", "frankfurt" to "paris", "frankfurt" to "brussels",
        "cologne" to "amsterdam", "cologne" to "brussels", "cologne" to "hanover", "cologne" to "hamburg",
        "hanover" to "hamburg", "hanover" to "berlin", "hanover" to "amsterdam",
        "hamburg" to "berlin", "hamburg" to "kolding", "hamburg" to "copenhagen",
        "berlin" to "prague", "berlin" to "warsaw", "berlin" to "copenhagen",

        // Nordics (Sweden E4 + Norway E6 + Finland E75)
        "kolding" to "copenhagen", "kolding" to "gothenburg",
        "copenhagen" to "malmo",
        "malmo" to "gothenburg", "malmo" to "jonkoping",
        "gothenburg" to "oslo", "gothenburg" to "jonkoping",
        "jonkoping" to "stockholm", "jonkoping" to "oslo",
        "oslo" to "stockholm", "oslo" to "trondheim",
        "stockholm" to "sundsvall", "stockholm" to "helsinki",
        "trondheim" to "sundsvall", "trondheim" to "mo_i_rana",
        "sundsvall" to "umea",
        "umea" to "lulea", "umea" to "mo_i_rana",
        "mo_i_rana" to "narvik", "mo_i_rana" to "lulea",
        "lulea" to "narvik", "lulea" to "oulu", "lulea" to "rovaniemi",
        "narvik" to "tromso",
        "tromso" to "alta", "tromso" to "rovaniemi",
        "alta" to "rovaniemi",
        "rovaniemi" to "oulu",
        "oulu" to "helsinki",
        "helsinki" to "tallinn",

        // West Europe, UK & Iberia
        "amsterdam" to "brussels",
        "brussels" to "paris", "brussels" to "calais",
        "calais" to "paris", "calais" to "london",
        "london" to "edinburgh",
        "paris" to "lyon", "paris" to "bordeaux",
        "lyon" to "marseille", "lyon" to "milan", "lyon" to "toulouse", "lyon" to "bordeaux",
        "marseille" to "toulouse", "marseille" to "barcelona", "marseille" to "milan",
        "toulouse" to "bordeaux", "toulouse" to "barcelona",
        "bordeaux" to "madrid",
        "barcelona" to "valencia", "barcelona" to "madrid",
        "valencia" to "madrid", "valencia" to "seville",
        "madrid" to "seville", "madrid" to "lisbon",
        "seville" to "lisbon",

        // Italy
        "milan" to "bologna", "milan" to "ljubljana",
        "bologna" to "rome", "bologna" to "ljubljana",
        "rome" to "naples", "rome" to "bari",
        "naples" to "bari",

        // Central, Eastern, Baltics & Balkans
        "vienna" to "prague", "vienna" to "budapest", "vienna" to "ljubljana", "vienna" to "krakow",
        "prague" to "krakow", "prague" to "warsaw",
        "warsaw" to "krakow", "warsaw" to "vilnius",
        "krakow" to "budapest",
        "vilnius" to "riga",
        "riga" to "tallinn",
        "ljubljana" to "zagreb",
        "zagreb" to "budapest", "zagreb" to "belgrade",
        "budapest" to "belgrade", "budapest" to "bucharest",
        "belgrade" to "sofia", "belgrade" to "bucharest", "belgrade" to "thessaloniki",
        "bucharest" to "sofia",
        "sofia" to "thessaloniki",
        "thessaloniki" to "athens",
    )

    private val adjacency: Map<String, List<Pair<String, Double>>> by lazy {
        val map = LinkedHashMap<String, MutableList<Pair<String, Double>>>()
        for (h in hubs) map[h.id] = mutableListOf()
        for ((aId, bId) in rawEdges) {
            val a = hubById[aId] ?: continue
            val b = hubById[bId] ?: continue
            val d = RouteGeometry.distanceMeters(a.location, b.location)
            map[aId]?.add(bId to d)
            map[bId]?.add(aId to d)
        }
        map
    }

    fun needsChunkedRouting(
        waypoints: List<Waypoint>,
        maxTotalAirMeters: Double = MAX_SINGLE_REQUEST_TOTAL_AIR_METERS,
        maxLegAirMeters: Double = MAX_SUB_LEG_AIR_METERS,
    ): Boolean {
        if (waypoints.size < 2) return false
        var totalAir = 0.0
        for (i in 0 until waypoints.lastIndex) {
            val legAir = RouteGeometry.distanceMeters(waypoints[i].location, waypoints[i + 1].location)
            if (legAir > maxLegAirMeters) return true
            totalAir += legAir
        }
        return totalAir > maxTotalAirMeters
    }

    /**
     * Plans a sequence of Valhalla-safe sub-legs (each <= [maxSubLegAirMeters] air distance)
     * connecting all requested [waypoints] along real European motorway corridors.
     */
    fun planCorridor(
        waypoints: List<Waypoint>,
        penalizedHubIds: Set<String> = emptySet(),
        maxSubLegAirMeters: Double = MAX_SUB_LEG_AIR_METERS,
    ): PlannedCorridor {
        val allLegs = mutableListOf<List<Waypoint>>()
        val usedIntermediateHubs = linkedSetOf<String>()

        for (i in 0 until waypoints.lastIndex) {
            val start = waypoints[i]
            val end = waypoints[i + 1]
            val directAir = RouteGeometry.distanceMeters(start.location, end.location)
            if (directAir <= maxSubLegAirMeters && penalizedHubIds.isEmpty()) {
                allLegs += listOf(start, end)
                continue
            }

            val hubChain = shortestHubChain(
                start = start.location,
                end = end.location,
                penalizedHubIds = penalizedHubIds,
            )
            // Keep only intermediate hubs that are genuinely between start and end
            val pruned = pruneHubChain(start, end, hubChain, maxSubLegAirMeters)
            for (h in pruned) {
                usedIntermediateHubs += h.id
            }

            val fullPoints = buildList {
                add(start)
                pruned.forEach { add(Waypoint(it.location, it.name)) }
                add(end)
            }
            for (k in 0 until fullPoints.lastIndex) {
                allLegs += listOf(fullPoints[k], fullPoints[k + 1])
            }
        }

        return PlannedCorridor(legs = allLegs, intermediateHubIds = usedIntermediateHubs)
    }

    /**
     * Stitches multiple sequential [Route] legs into one continuous [Route], offsetting step
     * distances, speed-limit segments, and corridor events while removing artificial intermediate
     * `ARRIVE` / `DEPART` maneuvers at hub seams.
     */
    fun stitchRoutes(
        legs: List<Route>,
        id: String,
        summary: String,
    ): Route {
        require(legs.isNotEmpty()) { "Cannot stitch an empty list of routes" }
        if (legs.size == 1) {
            return legs.first().copy(id = id, summary = summary)
        }

        val combinedGeometry = mutableListOf<GeoPoint>()
        val combinedSteps = mutableListOf<RouteStep>()
        val combinedSpeedLimits = mutableListOf<SpeedLimitSegment>()
        val combinedCorridor = mutableListOf<CorridorTimelineItem>()
        var cumulativeDistanceMeters = 0.0
        var totalDurationSeconds = 0L

        legs.forEachIndexed { legIdx, leg ->
            val isFirst = legIdx == 0
            val isLast = legIdx == legs.lastIndex

            // Merge polyline without duplicating the seam point
            leg.geometry.forEachIndexed { ptIdx, pt ->
                if (ptIdx == 0 && combinedGeometry.isNotEmpty()) {
                    val prev = combinedGeometry.last()
                    if (RouteGeometry.distanceMeters(prev, pt) < 15.0) return@forEachIndexed
                }
                combinedGeometry += pt
            }

            // Merge steps: drop artificial intermediate ARRIVE / DEPART at hub junctions
            leg.steps.forEach { step ->
                if (!isLast && step.maneuver == ManeuverType.ARRIVE) return@forEach
                if (!isFirst && step.maneuver == ManeuverType.DEPART) return@forEach
                combinedSteps += step.copy(
                    distanceFromStartMeters = cumulativeDistanceMeters + step.distanceFromStartMeters,
                )
            }

            // Merge speed limits with cumulative offset
            leg.speedLimits.forEach { seg ->
                combinedSpeedLimits += seg.copy(
                    startDistanceMeters = cumulativeDistanceMeters + seg.startDistanceMeters,
                    endDistanceMeters = cumulativeDistanceMeters + seg.endDistanceMeters,
                )
            }

            // Merge corridor items with cumulative offset
            leg.dynamicCorridorItems.forEach { item ->
                combinedCorridor += item.copy(
                    id = "leg$legIdx-${item.id}",
                    routeDistanceMeters = cumulativeDistanceMeters + item.routeDistanceMeters,
                )
            }

            cumulativeDistanceMeters += leg.totalDistanceMeters
            totalDurationSeconds += leg.estimatedDurationSeconds
        }

        return Route(
            id = id,
            geometry = combinedGeometry,
            totalDistanceMeters = cumulativeDistanceMeters,
            estimatedDurationSeconds = totalDurationSeconds,
            steps = combinedSteps,
            summary = summary,
            dynamicCorridorItems = combinedCorridor.sortedBy { it.routeDistanceMeters },
            speedLimits = combinedSpeedLimits.sortedBy { it.startDistanceMeters },
        )
    }

    private fun shortestHubChain(
        start: GeoPoint,
        end: GeoPoint,
        penalizedHubIds: Set<String>,
    ): List<HighwayHub> {
        // Connect start to nearest 3 hubs and end to nearest 3 hubs so Dijkstra can pick
        // the optimal corridor direction immediately without backtracking.
        val startCandidates = hubs
            .map { it to RouteGeometry.distanceMeters(start, it.location) }
            .sortedBy { it.second }
            .take(4)
        val endCandidates = hubs
            .map { it to RouteGeometry.distanceMeters(end, it.location) }
            .sortedBy { it.second }
            .take(4)
            .associate { it.first.id to it.second }

        val dist = HashMap<String, Double>()
        val prev = HashMap<String, String?>()
        val pq = PriorityQueue<Pair<String, Double>>(compareBy { it.second })

        for ((hub, d0) in startCandidates) {
            val penalty = if (hub.id in penalizedHubIds) 2.2 else 1.0
            val cost = d0 * penalty
            if (cost < (dist[hub.id] ?: Double.POSITIVE_INFINITY)) {
                dist[hub.id] = cost
                prev[hub.id] = null
                pq.add(hub.id to cost)
            }
        }

        var bestEndHub: String? = null
        var bestTotalCost = Double.POSITIVE_INFINITY

        while (pq.isNotEmpty()) {
            val (u, curCost) = pq.poll() ?: break
            if (curCost > (dist[u] ?: Double.POSITIVE_INFINITY)) continue

            endCandidates[u]?.let { toEndDist ->
                val total = curCost + toEndDist
                if (total < bestTotalCost) {
                    bestTotalCost = total
                    bestEndHub = u
                }
            }

            for ((v, edgeDist) in adjacency[u].orEmpty()) {
                val penalty = if (v in penalizedHubIds) 2.4 else 1.0
                val nextCost = curCost + edgeDist * penalty
                if (nextCost < (dist[v] ?: Double.POSITIVE_INFINITY)) {
                    dist[v] = nextCost
                    prev[v] = u
                    pq.add(v to nextCost)
                }
            }
        }

        val endId = bestEndHub ?: return emptyList()
        val chain = mutableListOf<HighwayHub>()
        var cur: String? = endId
        while (cur != null) {
            hubById[cur]?.let { chain += it }
            cur = prev[cur]
        }
        chain.reverse()
        return chain
    }

    /**
     * Greedily skips unnecessary intermediate hubs while keeping every sub-leg <= [maxSubLegAirMeters],
     * and skips hubs that are right next to start or end (< 80 km) to avoid tiny micro-legs.
     */
    private fun pruneHubChain(
        start: Waypoint,
        end: Waypoint,
        hubChain: List<HighwayHub>,
        maxSubLegAirMeters: Double,
    ): List<HighwayHub> {
        val candidates = hubChain.filter { hub ->
            RouteGeometry.distanceMeters(start.location, hub.location) >= 80_000.0 &&
                RouteGeometry.distanceMeters(end.location, hub.location) >= 80_000.0
        }
        if (candidates.isEmpty()) return emptyList()

        val selected = mutableListOf<HighwayHub>()
        var anchor = start.location
        var idx = 0
        while (idx < candidates.size) {
            // If we can already reach the final destination directly within limit, stop adding hubs!
            if (RouteGeometry.distanceMeters(anchor, end.location) <= maxSubLegAirMeters) {
                break
            }
            // Jump as far forward along the hub chain as possible while staying <= maxSubLegAirMeters
            var bestNext = idx
            for (j in idx until candidates.size) {
                val d = RouteGeometry.distanceMeters(anchor, candidates[j].location)
                if (d <= maxSubLegAirMeters) {
                    bestNext = j
                }
            }
            val chosen = candidates[bestNext]
            selected += chosen
            anchor = chosen.location
            idx = bestNext + 1
        }

        // If the final chosen hub is still too far from end, ensure at least the last candidate is included
        if (RouteGeometry.distanceMeters(anchor, end.location) > maxSubLegAirMeters) {
            val lastHub = candidates.last()
            if (selected.lastOrNull()?.id != lastHub.id) {
                selected += lastHub
            }
        }
        return selected
    }

    fun isMaxDistanceError(err: Throwable?): Boolean {
        var cur = err
        var depth = 0
        while (cur != null && depth < min(6, 10)) {
            val msg = cur.message.orEmpty()
            if (msg.contains("error_code\":154") ||
                msg.contains("exceeds the max distance limit", ignoreCase = true)
            ) {
                return true
            }
            cur = cur.cause
            depth++
        }
        return false
    }
}
