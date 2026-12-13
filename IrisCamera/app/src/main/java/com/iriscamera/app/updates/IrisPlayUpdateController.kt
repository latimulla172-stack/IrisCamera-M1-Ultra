package com.iriscamera.app.updates

import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability

/** Google Play in-app update flow. It only works for an app installed from a Play testing/release track. */
class IrisPlayUpdateController(context: Context) {
    private val manager: AppUpdateManager = AppUpdateManagerFactory.create(context.applicationContext)
    private var downloadedCallback: (() -> Unit)? = null
    private val installListener = InstallStateUpdatedListener { state ->
        if (state.installStatus() == InstallStatus.DOWNLOADED) downloadedCallback?.invoke()
    }

    fun checkAndStart(
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        onStatus: (String) -> Unit
    ) {
        manager.appUpdateInfo
            .addOnSuccessListener { info ->
                when {
                    info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                        info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> {
                        downloadedCallback = { onStatus("Update downloaded. Restart IRIS Camera to finish installing.") }
                        manager.registerListener(installListener)
                        runCatching {
                            manager.startUpdateFlowForResult(
                                info,
                                launcher,
                                AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build()
                            )
                        }.onFailure { onStatus("Could not start the Play update flow: ${it.message ?: "unknown error"}") }
                    }
                    info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                        info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> {
                        runCatching {
                            manager.startUpdateFlowForResult(
                                info,
                                launcher,
                                AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build()
                            )
                        }.onFailure { onStatus("Could not start the Play update flow: ${it.message ?: "unknown error"}") }
                    }
                    else -> onStatus("No Play update is currently available for this installation.")
                }
            }
            .addOnFailureListener { onStatus("Play update check unavailable: ${it.message ?: "unknown error"}") }
    }

    fun onResume(onDownloaded: () -> Unit = {}) {
        manager.appUpdateInfo.addOnSuccessListener { info ->
            if (info.installStatus() == InstallStatus.DOWNLOADED) onDownloaded()
        }
    }

    fun completeFlexibleUpdate(onComplete: (Boolean) -> Unit) {
        manager.completeUpdate()
            .addOnSuccessListener { onComplete(true) }
            .addOnFailureListener { onComplete(false) }
    }

    fun release() {
        runCatching { manager.unregisterListener(installListener) }
    }
}
