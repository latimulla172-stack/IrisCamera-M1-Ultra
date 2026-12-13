# IRIS Camera — Milestone 0.3

Date: 2026-12-12

## Added / expanded

- Premium Compose camera shell with Gold, Red, Burgundy, dark and light themes, bottom navigation and settings search.
- Photo grid and 3s/10s timer controls.
- Video pause/resume and microphone mute UI.
- Camera2 manual Pro controls for ISO, shutter time and focus distance with capability detection and request completion handling.
- CameraX high-speed slow-motion session setup that offers only hardware-reported frame-rate ranges.
- Capability-gated Camera2 white-balance presets in Pro Mode.
- Gallery sorting by newest, oldest, name and file size, plus metadata details and lower-memory Android thumbnail loading.
- Automatic EFFICIENCY/BALANCED/PERFORMANCE presentation profiles based on hardware tier, low-RAM status and thermal headroom.
- Respect for Android system animation scale and privacy-conscious structured logging on critical failure paths.
- Gallery media filtering and in-app photo/video preview, sharing, confirmation-gated deletion and private-copy action.
- Android Keystore AES-256-GCM private-copy vault. Encrypted files use a fresh IV. Decryption verifies the GCM authentication tag before export to a user-selected destination.
- UMP consent, Google Mobile Ads Next Gen test banner and rewarded-ad callback integration.
- Local development-only 24-hour rewarded entitlement.
- Google Play flexible/immediate in-app update flow, with explicit confirmation before completing a downloaded flexible update.
- Architecture tests updated for the hybrid offline-first design and online-service boundary.

## Important limitations

- No Android build or test run was possible here; no APK is included.
- Slow motion and Pro controls require compatible device hardware and must be verified on-device.
- Ads use Google's test IDs. Production publisher setup and policy review are pending.
- Rewarded Premium is a local development entitlement, not production-secure without server-side verification.
- Play updates require a Play testing/release track.
- RAW/DNG Pro capture, full histogram/zebra/focus-peaking tools, camera-stream performance tuning, complete lifecycle diagnostics and release readiness remain incomplete; see `IMPLEMENTATION_STATUS_M2.md`.

## Camera reference-layout pass (2026-12-12)
- Removed the IRIS wordmark and camera-system label from the live camera view.
- Hid the app-wide Camera/Gallery/Settings navigation dock while the camera is active; Gallery and Settings remain reachable from camera controls.
- Removed the banner-ad placement from the camera view so the viewfinder remains unobstructed.
- Added four viewfinder focus brackets and a floating translucent zoom selector with capability-gated zoom values.
- Repositioned the capture mode strip above the shutter and centered the shutter between Gallery and lens-switch controls.
- Kept only implemented capture modes (Photo, Video, Pro, Slow Motion); Cinematic, Portrait and Panorama are not advertised as working modes because the current engine does not implement them.
- Build and physical-device visual verification remain required; this source change is not a claim of a tested APK.
