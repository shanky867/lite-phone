package com.litephone.app.domain

import com.litephone.app.domain.model.FocusInsights
import com.litephone.app.domain.model.SessionOutcome
import com.litephone.app.domain.model.SessionRecord
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class InsightsCalculatorTest {

    private val utc: ZoneId = ZoneId.of("UTC")
    private val baseDate: LocalDate = LocalDate.of(2026, 11, 22)

    private fun epochAt(
        date: LocalDate,
        hour: Int,
        minute: Int = 0,
        zone: ZoneId = utc,
    ): Long {
        return ZonedDateTime.of(date.year, date.monthValue, date.dayOfMonth, hour, minute, 0, 0, zone)
            .toInstant()
            .toEpochMilli()
    }

    @Test
    fun `empty history returns default empty insights`() {
        val now = epochAt(baseDate, 12, 0)
        assertEquals(FocusInsights(), InsightsCalculator.calculate(emptyList(), now, utc))
    }

    @Test
    fun `todayFocusedMinutes and todayBlockedAttempts aggregate sessions ending today`() {
        val now = epochAt(baseDate, 18, 0)
        val yesterday = baseDate.minusDays(1)
        val history = listOf(
            // Yesterday session (should not be included in today's totals)
            SessionRecord(
                id = "y1",
                startEpochMs = epochAt(yesterday, 20, 0),
                endEpochMs = epochAt(yesterday, 21, 0),
                actualDurationMs = 60 * 60_000L,
                blockedAttempts = 5,
                outcome = SessionOutcome.COMPLETED,
            ),
            // Cross-midnight session ending today (should be included in today's totals)
            SessionRecord(
                id = "t1",
                startEpochMs = epochAt(yesterday, 23, 45),
                endEpochMs = epochAt(baseDate, 0, 15),
                actualDurationMs = 30 * 60_000L,
                blockedAttempts = 2,
                outcome = SessionOutcome.COMPLETED,
            ),
            // Early ended session today (duration and blocked attempts still count for today)
            SessionRecord(
                id = "t2",
                startEpochMs = epochAt(baseDate, 10, 0),
                endEpochMs = epochAt(baseDate, 10, 10),
                actualDurationMs = 90_000L, // 1.5 min
                blockedAttempts = 3,
                outcome = SessionOutcome.ENDED_EARLY,
            ),
            SessionRecord(
                id = "t3",
                startEpochMs = epochAt(baseDate, 14, 0),
                endEpochMs = epochAt(baseDate, 14, 2),
                actualDurationMs = 90_000L, // 1.5 min -> combined 3 min
                blockedAttempts = 1,
                outcome = SessionOutcome.COMPLETED,
            ),
        )

        val insights = InsightsCalculator.calculate(history, now, utc)

        assertEquals(33, insights.todayFocusedMinutes)
        assertEquals(6, insights.todayBlockedAttempts)
        assertEquals(2, insights.currentStreakDays)
        assertEquals(listOf("t3", "t2", "t1", "y1"), insights.recentSessions.map { it.id })
    }

    @Test
    fun `streak counts consecutive completed days ending today or yesterday`() {
        val now = epochAt(baseDate, 9, 0)

        // Streak ending yesterday (still active today before finishing a session)
        val yesterdayAnchorHistory = listOf(
            recordOn(baseDate.minusDays(1), SessionOutcome.COMPLETED, "d-1"),
            recordOn(baseDate.minusDays(2), SessionOutcome.COMPLETED, "d-2"),
            recordOn(baseDate.minusDays(2), SessionOutcome.COMPLETED, "d-2-extra"),
            recordOn(baseDate.minusDays(3), SessionOutcome.COMPLETED, "d-3"),
            recordOn(baseDate.minusDays(5), SessionOutcome.COMPLETED, "d-5-gapped"),
            recordOn(baseDate, SessionOutcome.ENDED_EARLY, "today-early"),
        )
        assertEquals(
            3,
            InsightsCalculator.calculate(yesterdayAnchorHistory, now, utc).currentStreakDays,
        )

        // Streak broken when neither today nor yesterday has a COMPLETED session
        val brokenStreakHistory = listOf(
            recordOn(baseDate.minusDays(2), SessionOutcome.COMPLETED, "d-2"),
            recordOn(baseDate.minusDays(1), SessionOutcome.ENDED_EARLY, "d-1-early"),
            recordOn(baseDate, SessionOutcome.ENDED_EARLY, "today-early"),
        )
        assertEquals(
            0,
            InsightsCalculator.calculate(brokenStreakHistory, now, utc).currentStreakDays,
        )
    }

    @Test
    fun `timezone offsets determine today date boundary accurately`() {
        val newYork = ZoneId.of("America/New_York") // UTC-5 in November
        // 2026-11-23 02:00 UTC == 2026-11-22 21:00 EST (still Nov 22 in NY)
        val now = epochAt(LocalDate.of(2026, 11, 23), 2, 0, utc)
        val record = SessionRecord(
            id = "ny-1",
            startEpochMs = epochAt(LocalDate.of(2026, 11, 22), 20, 0, newYork),
            endEpochMs = epochAt(LocalDate.of(2026, 11, 22), 20, 45, newYork),
            actualDurationMs = 45 * 60_000L,
            blockedAttempts = 4,
            outcome = SessionOutcome.COMPLETED,
        )

        val nyInsights = InsightsCalculator.calculate(listOf(record), now, newYork)
        assertEquals(45, nyInsights.todayFocusedMinutes)
        assertEquals(4, nyInsights.todayBlockedAttempts)
        assertEquals(1, nyInsights.currentStreakDays)

        val utcInsights = InsightsCalculator.calculate(listOf(record), now, utc)
        // In UTC, record ended at 2026-11-23 01:45 UTC which is also Nov 23 in UTC; verify earlier NY day
        val earlierRecord = SessionRecord(
            id = "ny-early",
            startEpochMs = epochAt(LocalDate.of(2026, 11, 22), 17, 0, newYork),
            endEpochMs = epochAt(LocalDate.of(2026, 11, 22), 18, 0, newYork), // 23:00 UTC Nov 22
            actualDurationMs = 60 * 60_000L,
            blockedAttempts = 2,
            outcome = SessionOutcome.COMPLETED,
        )
        val nyInsights2 = InsightsCalculator.calculate(listOf(earlierRecord), now, newYork)
        val utcInsights2 = InsightsCalculator.calculate(listOf(earlierRecord), now, utc)
        assertEquals(60, nyInsights2.todayFocusedMinutes)
        assertEquals(0, utcInsights2.todayFocusedMinutes)
        assertEquals(1, utcInsights.currentStreakDays)
    }

    @Test
    fun `recentSessions is sorted newest endEpochMs first and capped at 20`() {
        val now = epochAt(baseDate, 22, 0)
        val records = (1..25).map { index ->
            SessionRecord(
                id = "s-$index",
                startEpochMs = index * 100_000L,
                endEpochMs = index * 100_000L + 60_000L,
                actualDurationMs = 60_000L,
                blockedAttempts = index,
                outcome = SessionOutcome.COMPLETED,
            )
        }

        val insights = InsightsCalculator.calculate(records, now, utc)

        assertEquals(20, insights.recentSessions.size)
        assertEquals("s-25", insights.recentSessions.first().id)
        assertEquals("s-6", insights.recentSessions.last().id)
    }

    @Test
    fun `weeklyDays spans 7 days ending today and topBlockedApps ranks most paused packages`() {
        val now = epochAt(baseDate, 19, 0)
        val history = listOf(
            SessionRecord(
                id = "d-6",
                startEpochMs = epochAt(baseDate.minusDays(6), 10, 0),
                endEpochMs = epochAt(baseDate.minusDays(6), 10, 30),
                actualDurationMs = 30 * 60_000L,
                blockedAttempts = 2,
                outcome = SessionOutcome.COMPLETED,
                blockedByPackage = mapOf("com.instagram.android" to 2),
            ),
            SessionRecord(
                id = "d-0",
                startEpochMs = epochAt(baseDate, 12, 0),
                endEpochMs = epochAt(baseDate, 12, 45),
                actualDurationMs = 45 * 60_000L,
                blockedAttempts = 5,
                outcome = SessionOutcome.COMPLETED,
                blockedByPackage = mapOf(
                    "com.instagram.android" to 3,
                    "com.youtube" to 2,
                ),
            ),
        )

        val insights = InsightsCalculator.calculate(history, now, utc)

        assertEquals(7, insights.weeklyDays.size)
        assertEquals(30, insights.weeklyDays.first().focusedMinutes)
        assertEquals(45, insights.weeklyDays.last().focusedMinutes)
        assertEquals(true, insights.weeklyDays.last().isToday)
        assertEquals(75, insights.weekTotalFocusedMinutes)
        assertEquals("com.instagram.android", insights.topBlockedApps[0].packageName)
        assertEquals(5, insights.topBlockedApps[0].count)
        assertEquals("com.youtube", insights.topBlockedApps[1].packageName)
        assertEquals(2, insights.topBlockedApps[1].count)
    }

    private fun recordOn(
        date: LocalDate,
        outcome: SessionOutcome,
        id: String,
    ): SessionRecord {
        val start = epochAt(date, 12, 0)
        val end = epochAt(date, 12, 30)
        return SessionRecord(
            id = id,
            startEpochMs = start,
            endEpochMs = end,
            actualDurationMs = 30 * 60_000L,
            blockedAttempts = 1,
            outcome = outcome,
        )
    }
}
