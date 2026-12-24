# Veyo — Architecture & Milestones

## 1. Vision & Scope
**Veyo** is a paved-road-only European navigation app built for Android (targeting Pixel 8 Pro hardware) to replace TomTom and Google Maps for both regular car (`auto`) and campervan touring (e.g., 6.2m length, 2.5m height, 3.5t). No off-road/overland routing.

## 2. Core Design Principles
- **TDD & SOLID:** Pure domain logic in `:domain` with zero Android SDK imports. Every adapter sits behind an explicit interface (Ports & Adapters).
- **Hybrid Open-Source Strategy:** Build the app shell, HUD, policy engine, guidance arbiter, corridor timeline, and POI-entrance resolver from scratch; integrate proven engines (MapLibre Native, Valhalla/pre-cut tiles, SQLite/R-tree) behind interfaces.
- **Data-Driven Policies:** Vehicle dimensions/constraints and country tax rules (vignettes, tolls, tunnels, ferries) are data tables, never hardcoded flags.
- **Empirical Tuning:** Phrasing, cost penalties, and dead-reckoning confidence are built to be tuned iteratively from real drives.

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
- **M1 — Open Map & Click-to-Route:** MapLibre 2D view, minimal icon bar (Route, Guidance, Traffic, Vehicle Profile, Settings), tap-to-set destination, mocked/pluggable A→B polyline + turn list.
- **M2 — Offline Packs & Search:** Regional pack manager (downloadable chunks), offline/online POI search (campings, restaurants, parkings, city centers).
- **M3 — Guidance & Tunnel Dead Reckoning:** `GuidanceArbiter` + TTS, synthetic GPS-dropout test harness, IMU/map-matched dead reckoning, off-route re-routing.
- **M4 — Camper Profiles, Alternatives & Corridor Rail:** `VehicleProfile` + `JurisdictionRuleSet`, 1–2 alternatives, right-hand lookahead corridor timeline.
- **M5 — 3D/Terrain, Live Traffic & Polish:** DEM terrain toggle, pan-to-show configurable POIs, route inclination profile, country borders, weather overlay, `AccessPoint` parking resolution.

## 6. Model Workflow (Antigravity)
- **Gemini Neon:** Architecture, M0 setup, multi-file refactors, JNI/NDK wiring.
- **Gemini Helium:** Fast single-module implementations, UI components, unit tests.
- **Gemini Carbon:** Async audits, dead-reckoning/cost-matrix edge cases, unsticking complex bugs.

## 7. Open Questions (Resolve Before M2/M4)
- Offline storage budget on Pixel 8 Pro for Western Europe / DACH / Nordics / Balkans + DEM terrain.
- Tile-baking pipeline location (local Linux/WSL script vs. small cloud VM/CI).
- Exact toll/vignette default behavior (hard avoid vs. soft penalty vs. cost-delta warning).
- Future Android Auto projection support.