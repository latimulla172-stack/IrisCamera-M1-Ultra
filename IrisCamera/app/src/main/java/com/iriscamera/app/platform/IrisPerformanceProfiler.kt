package com.iriscamera.app.platform

import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.os.Build
import android.os.PowerManager
import android.app.ActivityManager
import com.iriscamera.app.state.HardwareTier

/** A conservative runtime profile for choosing UI/effect complexity without changing camera capability claims. */
data class IrisPerformanceProfile(
    val name: String,
    val description: String,
    val reduceDecorativeMotion: Boolean,
    val thumbnailSizePx: Int
)

class IrisPerformanceProfiler(context: Context) {
    private val appContext = context.applicationContext
    @Volatile private var startupStartedAtMs: Long = 0L
    @Volatile private var firstStreamingLogged = false

    /** Call when the camera engine begins initialization. */
    fun beginCameraStartup() {
        startupStartedAtMs = SystemClock.elapsedRealtime()
        firstStreamingLogged = false
    }

    /** Records time-to-first-frame when CameraX PreviewView enters STREAMING. */
    fun onPreviewStreaming() {
        if (firstStreamingLogged) return
        synchronized(this) {
            if (firstStreamingLogged) return
            firstStreamingLogged = true
            val start = startupStartedAtMs
            val ttff = if (start > 0L) SystemClock.elapsedRealtime() - start else -1L
            Log.i("IRIS_PERFORMANCE", "camera_ttff_ms=$ttff preview=STREAMING")
        }
    }

    fun resolve(tier: HardwareTier): IrisPerformanceProfile {
        val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val lowRam = activityManager?.isLowRamDevice == true || (activityManager?.memoryClass ?: 256) < 192
        val thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            powerManager?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE
        } else PowerManager.THERMAL_STATUS_NONE

        val efficiencyMode = lowRam || thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE || tier == HardwareTier.LEGACY
        val balancedMode = !efficiencyMode && (thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE || tier == HardwareTier.LIMITED || tier == HardwareTier.UNKNOWN)

        return when {
            efficiencyMode -> IrisPerformanceProfile(
                name = "EFFICIENCY",
                description = "Reduced decorative motion and smaller Gallery previews to protect memory and thermal headroom.",
                reduceDecorativeMotion = true,
                thumbnailSizePx = 900
            )
            balancedMode -> IrisPerformanceProfile(
                name = "BALANCED",
                description = "Balanced interface effects and medium-resolution Gallery previews.",
                reduceDecorativeMotion = false,
                thumbnailSizePx = 1200
            )
            else -> IrisPerformanceProfile(
                name = "PERFORMANCE",
                description = "Full interface motion and high-resolution Gallery previews on capable hardware.",
                reduceDecorativeMotion = false,
                thumbnailSizePx = 1600
            )
        }
    }
}
