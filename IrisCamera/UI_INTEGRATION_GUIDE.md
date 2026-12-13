# UI Integration Guide

Replace `app/src/main/java/com/iriscamera/app/ui/CameraScreen.kt` with your own UI. Do not touch `engine/` or `state/`.
Keep the signature `CameraScreen(uiState: CameraUiState, actions: CameraActions)` and `MainActivity` keeps working unchanged.

## Minimum your UI must do

1. When `uiState.hasCameraPermission` is true, host a `PreviewView` (`scaleType = FILL_CENTER`) and call `actions.onBindPreview(previewView)` once when it is created.
2. Otherwise show a permission prompt calling `actions.onRequestCameraPermission()`, or `actions.onOpenAppSettings()` when `isCameraPermissionPermanentlyDenied` is true.
3. For tap-to-focus, forward touch coordinates in PreviewView-local pixels: `actions.onTapToFocus(x, y, previewView)`.
4. Show `errorMessage` and call `actions.onClearError()` when dismissed.

## CameraUiState fields

**Permissions**: `hasCameraPermission`, `hasAudioPermission`, `hasLegacyStoragePermission` (always true on API 29+), `isCameraPermissionPermanentlyDenied`.
**Session**: `mode` (PHOTO/VIDEO), `lensFacing` (BACK/FRONT), `flashMode` (OFF/ON/AUTO), `aspectRatio` (RATIO_4_3/RATIO_16_9), `videoQuality` (HD_720P/FHD_1080P/UHD_4K), `isPreviewReady` (true once frames stream), `isSwitchingSession`, `deviceRotationDegrees` (0/90/180/270 clockwise).
**Photo**: `isCapturingPhoto`, `shutterPulseId` (changes the instant capture starts; key your blink/haptic on it).
**Video**: `isRecording`, `isRecordingPaused`, `recordingDurationSeconds`, `isAudioMuted` (true when muted or microphone permission is missing).
**Live 3A**: `zoomRatio`, `exposureIndex`, `isTorchEnabled`, `focusLocked` (true for up to 3 s after a tap-to-focus).
**Hardware**: `capabilities: DeviceCapabilities` with `hardwareTier`, `hasBackCamera`, `hasFrontCamera`, `hasFlashUnit`, `minZoomRatio`, `maxZoomRatio`, `minExposureIndex`, `maxExposureIndex`, `exposureStepEv`, `supportedVideoQualities`, `supportsManualSensorControls`, `supportsRawCapture`.
**Output**: `lastSavedMediaUri` (content Uri string, loaded from MediaStore on launch and updated after each save), `errorMessage`.

## CameraActions callbacks

| Callback | Purpose |
|---|---|
| `onBindPreview(PreviewView)` | Hand the engine your preview surface |
| `onRequestCameraPermission()` | Prompt for camera + microphone (+ storage on API 26-28) |
| `onRequestAudioPermission()` | Prompt for microphone only |
| `onOpenAppSettings()` | Open system app settings |
| `onTakePhoto()` | Capture (PHOTO mode) |
| `onToggleVideoRecording()` | Start/stop recording (VIDEO mode) |
| `onTogglePauseRecording()` | Pause/resume recording |
| `onSwitchMode(CameraMode)` | PHOTO / VIDEO |
| `onSwitchLens()` | Toggle back/front |
| `onCycleFlash()` | OFF, ON, AUTO, OFF... |
| `onSetFlashMode(IrisFlashMode)` | Set flash directly |
| `onToggleTorch()` | Torch on/off |
| `onSetAspectRatio(AspectRatioPreset)` | Photo frame shape |
| `onSetVideoQuality(VideoQualityPreset)` | Falls back to the nearest supported quality |
| `onSetZoomRatio(Float)` | Clamped to min/max zoom |
| `onSetLinearZoom(Float)` | 0..1 across the zoom range |
| `onTapToFocus(x, y, previewView)` | AF + AE metering, auto-cancels after 3 s |
| `onResetFocusAndExposure()` | Cancel focus lock and set EV to 0 |
| `onSetExposureIndex(Int)` | Clamped to min/max exposure index; EV = index * `exposureStepEv` |
| `onSetAudioMuted(Boolean)` | Mute microphone (extra beyond the original contract) |
| `onClearError()` | Clear `errorMessage` |

Use `CameraActions.NoOp` for Compose previews.

## Notes

- The Activity requests portrait (phones; large screens may ignore it on Android 16); saved media is still upright because the engine updates `targetRotation` from the orientation sensor. Counter-rotate your icons using `deviceRotationDegrees`.
- All callbacks must be invoked on the main thread (Compose event handlers already are).
- Changing mode, lens, aspect (photo) or quality (video) rebinds the camera: `isSwitchingSession` is true and `isPreviewReady` false until frames resume.
- Pro Manual Mode can later use `IrisCameraEngine.cameraControls.applyCamera2Options { ... }` without changing the engine.
