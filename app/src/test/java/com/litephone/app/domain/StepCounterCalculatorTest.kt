package com.litephone.app.domain

import com.litephone.app.domain.model.DailyStepsSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class StepCounterCalculatorTest {

    @Test
    fun `first reading establishes baseline with zero steps today`() {
        val snapshot = StepCounterCalculator.update(
            previous = DailyStepsSnapshot(),
            currentSensorTotal = 12_000L,
            todayDateIso = "2026-11-22",
        )

        assertEquals("2026-11-22", snapshot.dateIso)
        assertEquals(12_000L, snapshot.baselineSensorSteps)
        assertEquals(12_000L, snapshot.lastSensorSteps)
        assertEquals(0, snapshot.todaySteps)
    }

    @Test
    fun `subsequent readings accumulate deltas and handle device reboot cleanly`() {
        val s1 = StepCounterCalculator.update(
            previous = DailyStepsSnapshot(),
            currentSensorTotal = 10_000L,
            todayDateIso = "2026-11-22",
        )
        val s2 = StepCounterCalculator.update(
            previous = s1,
            currentSensorTotal = 10_450L,
            todayDateIso = "2026-11-22",
        )
        assertEquals(450, s2.todaySteps)

        // Device rebooted: hardware counter reset to 120
        val s3 = StepCounterCalculator.update(
            previous = s2,
            currentSensorTotal = 120L,
            todayDateIso = "2026-11-22",
        )
        assertEquals(570, s3.todaySteps)
        assertEquals(0L, s3.baselineSensorSteps)
        assertEquals(120L, s3.lastSensorSteps)

        // Continue walking after reboot
        val s4 = StepCounterCalculator.update(
            previous = s3,
            currentSensorTotal = 220L,
            todayDateIso = "2026-11-22",
        )
        assertEquals(670, s4.todaySteps)
    }

    @Test
    fun `date rollover resets daily step count and ignores negative sensor values`() {
        val yesterday = DailyStepsSnapshot(
            dateIso = "2026-11-21",
            baselineSensorSteps = 5_000L,
            lastSensorSteps = 8_200L,
            todaySteps = 3_200,
        )

        assertEquals(0, StepCounterCalculator.effectiveTodaySteps(yesterday, "2026-11-22"))

        val negativeIgnored = StepCounterCalculator.update(
            previous = yesterday,
            currentSensorTotal = -5L,
            todayDateIso = "2026-11-22",
        )
        assertEquals(yesterday, negativeIgnored)

        val rolledOver = StepCounterCalculator.update(
            previous = yesterday,
            currentSensorTotal = 8_200L,
            todayDateIso = "2026-11-22",
        )
        assertEquals("2026-11-22", rolledOver.dateIso)
        assertEquals(0, rolledOver.todaySteps)
        assertEquals(8_200L, rolledOver.baselineSensorSteps)
        assertEquals(0, StepCounterCalculator.effectiveTodaySteps(rolledOver, "2026-11-22"))
    }
}
