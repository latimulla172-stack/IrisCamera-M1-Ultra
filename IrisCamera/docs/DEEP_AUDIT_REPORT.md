# Deep Audit Report - Second Pass (Checkpoint 0 -> 0.1)

Method: every source, config and document file was re-read against the owner's requirements. Scripted checks: package/directory match, brace balance, unused imports, layer-import rules, manifest permissions. **No compilation, Gradle sync, unit-test run or device test was possible** (sandbox has no Android SDK, no Kotlin compiler, no network). Everything below that concerns API correctness is by reading, not by compiling.

Severity: High = likely build/runtime failure or data loss; Medium = real defect or rule violation; Low = limitation or polish; Info = note.

## A. Issues found

| ID | Sev | Finding | Files | Status |
|---|---|---|---|---|
| F1 | Medium | System-bar icons would be dark on the black camera UI whenever the phone is in light mode (`enableEdgeToEdge()` defaults follow the system theme). | `MainActivity.kt` | **Fixed**: `SystemBarStyle.dark(TRANSPARENT)` for both bars |
| F2 | Medium | Engine created its own `PermissionManager`, `HardwareProfiler`, `MediaStorageHelper` and executor internally, contradicting the constructor-injection decision, hiding dependencies and blocking unit tests. `MainActivity` also created a second `PermissionManager`. | `IrisCameraEngine.kt`, `MainActivity.kt` | **Fixed**: four collaborators now constructor parameters; new composition root `IrisCameraEngineFactory.kt`; one shared `PermissionManager`. Controllers that need engine-specific callbacks (controls, orientation, photo, video) are still built inside the engine by design |
| F3 | Medium | No test source set or test dependency. | `app/build.gradle.kts` | **Fixed (Written)**: `junit:junit:4.13.2`, `ArchitectureGuardTest`, `StateContractTest`. Not executed |
| F4 | Medium | No logging anywhere. `catch` blocks swallow errors silently (`unbindAll`, future listeners, storage check, `openAppSettings`), so field failures would be undiagnosable. Four user-visible strings append raw `e.message`. | `IrisCameraEngine.kt`, `CameraControlsController.kt`, `PhotoCaptureController.kt`, `VideoCaptureController.kt`, `PermissionManager.kt` | **Open**, scheduled Stage 1 (structured, secret-free logger injected by constructor; replace raw messages) |
| F5 | Medium | `targetSdk 36` + `screenOrientation="portrait"`: as I understand Android 16's behaviour change, orientation locks are ignored on displays >= 600dp for apps targeting 36. Docs say "portrait-locked". Capture rotation is sensor-driven so saved media should stay upright, but unverified. | `AndroidManifest.xml`, `ARCHITECTURE.md`, `UI_INTEGRATION_GUIDE.md` | **Open**: docs corrected to say phones only; needs tablet/foldable testing |
| F6 | Low | `loadLatestSavedMediaUri()` on API 26-28 queries MediaStore without `READ_EXTERNAL_STORAGE` (not in the owner's permission list). The `SecurityException` is caught, so the last-media URI is simply null there. | `MediaStorageHelper.kt`, manifest | **Open**: Gallery (Stage 2) must add `READ_EXTERNAL_STORAGE maxSdkVersion=28` and request it. Not changed because the permission list was specified |
| F7 | Low | Front camera: preview is mirrored, saved JPEG is not (CameraX default). | `PhotoCaptureController.kt` | **Open**: product decision, expose as a setting |
| F8 | Low | Capability detection lacks frame rates, high-speed ranges, stabilization modes, white-balance modes, AF modes, ISO range, shutter range, supported output resolutions, optical vs digital zoom. | `HardwareProfiler.kt`, `DeviceCapabilities.kt` | **Open**, Stage 1 (additive fields only) |
| F9 | Low | Photo captures are serialized: next shot allowed only after the previous one is saved. Safe, but slower burst cadence than CameraX can do. | `PhotoCaptureController.kt` | **Open**: trade-off, revisit with device measurements |
| F10 | Low | On `release()` the executor is shut down before an in-flight recording's Finalize callback arrives; the file is still finalized by CameraX but `lastSavedMediaUri` is not updated. | `IrisCameraEngine.kt` | **Open**: acceptable on teardown |
| F11 | Low | In VIDEO mode the preview is fixed 16:9; a quality fallback that picks a 4:3 recording would mismatch the preview framing. | `IrisCameraEngine.kt` | **Open**: device test |
| F12 | Low | R8 rules keep all of `androidx.camera.**`: safe but enlarges release builds. No release signing configured (intentional: no secrets in repo); `assembleRelease` yields an unsigned APK. | `proguard-rules.pro`, `app/build.gradle.kts` | **Open**: tighten after release testing; signing in release stage |
| F13 | Info | Dependency versions unverified: Compose BOM 2026.06.00 and CameraX 1.6.2 (owner-specified), KGP 2.2.21 with AGP 8.13.0 (possible compatibility warning), core-ktx 1.16.0, lifecycle 2.8.7, activity-compose 1.10.1. I added `kotlinx-coroutines-android:1.10.2`, `compose.foundation` (BOM-managed) and `junit 4.13.2`. | `app/build.gradle.kts` | **Open**: resolve in Android Studio |
| F14 | Info | No Gradle wrapper (`gradlew`, `gradle-wrapper.jar`) - cannot be produced offline. AGP 8.13.0 needs Gradle 8.13+ and JDK 17. | root | **Open**: generate in Android Studio |
| F15 | Info | No launcher icon (system default is used). | manifest | **Open**, Stage 2 |
| F16 | Info | Docs inaccuracies found and corrected: "no tests" (now written), "portrait-locked" caveat (F5), constructor-injection structure. | `docs/*`, `ARCHITECTURE.md`, `UI_INTEGRATION_GUIDE.md` | **Fixed** |

Checked and found sound: package/directory match (14/14), brace balance, `INTERNET` and `ACCESS_NETWORK_STATE` absent, no network or Google service dependencies, UI imports only `PreviewView` from CameraX, state does not import engine, no TODOs/stubs, `isSwitchingSession` cannot stay true on any return path, observers are added/removed on the main thread only, no Activity/View stored in long-lived objects except `PreviewView` (cleared in `release()`) and the `LifecycleOwner` (observer removed in `release()`).

## E. Remaining issues before Stage 1

1. **Build blockers (unknown until built):** run Gradle sync + `assembleDebug` in Android Studio; send errors. I cannot rule out CameraX 1.6.2 API mismatches (likeliest: `QualitySelector.getSupportedQualities`, `VideoCapture.Builder<Recorder>`, `Camera2CameraControl.addCaptureRequestOptions`).
2. Planning document (Sections 1-20) still missing: all PENDING-DOC items remain (module matrix, threat model, roadmap, seven decisions, Phase 1 status).
3. Missing functionality (by design, later stages): see traceability matrix.
4. Device-specific risks: F5, F7, F10, F11, plus all hardware capability behaviour.
5. Run `./gradlew testDebugUnitTest` and report results so the tests can be promoted to Tested.
