package com.veyo.nav.data.session

import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.CorridorProximityPreset
import com.veyo.nav.domain.model.FerryPreference
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.MapProviderId
import com.veyo.nav.domain.model.MapThemeMode
import com.veyo.nav.domain.model.NavigationSessionSnapshot
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteOptimization
import com.veyo.nav.domain.model.SavedPlace
import com.veyo.nav.domain.model.TollHandling
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.model.VehicleType
import com.veyo.nav.domain.model.VoiceGuidanceMode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SettingsBackupCodecTest {

    private fun sampleSnapshot() = NavigationSessionSnapshot(
        origin = GeoPoint(47.376, 9.546),
        destination = GeoPoint(46.979, 9.644),
        activeRoute = Route(
            id = "keep-me",
            geometry = listOf(GeoPoint(47.376, 9.546), GeoPoint(46.979, 9.644)),
            steps = emptyList(),
            totalDistanceMeters = 50_000.0,
            estimatedDurationSeconds = 2_400L,
        ),
        vehicleProfile = VehicleProfile.defaultCamper().copy(
            displayName = "My Camper",
            countryTollOverrides = mapOf("CH" to TollHandling.ALLOW, "AT" to TollHandling.AVOID),
        ),
        carProfile = VehicleProfile.defaultCar().copy(
            displayName = "Daily Car",
            countryTollOverrides = mapOf("CH" to TollHandling.ALLOW),
        ),
        camperProfile = VehicleProfile.defaultCamper().copy(
            displayName = "My Camper",
            heightMeters = 3.1,
            widthMeters = 2.35,
            lengthMeters = 6.9,
            weightKg = 3_500.0,
            ferryPreference = FerryPreference.PREFER,
            countryTollOverrides = mapOf("CH" to TollHandling.ALLOW, "AT" to TollHandling.AVOID),
        ),
        mapTheme = MapThemeMode.NIGHT,
        preferredProvider = MapProviderId.MAPTILER,
        mapTilerApiKey = "mt-secret-key",
        tomTomApiKey = "tt-secret-key",
        tollHandling = TollHandling.AVOID,
        countryTollOverrides = mapOf("CH" to TollHandling.ALLOW, "AT" to TollHandling.AVOID),
        corridorLookaheadMeters = 45_000.0,
        corridorProximity = CorridorProximityPreset.NORMAL,
        voiceGuidanceMode = VoiceGuidanceMode.ALERTS_ONLY,
        panPoiCategories = setOf(PoiCategory.CAMPING, PoiCategory.FUEL),
        enabledCorridorTypes = setOf(CorridorItemType.TUNNEL, CorridorItemType.TOLL, CorridorItemType.BORDER),
        terrainHillshadeEnabled = false,
        autoZoomEnabled = false,
        preferred3dTiltDegrees = 64.0,
        routeOptimization = RouteOptimization.SHORTEST,
        savedPlaces = listOf(
            SavedPlace(
                id = "sp-1",
                name = "Home",
                location = GeoPoint(47.376, 9.546),
                address = "Altstätten",
                createdAtEpochMs = 1_000L,
            ),
        ),
    )

    @Test
    fun `full round-trip preserves all settings and leaves active route untouched`() {
        val source = sampleSnapshot()
        val json = SettingsBackupCodec.encode(source)
        assertFalse(json.contains("keep-me"))
        assertTrue(json.contains("veyo-settings-v1"))
        assertTrue(json.contains("mt-secret-key"))
        assertTrue(json.contains("tt-secret-key"))

        val targetBase = NavigationSessionSnapshot(
            origin = GeoPoint(46.0, 8.0),
            destination = GeoPoint(46.5, 8.5),
            activeRoute = source.activeRoute,
        )
        val result = SettingsBackupCodec.applyJson(json, targetBase)
        assertTrue(result is SettingsImportResult.Success)
        val success = result as SettingsImportResult.Success
        val merged = success.merged

        assertEquals(source.activeRoute?.id, merged.activeRoute?.id)
        assertEquals(targetBase.origin, merged.origin)
        assertEquals(VehicleType.CAMPER, merged.vehicleProfile.type)
        assertEquals("My Camper", merged.camperProfile?.displayName)
        assertEquals("Daily Car", merged.carProfile?.displayName)
        assertEquals(MapThemeMode.NIGHT, merged.mapTheme)
        assertEquals("mt-secret-key", merged.mapTilerApiKey)
        assertEquals("tt-secret-key", merged.tomTomApiKey)
        assertEquals(TollHandling.AVOID, merged.tollHandling)
        assertEquals(mapOf("CH" to TollHandling.ALLOW, "AT" to TollHandling.AVOID), merged.countryTollOverrides)
        assertEquals(45_000.0, merged.corridorLookaheadMeters)
        assertEquals(CorridorProximityPreset.NORMAL, merged.corridorProximity)
        assertEquals(VoiceGuidanceMode.ALERTS_ONLY, merged.voiceGuidanceMode)
        assertEquals(setOf(PoiCategory.CAMPING, PoiCategory.FUEL), merged.panPoiCategories)
        assertTrue(CorridorItemType.TUNNEL in merged.enabledCorridorTypes)
        assertTrue(CorridorItemType.WAYPOINT in merged.enabledCorridorTypes)
        assertFalse(merged.terrainHillshadeEnabled)
        assertFalse(merged.autoZoomEnabled)
        assertEquals(64.0, merged.preferred3dTiltDegrees)
        assertEquals(RouteOptimization.SHORTEST, merged.routeOptimization)
        assertEquals(1, merged.savedPlaces.size)
        assertEquals("Home", merged.savedPlaces.first().name)
        assertEquals(1, success.importedSavedPlacesCount)
    }

    @Test
    fun `partial json imports only matching keys and preserves the rest`() {
        val base = sampleSnapshot()
        val partial = """{"tomTomApiKey": "new-tt-key", "mapTheme": "DAY"}"""

        val result = SettingsBackupCodec.applyJson(partial, base)
        assertTrue(result is SettingsImportResult.Success)
        val merged = (result as SettingsImportResult.Success).merged
        assertEquals("new-tt-key", merged.tomTomApiKey)
        assertEquals(MapThemeMode.DAY, merged.mapTheme)
        assertEquals(base.mapTilerApiKey, merged.mapTilerApiKey)
        assertEquals(base.savedPlaces, merged.savedPlaces)
        assertEquals(base.preferred3dTiltDegrees, merged.preferred3dTiltDegrees)
    }

    @Test
    fun `unknown keys and invalid enum values are ignored while valid keys apply`() {
        val base = sampleSnapshot()
        val json = """
            {
              "futureField": 123,
              "mapTheme": "NOT_A_THEME",
              "autoZoomEnabled": true,
              "voiceGuidanceMode": "MUTED"
            }
        """.trimIndent()

        val result = SettingsBackupCodec.applyJson(json, base)
        assertTrue(result is SettingsImportResult.Success)
        val merged = (result as SettingsImportResult.Success).merged
        assertEquals(base.mapTheme, merged.mapTheme) // invalid enum ignored
        assertTrue(merged.autoZoomEnabled)
        assertEquals(VoiceGuidanceMode.MUTED, merged.voiceGuidanceMode)
    }

    @Test
    fun `saved places merge deduplicates by id, nearby same name, or exact coordinates while keeping distinct places`() {
        val local = NavigationSessionSnapshot(
            origin = GeoPoint(47.376, 9.546),
            savedPlaces = listOf(
                SavedPlace("sp-1", "Home", GeoPoint(47.3760, 9.5460)),
                SavedPlace("sp-local", "Work", GeoPoint(47.4000, 9.6000)),
                SavedPlace("sp-h1", "Heidiland", GeoPoint(47.0115, 9.5110)),
            ),
        )
        val heidilandNear = com.veyo.nav.domain.model.RouteGeometry.offsetPointMeters(
            GeoPoint(47.0115, 9.5110),
            northMeters = 40.0,
            eastMeters = 0.0,
        )
        val workNear = com.veyo.nav.domain.model.RouteGeometry.offsetPointMeters(
            GeoPoint(47.4000, 9.6000),
            northMeters = 15.0,
            eastMeters = 0.0,
        )
        val importedJson = SettingsBackupCodec.encode(
            NavigationSessionSnapshot(
                origin = GeoPoint(47.0, 9.0),
                savedPlaces = listOf(
                    SavedPlace("sp-1", "Home", GeoPoint(47.3760, 9.5460)), // dup by id
                    SavedPlace("sp-h2", "heidiland", heidilandNear), // dup by name + <= 150 m
                    SavedPlace("sp-near", "Rest Stop", workNear), // dup by coords <= 35 m
                    SavedPlace("sp-davos", "Davos", GeoPoint(46.8000, 9.8350)), // distinct -> add
                    SavedPlace("sp-home-2", "Home", GeoPoint(46.5000, 8.5000)), // same name but far -> fallback add
                ),
            ),
        )

        val result = SettingsBackupCodec.applyJson(importedJson, local)
        assertTrue(result is SettingsImportResult.Success)
        val success = result as SettingsImportResult.Success
        assertEquals(2, success.importedSavedPlacesCount)
        assertEquals(5, success.merged.savedPlaces.size)
        assertTrue(success.merged.savedPlaces.any { it.id == "sp-1" })
        assertTrue(success.merged.savedPlaces.any { it.id == "sp-local" })
        assertTrue(success.merged.savedPlaces.any { it.id == "sp-h1" })
        assertTrue(success.merged.savedPlaces.any { it.id == "sp-davos" })
        assertTrue(success.merged.savedPlaces.any { it.id == "sp-home-2" })
    }

    @Test
    fun `empty or bogus clipboard text returns Invalid`() {
        val base = sampleSnapshot()
        assertTrue(SettingsBackupCodec.applyJson(null, base) is SettingsImportResult.Invalid)
        assertTrue(SettingsBackupCodec.applyJson("   ", base) is SettingsImportResult.Invalid)
        assertTrue(SettingsBackupCodec.applyJson("hello world", base) is SettingsImportResult.Invalid)
        assertTrue(SettingsBackupCodec.applyJson("[1,2,3]", base) is SettingsImportResult.Invalid)
        assertTrue(SettingsBackupCodec.applyJson("""{"foo": "bar"}""", base) is SettingsImportResult.Invalid)
    }
}
