package com.litephone.app.domain

import com.litephone.app.domain.model.DailyAwarenessRecord
import com.litephone.app.domain.model.HabitItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class AwarenessCalculatorTest {

    @Test
    fun `habitStreakDays counts consecutive completed days through today or yesterday`() {
        val today = LocalDate.of(2026, 11, 22)
        val habit = HabitItem(
            id = "h1",
            name = "Read 20 mins",
            completedDatesIso = setOf("2026-11-22", "2026-11-21", "2026-11-20", "2026-11-18"),
        )
        assertEquals(3, AwarenessCalculator.habitStreakDays(habit, today))

        val pendingToday = HabitItem(
            id = "h2",
            name = "Stretch",
            completedDatesIso = setOf("2026-11-21", "2026-11-20"),
        )
        assertEquals(2, AwarenessCalculator.habitStreakDays(pendingToday, today))
    }

    @Test
    fun `screenTimeUnderGoalStreak counts consecutive days within daily goal`() {
        val today = LocalDate.of(2026, 11, 22)
        val history = mapOf(
            "2026-11-22" to DailyAwarenessRecord("2026-11-22", screenTimeMinutes = 90),
            "2026-11-21" to DailyAwarenessRecord("2026-11-21", screenTimeMinutes = 120),
            "2026-11-20" to DailyAwarenessRecord("2026-11-20", screenTimeMinutes = 200),
        )
        assertEquals(2, AwarenessCalculator.screenTimeUnderGoalStreak(history, goalMinutes = 120, today = today))
    }

    @Test
    fun `isWithinBedtimeWindow handles overnight and same-day windows`() {
        val zone = ZoneId.of("UTC")
        val lateNight = ZonedDateTime.of(2026, 11, 22, 23, 15, 0, 0, zone).toInstant().toEpochMilli()
        val earlyMorning = ZonedDateTime.of(2026, 11, 23, 6, 30, 0, 0, zone).toInstant().toEpochMilli()
        val noon = ZonedDateTime.of(2026, 11, 22, 12, 0, 0, 0, zone).toInstant().toEpochMilli()

        assertTrue(AwarenessCalculator.isWithinBedtimeWindow(lateNight, 22, 0, 7, 0, zone))
        assertTrue(AwarenessCalculator.isWithinBedtimeWindow(earlyMorning, 22, 0, 7, 0, zone))
        assertFalse(AwarenessCalculator.isWithinBedtimeWindow(noon, 22, 0, 7, 0, zone))
    }
}
