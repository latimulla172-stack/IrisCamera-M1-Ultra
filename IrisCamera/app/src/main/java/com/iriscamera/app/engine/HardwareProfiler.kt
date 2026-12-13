package com.iriscamera.app.engine

import com.iriscamera.app.logging.IrisLogger

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.core.DynamicRange
import androidx.camera.video.HighSpeedVideoSessionConfig
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import com.iriscamera.app.state.DeviceCapabilities
import com.iriscamera.app.state.HardwareTier
import com.iriscamera.app.state.ProWhiteBalance
import com.iriscamera.app.state.VideoQualityPreset

/** Inspects the active camera at runtime and returns an immutable DeviceCapabilities. */
class HardwareProfiler(context: Context) {
    private val appContext = context.applicationContext

    /** Returns (hasBack, hasFront). Never throws. */
    fun detectLenses(provider: ProcessCameraProvider): Pair<Boolean, Boolean> {
        val back = safeHasCamera(provider, CameraSelector.DEFAULT_BACK_CAMERA)
        val front = safeHasCamera(provider, CameraSelector.DEFAULT_FRONT_CAMERA)
        return back to front
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun profile(provider: ProcessCameraProvider, camera: Camera?): DeviceCapabilities {
        val (hasBack, hasFront) = detectLenses(provider)
        if (camera == null) {
            return DeviceCapabilities(hasBackCamera = hasBack, hasFrontCamera = hasFront)
        }

        val info = camera.cameraInfo
        val zoom = info.zoomState.value
        val exposure = info.exposureState
        val exposureSupported = exposure.isExposureCompensationSupported
        val range = exposure.exposureCompensationRange

        val camera2Info = try {
            Camera2CameraInfo.from(info)
        } catch (e: Exception) {
            null
        }
        val level = camera2Info?.getCameraCharacteristic(
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL
        )
        val capabilities = camera2Info?.getCameraCharacteristic(
            CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES
        )

        val supportsManual = capabilities?.contains(
            CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR
        ) ?: false
        val supportsRaw = capabilities?.contains(
            CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_RAW
        ) ?: false

        val sensitivityRange = camera2Info?.getCameraCharacteristic(
            CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE
        )
        val exposureTimeRange = camera2Info?.getCameraCharacteristic(
            CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE
        )
        val minimumFocusDistance = camera2Info?.getCameraCharacteristic(
            CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE
        ) ?: 0f
        val awbModes = camera2Info?.getCameraCharacteristic(
            CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES
        )?.toSet().orEmpty()
        val supportedWhiteBalance = ProWhiteBalance.values().filter { it.camera2Mode in awbModes }

        val qualities = try {
            QualitySelector.getSupportedQualities(info).mapNotNull { quality ->
                when (quality) {
                    Quality.UHD -> VideoQualityPreset.UHD_4K
                    Quality.FHD -> VideoQualityPreset.FHD_1080P
                    Quality.HD -> VideoQualityPreset.HD_720P
                    else -> null
                }
            }.distinct()
        } catch (e: Exception) {
            emptyList()
        }

        return DeviceCapabilities(
            hardwareTier = tierFor(level),
            hasBackCamera = hasBack,
            hasFrontCamera = hasFront,
            hasFlashUnit = info.hasFlashUnit(),
            minZoomRatio = zoom?.minZoomRatio ?: 1f,
            maxZoomRatio = zoom?.maxZoomRatio ?: 1f,
            minExposureIndex = if (exposureSupported) range.lower else 0,
            maxExposureIndex = if (exposureSupported) range.upper else 0,
            exposureStepEv = if (exposureSupported) exposure.exposureCompensationStep.toFloat() else 0f,
            supportedVideoQualities = qualities,
            supportsManualSensorControls = supportsManual && sensitivityRange != null && exposureTimeRange != null,
            minIso = sensitivityRange?.lower ?: 0,
            maxIso = sensitivityRange?.upper ?: 0,
            minExposureTimeNs = exposureTimeRange?.lower ?: 0L,
            maxExposureTimeNs = exposureTimeRange?.upper ?: 0L,
            minimumFocusDistanceDiopters = minimumFocusDistance,
            supportsRawCapture = supportsRaw,
            // ImageAnalysis is a standard CameraX use case; concurrent sessions are reported
            // only when Android's package feature explicitly advertises the capability.
            supportsImageAnalysis = true,
            supportsConcurrentCameras = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_CONCURRENT),
            // These remain false until a real portrait/depth or Ultra HDR capture pipeline is bound.
            supportsPortraitMode = false,
            supportsUltraHdr = false,
            supportsLowLightBoost = false,
            supportsHighQualityEffects = false,
            supportedSlowMotionFps = supportedSlowMotionFrameRates(info),
            supportedProWhiteBalance = supportedWhiteBalance
        )
    }

    /**
     * Uses CameraX's high-speed session capability query. It intentionally returns no rates
     * unless the active camera reports a compatible high-speed profile and frame-rate range.
     */
    private fun supportedSlowMotionFrameRates(info: androidx.camera.core.CameraInfo): List<Int> {
        return try {
            val highSpeed = Recorder.getHighSpeedVideoCapabilities(info) ?: return emptyList()
            val quality = highSpeed.getSupportedQualities(DynamicRange.SDR).firstOrNull()
                ?: return emptyList()
            val recorder = Recorder.Builder()
                .setQualitySelector(QualitySelector.from(quality))
                .build()
            val videoCapture = VideoCapture.Builder<Recorder>(recorder).build()
            val config = HighSpeedVideoSessionConfig.Builder(videoCapture).setSlowMotionEnabled(true).build()
            info.getSupportedFrameRateRanges(config)
                .filter { it.upper >= 120 }
                .map { it.upper }
                .distinct()
                .sorted()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun tierFor(level: Int?): HardwareTier = when (level) {
        CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> HardwareTier.LEGACY
        CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> HardwareTier.LIMITED
        CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> HardwareTier.FULL
        CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> HardwareTier.LEVEL_3
        CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> HardwareTier.EXTERNAL
        else -> HardwareTier.UNKNOWN
    }

    private fun safeHasCamera(provider: ProcessCameraProvider, selector: CameraSelector): Boolean =
        try {
            provider.hasCamera(selector)
        } catch (e: Exception) {
            IrisLogger.failure("hardware", "camera_availability", e)
            false
        }
}
