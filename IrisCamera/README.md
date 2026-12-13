# IRIS Camera — Integrated Development Milestone 0.3

This source package advances the earlier camera-engine checkpoint with the IRIS Camera Compose interface and integrated camera, Gallery, settings, security, ad-consent, rewarded-access and Play-update modules. It is a development source package, **not a verified APK or production release**.

## Open and build

1. Extract the ZIP.
2. Open the `IrisCamera` project root in Android Studio (the folder containing `settings.gradle.kts`).
3. Use JDK 17 and a Gradle version compatible with Android Gradle Plugin 8.13.0 (minimum Gradle 8.13).
4. Let Android Studio sync dependencies. The configured Android compile SDK is 36.
5. Build a debug APK from **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
6. Run the existing JVM tests from Android Studio after Gradle Sync succeeds.
7. Install on a real device and verify camera permissions, photo/video capture, lifecycle, Gallery, manual sensor capability and high-speed slow motion.

No Gradle wrapper scripts/JAR are included. No APK is included. The current execution environment had no Android SDK or Gradle installation, so this project has not been compiled here.

## Important development configuration

- Google Mobile Ads and UMP are wired with Google's sample test App ID and test ad unit IDs. These are for development only; do not publish with test IDs.
- Rewarded Premium currently uses a local 24-hour development entitlement. Production verification requires a trusted server-side verification backend.
- Play in-app updates require installation from a Google Play testing or release track. They do not update arbitrary sideloaded APKs.
- True high-speed slow motion and Camera2 manual Pro controls depend on actual device/lens capabilities. UI options are capability-gated and require real-device verification.
- Security encrypts explicit private copies in the app-private vault; it does not transparently encrypt the public camera album. No biometric lock or recovery backdoor is included.

## Architecture

Read `ARCHITECTURE.md` and `docs/IMPLEMENTATION_STATUS_M2.md` for package boundaries, implementation status, limitations and test requirements.

## Integrated UI milestone

The current source includes capability-gated Pro white-balance presets, the adaptive EFFICIENCY/BALANCED/PERFORMANCE presentation profile, system animation-scale respect, Gallery sorting and metadata details, and privacy-conscious structured diagnostics. See `docs/IMPLEMENTATION_STATUS_M2.md` for exact implementation boundaries and outstanding device/production verification.


## M1 Ultra development increment

See `docs/M1_ULTRA_IMPLEMENTATION_STATUS.md` for the exact features changed, retained, not yet implemented, and verification gates. This is not a verified APK or production release.
