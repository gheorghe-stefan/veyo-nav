# Milestone: Positioning & Map-Matching Improvements

This milestone upgrades Veyo's positioning pipeline from raw lat/lon snapping to dedicated navigation-engine behavior across pure `:domain` math (TDD-verified) and Android hardware sensor fusion.

## Components

1. **Windowed + Heading-Weighted Map Matching** (`RouteGeometry.projectOntoRouteWindowed`)
   - Searches a local window `[hint - 40 m, hint + v*dt + 200 m]` around the last known progress `s`.
   - Scores candidates by `crossTrackMeters + headingPenalty` to prevent snap-jumps on cloverleafs, motorway service loops (e.g. Heidiland), and tight Alpine hairpins.
   - Falls back cleanly to global `projectOntoRoute` if no local candidate lies within `60 m`.

2. **Accuracy- & Heading-Aware Off-Route Triggering** (`OffRouteDetector` + `RouteGeometry.forwardProjectMeters`)
   - Discounts cross-track error by `min(accuracyMeters * 0.45, 25 m)` to prevent false reroutes in urban canyons.
   - Fast-triggers reroute in `~1.8 s` when taking a wrong motorway exit / Y-fork (`>= 45°` heading divergence, `>= 22 m` effective cross-track, growing lateral error).
   - Forward-projects reroute origin by `min(speed * 2.5 s, 65 m)` along the heading so the recalculated route starts ahead of the bumper.

3. **Multipath Spike Filter & Latency Compensation** (`GnssOutlierFilter` + `RouteMotionSmoother`)
   - Rejects single-fix teleport spikes (`> 60 m` jump at `> 70 m/s`) and very poor accuracy fixes (`> 65 m`) while auto-recovering if two consecutive fixes agree within `45 m`.
   - Preserves true hardware `Location.time` in `AndroidGnssPositioningEngine` and applies `0.45 s` pipeline latency lead on snapped high-speed positions (capped at `0.90 s` total lead). Arrival detection stays strictly on raw `proj.alongTrackMeters`.

4. **IMU-Aware Tunnel Dead Reckoning** (`ImuTunnelMotionClassifier` + `AndroidImuMotionTracker`)
   - Uses orientation-independent `TYPE_LINEAR_ACCELERATION` RMS and `TYPE_GYROSCOPE` magnitude (`SENSOR_DELAY_GAME`, zero per-event allocations).
   - Detects sustained stops (`>= 2.0 s` quiet) inside tunnel traffic jams and smoothly decelerates tunnel dead reckoning to `0 m/s`; resumes cleanly when road vibration returns (`>= 0.8 s`).

5. **Circular Bearing Stabilization & Low-Speed Hold** (`BearingStabilizer`)
   - Smooths GNSS headings across the `355° -> 5°` wraparound cleanly.
   - Holds the last clean heading when stopped (`< 1.4 m/s`) and supports optional gyro yaw integration when crawling.

6. **GNSS Satellite-Lock Gate & Screen-Locked Cursor** (`GnssFixAcceptancePolicy` + `MapLibreCanvas`)
   - Rejects synthetic `FUSED_PROVIDER` estimates when `usedSatellites == 0` or `GPS_PROVIDER` is silent for `> 2.5 s`, ensuring real tunnels reliably enter `DEAD_RECKONING` with the gray `?` cursor, `No GPS • DR` pill, and auto-dismiss `"GPS lost — Dead Reckoning"` / `"GPS signal regained"` banners.
   - During camera-follow mode, renders the car arrow as a screen-locked cached Compose overlay at the exact camera anchor pixel to eliminate async `GeoJsonSource.setGeoJson()` bobbing.

See also [ARCHITECTURE_AND_MILESTONES.md](../ARCHITECTURE_AND_MILESTONES.md).

## Verification
- Domain unit tests:
  - `WindowedMapMatcherTest`
  - `GnssOutlierFilterTest`
  - `OffRouteDetectorTest`
  - `ImuTunnelMotionClassifierTest`
  - `BearingStabilizerTest`
  - `RouteMotionSmootherTest` (latency lead + IMU-stopped tunnel DR)
- E2E scenario tests in `NavigationControllerScenarioTest`:
  - Multipath spike rejection without jumping or false rerouting
  - Wrong-exit heading-divergence fast reroute with forward-projected origin
