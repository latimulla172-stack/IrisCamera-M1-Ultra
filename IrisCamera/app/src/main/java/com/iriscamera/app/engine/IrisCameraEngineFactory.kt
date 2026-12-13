package com.iriscamera.app.engine

import android.content.Context
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.Executors

/**
 * Composition root for the camera engine. All collaborators are created here and passed to
 * [IrisCameraEngine] through its constructor, so the engine has no hidden dependencies.
 * No service locator and no globals: callers decide how long each collaborator lives.
 */
object IrisCameraEngineFactory {

    fun create(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        permissionManager: PermissionManager = PermissionManager(context)
    ): IrisCameraEngine = IrisCameraEngine(
        context = context,
        lifecycleOwner = lifecycleOwner,
        permissionManager = permissionManager,
        hardwareProfiler = HardwareProfiler(context),
        mediaStorageHelper = MediaStorageHelper(context),
        cameraExecutor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "IrisCameraEngine")
        }
    )
}
