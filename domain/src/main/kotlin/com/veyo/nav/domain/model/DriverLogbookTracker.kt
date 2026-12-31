package com.veyo.nav.domain.model

import kotlin.math.abs

enum class LogbookMomentKind {
    BORDER_CROSSED,
    NEW_REGION,
    MOUNTAIN_PASS,
    FERRY_OR_CAR_TRAIN,
    LONG_TUNNEL,
    NEW_ELEVATION_RECORD,
    TRAFFIC_SAVED,
    ROUNDABOUT_MILESTONE,
    REPEAT_BADGE,
}

data class LogbookMoment(
    val id: String,
    val kind: LogbookMomentKind,
    val title: String,
    val subtitle: String? = null,
)

data class LogbookTickResult(
    val logbook: DriverLogbook,
    val newlyUnlockedBadges: List<BadgeUnlockEvent>,
    val moments: List<LogbookMoment> = emptyList(),
    val dirty: Boolean,
)

/**
 * Pure-Kotlin real-time driving statistics & badge evaluator.
 *
 * Processes ONLY real GNSS fixes (`!isSimulated`) across both active navigation and free-drive:
 * - Rejects GPS jump spikes and single-fix speed glitches
 * - Logs guided vs. free-drive distance, duration, trips, elevation climb, highest point
 * - Geofences countries + CH/AT/DE sub-regions and counts border crossings (with 2-fix hysteresis)
 * - Detects curated European mountain passes >= 1,700 m (repeatable)
 * - Detects 360° roundabout loops ("Merry-Go-Round", repeatable)
 * - Detects > 10 km tunnels ("Alpine Mole", repeatable), car-trains/ferries ("Trainspotter", repeatable),
 *   detour savings ("Traffic Dodger"), rain/snow drives ("All-Weather Captain"), off-route arrivals
 *   ("Road Rebel"), 3-country days ("Border Hopper"), microstates, Arctic Circle, and Midnight Explorer
 */
class DriverLogbookTracker(
    initialLogbook: DriverLogbook = DriverLogbook.empty(),
) {
    var logbook: DriverLogbook = deduplicateMicrostateBadgeEvents(initialLogbook)
        private set

    // Last accepted GNSS fix for segment delta computation
    private var lastFix: FusedPosition? = null
    private var lastAltitudeMeters: Double? = null

    // Active real-drive trip tracking (starts once moving >= 15 km/h; closes after 10 min idle or arrival)
    private var activeTripActive: Boolean = false
    private var activeTripDistanceMeters: Double = 0.0
    private var activeTripReroutes: Int = 0
    private var activeTripBadWeatherMeters: Double = 0.0
    private var activeTripBadWeatherAwarded: Boolean = false
    private var activeTripMidnightMeters: Double = 0.0
    private var activeTripMidnightAwarded: Boolean = false
    private var lastMovingEpochMs: Long = 0L

    // GPS-spike-resistant max speed confirmation (requires 3 consecutive fixes within 15 km/h)
    private val recentSpeedsKmh = ArrayDeque<Int>(3)

    // Country & sub-region hysteresis (prevents jitter along borders & ensures checks run strictly on crossings)
    private var confirmedCountry: String? = null
    private var pendingCountry: String? = null
    private var pendingCountryStreak: Int = 0
    private var confirmedSubRegion: String? = null
    private var pendingSubRegion: String? = null
    private var pendingSubRegionStreak: Int = 0
    private val knownCountries = initialLogbook.aggregatedStats(null)
        .countryDistanceMeters.filterValues { it > 0.0 }.keys.toMutableSet()
    private val knownSubRegions = initialLogbook.aggregatedStats(null)
        .subRegionDistanceMeters.filterValues { it > 0.0 }.keys.toMutableSet()

    // Calendar day country set for Border Hopper (3+ countries in 1 day)
    private var currentDayKey: Long = -1L
    private val todayCountries = linkedSetOf<String>()
    private var borderHopperAwardedDayKey: Long = -1L

    // Roundabout 360° loop accumulator
    private var loopAnchor: GeoPoint? = null
    private var loopStartEpochMs: Long = 0L
    private var loopLastBearing: Double? = null
    private var loopCumulativeYawDeg: Double = 0.0
    private var lastRoundaboutBadgeMs: Long = 0L

    // Active tunnel stretch accumulator
    private var inTunnelStretch: Boolean = false
    private var currentTunnelMeters: Double = 0.0
    private var currentTunnelLabel: String? = null
    private var tunnelLongMomentEmitted: Boolean = false
    private var tunnelMoleAwardedForCurrent: Boolean = false

    // Last elevation record announced so continuous mountain climbs only notify on >= 100 m gains
    private var lastElevationMomentMeters: Int = initialLogbook.aggregatedStats(null).highestElevationMeters
    private var momentCounter: Long = 0L

    // Cooldowns so repeatable badges don't spam on the same landmark
    private val passLastAwardedMs = mutableMapOf<String, Long>()
    private val crossingLastAwardedMs = mutableMapOf<String, Long>()
    private val roundaboutStepAwardedIds = mutableSetOf<String>()

    fun replaceLogbook(updated: DriverLogbook) {
        logbook = deduplicateMicrostateBadgeEvents(updated)
        val agg = logbook.aggregatedStats(null)
        lastElevationMomentMeters = maxOf(lastElevationMomentMeters, agg.highestElevationMeters)
        knownCountries += agg.countryDistanceMeters.filterValues { it > 0.0 }.keys
        knownSubRegions += agg.subRegionDistanceMeters.filterValues { it > 0.0 }.keys
    }

    fun setShareCode(newCode: String, nowEpochMs: Long): DriverLogbook {
        val normalized = DriverShareCodeGenerator.normalizeOrGenerate(newCode)
        if (normalized == logbook.shareCode) return logbook
        // Keep existing local bucket under the new code if local had data
        val oldBucket = logbook.deviceBuckets[logbook.shareCode]
        val nextDevices = logbook.deviceBuckets.toMutableMap()
        if (oldBucket != null) {
            nextDevices.remove(logbook.shareCode)
            val existingAtNew = nextDevices[normalized].orEmpty().toMutableMap()
            for ((vt, bucket) in oldBucket) {
                existingAtNew[vt] = existingAtNew[vt]?.mergeMonotonic(bucket) ?: bucket
            }
            nextDevices[normalized] = existingAtNew
        }
        logbook = logbook.copy(
            shareCode = normalized,
            deviceBuckets = nextDevices,
            updatedAtEpochMs = maxOf(logbook.updatedAtEpochMs, nowEpochMs),
        )
        return logbook
    }

    /**
     * Feed a live GNSS fix (never call for demo/simulated fixes).
     */
    fun onRealPosition(
        position: FusedPosition,
        vehicleType: VehicleType,
        isActivelyNavigating: Boolean,
        isInTunnel: Boolean,
        tunnelLabel: String? = null,
        weather: WeatherSnapshot? = null,
        localHourOfDay: Int = 12,
        activeRoundaboutStepId: String? = null,
    ): LogbookTickResult {
        val now = position.timestampEpochMs
        val unlocked = mutableListOf<BadgeUnlockEvent>()
        val moments = mutableListOf<LogbookMoment>()
        var dirty = false

        // Reject low-accuracy fixes for distance/max-speed integrity
        if (position.source == PositionSource.LOST || position.accuracyMeters > MAX_ACCEPTABLE_ACCURACY_M) {
            return LogbookTickResult(logbook, emptyList(), emptyList(), dirty = false)
        }

        val prev = lastFix
        lastFix = position

        // Idle timeout closes an active free-drive trip after 10 minutes stationary
        if (activeTripActive && lastMovingEpochMs > 0L && (now - lastMovingEpochMs) > TRIP_IDLE_RESET_MS) {
            resetTripState()
        }

        val speedKmh = (position.speedMps * 3.6).toInt().coerceAtLeast(0)
        if (speedKmh >= 5) {
            lastMovingEpochMs = now
        }

        // Start a new trip once clearly driving (>= 15 km/h)
        if (!activeTripActive && position.speedMps >= MIN_TRIP_START_MPS) {
            activeTripActive = true
            activeTripDistanceMeters = 0.0
            activeTripReroutes = 0
            activeTripBadWeatherMeters = 0.0
            activeTripBadWeatherAwarded = false
            activeTripMidnightMeters = 0.0
            activeTripMidnightAwarded = false
            logbook = logbook.updateLocalBucket(vehicleType, now) { b ->
                b.copy(tripsCount = b.tripsCount + 1)
            }
            dirty = true
        }

        // Compute validated segment distance & duration
        var segmentDistM = 0.0
        var segmentSec = 0L
        if (prev != null && now > prev.timestampEpochMs) {
            val dtMs = now - prev.timestampEpochMs
            if (dtMs in 200L..MAX_SEGMENT_GAP_MS) {
                val rawDist = RouteGeometry.distanceMeters(prev.location, position.location)
                val impliedSpeedKmh = (rawDist / (dtMs / 1_000.0)) * 3.6
                if (rawDist >= MIN_SEGMENT_DIST_M &&
                    rawDist <= MAX_SEGMENT_DIST_M &&
                    impliedSpeedKmh <= MAX_PLAUSIBLE_SPEED_KMH
                ) {
                    segmentDistM = rawDist
                    segmentSec = (dtMs / 1_000L).coerceAtLeast(1L)
                }
            }
        }

        val resolved = EuropeanGeoFenceCatalog.resolve(position.location)

        // Update distance, duration, elevation, country & sub-region km
        if (segmentDistM > 0.0 && (activeTripActive || isActivelyNavigating)) {
            activeTripDistanceMeters += segmentDistM
            val altM = position.location.altitudeMeters
            var climbDelta = 0.0
            if (altM != null && altM.isFinite() && altM in -100.0..4_500.0) {
                val prevAlt = lastAltitudeMeters
                if (prevAlt != null) {
                    val diff = altM - prevAlt
                    if (diff in 1.5..60.0) {
                        climbDelta = diff
                    }
                }
                lastAltitudeMeters = altM
            }

            logbook = logbook.updateLocalBucket(vehicleType, now) { b ->
                val nextGuided = if (isActivelyNavigating) b.guidedDistanceMeters + segmentDistM else b.guidedDistanceMeters
                val nextFree = if (!isActivelyNavigating) b.freeDriveDistanceMeters + segmentDistM else b.freeDriveDistanceMeters
                val nextCountries = if (resolved != null) {
                    val cur = b.countryDistanceMeters[resolved.countryCode] ?: 0.0
                    b.countryDistanceMeters + (resolved.countryCode to (cur + segmentDistM))
                } else {
                    b.countryDistanceMeters
                }
                val nextSubRegions = if (resolved?.subRegionKey != null) {
                    val key = resolved.subRegionKey!!
                    val cur = b.subRegionDistanceMeters[key] ?: 0.0
                    b.subRegionDistanceMeters + (key to (cur + segmentDistM))
                } else {
                    b.subRegionDistanceMeters
                }
                val altInt = altM?.toInt() ?: 0
                val isNewHigh = altInt > b.highestElevationMeters && altInt <= 4_200
                b.copy(
                    guidedDistanceMeters = nextGuided,
                    freeDriveDistanceMeters = nextFree,
                    totalDurationSeconds = b.totalDurationSeconds + segmentSec,
                    longestTripMeters = maxOf(b.longestTripMeters, activeTripDistanceMeters),
                    countryDistanceMeters = nextCountries,
                    subRegionDistanceMeters = nextSubRegions,
                    highestElevationMeters = if (isNewHigh) altInt else b.highestElevationMeters,
                    highestElevationLabel = if (isNewHigh) {
                        resolved?.subRegionName ?: resolved?.countryName ?: b.highestElevationLabel
                    } else {
                        b.highestElevationLabel
                    },
                    totalClimbMeters = b.totalClimbMeters + climbDelta,
                    maxLatitudeDegrees = maxOf(b.maxLatitudeDegrees, position.location.latitude),
                )
            }
            dirty = true

            val altInt = altM?.toInt() ?: 0
            if (altInt in 500..4_200 && lastElevationMomentMeters > 0 && (altInt - lastElevationMomentMeters) >= 100) {
                lastElevationMomentMeters = altInt
                moments += createMoment(
                    kind = LogbookMomentKind.NEW_ELEVATION_RECORD,
                    title = "New altitude record: $altInt m",
                    subtitle = resolved?.subRegionName ?: resolved?.countryName,
                    now = now,
                )
            } else if (lastElevationMomentMeters == 0 && altInt in 1..4_200) {
                lastElevationMomentMeters = altInt
            }

            // Weather tracking -> All-Weather Captain (>= 30 km in rain/snow/storm)
            if (weather?.isPrecipitation == true) {
                activeTripBadWeatherMeters += segmentDistM
                if (!activeTripBadWeatherAwarded && activeTripBadWeatherMeters >= ALL_WEATHER_THRESHOLD_M) {
                    activeTripBadWeatherAwarded = true
                    val condLabel = weather.conditionLabel.ifBlank { "Rain" }
                    val place = resolved?.subRegionName ?: resolved?.countryName ?: "European Road"
                    recordBadgeEarn(
                        badgeId = BadgeId.ALL_WEATHER_CAPTAIN,
                        nowEpochMs = now,
                        location = position.location,
                        placeLabel = "$place ($condLabel)",
                        vehicleType = vehicleType,
                        detail = "Drove ${(activeTripBadWeatherMeters / 1_000.0).toInt()} km in $condLabel",
                        firstTimeOut = unlocked,
                        repeatMomentsOut = moments,
                    )
                }
            }

            // Midnight Explorer secret badge (>= 50 km between 23:00 and 04:00)
            if (localHourOfDay >= 23 || localHourOfDay < 4) {
                activeTripMidnightMeters += segmentDistM
                if (!activeTripMidnightAwarded && activeTripMidnightMeters >= MIDNIGHT_THRESHOLD_M) {
                    activeTripMidnightAwarded = true
                    val place = resolved?.subRegionName ?: resolved?.countryName ?: "Night Highway"
                    recordBadgeEarn(
                        badgeId = BadgeId.MIDNIGHT_EXPLORER,
                        nowEpochMs = now,
                        location = position.location,
                        placeLabel = place,
                        vehicleType = vehicleType,
                        detail = "${(activeTripMidnightMeters / 1_000.0).toInt()} km late-night drive",
                        firstTimeOut = unlocked,
                        repeatMomentsOut = moments,
                    )
                }
            }

            // Campervan Nomad (5,000 km total on CAMPER profile)
            if (vehicleType == VehicleType.CAMPER) {
                val camperTotalKm = logbook.aggregatedStats(VehicleType.CAMPER).totalDistanceMeters / 1_000.0
                if (camperTotalKm >= CAMPER_NOMAD_KM) {
                    recordBadgeEarn(
                        badgeId = BadgeId.CAMPERVAN_NOMAD,
                        nowEpochMs = now,
                        location = position.location,
                        placeLabel = resolved?.subRegionName ?: resolved?.countryName ?: "Europe",
                        vehicleType = VehicleType.CAMPER,
                        detail = "${camperTotalKm.toInt()} km Campervan milestone",
                        firstTimeOut = unlocked,
                        repeatMomentsOut = moments,
                    )
                }
            }
        }

        // GPS-spike-filtered max speed stat (never a badge!)
        if (position.source == PositionSource.GNSS && speedKmh in 10..MAX_PLAUSIBLE_SPEED_KMH) {
            if (recentSpeedsKmh.size == 3) recentSpeedsKmh.removeFirst()
            recentSpeedsKmh.addLast(speedKmh)
            if (recentSpeedsKmh.size == 3) {
                val spread = recentSpeedsKmh.max() - recentSpeedsKmh.min()
                if (spread <= 15) {
                    val confirmedSpeed = recentSpeedsKmh.min()
                    val currentMax = logbook.deviceBuckets[logbook.shareCode]?.get(vehicleType)?.maxSpeedKmh ?: 0
                    if (confirmedSpeed > currentMax) {
                        logbook = logbook.updateLocalBucket(vehicleType, now) { b ->
                            b.copy(maxSpeedKmh = confirmedSpeed)
                        }
                        dirty = true
                    }
                }
            }
        }

        // Arctic Circle (>= 66.56° N)
        if (position.source == PositionSource.GNSS && position.location.latitude >= ARCTIC_CIRCLE_LAT) {
            val earned = recordBadgeEarn(
                badgeId = BadgeId.ARCTIC_CIRCLE,
                nowEpochMs = now,
                location = position.location,
                placeLabel = resolved?.countryName ?: "Arctic Circle",
                vehicleType = vehicleType,
                detail = "Crossed ${String.format(java.util.Locale.US, "%.2f° N", position.location.latitude)}",
                firstTimeOut = unlocked,
                repeatMomentsOut = moments,
            )
            if (earned) dirty = true
        }

        // Border Crossing + New Country/Microstate/Canton/State (strictly on confirmed boundary crossings!)
        if (resolved != null) {
            val country = resolved.countryCode
            val subKey = resolved.subRegionKey
            val dayKey = now / MILLIS_PER_DAY
            if (dayKey != currentDayKey) {
                currentDayKey = dayKey
                todayCountries.clear()
            }

            var crossedCountryBorder = false
            var announcedNewCountryThisTick = false

            if (confirmedCountry == null) {
                // Starting position: initialize silently without badge/region popup until a boundary is crossed
                confirmedCountry = country
                todayCountries += country
                knownCountries += country
                if (subKey != null) {
                    confirmedSubRegion = subKey
                    knownSubRegions += subKey
                }
            } else if (country != confirmedCountry) {
                if (pendingCountry == country) {
                    pendingCountryStreak++
                } else {
                    pendingCountry = country
                    pendingCountryStreak = 1
                }
                if (pendingCountryStreak >= 2) {
                    val fromCountry = confirmedCountry!!
                    confirmedCountry = country
                    pendingCountry = null
                    pendingCountryStreak = 0
                    crossedCountryBorder = true
                    val pairKey = if (fromCountry < country) "$fromCountry↔$country" else "$country↔$fromCountry"
                    logbook = logbook.updateLocalBucket(vehicleType, now) { b ->
                        val nextPairs = b.borderPairs + (pairKey to ((b.borderPairs[pairKey] ?: 0) + 1))
                        b.copy(
                            borderCrossingsCount = b.borderCrossingsCount + 1,
                            borderPairs = nextPairs,
                        )
                    }
                    dirty = true
                    todayCountries += country
                    moments += createMoment(
                        kind = LogbookMomentKind.BORDER_CROSSED,
                        title = "Borders crossed +1",
                        subtitle = "$fromCountry → $country",
                        now = now,
                    )

                    if (knownCountries.add(country)) {
                        announcedNewCountryThisTick = true
                        moments += createMoment(
                            kind = LogbookMomentKind.NEW_REGION,
                            title = "New country: ${resolved.countryName}",
                            subtitle = "Europe Heatmap +1",
                            now = now,
                        )
                    }

                    if (resolved.isMicrostate) {
                        maybeAwardMicrostate(resolved, position.location, vehicleType, now, unlocked, moments)
                    }
                    val alreadyBorderHopperToday = borderHopperAwardedDayKey == dayKey ||
                        logbook.badgeEvents.any {
                            it.badgeId == BadgeId.BORDER_HOPPER && (it.timestampEpochMs / MILLIS_PER_DAY) == dayKey
                        }
                    if (todayCountries.size >= 3 && !alreadyBorderHopperToday) {
                        borderHopperAwardedDayKey = dayKey
                        val chain = todayCountries.joinToString(" → ")
                        recordBadgeEarn(
                            badgeId = BadgeId.BORDER_HOPPER,
                            nowEpochMs = now,
                            location = position.location,
                            placeLabel = chain,
                            vehicleType = vehicleType,
                            detail = "Visited ${todayCountries.size} countries in one day ($chain)",
                            firstTimeOut = unlocked,
                            repeatMomentsOut = moments,
                        )
                    }
                }
            } else {
                pendingCountry = null
                pendingCountryStreak = 0
            }

            // Sub-region (canton / Bundesland) boundary crossing check with 2-fix hysteresis
            if (subKey == null) {
                if (crossedCountryBorder) {
                    confirmedSubRegion = null
                    pendingSubRegion = null
                    pendingSubRegionStreak = 0
                }
            } else if (confirmedSubRegion == null) {
                if (crossedCountryBorder) {
                    confirmedSubRegion = subKey
                    pendingSubRegion = null
                    pendingSubRegionStreak = 0
                    val isNewSub = knownSubRegions.add(subKey)
                    if (isNewSub && !announcedNewCountryThisTick && resolved.subRegionName != null) {
                        val regionWord = if (resolved.countryCode == "CH") "canton" else "state"
                        moments += createMoment(
                            kind = LogbookMomentKind.NEW_REGION,
                            title = "New $regionWord: ${resolved.subRegionName}",
                            subtitle = "${resolved.countryCode} Heatmap +1",
                            now = now,
                        )
                    }
                } else {
                    confirmedSubRegion = subKey
                    knownSubRegions += subKey
                }
            } else if (subKey != confirmedSubRegion) {
                if (pendingSubRegion == subKey) {
                    pendingSubRegionStreak++
                } else {
                    pendingSubRegion = subKey
                    pendingSubRegionStreak = 1
                }
                if (pendingSubRegionStreak >= 2) {
                    confirmedSubRegion = subKey
                    pendingSubRegion = null
                    pendingSubRegionStreak = 0
                    val isNewSub = knownSubRegions.add(subKey)
                    if (isNewSub && !announcedNewCountryThisTick && resolved.subRegionName != null) {
                        val regionWord = if (resolved.countryCode == "CH") "canton" else "state"
                        moments += createMoment(
                            kind = LogbookMomentKind.NEW_REGION,
                            title = "New $regionWord: ${resolved.subRegionName}",
                            subtitle = "${resolved.countryCode} Heatmap +1",
                            now = now,
                        )
                    }
                }
            } else {
                pendingSubRegion = null
                pendingSubRegionStreak = 0
            }
        }

        // Curated Mountain Pass >= 1,700 m detection (repeatable with 2h cooldown per pass)
        val nearbyPass = EuropeanMountainPassCatalog.findNearbyPass(position.location)
        if (nearbyPass != null) {
            val lastAward = passLastAwardedMs[nearbyPass.id] ?: 0L
            if (lastAward == 0L || (now - lastAward) >= PASS_COOLDOWN_MS) {
                passLastAwardedMs[nearbyPass.id] = now
                val existing = logbook.passCrossings[nearbyPass.id]
                val nextByVehicle = (existing?.countByVehicle.orEmpty()).toMutableMap()
                nextByVehicle[vehicleType] = (nextByVehicle[vehicleType] ?: 0) + 1
                val updatedPass = if (existing == null) {
                    PassCrossingRecord(
                        passId = nearbyPass.id,
                        passName = nearbyPass.name,
                        altitudeMeters = nearbyPass.altitudeMeters,
                        countryCode = nearbyPass.countryCode,
                        firstCrossedEpochMs = now,
                        lastCrossedEpochMs = now,
                        crossingCount = 1,
                        countByVehicle = nextByVehicle,
                    )
                } else {
                    existing.copy(
                        lastCrossedEpochMs = now,
                        crossingCount = existing.crossingCount + 1,
                        countByVehicle = nextByVehicle,
                    )
                }
                logbook = logbook.copy(
                    passCrossings = logbook.passCrossings + (nearbyPass.id to updatedPass),
                    updatedAtEpochMs = maxOf(logbook.updatedAtEpochMs, now),
                ).updateLocalBucket(vehicleType, now) { b ->
                    if (nearbyPass.altitudeMeters > b.highestElevationMeters) {
                        b.copy(
                            highestElevationMeters = nearbyPass.altitudeMeters,
                            highestElevationLabel = nearbyPass.name,
                        )
                    } else {
                        b
                    }
                }
                dirty = true

                val hadPassBadgeBefore = logbook.badgeEvents.any { it.badgeId == BadgeId.ALPINE_PASS_CONQUEROR }
                recordBadgeEarn(
                    badgeId = BadgeId.ALPINE_PASS_CONQUEROR,
                    nowEpochMs = now,
                    location = nearbyPass.location,
                    placeLabel = "${nearbyPass.name}, ${nearbyPass.countryCode}",
                    vehicleType = vehicleType,
                    detail = "Crossed ${nearbyPass.name} · ${nearbyPass.altitudeMeters} m",
                    firstTimeOut = unlocked,
                    repeatMomentsOut = null, // Emit pass-specific micro-pill below on repeats
                )
                if (hadPassBadgeBefore) {
                    moments += createMoment(
                        kind = LogbookMomentKind.MOUNTAIN_PASS,
                        title = "Mountain pass +1",
                        subtitle = "${nearbyPass.name} · ${nearbyPass.altitudeMeters} m",
                        now = now,
                    )
                }
            }
        }

        // Count normal roundabouts navigated during active guidance
        if (activeRoundaboutStepId != null && roundaboutStepAwardedIds.add(activeRoundaboutStepId)) {
            logbook = logbook.updateLocalBucket(vehicleType, now) { b ->
                b.copy(roundaboutsCount = b.roundaboutsCount + 1)
            }
            dirty = true
            val totalRoundabouts = logbook.aggregatedStats(null).roundaboutsCount
            if (totalRoundabouts == 1 || totalRoundabouts % 10 == 0) {
                moments += createMoment(
                    kind = LogbookMomentKind.ROUNDABOUT_MILESTONE,
                    title = if (totalRoundabouts == 1) "Roundabouts +1" else "Roundabouts: $totalRoundabouts",
                    subtitle = "Driver Logbook",
                    now = now,
                )
            }
        }

        // 360° Roundabout loop detector ("Merry-Go-Round")
        if (evaluateRoundaboutLoop(position, resolved, vehicleType, now, unlocked, moments)) {
            dirty = true
        }

        // Tunnel stretch tracking + Alpine Mole (> 10 km tunnel)
        if (isInTunnel) {
            if (!inTunnelStretch) {
                inTunnelStretch = true
                currentTunnelMeters = 0.0
                currentTunnelLabel = tunnelLabel
                tunnelLongMomentEmitted = false
                tunnelMoleAwardedForCurrent = false
                logbook = logbook.updateLocalBucket(vehicleType, now) { b ->
                    b.copy(tunnelsCount = b.tunnelsCount + 1)
                }
                dirty = true
            }
            if (segmentDistM > 0.0) {
                currentTunnelMeters += segmentDistM
                logbook = logbook.updateLocalBucket(vehicleType, now) { b ->
                    b.copy(
                        tunnelDistanceMeters = b.tunnelDistanceMeters + segmentDistM,
                        longestTunnelMeters = maxOf(b.longestTunnelMeters, currentTunnelMeters),
                    )
                }
                dirty = true
                if (!tunnelLongMomentEmitted && currentTunnelMeters >= LONG_TUNNEL_MOMENT_M) {
                    tunnelLongMomentEmitted = true
                    moments += createMoment(
                        kind = LogbookMomentKind.LONG_TUNNEL,
                        title = "Long tunnel +1",
                        subtitle = currentTunnelLabel ?: tunnelLabel ?: "1+ km underground",
                        now = now,
                    )
                }
                if (!tunnelMoleAwardedForCurrent && currentTunnelMeters >= ALPINE_MOLE_TUNNEL_M) {
                    tunnelMoleAwardedForCurrent = true
                    val label = currentTunnelLabel ?: tunnelLabel ?: "Alpine Tunnel"
                    recordBadgeEarn(
                        badgeId = BadgeId.ALPINE_MOLE,
                        nowEpochMs = now,
                        location = position.location,
                        placeLabel = label,
                        vehicleType = vehicleType,
                        detail = String.format(java.util.Locale.US, "%.1f km underground in %s", currentTunnelMeters / 1_000.0, label),
                        firstTimeOut = unlocked,
                        repeatMomentsOut = moments,
                    )
                }
            }
        } else if (inTunnelStretch) {
            inTunnelStretch = false
            currentTunnelMeters = 0.0
            currentTunnelLabel = null
            tunnelLongMomentEmitted = false
            tunnelMoleAwardedForCurrent = false
        }

        return LogbookTickResult(logbook = logbook, newlyUnlockedBadges = unlocked, moments = moments, dirty = dirty)
    }

    /**
     * Record a real car-train (Autoverlad) or vehicle ferry crossing (repeatable!).
     */
    fun onCarTrainOrFerryCrossing(
        crossingId: String,
        label: String,
        location: GeoPoint,
        vehicleType: VehicleType,
        nowEpochMs: Long,
    ): LogbookTickResult {
        val lastAward = crossingLastAwardedMs[crossingId] ?: 0L
        if (lastAward != 0L && (nowEpochMs - lastAward) < CROSSING_COOLDOWN_MS) {
            return LogbookTickResult(logbook, emptyList(), emptyList(), dirty = false)
        }
        crossingLastAwardedMs[crossingId] = nowEpochMs
        logbook = logbook.updateLocalBucket(vehicleType, nowEpochMs) { b ->
            b.copy(ferriesAndCarTrainsCount = b.ferriesAndCarTrainsCount + 1)
        }
        val unlocked = mutableListOf<BadgeUnlockEvent>()
        val moments = mutableListOf<LogbookMoment>()
        val hadBefore = logbook.badgeEvents.any { it.badgeId == BadgeId.TRAINSPOTTER }
        recordBadgeEarn(
            badgeId = BadgeId.TRAINSPOTTER,
            nowEpochMs = nowEpochMs,
            location = location,
            placeLabel = label,
            vehicleType = vehicleType,
            detail = "Crossed via $label",
            firstTimeOut = unlocked,
            repeatMomentsOut = null,
        )
        if (hadBefore) {
            val totalEarns = logbook.eventsForBadge(BadgeId.TRAINSPOTTER).size
            moments += createMoment(
                kind = LogbookMomentKind.FERRY_OR_CAR_TRAIN,
                title = "Ferry / Car-train +1",
                subtitle = "$label (Trainspotter ×$totalEarns)",
                now = nowEpochMs,
            )
        }
        return LogbookTickResult(logbook, unlocked, moments, dirty = true)
    }

    /**
     * Record a real accepted traffic detour savings (accumulates towards Traffic Dodger).
     */
    fun onDetourAccepted(
        timeSavedSeconds: Long,
        location: GeoPoint,
        vehicleType: VehicleType,
        nowEpochMs: Long,
    ): LogbookTickResult {
        if (timeSavedSeconds <= 0L) return LogbookTickResult(logbook, emptyList(), emptyList(), dirty = false)
        logbook = logbook.updateLocalBucket(vehicleType, nowEpochMs) { b ->
            b.copy(
                trafficTimeSavedSeconds = b.trafficTimeSavedSeconds + timeSavedSeconds,
                detoursAcceptedCount = b.detoursAcceptedCount + 1,
            )
        }
        val savedMin = (timeSavedSeconds / 60L).coerceAtLeast(1L)
        val totalSavedSec = logbook.aggregatedStats(null).trafficTimeSavedSeconds
        val unlocked = mutableListOf<BadgeUnlockEvent>()
        val moments = mutableListOf(
            createMoment(
                kind = LogbookMomentKind.TRAFFIC_SAVED,
                title = "Traffic saved +$savedMin min",
                subtitle = "Total: ${totalSavedSec / 60L} min saved",
                now = nowEpochMs,
            ),
        )
        if (totalSavedSec >= TRAFFIC_DODGER_SECONDS) {
            recordBadgeEarn(
                badgeId = BadgeId.TRAFFIC_DODGER,
                nowEpochMs = nowEpochMs,
                location = location,
                placeLabel = "Traffic Detour",
                vehicleType = vehicleType,
                detail = "Saved ${totalSavedSec / 60L} cumulative minutes",
                firstTimeOut = unlocked,
                repeatMomentsOut = moments,
            )
        }
        return LogbookTickResult(logbook, unlocked, moments, dirty = true)
    }

    /**
     * Count an off-route reroute during a real navigated drive.
     */
    fun onOffRouteReroute() {
        activeTripReroutes++
    }

    /**
     * Record a real destination arrival (logs POI/place visit + evaluates Road Rebel).
     */
    fun onRealDestinationArrived(
        destinationName: String?,
        location: GeoPoint,
        vehicleType: VehicleType,
        nowEpochMs: Long,
    ): LogbookTickResult {
        val unlocked = mutableListOf<BadgeUnlockEvent>()
        val moments = mutableListOf<LogbookMoment>()
        var dirty = false
        val cleanName = destinationName?.trim()?.takeIf { it.isNotBlank() && it != "your destination" }
        if (cleanName != null) {
            logbook = logbook.updateLocalBucket(vehicleType, nowEpochMs) { b ->
                val nextVisits = b.poiVisits + (cleanName to ((b.poiVisits[cleanName] ?: 0) + 1))
                b.copy(poiVisits = nextVisits)
            }
            dirty = true
        }
        if (activeTripReroutes >= ROAD_REBEL_REROUTES) {
            val count = activeTripReroutes
            if (recordBadgeEarn(
                    badgeId = BadgeId.ROAD_REBEL,
                    nowEpochMs = nowEpochMs,
                    location = location,
                    placeLabel = cleanName ?: "Destination",
                    vehicleType = vehicleType,
                    detail = "Arrived after $count off-route reroutes",
                    firstTimeOut = unlocked,
                    repeatMomentsOut = moments,
                )
            ) {
                dirty = true
            }
        }
        resetTripState()
        return LogbookTickResult(logbook, unlocked, moments, dirty = dirty)
    }

    private fun evaluateRoundaboutLoop(
        position: FusedPosition,
        resolved: ResolvedJurisdiction?,
        vehicleType: VehicleType,
        now: Long,
        firstTimeOut: MutableList<BadgeUnlockEvent>,
        momentsOut: MutableList<LogbookMoment>,
    ): Boolean {
        val speedKmh = position.speedMps * 3.6
        if (speedKmh < 7.0 || speedKmh > 58.0) {
            resetLoopAccumulator()
            return false
        }
        val anchor = loopAnchor
        if (anchor == null ||
            (now - loopStartEpochMs) > ROUNDABOUT_LOOP_WINDOW_MS ||
            RouteGeometry.distanceMeters(anchor, position.location) > ROUNDABOUT_LOOP_RADIUS_M
        ) {
            loopAnchor = position.location
            loopStartEpochMs = now
            loopLastBearing = position.bearingDegrees
            loopCumulativeYawDeg = 0.0
            return false
        }
        val prevB = loopLastBearing
        loopLastBearing = position.bearingDegrees
        if (prevB != null) {
            val delta = signedAngleDeltaDegrees(prevB, position.bearingDegrees)
            if (abs(delta) in 2.0..120.0) {
                // If turning direction flips strongly, start fresh
                if (loopCumulativeYawDeg != 0.0 && (delta * loopCumulativeYawDeg) < 0.0 && abs(delta) > 25.0) {
                    loopCumulativeYawDeg = delta
                    loopStartEpochMs = now
                } else {
                    loopCumulativeYawDeg += delta
                }
            }
        }
        if (abs(loopCumulativeYawDeg) >= ROUNDABOUT_FULL_CIRCLE_DEG &&
            (lastRoundaboutBadgeMs == 0L || (now - lastRoundaboutBadgeMs) >= ROUNDABOUT_COOLDOWN_MS)
        ) {
            lastRoundaboutBadgeMs = now
            resetLoopAccumulator()
            val place = resolved?.subRegionName ?: resolved?.countryName ?: "Roundabout"
            return recordBadgeEarn(
                badgeId = BadgeId.MERRY_GO_ROUND,
                nowEpochMs = now,
                location = position.location,
                placeLabel = place,
                vehicleType = vehicleType,
                detail = "Completed a full 360° loop inside a roundabout",
                firstTimeOut = firstTimeOut,
                repeatMomentsOut = momentsOut,
            )
        }
        return false
    }

    private fun maybeAwardMicrostate(
        resolved: ResolvedJurisdiction,
        location: GeoPoint,
        vehicleType: VehicleType,
        now: Long,
        firstTimeOut: MutableList<BadgeUnlockEvent>,
        momentsOut: MutableList<LogbookMoment>,
    ): Boolean {
        // Each microstate (LI, AD, SM, MC, LU) is ticked strictly ONCE ever across app restarts;
        // subsequent visits to the same microstate are silently counted in country stats/borders.
        val codeToken = "(${resolved.countryCode.uppercase()})"
        val alreadyCollected = logbook.badgeEvents.any { ev ->
            ev.badgeId == BadgeId.MICROSTATE_COLLECTOR && (
                ev.placeLabel.contains(codeToken, ignoreCase = true) ||
                    ev.placeLabel.equals(resolved.countryName, ignoreCase = true)
                )
        }
        if (alreadyCollected) return false
        return recordBadgeEarn(
            badgeId = BadgeId.MICROSTATE_COLLECTOR,
            nowEpochMs = now,
            location = location,
            placeLabel = "${resolved.countryName} (${resolved.countryCode})",
            vehicleType = vehicleType,
            detail = "Entered microstate ${resolved.countryName}",
            firstTimeOut = firstTimeOut,
            repeatMomentsOut = momentsOut,
        )
    }

    /**
     * Records a badge earn into [logbook].
     * - **1st time unlocked:** emits into [firstTimeOut] (triggers full celebration animation).
     * - **Subsequent repeats (`×2`, `×3`, …):** silently increments the count and optionally
     *   emits a compact non-blocking [LogbookMoment] pill into [repeatMomentsOut].
     */
    private fun recordBadgeEarn(
        badgeId: BadgeId,
        nowEpochMs: Long,
        location: GeoPoint?,
        placeLabel: String,
        vehicleType: VehicleType,
        detail: String,
        firstTimeOut: MutableList<BadgeUnlockEvent>,
        repeatMomentsOut: MutableList<LogbookMoment>?,
    ): Boolean {
        val def = BadgeCatalog.definition(badgeId)
        val existingCount = logbook.badgeEvents.count { it.badgeId == badgeId }
        if (!def.repeatable && existingCount > 0) {
            return false
        }
        val event = BadgeUnlockEvent(
            id = "${badgeId.name.lowercase()}-${logbook.shareCode}-$nowEpochMs-${logbook.badgeEvents.size}",
            badgeId = badgeId,
            timestampEpochMs = nowEpochMs,
            latitude = location?.latitude,
            longitude = location?.longitude,
            placeLabel = placeLabel,
            vehicleType = vehicleType,
            detail = detail,
        )
        logbook = logbook.copy(
            badgeEvents = listOf(event) + logbook.badgeEvents,
            updatedAtEpochMs = maxOf(logbook.updatedAtEpochMs, nowEpochMs),
        )
        if (existingCount == 0) {
            firstTimeOut += event
        } else if (repeatMomentsOut != null) {
            repeatMomentsOut += createMoment(
                kind = LogbookMomentKind.REPEAT_BADGE,
                title = "${def.title} ×${existingCount + 1}",
                subtitle = placeLabel,
                now = nowEpochMs,
            )
        }
        return true
    }

    private fun createMoment(
        kind: LogbookMomentKind,
        title: String,
        subtitle: String?,
        now: Long,
    ): LogbookMoment {
        momentCounter++
        return LogbookMoment(
            id = "${kind.name.lowercase()}-$now-$momentCounter",
            kind = kind,
            title = title,
            subtitle = subtitle,
        )
    }

    private fun resetTripState() {
        activeTripActive = false
        activeTripDistanceMeters = 0.0
        activeTripReroutes = 0
        activeTripBadWeatherMeters = 0.0
        activeTripBadWeatherAwarded = false
        activeTripMidnightMeters = 0.0
        activeTripMidnightAwarded = false
    }

    private fun resetLoopAccumulator() {
        loopAnchor = null
        loopStartEpochMs = 0L
        loopLastBearing = null
        loopCumulativeYawDeg = 0.0
    }

    companion object {
        private const val MAX_ACCEPTABLE_ACCURACY_M = 35.0
        private const val MIN_TRIP_START_MPS = 4.17 // ~15 km/h
        private const val TRIP_IDLE_RESET_MS = 10L * 60L * 1_000L
        private const val MIN_SEGMENT_DIST_M = 2.0
        private const val MAX_SEGMENT_DIST_M = 2_500.0
        private const val MAX_SEGMENT_GAP_MS = 30_000L
        private const val MAX_PLAUSIBLE_SPEED_KMH = 260
        private const val MILLIS_PER_DAY = 86_400_000L

        const val ALPINE_MOLE_TUNNEL_M = 10_000.0
        const val LONG_TUNNEL_MOMENT_M = 1_000.0
        const val ALL_WEATHER_THRESHOLD_M = 30_000.0
        const val MIDNIGHT_THRESHOLD_M = 50_000.0
        const val CAMPER_NOMAD_KM = 5_000.0
        const val TRAFFIC_DODGER_SECONDS = 36_000L // 600 min = 10 hours
        const val ARCTIC_CIRCLE_LAT = 66.56
        const val ROAD_REBEL_REROUTES = 3

        private const val ROUNDABOUT_LOOP_WINDOW_MS = 45_000L
        private const val ROUNDABOUT_LOOP_RADIUS_M = 75.0
        private const val ROUNDABOUT_FULL_CIRCLE_DEG = 330.0
        private const val ROUNDABOUT_COOLDOWN_MS = 10L * 60L * 1_000L
        private const val PASS_COOLDOWN_MS = 2L * 60L * 60L * 1_000L
        private const val CROSSING_COOLDOWN_MS = 30L * 60L * 1_000L

        /**
         * Collapses accidental duplicate `MICROSTATE_COLLECTOR` entries for the same microstate
         * (e.g. multiple Liechtenstein earns from earlier builds), keeping the earliest earn per state.
         */
        internal fun deduplicateMicrostateBadgeEvents(logbook: DriverLogbook): DriverLogbook {
            val microEvents = logbook.badgeEvents.filter { it.badgeId == BadgeId.MICROSTATE_COLLECTOR }
            if (microEvents.size <= 1) return logbook
            val earliestByState = LinkedHashMap<String, BadgeUnlockEvent>()
            for (ev in microEvents.sortedBy { it.timestampEpochMs }) {
                val key = ev.placeLabel.trim().lowercase()
                earliestByState.putIfAbsent(key, ev)
            }
            if (earliestByState.size == microEvents.size) return logbook
            val keepIds = earliestByState.values.map { it.id }.toSet()
            val cleaned = logbook.badgeEvents.filter {
                it.badgeId != BadgeId.MICROSTATE_COLLECTOR || it.id in keepIds
            }
            return logbook.copy(badgeEvents = cleaned)
        }

        fun signedAngleDeltaDegrees(fromDeg: Double, toDeg: Double): Double {
            var diff = (toDeg - fromDeg) % 360.0
            if (diff > 180.0) diff -= 360.0
            if (diff < -180.0) diff += 360.0
            return diff
        }
    }
}
