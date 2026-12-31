# Veyo — Architecture & Milestones

## 1. Vision & Scope
**Veyo** is a paved-road-only European navigation app built for modern Android devices to replace TomTom and Google Maps for both regular car (`auto`) and campervan touring (e.g., 6.2 m length, 2.5 m height, 3.5 t). No off-road/overland routing.

Current release: **`2.2.9`** (`versionCode = 229`).

## 2. Core Design Principles
- **TDD & SOLID:** Pure domain logic in `:domain` with zero Android SDK imports. Every external adapter sits behind an explicit interface (Ports & Adapters). Non-trivial domain logic is developed test-first (RED → GREEN).
- **Hybrid Open-Source Strategy:** Custom Compose HUD, policy engine, guidance arbiter, corridor timeline, positioning/map-matching math, and POI-entrance resolver integrated with proven engines (MapLibre Native, Valhalla online/mobile tiles, TomTom Search/Traffic).
- **Data-Driven Policies:** Vehicle dimensions/constraints, country tax/vignette rules, traffic hazard classifications, and LOD thresholds are data tables — never hardcoded flags.
- **Empirical Tuning:** Phrasing, traffic detour penalties, dead-reckoning confidence, and Horizon LOD thresholds are tuned directly from real-world JSONL drive telemetry logs.
- **Stability, Fallbacks & Crash Recovery:** Every external dependency (map provider, routing engine, GNSS, traffic) has explicit fallback layers. Active navigation state (`NavigationSessionSnapshot`) is persisted atomically on every meaningful transition via `ISessionRepository` for automatic zero-replan recovery after any crash or OS process kill.
- **Performance First (Decoupled 60 Hz Motion):** High-frequency vehicle position updates flow through a separate `VehicleMotionFrame` `StateFlow` rather than `NavigationUiState`, keeping Compose HUD recompositions near zero while driving. Active camera-follow uses a screen-locked cached Compose cursor to eliminate async GeoJSON worker-thread jitter.
- **Android Auto Ready & Active:** All navigation, map, and route state lives in pure Kotlin state holders decoupled from Compose / `Activity`, powering both the phone UI and Android Auto projection (`VeyoCarAppService`).

## 3. Tech Stack (v1.0.0)
- **App / UI Layer:** Kotlin, Jetpack Compose, Material 3, Coroutines / Flow, Set 3 Minimalist Neon HUD.
- **Domain Core:** Pure Kotlin (JVM) + JUnit 5.
- **Dead-Reckoning Kinematics:** Pure Kotlin (`DefaultDeadReckoningKinematics` with IMU yaw/accel integration via `AndroidImuMotionTracker`).
- **Map Rendering (2D/3D + Terrain):** MapLibre Native (`11.13.5`) with Terrarium DEM hillshade (256 MB persistent ambient cache), optional 3D buildings, and `HorizonLodController` FPS guard.
- **Routing & Crossing Schedules:** Hybrid Valhalla (`HybridValhallaRoutingEngine`: online Valhalla with automatic fallback to 12 downloadable regional offline `.tar` packs stitched via `MultiPackRoutingPlanner`) + `SwissOpenDataCrossingScheduleProvider` for car-train schedules (e.g. Vereina).
- **Traffic & POIs:** TomTom Traffic Incident Details v5 + TomTom Search/Reverse Geocoding with Nominatim fallback and offline POI JSON cache.
- **Positioning & Sensor Fusion:** `AndroidGnssPositioningEngine` (`FUSED_PROVIDER` + `GPS_PROVIDER` + `GnssStatus` satellite-lock gate) + `AndroidImuMotionTracker` (`TYPE_LINEAR_ACCELERATION` + `TYPE_GYROSCOPE`) + pure-Kotlin `RouteMotionSmoother`, `OffRouteDetector`, `GnssOutlierFilter`, `BearingStabilizer`, and `WaypointProgressTracker`.
- **Voice Guidance:** Android `TextToSpeech` driven by `DefaultGuidanceArbiter` (queue, cooldown, merge rules, and intermediate-waypoint instruction rewriting).
- **Settings Backup & Transfer:** `SettingsBackupCodec` (`veyo-settings-v1` JSON via clipboard, including API keys and duplicate-aware Saved Places merge).

## 4. Key Domain Components
- **`VehicleProfile` & `JurisdictionRuleSet`:** `CAR` vs. `CAMPER` (height, width, length, weight, max speed, ferry preference) + per-country vignette/toll overrides (general vignettes shown once with green/amber state).
- **`CorridorTimelineBuilder` & `RouteBarPresentationPolicy`:** Continuous log-compressed vertical Route Bar track with quantized distances, right-side triangle callouts for point POIs/waypoints, spine-colored bars for stretches, immediate pass-exit disappearance, and car arrow directly on the spine.
- **`OnRouteTrafficMatcher`:** Strict route-matching filter keeping off-route incidents visible on the map while only projecting truly on-route incidents (`<= 25 m` point cross-track; `>= 70%` vertices within `35 m` and bearing aligned `<= 45°` for stretches) onto the Route Bar.
- **`WaypointProgressTracker`:** Auto-clears intermediate stops on pass-through (`50 m`), parking/stop (`< 20 km/h` within `120 m`), or approach-and-depart (`250 m → 400 m`).
- **`HorizonLodController`:** Dynamic base-layer declutter (spaced road shields A2, POI declutter) and aggressive FPS-reactive LOD tiers to keep driving fluid across wide 3D horizons.
- **Positioning Suite (M6):** See [docs/MILESTONE_POSITIONING.md](docs/MILESTONE_POSITIONING.md) for windowed heading-weighted matching, accuracy/heading-aware off-route triggering, forward-projected reroute origins, multipath spike rejection, latency lead, IMU-aware tunnel dead reckoning, and circular bearing stabilization.

## 5. Milestones
- **M0 — Skeleton & Contracts ✅:** Multi-module Gradle setup, strict SOLID interfaces in `:domain`, JUnit 5 harness (the initial `:native-core` C++ stub was later removed in favor of pure Kotlin kinematics).
- **M1 — Open Map, Click-to-Route & Demo Drive ✅:** MapLibre 2D view, `IMapStyleProvider` (Day/Night/Auto, MapTiler + OpenFreeMap fallback), tap-to-route, atomic `ISessionRepository`, `SimulatedPositioningEngine`, speed & speed-limit HUD.
- **M2 — Offline Packs & Search ✅:** Regional map & Valhalla routing `.tar` pack managers, GitHub Actions tile-baking pipeline, online/offline POI search + Saved Places.
- **M3 — Guidance & Tunnel Dead Reckoning ✅:** `GuidanceArbiter` + TTS, smooth tunnel dead reckoning, gray `?` DR cursor + `No GPS • DR` pill, auto-dismiss transient GPS lost/regained banners, off-route rerouting.
- **M4 — Camper Profiles, Alternatives & Corridor Rail ✅:** Car/Camper profiles, route alternatives, country vignettes & per-section avoids, car-train schedules, TomTom-style vertical Route Bar with Set 3 Minimalist Neon icons.
- **M5 — 3D/Terrain, Live Traffic & Polish (v1.0.0) ✅:** Terrarium DEM hillshade toggle, 2-finger persisted 3D tilt, Horizon LOD FPS guard, strict on-route traffic filtering, smart waypoint auto-clear & numbered amber pin, tap-to-cycle waypoint/destination ETA box, rounded turn distances, clipboard JSON settings backup/merge, screen-locked zero-jitter car arrow, and automated GitHub Release APK workflow.
- **M6 — Positioning & Map-Matching Improvements (v1.0.0) ✅:** Dedicated positioning upgrades documented in [docs/MILESTONE_POSITIONING.md](docs/MILESTONE_POSITIONING.md).
- **M7 — Android Auto & Multi-Pack Offline (In Progress):**
  - Android Auto projection (`androidx.car.app:app:1.4.0`, `VeyoCarAppService`, surface renderer, navigation & places screens) ✅
  - 12-pack European offline Valhalla routing with multi-pack leg stitching (`MultiPackRoutingPlanner`) ✅
  - Automated routing pack update notifications & persistent release signing keystore rollout across all devices (pending).

## 6. Model Workflow (Antigravity)
- **Gemini Neon:** Architecture, multi-file refactors, planning, release engineering.
- **Gemini Helium:** Fast single-module implementations, UI components, unit tests.
- **Gemini Carbon:** Async audits, dead-reckoning/cost-matrix edge cases, unsticking complex bugs.

## 7. Resolved Decisions
- **Map Provider Abstraction & Themes:** `IMapStyleProvider` with Day/Night/Auto themes and fallback chain: Offline packs (when offline) → MapTiler (primary online, optional API key) → OpenFreeMap (free online fallback) → MapLibre local cache.
- **Default Origin:** Live GPS with fallback to `47.386051, 9.517826` (St. Gallen Rhine Valley).
- **Toll & Vignette Behavior:** General-vignette countries (e.g. CH, AT) appear **once** in route summary (green if marked owned/warned, amber otherwise) and trigger once at highway entry; per-road tolls (e.g. FR, IT) show per contiguous stretch.
- **Offline Storage & Tile Pipeline:** Regional Valhalla `.tar` packs built via GitHub Actions (`build-valhalla-tiles.yml`) and downloaded on-device over Wi-Fi; Terrarium DEM terrain cached persistently (256 MB) so Alpine relief stays available offline.
- **Settings Transfer:** Clipboard JSON (`SettingsBackupCodec`, `veyo-settings-v1`) including API keys and duplicate-aware Saved Places merge (`id`, `<= 35 m` coords, or same name `<= 150 m`), never touching binary offline packs.
- **Release Signing:** Shared keystore config via env vars (GitHub Actions Secrets) or `local.properties` (local PC) applied to both `debug` and `release` build types so future updates install in-place without losing offline data.
- **Crash-Resilient Session Persistence:** Atomic immediate persistence via `ISessionRepository` for automatic zero-replan recovery on restart.
