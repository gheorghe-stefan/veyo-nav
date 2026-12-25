package com.veyo.nav.data.routing

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.veyo.nav.data.network.NetworkTrafficCategory
import com.veyo.nav.data.network.NetworkTrafficTracker
import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.CorridorTimelineItem
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.JurisdictionPolicy
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.domain.model.PolylineDecoder
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.RouteOptimization
import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.RouteResult
import com.veyo.nav.domain.model.RouteStep
import com.veyo.nav.domain.model.SpeedLimitSegment
import com.veyo.nav.domain.model.TollHandling
import com.veyo.nav.domain.model.VehicleType
import com.veyo.nav.domain.port.IRoutingEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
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
    private val endpointUrl: String = DEFAULT_VALHALLA_ENDPOINT,
    private val traceEndpointUrl: String = DEFAULT_VALHALLA_TRACE_ENDPOINT,
    private val connectTimeoutMs: Int = 6_000,
    private val readTimeoutMs: Int = 10_000,
) : IRoutingEngine {

    override suspend fun calculateRoutes(request: RouteRequest): RouteResult =
        withContext(Dispatchers.IO) {
            val policy = request.jurisdictionPolicy
            val avoidCountries = countriesToAvoidTolls(policy)
            val hasMixedCountryPolicy = hasMixedPerCountryTollPolicy(policy)
            val defaultAvoidsTolls = policy.defaultRule.vignettes == TollHandling.AVOID ||
                policy.defaultRule.distanceTolls == TollHandling.AVOID
            val needsSelectiveAvoidance = hasMixedCountryPolicy && (avoidCountries.isNotEmpty() || defaultAvoidsTolls)

            val baseExclusions = request.excludedLocations.take(MAX_EXCLUDE_LOCATIONS)

            // Pass 1: if any country vignette is explicitly ALLOW (e.g., CH ✓ / AT ✓) or mixed,
            // keep use_tolls & use_highways enabled so owned-vignette highways stay usable!
            val firstResponseJson = postJson(
                url = endpointUrl,
                payload = buildRequestPayload(
                    request = request,
                    forceAllowTollsForSelectiveAvoidance = hasMixedCountryPolicy,
                    excludeLocations = baseExclusions,
                ),
            )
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
                        postJson(
                            url = endpointUrl,
                            payload = buildRequestPayload(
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
                                val json = postJson(endpointUrl, payload)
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

            // Enrich BOTH primary AND all alternative routes in parallel with dynamic borders, tunnels,
            // tolls, car trains, ferries, AND real OSM speed limits from /trace_attributes.
            coroutineScope {
                val primaryDeferred = async {
                    val winTrip = winningPrimaryPair.second
                    if (winTrip != null) {
                        runCatching {
                            extractTraceEnrichmentForTrip(winTrip, request.vehicleProfile.type)
                        }.getOrElse { TripTraceEnrichment() }
                    } else {
                        TripTraceEnrichment()
                    }
                }
                val altDeferreds = orderedAltPairs.map { (_, altTrip) ->
                    async {
                        if (altTrip != null) {
                            runCatching {
                                extractTraceEnrichmentForTrip(altTrip, request.vehicleProfile.type)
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
                )
            }
            bestResult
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
    ): String {
        val root = JsonObject()
        val locations = JsonArray()
        request.waypoints.forEach { wp ->
            locations.add(
                JsonObject().apply {
                    addProperty("lat", wp.location.latitude)
                    addProperty("lon", wp.location.longitude)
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

    private fun findForbiddenCountryTollPoints(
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
                addProperty("shape_match", "walk_or_snap")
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
                            },
                        )
                        addProperty("action", "include")
                    },
                )
            }.toString()

            val traceBody = postJson(traceEndpointUrl, tracePayload)
            forbiddenPoints += extractForbiddenPointsForPolicy(
                traceJson = traceBody,
                decodedShape = decoded,
                policy = policy,
            )
        }
        return sampleEvenly(forbiddenPoints, maxSamples = 6)
    }

    private data class TripTraceEnrichment(
        val corridorItems: List<CorridorTimelineItem> = emptyList(),
        val speedLimits: List<SpeedLimitSegment> = emptyList(),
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

    private fun extractTraceEnrichmentForTrip(
        trip: JsonObject,
        vehicleType: VehicleType,
    ): TripTraceEnrichment {
        val legs = trip.getAsJsonArray("legs") ?: return TripTraceEnrichment()
        val costing = if (vehicleType == VehicleType.CAMPER) "truck" else "auto"
        val items = mutableListOf<CorridorTimelineItem>()
        val speedLimits = mutableListOf<SpeedLimitSegment>()
        var legStartMeters = 0.0

        for (legIdx in 0 until legs.size()) {
            val leg = legs[legIdx].asJsonObject
            val shape = leg.get("shape")?.asString ?: continue
            val decoded = PolylineDecoder.decode(shape, precision = 6)
            if (decoded.size < 2) continue

            val tracePayload = JsonObject().apply {
                addProperty("encoded_polyline", shape)
                addProperty("shape_match", "walk_or_snap")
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
                            },
                        )
                        addProperty("action", "include")
                    },
                )
            }.toString()

            val traceBody = postJson(traceEndpointUrl, tracePayload)
            items += parseDynamicCorridorFromTrace(
                traceJson = traceBody,
                decodedShape = decoded,
                legOffsetMeters = legStartMeters,
                legIndex = legIdx,
            )
            speedLimits += parseSpeedLimitsFromTrace(
                traceJson = traceBody,
                legOffsetMeters = legStartMeters,
            )
            legStartMeters += RouteGeometry.polylineLengthMeters(decoded)
        }
        return TripTraceEnrichment(corridorItems = items, speedLimits = speedLimits)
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
        val edges = traceRoot.getAsJsonArray("edges") ?: return emptyList()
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
            val edge = edgeElem.asJsonObject
            val edgeLenMeters = (edge.get("length")?.asDouble ?: 0.0) * 1_000.0
            val edgeLimit = edge.get("speed_limit")
                ?.takeIf { !it.isJsonNull }
                ?.asInt
                ?.takeIf { it in 5..160 }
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
     * Dynamically extracts country borders, tunnels, toll stretches, car trains (`rail_ferry`),
     * and car ferries (`ferry`) directly from Valhalla `/trace_attributes` with zero hardcoded routes.
     */
    internal fun parseDynamicCorridorFromTrace(
        traceJson: String,
        decodedShape: List<GeoPoint>,
        legOffsetMeters: Double = 0.0,
        legIndex: Int = 0,
    ): List<CorridorTimelineItem> {
        val traceRoot = JsonParser.parseString(traceJson).asJsonObject
        val admins = traceRoot.getAsJsonArray("admins")
        val countryCodes = if (admins != null) {
            (0 until admins.size()).map { idx ->
                admins[idx].asJsonObject.get("country_code")?.asString?.uppercase().orEmpty()
            }
        } else {
            emptyList()
        }
        val edges = traceRoot.getAsJsonArray("edges") ?: return emptyList()

        val items = mutableListOf<CorridorTimelineItem>()
        var cumulativeMeters = legOffsetMeters
        var prevCountry: String? = null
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
            items += CorridorTimelineItem(
                id = "dyn-cartrain-$legIndex-$idx",
                type = CorridorItemType.CAR_TRAIN,
                routeDistanceMeters = start,
                label = activeCarTrainName?.let { "Car Train: $it" } ?: "Car Train Shuttle",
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
            val edge = edges[i].asJsonObject
            val edgeLenMeters = (edge.get("length")?.asDouble ?: 0.0) * 1_000.0
            val bsi = (edge.get("begin_shape_index")?.asInt ?: 0).coerceIn(0, decodedShape.lastIndex)
            val edgeStartLoc = decodedShape[bsi]
            val adminIdx = edge.getAsJsonObject("end_node")?.get("admin_index")?.asInt
            val country = adminIdx?.let { countryCodes.getOrNull(it) }?.takeIf { it.length == 2 }
            val names = edge.getAsJsonArray("names")?.firstOrNull()?.asString?.takeIf { it.isNotBlank() }
            val use = edge.get("use")?.asString.orEmpty().lowercase()
            val isTunnel = edge.get("tunnel")?.asBoolean == true
            val isToll = edge.get("toll")?.asBoolean == true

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
            if (country != null) prevCountry = country

            // Merge consecutive Car Train (rail_ferry) edges into a single stretch
            if (use == "rail_ferry") {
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

            if (isTunnel) {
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
        return items
    }

    internal fun extractForbiddenPointsForPolicy(
        traceJson: String,
        decodedShape: List<GeoPoint>,
        policy: JurisdictionPolicy,
    ): List<GeoPoint> {
        val traceRoot = JsonParser.parseString(traceJson).asJsonObject
        val admins = traceRoot.getAsJsonArray("admins") ?: return emptyList()
        val countryCodes = (0 until admins.size()).map { idx ->
            admins[idx].asJsonObject.get("country_code")?.asString?.uppercase().orEmpty()
        }
        val edges = traceRoot.getAsJsonArray("edges") ?: return emptyList()

        val result = mutableListOf<GeoPoint>()
        for (edgeElem in edges) {
            val edge = edgeElem.asJsonObject
            val isToll = edge.get("toll")?.asBoolean == true
            if (!isToll) continue
            val adminIndex = edge.getAsJsonObject("end_node")?.get("admin_index")?.asInt ?: continue
            val country = countryCodes.getOrNull(adminIndex) ?: continue
            if (!isCountryTollForbidden(policy, country)) continue

            val bsi = edge.get("begin_shape_index")?.asInt ?: continue
            val esi = edge.get("end_shape_index")?.asInt ?: bsi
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
        val admins = traceRoot.getAsJsonArray("admins") ?: return emptyList()
        val countryCodes = (0 until admins.size()).map { idx ->
            admins[idx].asJsonObject.get("country_code")?.asString?.uppercase().orEmpty()
        }
        val edges = traceRoot.getAsJsonArray("edges") ?: return emptyList()

        val result = mutableListOf<GeoPoint>()
        for (edgeElem in edges) {
            val edge = edgeElem.asJsonObject
            val isToll = edge.get("toll")?.asBoolean == true
            if (!isToll) continue
            val adminIndex = edge.getAsJsonObject("end_node")?.get("admin_index")?.asInt ?: continue
            val country = countryCodes.getOrNull(adminIndex) ?: continue
            if (country !in avoidCountries) continue

            val bsi = edge.get("begin_shape_index")?.asInt ?: continue
            val esi = edge.get("end_shape_index")?.asInt ?: bsi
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

    private fun postJson(url: String, payload: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "VeyoNav/0.9.5")
        }

        return try {
            val reqBytes = payload.toByteArray(Charsets.UTF_8).size.toLong()
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload)
                writer.flush()
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                val err = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                NetworkTrafficTracker.recordHttpExchange(
                    category = NetworkTrafficCategory.OTHER,
                    urlString = url,
                    requestBodyBytes = reqBytes,
                    responseBodyBytes = err.toByteArray(Charsets.UTF_8).size.toLong(),
                )
                throw IllegalStateException("Valhalla HTTP $code: ${err.take(200)}")
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            NetworkTrafficTracker.recordHttpExchange(
                category = NetworkTrafficCategory.OTHER,
                urlString = url,
                requestBodyBytes = reqBytes,
                responseBodyBytes = body.toByteArray(Charsets.UTF_8).size.toLong(),
            )
            body
        } finally {
            connection.disconnect()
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
    }
}
