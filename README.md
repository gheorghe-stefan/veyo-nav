# Veyo (`veyo-nav`)

Paved-road European navigation app for Android (car & campervan), targeting Pixel 8 Pro.

See [ARCHITECTURE_AND_MILESTONES.md](ARCHITECTURE_AND_MILESTONES.md) for the full architecture and milestone roadmap.

## Module Layout

| Module | Plugin / Runtime | Responsibility |
| --- | --- | --- |
| `:domain` | Pure Kotlin / JVM | Immutable domain models, Ports (`IRoutingEngine`, `IMapViewport`, `IPositioningEngine`, `IGuidanceArbiter`, `ITrafficProvider`, `IPoiRepository`), and pure logic (`CorridorTimelineBuilder`). **Zero Android SDK imports.** |
| `:data` | Kotlin / JVM | Stub / in-memory adapters implementing `:domain` ports (no map renderer, routing tiles, or network calls in M0). |
| `:native-core` | Android Library + CMake / NDK (C++17) | Native engine boundary with a minimal JNI smoke-test bridge (`NativeCoreBridge.healthCheck()`). |
| `:app` | Android Application (Jetpack Compose) | Minimal Compose shell launching a placeholder screen with no business logic. |

## Running Domain Unit Tests

From the repository root (JDK 17 required):

```bash
# Windows (PowerShell / cmd)
.\gradlew.bat :domain:test

# macOS / Linux
./gradlew :domain:test
```

To run both `:domain` and `:data` JVM tests:

```bash
.\gradlew.bat :domain:test :data:test
```

## Verifying Zero Android Dependencies in `:domain`

`:domain` applies only `org.jetbrains.kotlin.jvm` (no Android Gradle Plugin) and depends solely on `kotlinx-coroutines-core` (and JUnit 5 for tests). You can verify its compile classpath directly:

```bash
.\gradlew.bat :domain:dependencies --configuration compileClasspath
```

## Prerequisites for Full Android / NDK Builds

- Android SDK (API 34+) configured via `ANDROID_HOME` or `local.properties`
- Android NDK & CMake 3.22.1+ installed via Android SDK Manager to compile `:native-core` and assemble `:app`
