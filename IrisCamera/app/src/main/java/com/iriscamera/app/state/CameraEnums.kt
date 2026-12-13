package com.iriscamera.app.state

enum class CameraMode { PHOTO, VIDEO, PRO, PORTRAIT, SLOW_MOTION }

enum class LensFacing { BACK, FRONT }

enum class IrisFlashMode { OFF, ON, AUTO }

enum class HardwareTier { LEGACY, LIMITED, FULL, LEVEL_3, EXTERNAL, UNKNOWN }

enum class AspectRatioPreset { RATIO_4_3, RATIO_16_9 }

enum class VideoQualityPreset { HD_720P, FHD_1080P, UHD_4K }

val CameraMode.isPhotoCapture: Boolean get() = this == CameraMode.PHOTO || this == CameraMode.PRO || this == CameraMode.PORTRAIT
val CameraMode.isVideoCapture: Boolean get() = this == CameraMode.VIDEO || this == CameraMode.SLOW_MOTION

/** Camera2 AWB presets available for capability-gated Pro Mode white balance. */
enum class ProWhiteBalance(val camera2Mode: Int, val label: String) {
    AUTO(1, "AUTO"),
    INCANDESCENT(2, "TUNGSTEN"),
    FLUORESCENT(3, "FLUORESCENT"),
    DAYLIGHT(5, "DAYLIGHT"),
    CLOUDY(6, "CLOUDY"),
    SHADE(8, "SHADE")
}
