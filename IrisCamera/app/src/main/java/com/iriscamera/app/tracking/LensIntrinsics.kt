package com.iriscamera.app.tracking

import kotlin.math.atan

/** Calibrated pinhole-camera intrinsics in pixel units. */
data class LensIntrinsics(
    val fx: Float,
    val fy: Float,
    val cx: Float,
    val cy: Float
) {
    init {
        require(fx > 0f && fy > 0f) { "Focal lengths must be positive." }
    }

    fun angularOffsetRadians(pixelX: Float, pixelY: Float): Pair<Float, Float> =
        atan((pixelX - cx) / fx) to atan((pixelY - cy) / fy)
}
