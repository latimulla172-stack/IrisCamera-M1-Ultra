package com.iriscamera.app.logging

import android.util.Log

/** Minimal structured diagnostics. Never accepts media URIs, filenames, credentials or user content. */
object IrisLogger {
    private const val TAG = "IRIS"

    fun event(component: String, event: String, outcome: String = "ok") {
        Log.i(TAG, "component=${safe(component)} event=${safe(event)} outcome=${safe(outcome)}")
    }

    fun failure(component: String, event: String, error: Throwable) {
        // Log only the exception class, not its message or stack: platform messages may contain paths/URIs.
        Log.w(
            TAG,
            "component=${safe(component)} event=${safe(event)} outcome=failure error=${safe(error.javaClass.simpleName)}"
        )
    }

    private fun safe(value: String): String = value
        .take(48)
        .map { if (it.isLetterOrDigit() || it in "_.-") it else '_' }
        .joinToString("")
}
