package com.iriscamera.app.tracking

/** Output abstraction. Implementations may crop a preview or control an external rig. */
interface TrackingActuator {
    suspend fun track(observation: TrackingObservation, info: CameraTrackingInfo)
    suspend fun setAngularVelocity(yawRadiansPerSecond: Float, pitchRadiansPerSecond: Float)
    suspend fun setTargetOrientation(yawRadians: Float, pitchRadians: Float, durationMs: Long)
    suspend fun stop()
}
