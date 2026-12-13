package com.iriscamera.app.engine

import com.iriscamera.app.logging.IrisLogger
import com.iriscamera.app.platform.IrisPerformanceProfiler

import android.content.Context
import android.net.Uri
import androidx.annotation.MainThread
import androidx.camera.core.Camera
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.Preview
import androidx.camera.core.TorchState
import androidx.camera.core.ZoomState
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import com.iriscamera.app.state.AspectRatioPreset
import com.iriscamera.app.state.CameraMode
import com.iriscamera.app.state.CameraUiState
import com.iriscamera.app.state.IrisFlashMode
import com.iriscamera.app.state.LensFacing
import com.iriscamera.app.state.ProWhiteBalance
import com.iriscamera.app.state.VideoQualityPreset
import com.iriscamera.app.state.isPhotoCapture
import com.iriscamera.app.state.isVideoCapture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ExecutorService

/**
 * Central orchestrator. Public functions must be called on the main thread. State is published
 * through [uiState]; internal callbacks from camera threads only touch the thread-safe state flow.
 */
class IrisCameraEngine(
    context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val permissionManager: PermissionManager,
    private val hardwareProfiler: HardwareProfiler,
    private val mediaStorageHelper: MediaStorageHelper,
    /** Ownership transfers to the engine, which shuts it down in [release]. */
    private val cameraExecutor: ExecutorService
) {

    private val appContext: Context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainExecutor = ContextCompat.getMainExecutor(appContext)
    private val modeSwitchMutex = Mutex()
    private val performanceProfiler = IrisPerformanceProfiler(appContext)
    private var postPreviewInitializationStarted = false

    private val controls = CameraControlsController(mainExecutor) { locked ->
        mutate { copy(focusLocked = locked) }
    }
    private val photoController = PhotoCaptureController(mediaStorageHelper, cameraExecutor)
    private val videoController =
        VideoCaptureController(appContext, mediaStorageHelper, permissionManager, cameraExecutor)
    private val orientationMonitor = OrientationMonitor(appContext) { rotation, degrees ->
        photoController.setTargetRotation(rotation)
        videoController.setTargetRotation(rotation)
        mutate { copy(deviceRotationDegrees = degrees) }
    }

    private val _uiState = MutableStateFlow(
        CameraUiState(
            hasCameraPermission = permissionManager.hasCameraPermission(),
            hasAudioPermission = permissionManager.hasAudioPermission(),
            hasLegacyStoragePermission = permissionManager.hasLegacyStoragePermission(),
            isAudioMuted = !permissionManager.hasAudioPermission()
        )
    )
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private var cameraProvider: ProcessCameraProvider? = null
    private var previewView: PreviewView? = null
    private var observedPreviewView: PreviewView? = null
    private var observedCameraInfo: CameraInfo? = null
    private var userMuted = false
    private var cameraErrorActive = false
    private var released = false

    private val zoomObserver = Observer<ZoomState> { zoom ->
        mutate { copy(zoomRatio = zoom.zoomRatio) }
    }
    private val torchObserver = Observer<Int> { torch ->
        mutate { copy(isTorchEnabled = torch == TorchState.ON) }
    }
    private val cameraStateObserver = Observer<CameraState> { cameraState ->
        handleCameraState(cameraState)
    }
    private val streamObserver = Observer<PreviewView.StreamState> { stream ->
        val streaming = stream == PreviewView.StreamState.STREAMING
        mutate { copy(isPreviewReady = streaming, previewStreaming = streaming) }
        if (streaming) {
            performanceProfiler.onPreviewStreaming()
            if (!postPreviewInitializationStarted) {
                postPreviewInitializationStarted = true
                scope.launch {
                    runCatching { mediaStorageHelper.loadLatestSavedMediaUri() }
                        .onSuccess { latest -> mutate { copy(lastSavedMediaUri = lastSavedMediaUri ?: latest) } }
                        .onFailure { IrisLogger.failure("camera_engine", "deferred_gallery_thumbnail", it) }
                }
            }
        }
    }

    private val lifecycleObserver = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) {
            orientationMonitor.start()
        }

        override fun onStop(owner: LifecycleOwner) {
            videoController.stop()
            orientationMonitor.stop()
        }
    }

    private val videoCallbacks = object : VideoCaptureController.Callbacks {
        override fun onRecordingStarted(audioActive: Boolean) {
            mutate {
                copy(
                    isRecording = true,
                    isRecordingPaused = false,
                    recordingDurationSeconds = 0L,
                    isAudioMuted = !audioActive || userMuted
                )
            }
        }

        override fun onDurationChanged(seconds: Long) {
            mutate { copy(recordingDurationSeconds = seconds) }
        }

        override fun onRecordingPaused() {
            mutate { copy(isRecordingPaused = true) }
        }

        override fun onRecordingResumed() {
            mutate { copy(isRecordingPaused = false) }
        }

        override fun onRecordingFinished(savedUri: Uri?, errorMessage: String?) {
            mutate {
                copy(
                    isRecording = false,
                    isRecordingPaused = false,
                    recordingDurationSeconds = 0L,
                    lastSavedMediaUri = savedUri?.toString() ?: lastSavedMediaUri,
                    errorMessage = errorMessage ?: this.errorMessage
                )
            }
        }
    }

    init {
        performanceProfiler.beginCameraStartup()
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        initializeProvider()
    }

    // ---------------------------------------------------------------- permissions

    /**
     * Re-reads permission state. Pass [cameraPermanentlyDenied] right after a permission result;
     * leave null to keep the previous value (it is cleared automatically once granted).
     */
    @MainThread
    fun refreshPermissions(cameraPermanentlyDenied: Boolean? = null) {
        if (released) return
        val hadCamera = _uiState.value.hasCameraPermission
        val hasCamera = permissionManager.hasCameraPermission()
        val hasAudio = permissionManager.hasAudioPermission()
        val hasStorage = permissionManager.hasLegacyStoragePermission()
        mutate {
            copy(
                hasCameraPermission = hasCamera,
                hasAudioPermission = hasAudio,
                hasLegacyStoragePermission = hasStorage,
                isCameraPermissionPermanentlyDenied = if (hasCamera) {
                    false
                } else {
                    cameraPermanentlyDenied ?: isCameraPermissionPermanentlyDenied
                },
                isAudioMuted = if (videoController.isRecording) {
                    userMuted || !videoController.isAudioTrackActive
                } else {
                    userMuted || !hasAudio
                }
            )
        }
        if (hasCamera && !hadCamera) {
            rebindSession()
        } else if (!hasCamera && hadCamera) {
            cameraProvider?.let { teardownSession(it) }
            mutate { copy(isPreviewReady = false) }
        }
    }

    // ---------------------------------------------------------------- session

    @MainThread
    fun bindPreview(view: PreviewView) {
        if (released || previewView === view) return
        detachStreamObserver()
        previewView = view
        scope.launch(Dispatchers.Main) { rebindSession() }
    }

    @MainThread
    fun switchMode(mode: CameraMode) {
        if (released || _uiState.value.mode == mode) return
        // Serialize mode changes. UI gestures may emit several candidates in quick succession;
        // only a committed selection is allowed to reconfigure the CameraX session.
        scope.launch(Dispatchers.Main.immediate) {
            modeSwitchMutex.withLock {
                if (released || _uiState.value.mode == mode) return@withLock
                val current = _uiState.value
                val supported = when (mode) {
                    CameraMode.SLOW_MOTION -> current.capabilities.supportedSlowMotionFps.isNotEmpty()
                    CameraMode.PRO -> current.capabilities.supportsManualSensorControls
                    CameraMode.PORTRAIT -> current.capabilities.supportsPortraitMode
                    CameraMode.PHOTO, CameraMode.VIDEO -> true
                }
                if (!supported) {
                    mutate { copy(errorMessage = "${mode.name.replace('_', ' ')} is not supported by the active camera.") }
                    return@withLock
                }
                if (current.isRecording || current.isCapturingPhoto || current.isSwitchingSession) {
                    mutate { copy(errorMessage = "Wait for the current capture or camera switch to finish.") }
                    return@withLock
                }
                if (current.mode == CameraMode.PRO && mode != CameraMode.PRO) {
                    controls.clearCamera2Options()
                    mutate { copy(isProControlsApplied = false, proWhiteBalance = ProWhiteBalance.AUTO) }
                }
                mutate { copy(mode = mode, isSwitchingSession = true, errorMessage = null) }
                rebindSession()
            }
        }
    }

    @MainThread
    fun switchLens() {
        if (released) return
        val current = _uiState.value
        val target = if (current.lensFacing == LensFacing.BACK) LensFacing.FRONT else LensFacing.BACK
        val available = if (target == LensFacing.FRONT) {
            current.capabilities.hasFrontCamera
        } else {
            current.capabilities.hasBackCamera
        }
        if (!available) {
            mutate { copy(errorMessage = "This device has no ${target.name.lowercase()} camera.") }
            return
        }
        mutate { copy(lensFacing = target) }
        if (!rebindSession()) {
            mutate { copy(lensFacing = current.lensFacing) }
            rebindSession()
        }
    }

    @MainThread
    fun setAspectRatio(preset: AspectRatioPreset) {
        if (released || _uiState.value.aspectRatio == preset) return
        mutate { copy(aspectRatio = preset) }
        if (_uiState.value.mode.isPhotoCapture) rebindSession()
    }

    @MainThread
    fun setVideoQuality(preset: VideoQualityPreset) {
        if (released || _uiState.value.videoQuality == preset) return
        mutate { copy(videoQuality = preset) }
        if (_uiState.value.mode.isVideoCapture && _uiState.value.mode != CameraMode.SLOW_MOTION) rebindSession()
    }

    /** Selects only a frame rate actually reported by the active camera's high-speed profile. */
    @MainThread
    fun setSlowMotionFps(fps: Int) {
        if (released) return
        val current = _uiState.value
        if (current.isRecording) {
            mutate { copy(errorMessage = "Stop recording before changing the slow-motion frame rate.") }
            return
        }
        if (fps !in current.capabilities.supportedSlowMotionFps) {
            mutate { copy(errorMessage = "That slow-motion frame rate is not supported by this camera.") }
            return
        }
        if (fps == current.selectedSlowMotionFps) return
        mutate { copy(selectedSlowMotionFps = fps, errorMessage = null) }
        if (current.mode == CameraMode.SLOW_MOTION) rebindSession()
    }

    // ---------------------------------------------------------------- photo

    @MainThread
    fun takePhoto() {
        val current = _uiState.value
        if (released || !current.mode.isPhotoCapture || current.isSwitchingSession ||
            current.isCapturingPhoto || !current.hasCameraPermission
        ) return
        if (!current.hasLegacyStoragePermission) {
            mutate { copy(errorMessage = "Storage permission is required to save photos.") }
            return
        }
        photoController.capture(
            onCaptureStarted = {
                mutate { copy(isCapturingPhoto = true, shutterPulseId = shutterPulseId + 1) }
            },
            onSaved = { uri ->
                mutate { copy(isCapturingPhoto = false, lastSavedMediaUri = uri.toString()) }
            },
            onFailure = { message ->
                mutate { copy(isCapturingPhoto = false, errorMessage = message) }
            }
        )
    }

    @MainThread
    fun setFlashMode(mode: IrisFlashMode) {
        if (released) return
        if (!_uiState.value.capabilities.hasFlashUnit) {
            mutate { copy(errorMessage = "This camera has no flash.") }
            return
        }
        mutate { copy(flashMode = mode) }
        photoController.setFlashMode(mode)
    }

    @MainThread
    fun cycleFlash() {
        val next = when (_uiState.value.flashMode) {
            IrisFlashMode.OFF -> IrisFlashMode.ON
            IrisFlashMode.ON -> IrisFlashMode.AUTO
            IrisFlashMode.AUTO -> IrisFlashMode.OFF
        }
        setFlashMode(next)
    }

    // ---------------------------------------------------------------- video

    @MainThread
    fun toggleVideoRecording() {
        val current = _uiState.value
        if (released || !current.mode.isVideoCapture || current.isSwitchingSession) return
        if (videoController.isRecording) {
            videoController.stop()
            return
        }
        if (!current.hasCameraPermission) return
        if (!current.hasLegacyStoragePermission) {
            mutate { copy(errorMessage = "Storage permission is required to save videos.") }
            return
        }
        if (!permissionManager.hasAudioPermission()) {
            mutate { copy(errorMessage = "Microphone permission denied. Recording without audio.") }
        }
        videoController.start(videoCallbacks, userMuted)
    }

    @MainThread
    fun togglePauseRecording() {
        if (released || !videoController.isRecording) return
        if (_uiState.value.isRecordingPaused) videoController.resume() else videoController.pause()
    }

    @MainThread
    fun setAudioMuted(muted: Boolean) {
        if (released) return
        if (videoController.isRecording && !videoController.isAudioTrackActive) {
            mutate { copy(isAudioMuted = true, errorMessage = "This recording started without an audio track. Enable microphone permission before the next recording.") }
            return
        }
        userMuted = muted
        videoController.setMuted(muted)
        mutate { copy(isAudioMuted = muted || !permissionManager.hasAudioPermission()) }
    }

    // ---------------------------------------------------------------- 3A

    @MainThread
    fun setZoomRatio(ratio: Float) {
        controls.setZoomRatio(ratio)?.let { applied -> mutate { copy(zoomRatio = applied) } }
    }

    @MainThread
    fun setLinearZoom(fraction: Float) {
        controls.setLinearZoom(fraction)
    }

    @MainThread
    fun setExposureIndex(index: Int) {
        controls.setExposureIndex(index)?.let { applied -> mutate { copy(exposureIndex = applied) } }
    }

    @MainThread
    fun toggleTorch() {
        if (released) return
        if (!controls.setTorchEnabled(!_uiState.value.isTorchEnabled)) {
            mutate { copy(errorMessage = "Torch is not available on this camera.") }
        }
    }

    @MainThread
    fun tapToFocus(x: Float, y: Float, view: PreviewView) {
        if (released) return
        controls.tapToFocus(x, y, view)
    }

    @MainThread
    fun resetFocusAndExposure() {
        if (released) return
        controls.cancelFocusAndMetering()
        controls.setExposureIndex(0)?.let { applied -> mutate { copy(exposureIndex = applied) } }
    }

    /** Applies real Camera2 manual sensor controls when the active lens advertises support. */
    @MainThread
    fun applyProControls(iso: Int, exposureTimeNs: Long, focusDistanceDiopters: Float) {
        if (released || _uiState.value.mode != CameraMode.PRO) return
        val caps = _uiState.value.capabilities
        if (!caps.supportsManualSensorControls) {
            mutate { copy(errorMessage = "Manual sensor controls are not supported by this camera.") }
            return
        }
        val safeIso = iso.coerceIn(caps.minIso, caps.maxIso)
        val safeExposure = exposureTimeNs.coerceIn(caps.minExposureTimeNs, caps.maxExposureTimeNs)
        val safeFocus = focusDistanceDiopters.coerceIn(0f, caps.minimumFocusDistanceDiopters)
        val queued = controls.applyManualSensorControls(safeIso, safeExposure, safeFocus) { applied ->
            if (applied) {
                mutate {
                    copy(
                        proIso = safeIso,
                        proExposureTimeNs = safeExposure,
                        proFocusDistanceDiopters = safeFocus,
                        isProControlsApplied = true,
                        errorMessage = null
                    )
                }
            } else {
                mutate { copy(errorMessage = "The camera rejected the requested manual settings.") }
            }
        }
        if (!queued) mutate { copy(errorMessage = "Manual controls could not be applied to the current camera session.") }
    }

    /** Applies an advertised Camera2 white-balance preset in Pro Mode. */
    @MainThread
    fun setProWhiteBalance(preset: ProWhiteBalance) {
        if (released || _uiState.value.mode != CameraMode.PRO) return
        if (preset !in _uiState.value.capabilities.supportedProWhiteBalance) {
            mutate { copy(errorMessage = "That white-balance preset is not supported by this lens.") }
            return
        }
        val queued = controls.applyWhiteBalanceMode(preset.camera2Mode) { applied ->
            if (applied) mutate { copy(proWhiteBalance = preset, errorMessage = null) }
            else mutate { copy(errorMessage = "The camera rejected the white-balance setting.") }
        }
        if (!queued) mutate { copy(errorMessage = "White balance could not be applied to the current camera session.") }
    }

    @MainThread
    fun clearProControls() {
        if (released) return
        controls.clearCamera2Options()
        mutate { copy(isProControlsApplied = false, proWhiteBalance = ProWhiteBalance.AUTO) }
    }

    val cameraControls: CameraControlsController get() = controls

    @MainThread
    fun clearError() {
        mutate { copy(errorMessage = null) }
    }

    // ---------------------------------------------------------------- teardown

    @MainThread
    fun release() {
        if (released) return
        released = true
        lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        orientationMonitor.stop()
        cameraProvider?.let { teardownSession(it) }
        detachStreamObserver()
        previewView = null
        photoController.release()
        videoController.release()
        scope.cancel()
        cameraExecutor.shutdown()
    }

    // ---------------------------------------------------------------- internals

    private fun mutate(block: CameraUiState.() -> CameraUiState) {
        _uiState.update { it.block() }
    }

    private fun initializeProvider() {
        val future = ProcessCameraProvider.getInstance(appContext)
        future.addListener(Runnable {
            if (released) return@Runnable
            try {
                val provider = future.get()
                cameraProvider = provider
                val (hasBack, hasFront) = hardwareProfiler.detectLenses(provider)
                mutate {
                    copy(capabilities = capabilities.copy(hasBackCamera = hasBack, hasFrontCamera = hasFront))
                }
                rebindSession()
            } catch (e: Exception) {
                IrisLogger.failure("camera_engine", "provider_initialization", e)
                mutate { copy(errorMessage = "Camera service is unavailable: ${e.message ?: "unknown error"}") }
            }
        }, mainExecutor)
    }

    /** Stops recording, detaches observers and unbinds everything. Main thread only. */
    private fun teardownSession(provider: ProcessCameraProvider) {
        videoController.stop()
        detachCameraObservers()
        controls.detach()
        try {
            provider.unbindAll()
        } catch (e: Exception) {
            IrisLogger.failure("camera_engine", "session_unbind", e)
            // Already unbound or provider shutting down.
        }
        photoController.release()
        videoController.release()
        mutate { copy(isCapturingPhoto = false, isTorchEnabled = false, focusLocked = false) }
    }

    /** Rebinds the camera for the current state. Returns true on success. */
    private fun rebindSession(): Boolean {
        if (released) return false
        val provider = cameraProvider ?: return false
        val view = previewView ?: return false
        if (!permissionManager.hasCameraPermission()) {
            teardownSession(provider)
            mutate { copy(isPreviewReady = false, isSwitchingSession = false) }
            return false
        }

        mutate { copy(isSwitchingSession = true, isPreviewReady = false) }
        teardownSession(provider)

        val lens = resolveLens(provider)
        if (lens == null) {
            mutate {
                copy(isSwitchingSession = false, errorMessage = "No camera is available on this device.")
            }
            return false
        }

        val snapshot = _uiState.value
        val selector = if (lens == LensFacing.FRONT) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
        val rotation = orientationMonitor.currentSurfaceRotation
        val previewAspect =
            if (snapshot.mode.isPhotoCapture) snapshot.aspectRatio else AspectRatioPreset.RATIO_16_9

        try {
            // CameraX high-speed sessions prohibit a preview resolution/aspect-ratio selector.
            val preview = if (snapshot.mode == CameraMode.SLOW_MOTION) {
                Preview.Builder().build()
            } else {
                Preview.Builder()
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setAspectRatioStrategy(PhotoCaptureController.aspectRatioStrategyFor(previewAspect))
                            .build()
                    )
                    .build()
            }
            preview.setSurfaceProvider(view.surfaceProvider)

            val camera: Camera = when {
                snapshot.mode.isPhotoCapture -> {
                    val imageCapture =
                        photoController.buildUseCase(snapshot.aspectRatio, snapshot.flashMode, rotation)
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                }
                snapshot.mode == CameraMode.SLOW_MOTION -> {
                    val cameraInfo = provider.getCameraInfo(selector)
                    val highSpeedSession = videoController.buildHighSpeedSlowMotionSession(
                        cameraInfo = cameraInfo,
                        preview = preview,
                        targetRotation = rotation,
                        preferredFps = snapshot.selectedSlowMotionFps
                    ) ?: throw IllegalStateException("This lens does not expose the selected high-speed slow-motion profile.")
                    mutate { copy(selectedSlowMotionFps = highSpeedSession.frameRateRange.upper) }
                    provider.bindToLifecycle(lifecycleOwner, selector, highSpeedSession.config)
                }
                else -> {
                    val videoCapture = videoController.buildUseCase(snapshot.videoQuality, rotation)
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, videoCapture)
                }
            }
            onBound(provider, camera, lens, view)
            return true
        } catch (e: Exception) {
            IrisLogger.failure("camera_engine", "session_bind", e)
            photoController.release()
            videoController.release()
            try {
                provider.unbindAll()
            } catch (ignored: Exception) {
                // Nothing left to release.
            }
            mutate {
                copy(
                    isSwitchingSession = false,
                    isPreviewReady = false,
                    errorMessage = "Could not start the camera: ${e.message ?: "unsupported configuration"}"
                )
            }
            return false
        }
    }

    private fun onBound(provider: ProcessCameraProvider, camera: Camera, lens: LensFacing, view: PreviewView) {
        controls.attach(camera)
        val capabilities = hardwareProfiler.profile(provider, camera)
        val info = camera.cameraInfo
        mutate {
            copy(
                lensFacing = lens,
                capabilities = capabilities,
                selectedSlowMotionFps = if (selectedSlowMotionFps in capabilities.supportedSlowMotionFps) {
                    selectedSlowMotionFps
                } else {
                    capabilities.supportedSlowMotionFps.minOrNull() ?: selectedSlowMotionFps
                },
                isSwitchingSession = false,
                zoomRatio = info.zoomState.value?.zoomRatio ?: 1f,
                exposureIndex = info.exposureState.exposureCompensationIndex,
                isTorchEnabled = false,
                focusLocked = false
            )
        }
        observedCameraInfo = info
        info.zoomState.observeForever(zoomObserver)
        info.torchState.observeForever(torchObserver)
        info.cameraState.observeForever(cameraStateObserver)
        observedPreviewView = view
        view.previewStreamState.observeForever(streamObserver)
    }

    private fun resolveLens(provider: ProcessCameraProvider): LensFacing? {
        val requested = _uiState.value.lensFacing
        if (hasLens(provider, requested)) return requested
        val other = if (requested == LensFacing.BACK) LensFacing.FRONT else LensFacing.BACK
        if (hasLens(provider, other)) {
            mutate { copy(errorMessage = "Requested camera is unavailable; using the ${other.name.lowercase()} camera.") }
            return other
        }
        return null
    }

    private fun hasLens(provider: ProcessCameraProvider, lens: LensFacing): Boolean {
        val selector = if (lens == LensFacing.FRONT) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
        return try {
            provider.hasCamera(selector)
        } catch (e: Exception) {
            false
        }
    }

    private fun detachCameraObservers() {
        observedCameraInfo?.let { info ->
            info.zoomState.removeObserver(zoomObserver)
            info.torchState.removeObserver(torchObserver)
            info.cameraState.removeObserver(cameraStateObserver)
        }
        observedCameraInfo = null
        detachStreamObserver()
    }

    private fun detachStreamObserver() {
        observedPreviewView?.previewStreamState?.removeObserver(streamObserver)
        observedPreviewView = null
    }

    private fun handleCameraState(cameraState: CameraState) {
        val error = cameraState.error
        if (error != null) {
            cameraErrorActive = true
            videoController.stop()
            mutate { copy(errorMessage = describeCameraError(error.code), isPreviewReady = false) }
        } else if (cameraErrorActive && cameraState.type == CameraState.Type.OPEN) {
            cameraErrorActive = false
            mutate { copy(errorMessage = null) }
        }
    }

    private fun describeCameraError(code: Int): String = when (code) {
        CameraState.ERROR_CAMERA_IN_USE -> "The camera is being used by another app."
        CameraState.ERROR_MAX_CAMERAS_IN_USE -> "Too many cameras are open. Close other camera apps."
        CameraState.ERROR_OTHER_RECOVERABLE_ERROR -> "Camera error. Trying to recover."
        CameraState.ERROR_STREAM_CONFIG -> "The camera could not be configured."
        CameraState.ERROR_CAMERA_DISABLED -> "The camera is disabled by device policy."
        CameraState.ERROR_CAMERA_FATAL_ERROR -> "Camera hardware error. Restart the app."
        CameraState.ERROR_DO_NOT_DISTURB_MODE_ENABLED -> "The camera is unavailable while Do Not Disturb is on."
        else -> "Camera error (code $code)."
    }
}
