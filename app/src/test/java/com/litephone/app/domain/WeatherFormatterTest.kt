package com.litephone.app.domain

import com.litephone.app.domain.model.WeatherCache
import com.litephone.app.domain.model.WeatherConditionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherFormatterTest {

    @Test
    fun `maps wmo codes and formats celsius and fahrenheit`() {
        assertEquals(WeatherConditionType.CLEAR, WeatherFormatter.conditionType(0))
        assertEquals("Clear", WeatherFormatter.conditionLabel(0))
        assertEquals(WeatherConditionType.RAIN, WeatherFormatter.conditionType(63))
        assertEquals("Rain", WeatherFormatter.conditionLabel(63))
        assertEquals(WeatherConditionType.STORM, WeatherFormatter.conditionType(95))
        assertEquals("Storm", WeatherFormatter.conditionLabel(95))

        assertEquals("20°", WeatherFormatter.formatTemperature(20.4, useFahrenheit = false))
        assertEquals("69°", WeatherFormatter.formatTemperature(20.4, useFahrenheit = true))
    }

    @Test
    fun `isCacheStale checks null timestamps and ttl boundary`() {
        assertTrue(WeatherFormatter.isCacheStale(null, nowEpochMs = 1_000_000L))
        val freshCache = WeatherCache(updatedAtEpochMs = 1_000_000L)
        assertFalse(
            WeatherFormatter.isCacheStale(
                freshCache,
                nowEpochMs = 1_000_000L + 10 * 60_000L,
                ttlMs = 30 * 60_000L,
            ),
        )
        assertTrue(
            WeatherFormatter.isCacheStale(
                freshCache,
                nowEpochMs = 1_000_000L + 30 * 60_000L,
                ttlMs = 30 * 60_000L,
            ),
        )
    }
}
