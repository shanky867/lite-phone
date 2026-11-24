package com.litephone.app.system

import java.util.concurrent.ConcurrentHashMap

/**
 * Tracks temporary in-memory grace passes granted after completing a Mindful Pause countdown,
 * preventing immediate re-prompting when opening or returning to an app within a short window.
 */
class MindfulPauseController {

    private val passExpiryByPackage = ConcurrentHashMap<String, Long>()

    fun grantPass(
        packageName: String,
        durationMs: Long = DEFAULT_GRACE_MS,
        nowEpochMs: Long = System.currentTimeMillis(),
    ) {
        if (packageName.isBlank() || durationMs <= 0L) return
        passExpiryByPackage[packageName] = nowEpochMs + durationMs
    }

    fun hasActivePass(
        packageName: String,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Boolean {
        if (packageName.isBlank()) return false
        val expiry = passExpiryByPackage[packageName] ?: return false
        if (nowEpochMs < expiry) {
            return true
        }
        passExpiryByPackage.remove(packageName, expiry)
        return false
    }

    fun clearPass(packageName: String) {
        if (packageName.isNotBlank()) {
            passExpiryByPackage.remove(packageName)
        }
    }

    fun clearAll() {
        passExpiryByPackage.clear()
    }

    companion object {
        const val DEFAULT_GRACE_MS = 5 * 60_000L
    }
}
