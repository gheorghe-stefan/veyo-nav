# Veyo (`veyo-nav`)

Paved-road European navigation app for modern Android devices (**Car & Campervan**), with Android Auto projection.

Current version: **`2.2.0`** (`versionCode = 220`).

See [ARCHITECTURE_AND_MILESTONES.md](ARCHITECTURE_AND_MILESTONES.md) for the full architecture and milestone roadmap, and [docs/MILESTONE_POSITIONING.md](docs/MILESTONE_POSITIONING.md) for the positioning & map-matching milestone details.

## Key Features (v1.0.0)

- **Hybrid Valhalla Routing (Online & Multi-Pack Offline):** Online Valhalla routing with seamless fallback to 12 downloadable regional offline `.tar` routing packs (`MultiPackRoutingPlanner`) built automatically via GitHub Actions.
- **Android Auto Projection:** `androidx.car.app` integration (`VeyoCarAppService`, `VeyoCarSession`, `VeyoCarSurfaceRenderer`) sharing live navigation state with the phone app.
- **2D/3D MapLibre Native Rendering:** Vector maps with Day/Night/Auto themes, optional Terrarium DEM hillshade terrain (cached persistently offline), Horizon LOD FPS guard, 2-finger tilt gesture (persisted), thicker routes/roads, and Set 3 Minimalist Neon HUD styling.
- **Screen-Locked Zero-Jitter Vehicle Arrow:** Cached native Compose cursor pinned to the camera anchor pixel during follow mode (eliminating async GeoJSON worker-thread bobbing) with automatic gray `?` dead-reckoning mode inside tunnels.
- **TomTom-Style Vertical Route Bar:** Continuous log-compressed route track, car arrow riding directly on the vertical spine, quantized distances, strict on-route traffic/hazards (`OnRouteTrafficMatcher`), amber numbered waypoint pins, directional border crossing icons, and colored stretch bars for tunnels, tolls, ferries, car trains, and traffic.
- **Positioning & Map-Matching Milestone (M6):** Windowed heading-weighted map matching, accuracy- & heading-aware off-route detection with forward-projected reroute origin, multipath spike filter, `0.45 s` pipeline latency compensation, orientation-independent IMU-aware tunnel dead reckoning, circular bearing stabilization, and GNSS satellite-lock gate.
- **Smart Waypoint Lifecycle & ETA Box:** Auto-clears intermediate waypoints on pass-through (`50 m`), stop/park (`< 20 km/h` within `120 m`), or approach-and-depart (`250 m → 400 m`). Tap-to-cycle ETA box switches between Next Stop and Final Destination, reverting automatically once waypoints are passed.
- **Car & Camper Profiles, Tolls & Car Trains:** Vehicle dimensions/weight, general vignette single-entry summaries, per-country toll overrides, Swiss OpenData car-train schedule awareness (e.g. Vereina), and live TomTom traffic/hazards.
- **Clipboard JSON Settings Transfer:** Export/Import all local settings (car/camper profiles, TomTom & MapTiler API keys, vignettes, POIs, Route Bar preferences, Saved Places with duplicate-aware merge) via **Settings → Services & Diagnostics** without touching downloaded offline binary data.
- **Crash-Resilient Recovery & Telemetry:** Atomic session persistence (`ISessionRepository`), Foreground Service live notification, and structured JSONL drive telemetry logging.

## Module Layout

| Module | Plugin / Runtime | Responsibility |
| --- | --- | --- |
| `:domain` | Pure Kotlin / JVM | Immutable models, Ports (`IRoutingEngine`, `IMapStyleProvider`, `IPositioningEngine`, `IGuidanceArbiter`, `ITrafficProvider`, `IPoiRepository`, `ICrossingScheduleProvider`, `ISessionRepository`), and pure algorithms (`RouteGeometry`, `RouteMotionSmoother`, `OffRouteDetector`, `GnssOutlierFilter`, `GnssFixAcceptancePolicy`, `ImuTunnelMotionClassifier`, `BearingStabilizer`, `OnRouteTrafficMatcher`, `WaypointProgressTracker`, `CorridorTimelineBuilder`, `RouteBarPresentationPolicy`, `HorizonLodController`). **Zero Android SDK imports.** |
| `:data` | Kotlin / JVM | Valhalla online/offline routing transports, TomTom Traffic/Search/Geocoding providers, Open-Meteo weather, Swiss OpenData crossing schedules, MapLibre style chains, `SettingsBackupCodec` (JSON clipboard transfer with Saved Places merge), and `SimulatedPositioningEngine`. |
| `:app` | Android Application (Jetpack Compose) | `NavigationController` + decoupled 60 Hz `VehicleMotionFrame` StateFlow, `MapLibreCanvas` + `MapLibreBitmaps`, Set 3 HUD (`VeyoNavigationScreen`, `PanelsOverlay`, `RouteBarAndGlyphs`), `SettingsFlowPanel`, Android Auto projection, `AndroidGnssPositioningEngine`, `AndroidImuMotionTracker`, offline pack download managers, TTS voice guidance, and drive telemetry logger. |

## Local Configuration (`local.properties`)

Create/update `local.properties` in the repo root (gitignored; never commit API keys or keystores):

```properties
sdk.dir=C:\\path\\to\\AndroidSDK

# Optional live API keys (baked into local builds only; CI releases stay key-free)
veyo.maptiler.apiKey=YOUR_MAPTILER_KEY
veyo.tomtom.apiKey=YOUR_TOMTOM_KEY

# Optional persistent signing keystore (shared across debug & release for in-place upgrades)
veyo.keystore.path=C:/work/veyo-release.jks
veyo.keystore.password=YOUR_KEYSTORE_PASSWORD
veyo.key.alias=veyo
veyo.key.password=YOUR_KEY_PASSWORD
```

## Running Tests & Building

From the repository root (JDK 17 required):

```powershell
# All unit tests + debug APK (Windows PowerShell)
.\gradlew.bat :domain:test :data:test :app:testDebugUnitTest :app:assembleDebug

# Domain & Data JVM tests only
.\gradlew.bat :domain:test :data:test

# Verify zero Android dependencies in :domain
.\gradlew.bat :domain:dependencies --configuration compileClasspath
```

## CI/CD Workflows

| Workflow | Trigger | Purpose |
| --- | --- | --- |
| [`.github/workflows/release-apk.yml`](.github/workflows/release-apk.yml) | Semver tag push (e.g. `1.0.0`) or `workflow_dispatch` | Runs full tests, builds a clean key-free APK (signed with `VEYO_KEYSTORE_*` secrets when configured), computes SHA-256, and publishes the GitHub Release asset. |
| [`.github/workflows/build-valhalla-tiles.yml`](.github/workflows/build-valhalla-tiles.yml) | `workflow_dispatch` | Downloads Geofabrik OSM extracts, builds car-drivable Valhalla routing `.tar` packs, and publishes them to the `routing-tiles-v1` GitHub Release. |

### GitHub Secrets for Persistent Release Signing
To allow GitHub Release APKs to upgrade in-place without uninstalling offline data, add these secrets under **Settings → Secrets and variables → Actions**:
- `VEYO_KEYSTORE_BASE64`
- `VEYO_KEYSTORE_PASSWORD`
- `VEYO_KEY_ALIAS`
- `VEYO_KEY_PASSWORD`
