# IRIS Camera Architecture — Integrated Development Milestone 0.3

Status: source implementation exists; Android compilation, automated test execution, APK packaging and device verification are still unverified in this environment.

## Product architecture

IRIS Camera follows a hybrid offline-first design. The camera engine, capture, local Gallery, themes, Settings and the encrypted private-copy vault operate on-device. Google Mobile Ads/UMP and Google Play In-App Updates are optional online integrations. The camera engine and state layer do not import or call the ads, premium or updates packages. Losing network access must not prevent camera initialization or capture.

Package: `com.iriscamera.app` · Kotlin 2.2.21 · AGP 8.13.0 · minSdk 26 · compileSdk/targetSdk 36 · Java 17 · CameraX 1.6.2.

## Module boundaries

| Package | Responsibility | Dependency direction |
|---|---|---|
| `state/` | Camera modes, capabilities, immutable UI state and `CameraActions` | Kotlin + `PreviewView` contract only |
| `engine/` | CameraX/Camera2Interop, permissions, capture, high-speed sessions, MediaStore and lifecycle | `state/`, Android, CameraX, coroutines; no online SDKs |
| `gallery/` | IRIS album query and deletion ownership checks | `state/`, Android MediaStore |
| `platform/` | Device memory/thermal/hardware-based presentation profile | Android platform APIs and `state/` capability enums |
| `logging/` | Privacy-conscious structured diagnostics without user content or media identifiers | Android Log only |
| `security/` | Android Keystore and encrypted private media copies | Android Keystore + Java crypto |
| `ads/` | UMP consent, Google Mobile Ads, banners and rewarded callback | Google Ads/UMP SDKs; no engine dependency |
| `updates/` | Google Play in-app update flow | Play Core update SDK; no engine dependency |
| `ui/` | Compose screens, theme, interaction and ad placement | `state/`, `platform/`, Compose, `logging/`, `ads/` banner component; no direct engine or MediaStore access |
| root `MainActivity` | Lifecycle, permissions, constructor composition, navigation state and SDK launcher wiring | Composes the modules; owns app-scoped objects |

Construction uses plain constructor injection. No Hilt, KSP, kapt or global service locator.

## Camera session rules

- PHOTO/PRO bind Preview + ImageCapture. VIDEO binds Preview + VideoCapture.
- SLOW_MOTION uses CameraX `HighSpeedVideoSessionConfig` only for high-speed frame-rate ranges reported by the active camera. Unsupported profiles are not synthesized; recording remains disabled/unavailable on unsupported hardware.
- Pro Mode sends Camera2 manual AE/ISO/exposure-time/focus-distance request options only if the active lens advertises manual-sensor capability. Supported auto-white-balance presets are exposed only when advertised by the active lens. UI state changes after the request future completes.
- Mode/lens changes tear down and rebind the camera session. Lifecycle stop stops recording and the orientation listener.
- Photo grid and 3s/10s shutter timer are UI-level features. Video includes pause/resume and microphone mute control. Ordinary video frame-rate selection is not yet available; quality selection is capability-gated.
- No camera function depends on ads, Premium or Play update state.

## Local media and security

- Capture writes to the IRIS Camera MediaStore album. Gallery queries only that album and verifies app ownership before deletion on Android 10+.
- Gallery provides date/name/size sorting, image/video preview, media details, share, private-copy import and confirmation-gated deletion for verified IRIS-album items. Thumbnails use Android media-thumbnail APIs to limit decode size.
- The private vault encrypts user-selected copies with AES-256-GCM and an Android Keystore non-exportable key. Each copy uses a fresh random IV. GCM authentication is verified before plaintext is copied to a destination chosen by the user. A privacy-conscious structured logger records component/event/outcome without media URIs, filenames, credentials or user content.
- The public camera album is not silently encrypted. No owner backdoor, Argon2id password recovery or biometric lock is claimed. Loss of the Keystore key can make the vault unrecoverable.

## Online modules

- UMP consent precedes Google Mobile Ads initialization. Google test App/Ad Unit IDs are currently configured; replace them only after publisher account and app approval.
- Rewarded Premium is triggered only from the SDK earned-reward callback. The current 24-hour entitlement is local development behavior; production needs server-side verification and trusted-time handling.
- Google Play In-App Updates requires installation from a Play testing/release track. Flexible update completion waits for explicit user confirmation.
- Network permission is present because these optional online modules exist. No automatic media upload or analytics implementation is included.

## Build and verification

Open the project root in Android Studio with JDK 17 and a Gradle version compatible with AGP 8.13.0 (minimum Gradle 8.13). No Gradle wrapper is included in this archive. XML parsing and source-level static checks were performed for this milestone, but Android compilation and tests were not possible because the current build environment does not contain Gradle or the Android SDK. See `docs/IMPLEMENTATION_STATUS_M2.md` before treating this source as release-ready.
