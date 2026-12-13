# IRIS Camera — M1 Ultra Development Status

This document distinguishes source changes from verified functionality. The supplied M3 source is the Android foundation. This package is an **M1 Ultra development increment**, not a claim of a complete or bug-free release.

## Implemented in this increment (source-written; build/device verification pending)

- Product version advanced to `1.0.0-ultra-dev` / versionCode 4.
- Added a compact progressive-disclosure mode dock. Tap switches Photo/Video; long-press expands the list of implemented modes. Selecting a mode commits once on selection, not continuously while opening the dock.
- Expanded dock only lists modes the existing engine already implements: Photo, Video, Pro (when manual sensor support is reported), and Slow Motion (when supported frame rates are reported).
- Zoom selector now hides unsupported preset values instead of showing disabled/fake 0.5x/2x/5x controls. Values are selected from the current runtime zoom range.
- Preserved the existing camera engine, Gallery, Settings, Pro controls, slow-motion path, vault, ads/consent and Play update modules.

## Existing M3 capabilities retained (written, not device verified)

- CameraX Photo and Video capture, video pause/resume and mute controls.
- Camera2 Pro ISO, shutter time, manual focus and capability-gated white-balance presets.
- CameraX high-speed slow motion when the active camera reports compatible profiles.
- Gallery filtering/sorting, preview, metadata, share/delete and explicit encrypted-copy workflow.
- AES-GCM private-copy vault, UMP consent/test ads and Play in-app update integration.

## Not implemented yet — do not advertise as available

- True three-state horizontal scrub dock, drag loupe, haptic detents and commit debounce. The current increment uses tap/long-press expansion.
- AGSL refractive glass shader and Android 10–12 tuned fallback.
- Photo RAW/DNG capture pipeline, Ultra HDR, exposure bracketing, histogram/waveform, zebra and focus peaking. The profiler's RAW capability flag is not a RAW capture implementation.
- Independent AE/AWB/AF locks and calibrated physical-lens locking.
- IrisTrack perception pipeline, ML detector integrations, optical calibration and software center-stage actuator.
- USB/BLE hardware pan-tilt bridge.
- Codec/audio bitrate/channel studio controls, GPU-baked LUTs and concurrent front/rear PiP.
- Direct encrypted Shoot-to-Vault capture routing and biometric/PIN unlock. Current vault handles explicit encrypted copies, not direct camera routing.
- Full telemetry/TTFF profiling and release hardening.

## Verification status

- Source archive inspected.
- XML parsing and Kotlin syntax checks: not run in this increment.
- Gradle build: not run; this environment has JDK 21 but no Gradle executable, Gradle wrapper, Android SDK or cached Android dependency classpath.
- JVM tests: not run.
- APK generation: not performed.
- Physical-device camera validation: not performed.

## Required next gate

Open the project in Android Studio with JDK 17 and Gradle 8.13+, sync dependencies, run `testDebugUnitTest` and `assembleDebug`, then test Photo/Video switching, long-press dock, zoom ranges, Pro, slow motion and lifecycle on multiple physical devices. Fix all build/test failures before adding the next hardware-dependent phase.
