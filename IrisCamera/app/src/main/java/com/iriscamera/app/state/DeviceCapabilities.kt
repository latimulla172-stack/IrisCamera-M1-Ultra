package com.iriscamera.app.state

/** Immutable snapshot of the active lens capabilities reported by CameraX/Camera2. */
data class DeviceCapabilities(
    val hardwareTier: HardwareTier = HardwareTier.UNKNOWN,
    val hasBackCamera: Boolean = false,
    val hasFrontCamera: Boolean = false,
    val hasFlashUnit: Boolean = false,
    val minZoomRatio: Float = 1f,
    val maxZoomRatio: Float = 1f,
    val minExposureIndex: Int = 0,
    val maxExposureIndex: Int = 0,
    val exposureStepEv: Float = 0f,
    val supportedVideoQualities: List<VideoQualityPreset> = emptyList(),
    val supportsManualSensorControls: Boolean = false,
    val minIso: Int = 0,
    val maxIso: Int = 0,
    val minExposureTimeNs: Long = 0L,
    val maxExposureTimeNs: Long = 0L,
    val minimumFocusDistanceDiopters: Float = 0f,
    val supportsRawCapture: Boolean = false,
    val supportsPortraitMode: Boolean = false,
    val supportsUltraHdr: Boolean = false,
    val supportsConcurrentCameras: Boolean = false,
    val supportsLowLightBoost: Boolean = false,
    val supportsImageAnalysis: Boolean = false,
    val supportsHighQualityEffects: Boolean = false,
    /** Highest actual high-speed frame rates reported by CameraX for this active lens. */
    val supportedSlowMotionFps: List<Int> = emptyList(),
    val supportedProWhiteBalance: List<ProWhiteBalance> = emptyList()
)
