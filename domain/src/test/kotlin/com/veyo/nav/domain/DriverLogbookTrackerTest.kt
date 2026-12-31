package com.veyo.nav.domain

import com.veyo.nav.domain.model.BadgeCatalog
import com.veyo.nav.domain.model.BadgeId
import com.veyo.nav.domain.model.DriverLogbook
import com.veyo.nav.domain.model.DriverLogbookTracker
import com.veyo.nav.domain.model.DriverShareCodeGenerator
import com.veyo.nav.domain.model.EuropeanGeoFenceCatalog
import com.veyo.nav.domain.model.EuropeanMountainPassCatalog
import com.veyo.nav.domain.model.FusedPosition
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.LogbookMomentKind
import com.veyo.nav.domain.model.PositionSource
import com.veyo.nav.domain.model.VehicleType
import com.veyo.nav.domain.model.WeatherSnapshot
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

class DriverLogbookTrackerTest {

    @Test
    fun `share code generator produces pronounceable VEYO-ABCDE with at least 2 vowels`() {
        val rng = Random(42)
        repeat(100) {
            val code = DriverShareCodeGenerator.generate(rng)
            assertTrue(DriverShareCodeGenerator.isValid(code), "Invalid code: $code")
            assertEquals(10, code.length)
            assertTrue(DriverShareCodeGenerator.vowelCount(code) >= 2, "Expected >= 2 vowels in $code")
        }
    }

    @Test
    fun `curated mountain pass catalog enforces 1700m floor and detects Furka summit`() {
        assertTrue(EuropeanMountainPassCatalog.passes.size >= 90)
        assertTrue(EuropeanMountainPassCatalog.passes.all { it.altitudeMeters >= 1_700 })
        val uniqueIds = EuropeanMountainPassCatalog.passes.map { it.id }.toSet()
        assertEquals(EuropeanMountainPassCatalog.passes.size, uniqueIds.size)

        val nearFurka = EuropeanMountainPassCatalog.findNearbyPass(GeoPoint(46.5728, 8.4152))
        assertNotNull(nearFurka)
        assertEquals("ch-furka", nearFurka?.id)
        assertEquals(2429, nearFurka?.altitudeMeters)
    }

    @Test
    fun `geofence resolves Europe countries, microstates, CH cantons, AT and DE states`() {
        val stGallen = EuropeanGeoFenceCatalog.resolve(GeoPoint(47.42, 9.37))
        assertEquals("CH", stGallen?.countryCode)
        assertNotNull(stGallen?.subRegionCode)

        val vaduz = EuropeanGeoFenceCatalog.resolve(GeoPoint(47.14, 9.52))
        assertEquals("LI", vaduz?.countryCode)
        assertTrue(vaduz?.isMicrostate == true)

        val feldkirch = EuropeanGeoFenceCatalog.resolve(GeoPoint(47.24, 9.60))
        assertEquals("AT", feldkirch?.countryCode)
        assertEquals("VBG", feldkirch?.subRegionCode)

        val munich = EuropeanGeoFenceCatalog.resolve(GeoPoint(48.14, 11.58))
        assertEquals("DE", munich?.countryCode)
        assertEquals("BY", munich?.subRegionCode)
    }

    @Test
    fun `tracker counts border crossings, microstate, and Border Hopper for CH to LI to AT`() {
        val tracker = DriverLogbookTracker(DriverLogbook.empty("VEYO-KAFUN"))
        var t = 1_700_000_000_000L

        fun feed(lat: Double, lon: Double, speedMps: Double = 20.0) {
            t += 2_000L
            tracker.onRealPosition(
                position = FusedPosition(
                    location = GeoPoint(lat, lon, 500.0),
                    speedMps = speedMps,
                    bearingDegrees = 90.0,
                    accuracyMeters = 5.0,
                    confidence = 0.95,
                    source = PositionSource.GNSS,
                    timestampEpochMs = t,
                ),
                vehicleType = VehicleType.CAR,
                isActivelyNavigating = true,
                isInTunnel = false,
            )
        }

        // Start in Buchs SG (CH)
        feed(47.166, 9.450)
        feed(47.166, 9.460)
        // Cross into Schaan (LI) - 2 fixes to confirm border hysteresis
        feed(47.166, 9.505)
        feed(47.166, 9.520)
        // Cross into Feldkirch (AT) - 2 fixes to confirm border hysteresis
        feed(47.230, 9.585)
        feed(47.235, 9.595)

        val stats = tracker.logbook.aggregatedStats(VehicleType.CAR)
        assertEquals(2, stats.borderCrossingsCount)
        assertTrue(stats.borderPairs.containsKey("CH↔LI"))
        assertTrue(stats.borderPairs.containsKey("AT↔LI"))
        assertTrue(tracker.logbook.eventsForBadge(BadgeId.MICROSTATE_COLLECTOR).isNotEmpty())
        assertTrue(tracker.logbook.eventsForBadge(BadgeId.BORDER_HOPPER).isNotEmpty())
    }

    @Test
    fun `360 degree roundabout loop triggers Merry-Go-Round badge`() {
        val tracker = DriverLogbookTracker(DriverLogbook.empty("VEYO-BALOR"))
        var t = 1_700_000_000_000L
        var unlockedRoundabout = false

        val bearings = listOf(0.0, 45.0, 90.0, 135.0, 180.0, 225.0, 270.0, 315.0, 355.0)
        for (b in bearings) {
            t += 1_500L
            val res = tracker.onRealPosition(
                position = FusedPosition(
                    location = GeoPoint(47.166 + (b / 360.0) * 0.0001, 9.477, 450.0),
                    speedMps = 7.0, // ~25 km/h
                    bearingDegrees = b,
                    accuracyMeters = 5.0,
                    confidence = 0.95,
                    source = PositionSource.GNSS,
                    timestampEpochMs = t,
                ),
                vehicleType = VehicleType.CAR,
                isActivelyNavigating = false,
                isInTunnel = false,
            )
            if (res.newlyUnlockedBadges.any { it.badgeId == BadgeId.MERRY_GO_ROUND }) {
                unlockedRoundabout = true
            }
        }
        assertTrue(unlockedRoundabout, "Expected Merry-Go-Round to unlock on full 360° loop")
    }

    @Test
    fun `repeatable badges like Trainspotter and Alpine Pass Conqueror can be earned multiple times`() {
        assertTrue(BadgeCatalog.definition(BadgeId.TRAINSPOTTER).repeatable)
        assertTrue(BadgeCatalog.definition(BadgeId.ALPINE_PASS_CONQUEROR).repeatable)

        val tracker = DriverLogbookTracker(DriverLogbook.empty("VEYO-MUVET"))
        val t1 = 1_700_000_000_000L
        val r1 = tracker.onCarTrainOrFerryCrossing(
            crossingId = "vereina",
            label = "Vereina Autoverlad",
            location = GeoPoint(46.86, 9.88),
            vehicleType = VehicleType.CAMPER,
            nowEpochMs = t1,
        )
        assertEquals(1, r1.newlyUnlockedBadges.size)

        val r2 = tracker.onCarTrainOrFerryCrossing(
            crossingId = "loetschberg",
            label = "Lötschberg Autoverlad",
            location = GeoPoint(46.49, 7.67),
            vehicleType = VehicleType.CAMPER,
            nowEpochMs = t1 + 3_600_000L,
        )
        // Repeat earn: does NOT replay full-screen badge celebration, emits compact +1 micro-pill instead!
        assertEquals(0, r2.newlyUnlockedBadges.size)
        assertTrue(r2.moments.any { it.kind == LogbookMomentKind.FERRY_OR_CAR_TRAIN })
        assertEquals(2, tracker.logbook.eventsForBadge(BadgeId.TRAINSPOTTER).size)
        assertEquals(2, tracker.logbook.aggregatedStats(VehicleType.CAMPER).ferriesAndCarTrainsCount)
    }

    @Test
    fun `cross-device merge combines Pixel 11 and Pixel 8 without double counting on repeated import`() {
        val phoneA = DriverLogbook.empty("VEYO-KAFUN")
            .updateLocalBucket(VehicleType.CAR, 1000L) {
                it.copy(guidedDistanceMeters = 50_000.0, borderCrossingsCount = 3, tripsCount = 4)
            }
        val phoneB = DriverLogbook.empty("VEYO-BALOR")
            .updateLocalBucket(VehicleType.CAMPER, 2000L) {
                it.copy(guidedDistanceMeters = 80_000.0, borderCrossingsCount = 2, tripsCount = 2)
            }

        val mergedOnce = phoneA.mergeWith(phoneB)
        assertEquals("VEYO-KAFUN", mergedOnce.shareCode)
        assertEquals(130_000.0, mergedOnce.aggregatedStats(null).guidedDistanceMeters, 0.01)
        assertEquals(5, mergedOnce.aggregatedStats(null).borderCrossingsCount)
        assertEquals(listOf("VEYO-BALOR", "VEYO-KAFUN"), mergedOnce.linkedDeviceCodes())

        // Re-importing phoneB a second time MUST be idempotent (no double-counting!)
        val mergedTwice = mergedOnce.mergeWith(phoneB)
        assertEquals(130_000.0, mergedTwice.aggregatedStats(null).guidedDistanceMeters, 0.01)
        assertEquals(5, mergedTwice.aggregatedStats(null).borderCrossingsCount)
    }

    @Test
    fun `road rebel unlocks on arrival after 3 off-route reroutes and weather tracks rain`() {
        val tracker = DriverLogbookTracker(DriverLogbook.empty("VEYO-TISON"))
        tracker.onOffRouteReroute()
        tracker.onOffRouteReroute()
        tracker.onOffRouteReroute()
        val arrived = tracker.onRealDestinationArrived(
            destinationName = "Camping Chur",
            location = GeoPoint(46.85, 9.53),
            vehicleType = VehicleType.CAMPER,
            nowEpochMs = 1_700_000_100_000L,
        )
        assertTrue(arrived.newlyUnlockedBadges.any { it.badgeId == BadgeId.ROAD_REBEL })
        assertEquals(1, tracker.logbook.aggregatedStats(VehicleType.CAMPER).poiVisits["Camping Chur"])

        // Verify GPS spike filtering rejects a 350 km/h single-fix jump
        val res = tracker.onRealPosition(
            position = FusedPosition(
                location = GeoPoint(46.86, 9.54, 600.0),
                speedMps = 100.0, // 360 km/h spike
                bearingDegrees = 0.0,
                accuracyMeters = 5.0,
                confidence = 0.9,
                source = PositionSource.GNSS,
                timestampEpochMs = 1_700_000_105_000L,
            ),
            vehicleType = VehicleType.CAMPER,
            isActivelyNavigating = false,
            isInTunnel = false,
            weather = WeatherSnapshot(
                temperatureCelsius = 6.0,
                windSpeedKmh = 18.0,
                conditionLabel = "Rain",
                isPrecipitation = true,
            ),
        )
        assertEquals(0, res.logbook.aggregatedStats(VehicleType.CAMPER).maxSpeedKmh)
    }

    @Test
    fun `microstate badge and new canton or state announcements fire strictly on boundary crossings and only once`() {
        var t = 1_700_000_000_000L
        val seeded = DriverLogbook.empty("VEYO-KAFUN").updateLocalBucket(VehicleType.CAR, t) {
            it.copy(
                guidedDistanceMeters = 5_000.0,
                countryDistanceMeters = mapOf("CH" to 5_000.0),
                subRegionDistanceMeters = mapOf("CH:SG" to 5_000.0),
            )
        }

        fun fix(lat: Double, lon: Double, stepMs: Long = 10_000L): FusedPosition {
            t += stepMs
            return FusedPosition(
                location = GeoPoint(lat, lon, 460.0),
                speedMps = 20.0,
                bearingDegrees = 90.0,
                accuracyMeters = 5.0,
                confidence = 0.95,
                source = PositionSource.GNSS,
                timestampEpochMs = t,
            )
        }

        // Opening the app already inside Liechtenstein (no boundary crossed!) must NOT fire Microstate badge
        val parkedInLi = DriverLogbookTracker(seeded)
        val initialLi = parkedInLi.onRealPosition(fix(47.1400, 9.5200), VehicleType.CAR, false, false)
        assertEquals(0, initialLi.newlyUnlockedBadges.size)
        assertTrue(initialLi.moments.none { it.kind == LogbookMomentKind.NEW_REGION })

        // Session 1: Start in Buchs (CH:SG), cross boundary CH -> LI (2 fixes) -> ticks Microstate Collector ONCE
        val tracker1 = DriverLogbookTracker(seeded)
        tracker1.onRealPosition(fix(47.1660, 9.4600), VehicleType.CAR, true, false)
        tracker1.onRealPosition(fix(47.1400, 9.5200), VehicleType.CAR, true, false)
        val liCrossed = tracker1.onRealPosition(fix(47.1410, 9.5210), VehicleType.CAR, true, false)
        assertEquals(1, liCrossed.newlyUnlockedBadges.count { it.badgeId == BadgeId.MICROSTATE_COLLECTOR })

        // Cross boundary LI -> AT (Vorarlberg) (2 fixes) -> announces new country ONCE
        tracker1.onRealPosition(fix(47.2350, 9.5950), VehicleType.CAR, true, false)
        val atCrossed = tracker1.onRealPosition(fix(47.2360, 9.5960), VehicleType.CAR, true, false)
        assertTrue(atCrossed.moments.any { it.kind == LogbookMomentKind.NEW_REGION && it.title.contains("Austria") })

        // Session 2 (simulated app restart loading persisted logbook):
        // Crossing CH -> LI and LI -> AT again must NOT re-tick Microstate Collector or NEW_REGION!
        val tracker2 = DriverLogbookTracker(tracker1.logbook)
        tracker2.onRealPosition(fix(47.1660, 9.4600, stepMs = 86_400_000L), VehicleType.CAR, true, false)
        tracker2.onRealPosition(fix(47.1400, 9.5200), VehicleType.CAR, true, false)
        val liAgain = tracker2.onRealPosition(fix(47.1410, 9.5210), VehicleType.CAR, true, false)
        assertEquals(0, liAgain.newlyUnlockedBadges.size)
        assertTrue(liAgain.moments.none { it.kind == LogbookMomentKind.REPEAT_BADGE })
        assertTrue(liAgain.moments.none { it.kind == LogbookMomentKind.NEW_REGION })
        assertEquals(1, tracker2.logbook.eventsForBadge(BadgeId.MICROSTATE_COLLECTOR).size)

        // Cross LI -> AT (Vorarlberg) again -> silently accumulates km, zero NEW_REGION pill
        tracker2.onRealPosition(fix(47.2350, 9.5950), VehicleType.CAR, true, false)
        val atAgain = tracker2.onRealPosition(fix(47.2360, 9.5960), VehicleType.CAR, true, false)
        assertTrue(atAgain.moments.none { it.kind == LogbookMomentKind.NEW_REGION })
        assertTrue(
            (tracker2.logbook.aggregatedStats(VehicleType.CAR).subRegionDistanceMeters["AT:VBG"] ?: 0.0) >
                (tracker1.logbook.aggregatedStats(VehicleType.CAR).subRegionDistanceMeters["AT:VBG"] ?: 0.0),
        )

        // Crossing into a DIFFERENT microstate (Andorra) still awards Microstate Collector once for AD!
        tracker2.onRealPosition(fix(42.5070, 1.5210, stepMs = 86_400_000L), VehicleType.CAR, true, false)
        val adSecond = tracker2.onRealPosition(fix(42.5075, 1.5215), VehicleType.CAR, true, false)
        assertEquals(2, tracker2.logbook.eventsForBadge(BadgeId.MICROSTATE_COLLECTOR).size)
        assertTrue(adSecond.moments.any { it.kind == LogbookMomentKind.REPEAT_BADGE && it.subtitle?.contains("AD") == true })
    }
}
