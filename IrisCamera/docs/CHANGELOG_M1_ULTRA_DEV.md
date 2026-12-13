# M1 Ultra development increment

- Advanced Android app version metadata from 0.3.0 to 1.0.0-ultra-dev.
- Added progressive-disclosure camera mode dock with compact Photo/Video state and long-press expansion.
- Kept Pro and Slow Motion hidden from the expanded mode list unless the active camera reports the required capability.
- Zoom preset selector now displays only values inside the active camera's reported zoom range.
- No unsupported camera mode is represented as implemented.
- Build, JVM tests, APK and physical-device verification remain pending.


## Foundation update — 2026-12-13

- Added Gradle 8.14.9 distribution pin and SHA-256 verification in `gradle/wrapper/gradle-wrapper.properties`; retained AGP 8.13.0, Kotlin 2.2.21 and CameraX 1.6.2. Wrapper scripts are present, but the official wrapper JAR is intentionally not fabricated or bundled. Generate it with an installed Gradle 8.14.9 (`gradle wrapper --gradle-version 8.14.9`) before invoking the scripts.
- Added serialized Mutex-guarded camera mode transitions and capability gates for Pro, Portrait and Slow Motion. Portrait remains hidden unless a real implementation is profiled.
- Added first-preview STREAMING TTFF logging and deferred gallery thumbnail lookup; MainActivity defers Gallery, Vault, Ads and Play Update service construction until preview streaming.
- Expanded immutable UI/capability contracts, added persistent Classic Mode Switching and capture/histogram indicator preferences, and added Liquid Glass 2.0 design tokens with AGSL/API 33+ strategy and pre-33 frosted fallback strategy.
- Added decoupled IrisTrack calibration, observation and actuator contracts plus JVM tests. No ML detector or active ImageAnalysis tracking loop is claimed in this foundation drop.
- Verification: tracking package and core state models compile independently with `kotlinc`. Full Android Gradle build and JUnit suite were not run because no Gradle installation/wrapper JAR is available in this environment and network access to obtain the official JAR was unavailable.
