package com.iriscamera.app.state

/** A media entry owned by the IRIS Camera album. */
data class GalleryMediaItem(
    val uri: String,
    val displayName: String,
    val isVideo: Boolean,
    val dateAddedEpochSeconds: Long,
    val sizeBytes: Long = 0L
)
