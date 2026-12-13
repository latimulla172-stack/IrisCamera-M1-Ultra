package com.iriscamera.app.state

import androidx.camera.view.PreviewView

/** Every callback a UI can invoke. All callbacks must be invoked on the main thread. */
data class CameraActions(
    val onBindPreview: (PreviewView) -> Unit,
    val onRequestCameraPermission: () -> Unit,
    val onRequestAudioPermission: () -> Unit,
    val onOpenAppSettings: () -> Unit,
    val onTakePhoto: () -> Unit,
    val onToggleVideoRecording: () -> Unit,
    val onTogglePauseRecording: () -> Unit,
    val onSwitchMode: (CameraMode) -> Unit,
    val onSwitchLens: () -> Unit,
    val onCycleFlash: () -> Unit,
    val onSetFlashMode: (IrisFlashMode) -> Unit,
    val onToggleTorch: () -> Unit,
    val onSetAspectRatio: (AspectRatioPreset) -> Unit,
    val onSetVideoQuality: (VideoQualityPreset) -> Unit,
    val onSetZoomRatio: (Float) -> Unit,
    val onSetLinearZoom: (Float) -> Unit,
    val onTapToFocus: (x: Float, y: Float, previewView: PreviewView) -> Unit,
    val onResetFocusAndExposure: () -> Unit,
    val onSetExposureIndex: (Int) -> Unit,
    val onSetAudioMuted: (Boolean) -> Unit,
    val onApplyProControls: (iso: Int, exposureTimeNs: Long, focusDistanceDiopters: Float) -> Unit,
    val onSetProWhiteBalance: (ProWhiteBalance) -> Unit,
    val onSetSlowMotionFps: (Int) -> Unit,
    val onClearProControls: () -> Unit,
    val onClearError: () -> Unit
) {
    companion object {
        /** All-no-op instance for previews and tests. */
        val NoOp = CameraActions(
            onBindPreview = {},
            onRequestCameraPermission = {},
            onRequestAudioPermission = {},
            onOpenAppSettings = {},
            onTakePhoto = {},
            onToggleVideoRecording = {},
            onTogglePauseRecording = {},
            onSwitchMode = {},
            onSwitchLens = {},
            onCycleFlash = {},
            onSetFlashMode = {},
            onToggleTorch = {},
            onSetAspectRatio = {},
            onSetVideoQuality = {},
            onSetZoomRatio = {},
            onSetLinearZoom = {},
            onTapToFocus = { _, _, _ -> },
            onResetFocusAndExposure = {},
            onSetExposureIndex = {},
            onSetAudioMuted = {},
            onApplyProControls = { _, _, _ -> },
            onSetProWhiteBalance = {},
            onSetSlowMotionFps = {},
            onClearProControls = {},
            onClearError = {}
        )
    }
}
