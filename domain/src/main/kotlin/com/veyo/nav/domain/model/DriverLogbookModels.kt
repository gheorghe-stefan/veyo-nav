package com.veyo.nav.domain.model

import kotlin.random.Random

/**
 * Generates easy-to-remember 5-letter share codes of the form `VEYO-ABCDE`
 * using an alternating consonant-vowel pattern (C-V-C-V-C) so every code has
 * at least 2 vowels between consonants and reads like a pronounceable word
 * (e.g., `VEYO-KAFUN`, `VEYO-BALOR`, `VEYO-MUVET`).
 */
object DriverShareCodeGenerator {
    private val CONSONANTS = charArrayOf(
        'B', 'C', 'D', 'F', 'G', 'H', 'J', 'K', 'L', 'M', 'N', 'P', 'R', 'S', 'T', 'V', 'W', 'Z',
    )
    private val VOWELS = charArrayOf('A', 'E', 'I', 'O', 'U')
    private val CODE_REGEX = Regex("^VEYO-[A-Z0-9]{5}$")

    fun generate(random: Random = Random.Default): String {
        val c1 = CONSONANTS[random.nextInt(CONSONANTS.size)]
        val v1 = VOWELS[random.nextInt(VOWELS.size)]
        val c2 = CONSONANTS[random.nextInt(CONSONANTS.size)]
        val v2 = VOWELS[random.nextInt(VOWELS.size)]
        val c3 = CONSONANTS[random.nextInt(CONSONANTS.size)]
        return "VEYO-$c1$v1$c2$v2$c3"
    }

    fun isValid(code: String?): Boolean {
        val trimmed = code?.trim()?.uppercase() ?: return false
        return CODE_REGEX.matches(trimmed)
    }

    fun normalizeOrGenerate(code: String?, random: Random = Random.Default): String {
        val trimmed = code?.trim()?.uppercase()
        return if (trimmed != null && CODE_REGEX.matches(trimmed)) trimmed else generate(random)
    }

    fun vowelCount(code: String): Int {
        val suffix = code.substringAfter("VEYO-", "")
        return suffix.count { it in VOWELS }
    }
}

enum class BadgeCategory {
    EXPLORER,
    QUIRKY,
    SECRET,
}

enum class BadgeTier(val label: String) {
    BRONZE("Bronze"),
    SILVER("Silver"),
    GOLD("Gold"),
    QUIRKY("Quirky"),
    SECRET("Secret"),
}

enum class BadgeId {
    ALPINE_PASS_CONQUEROR,
    MERRY_GO_ROUND,
    BORDER_HOPPER,
    ALPINE_MOLE,
    MICROSTATE_COLLECTOR,
    TRAINSPOTTER,
    CAMPERVAN_NOMAD,
    ALL_WEATHER_CAPTAIN,
    ROAD_REBEL,
    TRAFFIC_DODGER,
    ARCTIC_CIRCLE,
    MIDNIGHT_EXPLORER,
}

data class BadgeDefinition(
    val id: BadgeId,
    val title: String,
    val description: String,
    val ruleText: String,
    val category: BadgeCategory,
    val tier: BadgeTier,
    val repeatable: Boolean,
    val isSecret: Boolean = false,
)

object BadgeCatalog {
    val all: List<BadgeDefinition> = listOf(
        BadgeDefinition(
            id = BadgeId.ALPINE_PASS_CONQUEROR,
            title = "Alpine Pass Conqueror",
            description = "Cross a paved European mountain pass above 1,700 m.",
            ruleText = "Rule: Cross curated pass ≥ 1,700 m (repeatable)",
            category = BadgeCategory.EXPLORER,
            tier = BadgeTier.GOLD,
            repeatable = true,
        ),
        BadgeDefinition(
            id = BadgeId.MERRY_GO_ROUND,
            title = "Merry-Go-Round",
            description = "Drive a complete 360° circle inside a roundabout.",
            ruleText = "Rule: Yaw ≥ 330° within 75 m radius (repeatable)",
            category = BadgeCategory.QUIRKY,
            tier = BadgeTier.QUIRKY,
            repeatable = true,
        ),
        BadgeDefinition(
            id = BadgeId.BORDER_HOPPER,
            title = "Border Hopper",
            description = "Drive through 3 different countries in a single calendar day.",
            ruleText = "Rule: ≥ 3 countries in one day (repeatable)",
            category = BadgeCategory.EXPLORER,
            tier = BadgeTier.SILVER,
            repeatable = true,
        ),
        BadgeDefinition(
            id = BadgeId.ALPINE_MOLE,
            title = "Alpine Mole",
            description = "Drive through a single tunnel longer than 10 km.",
            ruleText = "Rule: Continuous tunnel > 10 km (repeatable)",
            category = BadgeCategory.QUIRKY,
            tier = BadgeTier.QUIRKY,
            repeatable = true,
        ),
        BadgeDefinition(
            id = BadgeId.MICROSTATE_COLLECTOR,
            title = "Microstate Collector",
            description = "Cross into a European microstate (LI, AD, SM, MC, or LU).",
            ruleText = "Rule: Enter LI, AD, SM, MC, or LU (repeatable per state)",
            category = BadgeCategory.EXPLORER,
            tier = BadgeTier.SILVER,
            repeatable = true,
        ),
        BadgeDefinition(
            id = BadgeId.TRAINSPOTTER,
            title = "Trainspotter",
            description = "Ride an Alpine car-train (Autoverlad) or vehicle ferry.",
            ruleText = "Rule: Cross via car-train or ferry (repeatable)",
            category = BadgeCategory.QUIRKY,
            tier = BadgeTier.QUIRKY,
            repeatable = true,
        ),
        BadgeDefinition(
            id = BadgeId.CAMPERVAN_NOMAD,
            title = "Campervan Nomad",
            description = "Accumulate 5,000 real-world km on a Campervan profile.",
            ruleText = "Rule: 5,000 km on Campervan profile",
            category = BadgeCategory.EXPLORER,
            tier = BadgeTier.GOLD,
            repeatable = false,
        ),
        BadgeDefinition(
            id = BadgeId.ALL_WEATHER_CAPTAIN,
            title = "All-Weather Captain",
            description = "Complete a 30+ km drive in rain or snow conditions.",
            ruleText = "Rule: ≥ 30 km in live rain/snow (repeatable)",
            category = BadgeCategory.QUIRKY,
            tier = BadgeTier.QUIRKY,
            repeatable = true,
        ),
        BadgeDefinition(
            id = BadgeId.ROAD_REBEL,
            title = "Road Rebel",
            description = "Trigger 3+ off-route reroutes in one trip and still arrive.",
            ruleText = "Rule: ≥ 3 reroutes + destination arrival (repeatable)",
            category = BadgeCategory.QUIRKY,
            tier = BadgeTier.GOLD,
            repeatable = true,
        ),
        BadgeDefinition(
            id = BadgeId.TRAFFIC_DODGER,
            title = "Traffic Dodger",
            description = "Save 10 cumulative hours by accepting Veyo traffic detours.",
            ruleText = "Rule: 600 min total detour time saved",
            category = BadgeCategory.EXPLORER,
            tier = BadgeTier.SILVER,
            repeatable = false,
        ),
        BadgeDefinition(
            id = BadgeId.ARCTIC_CIRCLE,
            title = "Arctic Circle",
            description = "Drive north of the Arctic Circle (66.56° N latitude).",
            ruleText = "Rule: Real GNSS fix ≥ 66.56° N",
            category = BadgeCategory.EXPLORER,
            tier = BadgeTier.GOLD,
            repeatable = false,
        ),
        BadgeDefinition(
            id = BadgeId.MIDNIGHT_EXPLORER,
            title = "Midnight Explorer",
            description = "Drive 50+ km in a single trip between 23:00 and 04:00.",
            ruleText = "Rule: ≥ 50 km between 23:00 and 04:00 (repeatable)",
            category = BadgeCategory.SECRET,
            tier = BadgeTier.SECRET,
            repeatable = true,
            isSecret = true,
        ),
    )

    val byId: Map<BadgeId, BadgeDefinition> = all.associateBy { it.id }

    fun definition(id: BadgeId): BadgeDefinition = byId.getValue(id)
}

data class BadgeUnlockEvent(
    val id: String,
    val badgeId: BadgeId,
    val timestampEpochMs: Long,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val placeLabel: String,
    val vehicleType: VehicleType,
    val detail: String,
)

data class PassCrossingRecord(
    val passId: String,
    val passName: String,
    val altitudeMeters: Int,
    val countryCode: String,
    val firstCrossedEpochMs: Long,
    val lastCrossedEpochMs: Long,
    val crossingCount: Int = 1,
    val countByVehicle: Map<VehicleType, Int> = emptyMap(),
)

data class ProfileStatsBucket(
    val guidedDistanceMeters: Double = 0.0,
    val freeDriveDistanceMeters: Double = 0.0,
    val totalDurationSeconds: Long = 0L,
    val tripsCount: Int = 0,
    val longestTripMeters: Double = 0.0,
    val borderCrossingsCount: Int = 0,
    val borderPairs: Map<String, Int> = emptyMap(),
    val countryDistanceMeters: Map<String, Double> = emptyMap(),
    val subRegionDistanceMeters: Map<String, Double> = emptyMap(),
    val highestElevationMeters: Int = 0,
    val highestElevationLabel: String? = null,
    val totalClimbMeters: Double = 0.0,
    val maxLatitudeDegrees: Double = 0.0,
    val tunnelsCount: Int = 0,
    val tunnelDistanceMeters: Double = 0.0,
    val longestTunnelMeters: Double = 0.0,
    val roundaboutsCount: Int = 0,
    val trafficTimeSavedSeconds: Long = 0L,
    val detoursAcceptedCount: Int = 0,
    val ferriesAndCarTrainsCount: Int = 0,
    val maxSpeedKmh: Int = 0,
    val poiVisits: Map<String, Int> = emptyMap(),
) {
    val totalDistanceMeters: Double
        get() = guidedDistanceMeters + freeDriveDistanceMeters

    val averageSpeedKmh: Double
        get() = if (totalDurationSeconds > 0L) {
            (totalDistanceMeters / 1_000.0) / (totalDurationSeconds / 3_600.0)
        } else {
            0.0
        }

    fun plus(other: ProfileStatsBucket): ProfileStatsBucket {
        val mergedHighestAlt = maxOf(highestElevationMeters, other.highestElevationMeters)
        val mergedHighestLabel = when {
            other.highestElevationMeters > highestElevationMeters -> other.highestElevationLabel
            highestElevationMeters > other.highestElevationMeters -> highestElevationLabel
            else -> highestElevationLabel ?: other.highestElevationLabel
        }
        return ProfileStatsBucket(
            guidedDistanceMeters = guidedDistanceMeters + other.guidedDistanceMeters,
            freeDriveDistanceMeters = freeDriveDistanceMeters + other.freeDriveDistanceMeters,
            totalDurationSeconds = totalDurationSeconds + other.totalDurationSeconds,
            tripsCount = tripsCount + other.tripsCount,
            longestTripMeters = maxOf(longestTripMeters, other.longestTripMeters),
            borderCrossingsCount = borderCrossingsCount + other.borderCrossingsCount,
            borderPairs = mergeIntMapsSum(borderPairs, other.borderPairs),
            countryDistanceMeters = mergeDoubleMapsSum(countryDistanceMeters, other.countryDistanceMeters),
            subRegionDistanceMeters = mergeDoubleMapsSum(subRegionDistanceMeters, other.subRegionDistanceMeters),
            highestElevationMeters = mergedHighestAlt,
            highestElevationLabel = mergedHighestLabel,
            totalClimbMeters = totalClimbMeters + other.totalClimbMeters,
            maxLatitudeDegrees = maxOf(maxLatitudeDegrees, other.maxLatitudeDegrees),
            tunnelsCount = tunnelsCount + other.tunnelsCount,
            tunnelDistanceMeters = tunnelDistanceMeters + other.tunnelDistanceMeters,
            longestTunnelMeters = maxOf(longestTunnelMeters, other.longestTunnelMeters),
            roundaboutsCount = roundaboutsCount + other.roundaboutsCount,
            trafficTimeSavedSeconds = trafficTimeSavedSeconds + other.trafficTimeSavedSeconds,
            detoursAcceptedCount = detoursAcceptedCount + other.detoursAcceptedCount,
            ferriesAndCarTrainsCount = ferriesAndCarTrainsCount + other.ferriesAndCarTrainsCount,
            maxSpeedKmh = maxOf(maxSpeedKmh, other.maxSpeedKmh),
            poiVisits = mergeIntMapsSum(poiVisits, other.poiVisits),
        )
    }

    /**
     * Idempotent monotonic merge for two snapshots originating from the SAME device shareCode.
     */
    fun mergeMonotonic(other: ProfileStatsBucket): ProfileStatsBucket {
        val mergedHighestAlt = maxOf(highestElevationMeters, other.highestElevationMeters)
        val mergedHighestLabel = when {
            other.highestElevationMeters > highestElevationMeters -> other.highestElevationLabel
            highestElevationMeters > other.highestElevationMeters -> highestElevationLabel
            else -> highestElevationLabel ?: other.highestElevationLabel
        }
        return ProfileStatsBucket(
            guidedDistanceMeters = maxOf(guidedDistanceMeters, other.guidedDistanceMeters),
            freeDriveDistanceMeters = maxOf(freeDriveDistanceMeters, other.freeDriveDistanceMeters),
            totalDurationSeconds = maxOf(totalDurationSeconds, other.totalDurationSeconds),
            tripsCount = maxOf(tripsCount, other.tripsCount),
            longestTripMeters = maxOf(longestTripMeters, other.longestTripMeters),
            borderCrossingsCount = maxOf(borderCrossingsCount, other.borderCrossingsCount),
            borderPairs = mergeIntMapsMax(borderPairs, other.borderPairs),
            countryDistanceMeters = mergeDoubleMapsMax(countryDistanceMeters, other.countryDistanceMeters),
            subRegionDistanceMeters = mergeDoubleMapsMax(subRegionDistanceMeters, other.subRegionDistanceMeters),
            highestElevationMeters = mergedHighestAlt,
            highestElevationLabel = mergedHighestLabel,
            totalClimbMeters = maxOf(totalClimbMeters, other.totalClimbMeters),
            maxLatitudeDegrees = maxOf(maxLatitudeDegrees, other.maxLatitudeDegrees),
            tunnelsCount = maxOf(tunnelsCount, other.tunnelsCount),
            tunnelDistanceMeters = maxOf(tunnelDistanceMeters, other.tunnelDistanceMeters),
            longestTunnelMeters = maxOf(longestTunnelMeters, other.longestTunnelMeters),
            roundaboutsCount = maxOf(roundaboutsCount, other.roundaboutsCount),
            trafficTimeSavedSeconds = maxOf(trafficTimeSavedSeconds, other.trafficTimeSavedSeconds),
            detoursAcceptedCount = maxOf(detoursAcceptedCount, other.detoursAcceptedCount),
            ferriesAndCarTrainsCount = maxOf(ferriesAndCarTrainsCount, other.ferriesAndCarTrainsCount),
            maxSpeedKmh = maxOf(maxSpeedKmh, other.maxSpeedKmh),
            poiVisits = mergeIntMapsMax(poiVisits, other.poiVisits),
        )
    }
}

/**
 * Local-first Driver Logbook storing stats per device shareCode so merging backups across
 * multiple phones (e.g. Pixel 11 + Pixel 8 via clipboard JSON) is 100% idempotent and
 * never double-counts or overwrites another phone's driving history.
 */
data class DriverLogbook(
    val shareCode: String = DriverShareCodeGenerator.generate(),
    val deviceBuckets: Map<String, Map<VehicleType, ProfileStatsBucket>> = emptyMap(),
    val passCrossings: Map<String, PassCrossingRecord> = emptyMap(),
    val badgeEvents: List<BadgeUnlockEvent> = emptyList(),
    val updatedAtEpochMs: Long = 0L,
) {
    /**
     * Aggregated stats across all merged devices for a single vehicle profile, or all vehicles when null.
     */
    fun aggregatedStats(vehicleFilter: VehicleType? = null): ProfileStatsBucket {
        var acc = ProfileStatsBucket()
        for ((_, perVehicle) in deviceBuckets) {
            if (vehicleFilter == null) {
                for (bucket in perVehicle.values) {
                    acc = acc.plus(bucket)
                }
            } else {
                perVehicle[vehicleFilter]?.let { acc = acc.plus(it) }
            }
        }
        return acc
    }

    fun linkedDeviceCodes(): List<String> =
        (deviceBuckets.keys + shareCode).distinct().sorted()

    fun eventsForBadge(badgeId: BadgeId, vehicleFilter: VehicleType? = null): List<BadgeUnlockEvent> =
        badgeEvents
            .filter { it.badgeId == badgeId && (vehicleFilter == null || it.vehicleType == vehicleFilter) }
            .sortedByDescending { it.timestampEpochMs }

    fun unlockedBadgeCount(vehicleFilter: VehicleType? = null): Int =
        BadgeCatalog.all.count { def -> eventsForBadge(def.id, vehicleFilter).isNotEmpty() }

    fun totalBadgeEarns(vehicleFilter: VehicleType? = null): Int =
        if (vehicleFilter == null) badgeEvents.size else badgeEvents.count { it.vehicleType == vehicleFilter }

    fun passesForVehicle(vehicleFilter: VehicleType? = null): List<PassCrossingRecord> =
        passCrossings.values
            .filter { rec ->
                vehicleFilter == null || (rec.countByVehicle[vehicleFilter] ?: 0) > 0
            }
            .sortedWith(compareByDescending<PassCrossingRecord> { it.altitudeMeters }.thenBy { it.passName })

    fun updateLocalBucket(
        vehicleType: VehicleType,
        nowEpochMs: Long,
        transform: (ProfileStatsBucket) -> ProfileStatsBucket,
    ): DriverLogbook {
        val localDevices = deviceBuckets[shareCode].orEmpty()
        val current = localDevices[vehicleType] ?: ProfileStatsBucket()
        val updated = transform(current)
        val nextLocal = localDevices + (vehicleType to updated)
        return copy(
            deviceBuckets = deviceBuckets + (shareCode to nextLocal),
            updatedAtEpochMs = maxOf(updatedAtEpochMs, nowEpochMs),
        )
    }

    /**
     * Idempotent merge with another device's exported logbook.
     * Preserves THIS device's [shareCode], merges remote device buckets cleanly without double-counting,
     * and deduplicates badge events by event ID.
     */
    fun mergeWith(other: DriverLogbook): DriverLogbook {
        val mergedDevices = deviceBuckets.toMutableMap()
        for ((devCode, remoteVehicles) in other.deviceBuckets) {
            val existingVehicles = mergedDevices[devCode].orEmpty().toMutableMap()
            for ((vt, remoteBucket) in remoteVehicles) {
                val existingBucket = existingVehicles[vt]
                existingVehicles[vt] = if (existingBucket == null) {
                    remoteBucket
                } else {
                    existingBucket.mergeMonotonic(remoteBucket)
                }
            }
            mergedDevices[devCode] = existingVehicles
        }

        val mergedPasses = passCrossings.toMutableMap()
        for ((passId, remoteRec) in other.passCrossings) {
            val cur = mergedPasses[passId]
            mergedPasses[passId] = if (cur == null) {
                remoteRec
            } else {
                val mergedByVehicle = mergeIntMapsMax(cur.countByVehicle, remoteRec.countByVehicle)
                cur.copy(
                    firstCrossedEpochMs = minOf(cur.firstCrossedEpochMs, remoteRec.firstCrossedEpochMs),
                    lastCrossedEpochMs = maxOf(cur.lastCrossedEpochMs, remoteRec.lastCrossedEpochMs),
                    crossingCount = maxOf(cur.crossingCount, remoteRec.crossingCount, mergedByVehicle.values.sum()),
                    countByVehicle = mergedByVehicle,
                )
            }
        }

        val eventById = LinkedHashMap<String, BadgeUnlockEvent>()
        for (e in badgeEvents) eventById[e.id] = e
        for (e in other.badgeEvents) {
            eventById.putIfAbsent(e.id, e)
        }
        val mergedEvents = eventById.values.sortedByDescending { it.timestampEpochMs }

        return copy(
            deviceBuckets = mergedDevices,
            passCrossings = mergedPasses,
            badgeEvents = mergedEvents,
            updatedAtEpochMs = maxOf(updatedAtEpochMs, other.updatedAtEpochMs),
        )
    }

    companion object {
        fun empty(shareCode: String = DriverShareCodeGenerator.generate()): DriverLogbook =
            DriverLogbook(shareCode = DriverShareCodeGenerator.normalizeOrGenerate(shareCode))
    }
}

private fun <K> mergeIntMapsSum(a: Map<K, Int>, b: Map<K, Int>): Map<K, Int> {
    if (a.isEmpty()) return b
    if (b.isEmpty()) return a
    val out = a.toMutableMap()
    for ((k, v) in b) out[k] = (out[k] ?: 0) + v
    return out
}

private fun <K> mergeIntMapsMax(a: Map<K, Int>, b: Map<K, Int>): Map<K, Int> {
    if (a.isEmpty()) return b
    if (b.isEmpty()) return a
    val out = a.toMutableMap()
    for ((k, v) in b) out[k] = maxOf(out[k] ?: 0, v)
    return out
}

private fun mergeDoubleMapsSum(a: Map<String, Double>, b: Map<String, Double>): Map<String, Double> {
    if (a.isEmpty()) return b
    if (b.isEmpty()) return a
    val out = a.toMutableMap()
    for ((k, v) in b) out[k] = (out[k] ?: 0.0) + v
    return out
}

private fun mergeDoubleMapsMax(a: Map<String, Double>, b: Map<String, Double>): Map<String, Double> {
    if (a.isEmpty()) return b
    if (b.isEmpty()) return a
    val out = a.toMutableMap()
    for ((k, v) in b) out[k] = maxOf(out[k] ?: 0.0, v)
    return out
}
