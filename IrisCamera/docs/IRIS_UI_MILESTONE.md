# Historical UI Milestone 1 — Superseded by M2

This report records the earlier UI-only delivery. Its limitations list is historical and does not describe the current M2 source. See `IMPLEMENTATION_STATUS_M2.md` for the current implementation and verification truth.

# IRIS Camera — UI Milestone 1

## Scope delivered in this source update

This update replaces the unstyled developer camera harness with an original premium dark IRIS interface while preserving the existing camera-engine boundary and constructor-injected action contract.

Implemented in `app/src/main/java/com/iriscamera/app/ui/CameraScreen.kt`:

- IRIS camera viewfinder screen using the existing CameraX `PreviewView` binding.
- Branded header, status indicator, flash control, aspect-ratio control, lens switch, zoom choices, shutter and Photo/Video mode selection.
- Camera permission explanation and permission/settings actions.
- Bottom navigation for Camera, Gallery and Settings.
- Three persisted accent choices: Antique Gold, Classic Red and Burgundy.
- Gallery entry that opens the latest URI exposed by the current engine state; this is not a full media browser.
- Settings sections that distinguish currently available foundation behavior from planned, not-yet-integrated systems.
- Pro and Slow Motion are visibly identified as not implemented; the UI does not pretend that these modes work.

## Not delivered by this milestone

- Full gallery browsing, thumbnails, filters, multi-select, delete and share workflows.
- Pro camera manual sensor controls (ISO, shutter speed, white balance, manual focus).
- High-frame-rate slow-motion capture.
- Full settings persistence for every control, accessibility settings, complete motion/haptics system, performance profiles.
- Keystore-backed security/vault and recovery.
- AdMob, rewarded Premium entitlement and Play update integration.
- Release signing, automated device tests or production readiness.

## Verification status

- Source edited: yes.
- Gradle build: not run in this environment. No Gradle executable/wrapper or Android SDK is available here.
- APK generated: no.
- Runtime/device verification: not performed.

Run Gradle Sync and `assembleDebug` in Android Studio before treating this update as build-verified. Resolve any compiler errors before adding further modules.
