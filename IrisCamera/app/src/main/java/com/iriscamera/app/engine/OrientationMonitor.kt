package com.iriscamera.app.engine

import android.content.Context
import android.view.OrientationEventListener
import android.view.Surface
import kotlin.math.abs

/**
 * Snaps raw sensor orientation to 0/90/180/270 with hysteresis so the value never jitters
 * near a boundary. The callback runs on the main thread.
 *
 * degrees = how far the device is rotated clockwise from natural portrait.
 * surfaceRotation = the matching Surface.ROTATION_* value for CameraX target rotation.
 */
class OrientationMonitor(
    context: Context,
    private val onChanged: (surfaceRotation: Int, degrees: Int) -> Unit
) {

    @Volatile
    var currentSurfaceRotation: Int = Surface.ROTATION_0
        private set

    @Volatile
    var currentDegrees: Int = 0
        private set

    private val listener = object : OrientationEventListener(context.applicationContext) {
        override fun onOrientationChanged(orientation: Int) {
            if (orientation == ORIENTATION_UNKNOWN) return
            // Stay put until the device has moved well past the 45 degree midpoint.
            if (angularDistance(orientation, currentDegrees) < SWITCH_THRESHOLD_DEGREES) return
            val snapped = (((orientation + 45) / 90) % 4) * 90
            if (snapped == currentDegrees) return
            currentDegrees = snapped
            currentSurfaceRotation = surfaceRotationFor(snapped)
            onChanged(currentSurfaceRotation, currentDegrees)
        }
    }

    fun start() {
        if (listener.canDetectOrientation()) {
            listener.enable()
        }
    }

    fun stop() {
        listener.disable()
    }

    private fun angularDistance(a: Int, b: Int): Int {
        val diff = abs(a - b) % 360
        return if (diff > 180) 360 - diff else diff
    }

    private fun surfaceRotationFor(degrees: Int): Int = when (degrees) {
        90 -> Surface.ROTATION_270
        180 -> Surface.ROTATION_180
        270 -> Surface.ROTATION_90
        else -> Surface.ROTATION_0
    }

    private companion object {
        const val SWITCH_THRESHOLD_DEGREES = 60
    }
}
