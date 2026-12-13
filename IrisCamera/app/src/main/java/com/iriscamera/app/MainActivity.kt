package com.iriscamera.app

import android.Manifest
import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.lifecycle.lifecycleScope
import com.iriscamera.app.ads.IrisAdsController
import com.iriscamera.app.ads.IrisPremiumEntitlement
import com.iriscamera.app.engine.IrisCameraEngine
import com.iriscamera.app.engine.IrisCameraEngineFactory
import com.iriscamera.app.engine.PermissionManager
import com.iriscamera.app.gallery.IrisGalleryRepository
import com.iriscamera.app.security.IrisPrivateMediaVault
import com.iriscamera.app.state.CameraActions
import com.iriscamera.app.ui.CameraScreen
import com.iriscamera.app.updates.IrisPlayUpdateController

class MainActivity : ComponentActivity() {

    private lateinit var permissionManager: PermissionManager
    private lateinit var engine: IrisCameraEngine
    private lateinit var galleryRepository: IrisGalleryRepository
    private lateinit var privateVault: IrisPrivateMediaVault
    private lateinit var adsController: IrisAdsController
    private lateinit var premiumEntitlement: IrisPremiumEntitlement
    private lateinit var playUpdates: IrisPlayUpdateController

    private var canRequestAds by mutableStateOf(false)
    private var premiumActive by mutableStateOf(false)
    private var vaultStatus by mutableStateOf("Local encrypted vault is not initialized")
    private var vaultItems by mutableStateOf<List<String>>(emptyList())
    private var pendingVaultExport by mutableStateOf<String?>(null)
    private var updateDialogShowing = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results -> onPermissionResults(results) }

    private val vaultExportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { destination ->
        val fileName = pendingVaultExport
        pendingVaultExport = null
        if (destination == null || fileName == null) return@registerForActivityResult
        lifecycleScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val encryptedFile = privateVault.listEncryptedItems().firstOrNull { it.name == fileName }
                        ?: error("Vault item is no longer available.")
                    val output = contentResolver.openOutputStream(destination)
                        ?: error("The selected destination could not be opened.")
                    output.use { privateVault.exportDecryptedCopy(encryptedFile, it) }
                }
            }
            Toast.makeText(
                this@MainActivity,
                if (outcome.isSuccess) "Decrypted copy exported to your chosen destination." else "Could not export this vault item: ${outcome.exceptionOrNull()?.message ?: "unknown error"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private val updateLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            Toast.makeText(this, "Google Play update accepted.", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Update cancelled or not completed.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        permissionManager = PermissionManager(this)
        engine = IrisCameraEngineFactory.create(this, this, permissionManager)
        // Gallery, vault, ads and Play update services are deferred until the first preview STREAMING frame.

        val actions = buildActions()
        setContent {
            val uiState by engine.uiState.collectAsState()
            LaunchedEffect(uiState.previewStreaming) {
                if (uiState.previewStreaming) initializeDeferredServices()
            }
            CameraScreen(
                uiState = uiState,
                actions = actions,
                loadGalleryMedia = { if (::galleryRepository.isInitialized) galleryRepository.loadAlbumMedia() else emptyList() },
                loadGalleryThumbnail = { item, size -> if (::galleryRepository.isInitialized) galleryRepository.loadThumbnail(item, size) else null },
                deleteGalleryMedia = { uri -> if (::galleryRepository.isInitialized) galleryRepository.deleteOwnedMedia(uri) else false },
                encryptGalleryMedia = { uriValue ->
                    val stored = withContext(Dispatchers.IO) {
                        val uri = android.net.Uri.parse(uriValue)
                        val displayName = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                            if (cursor.moveToFirst()) cursor.getString(0) else null
                        } ?: "iris-media"
                        val safeBase = displayName.substringBeforeLast('.', displayName)
                            .replace(Regex("[^A-Za-z0-9._-]"), "_")
                            .take(60).ifBlank { "iris-media" }
                        val mime = contentResolver.getType(uri)
                        val extension = when {
                            mime?.startsWith("video/") == true -> ".mp4"
                            mime == "image/png" -> ".png"
                            mime == "image/webp" -> ".webp"
                            else -> ".jpg"
                        }
                        val input = contentResolver.openInputStream(uri) ?: return@withContext false
                        if (!::privateVault.isInitialized) return@withContext false
                        input.use { privateVault.importEncryptedCopy(it, "$safeBase-${System.currentTimeMillis()}$extension") }
                        true
                    }
                    val updated = withContext(Dispatchers.IO) {
                        if (::privateVault.isInitialized) privateVault.status() to privateVault.listEncryptedItems().map { it.name }
                        else vaultStatus to vaultItems
                    }
                    vaultStatus = updated.first
                    vaultItems = updated.second
                    stored
                },
                hasStorageAccess = uiState.hasLegacyStoragePermission,
                onRequestStoragePermission = {
                    if (permissionManager.requiresLegacyStoragePermission()) {
                        permissionLauncher.launch(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE))
                    }
                },
                adsAllowed = canRequestAds,
                premiumActive = premiumActive,
                onWatchRewardedPremium = {
                    if (!::premiumEntitlement.isInitialized) {
                        Toast.makeText(this, "Premium services become available after the camera preview starts.", Toast.LENGTH_SHORT).show()
                    } else if (premiumEntitlement.isActive()) {
                        premiumActive = true
                        Toast.makeText(this, "Premium is already active.", Toast.LENGTH_SHORT).show()
                    } else {
                        adsController.showRewardedAd(
                            activity = this,
                            onRewardEarned = {
                                premiumEntitlement.activateFor24HoursAfterReward()
                                runOnUiThread {
                                    premiumActive = premiumEntitlement.isActive()
                                    Toast.makeText(this, "24-hour Premium activated.", Toast.LENGTH_LONG).show()
                                }
                            },
                            onUnavailable = { message -> runOnUiThread { Toast.makeText(this, message, Toast.LENGTH_LONG).show() } }
                        )
                    }
                },
                onCheckUpdates = {
                    if (!::playUpdates.isInitialized) {
                        Toast.makeText(this, "Update services become available after the camera preview starts.", Toast.LENGTH_SHORT).show()
                        return@CameraScreen
                    }
                    playUpdates.checkAndStart(updateLauncher) { message ->
                        runOnUiThread { Toast.makeText(this, message, Toast.LENGTH_LONG).show() }
                    }
                },
                onShowPrivacyOptions = {
                    if (!::adsController.isInitialized) {
                        Toast.makeText(this, "Privacy services are not initialized until preview is streaming.", Toast.LENGTH_SHORT).show()
                        return@CameraScreen
                    }
                    adsController.showPrivacyOptions(this) { allowed, error ->
                        if (allowed) {
                            adsController.initializeIfAllowed { initialized ->
                                runOnUiThread {
                                    if (error != null) Toast.makeText(this, error, Toast.LENGTH_LONG).show()
                                    canRequestAds = initialized
                                }
                            }
                        } else {
                            runOnUiThread {
                                if (error != null) Toast.makeText(this, error, Toast.LENGTH_LONG).show()
                                canRequestAds = false
                            }
                        }
                    }
                },
                onInitializeVault = {
                    if (!::privateVault.isInitialized) {
                        Toast.makeText(this, "The vault initializes after the camera preview starts.", Toast.LENGTH_SHORT).show()
                        return@CameraScreen
                    }
                    val initialized = privateVault.initialize()
                    vaultStatus = privateVault.status()
                    vaultItems = privateVault.listEncryptedItems().map { it.name }
                    Toast.makeText(this, if (initialized) "Private vault key is ready." else "Could not initialize the private vault.", Toast.LENGTH_LONG).show()
                },
                vaultStatus = vaultStatus,
                vaultItems = vaultItems,
                onExportVaultFile = { fileName ->
                    if (!::privateVault.isInitialized) return@CameraScreen
                    pendingVaultExport = fileName
                    vaultExportLauncher.launch(fileName.removeSuffix(".irisvault"))
                },
                onDeleteVaultFile = { fileName ->
                    AlertDialog.Builder(this)
                        .setTitle("Delete encrypted copy?")
                        .setMessage("This permanently deletes the selected encrypted copy from the IRIS private vault. The original Gallery item is not changed.")
                        .setNegativeButton("CANCEL", null)
                        .setPositiveButton("DELETE") { _, _ ->
                            if (!::privateVault.isInitialized) return@setPositiveButton
                            val deleted = privateVault.deleteEncryptedItem(fileName)
                            vaultItems = privateVault.listEncryptedItems().map { it.name }
                            vaultStatus = privateVault.status()
                            Toast.makeText(this, if (deleted) "Encrypted copy deleted." else "Could not delete this vault item.", Toast.LENGTH_LONG).show()
                        }
                        .show()
                }
            )
        }
    }

    private var deferredServicesInitialized = false

    private fun initializeDeferredServices() {
        if (deferredServicesInitialized || isFinishing || isDestroyed) return
        deferredServicesInitialized = true
        galleryRepository = IrisGalleryRepository(this)
        privateVault = IrisPrivateMediaVault(this)
        vaultStatus = privateVault.status()
        vaultItems = privateVault.listEncryptedItems().map { it.name }
        premiumEntitlement = IrisPremiumEntitlement(this)
        premiumActive = premiumEntitlement.isActive()
        playUpdates = IrisPlayUpdateController(this)
        adsController = IrisAdsController(this)
        adsController.requestConsent(this) { allowed ->
            if (allowed) {
                adsController.initializeIfAllowed { initialized ->
                    runOnUiThread { canRequestAds = initialized }
                }
            } else {
                canRequestAds = false
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::engine.isInitialized) engine.refreshPermissions()
        if (::playUpdates.isInitialized) {
            playUpdates.onResume { promptToInstallDownloadedUpdate() }
        }
        if (::premiumEntitlement.isInitialized) premiumActive = premiumEntitlement.isActive()
        if (::privateVault.isInitialized) {
            vaultStatus = privateVault.status()
            vaultItems = privateVault.listEncryptedItems().map { it.name }
        }
    }

    private fun promptToInstallDownloadedUpdate() {
        if (isFinishing || isDestroyed || updateDialogShowing) return
        updateDialogShowing = true
        AlertDialog.Builder(this)
            .setTitle("IRIS Camera update ready")
            .setMessage("The update has downloaded. Install it now to finish updating IRIS Camera?")
            .setPositiveButton("INSTALL NOW") { dialog, _ ->
                dialog.dismiss()
                playUpdates.completeFlexibleUpdate { success ->
                    if (!success) Toast.makeText(this, "Could not finish installing the update. Try again from Settings.", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("LATER") { dialog, _ -> dialog.dismiss() }
            .setOnDismissListener { updateDialogShowing = false }
            .show()
    }

    override fun onDestroy() {
        if (::engine.isInitialized) engine.release()
        if (::adsController.isInitialized) adsController.shutdown()
        if (::playUpdates.isInitialized) playUpdates.release()
        super.onDestroy()
    }

    private fun onPermissionResults(results: Map<String, Boolean>) {
        val cameraPermanentlyDenied: Boolean? =
            if (results.containsKey(Manifest.permission.CAMERA)) {
                !permissionManager.hasCameraPermission() &&
                    !ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.CAMERA)
            } else null
        engine.refreshPermissions(cameraPermanentlyDenied)
    }

    private fun buildActions(): CameraActions = CameraActions(
        onBindPreview = engine::bindPreview,
        onRequestCameraPermission = { permissionLauncher.launch(permissionManager.requiredPermissions()) },
        onRequestAudioPermission = { permissionLauncher.launch(permissionManager.audioPermissions()) },
        onOpenAppSettings = { permissionManager.openAppSettings(this) },
        onTakePhoto = engine::takePhoto,
        onToggleVideoRecording = engine::toggleVideoRecording,
        onTogglePauseRecording = engine::togglePauseRecording,
        onSwitchMode = engine::switchMode,
        onSwitchLens = engine::switchLens,
        onCycleFlash = engine::cycleFlash,
        onSetFlashMode = engine::setFlashMode,
        onToggleTorch = engine::toggleTorch,
        onSetAspectRatio = engine::setAspectRatio,
        onSetVideoQuality = engine::setVideoQuality,
        onSetZoomRatio = engine::setZoomRatio,
        onSetLinearZoom = engine::setLinearZoom,
        onTapToFocus = engine::tapToFocus,
        onResetFocusAndExposure = engine::resetFocusAndExposure,
        onSetExposureIndex = engine::setExposureIndex,
        onSetAudioMuted = engine::setAudioMuted,
        onApplyProControls = engine::applyProControls,
        onSetProWhiteBalance = engine::setProWhiteBalance,
        onSetSlowMotionFps = engine::setSlowMotionFps,
        onClearProControls = engine::clearProControls,
        onClearError = engine::clearError
    )
}
