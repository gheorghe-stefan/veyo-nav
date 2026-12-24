# Veyo — Architecture & Milestones

## 1. Vision & Scope
**Veyo** is a paved-road-only European navigation app built for Android (targeting Pixel 8 Pro hardware) to replace TomTom and Google Maps for both regular car (`auto`) and campervan touring (e.g., 6.2m length, 2.5m height, 3.5t). No off-road/overland routing.

## 2. Core Design Principles
- **TDD & SOLID:** Pure domain logic in `:domain` with zero Android SDK imports. Every adapter sits behind an explicit interface (Ports & Adapters).
- **Hybrid Open-Source Strategy:** Build the app shell, HUD, policy engine, guidance arbiter, corridor timeline, and POI-entrance resolver from scratch; integrate proven engines (MapLibre Native, Valhalla/pre-cut tiles, SQLite/R-tree) behind interfaces.
- **Data-Driven Policies:** Vehicle dimensions/constraints and country tax rules (vignettes, tolls, tunnels, ferries) are data tables, never hardcoded flags.
- **Empirical Tuning:** Phrasing, cost penalties, and dead-reckoning confidence are built to be tuned iteratively from real drives.
- **Stability, Fallbacks & Crash Recovery:** Every external dependency (map provider, GPS, traffic, native core) has explicit fallback layers. Active navigation state (`NavigationSessionSnapshot`: active route, waypoints, vehicle profile, guidance state, map theme/provider) is persisted **atomically on every state transition** via `ISessionRepository` so that after any crash or OS process kill, Veyo automatically resumes the active route on restart without manual replanning while driving.
- **Android Auto Ready:** All navigation, map, and route state lives in pure Kotlin state holders decoupled from Jetpack Compose / `Activity`, enabling a future `:car-app` (`androidx.car.app`) module using `NavigationTemplate` + `SurfaceCallback` without refactoring.

## 3. Target Tech Stack
- **App / UI Layer:** Kotlin, Jetpack Compose, Coroutines/Flow.
- **Domain Core:** Pure Kotlin (JVM) + JUnit5/Kotest.
- **Native Engine Boundary:** C++17/20 via CMake / Android NDK (JNI) for routing adapters, map-matching, and dead reckoning.
- **Map Rendering (2D/3D + Terrain):** MapLibre Native (vector tiles + optional DEM terrain).
- **Routing & Guidance:** Pluggable `IRoutingEngine` (target: Valhalla prebuilt regional tilesets for offline long-haul + camper profiles, optional server assist later).
- **Offline Storage & Search:** SQLite / Room + spatial indexing (R-tree / Spatialite) for regional packs, campsites, parking, city centers, and separate `AccessPoint` (parking/entrance) coordinates.
- **Positioning:** `FusedLocationProviderClient` + GNSS/IMU sensor fusion + map-matched dead reckoning for tunnels and narrow valleys.
- **Voice Guidance:** Android `TextToSpeech` driven by a `GuidanceArbiter` (queue, cooldown, merge rules).
- **Traffic:** Pluggable `ITrafficProvider` (national DATEX II feeds / commercial APIs as optional overlays).

## 4. Key Domain Concepts
- **VehicleProfile:** `car` vs. `camper` (height, width, length, weight, max speed, ferry preference).
- **JurisdictionRuleSet:** Vignettes, distance tolls, tunnel tolls, special tax roads (configurable: avoid / penalize / warn with cost delta).
- **POI vs. AccessPoint:** Navigate to a mall/campsite's usable parking lot or entrance gate rather than its building centroid.
- **TomTom-Style Right Corridor Rail:** Lookahead vertical timeline ordered by projected distance along the active route (`s` in meters) within a configurable threshold—showing country borders, tolls, tunnels, parking/rest areas, and traffic.
- **Long-Haul Routing (1,500–3,000 km):** Corridor legs and checkpoint waypoints (e.g., Switzerland–Romania, Switzerland–Norway) with 1–2 alternatives.

## 5. Milestones
- **M0 — Skeleton & Contracts:** Multi-module Gradle + CMake NDK setup, strict SOLID interfaces in `:domain`, JUnit5 test harness, CI-ready build.
- **M1 — Open Map, Click-to-Route & Demo Drive:** MapLibre 2D view with `IMapStyleProvider` (Day/Night themes, MapTiler + OpenFreeMap fallback), minimal icon bar (Route, Guidance, Traffic, Vehicle Profile, Settings), tap-to-set destination, mocked/pluggable A→B polyline + turn list, atomic `ISessionRepository` crash-recovery persistence, **Demo Drive simulator** (`SimulatedPositioningEngine` playing along the route at segment speed limit with play/pause + speed multiplier), and **current speed / local speed limit HUD**.
- **M2 — Offline Packs & Search:** Regional pack manager (downloadable chunks), offline/online POI search (campings, restaurants, parkings, city centers).
- **M3 — Guidance & Tunnel Dead Reckoning:** `GuidanceArbiter` + TTS, synthetic GPS-dropout test harness, IMU/map-matched dead reckoning, off-route re-routing.
- **M4 — Camper Profiles, Alternatives & Corridor Rail:** `VehicleProfile` + `JurisdictionRuleSet`, 1–2 alternatives, right-hand lookahead corridor timeline.
- **M5 — 3D/Terrain, Live Traffic & Polish:** DEM terrain toggle, pan-to-show configurable POIs, route inclination profile, country borders, weather overlay, `AccessPoint` parking resolution.

## 6. Model Workflow (Antigravity)
- **Gemini Neon:** Architecture, M0 setup, multi-file refactors, JNI/NDK wiring.
- **Gemini Helium:** Fast single-module implementations, UI components, unit tests.
- **Gemini Carbon:** Async audits, dead-reckoning/cost-matrix edge cases, unsticking complex bugs.

## 7. Resolved Decisions & Remaining Open Questions
- **Map Provider Abstraction & Themes (Resolved):** Generic `IMapStyleProvider` supporting Day/Night/Auto themes and fallback chain: Offline `.pmtiles` packs (M2) → MapTiler (primary online, optional API key) → OpenFreeMap (free online fallback) → MapLibre local SQLite tile cache.
- **Default Origin (Resolved):** Live Pixel 8 Pro GPS with fallback to `47.386051, 9.517826` (St. Gallen Rhine Valley).
- **Offline Storage Budget (Resolved):** ~50 GB available on Pixel 8 Pro (sufficient for full-Europe offline `.pmtiles`, Valhalla routing tiles, 30m DEM terrain, and POI/AccessPoint DB).
- **Tile-Baking Pipeline (Resolved):** Occasional offline build step (local PC/WSL or temporary VM) producing static regional packs transferred to the phone on Wi-Fi/USB; zero internet required while driving.
- **Android Auto Projection (Resolved):** On the roadmap; keep UI state holders decoupled from Compose for `androidx.car.app` templates.
- **Crash-Resilient Session Persistence (Resolved):** Atomic immediate persistence of active route, waypoints, guidance state, and settings via `ISessionRepository` for automatic zero-replan recovery on restart.
- **Open Before M4:** Exact toll/vignette default behavior (hard avoid vs. soft penalty vs. cost-delta warning).