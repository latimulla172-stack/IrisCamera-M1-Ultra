package com.iriscamera.app.tracking

/** Detector output normalized to [0, 1] image coordinates. */
data class TrackingObservation(
    val label: String,
    val confidence: Float,
    val centerX: Float,
    val centerY: Float,
    val timestampNanos: Long
) {
    init {
        require(confidence in 0f..1f)
        require(centerX in 0f..1f && centerY in 0f..1f)
        require(timestampNanos >= 0L)
    }
}
