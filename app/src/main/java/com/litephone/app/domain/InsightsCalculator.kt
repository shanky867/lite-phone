package com.litephone.app.domain

import com.litephone.app.domain.model.BlockedAppStat
import com.litephone.app.domain.model.DailyFocusPoint
import com.litephone.app.domain.model.FocusInsights
import com.litephone.app.domain.model.SessionOutcome
import com.litephone.app.domain.model.SessionRecord
import com.litephone.app.domain.model.TimeOfDayFocusBucket
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/** Computes daily focus metrics, streak days, 7-day trend, top paused apps, and recent session history. */
object InsightsCalculator {

    private const val MILLIS_PER_MINUTE = 60_000L
    private const val MAX_RECENT_SESSIONS = 20
    private const val WEEKLY_WINDOW_DAYS = 7
    private const val MAX_TOP_BLOCKED_APPS = 5
    private val TIME_BUCKET_LABELS = listOf("12a", "4a", "8a", "12p", "4p", "8p")

    fun defaultTimeOfDayBuckets(): List<TimeOfDayFocusBucket> =
        TIME_BUCKET_LABELS.map { TimeOfDayFocusBucket(label = it, focusedMinutes = 0) }

    /**
     * Calculates [FocusInsights] from [history] relative to [nowEpochMs] in [zoneId].
     */
    fun calculate(
        history: List<SessionRecord>,
        nowEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): FocusInsights {
        if (history.isEmpty()) {
            return FocusInsights()
        }

        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        val weekStart = today.minusDays((WEEKLY_WINDOW_DAYS - 1).toLong())

        var todayDurationMs = 0L
        var todayBlockedAttempts = 0
        var completedCount = 0
        var endedEarlyCount = 0
        val completedDates = HashSet<LocalDate>()
        val windowBlockedByPackage = HashMap<String, Int>()
        val allBlockedByPackage = HashMap<String, Int>()
        val bucketDurationMs = LongArray(6)

        for (record in history) {
            val zdt = Instant.ofEpochMilli(record.endEpochMs).atZone(zoneId)
            val endDate = zdt.toLocalDate()
            val safeDuration = record.actualDurationMs.coerceAtLeast(0L)
            if (endDate == today) {
                todayDurationMs += safeDuration
                todayBlockedAttempts += record.blockedAttempts.coerceAtLeast(0)
            }
            if (record.outcome == SessionOutcome.COMPLETED) {
                completedCount += 1
                completedDates.add(endDate)
            } else {
                endedEarlyCount += 1
            }
            val startHour = Instant.ofEpochMilli(record.startEpochMs).atZone(zoneId).hour
            val bucketIndex = (startHour / 4).coerceIn(0, 5)
            bucketDurationMs[bucketIndex] += safeDuration

            if (record.blockedByPackage.isNotEmpty()) {
                val inWindow = !endDate.isBefore(weekStart) && !endDate.isAfter(today)
                for ((pkg, count) in record.blockedByPackage) {
                    if (pkg.isBlank() || count <= 0) continue
                    allBlockedByPackage[pkg] = (allBlockedByPackage[pkg] ?: 0) + count
                    if (inWindow) {
                        windowBlockedByPackage[pkg] = (windowBlockedByPackage[pkg] ?: 0) + count
                    }
                }
            }
        }

        val todayFocusedMinutes = (todayDurationMs / MILLIS_PER_MINUTE).toInt()
        val currentStreakDays = calculateStreakDays(completedDates = completedDates, today = today)
        val recentSessions = history
            .sortedWith(
                compareByDescending<SessionRecord> { it.endEpochMs }
                    .thenByDescending { it.startEpochMs },
            )
            .take(MAX_RECENT_SESSIONS)

        val weeklyDays = buildSevenDaySeries(history = history, nowEpochMs = nowEpochMs, zoneId = zoneId)
        val weekTotalFocusedMinutes = weeklyDays.sumOf { it.focusedMinutes }

        val blockedSource = if (windowBlockedByPackage.isNotEmpty()) {
            windowBlockedByPackage
        } else {
            allBlockedByPackage
        }
        val topBlockedApps = blockedSource.entries
            .map { (pkg, count) -> BlockedAppStat(packageName = pkg, count = count) }
            .sortedWith(
                compareByDescending<BlockedAppStat> { it.count }
                    .thenBy { it.packageName },
            )
            .take(MAX_TOP_BLOCKED_APPS)

        val timeOfDayBuckets = TIME_BUCKET_LABELS.mapIndexed { index, label ->
            TimeOfDayFocusBucket(
                label = label,
                focusedMinutes = (bucketDurationMs[index] / MILLIS_PER_MINUTE).toInt(),
            )
        }

        return FocusInsights(
            todayFocusedMinutes = todayFocusedMinutes,
            todayBlockedAttempts = todayBlockedAttempts,
            currentStreakDays = currentStreakDays,
            recentSessions = recentSessions,
            weeklyDays = weeklyDays,
            weekTotalFocusedMinutes = weekTotalFocusedMinutes,
            topBlockedApps = topBlockedApps,
            timeOfDayBuckets = timeOfDayBuckets,
            completedSessionsCount = completedCount,
            endedEarlySessionsCount = endedEarlyCount,
        )
    }

    /** Builds a 7-day series ending on [nowEpochMs]'s local date (`today.minusDays(6)` .. `today`). */
    fun buildSevenDaySeries(
        history: List<SessionRecord>,
        nowEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
    ): List<DailyFocusPoint> {
        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        val startDay = today.minusDays((WEEKLY_WINDOW_DAYS - 1).toLong())

        val durationByDate = HashMap<LocalDate, Long>()
        for (record in history) {
            val endDate = Instant.ofEpochMilli(record.endEpochMs).atZone(zoneId).toLocalDate()
            if (!endDate.isBefore(startDay) && !endDate.isAfter(today)) {
                durationByDate[endDate] =
                    (durationByDate[endDate] ?: 0L) + record.actualDurationMs.coerceAtLeast(0L)
            }
        }

        return (0 until WEEKLY_WINDOW_DAYS).map { offset ->
            val date = startDay.plusDays(offset.toLong())
            val durationMs = durationByDate[date] ?: 0L
            DailyFocusPoint(
                dateIso = date.toString(),
                dayLabel = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                focusedMinutes = (durationMs / MILLIS_PER_MINUTE).toInt(),
                isToday = date == today,
            )
        }
    }

    private fun calculateStreakDays(
        completedDates: Set<LocalDate>,
        today: LocalDate,
    ): Int {
        val anchor = when {
            today in completedDates -> today
            today.minusDays(1) in completedDates -> today.minusDays(1)
            else -> return 0
        }
        var streak = 0
        var cursor = anchor
        while (cursor in completedDates) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }
}
