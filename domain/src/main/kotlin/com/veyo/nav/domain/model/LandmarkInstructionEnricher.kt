package com.veyo.nav.domain.model

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Concise spatial landmark phrase attached to a turn maneuver.
 */
data class LandmarkCue(
    val voicePhrase: String,
    val displayPhrase: String,
)

/**
 * Pure-Kotlin enricher that augments turn instructions with:
 * 1. Fixed offline route structures (`TUNNEL`, `BORDER`, `TOLL`, `CAR_TRAIN`, `FERRY`).
 * 2. Clearly visible roadside POIs (e.g. fuel stations, recognizable restaurants/fast-food)
 *    with verified left/right side-of-road geometry for low/medium-speed turns.
 */
object LandmarkInstructionEnricher {

    private const val MAX_POI_SPEED_KMH = 70.0
    private const val MAX_POI_CROSS_TRACK_METERS = 35.0
    private const val MIN_POI_SIDE_OFFSET_METERS = 4.0
    private const val POI_BEFORE_WINDOW_METERS = -100.0
    private const val POI_AFTER_WINDOW_METERS = 30.0
    private const val STRUCTURE_WINDOW_METERS = 120.0
    private const val MAX_DISPLAY_NAME_LENGTH = 16

    private val GENERIC_POI_NAMES = setOf(
        "parking",
        "fuel",
        "gas station",
        "petrol",
        "rest area",
        "restaurant",
        "ev charging",
        "charging station",
        "unnamed",
        "service",
    )

    private val VISIBLE_POI_CATEGORIES = setOf(
        PoiCategory.FUEL,
        PoiCategory.RESTAURANT,
        PoiCategory.EV_CHARGING,
    )

    fun isEligibleManeuver(maneuver: ManeuverType): Boolean = when (maneuver) {
        ManeuverType.LEFT,
        ManeuverType.RIGHT,
        ManeuverType.SHARP_LEFT,
        ManeuverType.SHARP_RIGHT,
        ManeuverType.SLIGHT_LEFT,
        ManeuverType.SLIGHT_RIGHT,
        ManeuverType.KEEP_LEFT,
        ManeuverType.KEEP_RIGHT,
        ManeuverType.ROUNDABOUT_ENTER,
        ManeuverType.ROUNDABOUT_EXIT,
        ManeuverType.MERGE,
        ManeuverType.UTURN,
        -> true
        else -> false
    }

    /**
     * Finds at most one high-confidence landmark cue for [step], prioritizing fixed route
     * structures (always offline & deterministic) over clearly visible roadside POIs.
     */
    fun findCue(
        route: Route,
        step: RouteStep,
        nearbyPois: List<Poi>,
        speedKmh: Double,
    ): LandmarkCue? {
        if (!isEligibleManeuver(step.maneuver)) return null
        val maneuverMeters = step.distanceFromStartMeters

        // 1. Fixed route structures (tunnels, borders, tolls, car trains, ferries)
        findStructureCue(route.dynamicCorridorItems, maneuverMeters)?.let { return it }

        // 2. Clearly visible POIs (only at city/rural speeds where visual scanning is calm)
        val checkSpeedKmh = step.speedLimitKmh?.toDouble() ?: speedKmh
        if (nearbyPois.isEmpty() || checkSpeedKmh > MAX_POI_SPEED_KMH) {
            return null
        }
        return findVisiblePoiCue(route, maneuverMeters, nearbyPois)
    }

    private fun findStructureCue(
        items: List<CorridorTimelineItem>,
        maneuverMeters: Double,
    ): LandmarkCue? {
        for (item in items) {
            val startM = item.routeDistanceMeters
            val endM = startM + item.lengthMeters.coerceAtLeast(0.0)
            when (item.type) {
                CorridorItemType.TUNNEL -> {
                    if (maneuverMeters in endM..(endM + STRUCTURE_WINDOW_METERS)) {
                        return LandmarkCue(
                            voicePhrase = "just after the tunnel",
                            displayPhrase = "after tunnel",
                        )
                    }
                    if (maneuverMeters in (startM - STRUCTURE_WINDOW_METERS).coerceAtLeast(0.0)..startM) {
                        return LandmarkCue(
                            voicePhrase = "just before the tunnel",
                            displayPhrase = "before tunnel",
                        )
                    }
                }
                CorridorItemType.BORDER -> {
                    if (maneuverMeters in (startM - STRUCTURE_WINDOW_METERS)..(startM + STRUCTURE_WINDOW_METERS)) {
                        return LandmarkCue(
                            voicePhrase = "at the border",
                            displayPhrase = "at border",
                        )
                    }
                }
                CorridorItemType.TOLL -> {
                    if (maneuverMeters in endM..(endM + 100.0)) {
                        return LandmarkCue(
                            voicePhrase = "just after the toll",
                            displayPhrase = "after toll",
                        )
                    }
                    if (maneuverMeters in (startM - 100.0).coerceAtLeast(0.0)..startM) {
                        return LandmarkCue(
                            voicePhrase = "just before the toll",
                            displayPhrase = "before toll",
                        )
                    }
                }
                CorridorItemType.CAR_TRAIN -> {
                    if (maneuverMeters in endM..(endM + STRUCTURE_WINDOW_METERS)) {
                        return LandmarkCue(
                            voicePhrase = "just after the car train",
                            displayPhrase = "after car train",
                        )
                    }
                }
                CorridorItemType.FERRY -> {
                    if (maneuverMeters in endM..(endM + STRUCTURE_WINDOW_METERS)) {
                        return LandmarkCue(
                            voicePhrase = "just after the ferry",
                            displayPhrase = "after ferry",
                        )
                    }
                }
                else -> Unit
            }
        }
        return null
    }

    private fun findVisiblePoiCue(
        route: Route,
        maneuverMeters: Double,
        pois: List<Poi>,
    ): LandmarkCue? {
        data class Candidate(
            val cue: LandmarkCue,
            val score: Double,
        )

        var best: Candidate? = null
        for (poi in pois) {
            if (poi.category !in VISIBLE_POI_CATEGORIES) continue
            val cleanName = poi.name.trim()
            if (cleanName.length < 3 || cleanName.lowercase() in GENERIC_POI_NAMES) continue

            val proj = RouteGeometry.projectOntoRoute(route, poi.centroid)
            if (proj.crossTrackMeters > MAX_POI_CROSS_TRACK_METERS ||
                proj.crossTrackMeters < MIN_POI_SIDE_OFFSET_METERS
            ) {
                continue
            }

            val deltaAlong = proj.alongTrackMeters - maneuverMeters
            if (deltaAlong < POI_BEFORE_WINDOW_METERS || deltaAlong > POI_AFTER_WINDOW_METERS) continue

            val sampled = RouteGeometry.sampleAlongRoute(route, proj.alongTrackMeters)
            val side = determineSideOfRoad(
                roadPoint = sampled.location,
                roadBearingDegrees = sampled.bearingDegrees,
                poiPoint = poi.centroid,
            ) ?: continue

            val sideWord = if (side == RoadSide.RIGHT) "right" else "left"
            val sideAbbr = if (side == RoadSide.RIGHT) "R" else "L"
            val shortName = if (cleanName.length > MAX_DISPLAY_NAME_LENGTH) {
                cleanName.take(MAX_DISPLAY_NAME_LENGTH - 1).trimEnd() + "…"
            } else {
                cleanName
            }

            val cue = if (deltaAlong < -20.0) {
                LandmarkCue(
                    voicePhrase = "just past $cleanName on your $sideWord",
                    displayPhrase = "past $shortName ($sideAbbr)",
                )
            } else {
                LandmarkCue(
                    voicePhrase = "at $cleanName on your $sideWord",
                    displayPhrase = "at $shortName ($sideAbbr)",
                )
            }

            val categoryBonus = if (poi.category == PoiCategory.RESTAURANT || poi.category == PoiCategory.FUEL) 0.0 else 8.0
            val score = proj.crossTrackMeters + kotlin.math.abs(deltaAlong) * 0.15 + categoryBonus
            if (best == null || score < best.score) {
                best = Candidate(cue, score)
            }
        }
        return best?.cue
    }

    private enum class RoadSide { LEFT, RIGHT }

    /**
     * Uses the 2D cross product between the route tangent vector (East, North) and the vector
     * from the road to the POI to determine LEFT vs RIGHT relative to driving direction.
     */
    private fun determineSideOfRoad(
        roadPoint: GeoPoint,
        roadBearingDegrees: Double,
        poiPoint: GeoPoint,
    ): RoadSide? {
        val latRad = roadPoint.latitude * PI / 180.0
        val dxEast = (poiPoint.longitude - roadPoint.longitude) * 111_320.0 * cos(latRad)
        val dyNorth = (poiPoint.latitude - roadPoint.latitude) * 111_320.0

        val bearingRad = roadBearingDegrees * PI / 180.0
        val tangentEast = sin(bearingRad)
        val tangentNorth = cos(bearingRad)

        val cross = tangentEast * dyNorth - tangentNorth * dxEast
        return when {
            cross > 0.5 -> RoadSide.LEFT
            cross < -0.5 -> RoadSide.RIGHT
            else -> null
        }
    }
}
