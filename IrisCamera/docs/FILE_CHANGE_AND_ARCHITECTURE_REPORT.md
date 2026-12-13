# File-Change and Architecture Report (Checkpoint 0.1)

Backup of the unmodified Checkpoint 0 tree was kept outside the project (`IrisCamera_checkpoint0_backup`, not shipped). Compare against the first ZIP if needed.

## B. File changes since Checkpoint 0
**Added**
- `app/src/main/java/com/iriscamera/app/engine/IrisCameraEngineFactory.kt` - composition root (constructor injection, F2)
- `app/src/test/java/com/iriscamera/app/ArchitectureGuardTest.kt` - offline-first and layer guards (F3)
- `app/src/test/java/com/iriscamera/app/StateContractTest.kt` - state defaults (F3)
- `docs/DEEP_AUDIT_REPORT.md`, `README.md`

**Modified**
- `engine/IrisCameraEngine.kt` - constructor now takes `PermissionManager`, `HardwareProfiler`, `MediaStorageHelper`, `ExecutorService`; removed internal construction and the unused `Executors` import. No behaviour change otherwise.
- `MainActivity.kt` - uses the factory, shares one `PermissionManager`, dark system-bar style (F1).
- `app/build.gradle.kts` - `testImplementation("junit:junit:4.13.2")`.
- `ARCHITECTURE.md`, `UI_INTEGRATION_GUIDE.md`, `docs/ENGINEERING_REPORT.md`, `docs/REQUIREMENTS_TRACEABILITY.md`, `docs/TESTING_AND_VERIFICATION_REPORT.md` - corrected to match the code.

**Deleted:** none.
**Original engine preserved:** yes. All 24 original files remain; only `IrisCameraEngine.kt` and `MainActivity.kt` changed, minimally.

## C. Architecture (actual)
- Layers: `state/` (contract; imports only Kotlin and `PreviewView`) <- `engine/` (CameraX, storage, permissions; imports `state/`) ; `ui/` imports `state/` and Compose only; `MainActivity` is the root that wires them.
- Dependency direction: `ui -> state <- engine`; `MainActivity -> ui, state, engine`. `engine` and `state` never import `ui`, ads, update, premium, or any network/Google service API. Enforced by `ArchitectureGuardTest`.
- Constructor injection: `IrisCameraEngineFactory.create(...)` builds `HardwareProfiler`, `MediaStorageHelper`, the camera executor, and accepts the shared `PermissionManager`; `IrisCameraEngine` receives them via constructor. No service locator, no singletons other than the factory object (stateless).
- Ownership: the engine owns and shuts down the camera executor; `MainActivity` owns the engine and calls `release()` in `onDestroy`.
- Offline-first guarantees today: no `INTERNET` permission, no network libraries, camera path has no online dependency.
- Remaining risks: F4 (logging), F5 (large-screen orientation), unverified CameraX API surface, controllers built inside the engine (acceptable but revisit when performance profiles are injected in Stage 1), Pro-controls route and albums boundary pending the planning document.

---

# Checkpoint 0.2 UI Integration Addendum (2026-12-12)

## Added
- `ui/IrisDesign.kt` — Gold / Red / Burgundy accent definitions, light/dark surfaces and shared card radius.
- `ui/GalleryScreen.kt` — gallery presentation, media actions and confirmed deletion flow.
- `ui/SettingsScreen.kt` — appearance, video-quality controls, settings docks, search, and explicit status for unimplemented roadmap systems.
- `gallery/IrisGalleryRepository.kt` — IO-dispatched queries limited to the IRIS Camera album and app-owned media on Android 10+; deletion rechecks the album and package owner before removing a record.
- `state/GalleryMediaItem.kt` and `state/IrisMediaContract.kt` — platform-neutral gallery data contract and shared album name.

## Modified
- `ui/CameraScreen.kt` — replaces the debug harness with the first product-oriented camera UI, persisted accents/appearance, zoom and EV controls, camera/gallery/settings navigation, and layout motion preference.
- `state/CameraActions.kt` — added unbind and suspend gallery load/delete callbacks. Gallery URI values cross the state boundary as strings, not Android `Uri` objects.
- `MainActivity.kt` — constructs the gallery repository and wires it through `CameraActions`.
- `engine/IrisCameraEngine.kt` — adds `unbindPreview()` so leaving the camera destination tears down the active session and drops the retained PreviewView.
- `engine/PermissionManager.kt`, `AndroidManifest.xml` — microphone permission is no longer requested at initial camera entry; legacy read/write storage permissions are requested only on API 26–28.
- `MediaStorageHelper.kt` — consumes the shared album-name constant.
- `app/build.gradle.kts` — adds the Compose animation artifact used by the limited layout-size motion setting.
- README, architecture, UI integration, traceability and verification documentation updated for this checkpoint.

## Boundary and safety notes
- Camera capture remains offline. No INTERNET / ACCESS_NETWORK_STATE permission, ad SDK, Play Update SDK or telemetry was added.
- UI contains no direct MediaStore or CameraX engine imports. Gallery persistence is separated into the repository package.
- Security, advertising, rewarded Premium, Play updates, true Slow Motion and manual Pro capture remain unimplemented and are called out in the UI/docs.
- No original camera-engine files were deleted. The CameraScreen placeholder was intentionally replaced as permitted by the requirements.

## Verification status
- Static package/layer/manifest checks passed in the editing workspace.
- No Android SDK, Gradle installation or dependency network access was available. Gradle Sync, compilation, tests, APK generation and device testing were not possible here. See `TESTING_AND_VERIFICATION_REPORT.md`.

---

# Integrated Development Milestone M2 Addendum (2026-12-12)

## Added / implemented source areas
- `ads/IrisAdsController.kt`, `ads/IrisBannerAd.kt`, `ads/IrisPremiumEntitlement.kt` — UMP, test-only Google Mobile Ads, rewarded callback and local development entitlement.
- `updates/IrisPlayUpdateController.kt` — Play In-App Updates.
- `security/IrisPrivateMediaVault.kt` — Keystore AES-GCM encrypted private copies and authenticated export.
- `ui/SettingsScreen.kt`, `ui/GalleryScreen.kt`, `ui/CameraScreen.kt`, `ui/IrisDesign.kt` — integrated theme/navigation/settings/gallery/camera UI.
- `gallery/IrisGalleryRepository.kt` — app-owned MediaStore album operations.
- Camera engine/controller changes — capability-gated Camera2 manual controls and CameraX high-speed session config; recording pause/resume/mute and photo timer/grid UI.

## Architecture boundary update
Hybrid offline-first is now in force. `INTERNET` and `ACCESS_NETWORK_STATE` are present for the isolated `ads/` and `updates/` packages. `engine/` and `state/` remain free of ads/Play/network dependencies. UI can render the ad component, but camera capture is not gated on online services.

## Verification
This addendum describes source changes only. Android compilation and tests remain unverified in the absence of Gradle/Android SDK. Consult `docs/IMPLEMENTATION_STATUS_M2.md` and `docs/TESTING_AND_VERIFICATION_REPORT.md` for the exact scope and limitations.


---

# Integrated Development Milestone M2 — implementation addendum

## Additional changes in this delivery pass
- Added Gallery sorting by newest, oldest, name and file size, plus a metadata details dialog and file-size query.
- Moved thumbnail decoding into `IrisGalleryRepository`; UI screens no longer import `MediaStore`. Thumbnail requests are bounded and dispatched off the main thread.
- Added an adaptive EFFICIENCY/BALANCED/PERFORMANCE presentation profile based on low-RAM status, thermal state and Camera2 hardware tier. The profile controls decorative motion and Gallery thumbnail resolution; it does not claim to tune camera stream or encoder settings.
- Added Android system animation-scale respect and made keep-screen-on behavior apply only while the Camera destination is active.
- Added privacy-conscious structured logging to key storage, camera, permissions and Gallery failure paths; exception messages, media paths and user content are deliberately omitted.
- Camera entry no longer requests microphone permission. Audio permission remains optional and is requested only from the video controls.
- Updated the Compose BOM to 2026.12.00 and debug development version to 0.3.0 (versionCode 3).

## Architecture checks
- Compose UI has no direct engine or MediaStore imports. Camera engine and state remain isolated from Ads and Play update dependencies.
- `platform/` owns adaptive presentation profiling; `logging/` owns sanitized structured diagnostics.
- The source was not Gradle-compiled, unit-tested or run on a device in this environment.
