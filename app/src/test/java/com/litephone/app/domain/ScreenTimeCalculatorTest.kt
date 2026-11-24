package com.litephone.app.domain

import com.litephone.app.domain.ScreenTimeCalculator.UsageEventSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ScreenTimeCalculatorTest {

    @Test
    fun `calculates foreground durations excluding launcher and handling screen off boundaries`() {
        val events = listOf(
            UsageEventSample("com.litephone.app", ScreenTimeCalculator.TYPE_RESUMED, 1_000L),
            UsageEventSample("com.litephone.app", ScreenTimeCalculator.TYPE_PAUSED, 50_000L),
            UsageEventSample("com.example.chat", ScreenTimeCalculator.TYPE_RESUMED, 60_000L),
            UsageEventSample("com.example.chat", ScreenTimeCalculator.TYPE_PAUSED, 180_000L),
            UsageEventSample("com.example.video", ScreenTimeCalculator.TYPE_RESUMED, 200_000L),
            UsageEventSample("android", ScreenTimeCalculator.TYPE_SCREEN_OFF, 290_000L),
            // Under 1 second transient should be dropped
            UsageEventSample("com.example.quick", ScreenTimeCalculator.TYPE_RESUMED, 300_000L),
            UsageEventSample("com.example.quick", ScreenTimeCalculator.TYPE_STOPPED, 300_500L),
        )

        val result = ScreenTimeCalculator.calculate(
            events = events.shuffled(),
            excludedPackages = setOf("com.litephone.app", "com.android.systemui", "android"),
            windowStartMs = 0L,
            windowEndMs = 400_000L,
        )

        assertFalse(result.containsKey("com.litephone.app"))
        assertFalse(result.containsKey("com.example.quick"))
        assertEquals(120_000L, result["com.example.chat"])
        assertEquals(90_000L, result["com.example.video"])
    }
}
