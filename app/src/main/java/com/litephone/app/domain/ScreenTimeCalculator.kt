package com.litephone.app.domain

/**
 * Computes per-package foreground screen time from Android UsageEvents samples,
 * handling paused/stopped/screen-off boundaries and excluding specified packages.
 */
object ScreenTimeCalculator {

    const val TYPE_RESUMED = 1
    const val TYPE_PAUSED = 2
    const val TYPE_SCREEN_OFF = 16
    const val TYPE_KEYGUARD_SHOWN = 17
    const val TYPE_STOPPED = 23
    const val TYPE_SHUTDOWN = 26

    private const val MIN_REPORTABLE_MS = 1_000L

    data class UsageEventSample(
        val packageName: String,
        val eventType: Int,
        val timestampMs: Long,
    )

    fun calculate(
        events: List<UsageEventSample>,
        excludedPackages: Set<String>,
        windowStartMs: Long,
        windowEndMs: Long,
    ): Map<String, Long> {
        if (events.isEmpty() || windowEndMs <= windowStartMs) {
            return emptyMap()
        }

        val sorted = events.sortedBy { it.timestampMs }
        val openStarts = HashMap<String, Long>()
        val totals = HashMap<String, Long>()

        for (event in sorted) {
            val clampedTs = event.timestampMs.coerceIn(windowStartMs, windowEndMs)
            when (event.eventType) {
                TYPE_RESUMED -> {
                    val pkg = event.packageName
                    if (pkg.isNotBlank() && pkg !in excludedPackages && !openStarts.containsKey(pkg)) {
                        openStarts[pkg] = clampedTs
                    }
                }

                TYPE_PAUSED, TYPE_STOPPED -> {
                    val pkg = event.packageName
                    val startedAt = openStarts.remove(pkg)
                    if (startedAt != null && clampedTs > startedAt) {
                        totals[pkg] = (totals[pkg] ?: 0L) + (clampedTs - startedAt)
                    }
                }

                TYPE_SCREEN_OFF, TYPE_KEYGUARD_SHOWN, TYPE_SHUTDOWN -> {
                    if (openStarts.isNotEmpty()) {
                        for ((pkg, startedAt) in openStarts) {
                            if (clampedTs > startedAt) {
                                totals[pkg] = (totals[pkg] ?: 0L) + (clampedTs - startedAt)
                            }
                        }
                        openStarts.clear()
                    }
                }
            }
        }

        return totals.filterValues { it >= MIN_REPORTABLE_MS }
    }
}
