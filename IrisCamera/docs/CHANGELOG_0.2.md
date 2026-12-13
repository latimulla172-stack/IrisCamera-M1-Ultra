# IRIS Camera — Checkpoint 0.2

Date: 2026-12-12

## Product-facing changes
- Replaced the black debug harness with a camera-first interface using dark/black and light/white surfaces with Gold, Red and Burgundy accent choices.
- Added persistent appearance preferences, camera haptics preference, limited layout-size motion, settings docks and settings search.
- Added camera controls for the existing engine contract: Photo/Video, capture/record/stop/pause/resume, lens, flash/torch, aspect ratio, supported zoom positions, exposure compensation, focus and video audio mute.
- Added a local IRIS Camera album screen with thumbnails, open/share, and a destructive action that requires confirmation.
- Added preview teardown on navigation away from the camera screen.
- Camera permission no longer requests microphone by default. Microphone permission is requested when the user asks to add audio to video.

## Intentional non-features
PRO and SLO-MO are labeled in development because the backend does not implement manual sensor capture or high-frame-rate capture. Security, ads, rewarded Premium and Play Updates appear only as roadmap status in Settings. No network permission or online SDK was added.

## Verification
Written source only. Static package/layer/manifest checks passed. No Android build tools, Android SDK or dependency network access were available, so Gradle compilation, tests, APK packaging and device QA are not verified.
