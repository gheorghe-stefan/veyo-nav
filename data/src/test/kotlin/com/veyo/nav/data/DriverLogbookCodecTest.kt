package com.veyo.nav.data

import com.veyo.nav.data.session.DriverLogbookCodec
import com.veyo.nav.data.session.SettingsBackupCodec
import com.veyo.nav.data.session.SettingsImportResult
import com.veyo.nav.domain.model.BadgeId
import com.veyo.nav.domain.model.BadgeUnlockEvent
import com.veyo.nav.domain.model.DriverLogbook
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.NavigationSessionSnapshot
import com.veyo.nav.domain.model.PassCrossingRecord
import com.veyo.nav.domain.model.VehicleType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DriverLogbookCodecTest {

    @Test
    fun `round-trip encodes and decodes DriverLogbook inside SettingsBackupCodec`() {
        val logbook = DriverLogbook.empty("VEYO-KAFUN")
            .updateLocalBucket(VehicleType.CAR, 1_700_000_000_000L) {
                it.copy(
                    guidedDistanceMeters = 123_450.0,
                    freeDriveDistanceMeters = 45_600.0,
                    borderCrossingsCount = 7,
                    borderPairs = mapOf("AT↔CH" to 5, "CH↔LI" to 2),
                    countryDistanceMeters = mapOf("CH" to 120_000.0, "AT" to 49_050.0),
                    subRegionDistanceMeters = mapOf("CH:SG" to 85_000.0, "AT:VBG" to 49_050.0),
                    highestElevationMeters = 2429,
                    highestElevationLabel = "Furka Pass",
                    maxSpeedKmh = 132,
                )
            }
            .copy(
                passCrossings = mapOf(
                    "ch-furka" to PassCrossingRecord(
                        passId = "ch-furka",
                        passName = "Furka Pass",
                        altitudeMeters = 2429,
                        countryCode = "CH",
                        firstCrossedEpochMs = 1_700_000_000_000L,
                        lastCrossedEpochMs = 1_700_000_000_000L,
                        crossingCount = 2,
                        countByVehicle = mapOf(VehicleType.CAMPER to 2),
                    ),
                ),
                badgeEvents = listOf(
                    BadgeUnlockEvent(
                        id = "furka-1",
                        badgeId = BadgeId.ALPINE_PASS_CONQUEROR,
                        timestampEpochMs = 1_700_000_000_000L,
                        latitude = 46.5726,
                        longitude = 8.4150,
                        placeLabel = "Furka Pass, CH",
                        vehicleType = VehicleType.CAMPER,
                        detail = "Crossed Furka Pass · 2429 m",
                    ),
                ),
            )

        val snapshot = NavigationSessionSnapshot(origin = GeoPoint(47.42, 9.37))
        val encoded = SettingsBackupCodec.encode(snapshot, logbook)
        val result = SettingsBackupCodec.applyJson(encoded, snapshot)
        assertTrue(result is SettingsImportResult.Success)
        val success = result as SettingsImportResult.Success
        val restored = success.importedLogbook
        assertNotNull(restored)
        assertEquals("VEYO-KAFUN", restored?.shareCode)
        assertEquals(7, restored?.aggregatedStats(VehicleType.CAR)?.borderCrossingsCount)
        assertEquals(85_000.0, restored?.aggregatedStats(VehicleType.CAR)?.subRegionDistanceMeters?.get("CH:SG") ?: 0.0, 0.01)
        assertEquals(1, restored?.passCrossings?.size)
        assertEquals(1, restored?.badgeEvents?.size)

        // Standalone logbook JSON decode also works
        val standalone = DriverLogbookCodec.encodeToString(logbook)
        val decodedStandalone = DriverLogbookCodec.decodeFromString(standalone)
        assertEquals(logbook.shareCode, decodedStandalone?.shareCode)
        assertEquals(logbook.badgeEvents.size, decodedStandalone?.badgeEvents?.size)
    }
}
