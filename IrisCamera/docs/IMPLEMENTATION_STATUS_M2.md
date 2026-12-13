# IRIS Camera — Integrated Development Milestone M2

Date: 2026-12-12

## What was implemented in source

| Area | Source implementation in this milestone | Verification status |
|---|---|---|
| Main UI | Compose camera shell, bottom navigation, persisted dark/light appearance and Gold/Red/Burgundy accents | Written; Android build/device review pending |
| Photo | Existing CameraX still-capture path plus 3s/10s shutter timer and rule-of-thirds grid | Written; device capture pending |
| Video | Existing CameraX recorder path, pause/resume and microphone mute controls | Written; device recording/interruption tests pending |
| Pro Mode | Camera2 manual AE-off, ISO, shutter exposure time, lens-focus controls and capability-gated white-balance presets; completion callback reflects the capture-request future | Written; requires a compatible manual-sensor camera to validate |
| Slow Motion | CameraX high-speed session config; queries the active lens for supported high-speed frame-rate ranges and exposes only reported rates | Written; device/hardware verification essential |
| Gallery | IRIS Camera album query, All/Photos/Videos filters, Newest/Oldest/Name/Size sorting, in-app image/video preview, metadata details, share, confirmation-gated delete and encrypted-copy action; thumbnails use Android thumbnail APIs | Written; MediaStore/large-media testing pending |
| Settings | Search dock, independent settings cards, video quality selector, privacy, vault, ads/Premium and update actions | Written; UI/UX testing pending |
| Motion/haptics | Persisted motion/haptics toggles, limited layout-size animation, shutter/navigation haptics and Android system animation-scale respect | Written; accessibility/device review pending |
| Performance profile | Automatic EFFICIENCY/BALANCED/PERFORMANCE classification from low-RAM, thermal status and Camera2 hardware tier; adapts decorative motion and Gallery thumbnail resolution | Written; thermal and memory stress testing pending |
| Diagnostics | Structured component/event/outcome logs that omit exception messages, media URIs, filenames and user content | Partial; complete lifecycle/error diagnostics still pending |
| Private vault | Android Keystore AES-256-GCM encrypted copies, fresh per-file IV, authenticated decryption before export, explicit destination and delete actions | Written; crypto/corruption/key-loss tests pending |
| Ads/consent | UMP consent flow, Google Mobile Ads Next Gen banner and rewarded integration using Google test IDs; Sponsored label; ad module isolated from camera engine | Written; SDK/build/policy/device verification pending |
| Rewarded Premium | 24-hour local development entitlement granted only by SDK reward callback | Written; not production-secure without server-side verification |
| Play updates | Flexible/immediate Play In-App Update flow; flexible install prompts user before completion | Written; must be tested through a Play testing track |

## Explicitly not complete

- No Android Gradle build, APK generation, emulator test or real-device test was performed in this execution environment.
- Production AdMob App ID/ad unit IDs, publisher account approval and ad policy validation are not supplied.
- Rewarded Premium server-side verification (SSV), trusted-time entitlement authority and backend are not implemented. The local entitlement is development-only and can be tampered with.
- Play Console internal/closed testing tracks, staged rollout, release notes, stable/beta channel enrollment and Play listing are not configured.
- The Pro implementation covers capability-gated ISO, shutter, manual focus and advertised white-balance presets. RAW/DNG capture, full histogram/zebra/focus-peaking tools and a complete professional exposure UI are not implemented.
- Slow motion is real high-speed capture only where CameraX and the active device report a compatible profile. A UI option does not prove device support.
- Performance adaptation currently reduces decorative motion and Gallery thumbnail resolution under low-memory/severe-thermal conditions; it does not yet select camera stream resolutions or tune encoder profiles. Optical-vs-digital zoom labelling and stabilization controls remain absent. Structured logging covers key failure paths, not every lifecycle transition. Biometric vault lock, Argon2id password recovery and owner-managed recovery remain absent.
- Gallery intentionally lists the app's own IRIS Camera album, not every photo/video on the device.
- The settings/search/ads placement and animations need visual refinement against real phone dimensions and accessibility settings.

## Architecture/security checks

- Camera `engine/` and `state/` do not import ads or Play update packages.
- Internet and network-state permissions are now present only because the optional ads/consent and Play update modules have been added.
- No automatic media upload or analytics code is included.
- Test ad identifiers are used; do not release with them.
- Vault export validates the AES-GCM authentication tag before writing verified plaintext to the user-selected destination. Temporary plaintext is held only in the app-private cache and deleted in a `finally` block.

## Checks performed here

- AndroidManifest and values XML files parsed successfully with Python's XML parser.
- Kotlin compiler parser pass produced no syntax/parser diagnostics. A full standalone `kotlinc` compile could not resolve Android, AndroidX, CameraX, Compose, Ads or Play dependencies because no Android SDK/Gradle dependency classpath is installed. This is **not** a successful application compile.
- Existing architecture tests were updated to reflect the approved hybrid offline-first design. They have not been executed.
- No APK is included in the ZIP.

## Next real verification gate

Gradle Sync and `assembleDebug` in Android Studio, followed by JVM tests and physical-device validation. Do not mark any hardware-dependent capability or production service as verified before those checks pass.
