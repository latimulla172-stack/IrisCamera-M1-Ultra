package com.iriscamera.app.engine

import android.net.Uri
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import com.iriscamera.app.state.AspectRatioPreset
import com.iriscamera.app.state.IrisFlashMode
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean

/** Owns the ImageCapture use case and the single in-flight capture. */
class PhotoCaptureController(
    private val mediaStorageHelper: MediaStorageHelper,
    private val callbackExecutor: Executor
) {

    @Volatile
    private var imageCapture: ImageCapture? = null
    private val captureInFlight = AtomicBoolean(false)

    fun buildUseCase(
        aspectRatio: AspectRatioPreset,
        flashMode: IrisFlashMode,
        targetRotation: Int
    ): ImageCapture {
        val resolutionSelector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(aspectRatioStrategyFor(aspectRatio))
            .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
            .build()
        val useCase = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setResolutionSelector(resolutionSelector)
            .setFlashMode(toCameraXFlashMode(flashMode))
            .setTargetRotation(targetRotation)
            .build()
        captureInFlight.set(false)
        imageCapture = useCase
        return useCase
    }

    fun setTargetRotation(rotation: Int) {
        imageCapture?.targetRotation = rotation
    }

    fun setFlashMode(flashMode: IrisFlashMode) {
        imageCapture?.flashMode = toCameraXFlashMode(flashMode)
    }

    /**
     * Starts a capture. [onCaptureStarted] fires immediately (before any disk write). The saved
     * or failure callback arrives later on the camera executor. Returns false if a capture is
     * already in flight or the pipeline is not ready.
     */
    fun capture(
        onCaptureStarted: () -> Unit,
        onSaved: (Uri) -> Unit,
        onFailure: (String) -> Unit
    ): Boolean {
        val useCase = imageCapture
        if (useCase == null) {
            onFailure("Photo pipeline is not ready.")
            return false
        }
        if (!captureInFlight.compareAndSet(false, true)) {
            return false
        }
        if (!mediaStorageHelper.hasEnoughStorage(MediaStorageHelper.MIN_PHOTO_STORAGE_BYTES)) {
            captureInFlight.set(false)
            onFailure("Not enough storage space to save a photo.")
            return false
        }

        onCaptureStarted()
        try {
            useCase.takePicture(
                mediaStorageHelper.buildPhotoOutputOptions(),
                callbackExecutor,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        captureInFlight.set(false)
                        val uri = outputFileResults.savedUri
                        if (uri != null) {
                            onSaved(uri)
                        } else {
                            onFailure("Photo was saved but its location is unknown.")
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        captureInFlight.set(false)
                        onFailure(describe(exception))
                    }
                }
            )
        } catch (e: Exception) {
            captureInFlight.set(false)
            onFailure("Could not take photo: ${e.message ?: "unknown error"}")
            return false
        }
        return true
    }

    fun release() {
        imageCapture = null
        captureInFlight.set(false)
    }

    private fun describe(exception: ImageCaptureException): String =
        when (exception.imageCaptureError) {
            ImageCapture.ERROR_FILE_IO -> "Could not save the photo. Check available storage."
            ImageCapture.ERROR_CAMERA_CLOSED -> "Capture cancelled because the camera closed."
            ImageCapture.ERROR_INVALID_CAMERA -> "The camera is not available."
            ImageCapture.ERROR_CAPTURE_FAILED -> "Photo capture failed. Please try again."
            else -> "Photo capture failed: ${exception.message ?: "unknown error"}"
        }

    private fun toCameraXFlashMode(mode: IrisFlashMode): Int = when (mode) {
        IrisFlashMode.OFF -> ImageCapture.FLASH_MODE_OFF
        IrisFlashMode.ON -> ImageCapture.FLASH_MODE_ON
        IrisFlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
    }

    companion object {
        /** Shared by Preview and ImageCapture so both use the same frame shape. */
        fun aspectRatioStrategyFor(preset: AspectRatioPreset): AspectRatioStrategy = when (preset) {
            AspectRatioPreset.RATIO_4_3 -> AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
            AspectRatioPreset.RATIO_16_9 -> AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY
        }
    }
}
