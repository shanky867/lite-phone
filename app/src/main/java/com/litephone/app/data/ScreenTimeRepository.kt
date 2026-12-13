package com.litephone.app.data

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.litephone.app.domain.BlockingPolicyEngine
import com.litephone.app.domain.ScreenTimeCalculator
import com.litephone.app.domain.model.AppScreenTimeEntry
import com.litephone.app.domain.model.ScreenTimeSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

/**
 * Queries today's local app foreground usage via [UsageStatsManager] and produces a concise
 * [ScreenTimeSnapshot] excluding Lite Phone itself and core system UI wrappers.
 */
class ScreenTimeRepository(context: Context) {

    private val appContext: Context = context.applicationContext

    @Volatile
    var latestSnapshot: ScreenTimeSnapshot = ScreenTimeSnapshot()
        private set

    fun getCachedUsageMinutes(packageName: String): Int =
        latestSnapshot.usageMinutesFor(packageName)

    suspend fun queryTodayScreenTime(
        nowEpochMs: Long = System.currentTimeMillis(),
        labelResolver: (String) -> String,
    ): ScreenTimeSnapshot = withContext(Dispatchers.IO) {
        val usageStatsManager = appContext.getSystemService(UsageStatsManager::class.java)
            ?: return@withContext ScreenTimeSnapshot(updatedAtEpochMs = nowEpochMs)

        val zone = ZoneId.systemDefault()
        val startOfDayMs = Instant.ofEpochMilli(nowEpochMs)
            .atZone(zone)
            .toLocalDate()
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()

        if (nowEpochMs <= startOfDayMs) {
            return@withContext ScreenTimeSnapshot(updatedAtEpochMs = nowEpochMs)
        }

        val samples = ArrayList<ScreenTimeCalculator.UsageEventSample>()
        runCatching {
            val usageEvents = usageStatsManager.queryEvents(startOfDayMs, nowEpochMs)
            val event = UsageEvents.Event()
            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(event)
                samples.add(
                    ScreenTimeCalculator.UsageEventSample(
                        packageName = event.packageName.orEmpty(),
                        eventType = event.eventType,
                        timestampMs = event.timeStamp,
                    ),
                )
            }
        }

        val excluded = setOf(
            BlockingPolicyEngine.LITE_PHONE_PACKAGE,
            "com.android.systemui",
            "android",
        )

        var perPackageMs = ScreenTimeCalculator.calculate(
            events = samples,
            excludedPackages = excluded,
            windowStartMs = startOfDayMs,
            windowEndMs = nowEpochMs,
        )

        if (perPackageMs.isEmpty()) {
            val aggregated = runCatching {
                usageStatsManager.queryAndAggregateUsageStats(startOfDayMs, nowEpochMs)
            }.getOrDefault(emptyMap())
            if (aggregated.isNotEmpty()) {
                val fallbackMap = HashMap<String, Long>()
                for ((pkg, stats) in aggregated) {
                    if (pkg in excluded) continue
                    val foreground = stats.totalTimeInForeground
                    if (foreground >= 1_000L) {
                        fallbackMap[pkg] = foreground
                    }
                }
                perPackageMs = fallbackMap
            }
        }

        val totalMs = perPackageMs.values.sum()
        val topApps = perPackageMs.entries
            .filter { it.value >= MIN_APP_ENTRY_MS }
            .sortedByDescending { it.value }
            .take(MAX_TOP_APPS)
            .map { (pkg, duration) ->
                AppScreenTimeEntry(
                    packageName = pkg,
                    label = labelResolver(pkg).ifBlank { pkg },
                    durationMs = duration,
                )
            }

        ScreenTimeSnapshot(
            totalDurationMs = totalMs,
            topApps = topApps,
            perPackageDurationMs = perPackageMs,
            updatedAtEpochMs = nowEpochMs,
        ).also { latestSnapshot = it }
    }

    private companion object {
        const val MIN_APP_ENTRY_MS = 10_000L
        const val MAX_TOP_APPS = 8
    }
}
