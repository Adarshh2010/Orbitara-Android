# shared: the Kotlin core shared with the iPhone app

Kotlin Multiplatform code compiled for the JVM and for iOS. The iPhone app
(`Adarshh2010/orbitara-ios`) links it as `OrbitaraCore.xcframework`, so both apps cast the same
chart with the same maths.

## What is in it

| File | From the Android app |
|---|---|
| `PlanetaryTransitEngine.kt` | `data/PlanetaryTransitEngine.kt` |
| `LocalMoon.kt` | `data/LocalMoon.kt` |
| `KundaliChartLayout.kt` | `data/KundaliChartLayout.kt` |
| `ChartModels.kt` | the platform-free half of `data/KundliData.kt` |
| `iosMain/.../Sky.kt` | new: Swift-friendly entry points |

The ports change only what common Kotlin lacks: `java.time` became `kotlinx-datetime`, and
`Math.toRadians`/`toDegrees` became helpers in `Angles.kt` with the JDK's constants. The maths and
comments are unchanged.

## Status: the Android app does not use this yet

The Android app still compiles its own copies of these files. Until it switches over:

- `AndroidParityTest` (JVM) compiles the Android copies in under another package and checks the
  shared engine gives exactly the same values: every planet every few days from 1990 to 2040,
  ascendants for five cities, and the Moon for five time zones. A change to the Android engine
  that is not mirrored here fails that test.
- This is a standalone build, so Android Studio sync and the app build are untouched.

Switching Android over means `include(":shared")` in the root settings, `implementation(project(":shared"))`
in the app, deleting the app's copies, and converting `java.time` at the call sites.

## Build and test

From the repo root, with Java 21:

```bash
./gradlew -p shared jvmTest
```

```bash
./gradlew -p shared assembleOrbitaraCoreDebugXCFramework
```

The iPhone repo's `scripts/build-core.sh` runs the second one and copies the framework in.
