package com.iriscamera.app.ads

import android.content.Context

/** Local 24-hour reward window. Production entitlements must also be verified by a trusted SSV backend. */
class IrisPremiumEntitlement(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("iris_premium", Context.MODE_PRIVATE)

    @Synchronized
    fun activateFor24HoursAfterReward() {
        val now = System.currentTimeMillis()
        prefs.edit()
            .putLong(KEY_EXPIRY, now + PREMIUM_DURATION_MS)
            .putLong(KEY_LAST_SEEN, now)
            .apply()
    }

    @Synchronized
    fun isActive(): Boolean {
        val now = System.currentTimeMillis()
        val effectiveNow = maxOf(now, prefs.getLong(KEY_LAST_SEEN, 0L))
        prefs.edit().putLong(KEY_LAST_SEEN, effectiveNow).apply()
        val expiry = prefs.getLong(KEY_EXPIRY, 0L)
        if (expiry <= effectiveNow) {
            prefs.edit().remove(KEY_EXPIRY).apply()
            return false
        }
        return true
    }

    @Synchronized
    fun remainingMillis(): Long {
        if (!isActive()) return 0L
        val effectiveNow = maxOf(System.currentTimeMillis(), prefs.getLong(KEY_LAST_SEEN, 0L))
        return (prefs.getLong(KEY_EXPIRY, 0L) - effectiveNow).coerceAtLeast(0L)
    }

    fun remainingLabel(): String {
        val millis = remainingMillis()
        if (millis <= 0L) return "Not active"
        val hours = millis / 3_600_000L
        val minutes = (millis % 3_600_000L) / 60_000L
        return "${hours}h ${minutes}m remaining"
    }

    companion object {
        private const val KEY_EXPIRY = "expiry_epoch_ms"
        private const val KEY_LAST_SEEN = "last_seen_epoch_ms"
        private const val PREMIUM_DURATION_MS = 24L * 60L * 60L * 1000L
    }
}
