package com.iriscamera.app.state

/** Single source of truth for everything the UI can observe. */
data class CameraUiState(
    // Permissions
    val hasCameraPermission: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val hasLegacyStoragePermission: Boolean = false,
    val isCameraPermissionPermanentlyDenied: Boolean = false,

    // Session
    val mode: CameraMode = CameraMode.PHOTO,
    val lensFacing: LensFacing = LensFacing.BACK,
    val flashMode: IrisFlashMode = IrisFlashMode.OFF,
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.RATIO_4_3,
    val videoQuality: VideoQualityPreset = VideoQualityPreset.FHD_1080P,
    val isPreviewReady: Boolean = false,
    val previewStreaming: Boolean = false,
    val classicModeSwitching: Boolean = false,
    val showCaptureIndicators: Boolean = true,
    val showHistogramIndicator: Boolean = true,
    val isSwitchingSession: Boolean = false,
    /** Device rotation snapped to 0/90/180/270, clockwise from natural portrait. */
    val deviceRotationDegrees: Int = 0,

    // Photo telemetry
    val isCapturingPhoto: Boolean = false,
    /** Incremented the instant a capture starts (before disk write completes). */
    val shutterPulseId: Long = 0L,

    // Video telemetry
    val isRecording: Boolean = false,
    val isRecordingPaused: Boolean = false,
    val recordingDurationSeconds: Long = 0L,
    /** True when the recording is silent (user muted or microphone permission missing). */
    val isAudioMuted: Boolean = false,

    // Live 3A state
    val zoomRatio: Float = 1f,
    val exposureIndex: Int = 0,
    val isTorchEnabled: Boolean = false,
    val focusLocked: Boolean = false,

    // Pro manual sensor controls (applied only when the active lens reports support).
    val proIso: Int = 100,
    val proExposureTimeNs: Long = 10_000_000L,
    val proFocusDistanceDiopters: Float = 0f,
    val isProControlsApplied: Boolean = false,
    val proWhiteBalance: ProWhiteBalance = ProWhiteBalance.AUTO,
    val selectedSlowMotionFps: Int = 120,

    // Hardware profile
    val capabilities: DeviceCapabilities = DeviceCapabilities(),

    // Output & errors
    val lastSavedMediaUri: String? = null,
    val errorMessage: String? = null
)
