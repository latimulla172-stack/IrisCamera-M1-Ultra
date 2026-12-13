package com.iriscamera.app.engine

import com.iriscamera.app.logging.IrisLogger

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import androidx.camera.core.CameraInfo
import androidx.camera.core.DynamicRange
import androidx.camera.core.Preview
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.HighSpeedVideoSessionConfig
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import com.iriscamera.app.state.VideoQualityPreset
import java.util.concurrent.Executor

import android.util.Range

/** Owns the VideoCapture<Recorder> use case and the active Recording. */
class VideoCaptureController(
    context: Context,
    private val mediaStorageHelper: MediaStorageHelper,
    private val permissionManager: PermissionManager,
    private val callbackExecutor: Executor
) {

    /** Invoked on the callback executor, not the main thread. */
    interface Callbacks {
        fun onRecordingStarted(audioActive: Boolean)
        fun onDurationChanged(seconds: Long)
        fun onRecordingPaused()
        fun onRecordingResumed()
        fun onRecordingFinished(savedUri: Uri?, errorMessage: String?)
    }

    private val appContext: Context = context.applicationContext

    @Volatile
    private var videoCapture: VideoCapture<Recorder>? = null

    @Volatile
    private var activeRecording: Recording? = null

    @Volatile
    private var audioActive: Boolean = false

    val isRecording: Boolean get() = activeRecording != null
    val isAudioTrackActive: Boolean get() = activeRecording != null && audioActive

    fun buildUseCase(preset: VideoQualityPreset, targetRotation: Int): VideoCapture<Recorder> {
        val ordered = when (preset) {
            VideoQualityPreset.UHD_4K -> listOf(Quality.UHD, Quality.FHD, Quality.HD, Quality.SD)
            VideoQualityPreset.FHD_1080P -> listOf(Quality.FHD, Quality.HD, Quality.SD)
            VideoQualityPreset.HD_720P -> listOf(Quality.HD, Quality.SD)
        }
        val selector = QualitySelector.fromOrderedList(
            ordered,
            FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
        )
        val recorder = Recorder.Builder().setQualitySelector(selector).build()
        val useCase = VideoCapture.Builder<Recorder>(recorder)
            .setTargetRotation(targetRotation)
            .build()
        videoCapture = useCase
        return useCase
    }

    fun setTargetRotation(rotation: Int) {
        videoCapture?.targetRotation = rotation
    }

    data class HighSpeedSession(
        val config: HighSpeedVideoSessionConfig,
        val frameRateRange: Range<Int>
    )

    /** Builds a genuine CameraX high-speed slow-motion session, or returns null if unsupported. */
    fun buildHighSpeedSlowMotionSession(
        cameraInfo: CameraInfo,
        preview: Preview,
        targetRotation: Int,
        preferredFps: Int
    ): HighSpeedSession? {
        val capabilities = Recorder.getHighSpeedVideoCapabilities(cameraInfo) ?: return null
        val qualities = capabilities.getSupportedQualities(DynamicRange.SDR)
        if (qualities.isEmpty()) return null

        val recorder = Recorder.Builder()
            .setQualitySelector(QualitySelector.fromOrderedList(qualities))
            .build()
        val capture = VideoCapture.Builder<Recorder>(recorder)
            .setTargetRotation(targetRotation)
            .build()
        val builder = HighSpeedVideoSessionConfig.Builder(capture)
            .setPreview(preview)
            .setSlowMotionEnabled(true)
        val supportedRanges = cameraInfo.getSupportedFrameRateRanges(builder.build())
            .filter { it.upper >= 120 }
        // Prefer the exact advertised frame rate selected in the UI. If the device only
        // exposes a variable range, choose the narrowest compatible range whose upper bound
        // reaches the requested rate. Never fabricate an unsupported FPS value.
        val selectedRange = supportedRanges.firstOrNull {
            it.lower == preferredFps && it.upper == preferredFps
        } ?: supportedRanges.filter { it.upper == preferredFps }
            .minByOrNull { it.upper - it.lower }
            ?: supportedRanges.filter { it.upper >= preferredFps }
                .minByOrNull { it.upper - it.lower }
            ?: supportedRanges.maxWithOrNull(compareBy<Range<Int>> { it.upper }.thenBy { it.lower })
            ?: return null

        builder.setFrameRateRange(selectedRange)
        videoCapture = capture
        return HighSpeedSession(builder.build(), selectedRange)
    }

    /** Starts recording. Audio is enabled only when RECORD_AUDIO is granted. */
    @SuppressLint("MissingPermission")
    fun start(callbacks: Callbacks, startMuted: Boolean): Boolean {
        val capture = videoCapture
        if (capture == null) {
            callbacks.onRecordingFinished(null, "Video pipeline is not ready.")
            return false
        }
        if (activeRecording != null) return false
        if (!mediaStorageHelper.hasEnoughStorage(MediaStorageHelper.MIN_VIDEO_STORAGE_BYTES)) {
            callbacks.onRecordingFinished(null, "Not enough storage space to record video.")
            return false
        }

        val withAudio = permissionManager.hasAudioPermission()
        try {
            var pending = capture.output.prepareRecording(
                appContext,
                mediaStorageHelper.buildVideoOutputOptions()
            )
            if (withAudio) {
                pending = pending.withAudioEnabled()
            }
            audioActive = withAudio
            val recording = pending.start(callbackExecutor) { event -> handleEvent(event, callbacks) }
            activeRecording = recording
            if (withAudio && startMuted) {
                recording.mute(true)
            }
        } catch (e: Exception) {
            IrisLogger.failure("video", "start_recording", e)
            activeRecording = null
            callbacks.onRecordingFinished(null, "Could not start recording: ${e.message ?: "unknown error"}")
            return false
        }
        return true
    }

    fun pause() {
        activeRecording?.pause()
    }

    fun resume() {
        activeRecording?.resume()
    }

    fun setMuted(muted: Boolean) {
        if (audioActive) {
            activeRecording?.mute(muted)
        }
    }

    /** Requests a graceful stop; the Finalize event completes asynchronously. */
    fun stop() {
        activeRecording?.stop()
    }

    /** Stops any recording and forgets the use case. Safe to call repeatedly. */
    fun release() {
        activeRecording?.stop()
        videoCapture = null
    }

    private fun handleEvent(event: VideoRecordEvent, callbacks: Callbacks) {
        when (event) {
            is VideoRecordEvent.Start -> callbacks.onRecordingStarted(audioActive)
            is VideoRecordEvent.Status ->
                callbacks.onDurationChanged(event.recordingStats.recordedDurationNanos / NANOS_PER_SECOND)
            is VideoRecordEvent.Pause -> callbacks.onRecordingPaused()
            is VideoRecordEvent.Resume -> callbacks.onRecordingResumed()
            is VideoRecordEvent.Finalize -> {
                activeRecording = null
                val uri = event.outputResults.outputUri
                val usable = uri != Uri.EMPTY
                if (!event.hasError()) {
                    callbacks.onRecordingFinished(if (usable) uri else null, null)
                } else when (event.error) {
                    VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED,
                    VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED,
                    VideoRecordEvent.Finalize.ERROR_SOURCE_INACTIVE ->
                        callbacks.onRecordingFinished(if (usable) uri else null, null)
                    else -> callbacks.onRecordingFinished(null, describe(event.error))
                }
            }
            else -> Unit
        }
    }

    private fun describe(error: Int): String = when (error) {
        VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE -> "Recording stopped: storage is full."
        VideoRecordEvent.Finalize.ERROR_INVALID_OUTPUT_OPTIONS -> "Recording failed: invalid output location."
        VideoRecordEvent.Finalize.ERROR_ENCODING_FAILED -> "Recording failed: the encoder reported an error."
        VideoRecordEvent.Finalize.ERROR_RECORDER_ERROR -> "Recording failed: the recorder reported an error."
        VideoRecordEvent.Finalize.ERROR_NO_VALID_DATA -> "Recording was too short to save."
        else -> "Recording failed (code $error)."
    }

    private companion object {
        const val NANOS_PER_SECOND = 1_000_000_000L
    }
}
