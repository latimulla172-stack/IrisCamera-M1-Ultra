package com.iriscamera.app.tracking

/** Immutable calibration/orientation snapshot for one active camera session. */
data class CameraTrackingInfo(
    val intrinsics: LensIntrinsics?,
    val isFrontCamera: Boolean,
    val rotationDegrees: Int,
    val referenceWidth: Int,
    val referenceHeight: Int
) {
    init {
        require(rotationDegrees in setOf(0, 90, 180, 270))
        require(referenceWidth >= 0 && referenceHeight >= 0)
    }
}
