package com.iriscamera.app

import com.iriscamera.app.tracking.CameraTrackingInfo
import com.iriscamera.app.tracking.LensIntrinsics
import com.iriscamera.app.tracking.TrackingObservation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TrackingFoundationTest {
    @Test fun opticalAxisMapsToZeroAngularError() {
        val intrinsics = LensIntrinsics(800f, 800f, 640f, 360f)
        val (yaw, pitch) = intrinsics.angularOffsetRadians(640f, 360f)
        assertEquals(0f, yaw, 0.00001f)
        assertEquals(0f, pitch, 0.00001f)
    }

    @Test fun pixelOffsetProducesFiniteAngularError() {
        val intrinsics = LensIntrinsics(800f, 800f, 640f, 360f)
        val (yaw, pitch) = intrinsics.angularOffsetRadians(740f, 410f)
        assertTrue(yaw > 0f && pitch > 0f)
        assertTrue(abs(yaw) < 1f && abs(pitch) < 1f)
    }

    @Test fun trackingSnapshotPreservesCameraOrientationAndDimensions() {
        val info = CameraTrackingInfo(LensIntrinsics(800f, 800f, 640f, 360f), true, 90, 1280, 720)
        assertTrue(info.isFrontCamera)
        assertEquals(90, info.rotationDegrees)
        assertEquals(1280, info.referenceWidth)
    }

    @Test fun observationsCarryNormalizedCoordinates() {
        val observation = TrackingObservation("subject", .92f, .5f, .5f, 1234L)
        assertEquals(.92f, observation.confidence, 0f)
        assertEquals(1234L, observation.timestampNanos)
    }
}
