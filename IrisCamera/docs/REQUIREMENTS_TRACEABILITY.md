# IRIS Camera Requirements Traceability — Milestone M2

Status scale: **Not started** < **Written** < **Compiled** < **Tested** < **Device verified** < **Production ready**.

No requirement in this matrix is marked Compiled or later: this environment has no Android SDK or Gradle installation. Source being present is not evidence that it compiles or works on a physical camera. The Sections 1–20 product-planning document (full module matrix, threat model, Phase 1–11 roadmap and seven decisions) has not been supplied; dependent decisions still need reconciliation with that source.

| # | Requirement | Current source status | Evidence / limitation | Required verification |
|---|---|---|---|---|
| 1 | Camera permission flow | Written | Camera, microphone and API 26–28 legacy storage permissions handled separately | Permission allow/deny/permanent-denial matrix |
| 2 | Preview, front/rear switch, lifecycle | Written | CameraX lifecycle binding, teardown and rebind in `engine/IrisCameraEngine.kt` | Device rotation/background/interruption/switch tests |
| 3 | Capability detection | Partial | Lens, quality, manual sensor, RAW, supported WB presets and high-speed FPS detection; stabilization/concurrent-camera profiling still absent | Per-device capability validation |
| 4 | Photo capture and MediaStore | Written | CameraX capture into app IRIS Camera album | Captures, storage full, orientation, repeated tap and permission tests |
| 5 | Video recording and audio | Written | CameraX recording, optional audio, pause/resume, mute and finalization callbacks | Long recording, interruption, storage and microphone tests |
| 6 | Photo grid and timer | Written | Rule-of-thirds overlay and 3s/10s shutter timer | Timer cancellation and capture testing |
| 7 | Video resolution/frame rate | Partial | Supported 720p/1080p/4K quality choice; ordinary video FPS selector not yet implemented | Device-specific profile tests |
| 8 | True high-speed slow motion | Written | CameraX high-speed session queried from actual camera-reported frame-rate ranges | Confirm 120+ FPS profile and resulting playback on compatible devices |
| 9 | Pro Mode | Partial | Camera2 manual AE/ISO/shutter/focus and capability-gated WB presets implemented; RAW/DNG and full Pro exposure UI absent | Verify capture requests on manual-sensor hardware |
| 10 | Zoom/stabilization | Partial | CameraX zoom-ratio support; optical/digital labelling and stabilization controls absent | Lens/device verification |
| 11 | Design tokens and shape system | Written | `ui/IrisDesign.kt`, shared palette and rounded card geometry | Screenshot review across device widths |
| 12 | Gold/Red/Burgundy and light/dark | Written | Persisted Compose appearance choices | UI persistence and contrast/accessibility review |
| 13 | Performance profiles | Partial | Automatic low-RAM/thermal/hardware-tier classification adjusts decorative motion and Gallery thumbnail sizes; camera stream/encoder tuning is not implemented | Thermal, memory and device profiling |
| 14 | Navigation/motion/reduced motion | Partial | Camera/Gallery/Settings nav and limited Compose size animations; Android system animation scale is respected, but full accessibility motion coverage remains pending | Accessibility and motion-scale testing |
| 15 | Haptics | Partial | Persisted haptic preference and shutter/navigation feedback; no centralized injectable haptics service | Device haptic and system-setting tests |
| 16 | Settings docks/search/persistence | Written | Search dock, category docks, persisted UI and camera preferences | UI search, persistence and migration tests |
| 17 | Gallery/viewer/details/delete/share | Partial | App-owned IRIS album, filters, date/name/size sorting, in-app image/video preview, metadata details, share, encrypted copy and confirmation-gated delete; no multi-select or whole-device media library | API 26–36 MediaStore, thumbnail, playback and delete tests |
| 18 | Keystore and AES-GCM private copies | Partial | Android Keystore AES-256-GCM, fresh IV, GCM authentication before export; no biometric gate, Argon2id password recovery or owner recovery | Crypto corruption/tamper/key-loss and device security tests |
| 19 | Google Play In-App Updates | Partial | Flexible/immediate flow and explicit flexible install confirmation; Play tracks/channels/release notes not configured | Play internal/closed-track installation tests |
| 20 | Ads and consent | Partial | UMP + Google Mobile Ads Next Gen integration, test banner IDs, sponsored label, camera/settings placement and Gallery 4/10 visit rule; production IDs/account/policy review absent | Consent state, offline behavior, ad load/failure and policy review |
| 21 | Rewarded 24h Premium | Partial | Reward callback gates local 24-hour entitlement; trusted server-side verification not implemented | SSV backend, replay protection, clock-change and restore tests |
| 22 | Structured logging/recovery | Partial | Privacy-conscious component/event/outcome logger wired into key camera, storage, Gallery and permission failure paths; full lifecycle coverage remains | Verify no secrets, expand coverage and run error matrix |
| 23 | Privacy-conscious analytics | Not started | No analytics module; no automatic media uploads | Decide whether analytics are needed; consent and minimization review |
| 24 | Constructor injection and architecture guards | Written | Explicit factory/composition; no Hilt; updated architecture unit tests | Run JVM tests after Gradle Sync |

## Hybrid offline-first boundary

- `INTERNET` and `ACCESS_NETWORK_STATE` are declared because optional ads/consent and Play update modules are now included.
- `engine/` and `state/` do not import ads, Premium or Play update modules.
- Media capture, the app-owned Gallery and local vault do not require an ad or update response.
- There is no automatic image/video upload or analytics code.

## Release blockers

The current project is a source development milestone, not a production release. A successful Android build, JVM/instrumented tests, device checks, Play testing track, production publisher ad IDs, and rewarded server-side verification are required before release claims.
