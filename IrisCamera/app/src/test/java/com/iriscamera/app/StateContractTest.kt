package com.iriscamera.app

import com.iriscamera.app.state.AspectRatioPreset
import com.iriscamera.app.state.CameraMode
import com.iriscamera.app.state.CameraUiState
import com.iriscamera.app.state.DeviceCapabilities
import com.iriscamera.app.state.HardwareTier
import com.iriscamera.app.state.IrisFlashMode
import com.iriscamera.app.state.LensFacing
import com.iriscamera.app.state.VideoQualityPreset
import com.iriscamera.app.state.ProWhiteBalance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class StateContractTest {

    @Test
    fun defaultUiStateIsSafeBeforeAnyHardwareIsTouched() {
        val state = CameraUiState()
        assertFalse(state.hasCameraPermission)
        assertFalse(state.isPreviewReady)
        assertFalse(state.previewStreaming)
        assertFalse(state.classicModeSwitching)
        assertFalse(state.isRecording)
        assertFalse(state.isCapturingPhoto)
        assertEquals(CameraMode.PHOTO, state.mode)
        assertEquals(LensFacing.BACK, state.lensFacing)
        assertEquals(IrisFlashMode.OFF, state.flashMode)
        assertEquals(ProWhiteBalance.AUTO, state.proWhiteBalance)
        assertEquals(AspectRatioPreset.RATIO_4_3, state.aspectRatio)
        assertEquals(VideoQualityPreset.FHD_1080P, state.videoQuality)
        assertEquals(1f, state.zoomRatio, 0f)
        assertEquals(0L, state.shutterPulseId)
        assertNull(state.lastSavedMediaUri)
        assertNull(state.errorMessage)
    }

    @Test
    fun defaultCapabilitiesClaimNothing() {
        val caps = DeviceCapabilities()
        assertEquals(HardwareTier.UNKNOWN, caps.hardwareTier)
        assertFalse(caps.hasFlashUnit)
        assertFalse(caps.supportsManualSensorControls)
        assertFalse(caps.supportsRawCapture)
        assertFalse(caps.supportsPortraitMode)
        assertFalse(caps.supportsUltraHdr)
        assertFalse(caps.supportsConcurrentCameras)
        assertEquals(emptyList<Int>(), caps.supportedSlowMotionFps)
        assertEquals(emptyList<ProWhiteBalance>(), caps.supportedProWhiteBalance)
        assertEquals(emptyList<VideoQualityPreset>(), caps.supportedVideoQualities)
        assertEquals(0, caps.minExposureIndex)
        assertEquals(0, caps.maxExposureIndex)
    }

    @Test
    fun copyDoesNotMutateOriginal() {
        val original = CameraUiState()
        val changed = original.copy(shutterPulseId = original.shutterPulseId + 1, isRecording = true)
        assertEquals(0L, original.shutterPulseId)
        assertFalse(original.isRecording)
        assertEquals(1L, changed.shutterPulseId)
    }
}
