package com.iriscamera.app.engine

import com.iriscamera.app.logging.IrisLogger

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

/** Runtime permission state and helpers. Contains no UI. */
class PermissionManager(context: Context) {

    private val appContext: Context = context.applicationContext

    fun hasCameraPermission(): Boolean = isGranted(Manifest.permission.CAMERA)

    fun hasAudioPermission(): Boolean = isGranted(Manifest.permission.RECORD_AUDIO)

    /** WRITE_EXTERNAL_STORAGE is only meaningful on API 26-28. */
    fun requiresLegacyStoragePermission(): Boolean = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P

    /** True on API 29+ (not needed) or when granted on API 26-28. */
    fun hasLegacyStoragePermission(): Boolean =
        !requiresLegacyStoragePermission() || isGranted(Manifest.permission.WRITE_EXTERNAL_STORAGE)

    /** Camera startup requests only camera and legacy save access; microphone stays optional. */
    fun requiredPermissions(): Array<String> {
        val list = mutableListOf(Manifest.permission.CAMERA)
        if (requiresLegacyStoragePermission()) {
            list.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
        return list.toTypedArray()
    }

    fun audioPermissions(): Array<String> = arrayOf(Manifest.permission.RECORD_AUDIO)

    /** Opens this app's system settings page for the permanently denied flow. */
    fun openAppSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
        if (context !is Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            IrisLogger.failure("permissions", "open_app_settings", e)
            // No settings activity available; nothing else can be done.
        }
    }

    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED
}
