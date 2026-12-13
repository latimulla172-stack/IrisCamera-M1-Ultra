package com.iriscamera.app.engine

import com.iriscamera.app.logging.IrisLogger

import android.hardware.camera2.CaptureRequest
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.FocusMeteringAction
import androidx.camera.view.PreviewView
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit

/**
 * Safe wrapper over the bound Camera's CameraControl. Every call is a no-op (returns null/false)
 * when no camera is attached. Must be used from the main thread.
 *
 * @param callbackExecutor executor for future completion listeners (use the main executor).
 * @param onFocusLockChanged invoked on the main thread when the AF/AE lock indicator changes.
 */
class CameraControlsController(
    private val callbackExecutor: Executor,
    private val onFocusLockChanged: (Boolean) -> Unit
) {

    private var camera: Camera? = null
    private val handler = Handler(Looper.getMainLooper())
    private val focusReleaseRunnable = Runnable { onFocusLockChanged(false) }

    fun attach(camera: Camera) {
        this.camera = camera
    }

    fun detach() {
        handler.removeCallbacks(focusReleaseRunnable)
        camera = null
        onFocusLockChanged(false)
    }

    /** Returns the clamped ratio that was requested, or null if unavailable. */
    fun setZoomRatio(ratio: Float): Float? {
        val cam = camera ?: return null
        if (ratio.isNaN()) return null
        val zoom = cam.cameraInfo.zoomState.value ?: return null
        val clamped = ratio.coerceIn(zoom.minZoomRatio, zoom.maxZoomRatio)
        cam.cameraControl.setZoomRatio(clamped).consume()
        return clamped
    }

    /** [fraction] is 0..1 across the supported zoom range. Returns the clamped fraction. */
    fun setLinearZoom(fraction: Float): Float? {
        val cam = camera ?: return null
        if (fraction.isNaN()) return null
        val clamped = fraction.coerceIn(0f, 1f)
        cam.cameraControl.setLinearZoom(clamped).consume()
        return clamped
    }

    /** Returns the clamped exposure index, or null if exposure compensation is unsupported. */
    fun setExposureIndex(index: Int): Int? {
        val cam = camera ?: return null
        val exposure = cam.cameraInfo.exposureState
        if (!exposure.isExposureCompensationSupported) return null
        val range = exposure.exposureCompensationRange
        val clamped = index.coerceIn(range.lower, range.upper)
        cam.cameraControl.setExposureCompensationIndex(clamped).consume()
        return clamped
    }

    /** Returns false when there is no camera or the lens has no flash unit. */
    fun setTorchEnabled(enabled: Boolean): Boolean {
        val cam = camera ?: return false
        if (!cam.cameraInfo.hasFlashUnit()) return false
        cam.cameraControl.enableTorch(enabled).consume()
        return true
    }

    /**
     * Combined AF + AE metering at a view coordinate, auto-cancelling after 3 seconds.
     * Returns false if focus metering is not possible right now.
     */
    fun tapToFocus(x: Float, y: Float, previewView: PreviewView): Boolean {
        val cam = camera ?: return false
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(
            point,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
        ).setAutoCancelDuration(AUTO_CANCEL_SECONDS, TimeUnit.SECONDS).build()

        if (!cam.cameraInfo.isFocusMeteringSupported(action)) return false

        handler.removeCallbacks(focusReleaseRunnable)
        onFocusLockChanged(true)
        val future = cam.cameraControl.startFocusAndMetering(action)
        future.addListener({
            try {
                val result = future.get()
                if (!result.isFocusSuccessful) {
                    onFocusLockChanged(false)
                }
            } catch (e: Exception) {
                onFocusLockChanged(false)
            }
        }, callbackExecutor)
        handler.postDelayed(focusReleaseRunnable, TimeUnit.SECONDS.toMillis(AUTO_CANCEL_SECONDS))
        return true
    }

    fun cancelFocusAndMetering() {
        handler.removeCallbacks(focusReleaseRunnable)
        camera?.cameraControl?.cancelFocusAndMetering()?.consume()
        onFocusLockChanged(false)
    }

    /**
     * Extension hook for Pro Manual Mode. Merges Camera2 capture request options (for example
     * SENSOR_SENSITIVITY, SENSOR_EXPOSURE_TIME, LENS_FOCUS_DISTANCE with CONTROL_AE_MODE off)
     * into every repeating request. Returns false when no camera is attached.
     */
    @OptIn(ExperimentalCamera2Interop::class)
    fun applyCamera2Options(configure: CaptureRequestOptions.Builder.() -> Unit): Boolean {
        val cam = camera ?: return false
        val options = CaptureRequestOptions.Builder().apply(configure).build()
        Camera2CameraControl.from(cam.cameraControl).addCaptureRequestOptions(options).consume()
        return true
    }

    /** Applies real manual ISO, shutter and focus values; reports completion on callbackExecutor. */
    @OptIn(ExperimentalCamera2Interop::class)
    fun applyManualSensorControls(
        iso: Int,
        exposureTimeNs: Long,
        focusDistanceDiopters: Float,
        onComplete: (Boolean) -> Unit
    ): Boolean {
        val cam = camera ?: return false
        return try {
            val options = CaptureRequestOptions.Builder()
                .setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
                .setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, iso)
                .setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, exposureTimeNs)
                .setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                .setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, focusDistanceDiopters)
                .build()
            val future = Camera2CameraControl.from(cam.cameraControl).addCaptureRequestOptions(options)
            future.addListener({ onComplete(runCatching { future.get(); true }.getOrDefault(false)) }, callbackExecutor)
            true
        } catch (_: Exception) {
            false
        }
    }


    /** Applies a Camera2 auto-white-balance preset and reports the result on callbackExecutor. */
    @OptIn(ExperimentalCamera2Interop::class)
    fun applyWhiteBalanceMode(mode: Int, onComplete: (Boolean) -> Unit): Boolean {
        val cam = camera ?: return false
        return try {
            val options = CaptureRequestOptions.Builder()
                .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, mode)
                .build()
            val future = Camera2CameraControl.from(cam.cameraControl).addCaptureRequestOptions(options)
            future.addListener({ onComplete(runCatching { future.get(); true }.getOrDefault(false)) }, callbackExecutor)
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Removes everything previously set through [applyCamera2Options]. */
    @OptIn(ExperimentalCamera2Interop::class)
    fun clearCamera2Options(): Boolean {
        val cam = camera ?: return false
        Camera2CameraControl.from(cam.cameraControl).clearCaptureRequestOptions().consume()
        return true
    }

    /** Swallows cancellation/closed-camera failures so they never crash the app. */
    private fun <T> ListenableFuture<T>.consume() {
        addListener({
            try {
                get()
            } catch (e: Exception) {
                IrisLogger.failure("camera_controls", "camera_future", e)
                // Camera closed or operation superseded; expected during rebinding.
            }
        }, callbackExecutor)
    }

    private companion object {
        const val AUTO_CANCEL_SECONDS = 3L
    }
}
