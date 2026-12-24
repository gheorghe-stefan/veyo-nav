package com.veyo.nav.data

import com.veyo.nav.data.map.DefaultMapStyleProvider
import com.veyo.nav.data.routing.StubRoutingEngine
import com.veyo.nav.data.session.AtomicFileSessionRepository
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.MapProviderId
import com.veyo.nav.domain.model.MapThemeMode
import com.veyo.nav.domain.model.NavigationSessionSnapshot
import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.model.Waypoint
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class M1AdaptersTest {

    @Test
    fun `map style provider orders offline then maptiler then openfreemap`() {
        val provider = DefaultMapStyleProvider()

        val chain = provider.fallbackChain(
            theme = MapThemeMode.NIGHT,
            isNightNow = false,
            preferredProvider = null,
            mapTilerApiKey = "test-key-123",
            offlineStyleUri = "asset://offline-night.json",
        )

        assertEquals(
            listOf(MapProviderId.OFFLINE_PACK, MapProviderId.MAPTILER, MapProviderId.OPEN_FREE_MAP),
            chain.map { it.providerId },
        )
        assertTrue(chain[1].styleUri.contains("streets-v2-dark"))
        assertTrue(chain[1].styleUri.contains("key=test-key-123"))
        assertEquals(DefaultMapStyleProvider.OPEN_FREE_MAP_NIGHT_STYLE, chain[2].styleUri)
    }

    @Test
    fun `map style provider falls back to openfreemap when no maptiler key`() {
        val provider = DefaultMapStyleProvider()

        val primary = provider.primaryStyle(
            theme = MapThemeMode.AUTO,
            isNightNow = false,
            preferredProvider = MapProviderId.MAPTILER,
            mapTilerApiKey = null,
        )

        assertEquals(MapProviderId.OPEN_FREE_MAP, primary.providerId)
        assertEquals(DefaultMapStyleProvider.OPEN_FREE_MAP_DAY_STYLE, primary.styleUri)
    }

    @Test
    fun `atomic session repository persists and restores active route cleanly`(
        @TempDir tempDir: File,
    ) = runTest {
        val repo = AtomicFileSessionRepository(File(tempDir, "session.properties"))
        val origin = GeoPoint(47.38605127835311, 9.517826337793556)
        val dest = GeoPoint(47.4245, 9.3767)
        val route = StubRoutingEngine().calculateRoutes(
            RouteRequest(
                vehicleProfile = VehicleProfile.defaultCamper(),
                waypoints = listOf(Waypoint(origin), Waypoint(dest)),
            ),
        ).primary

        val snapshot = NavigationSessionSnapshot(
            origin = origin,
            destination = dest,
            activeRoute = route,
            vehicleProfile = VehicleProfile.defaultCamper(),
            mapTheme = MapThemeMode.NIGHT,
            preferredProvider = MapProviderId.MAPTILER,
            mapTilerApiKey = "abc",
            isDemoDriving = true,
            demoProgressMeters = 1_250.0,
            demoSpeedMultiplier = 2.0,
            savedAtEpochMs = 1_700_000_000_000L,
        )

        repo.save(snapshot)
        val restored = repo.load()

        assertNotNull(restored)
        assertEquals(snapshot.origin, restored!!.origin)
        assertEquals(snapshot.destination, restored.destination)
        assertEquals(snapshot.vehicleProfile, restored.vehicleProfile)
        assertEquals(snapshot.mapTheme, restored.mapTheme)
        assertEquals(snapshot.demoProgressMeters, restored.demoProgressMeters, 1e-6)
        assertEquals(snapshot.activeRoute?.id, restored.activeRoute?.id)
        assertEquals(snapshot.activeRoute?.steps?.size, restored.activeRoute?.steps?.size)
    }
}
