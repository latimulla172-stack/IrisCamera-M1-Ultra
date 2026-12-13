# Engineering Report (historical checkpoints + M2 status)

**Current status supersedes all checkpoint 0.1/0.2 descriptions below:** use `IMPLEMENTATION_STATUS_M2.md`, `ARCHITECTURE.md`, and `TESTING_AND_VERIFICATION_REPORT.md` for the integrated development source state. The later M2 addendum in `FILE_CHANGE_AND_ARCHITECTURE_REPORT.md` records the additional Gallery, adaptive performance, accessibility, permission and logging work in this package.

# Engineering Report (living)

## Delivery model
One integrated project, built in this order: (1) foundation + camera, (2) UI/themes/settings/gallery/motion/haptics, (3) security, (4) updates, (5) ads + rewarded premium, then QA. Interim ZIPs are checkpoints, not handoffs.

## Current state: checkpoint 0.1 (second-pass audit applied)
- Existing engine (24 files) = camera backend only, state/engine/ui layers, offline, no INTERNET permission. Status: **Written**. Not compiled.
- Checkpoint 0 added documentation; 0.1 fixed audit findings F1-F3, F16 (see `DEEP_AUDIT_REPORT.md`): constructor-injection factory, dark system bars, JUnit tests (Written, not run).

## Repository audit (Stage 1 of directive)
- Gradle: AGP 8.13.0, Kotlin 2.2.21, Compose BOM 2026.12.00, CameraX 1.6.2. Versions are owner-specified and unverified here. No wrapper files yet.
- DI: plain constructor injection via `IrisCameraEngineFactory` (decision confirmed by owner; no Hilt/KSP/kapt). No navigation or database yet. Two JVM test classes written, not executed.
- Known gaps in the existing engine: no frame-rate/stabilization/white-balance capability detection; no timer/grid; no slow motion; no Pro controls beyond the Camera2 hook; no unit tests.

## Risk register
| Risk | Impact | Mitigation |
|---|---|---|
| Unverified CameraX 1.6.2 API usage (written without a compiler) | Build errors on first sync | Owner builds checkpoint 0 first; fix before layering more code |
| Dependency versions unverified | Sync failures | Resolve in Android Studio; do not invent KSP/coroutines versions |
| Planning document missing | Rework of boundaries | Mark PENDING-DOC, reconcile on receipt |
| Ads/updates need credentials and a Play listing | Cannot verify integrations | Interfaces + config docs; test ads only |
| Blur/animation cost on modest hardware | Jank | Injected performance profiles, measure on devices |
| Slow motion/Pro controls vary by device | Misleading UI | Capability-gated, hide or disable unsupported |

## Open owner decisions / inputs
1. Upload Sections 1-20 planning document.
2. (Resolved) DI: constructor injection.
3. AdMob/Play IDs later (not needed until ads stage).

## Current state: checkpoint 0.2 UI integration pass
- The camera-engine foundation is preserved; `CameraScreen.kt` is now a product-oriented Compose interface rather than a debug harness.
- Written UI capabilities: Photo / Video controls, flash/torch where reported, aspect ratio, supported zoom stops, exposure compensation, focus, lens switch, recording pause/resume, persistent Gold / Red / Burgundy accents, light/dark appearance, haptics preference, limited layout-size animations, Settings search/docks, and an IRIS-album Gallery with open/share/confirmed delete.
- Permission refinement: microphone is requested only when a user asks to add audio to video; API 26–28 read/write storage access is requested for the legacy shared-media album.
- Gallery MediaStore work is isolated behind `IrisGalleryRepository`, and camera preview is explicitly unbound on navigation away.
- **Status remains Written only.** This workspace had Java/Kotlin compiler but no Android SDK, Gradle distribution or network/DNS access. No Gradle sync, compilation, JVM tests, APK generation or device verification is claimed.
- Still not implemented: true high-FPS Slow Motion; manual ISO/shutter/focus-distance Pro controls; photo timer/grid/resolution; full in-app media viewer/details/multi-select; performance profiles; injected motion/haptics services and system reduced-motion support; Keystore encryption/authentication/recovery; structured logging; AdMob; rewarded 24-hour Premium; Google Play updates; analytics; release signing.


## Integrated Development Milestone M2 — 2026-12-12

M2 source adds UI/theme/navigation, Gallery viewer and media actions, capability-gated Camera2 Pro controls including WB presets, CameraX high-speed slow-motion sessions, local Keystore AES-GCM vault, UMP/test Ads/reward callback and Play update integration. Important remaining gaps and per-feature statuses are listed in `IMPLEMENTATION_STATUS_M2.md` and `REQUIREMENTS_TRACEABILITY.md`. Nothing is yet build-verified or device-verified.


## Integrated Development Milestone M2 — final source inventory
- Gallery now supports Newest/Oldest/Name/Size sorting, metadata details, image/video preview, share, confirmed delete for app-owned album items, and encrypted private copies. MediaStore thumbnail access is isolated in the Gallery repository.
- Pro Mode includes capability-gated manual ISO, shutter, manual focus and advertised white-balance presets.
- True high-speed slow motion is wired through CameraX high-speed session configuration and remains capability-gated.
- A device profile adapts decorative motion and Gallery preview sizes using hardware tier, low-RAM and thermal state. A sanitized structured logger covers critical failure paths.
- Microphone permission is requested only when the user opts into audio capture. Screen keep-awake is scoped to the camera destination.
- Source status is still **Written, not build-verified**. See `docs/IMPLEMENTATION_STATUS_M2.md` for the exact feature boundary and outstanding work.
