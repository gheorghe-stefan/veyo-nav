package com.veyo.nav.data.routing

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.CorridorTimelineItem
import com.veyo.nav.domain.model.EuropeanJurisdictions
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.JurisdictionPolicy
import com.veyo.nav.domain.model.LongDistanceCorridorPlanner
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.domain.model.PolylineDecoder
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.RouteOptimization
import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.RouteResult
import com.veyo.nav.domain.model.RouteStep
import com.veyo.nav.domain.model.RoutingEngineSource
import com.veyo.nav.domain.model.SpeedLimitSegment
import com.veyo.nav.domain.model.TollHandling
import com.veyo.nav.domain.model.VehicleType
import com.veyo.nav.domain.port.IRoutingEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlin.math.roundToLong

/**
 * Online paved-road [IRoutingEngine] backed by a Valhalla HTTP endpoint (defaults to FOSSGIS's
 * public European Valhalla server).
 *
 * Supports:
 * - Car (`auto`) and Campervan (`truck` with physical height/width/length/weight constraints)
 * - Global AND **per-country** vignette/toll avoidance (e.g., CH vignette owned ✅ + AT vignette avoided 🚫):
 *   when countries have mixed policies, inspects returned edges via `/trace_attributes` (`admin.country_code`
 *   + `edge.toll`) and dynamically re-routes around forbidden-country toll segments using `exclude_locations`
 *   while keeping allowed-country highways enabled.
 */
class ValhallaOnlineRoutingEngine(
    private val transport: ValhallaTransport,
    private val engineSource: RoutingEngineSource =
        if (transport.isOffline) RoutingEngineSource.OFFLINE_VALHALLA else RoutingEngineSource.ONLINE_VALHALLA,
) : IRoutingEngine {

    constructor(
        endpointUrl: String = DEFAULT_VALHALLA_ENDPOINT,
        traceEndpointUrl: String = DEFAULT_VALHALLA_TRACE_ENDPOINT,
        connectTimeoutMs: Int = 6_000,
        readTimeoutMs: Int = 25_000,
    ) : this(
        transport = HttpValhallaTransport(
            endpointUrl = endpointUrl,
            traceEndpointUrl = traceEndpointUrl,
            connectTimeoutMs = connectTimeoutMs,
            readTimeoutMs = readTimeoutMs,
        ),
        engineSource = RoutingEngineSource.ONLINE_VALHALLA,
    )

    override suspend fun calculateRoutes(request: RouteRequest): RouteResult =
        withContext(Dispatchers.IO) {
            if (!transport.isOffline && LongDistanceCorridorPlanner.needsChunkedRouting(request.waypoints)) {
                return@withContext calculateLongDistanceStitchedRoutes(request)
            }

            val policy = request.jurisdictionPolicy
            val avoidCountries = countriesToAvoidTolls(policy)
            val hasMixedCountryPolicy = hasMixedPerCountryTollPolicy(policy)
            val defaultAvoidsTolls = policy.defaultRule.vignettes == TollHandling.AVOID ||
                policy.defaultRule.distanceTolls == TollHandling.AVOID
            val needsSelectiveAvoidance = hasMixedCountryPolicy && (avoidCountries.isNotEmpty() || defaultAvoidsTolls)

            val baseExclusions = request.excludedLocations.take(MAX_EXCLUDE_LOCATIONS)

            // Pass 1: if any country vignette is explicitly ALLOW (e.g., CH ✓ / AT ✓) or mixed,
            // keep use_tolls & use_highways enabled so owned-vignette highways stay usable!
            val firstResponseJson = try {
                transport.route(
                    buildRequestPayload(
                        request = request,
                        forceAllowTollsForSelectiveAvoidance = hasMixedCountryPolicy,
                        excludeLocations = baseExclusions,
                    ),
                )
            } catch (err: Throwable) {
                if (!transport.isOffline && LongDistanceCorridorPlanner.isMaxDistanceError(err)) {
                    return@withContext calculateLongDistanceStitchedRoutes(request)
                }
                throw err
            }
            var bestResult = parseResponse(firstResponseJson, request.vehicleProfile.type, request.optimization)
            var currentJson = firstResponseJson

            val finalExclusions = baseExclusions.toMutableList()
            if (needsSelectiveAvoidance) {
                repeat(2) {
                    val forbiddenPoints = runCatching {
                        findForbiddenCountryTollPoints(
                            routeJson = currentJson,
                            policy = policy,
                            vehicleType = request.vehicleProfile.type,
                        )
                    }.getOrElse { emptyList() }

                    if (forbiddenPoints.isEmpty()) return@repeat

                    forbiddenPoints.forEach { pt ->
                        if (finalExclusions.size < MAX_EXCLUDE_LOCATIONS) {
                            finalExclusions += pt
                        }
                    }

                    val refinedJson = runCatching {
                        transport.route(
                            buildRequestPayload(
                                request = request,
                                forceAllowTollsForSelectiveAvoidance = true,
                                excludeLocations = finalExclusions,
                            ),
                        )
                    }.getOrNull() ?: return@repeat

                    val refinedResult = runCatching {
                        parseResponse(refinedJson, request.vehicleProfile.type, request.optimization)
                    }.getOrNull() ?: return@repeat

                    bestResult = refinedResult
                    currentJson = refinedJson
                }
            }

            // Collect (Route, tripJson) pairs for primary + native alternates
            val parsedRoot = runCatching { JsonParser.parseString(currentJson).asJsonObject }.getOrNull()
            val primaryTrip = parsedRoot?.getAsJsonObject("trip")
            val nativeAltArray = parsedRoot?.getAsJsonArray("alternates")
            val altPairs = bestResult.alternatives.mapIndexed { idx, alt ->
                val altTrip = nativeAltArray?.takeIf { idx < it.size() }
                    ?.get(idx)?.asJsonObject?.getAsJsonObject("trip")
                alt to altTrip
            }.toMutableList()

            // When Valhalla's single-pass `alternates` returns fewer than requested (common on long
            // single-motorway corridors where alternatives share >70% overlap), synthesize fast
            // distinct alternatives in parallel (alternate feeder entry, toll-free, alternate mid-corridor).
            val targetAlts = request.maxAlternatives.coerceIn(0, RouteRequest.MAX_ALTERNATIVES)
            if (targetAlts > 0 && altPairs.size < targetAlts && request.waypoints.size == 2) {
                val primary = bestResult.primary
                val candidatePayloads = buildFallbackAlternativePayloads(
                    request = request,
                    primary = primary,
                    baseExclusions = finalExclusions,
                    forceAllowTolls = hasMixedCountryPolicy,
                    tollsAllowedByDefault = !defaultAvoidsTolls,
                )
                val synthesized = coroutineScope {
                    candidatePayloads.map { payload ->
                        async {
                            runCatching {
                                val json = transport.route(payload)
                                val root = JsonParser.parseString(json).asJsonObject
                                val trip = root.getAsJsonObject("trip") ?: return@runCatching null
                                val parsed = parseTrip(
                                    trip = trip,
                                    id = "valhalla-synth",
                                    vehicleType = request.vehicleProfile.type,
                                    summaryPrefix = "Alternative",
                                )
                                parsed to trip
                            }.getOrNull()
                        }
                    }.awaitAll().filterNotNull()
                }
                val maxAcceptableSec = (primary.estimatedDurationSeconds * 1.45).toLong()
                    .coerceAtLeast(primary.estimatedDurationSeconds + 900L)
                val comp = routeComparator(request.optimization)
                for ((candRoute, candTrip) in synthesized.sortedWith(Comparator { a, b -> comp.compare(a.first, b.first) })) {
                    if (altPairs.size >= targetAlts) break
                    if (request.optimization == RouteOptimization.FASTEST &&
                        candRoute.estimatedDurationSeconds > maxAcceptableSec
                    ) {
                        continue
                    }
                    val existing = listOf(primary) + altPairs.map { it.first }
                    if (existing.all { isDistinctRoute(candRoute, it) }) {
                        val nextIdx = altPairs.size + 1
                        altPairs += candRoute.copy(
                            id = "valhalla-alt-$nextIdx",
                            summary = "Alternative $nextIdx",
                        ) to candTrip
                    }
                }
            }

            // Strictly promote the best route per active criteria (FASTEST = lowest time,
            // SHORTEST = lowest distance) to Primary and order alternatives accordingly.
            val modeTag = if (request.optimization == RouteOptimization.SHORTEST) "shortest" else "fastest"
            val comp = routeComparator(request.optimization)
            val rankedPairs = (listOf(bestResult.primary to primaryTrip) + altPairs)
                .sortedWith(Comparator { a, b -> comp.compare(a.first, b.first) })
                .mapIndexed { idx, (route, trip) ->
                    val normalized = if (idx == 0) {
                        route.copy(
                            id = "valhalla-primary",
                            summary = "Paved (${request.vehicleProfile.type.name.lowercase()}, $modeTag)",
                        )
                    } else {
                        route.copy(
                            id = "valhalla-alt-$idx",
                            summary = "Alternative $idx",
                        )
                    }
                    normalized to trip
                }

            val winningPrimaryPair = rankedPairs.first()
            val orderedAltPairs = rankedPairs.drop(1).take(RouteRequest.MAX_ALTERNATIVES)

            // Enrich primary (full chunked /trace_attributes) and alternatives in parallel.
            // For long online alternatives (>250 km), skip multi-chunk /trace_attributes to avoid
            // hitting public FOSSGIS rate limits while still extracting maneuver tolls & ferries.
            coroutineScope {
                val primaryDeferred = async {
                    val winTrip = winningPrimaryPair.second
                    if (winTrip != null) {
                        runCatching {
                            extractTraceEnrichmentForTrip(
                                trip = winTrip,
                                vehicleType = request.vehicleProfile.type,
                                allowMultiChunkTrace = true,
                            )
                        }.getOrElse { TripTraceEnrichment() }
                    } else {
                        TripTraceEnrichment()
                    }
                }
                val altDeferreds = orderedAltPairs.map { (altRoute, altTrip) ->
                    async {
                        if (altTrip != null) {
                            runCatching {
                                extractTraceEnrichmentForTrip(
                                    trip = altTrip,
                                    vehicleType = request.vehicleProfile.type,
                                    allowMultiChunkTrace = true,
                                )
                            }.getOrElse { TripTraceEnrichment() }
                        } else {
                            TripTraceEnrichment()
                        }
                    }
                }

                val primaryEnrichment = primaryDeferred.await()
                val altEnrichments = altDeferreds.awaitAll()
                bestResult = RouteResult(
                    primary = applyTraceEnrichment(winningPrimaryPair.first, primaryEnrichment),
                    alternatives = orderedAltPairs.mapIndexed { idx, (altRoute, _) ->
                        applyTraceEnrichment(altRoute, altEnrichments.getOrElse(idx) { TripTraceEnrichment() })
                    },
                    source = engineSource,
                )
            }
            bestResult.copy(source = engineSource)
        }

    /**
     * Routes continental trips exceeding FOSSGIS Valhalla's 1,500 km single-request path limit
     * by splitting along real European motorway hub corridors, calculating each sub-leg in
     * parallel, and stitching them into one seamless [Route] (plus 1 distinct continental
     * alternative corridor when available, e.g. Sweden E4 vs. Norway E6).
     */
    private suspend fun calculateLongDistanceStitchedRoutes(request: RouteRequest): RouteResult {
        val policy = request.jurisdictionPolicy
        val hasMixedCountryPolicy = hasMixedPerCountryTollPolicy(policy)
        val baseExclusions = request.excludedLocations.take(MAX_EXCLUDE_LOCATIONS)
        val modeTag = if (request.optimization == RouteOptimization.SHORTEST) "shortest" else "fastest"

        val primaryCorridor = LongDistanceCorridorPlanner.planCorridor(request.waypoints)
        val primaryLegs = routeCorridorLegs(
            corridor = primaryCorridor,
            baseRequest = request,
            hasMixedCountryPolicy = hasMixedCountryPolicy,
            baseExclusions = baseExclusions,
        )
        val primaryRoute = stitchTracedCorridorLegs(
            tracedLegs = primaryLegs,
            id = "valhalla-primary",
            summary = "Paved (${request.vehicleProfile.type.name.lowercase()}, $modeTag)",
        )

        val candidates = mutableListOf(primaryRoute)
        val wantAlt = request.maxAlternatives > 0 &&
            request.waypoints.size == 2 &&
            primaryCorridor.intermediateHubIds.isNotEmpty()
        if (wantAlt) {
            val altCorridor = LongDistanceCorridorPlanner.planCorridor(
                waypoints = request.waypoints,
                penalizedHubIds = primaryCorridor.intermediateHubIds,
            )
            if (altCorridor.intermediateHubIds != primaryCorridor.intermediateHubIds) {
                val altRoute = runCatching {
                    val altLegs = routeCorridorLegs(
                        corridor = altCorridor,
                        baseRequest = request,
                        hasMixedCountryPolicy = hasMixedCountryPolicy,
                        baseExclusions = baseExclusions,
                    )
                    stitchTracedCorridorLegs(
                        tracedLegs = altLegs,
                        id = "valhalla-alt-1",
                        summary = "Alternative 1",
                    )
                }.getOrNull()
                if (altRoute != null && isDistinctRoute(altRoute, primaryRoute)) {
                    candidates += altRoute
                }
            }
        }

        val ranked = rankRoutesByOptimization(candidates, request.optimization)
        val winner = ranked.first().copy(
            id = "valhalla-primary",
            summary = "Paved (${request.vehicleProfile.type.name.lowercase()}, $modeTag)",
        )
        val alts = ranked.drop(1).mapIndexed { idx, r ->
            r.copy(id = "valhalla-alt-${idx + 1}", summary = "Alternative ${idx + 1}")
        }
        return RouteResult(primary = winner, alternatives = alts, source = engineSource)
    }

    private data class TracedCorridorLeg(
        val route: Route,
        val firstCountry: String? = null,
        val lastCountry: String? = null,
    )

    private fun stitchTracedCorridorLegs(
        tracedLegs: List<TracedCorridorLeg>,
        id: String,
        summary: String,
    ): Route {
        val stitched = LongDistanceCorridorPlanner.stitchRoutes(
            legs = tracedLegs.map { it.route },
            id = id,
            summary = summary,
        )
        val seamBorders = mutableListOf<CorridorTimelineItem>()
        var seamOffsetMeters = 0.0
        for (i in 0 until tracedLegs.lastIndex) {
            val prevLeg = tracedLegs[i]
            val nextLeg = tracedLegs[i + 1]
            seamOffsetMeters += prevLeg.route.totalDistanceMeters
            val from = prevLeg.lastCountry
            val to = nextLeg.firstCountry
            if (from != null && to != null && from != to) {
                val alreadyExists = stitched.dynamicCorridorItems.any { item ->
                    item.type == CorridorItemType.BORDER &&
                        kotlin.math.abs(item.routeDistanceMeters - seamOffsetMeters) < 2_500.0
                }
                if (!alreadyExists) {
                    seamBorders += CorridorTimelineItem(
                        id = "dyn-seam-border-$i-$from-$to",
                        type = CorridorItemType.BORDER,
                        routeDistanceMeters = seamOffsetMeters,
                        label = "Border $from → $to",
                        details = "International crossing",
                        location = nextLeg.route.geometry.firstOrNull() ?: prevLeg.route.geometry.lastOrNull(),
                        fromCountryCode = from,
                        toCountryCode = to,
                    )
                }
            }
        }
        val consolidatedCorridor = consolidateTollItems(stitched.dynamicCorridorItems + seamBorders)
        return stitched.copy(dynamicCorridorItems = consolidatedCorridor)
    }

    private suspend fun routeCorridorLegs(
        corridor: LongDistanceCorridorPlanner.PlannedCorridor,
        baseRequest: RouteRequest,
        hasMixedCountryPolicy: Boolean,
        baseExclusions: List<GeoPoint>,
    ): List<TracedCorridorLeg> = coroutineScope {
        corridor.legs.mapIndexed { idx, legWaypoints ->
            async(Dispatchers.IO) {
                val legReq = baseRequest.copy(
                    waypoints = legWaypoints,
                    maxAlternatives = 0,
                    originHeadingDegrees = if (idx == 0) baseRequest.originHeadingDegrees else null,
                )
                val seamRadii = buildMap {
                    if (idx > 0) put(0, HUB_SEAM_RADIUS_METERS)
                    if (idx < corridor.legs.lastIndex) put(legWaypoints.lastIndex, HUB_SEAM_RADIUS_METERS)
                }
                val payload = buildRequestPayload(
                    request = legReq,
                    forceAllowTollsForSelectiveAvoidance = hasMixedCountryPolicy,
                    excludeLocations = baseExclusions,
                    requestAlternates = 0,
                    locationRadiiMeters = seamRadii,
                )
                val json = transport.route(payload)
                val parsed = parseResponse(json, baseRequest.vehicleProfile.type, baseRequest.optimization).primary
                val trip = runCatching {
                    JsonParser.parseString(json).asJsonObject.getAsJsonObject("trip")
                }.getOrNull()
                if (trip != null) {
                    val enrichment = runCatching {
                        extractTraceEnrichmentForTrip(
                            trip = trip,
                            vehicleType = baseRequest.vehicleProfile.type,
                            allowMultiChunkTrace = true,
                        )
                    }.getOrElse { TripTraceEnrichment() }
                    TracedCorridorLeg(
                        route = applyTraceEnrichment(parsed, enrichment),
                        firstCountry = enrichment.firstCountry,
                        lastCountry = enrichment.lastCountry,
                    )
                } else {
                    TracedCorridorLeg(route = parsed)
                }
            }
        }.awaitAll()
    }

    internal fun routeComparator(optimization: RouteOptimization): Comparator<Route> =
        when (optimization) {
            RouteOptimization.FASTEST ->
                compareBy<Route> { it.estimatedDurationSeconds }.thenBy { it.totalDistanceMeters }
            RouteOptimization.SHORTEST ->
                compareBy<Route> { it.totalDistanceMeters }.thenBy { it.estimatedDurationSeconds }
        }

    internal fun rankRoutesByOptimization(
        routes: List<Route>,
        optimization: RouteOptimization,
    ): List<Route> = routes.sortedWith(routeComparator(optimization))

    internal fun isDistinctRoute(candidate: Route, reference: Route): Boolean {
        if (candidate.geometry.size < 2 || reference.geometry.size < 2) return false
        val lenDiff = kotlin.math.abs(candidate.totalDistanceMeters - reference.totalDistanceMeters)
        val sampleFractions = listOf(0.10, 0.20, 0.30, 0.42, 0.54, 0.66, 0.78, 0.88)
        var maxDeviationM = 0.0
        for (frac in sampleFractions) {
            val pt = RouteGeometry.sampleAlongRoute(candidate, candidate.totalDistanceMeters * frac).location
            val crossTrack = RouteGeometry.projectOntoRoute(reference, pt).crossTrackMeters
            if (crossTrack > maxDeviationM) maxDeviationM = crossTrack
        }
        return maxDeviationM >= 600.0 || lenDiff >= 1_200.0
    }

    private fun buildFallbackAlternativePayloads(
        request: RouteRequest,
        primary: Route,
        baseExclusions: List<GeoPoint>,
        forceAllowTolls: Boolean,
        tollsAllowedByDefault: Boolean,
    ): List<String> {
        val payloads = mutableListOf<String>()
        if (primary.totalDistanceMeters >= 6_000.0 && baseExclusions.size < MAX_EXCLUDE_LOCATIONS) {
            val feederExcl = RouteGeometry.sampleAlongRoute(primary, primary.totalDistanceMeters * 0.14).location
            payloads += buildRequestPayload(
                request = request,
                forceAllowTollsForSelectiveAvoidance = forceAllowTolls,
                excludeLocations = (baseExclusions + feederExcl).take(MAX_EXCLUDE_LOCATIONS),
                requestAlternates = 0,
            )
        }
        if (tollsAllowedByDefault || forceAllowTolls) {
            payloads += buildRequestPayload(
                request = request,
                forceAllowTollsForSelectiveAvoidance = false,
                excludeLocations = baseExclusions,
                overrideTollWeight = 0.0,
                overrideHighwayWeight = 0.45,
                requestAlternates = 0,
            )
        }
        if (primary.totalDistanceMeters >= 18_000.0 && baseExclusions.size < MAX_EXCLUDE_LOCATIONS) {
            val midExcl = RouteGeometry.sampleAlongRoute(primary, primary.totalDistanceMeters * 0.50).location
            payloads += buildRequestPayload(
                request = request,
                forceAllowTollsForSelectiveAvoidance = forceAllowTolls,
                excludeLocations = (baseExclusions + midExcl).take(MAX_EXCLUDE_LOCATIONS),
                requestAlternates = 0,
            )
        }
        return payloads
    }

    internal fun countriesToAvoidTolls(policy: JurisdictionPolicy): Set<String> =
        policy.countryOverrides
            .filterValues { rule ->
                rule.vignettes == TollHandling.AVOID || rule.distanceTolls == TollHandling.AVOID
            }
            .keys
            .map { it.uppercase() }
            .toSet()

    internal fun isCountryTollForbidden(policy: JurisdictionPolicy, countryCode: String): Boolean {
        val code = countryCode.uppercase()
        val effectiveRule = policy.countryOverrides[code] ?: policy.defaultRule
        return effectiveRule.vignettes == TollHandling.AVOID ||
            effectiveRule.distanceTolls == TollHandling.AVOID
    }

    internal fun hasMixedPerCountryTollPolicy(policy: JurisdictionPolicy): Boolean {
        val avoidCountries = countriesToAvoidTolls(policy)
        val hasExplicitAllow = policy.countryOverrides.values.any { rule ->
            rule.vignettes == TollHandling.ALLOW ||
                rule.vignettes == TollHandling.WARN ||
                rule.distanceTolls == TollHandling.ALLOW ||
                rule.distanceTolls == TollHandling.WARN
        }
        val defaultAvoidsOrPenalizes = policy.defaultRule.vignettes == TollHandling.AVOID ||
            policy.defaultRule.vignettes == TollHandling.PENALIZE ||
            policy.defaultRule.distanceTolls == TollHandling.AVOID ||
            policy.defaultRule.distanceTolls == TollHandling.PENALIZE

        // Explicit per-country ALLOW vignette ALWAYS takes precedence over generic AVOID/PENALIZE default!
        if (hasExplicitAllow && defaultAvoidsOrPenalizes) return true
        // Explicit per-country AVOID alongside allowed default or explicit ALLOW countries
        if (avoidCountries.isNotEmpty() && (hasExplicitAllow || !defaultAvoidsOrPenalizes)) return true
        return false
    }

    internal fun buildRequestPayload(
        request: RouteRequest,
        forceAllowTollsForSelectiveAvoidance: Boolean = false,
        excludeLocations: List<GeoPoint> = emptyList(),
        overrideTollWeight: Double? = null,
        overrideHighwayWeight: Double? = null,
        requestAlternates: Int = request.maxAlternatives,
        locationRadiiMeters: Map<Int, Int> = emptyMap(),
    ): String {
        val root = JsonObject()
        val locations = JsonArray()
        request.waypoints.forEachIndexed { idx, wp ->
            locations.add(
                JsonObject().apply {
                    addProperty("lat", wp.location.latitude)
                    addProperty("lon", wp.location.longitude)
                    val explicitRadius = locationRadiiMeters[idx]
                    val isIntermediateStop = idx in 1 until request.waypoints.lastIndex
                    if (explicitRadius != null && explicitRadius > 0) {
                        addProperty("radius", explicitRadius)
                    } else if (isIntermediateStop) {
                        // Allow Valhalla to evaluate all legal lanes/sliproads within 65 m of an
                        // intermediate stopover (e.g. motorway rest areas like Heidiland) jointly
                        // across incoming & outgoing legs instead of pinning onto a wrong-way ramp.
                        addProperty("radius", INTERMEDIATE_STOP_RADIUS_METERS)
                        addProperty("rank_candidates", false)
                    }
                    val heading = request.originHeadingDegrees
                    if (idx == 0 && heading != null && heading.isFinite()) {
                        val headingInt = ((heading.roundToLong().toInt() % 360) + 360) % 360
                        addProperty("heading", headingInt)
                        addProperty("heading_tolerance", 60)
                    }
                },
            )
        }
        root.add("locations", locations)

        if (excludeLocations.isNotEmpty()) {
            val excludes = JsonArray()
            excludeLocations.forEach { pt ->
                excludes.add(
                    JsonObject().apply {
                        addProperty("lat", pt.latitude)
                        addProperty("lon", pt.longitude)
                    },
                )
            }
            root.add("exclude_locations", excludes)
        }

        val isCamper = request.vehicleProfile.type == VehicleType.CAMPER
        val costing = if (isCamper) "truck" else "auto"
        root.addProperty("costing", costing)

        val costingOpts = JsonObject()
        val defaultTollRule = request.jurisdictionPolicy.defaultRule
        val tollWeight = overrideTollWeight ?: if (forceAllowTollsForSelectiveAvoidance) {
            1.0
        } else {
            when (defaultTollRule.distanceTolls) {
                TollHandling.AVOID -> 0.0
                TollHandling.PENALIZE -> 0.25
                TollHandling.ALLOW, TollHandling.WARN -> 1.0
            }
        }
        val highwayWeight = overrideHighwayWeight ?: if (forceAllowTollsForSelectiveAvoidance) {
            0.75
        } else {
            when (defaultTollRule.vignettes) {
                TollHandling.AVOID -> 0.35
                TollHandling.PENALIZE -> 0.55
                TollHandling.ALLOW, TollHandling.WARN -> 0.75
            }
        }
        val profileOpts = JsonObject().apply {
            addProperty("use_ferry", if (request.allowFerries) 0.5 else 0.0)
            addProperty("use_rail_ferry", if (request.allowRailFerries) 0.5 else 0.0)
            addProperty("use_tolls", tollWeight)
            addProperty("use_highways", highwayWeight)
            // Realistic Schengen European border crossing time (30s) instead of Valhalla's 600s default
            addProperty("country_crossing_cost", 30)
            if (request.optimization == RouteOptimization.SHORTEST) {
                addProperty("shortest", true)
            }
            if (isCamper) {
                addProperty("height", request.vehicleProfile.heightMeters)
                addProperty("width", request.vehicleProfile.widthMeters)
                addProperty("length", request.vehicleProfile.lengthMeters)
                addProperty("weight", request.vehicleProfile.weightKg / 1_000.0)
            }
            request.vehicleProfile.maxSpeedKmh?.let { addProperty("top_speed", it) }
        }
        costingOpts.add(costing, profileOpts)
        root.add("costing_options", costingOpts)

        root.addProperty("units", "kilometers")
        if (requestAlternates > 0) {
            root.addProperty("alternates", requestAlternates)
        }
        return root.toString()
    }

    private suspend fun findForbiddenCountryTollPoints(
        routeJson: String,
        policy: JurisdictionPolicy,
        vehicleType: VehicleType,
    ): List<GeoPoint> {
        val root = JsonParser.parseString(routeJson).asJsonObject
        val legs = root.getAsJsonObject("trip")?.getAsJsonArray("legs") ?: return emptyList()
        val costing = if (vehicleType == VehicleType.CAMPER) "truck" else "auto"
        val forbiddenPoints = mutableListOf<GeoPoint>()

        for (legElem in legs) {
            val shape = legElem.asJsonObject.get("shape")?.asString ?: continue
            if (shape.isBlank()) continue
            val decoded = PolylineDecoder.decode(shape, precision = 6)
            if (decoded.size < 2) continue

            val tracePayload = JsonObject().apply {
                addProperty("encoded_polyline", shape)
                addProperty("shape_match", "edge_walk")
                addProperty("costing", costing)
                add(
                    "filters",
                    JsonObject().apply {
                        add(
                            "attributes",
                            JsonArray().apply {
                                add("edge.toll")
                                add("edge.begin_shape_index")
                                add("edge.end_shape_index")
                                add("node.admin_index")
                                add("admin.country_code")
                                add("admin.country_text")
                                add("admin.state_code")
                                add("admin.state_text")
                            },
                        )
                        addProperty("action", "include")
                    },
                )
            }.toString()

            val traceBody = runCatching { transport.traceAttributes(tracePayload) }
                .getOrNull()
                ?.takeIf { hasTraceEdges(it) }
                ?: runCatching {
                    transport.traceAttributes(tracePayload.replace("\"edge_walk\"", "\"walk_or_snap\""))
                }.getOrNull()
                ?: continue
            forbiddenPoints += extractForbiddenPointsForPolicy(
                traceJson = traceBody,
                decodedShape = decoded,
                policy = policy,
            )
        }
        return sampleEvenly(forbiddenPoints, maxSamples = 6)
    }

    private fun hasTraceEdges(traceBody: String): Boolean {
        if (traceBody.isBlank()) return false
        return runCatching {
            val edges = JsonParser.parseString(traceBody).asJsonObject.safeArray("edges")
            edges != null && edges.size() > 0
        }.getOrDefault(false)
    }

    private fun buildCorridorTracePayload(
        encodedPolyline: String,
        shapeMatch: String,
        costing: String,
    ): String = JsonObject().apply {
        addProperty("encoded_polyline", encodedPolyline)
        addProperty("shape_match", shapeMatch)
        addProperty("costing", costing)
        add(
            "filters",
            JsonObject().apply {
                add(
                    "attributes",
                    JsonArray().apply {
                        add("edge.toll")
                        add("edge.tunnel")
                        add("edge.use")
                        add("edge.length")
                        add("edge.names")
                        add("edge.speed_limit")
                        add("edge.begin_shape_index")
                        add("edge.end_shape_index")
                        add("node.admin_index")
                        add("admin.country_code")
                        add("admin.country_text")
                        add("admin.state_code")
                        add("admin.state_text")
                    },
                )
                addProperty("action", "include")
            },
        )
    }.toString()

    private data class TripTraceEnrichment(
        val corridorItems: List<CorridorTimelineItem> = emptyList(),
        val speedLimits: List<SpeedLimitSegment> = emptyList(),
        val firstCountry: String? = null,
        val lastCountry: String? = null,
    )

    private fun applyTraceEnrichment(route: Route, enrichment: TripTraceEnrichment): Route {
        val enriched = route.copy(
            dynamicCorridorItems = enrichment.corridorItems,
            speedLimits = enrichment.speedLimits,
        )
        return enriched.copy(
            steps = enriched.steps.map { step ->
                step.copy(
                    speedLimitKmh = enriched.speedLimitAt(
                        step.distanceFromStartMeters + step.lengthMeters * 0.5,
                    ),
                )
            },
        )
    }

    private fun JsonObject.safeString(key: String): String? =
        get(key)?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.asString

    private fun JsonObject.safeDouble(key: String): Double? =
        get(key)?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.runCatching { asDouble }?.getOrNull()

    private fun JsonObject.safeInt(key: String): Int? =
        get(key)?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.runCatching { asInt }?.getOrNull()

    private fun JsonObject.safeBoolean(key: String): Boolean =
        get(key)?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.runCatching { asBoolean }?.getOrDefault(false) ?: false

    private fun JsonObject.safeObj(key: String): JsonObject? =
        get(key)?.takeIf { !it.isJsonNull && it.isJsonObject }?.asJsonObject

    private fun JsonObject.safeArray(key: String): JsonArray? =
        get(key)?.takeIf { !it.isJsonNull && it.isJsonArray }?.asJsonArray

    private suspend fun extractTraceEnrichmentForTrip(
        trip: JsonObject,
        vehicleType: VehicleType,
        allowMultiChunkTrace: Boolean = true,
        maxTraceChunks: Int? = null,
    ): TripTraceEnrichment {
        val legs = trip.safeArray("legs") ?: return TripTraceEnrichment()
        val costing = if (vehicleType == VehicleType.CAMPER) "truck" else "auto"
        val items = mutableListOf<CorridorTimelineItem>()
        val speedLimits = mutableListOf<SpeedLimitSegment>()
        var legStartMeters = 0.0
        var firstTripCountry: String? = null
        var lastTripCountry: String? = null
        var carryCountry: String? = null

        for (legIdx in 0 until legs.size()) {
            val leg = legs[legIdx]?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val shape = leg.safeString("shape") ?: continue
            val decoded = PolylineDecoder.decode(shape, precision = 6)
            if (decoded.size < 2) continue

            // Use Valhalla's fast graph edge_walk (supports up to 16,000 shape points / ~900 km in
            // a single ~270 ms call without walk_or_snap's 200 km distance cap).
            val allChunks = splitShapeIntoTraceChunks(
                decoded = decoded,
                maxChunkMeters = EDGE_WALK_MAX_CHUNK_METERS,
                maxChunkPoints = EDGE_WALK_MAX_CHUNK_POINTS,
            )
            val chunks = when {
                maxTraceChunks == 0 -> emptyList()
                maxTraceChunks != null && maxTraceChunks > 0 -> allChunks.take(maxTraceChunks)
                allowMultiChunkTrace || allChunks.size <= 1 -> allChunks
                else -> emptyList()
            }
            if (chunks.isNotEmpty()) {
                val chunkOffsets = mutableListOf<Double>()
                var runningOffset = legStartMeters
                for (chunk in chunks) {
                    chunkOffsets += runningOffset
                    runningOffset += RouteGeometry.polylineLengthMeters(chunk)
                }

                // Execute chunks in bounded parallel batches of 3 on Dispatchers.IO.
                // Each chunk tries edge_walk first; if edge_walk fails, falls back to walk_or_snap
                // on <= 175 km sub-chunks so corridor extraction stays resilient.
                data class ResolvedTracePart(
                    val orderKey: Int,
                    val shapePoints: List<GeoPoint>,
                    val offsetMeters: Double,
                    val traceBody: String,
                )
                val resolvedParts = mutableListOf<ResolvedTracePart>()
                for (batch in chunks.withIndex().chunked(3)) {
                    val batchResults = coroutineScope {
                        batch.map { (chunkIdx, chunk) ->
                            async(Dispatchers.IO) {
                                if (chunk.size < 2) return@async emptyList<ResolvedTracePart>()
                                val chunkOffset = chunkOffsets[chunkIdx]
                                val chunkEncoded = if (chunks.size == 1) {
                                    shape
                                } else {
                                    PolylineDecoder.encode(chunk, precision = 6)
                                }
                                val edgeWalkBody = runCatching {
                                    transport.traceAttributes(
                                        buildCorridorTracePayload(chunkEncoded, "edge_walk", costing),
                                    )
                                }.getOrNull()?.takeIf { hasTraceEdges(it) }
                                if (edgeWalkBody != null) {
                                    return@async listOf(
                                        ResolvedTracePart(
                                            orderKey = chunkIdx * 100,
                                            shapePoints = chunk,
                                            offsetMeters = chunkOffset,
                                            traceBody = edgeWalkBody,
                                        ),
                                    )
                                }

                                // Fallback to walk_or_snap on 175 km sub-chunks
                                val subChunks = splitShapeIntoTraceChunks(
                                    decoded = chunk,
                                    maxChunkMeters = 175_000.0,
                                    maxChunkPoints = 8_000,
                                )
                                var subOffset = chunkOffset
                                val parts = mutableListOf<ResolvedTracePart>()
                                for ((subIdx, sub) in subChunks.withIndex()) {
                                    val subLen = RouteGeometry.polylineLengthMeters(sub)
                                    val subEnc = PolylineDecoder.encode(sub, precision = 6)
                                    val snapBody = runCatching {
                                        transport.traceAttributes(
                                            buildCorridorTracePayload(subEnc, "walk_or_snap", costing),
                                        )
                                    }.getOrNull()
                                    if (snapBody != null) {
                                        parts += ResolvedTracePart(
                                            orderKey = chunkIdx * 100 + subIdx,
                                            shapePoints = sub,
                                            offsetMeters = subOffset,
                                            traceBody = snapBody,
                                        )
                                    }
                                    subOffset += subLen
                                }
                                parts
                            }
                        }.awaitAll()
                    }
                    batchResults.forEach { resolvedParts += it }
                }

                // Merge traced parts in strict route order, threading carryCountry across boundaries
                for (part in resolvedParts.sortedBy { it.orderKey }) {
                    runCatching {
                        val parsed = parseDynamicCorridorFromTraceWithCarry(
                            traceJson = part.traceBody,
                            decodedShape = part.shapePoints,
                            legOffsetMeters = part.offsetMeters,
                            legIndex = legIdx * 1000 + part.orderKey,
                            initialPrevCountry = carryCountry,
                        )
                        for (cand in parsed.items) {
                            val duplicate = items.any { existing ->
                                existing.type == cand.type &&
                                    kotlin.math.abs(existing.routeDistanceMeters - cand.routeDistanceMeters) < 1_000.0
                            }
                            if (!duplicate) items += cand
                        }
                        if (firstTripCountry == null && parsed.firstCountry != null) {
                            firstTripCountry = parsed.firstCountry
                        }
                        if (parsed.lastCountry != null) {
                            carryCountry = parsed.lastCountry
                            lastTripCountry = parsed.lastCountry
                        }
                    }
                    runCatching {
                        speedLimits += parseSpeedLimitsFromTrace(
                            traceJson = part.traceBody,
                            legOffsetMeters = part.offsetMeters,
                        )
                    }
                }
            }
            legStartMeters += RouteGeometry.polylineLengthMeters(decoded)
        }

        // Resolve country for maneuver-level fallback tolls that lack an explicit country code
        val borders = items.filter { it.type == CorridorItemType.BORDER }.sortedBy { it.routeDistanceMeters }
        val fallbackSingleCountry = items.firstOrNull { !it.toCountryCode.isNullOrBlank() }?.toCountryCode
        fun resolveCountryAt(distMeters: Double): String? {
            if (borders.isNotEmpty()) {
                if (distMeters < borders.first().routeDistanceMeters) {
                    return borders.first().fromCountryCode
                }
                return borders.lastOrNull { it.routeDistanceMeters <= distMeters }?.toCountryCode
            }
            return fallbackSingleCountry
        }

        // Always merge maneuver-level TOLL / FERRY / CAR_TRAIN items when not already covered by an existing interval
        val fallbackItems = runCatching { extractManeuverFallbackCorridor(trip) }.getOrElse { emptyList() }
        for (fb in fallbackItems) {
            val covered = items.any { existing ->
                val sameFamily = existing.type == fb.type || (
                    existing.type in setOf(CorridorItemType.FERRY, CorridorItemType.CAR_TRAIN) &&
                        fb.type in setOf(CorridorItemType.FERRY, CorridorItemType.CAR_TRAIN)
                    )
                if (!sameFamily) return@any false
                val existingStart = existing.routeDistanceMeters - 2_500.0
                val existingEnd = existing.routeDistanceMeters + existing.lengthMeters + 2_500.0
                fb.routeDistanceMeters in existingStart..existingEnd
            }
            if (!covered) {
                val enrichedFb = if (fb.type == CorridorItemType.TOLL && fb.toCountryCode == null) {
                    fb.copy(toCountryCode = resolveCountryAt(fb.routeDistanceMeters))
                } else {
                    fb
                }
                items += enrichedFb
            }
        }

        return TripTraceEnrichment(
            corridorItems = consolidateTollItems(items),
            speedLimits = speedLimits,
            firstCountry = firstTripCountry,
            lastCountry = lastTripCountry,
        )
    }

    /**
     * Consolidates toll entries cleanly:
     * - For general-vignette countries (CH, AT, SI, HU, RO, CZ, SK, BG), collapses all stretches
     *   in the same country into **one single vignette entry**.
     * - For distance-toll countries (FR, IT, NO, SE, DK, etc.), merges only adjacent stretches
     *   separated by a gap < 1.5 km while keeping distinct contiguous toll roads separate.
     */
    internal fun consolidateTollItems(items: List<CorridorTimelineItem>): List<CorridorTimelineItem> {
        val nonTolls = items.filter { it.type != CorridorItemType.TOLL }
        val tolls = items.filter { it.type == CorridorItemType.TOLL }
            .sortedBy { it.routeDistanceMeters }
        if (tolls.isEmpty()) return items

        val vignetteGroups = LinkedHashMap<String, MutableList<CorridorTimelineItem>>()
        val distanceTolls = mutableListOf<CorridorTimelineItem>()

        for (toll in tolls) {
            val cc = toll.toCountryCode?.trim()?.uppercase()
            if (cc != null && EuropeanJurisdictions.isGeneralVignetteCountry(cc)) {
                vignetteGroups.getOrPut(cc) { mutableListOf() } += toll
            } else {
                distanceTolls += toll
            }
        }

        val consolidated = mutableListOf<CorridorTimelineItem>()
        for ((cc, group) in vignetteGroups) {
            val first = group.first()
            val profile = EuropeanJurisdictions.profiles[cc]
            val totalLen = group.sumOf { it.lengthMeters }
            val label = if (profile != null) "${profile.countryName} Vignette" else "$cc Vignette"
            val notePart = profile?.note?.let { " • $it" }.orEmpty()
            val details = if (totalLen > 0.0) {
                "${"%.1f km motorway".format(java.util.Locale.US, totalLen / 1000.0)}$notePart"
            } else {
                profile?.note ?: "Motorway vignette"
            }
            consolidated += first.copy(
                label = label,
                details = details,
                location = group.firstOrNull { it.location != null }?.location,
                // Show general vignette strictly as a single highway-entry point event on the Route Bar
                lengthMeters = 0.0,
                toCountryCode = cc,
            )
        }

        for (dt in distanceTolls) {
            val lastIdx = consolidated.indexOfLast {
                it.type == CorridorItemType.TOLL &&
                    !EuropeanJurisdictions.isGeneralVignetteCountry(it.toCountryCode) &&
                    it.toCountryCode?.uppercase() == dt.toCountryCode?.uppercase()
            }
            if (lastIdx >= 0) {
                val prev = consolidated[lastIdx]
                val prevEnd = prev.routeDistanceMeters + prev.lengthMeters
                val gap = dt.routeDistanceMeters - prevEnd
                if (gap < 1_500.0) {
                    val mergedEnd = maxOf(prevEnd, dt.routeDistanceMeters + dt.lengthMeters)
                    val mergedLen = (mergedEnd - prev.routeDistanceMeters).coerceAtLeast(0.0)
                    consolidated[lastIdx] = prev.copy(
                        lengthMeters = mergedLen,
                        details = "${"%.1f km".format(java.util.Locale.US, mergedLen / 1000.0)}",
                    )
                    continue
                }
            }
            consolidated += dt
        }

        return (nonTolls + consolidated).sortedBy { it.routeDistanceMeters }
    }

    internal fun splitShapeIntoTraceChunks(
        decoded: List<GeoPoint>,
        maxChunkMeters: Double = 175_000.0,
        maxChunkPoints: Int = 10_000,
    ): List<List<GeoPoint>> {
        if (decoded.size < 2) return emptyList()
        val totalLen = RouteGeometry.polylineLengthMeters(decoded)
        if (totalLen <= maxChunkMeters && decoded.size <= maxChunkPoints) {
            return listOf(decoded)
        }
        val chunks = mutableListOf<List<GeoPoint>>()
        var current = mutableListOf(decoded.first())
        var currentLen = 0.0
        for (i in 1 until decoded.size) {
            val prev = decoded[i - 1]
            val cur = decoded[i]
            val segLen = RouteGeometry.distanceMeters(prev, cur)
            current += cur
            currentLen += segLen
            if ((currentLen >= maxChunkMeters || current.size >= maxChunkPoints) && i < decoded.lastIndex) {
                chunks += current
                current = mutableListOf(cur)
                currentLen = 0.0
            }
        }
        if (current.size >= 2) {
            chunks += current
        }
        return chunks
    }

    internal fun extractManeuverFallbackCorridor(trip: JsonObject): List<CorridorTimelineItem> {
        val legs = trip.safeArray("legs") ?: return emptyList()
        val items = mutableListOf<CorridorTimelineItem>()
        var cumulativeMeters = 0.0

        for (legIdx in 0 until legs.size()) {
            val leg = legs[legIdx]?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val shape = leg.safeString("shape").orEmpty()
            val decoded = if (shape.isNotBlank()) PolylineDecoder.decode(shape, precision = 6) else emptyList()
            val maneuvers = leg.safeArray("maneuvers") ?: continue
            for (mIdx in 0 until maneuvers.size()) {
                val m = maneuvers[mIdx]?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val typeCode = m.safeInt("type") ?: 0
                val lenM = (m.safeDouble("length") ?: 0.0) * 1_000.0
                val bsi = (m.safeInt("begin_shape_index") ?: 0)
                    .coerceIn(0, (decoded.size - 1).coerceAtLeast(0))
                val loc = decoded.getOrNull(bsi)
                val name = m.safeArray("street_names")
                    ?.firstOrNull()
                    ?.takeIf { !it.isJsonNull && it.isJsonPrimitive }
                    ?.asString
                    ?.takeIf { it.isNotBlank() }
                val instruction = m.safeString("instruction")?.trim()?.removeSuffix(".")

                val isFerry = m.safeBoolean("ferry") || typeCode == 28
                if (isFerry) {
                    val cleanedInst = instruction
                        ?.removePrefix("Take the ")
                        ?.removePrefix("Board the ")
                        ?.substringBefore("/")
                        ?.removeSuffix(" Ferry")
                        ?.removeSuffix(" ferry")
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                    val combinedLower = "${name.orEmpty()} ${instruction.orEmpty()}".lowercase()
                    val carTrainKeywords = listOf(
                        "autoverlad",
                        "autoschleuse",
                        "car train",
                        "shuttle train",
                        "rail shuttle",
                        "eurotunnel",
                        "le shuttle",
                        "vereina",
                        "lötschberg",
                        "loetschberg",
                        "furka",
                        "simplon",
                        "tauern",
                        "oberalp",
                    )
                    val isCarTrain = carTrainKeywords.any { it in combinedLower }
                    val cleanedName = cleanedInst ?: name?.removeSuffix(" Ferry")?.removeSuffix(" ferry")?.trim()
                    if (isCarTrain) {
                        val trainLabel = cleanedName?.takeIf { it.isNotBlank() }?.let { "Car Train: $it" }
                            ?: "Car Train Shuttle"
                        items += CorridorTimelineItem(
                            id = "maneuver-cartrain-$legIdx-$mIdx",
                            type = CorridorItemType.CAR_TRAIN,
                            routeDistanceMeters = cumulativeMeters,
                            label = trainLabel,
                            details = "${"%.1f km".format(java.util.Locale.US, lenM / 1000.0)} • Autoverlad",
                            location = loc,
                            lengthMeters = lenM,
                        )
                    } else {
                        val ferryLabel = cleanedName?.takeIf { it.isNotBlank() }?.let { "Car Ferry: $it" }
                            ?: "Car Ferry Crossing"
                        items += CorridorTimelineItem(
                            id = "maneuver-ferry-$legIdx-$mIdx",
                            type = CorridorItemType.FERRY,
                            routeDistanceMeters = cumulativeMeters,
                            label = ferryLabel,
                            details = "${"%.1f km".format(java.util.Locale.US, lenM / 1000.0)} • Vehicle ferry",
                            location = loc,
                            lengthMeters = lenM,
                        )
                    }
                } else if (m.safeBoolean("toll")) {
                    val tollDetail = name ?: instruction?.take(42)
                    items += CorridorTimelineItem(
                        id = "maneuver-toll-$legIdx-$mIdx",
                        type = CorridorItemType.TOLL,
                        routeDistanceMeters = cumulativeMeters,
                        label = tollDetail?.let { "Toll / Vignette: $it" } ?: "Toll / Vignette Stretch",
                        details = "${"%.1f km".format(java.util.Locale.US, lenM / 1000.0)}",
                        location = loc,
                        lengthMeters = lenM,
                    )
                }
                cumulativeMeters += lenM
            }
        }
        return items
    }

    /**
     * Parses real OSM `edge.speed_limit` values from Valhalla `/trace_attributes` into contiguous
     * [SpeedLimitSegment] runs. Untagged edges (`null` / missing) are skipped so the UI hides
     * the speed limit sign instead of showing a guessed value.
     */
    internal fun parseSpeedLimitsFromTrace(
        traceJson: String,
        legOffsetMeters: Double = 0.0,
    ): List<SpeedLimitSegment> {
        val traceRoot = JsonParser.parseString(traceJson).asJsonObject
        val edges = traceRoot.safeArray("edges") ?: return emptyList()
        val segments = mutableListOf<SpeedLimitSegment>()

        var cumulativeMeters = legOffsetMeters
        var activeLimit: Int? = null
        var activeStartMeters = 0.0

        fun flush(endMeters: Double) {
            val limit = activeLimit ?: return
            if (endMeters > activeStartMeters) {
                segments += SpeedLimitSegment(
                    startDistanceMeters = activeStartMeters,
                    endDistanceMeters = endMeters,
                    speedLimitKmh = limit,
                )
            }
            activeLimit = null
        }

        for (edgeElem in edges) {
            val edge = edgeElem?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val edgeLenMeters = (edge.safeDouble("length") ?: 0.0) * 1_000.0
            val edgeLimit = edge.safeInt("speed_limit")?.takeIf { it in 5..160 }
            val nextCumulative = cumulativeMeters + edgeLenMeters

            when {
                edgeLimit == null -> flush(cumulativeMeters)
                edgeLimit == activeLimit -> Unit
                else -> {
                    flush(cumulativeMeters)
                    activeLimit = edgeLimit
                    activeStartMeters = cumulativeMeters
                }
            }
            cumulativeMeters = nextCumulative
        }
        flush(cumulativeMeters)
        return segments
    }

    /**
     * Resolves an ISO-2 country code from a Valhalla `admin` entry.
     * Falls back to `country_text`, `state_text`, and `state_code` when a regional tile extract
     * lacks complete parent country polygons (so borders like AT → DE or CH → IT still resolve).
     */
    internal fun resolveAdminCountryCode(admin: JsonObject): String? {
        val code = admin.safeString("country_code")?.trim()?.uppercase()
        if (code != null && code.length == 2) return code

        val countryText = admin.safeString("country_text")?.trim()?.lowercase().orEmpty()
        if (countryText.isNotBlank()) {
            val mapped = when {
                "deutschland" in countryText || "germany" in countryText -> "DE"
                "italia" in countryText || "italy" in countryText -> "IT"
                "schweiz" in countryText || "suisse" in countryText || "svizzera" in countryText || "switzerland" in countryText -> "CH"
                "österreich" in countryText || "oesterreich" in countryText || "austria" in countryText -> "AT"
                "liechtenstein" in countryText -> "LI"
                "france" in countryText -> "FR"
                "slovenija" in countryText || "slovenia" in countryText -> "SI"
                "hrvatska" in countryText || "croatia" in countryText -> "HR"
                "españa" in countryText || "espana" in countryText || "spain" in countryText -> "ES"
                "portugal" in countryText -> "PT"
                "nederland" in countryText || "netherlands" in countryText -> "NL"
                "belgië" in countryText || "belgique" in countryText || "belgium" in countryText -> "BE"
                "luxembourg" in countryText -> "LU"
                "česko" in countryText || "czechia" in countryText || "czech republic" in countryText -> "CZ"
                "polska" in countryText || "poland" in countryText -> "PL"
                "magyarország" in countryText || "hungary" in countryText -> "HU"
                "românia" in countryText || "romania" in countryText -> "RO"
                "norge" in countryText || "norway" in countryText -> "NO"
                "sverige" in countryText || "sweden" in countryText -> "SE"
                "danmark" in countryText || "denmark" in countryText -> "DK"
                "slovensko" in countryText || "slovakia" in countryText -> "SK"
                else -> null
            }
            if (mapped != null) return mapped
        }

        val stateText = admin.safeString("state_text")?.trim()?.lowercase().orEmpty()
        val stateCode = admin.safeString("state_code")?.trim()?.uppercase().orEmpty()

        val germanStates = listOf(
            "bayern", "baden-württemberg", "baden-wuerttemberg", "hessen", "rheinland-pfalz",
            "saarland", "nordrhein-westfalen", "niedersachsen", "thüringen", "sachsen",
            "sachsen-anhalt", "brandenburg", "berlin", "hamburg", "bremen",
            "schleswig-holstein", "mecklenburg-vorpommern",
        )
        val germanCodes = setOf("BY", "BW", "HE", "RP", "SL", "NW", "NI", "TH", "SN", "ST", "BB", "HH", "HB", "SH", "MV")
        if (germanStates.any { it in stateText } || stateCode in germanCodes) return "DE"

        val italianRegions = listOf(
            "lombardia", "piemonte", "veneto", "trentino", "südtirol", "alto adige", "friuli",
            "valle d'aosta", "liguria", "emilia-romagna", "toscana", "lazio", "umbria", "marche",
            "abruzzo", "campania", "puglia", "calabria", "sicilia", "sardegna",
        )
        if (italianRegions.any { it in stateText }) return "IT"

        val austrianStates = listOf(
            "vorarlberg", "tirol", "salzburg", "kärnten", "steiermark",
            "oberösterreich", "niederösterreich", "wien", "burgenland",
        )
        if (austrianStates.any { it in stateText }) return "AT"

        val swissCantons = listOf(
            "st. gallen", "graubünden", "thurgau", "zürich", "appenzell", "glarus", "schwyz",
            "uri", "ticino", "zug", "luzern", "aargau", "schaffhausen", "basel", "bern",
            "solothurn", "fribourg", "neuchâtel", "vaud", "valais", "genève", "jura",
            "obwalden", "nidwalden",
        )
        if (swissCantons.any { it in stateText }) return "CH"

        val liechtensteinCommunes = listOf(
            "liechtenstein", "vaduz", "schaan", "balzers", "triesen", "eschen",
            "mauren", "ruggell", "gamprin", "schellenberg", "planken",
        )
        if (liechtensteinCommunes.any { it in stateText }) return "LI"

        val frenchRegions = listOf(
            "grand est", "auvergne-rhône-alpes", "bourgogne-franche-comté",
            "provence-alpes-côte d'azur", "alsace", "lorraine", "savoie", "haute-savoie",
            "haut-rhin", "bas-rhin",
        )
        if (frenchRegions.any { it in stateText }) return "FR"

        return null
    }

    /**
     * Dynamically extracts country borders, tunnels, toll stretches, car trains (`rail_ferry`),
     * and car ferries (`ferry`) directly from Valhalla `/trace_attributes` with zero hardcoded routes.
     */
    private data class TraceChunkParseResult(
        val items: List<CorridorTimelineItem>,
        val firstCountry: String?,
        val lastCountry: String?,
    )

    internal fun parseDynamicCorridorFromTrace(
        traceJson: String,
        decodedShape: List<GeoPoint>,
        legOffsetMeters: Double = 0.0,
        legIndex: Int = 0,
        initialPrevCountry: String? = null,
    ): List<CorridorTimelineItem> = consolidateTollItems(
        parseDynamicCorridorFromTraceWithCarry(
            traceJson = traceJson,
            decodedShape = decodedShape,
            legOffsetMeters = legOffsetMeters,
            legIndex = legIndex,
            initialPrevCountry = initialPrevCountry,
        ).items,
    )

    private fun parseDynamicCorridorFromTraceWithCarry(
        traceJson: String,
        decodedShape: List<GeoPoint>,
        legOffsetMeters: Double = 0.0,
        legIndex: Int = 0,
        initialPrevCountry: String? = null,
    ): TraceChunkParseResult {
        val traceRoot = JsonParser.parseString(traceJson).asJsonObject
        val admins = traceRoot.safeArray("admins")
        val countryCodes = if (admins != null) {
            (0 until admins.size()).map { idx ->
                admins[idx]?.takeIf { it.isJsonObject }?.asJsonObject?.let { resolveAdminCountryCode(it) }.orEmpty()
            }
        } else {
            emptyList()
        }
        val edges = traceRoot.safeArray("edges") ?: return TraceChunkParseResult(emptyList(), null, initialPrevCountry)

        val items = mutableListOf<CorridorTimelineItem>()
        var cumulativeMeters = legOffsetMeters
        var firstCountry: String? = null
        var prevCountry: String? = initialPrevCountry
        var activeTunnelStart: Double? = null
        var activeTunnelLen = 0.0
        var activeTunnelLoc: GeoPoint? = null
        var activeTunnelName: String? = null

        var activeTollStart: Double? = null
        var activeTollLen = 0.0
        var activeTollLoc: GeoPoint? = null
        var activeTollCountry: String? = null
        var activeTollName: String? = null

        var activeFerryStart: Double? = null
        var activeFerryLen = 0.0
        var activeFerryLoc: GeoPoint? = null
        var activeFerryName: String? = null

        var activeCarTrainStart: Double? = null
        var activeCarTrainLen = 0.0
        var activeCarTrainLoc: GeoPoint? = null
        var activeCarTrainName: String? = null

        fun flushTunnel(idx: Int) {
            val start = activeTunnelStart ?: return
            if (activeTunnelLen >= 350.0) {
                items += CorridorTimelineItem(
                    id = "dyn-tunnel-$legIndex-$idx",
                    type = CorridorItemType.TUNNEL,
                    routeDistanceMeters = start,
                    label = activeTunnelName ?: "Tunnel (${(activeTunnelLen / 1000.0).let { "%.1f km".format(java.util.Locale.US, it) }})",
                    details = "OSM tunnel",
                    location = activeTunnelLoc,
                    lengthMeters = activeTunnelLen,
                )
            }
            activeTunnelStart = null
            activeTunnelLen = 0.0
            activeTunnelLoc = null
            activeTunnelName = null
        }

        fun flushToll(idx: Int) {
            val start = activeTollStart ?: return
            if (activeTollLen >= 400.0) {
                val ctry = activeTollCountry?.let { "$it " }.orEmpty()
                val roadSuffix = activeTollName?.let { ": $it" }.orEmpty()
                items += CorridorTimelineItem(
                    id = "dyn-toll-$legIndex-$idx",
                    type = CorridorItemType.TOLL,
                    routeDistanceMeters = start,
                    label = "${ctry}Toll / Vignette$roadSuffix",
                    details = "${"%.1f km".format(java.util.Locale.US, activeTollLen / 1000.0)}",
                    location = activeTollLoc,
                    lengthMeters = activeTollLen,
                    toCountryCode = activeTollCountry,
                )
            }
            activeTollStart = null
            activeTollLen = 0.0
            activeTollLoc = null
            activeTollCountry = null
            activeTollName = null
        }

        fun flushFerry(idx: Int) {
            val start = activeFerryStart ?: return
            items += CorridorTimelineItem(
                id = "dyn-ferry-$legIndex-$idx",
                type = CorridorItemType.FERRY,
                routeDistanceMeters = start,
                label = activeFerryName?.let { "Car Ferry: $it" } ?: "Car Ferry Crossing",
                details = "Vehicle ferry",
                location = activeFerryLoc,
                lengthMeters = activeFerryLen,
            )
            activeFerryStart = null
            activeFerryLen = 0.0
            activeFerryLoc = null
            activeFerryName = null
        }

        fun flushCarTrain(idx: Int) {
            val start = activeCarTrainStart ?: return
            val cleanTrainName = activeCarTrainName
                ?.removeSuffix(" Ferry")
                ?.removeSuffix(" ferry")
                ?.trim()
                ?.takeIf { it.isNotBlank() }
            items += CorridorTimelineItem(
                id = "dyn-cartrain-$legIndex-$idx",
                type = CorridorItemType.CAR_TRAIN,
                routeDistanceMeters = start,
                label = cleanTrainName?.let { "Car Train: $it" } ?: "Car Train Shuttle",
                details = "Autoverlad",
                location = activeCarTrainLoc,
                lengthMeters = activeCarTrainLen,
            )
            activeCarTrainStart = null
            activeCarTrainLen = 0.0
            activeCarTrainLoc = null
            activeCarTrainName = null
        }

        for (i in 0 until edges.size()) {
            val edge = edges[i]?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val edgeLenMeters = (edge.safeDouble("length") ?: 0.0) * 1_000.0
            val bsi = (edge.safeInt("begin_shape_index") ?: 0).coerceIn(0, decodedShape.lastIndex)
            val edgeStartLoc = decodedShape[bsi]
            val adminIdx = edge.safeObj("end_node")?.safeInt("admin_index")
            val country = adminIdx?.let { countryCodes.getOrNull(it) }?.takeIf { it.length == 2 }
            val names = edge.safeArray("names")
                ?.firstOrNull()
                ?.takeIf { !it.isJsonNull && it.isJsonPrimitive }
                ?.asString
                ?.takeIf { it.isNotBlank() }
            val use = edge.safeString("use").orEmpty().lowercase()
            val isTunnel = edge.safeBoolean("tunnel")
            val isToll = edge.safeBoolean("toll")

            // Country border transition
            if (country != null && prevCountry != null && country != prevCountry) {
                items += CorridorTimelineItem(
                    id = "dyn-border-$legIndex-$i-$prevCountry-$country",
                    type = CorridorItemType.BORDER,
                    routeDistanceMeters = cumulativeMeters,
                    label = "Border $prevCountry → $country",
                    details = "International crossing",
                    location = edgeStartLoc,
                    fromCountryCode = prevCountry,
                    toCountryCode = country,
                )
            }
            if (country != null) {
                if (firstCountry == null) firstCountry = country
                prevCountry = country
            }

            // Merge consecutive Car Train (rail-ferry / rail_ferry) edges into a single stretch
            val isRailFerry = use == "rail-ferry" || use == "rail_ferry"
            if (isRailFerry) {
                if (activeCarTrainStart == null) {
                    activeCarTrainStart = cumulativeMeters
                    activeCarTrainLoc = edgeStartLoc
                    activeCarTrainName = names
                } else if (activeCarTrainName == null && names != null) {
                    activeCarTrainName = names
                }
                activeCarTrainLen += edgeLenMeters
            } else {
                flushCarTrain(i)
            }

            // Merge consecutive Car Ferry (ferry) edges into a single stretch
            if (use == "ferry") {
                if (activeFerryStart == null) {
                    activeFerryStart = cumulativeMeters
                    activeFerryLoc = edgeStartLoc
                    activeFerryName = names
                } else if (activeFerryName == null && names != null) {
                    activeFerryName = names
                }
                activeFerryLen += edgeLenMeters
            } else {
                flushFerry(i)
            }

            // Do not emit a duplicate tunnel entry for a rail-ferry shuttle (e.g. Vereina Tunnel)
            if (isTunnel && !isRailFerry) {
                if (activeTunnelStart == null) {
                    activeTunnelStart = cumulativeMeters
                    activeTunnelLoc = edgeStartLoc
                    activeTunnelName = names
                } else if (activeTunnelName == null && names != null) {
                    activeTunnelName = names
                }
                activeTunnelLen += edgeLenMeters
            } else {
                flushTunnel(i)
            }

            if (isToll) {
                if (activeTollStart != null && country != null && activeTollCountry != null && country != activeTollCountry) {
                    flushToll(i)
                }
                if (activeTollStart == null) {
                    activeTollStart = cumulativeMeters
                    activeTollLoc = edgeStartLoc
                    activeTollCountry = country
                    activeTollName = names
                } else if (activeTollName == null && names != null) {
                    activeTollName = names
                }
                activeTollLen += edgeLenMeters
            } else {
                flushToll(i)
            }

            cumulativeMeters += edgeLenMeters
        }
        flushCarTrain(edges.size())
        flushFerry(edges.size())
        flushTunnel(edges.size())
        flushToll(edges.size())
        return TraceChunkParseResult(
            items = items,
            firstCountry = firstCountry,
            lastCountry = prevCountry,
        )
    }

    internal fun extractForbiddenPointsForPolicy(
        traceJson: String,
        decodedShape: List<GeoPoint>,
        policy: JurisdictionPolicy,
    ): List<GeoPoint> {
        val traceRoot = JsonParser.parseString(traceJson).asJsonObject
        val admins = traceRoot.safeArray("admins") ?: return emptyList()
        val countryCodes = (0 until admins.size()).map { idx ->
            admins[idx]?.takeIf { it.isJsonObject }?.asJsonObject?.let { resolveAdminCountryCode(it) }.orEmpty()
        }
        val edges = traceRoot.safeArray("edges") ?: return emptyList()

        val result = mutableListOf<GeoPoint>()
        for (edgeElem in edges) {
            val edge = edgeElem?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val isToll = edge.safeBoolean("toll")
            if (!isToll) continue
            val adminIndex = edge.safeObj("end_node")?.safeInt("admin_index") ?: continue
            val country = countryCodes.getOrNull(adminIndex) ?: continue
            if (!isCountryTollForbidden(policy, country)) continue

            val bsi = edge.safeInt("begin_shape_index") ?: continue
            val esi = edge.safeInt("end_shape_index") ?: bsi
            val midIndex = ((bsi + esi) / 2).coerceIn(0, decodedShape.lastIndex)
            result += decodedShape[midIndex]
        }
        return result
    }

    internal fun extractForbiddenPointsFromTrace(
        traceJson: String,
        decodedShape: List<GeoPoint>,
        avoidCountries: Set<String>,
    ): List<GeoPoint> {
        val traceRoot = JsonParser.parseString(traceJson).asJsonObject
        val admins = traceRoot.safeArray("admins") ?: return emptyList()
        val countryCodes = (0 until admins.size()).map { idx ->
            admins[idx]?.takeIf { it.isJsonObject }?.asJsonObject?.let { resolveAdminCountryCode(it) }.orEmpty()
        }
        val edges = traceRoot.safeArray("edges") ?: return emptyList()

        val result = mutableListOf<GeoPoint>()
        for (edgeElem in edges) {
            val edge = edgeElem?.takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val isToll = edge.safeBoolean("toll")
            if (!isToll) continue
            val adminIndex = edge.safeObj("end_node")?.safeInt("admin_index") ?: continue
            val country = countryCodes.getOrNull(adminIndex) ?: continue
            if (country !in avoidCountries) continue

            val bsi = edge.safeInt("begin_shape_index") ?: continue
            val esi = edge.safeInt("end_shape_index") ?: bsi
            val midIndex = ((bsi + esi) / 2).coerceIn(0, decodedShape.lastIndex)
            result += decodedShape[midIndex]
        }
        return result
    }

    private fun sampleEvenly(points: List<GeoPoint>, maxSamples: Int): List<GeoPoint> {
        if (points.size <= maxSamples) return points
        val step = (points.size - 1).toDouble() / (maxSamples - 1).toDouble()
        return (0 until maxSamples).map { i ->
            points[(i * step).roundToLong().toInt().coerceIn(0, points.lastIndex)]
        }
    }

    internal fun parseResponse(
        json: String,
        vehicleType: VehicleType,
        optimization: RouteOptimization = RouteOptimization.FASTEST,
    ): RouteResult {
        val root = JsonParser.parseString(json).asJsonObject
        val trip = root.getAsJsonObject("trip")
            ?: throw IllegalStateException("Missing 'trip' object in Valhalla response")

        val modeTag = if (optimization == RouteOptimization.SHORTEST) "shortest" else "fastest"
        val primary = parseTrip(
            trip = trip,
            id = "valhalla-primary",
            vehicleType = vehicleType,
            summaryPrefix = "Paved (${vehicleType.name.lowercase()}, $modeTag)",
        )

        val alternatives = mutableListOf<Route>()
        val alternatesArray = root.getAsJsonArray("alternates")
        if (alternatesArray != null) {
            for (i in 0 until alternatesArray.size().coerceAtMost(RouteRequest.MAX_ALTERNATIVES)) {
                val altTrip = alternatesArray[i].asJsonObject.getAsJsonObject("trip") ?: continue
                alternatives += parseTrip(
                    trip = altTrip,
                    id = "valhalla-alt-${i + 1}",
                    vehicleType = vehicleType,
                    summaryPrefix = "Alternative ${i + 1}",
                )
            }
        }

        return RouteResult(primary = primary, alternatives = alternatives)
    }

    private fun parseTrip(
        trip: JsonObject,
        id: String,
        vehicleType: VehicleType,
        summaryPrefix: String,
    ): Route {
        val summaryObj = trip.getAsJsonObject("summary")
        val totalDistanceMeters = (summaryObj?.get("length")?.asDouble ?: 0.0) * 1_000.0
        val estimatedDurationSeconds = summaryObj?.get("time")?.asDouble?.roundToLong() ?: 0L

        val geometry = mutableListOf<GeoPoint>()
        val steps = mutableListOf<RouteStep>()
        var cumulativeMeters = 0.0

        val legs = trip.getAsJsonArray("legs") ?: JsonArray()
        for (legElem in legs) {
            val leg = legElem.asJsonObject
            val shape = leg.get("shape")?.asString.orEmpty()
            val decoded = PolylineDecoder.decode(shape, precision = 6)
            if (geometry.isNotEmpty() && decoded.isNotEmpty() && geometry.last() == decoded.first()) {
                geometry.addAll(decoded.drop(1))
            } else {
                geometry.addAll(decoded)
            }

            val maneuvers = leg.getAsJsonArray("maneuvers") ?: JsonArray()
            for (mElem in maneuvers) {
                val m = mElem.asJsonObject
                val lengthMeters = (m.get("length")?.asDouble ?: 0.0) * 1_000.0
                val typeCode = m.get("type")?.asInt ?: 8
                val instruction = m.get("instruction")?.asString
                val streetName = m.getAsJsonArray("street_names")?.firstOrNull()?.asString

                steps += RouteStep(
                    distanceFromStartMeters = cumulativeMeters,
                    lengthMeters = lengthMeters,
                    maneuver = mapValhallaManeuver(typeCode),
                    roadName = streetName,
                    instructionHint = instruction,
                    speedLimitKmh = null,
                )
                cumulativeMeters += lengthMeters
            }
        }

        require(geometry.size >= 2) { "Valhalla returned fewer than 2 geometry points" }

        return Route(
            id = id,
            geometry = geometry,
            totalDistanceMeters = totalDistanceMeters.coerceAtLeast(cumulativeMeters),
            estimatedDurationSeconds = estimatedDurationSeconds.coerceAtLeast(1L),
            steps = steps,
            summary = summaryPrefix,
        )
    }

    private fun mapValhallaManeuver(code: Int): ManeuverType = when (code) {
        1, 2, 3 -> ManeuverType.DEPART
        4, 5, 6 -> ManeuverType.ARRIVE
        7, 8 -> ManeuverType.STRAIGHT
        9 -> ManeuverType.SLIGHT_RIGHT
        10 -> ManeuverType.RIGHT
        11 -> ManeuverType.SHARP_RIGHT
        12, 13 -> ManeuverType.UTURN
        14 -> ManeuverType.SHARP_LEFT
        15 -> ManeuverType.LEFT
        16 -> ManeuverType.SLIGHT_LEFT
        18, 20, 23 -> ManeuverType.KEEP_RIGHT
        19, 21, 24 -> ManeuverType.KEEP_LEFT
        25 -> ManeuverType.MERGE
        26 -> ManeuverType.ROUNDABOUT_ENTER
        27 -> ManeuverType.ROUNDABOUT_EXIT
        28 -> ManeuverType.FERRY_BOARD
        29 -> ManeuverType.FERRY_EXIT
        else -> ManeuverType.STRAIGHT
    }

    companion object {
        const val DEFAULT_VALHALLA_ENDPOINT = "https://valhalla1.openstreetmap.de/route"
        const val DEFAULT_VALHALLA_TRACE_ENDPOINT = "https://valhalla1.openstreetmap.de/trace_attributes"
        private const val MAX_EXCLUDE_LOCATIONS = 24
        private const val HUB_SEAM_RADIUS_METERS = 250
        private const val INTERMEDIATE_STOP_RADIUS_METERS = 65
        private const val EDGE_WALK_MAX_CHUNK_METERS = 900_000.0
        private const val EDGE_WALK_MAX_CHUNK_POINTS = 12_000
    }
}
