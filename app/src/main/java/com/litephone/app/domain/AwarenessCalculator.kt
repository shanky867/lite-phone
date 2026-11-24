package com.litephone.app.domain

import com.litephone.app.domain.model.DailyAwarenessRecord
import com.litephone.app.domain.model.HabitItem
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Pure calculators for habit streaks, "screen time under goal" streaks, bedtime schedule windows,
 * and 7/30-day trend aggregates.
 */
object AwarenessCalculator {

    fun habitStreakDays(
        habit: HabitItem,
        today: LocalDate = LocalDate.now(),
    ): Int {
        if (habit.completedDatesIso.isEmpty()) return 0
        val todayIso = today.toString()
        var cursor = if (todayIso in habit.completedDatesIso) today else today.minusDays(1)
        var streak = 0
        while (cursor.toString() in habit.completedDatesIso) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /**
     * Counts consecutive days (up through yesterday or today if logged under goal) where
     * recorded daily screen time stayed at or below [goalMinutes].
     */
    fun screenTimeUnderGoalStreak(
        history: Map<String, DailyAwarenessRecord>,
        goalMinutes: Int,
        today: LocalDate = LocalDate.now(),
    ): Int {
        if (history.isEmpty() || goalMinutes <= 0) return 0
        val todayIso = today.toString()
        val todayRecord = history[todayIso]
        var cursor = if (todayRecord != null && todayRecord.screenTimeMinutes <= goalMinutes) {
            today
        } else {
            today.minusDays(1)
        }
        var streak = 0
        while (true) {
            val rec = history[cursor.toString()] ?: break
            if (rec.screenTimeMinutes > goalMinutes) break
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun isWithinBedtimeWindow(
        nowEpochMs: Long,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Boolean {
        val localTime = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalTime()
        val start = LocalTime.of(startHour.coerceIn(0, 23), startMinute.coerceIn(0, 59))
        val end = LocalTime.of(endHour.coerceIn(0, 23), endMinute.coerceIn(0, 59))
        return if (start <= end) {
            !localTime.isBefore(start) && localTime.isBefore(end)
        } else {
            // Spans midnight (e.g. 22:00 to 07:00)
            !localTime.isBefore(start) || localTime.isBefore(end)
        }
    }

    fun lastNDaysPickups(
        history: Map<String, DailyAwarenessRecord>,
        days: Int,
        today: LocalDate = LocalDate.now(),
    ): List<Pair<String, Int>> {
        return (days - 1 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val iso = date.toString()
            iso to (history[iso]?.pickups ?: 0)
        }
    }
}
