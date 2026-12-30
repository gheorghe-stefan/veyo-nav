package com.veyo.nav.state

import com.veyo.nav.data.environment.SwissOpenDataCrossingScheduleProvider
import com.veyo.nav.data.map.DefaultMapStyleProvider
import com.veyo.nav.data.packs.InMemoryOfflinePackManager
import com.veyo.nav.data.packs.InMemoryRoutingPackManager
import com.veyo.nav.domain.model.AccessPoint
import com.veyo.nav.domain.model.BoundingBox
import com.veyo.nav.domain.model.CorridorItemType
import com.veyo.nav.domain.model.CorridorTimelineItem
import com.veyo.nav.domain.model.FusedPosition
import com.veyo.nav.domain.model.GeoPoint
import com.veyo.nav.domain.model.ManeuverType
import com.veyo.nav.domain.model.NavigationSessionSnapshot
import com.veyo.nav.domain.model.Poi
import com.veyo.nav.domain.model.PoiCategory
import com.veyo.nav.domain.model.PositionSource
import com.veyo.nav.domain.model.Route
import com.veyo.nav.domain.model.RouteGeometry
import com.veyo.nav.domain.model.RouteRequest
import com.veyo.nav.domain.model.RouteResult
import com.veyo.nav.domain.model.RouteStep
import com.veyo.nav.domain.model.RoutingEngineSource
import com.veyo.nav.domain.model.SpeedLimitSegment
import com.veyo.nav.domain.model.TrafficIncident
import com.veyo.nav.domain.model.TrafficSeverity
import com.veyo.nav.domain.model.VehicleProfile
import com.veyo.nav.domain.port.ICrossingScheduleProvider
import com.veyo.nav.domain.port.IPoiRepository
import com.veyo.nav.domain.port.IPositioningEngine
import com.veyo.nav.domain.port.IRoutingEngine
import com.veyo.nav.domain.port.ISessionRepository
import com.veyo.nav.domain.port.ITrafficProvider
import com.veyo.nav.domain.port.NextCrossingDeparture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Golden scripted-drive E2E scenario tests exercising the real [NavigationController],
 * [com.veyo.nav.domain.model.RouteMotionSmoother], [com.veyo.nav.domain.model.OffRouteDetector],
 * [com.veyo.nav.domain.model.TrafficAvoidancePolicy], and [SwissOpenDataCrossingScheduleProvider]
 * timetable rules on the exact Alpine scenarios reported during real road tests.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NavigationControllerScenarioTest {

    private val zurich = ZoneId.of("Europe/Zurich")
    private val heidiland = GeoPoint(47.018, 9.512)
    private val zernez = GeoPoint(46.698, 10.095)
    private val fluelaMid = GeoPoint(46.7505, 9.9480)
    private val landquart = GeoPoint(46.968, 9.552)

    private class FakePositioningEngine : IPositioningEngine {
        private val flow = MutableSharedFlow<FusedPosition>(extraBufferCapacity = 32)
        override val positions: Flow<FusedPosition> = flow.asSharedFlow()
        override fun start() {}
        override fun stop() {}
        fun emit(pos: FusedPosition) {
            flow.tryEmit(pos)
        }
    }

    private class FakeTrafficProvider : ITrafficProvider {
        val routeIncidents = MutableStateFlow<List<TrafficIncident>>(emptyList())
        override fun observeAlongRoute(route: Route): Flow<List<TrafficIncident>> = routeIncidents
        override fun observeInBounds(bounds: BoundingBox): Flow<List<TrafficIncident>> =
            MutableStateFlow(emptyList())
    }

    private class FakeRoutingEngine(
        val handler: (RouteRequest) -> RouteResult,
    ) : IRoutingEngine {
        val requests = mutableListOf<RouteRequest>()
        override suspend fun calculateRoutes(request: RouteRequest): RouteResult {
            requests += request
            return handler(request)
        }
    }

    private class FakePoiRepository : IPoiRepository {
        override suspend fun search(query: String, bounds: BoundingBox, categories: Set<PoiCategory>): List<Poi> =
            emptyList()

        override suspend fun resolveAccessPoint(poi: Poi, vehicleProfile: VehicleProfile): AccessPoint? = null
    }

    private class FakeSessionRepository : ISessionRepository {
        private var saved: NavigationSessionSnapshot? = null
        override suspend fun load(): NavigationSessionSnapshot? = saved
        override suspend fun save(snapshot: NavigationSessionSnapshot) {
            saved = snapshot
        }

        override suspend fun clear() {
            saved = null
        }
    }

    private class LocalCarTrainScheduleProvider : ICrossingScheduleProvider {
        private val real = SwissOpenDataCrossingScheduleProvider()
        override suspend fun fetchNextDeparture(
            type: CorridorItemType,
            fromTerminal: String,
            toTerminal: String?,
            arrivalEpochSeconds: Long,
            crossingName: String,
        ): NextCrossingDeparture? {
            if (type != CorridorItemType.CAR_TRAIN) return null
            return real.fetchNextDeparture(
                type = type,
                fromTerminal = fromTerminal,
                toTerminal = toTerminal,
                arrivalEpochSeconds = arrivalEpochSeconds,
                crossingName = crossingName,
            )
        }
    }

    private fun createHarness(
        testScope: TestScope,
        initialClockMs: Long,
        routingHandler: (RouteRequest) -> RouteResult,
    ): Harness {
        var nowMs = initialClockMs
        val dispatcher = StandardTestDispatcher(testScope.testScheduler)
        val controllerScope = CoroutineScope(SupervisorJob() + dispatcher)
        val routing = FakeRoutingEngine(routingHandler)
        val traffic = FakeTrafficProvider()
        val gnss = FakePositioningEngine()
        val events = mutableListOf<Pair<String, Map<String, Any?>>>()
        val recordedTrace = mutableListOf<FusedPosition>()

        val sessionRepo = FakeSessionRepository()
        val controller = NavigationController(
            routingEngine = routing,
            styleProvider = DefaultMapStyleProvider(),
            sessionRepository = sessionRepo,
            poiRepository = FakePoiRepository(),
            offlinePackManager = InMemoryOfflinePackManager(),
            routingPackManager = InMemoryRoutingPackManager(),
            livePositioningEngine = gnss,
            crossingScheduleProvider = LocalCarTrainScheduleProvider(),
            trafficProvider = traffic,
            defaultTomTomApiKey = "test-key",
            corridorLandmarks = emptyList(),
            onLogEvent = { name, data -> events += name to data },
            clockMs = { nowMs },
            onRecordGnssTrace = { pos -> recordedTrace += pos },
            scope = controllerScope,
        )
        // Ensure initial hydration completes
        testScope.runCurrent()
        return Harness(
            controller = controller,
            routing = routing,
            traffic = traffic,
            gnss = gnss,
            sessionRepo = sessionRepo,
            events = events,
            recordedTrace = recordedTrace,
            scope = controllerScope,
            getNowMs = { nowMs },
            setNowMs = { nowMs = it },
        )
    }

    private data class Harness(
        val controller: NavigationController,
        val routing: FakeRoutingEngine,
        val traffic: FakeTrafficProvider,
        val gnss: FakePositioningEngine,
        val sessionRepo: FakeSessionRepository,
        val events: MutableList<Pair<String, Map<String, Any?>>>,
        val recordedTrace: MutableList<FusedPosition>,
        val scope: CoroutineScope,
        val getNowMs: () -> Long,
        val setNowMs: (Long) -> Unit,
    )

    private fun awaitCondition(testScope: TestScope, timeoutMs: Long = 2_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            testScope.runCurrent()
            if (predicate()) return
            Thread.sleep(10L)
        }
        testScope.runCurrent()
    }

    private fun planTo(h: Harness, origin: GeoPoint, dest: GeoPoint, label: String, testScope: TestScope) {
        h.controller.onMapTapped(origin)
        h.controller.setPendingTapAsStart()
        h.controller.onMapTapped(dest)
        h.controller.routeToPendingTap()
        awaitCondition(testScope) { h.controller.uiState.value.activeRoute != null }
    }

    private fun routeWithFluela() = Route(
        id = "valhalla-fluela",
        geometry = listOf(heidiland, fluelaMid, zernez),
        totalDistanceMeters = 79_700.0,
        estimatedDurationSeconds = 5_800L,
        steps = listOf(RouteStep(0.0, 79_700.0, ManeuverType.DEPART, "Route 28", "Drive via Flüelapass")),
    )

    private fun routeWithVereina() = Route(
        id = "valhalla-vereina",
        geometry = listOf(heidiland, GeoPoint(46.863, 9.885), GeoPoint(46.765, 10.091), zernez),
        totalDistanceMeters = 71_500.0,
        estimatedDurationSeconds = 6_000L,
        steps = listOf(RouteStep(0.0, 71_500.0, ManeuverType.DEPART, "28", "Take Vereina")),
        dynamicCorridorItems = listOf(
            CorridorTimelineItem(
                id = "dyn-cartrain-vereina",
                type = CorridorItemType.CAR_TRAIN,
                routeDistanceMeters = 45_000.0,
                label = "Car Train: RhB Autoverlad Vereina",
                details = "Autoverlad",
                location = GeoPoint(46.863, 9.885),
                lengthMeters = 19_500.0,
            ),
        ),
    )

    private fun routeWithJulierpass() = Route(
        id = "valhalla-julier",
        geometry = listOf(heidiland, GeoPoint(46.472, 9.728), zernez),
        totalDistanceMeters = 140_000.0,
        estimatedDurationSeconds = 9_400L,
        steps = listOf(RouteStep(0.0, 140_000.0, ManeuverType.DEPART, "A13", "Drive via Julierpass")),
    )

    @Test
    fun `heidiland to zernez at 00_40 avoids closed fluelapass and overnight-closed vereina via julierpass`() = runTest {
        val nightMs = ZonedDateTime.of(2026, 12, 26, 0, 40, 0, 0, zurich).toInstant().toEpochMilli()
        val h = createHarness(this, nightMs) { req ->
            when {
                !req.allowRailFerries -> RouteResult(routeWithJulierpass(), source = RoutingEngineSource.ONLINE_VALHALLA)
                req.excludedLocations.isNotEmpty() -> RouteResult(routeWithVereina(), source = RoutingEngineSource.ONLINE_VALHALLA)
                else -> RouteResult(routeWithFluela(), source = RoutingEngineSource.ONLINE_VALHALLA)
            }
        }
        try {
            planTo(h, heidiland, zernez, "Zernez", this)
            assertEquals("valhalla-fluela", h.controller.uiState.value.activeRoute?.id)

            // TomTom reports full Road Closed on Flüelapass
            h.traffic.routeIncidents.value = listOf(
                TrafficIncident(
                    id = "inc-fluela-closed",
                    location = fluelaMid,
                    geometry = listOf(
                        GeoPoint(46.77, 9.92),
                        GeoPoint(46.76, 9.93),
                        fluelaMid,
                        GeoPoint(46.74, 9.96),
                        GeoPoint(46.73, 9.97),
                    ),
                    lengthMeters = 12_000.0,
                    delaySeconds = 3_600L,
                    severity = TrafficSeverity.CLOSED,
                    description = "Road Closed • Flüelapass",
                    categoryLabel = "Road Closed",
                ),
            )
            runCurrent()
            // Wait for automatic reroute chain: Flüelapass -> Vereina -> closed at 01:40 -> Julierpass
            awaitCondition(this) { h.controller.uiState.value.activeRoute?.id == "valhalla-julier" }

            val finalState = h.controller.uiState.value
            assertEquals("valhalla-julier", finalState.activeRoute?.id)
            assertTrue(finalState.avoidedRouteSections.any { it.type == CorridorItemType.CLOSED_LANE && it.isAutoAvoided })
            assertTrue(finalState.avoidedRouteSections.any { it.type == CorridorItemType.CAR_TRAIN && it.isAutoAvoided })
            assertTrue(h.routing.requests.last().allowRailFerries.not())
        } finally {
            h.scope.cancel()
        }
    }

    @Test
    fun `heidiland to zernez in daytime uses vereina car train without avoiding it`() = runTest {
        val dayMs = ZonedDateTime.of(2026, 12, 26, 14, 0, 0, 0, zurich).toInstant().toEpochMilli()
        val h = createHarness(this, dayMs) { req ->
            when {
                req.excludedLocations.isNotEmpty() -> RouteResult(routeWithVereina(), source = RoutingEngineSource.ONLINE_VALHALLA)
                else -> RouteResult(routeWithFluela(), source = RoutingEngineSource.ONLINE_VALHALLA)
            }
        }
        try {
            planTo(h, heidiland, zernez, "Zernez", this)
            h.traffic.routeIncidents.value = listOf(
                TrafficIncident(
                    id = "inc-fluela-day",
                    location = fluelaMid,
                    geometry = listOf(
                        GeoPoint(46.77, 9.92),
                        GeoPoint(46.76, 9.93),
                        fluelaMid,
                        GeoPoint(46.74, 9.96),
                        GeoPoint(46.73, 9.97),
                    ),
                    lengthMeters = 12_000.0,
                    delaySeconds = 3_600L,
                    severity = TrafficSeverity.CLOSED,
                    description = "Road Closed • Flüelapass",
                    categoryLabel = "Road Closed",
                ),
            )
            awaitCondition(this) {
                h.controller.uiState.value.activeRoute?.id == "valhalla-vereina" &&
                    h.controller.uiState.value.allCorridorItems.any {
                        it.type == CorridorItemType.CAR_TRAIN && it.details?.contains("Next dep:") == true
                    }
            }

            val finalState = h.controller.uiState.value
            assertEquals("valhalla-vereina", finalState.activeRoute?.id)
            assertTrue(finalState.avoidedRouteSections.none { it.type == CorridorItemType.CAR_TRAIN })
            val vereinaItem = finalState.allCorridorItems.first { it.type == CorridorItemType.CAR_TRAIN }
            assertTrue(vereinaItem.details?.contains("Next dep:") == true)

            // Subsequent live traffic refreshes must not wipe out the enriched Vereina departure time
            h.traffic.routeIncidents.value = emptyList()
            runCurrent()
            val afterTrafficRefresh = h.controller.uiState.value.allCorridorItems.first {
                it.type == CorridorItemType.CAR_TRAIN
            }
            assertTrue(afterTrafficRefresh.details?.contains("Next dep:") == true)
        } finally {
            h.scope.cancel()
        }
    }

    @Test
    fun `lane closed incident does not trigger auto-avoidance`() = runTest {
        val h = createHarness(this, 1_798_309_000_000L) {
            RouteResult(routeWithFluela(), source = RoutingEngineSource.ONLINE_VALHALLA)
        }
        try {
            planTo(h, heidiland, zernez, "Zernez", this)
            val initialRequests = h.routing.requests.size
            h.traffic.routeIncidents.value = listOf(
                TrafficIncident(
                    id = "inc-lane-only",
                    location = fluelaMid,
                    geometry = listOf(fluelaMid),
                    lengthMeters = 800.0,
                    delaySeconds = 120L,
                    severity = TrafficSeverity.CLOSED,
                    description = "Lane Closed • A13",
                    categoryLabel = "Lane Closed",
                ),
            )
            runCurrent()
            advanceTimeBy(200L)
            runCurrent()

            assertEquals(initialRequests, h.routing.requests.size)
            assertTrue(h.controller.uiState.value.avoidedRouteSections.isEmpty())
        } finally {
            h.scope.cancel()
        }
    }

    @Test
    fun `gotschnatunnel dead reckoning moves smoothly for 45 seconds without freezing and relocks at exit`() = runTest {
        val tunnelRoute = Route(
            id = "valhalla-gotschna",
            geometry = listOf(GeoPoint(46.8500, 9.8800), GeoPoint(46.9000, 9.8800)), // ~5.56 km north
            totalDistanceMeters = 5_560.0,
            estimatedDurationSeconds = 260L,
            steps = listOf(RouteStep(0.0, 5_560.0, ManeuverType.DEPART, "28", "Continue through tunnel")),
            speedLimits = listOf(SpeedLimitSegment(0.0, 5_560.0, 80)),
            dynamicCorridorItems = listOf(
                CorridorTimelineItem(
                    id = "tun-gotschna",
                    type = CorridorItemType.TUNNEL,
                    routeDistanceMeters = 500.0,
                    label = "Gotschnatunnel",
                    lengthMeters = 4_200.0,
                ),
            ),
        )
        val startClock = 1_798_309_000_000L
        val h = createHarness(this, startClock) {
            RouteResult(tunnelRoute, source = RoutingEngineSource.ONLINE_VALHALLA)
        }
        try {
            planTo(h, tunnelRoute.geometry.first(), tunnelRoute.geometry.last(), "Davos", this)
            h.controller.startLiveNavigation()
            runCurrent()

            val portalPt = RouteGeometry.sampleAlongRoute(tunnelRoute, 490.0).location
            h.gnss.emit(
                FusedPosition(
                    location = portalPt,
                    speedMps = 20.0, // 72 km/h
                    bearingDegrees = 0.0,
                    accuracyMeters = 5.0,
                    confidence = 0.95,
                    source = PositionSource.GNSS,
                    timestampEpochMs = h.getNowMs(),
                ),
            )
            runCurrent()
            assertEquals(1, h.recordedTrace.size) // Live fix recorded to trace CSV hook

            // Simulate 45 seconds inside Gotschnatunnel with ZERO GNSS fixes (realistic 100 ms ticks)
            val requestsBeforeTunnel = h.routing.requests.size
            for (step in 1..450) {
                h.setNowMs(startClock + step * 100L)
                advanceTimeBy(100L)
                runCurrent()
            }

            val frameDuringDr = h.controller.motionFrame.value
            assertEquals(PositionSource.DEAD_RECKONING, frameDuringDr.positionSource)
            assertTrue(frameDuringDr.alongTrackMeters > 1_200.0, "Expected smooth DR progress > 1200m, got ${frameDuringDr.alongTrackMeters}")
            assertEquals(requestsBeforeTunnel, h.routing.requests.size) // zero false off-route reroutes

            // Exit tunnel: GNSS fix arrives ahead at 1,450 m -> cleanly restores GNSS
            val exitPt = RouteGeometry.sampleAlongRoute(tunnelRoute, 1_450.0).location
            h.gnss.emit(
                FusedPosition(
                    location = exitPt,
                    speedMps = 20.0,
                    bearingDegrees = 0.0,
                    accuracyMeters = 5.0,
                    confidence = 0.95,
                    source = PositionSource.GNSS,
                    timestampEpochMs = h.getNowMs(),
                ),
            )
            runCurrent()
            assertEquals(PositionSource.GNSS, h.controller.motionFrame.value.positionSource)
        } finally {
            h.scope.cancel()
        }
    }

    @Test
    fun `a13 ski jam auto-bypasses in planning and proposes detour in active navigation`() = runTest {
        val a13Route = Route(
            id = "valhalla-a13",
            geometry = listOf(heidiland, GeoPoint(46.993, 9.532), landquart),
            totalDistanceMeters = 6_400.0,
            estimatedDurationSeconds = 300L,
            steps = listOf(RouteStep(0.0, 6_400.0, ManeuverType.DEPART, "A13", "Take A13")),
            speedLimits = listOf(SpeedLimitSegment(0.0, 6_400.0, 120)),
        )
        val n13Detour = Route(
            id = "valhalla-n13",
            geometry = listOf(heidiland, GeoPoint(46.993, 9.548), landquart),
            totalDistanceMeters = 7_100.0,
            estimatedDurationSeconds = 480L,
            steps = listOf(RouteStep(0.0, 7_100.0, ManeuverType.DEPART, "13", "Take National 13")),
        )
        val h = createHarness(this, 1_798_309_000_000L) { req ->
            if (req.excludedLocations.isNotEmpty()) {
                RouteResult(n13Detour, source = RoutingEngineSource.ONLINE_VALHALLA)
            } else {
                RouteResult(a13Route, source = RoutingEngineSource.ONLINE_VALHALLA)
            }
        }
        try {
            // 1. Planning mode auto-bypass
            planTo(h, heidiland, landquart, "Landquart", this)
            assertEquals("valhalla-a13", h.controller.uiState.value.activeRoute?.id)

            h.traffic.routeIncidents.value = listOf(
                TrafficIncident(
                    id = "jam-a13-ski",
                    location = GeoPoint(46.993, 9.532),
                    geometry = listOf(
                        GeoPoint(47.002, 9.524),
                        GeoPoint(46.997, 9.528),
                        GeoPoint(46.993, 9.532),
                        GeoPoint(46.989, 9.536),
                        GeoPoint(46.984, 9.540),
                    ),
                    lengthMeters = 1_800.0,
                    delaySeconds = 840L, // +14 min
                    severity = TrafficSeverity.SEVERE,
                    description = "Heavy ski jam on A13",
                ),
            )
            awaitCondition(this) { h.controller.uiState.value.activeRoute?.id == "valhalla-n13" }

            assertEquals("valhalla-n13", h.controller.uiState.value.activeRoute?.id)
            assertTrue(h.controller.uiState.value.avoidedRouteSections.any { it.type == CorridorItemType.TRAFFIC && it.isAutoAvoided })
        } finally {
            h.scope.cancel()
        }
    }

    @Test
    fun `off-route escape onto national 13 preserves heading and excludes a13 severe jam`() = runTest {
        val a13Route = Route(
            id = "valhalla-a13-live",
            geometry = listOf(GeoPoint(47.018, 9.512), GeoPoint(46.968, 9.512)), // straight south ~5.56 km
            totalDistanceMeters = 5_560.0,
            estimatedDurationSeconds = 300L,
            steps = listOf(RouteStep(0.0, 5_560.0, ManeuverType.DEPART, "A13", "Drive south on A13")),
            speedLimits = listOf(SpeedLimitSegment(0.0, 5_560.0, 120)),
        )
        val h = createHarness(this, 1_798_309_000_000L) {
            RouteResult(a13Route, source = RoutingEngineSource.ONLINE_VALHALLA)
        }
        try {
            planTo(h, a13Route.geometry.first(), a13Route.geometry.last(), "Landquart", this)
            h.controller.startLiveNavigation()
            runCurrent()

            // Attach known severe jam ahead on A13 (at midpoint 46.993, 9.512)
            h.traffic.routeIncidents.value = listOf(
                TrafficIncident(
                    id = "jam-a13-mid",
                    location = GeoPoint(46.993, 9.512),
                    geometry = listOf(GeoPoint(46.993, 9.512)),
                    lengthMeters = 1_500.0,
                    delaySeconds = 900L,
                    severity = TrafficSeverity.SEVERE,
                    description = "Standstill A13",
                ),
            )
            runCurrent()

            val requestsBeforeOffRoute = h.routing.requests.size
            // Driver intentionally moves ~120 m east onto National 13, heading 165°, speed 16.7 m/s (60 km/h)
            val national13Pt = RouteGeometry.offsetPointMeters(GeoPoint(47.005, 9.512), northMeters = 0.0, eastMeters = 120.0)
            for (sec in 0..4) {
                h.gnss.emit(
                    FusedPosition(
                        location = national13Pt,
                        speedMps = 16.7,
                        bearingDegrees = 165.0,
                        accuracyMeters = 5.0,
                        confidence = 0.95,
                        source = PositionSource.GNSS,
                        timestampEpochMs = 1_798_309_000_000L + sec * 1_000L,
                    ),
                )
                runCurrent()
            }

            assertTrue(h.routing.requests.size > requestsBeforeOffRoute)
            val rerouteReq = h.routing.requests.last()
            assertNotNull(rerouteReq.originHeadingDegrees)
            assertEquals(165.0, rerouteReq.originHeadingDegrees!!, 0.5)
            assertTrue(rerouteReq.excludedLocations.isNotEmpty(), "Expected A13 jam to stay excluded on off-route reroute")
        } finally {
            h.scope.cancel()
        }
    }

    @Test
    fun `adjacent closures on same road merge into one cleaned chip with summed length`() = runTest {
        val h = createHarness(this, 1_798_309_000_000L) { req ->
            if (req.excludedLocations.isNotEmpty()) {
                RouteResult(routeWithJulierpass(), source = RoutingEngineSource.ONLINE_VALHALLA)
            } else {
                RouteResult(routeWithFluela(), source = RoutingEngineSource.ONLINE_VALHALLA)
            }
        }
        try {
            planTo(h, heidiland, zernez, "Zernez", this)
            h.traffic.routeIncidents.value = listOf(
                TrafficIncident(
                    id = "fluela-seg-1",
                    location = fluelaMid,
                    geometry = listOf(fluelaMid),
                    lengthMeters = 4_000.0,
                    delaySeconds = 1_200L,
                    severity = TrafficSeverity.CLOSED,
                    description = "Road Closed • Flüelapass",
                    categoryLabel = "Road Closed",
                ),
                TrafficIncident(
                    id = "fluela-seg-2",
                    location = fluelaMid,
                    geometry = listOf(fluelaMid),
                    lengthMeters = 6_000.0,
                    delaySeconds = 1_200L,
                    severity = TrafficSeverity.CLOSED,
                    description = "Road Closed: Flüelapass",
                    categoryLabel = "Road Closed",
                ),
            )
            runCurrent()
            advanceTimeBy(200L)
            runCurrent()

            val closures = h.controller.uiState.value.avoidedRouteSections.filter {
                it.isAutoAvoided && it.type == CorridorItemType.CLOSED_LANE
            }
            assertEquals(1, closures.size)
            assertEquals("Flüelapass", closures.single().label)
            assertEquals(10_000.0, closures.single().lengthMeters, 0.1)
        } finally {
            h.scope.cancel()
        }
    }

    @Test
    fun `two-finger 3d tilt during driving retains follow mode and persists across restart`() = runTest {
        val h = createHarness(this, 1_798_309_000_000L) {
            RouteResult(routeWithFluela(), source = RoutingEngineSource.ONLINE_VALHALLA)
        }
        val restartedScope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        try {
            planTo(h, heidiland, zernez, "Zernez", this)
            h.controller.startLiveNavigation()
            runCurrent()

            assertTrue(h.controller.uiState.value.isCameraFollowing)
            assertEquals(com.veyo.nav.domain.model.CameraMode.THREE_D, h.controller.uiState.value.cameraMode)

            // User drags 2 fingers down to tilt closer (less horizon) while driving in 3D
            h.controller.on3dTiltGestureChanged(44.0)
            runCurrent()

            assertEquals(44.0, h.controller.uiState.value.preferred3dTiltDegrees, 0.5)
            assertTrue(h.controller.uiState.value.isCameraFollowing)

            // Simulate app restart / reinstall reading the same persisted session file
            val restartedController = NavigationController(
                routingEngine = h.routing,
                styleProvider = DefaultMapStyleProvider(),
                sessionRepository = h.sessionRepo,
                poiRepository = FakePoiRepository(),
                offlinePackManager = InMemoryOfflinePackManager(),
                routingPackManager = InMemoryRoutingPackManager(),
                livePositioningEngine = h.gnss,
                crossingScheduleProvider = LocalCarTrainScheduleProvider(),
                trafficProvider = h.traffic,
                defaultTomTomApiKey = "test-key",
                corridorLandmarks = emptyList(),
                scope = restartedScope,
            )
            runCurrent()
            assertEquals(44.0, restartedController.uiState.value.preferred3dTiltDegrees, 0.5)
        } finally {
            restartedScope.cancel()
            h.scope.cancel()
        }
    }

    @Test
    fun `demo mode does not repeat spoken turn instruction between throttled evaluations`() = runTest {
        val h = createHarness(this, 1_798_309_000_000L) {
            RouteResult(routeWithFluela(), source = RoutingEngineSource.ONLINE_VALHALLA)
        }
        try {
            planTo(h, heidiland, zernez, "Zernez", this)
            h.controller.toggleDemoDrive()
            runCurrent()
            // Advance across multiple 16 ms demo ticks covering several 250 ms guidance evaluation windows
            advanceTimeBy(1_200L)
            runCurrent()

            val spokenTexts = h.events
                .filter { it.first == "TURN_SPEAK" }
                .mapNotNull { it.second["text"] as? String }
            // Each distinct instruction text must not spam repeatedly on skipped 16 ms demo frames
            val maxRepeats = spokenTexts.groupingBy { it }.eachCount().values.maxOrNull() ?: 0
            assertTrue(maxRepeats <= 1, "Expected at most 1 TURN_SPEAK per instruction text, got counts=$spokenTexts")
        } finally {
            h.scope.cancel()
        }
    }

    @Test
    fun `viewport idle throttles pan poi refetch while following active navigation`() = runTest {
        val poiQueryCount = java.util.concurrent.atomic.AtomicInteger(0)
        val countingPoiRepo = object : IPoiRepository {
            override suspend fun search(
                query: String,
                bounds: BoundingBox,
                categories: Set<PoiCategory>,
            ): List<Poi> {
                poiQueryCount.incrementAndGet()
                return emptyList()
            }

            override suspend fun resolveAccessPoint(poi: Poi, vehicleProfile: VehicleProfile): AccessPoint? = null
        }
        val nowMs = 1_798_309_000_000L
        val dispatcher = StandardTestDispatcher(testScheduler)
        val controllerScope = CoroutineScope(SupervisorJob() + dispatcher)
        val sessionRepo = FakeSessionRepository()
        val events = mutableListOf<Pair<String, Map<String, Any?>>>()
        val controller = NavigationController(
            routingEngine = FakeRoutingEngine { RouteResult(routeWithFluela(), source = RoutingEngineSource.ONLINE_VALHALLA) },
            styleProvider = DefaultMapStyleProvider(),
            sessionRepository = sessionRepo,
            poiRepository = countingPoiRepo,
            offlinePackManager = InMemoryOfflinePackManager(),
            routingPackManager = InMemoryRoutingPackManager(),
            livePositioningEngine = FakePositioningEngine(),
            crossingScheduleProvider = LocalCarTrainScheduleProvider(),
            trafficProvider = FakeTrafficProvider(),
            defaultTomTomApiKey = "test-key",
            corridorLandmarks = emptyList(),
            onLogEvent = { name, data -> events += name to data },
            clockMs = { nowMs },
            scope = controllerScope,
        )
        try {
            runCurrent()
            controller.updateLiveOrigin(heidiland)
            controller.onMapTapped(zernez)
            controller.routeToPendingTap()
            runCurrent()
            controller.startLiveNavigation()
            runCurrent()

            val box1 = BoundingBox(
                southWest = GeoPoint(heidiland.latitude - 0.02, heidiland.longitude - 0.02),
                northEast = GeoPoint(heidiland.latitude + 0.02, heidiland.longitude + 0.02),
            )
            val loadsBeforeBox1 = events.count { it.first == "POIS_LOADED" }
            controller.onMapViewportIdle(box1, zoom = 15.5)
            advanceTimeBy(700L)
            runCurrent()
            // Wait briefly for Dispatchers.IO inside refreshPanPois to publish POIS_LOADED
            var waited = 0
            while (events.count { it.first == "POIS_LOADED" } <= loadsBeforeBox1 && waited < 20) {
                Thread.sleep(10L)
                runCurrent()
                waited++
            }
            val afterFirstIdle = poiQueryCount.get()

            // Move 600 m north (< 3 km active-nav threshold) within 1 s (< 20 s cooldown)
            val box2 = BoundingBox(
                southWest = GeoPoint(heidiland.latitude + 0.0054 - 0.02, heidiland.longitude - 0.02),
                northEast = GeoPoint(heidiland.latitude + 0.0054 + 0.02, heidiland.longitude + 0.02),
            )
            controller.onMapViewportIdle(box2, zoom = 15.5)
            advanceTimeBy(700L)
            runCurrent()
            Thread.sleep(30L)
            runCurrent()

            assertEquals(afterFirstIdle, poiQueryCount.get())
        } finally {
            controllerScope.cancel()
        }
    }

    @Test
    fun `parking near intermediate waypoint heidiland auto-clears it and updates session`() = runTest {
        val origin = GeoPoint(46.979, 9.644) // Grüsch
        val stopHeidiland = heidiland
        val destHome = GeoPoint(47.376, 9.546) // Altstätten
        val route = Route(
            id = "valhalla-grusch-heidiland-home",
            geometry = listOf(origin, stopHeidiland, destHome),
            totalDistanceMeters = 58_000.0,
            estimatedDurationSeconds = 2_700L,
            steps = listOf(
                RouteStep(0.0, 12_000.0, ManeuverType.DEPART, "A13", "Drive to Heidiland"),
                RouteStep(12_000.0, 46_000.0, ManeuverType.STRAIGHT, "A13", "Continue toward Altstätten"),
            ),
        )
        val dayMs = ZonedDateTime.of(2026, 12, 27, 18, 29, 0, 0, zurich).toInstant().toEpochMilli()
        val h = createHarness(this, dayMs) {
            RouteResult(route, source = RoutingEngineSource.ONLINE_VALHALLA)
        }
        try {
            planTo(h, origin, destHome, "Home", this)
            h.controller.onMapTapped(stopHeidiland)
            h.controller.addPendingTapAsWaypoint()
            awaitCondition(this) { h.controller.uiState.value.intermediateWaypoints.size == 1 }

            h.controller.startLiveNavigation()
            runCurrent()
            assertEquals(1, h.controller.uiState.value.intermediateWaypoints.size)
            assertTrue(
                h.controller.uiState.value.allCorridorItems.any { it.type == CorridorItemType.WAYPOINT },
            )
            assertTrue(
                CorridorItemType.WAYPOINT in h.controller.uiState.value.effectiveEnabledCorridorTypes,
            )

            // Driver parks at Heidiland rest area (~80 m away, speed ~5 km/h)
            val parkedAtHeidiland = RouteGeometry.offsetPointMeters(stopHeidiland, northMeters = 80.0, eastMeters = 0.0)
            h.gnss.emit(
                FusedPosition(
                    location = parkedAtHeidiland,
                    speedMps = 1.4, // ~5 km/h
                    bearingDegrees = 0.0,
                    accuracyMeters = 6.0,
                    confidence = 1.0,
                    source = PositionSource.GNSS,
                    timestampEpochMs = h.getNowMs() + 1_000L,
                ),
            )
            awaitCondition(this) { h.controller.uiState.value.intermediateWaypoints.isEmpty() }

            assertTrue(h.controller.uiState.value.intermediateWaypoints.isEmpty())
            assertTrue(h.controller.uiState.value.intermediateWaypointLabels.isEmpty())
            assertTrue(h.controller.uiState.value.allCorridorItems.none { it.type == CorridorItemType.WAYPOINT })
            assertTrue(h.events.any { it.first == "WAYPOINT_CLEARED" })
        } finally {
            h.scope.cancel()
        }
    }

    @Test
    fun `multipath spike jump during live navigation is rejected without jumping or rerouting`() = runTest {
        val origin = GeoPoint(47.2000, 9.5500)
        val dest = RouteGeometry.offsetPointMeters(origin, northMeters = 2_000.0, eastMeters = 0.0)
        val route = Route(
            id = "valhalla-spike-test",
            geometry = (0..20).map { i ->
                RouteGeometry.offsetPointMeters(origin, northMeters = i * 100.0, eastMeters = 0.0)
            },
            totalDistanceMeters = 2_000.0,
            estimatedDurationSeconds = 120L,
            steps = listOf(RouteStep(0.0, 2_000.0, ManeuverType.DEPART, "A13", "Go north")),
        )
        val dayMs = ZonedDateTime.of(2026, 12, 28, 9, 0, 0, 0, zurich).toInstant().toEpochMilli()
        val h = createHarness(this, dayMs) {
            RouteResult(route, source = RoutingEngineSource.ONLINE_VALHALLA)
        }
        try {
            planTo(h, origin, dest, "Dest", this)
            h.controller.startLiveNavigation()
            runCurrent()
            val routesBefore = h.routing.requests.size

            // Clean fix on route
            val clean = RouteGeometry.offsetPointMeters(origin, northMeters = 200.0, eastMeters = 2.0)
            h.gnss.emit(FusedPosition(clean, 25.0, 0.0, 5.0, 1.0, PositionSource.GNSS, h.getNowMs() + 1_000L))
            runCurrent()
            val progressBefore = h.controller.uiState.value.demoProgressMeters

            // Single multipath cliff reflection spike 200 m east in 1 s
            val spike = RouteGeometry.offsetPointMeters(origin, northMeters = 220.0, eastMeters = 200.0)
            h.gnss.emit(FusedPosition(spike, 25.0, 0.0, 12.0, 0.8, PositionSource.GNSS, h.getNowMs() + 2_000L))
            runCurrent()

            assertTrue(h.events.any { it.first == "GNSS_OUTLIER_REJECTED" })
            assertEquals(routesBefore, h.routing.requests.size)
            assertEquals(progressBefore, h.controller.uiState.value.demoProgressMeters, 25.0)
        } finally {
            h.scope.cancel()
        }
    }

    @Test
    fun `wrong motorway exit heading divergence triggers fast reroute with forward-projected origin`() = runTest {
        val origin = GeoPoint(47.2000, 9.5500)
        val dest = RouteGeometry.offsetPointMeters(origin, northMeters = 2_000.0, eastMeters = 0.0)
        val route = Route(
            id = "valhalla-exit-test",
            geometry = (0..20).map { i ->
                RouteGeometry.offsetPointMeters(origin, northMeters = i * 100.0, eastMeters = 0.0)
            },
            totalDistanceMeters = 2_000.0,
            estimatedDurationSeconds = 120L,
            steps = listOf(RouteStep(0.0, 2_000.0, ManeuverType.DEPART, "A13", "Stay on A13")),
        )
        val dayMs = ZonedDateTime.of(2026, 12, 28, 9, 5, 0, 0, zurich).toInstant().toEpochMilli()
        val h = createHarness(this, dayMs) {
            RouteResult(route, source = RoutingEngineSource.ONLINE_VALHALLA)
        }
        try {
            planTo(h, origin, dest, "Dest", this)
            h.controller.startLiveNavigation()
            runCurrent()
            val routesBefore = h.routing.requests.size

            val t0 = h.getNowMs()
            val exit1 = RouteGeometry.offsetPointMeters(origin, northMeters = 500.0, eastMeters = 28.0)
            val exit2 = RouteGeometry.offsetPointMeters(origin, northMeters = 515.0, eastMeters = 36.0)
            val exit3 = RouteGeometry.offsetPointMeters(origin, northMeters = 530.0, eastMeters = 44.0)
            h.gnss.emit(FusedPosition(exit1, 20.0, 55.0, 5.0, 1.0, PositionSource.GNSS, t0 + 1_000L))
            runCurrent()
            h.gnss.emit(FusedPosition(exit2, 20.0, 55.0, 5.0, 1.0, PositionSource.GNSS, t0 + 2_000L))
            runCurrent()
            h.gnss.emit(FusedPosition(exit3, 20.0, 55.0, 5.0, 1.0, PositionSource.GNSS, t0 + 3_000L))
            awaitCondition(this) { h.routing.requests.size > routesBefore }

            assertTrue(h.events.any { it.first == "OFF_ROUTE" })
            assertTrue(h.events.any { it.first == "REROUTE_ORIGIN_LEAD" })
            val rerouteReq = h.routing.requests.last()
            val distAhead = RouteGeometry.distanceMeters(exit3, rerouteReq.waypoints.first().location)
            assertTrue(distAhead > 35.0 && distAhead < 75.0, "Expected forward-projected origin, got ${distAhead}m")
        } finally {
            h.scope.cancel()
        }
    }
}
