package com.litephone.app.domain

import com.litephone.app.domain.model.WeatherCache
import com.litephone.app.domain.model.WeatherConditionType
import kotlin.math.roundToInt

/** Maps WMO weather codes and formats temperatures for the minimal clock glance strip. */
object WeatherFormatter {

    const val DEFAULT_CACHE_TTL_MS = 30 * 60_000L

    fun conditionType(wmoCode: Int): WeatherConditionType = when (wmoCode) {
        0 -> WeatherConditionType.CLEAR
        1, 2 -> WeatherConditionType.PARTLY_CLOUDY
        3 -> WeatherConditionType.CLOUDY
        45, 48 -> WeatherConditionType.FOG
        in 51..67, in 80..82 -> WeatherConditionType.RAIN
        in 71..77, 85, 86 -> WeatherConditionType.SNOW
        95, 96, 99 -> WeatherConditionType.STORM
        else -> WeatherConditionType.CLOUDY
    }

    fun conditionLabel(wmoCode: Int): String = when (wmoCode) {
        0 -> "Clear"
        1 -> "Mostly clear"
        2 -> "Partly cloudy"
        3 -> "Cloudy"
        45, 48 -> "Fog"
        in 51..57 -> "Drizzle"
        in 61..67 -> "Rain"
        in 71..77 -> "Snow"
        in 80..82 -> "Showers"
        85, 86 -> "Snow"
        95, 96, 99 -> "Storm"
        else -> "Cloudy"
    }

    fun formatTemperature(celsius: Double, useFahrenheit: Boolean): String {
        val value = if (useFahrenheit) {
            (celsius * 9.0 / 5.0) + 32.0
        } else {
            celsius
        }
        return "${value.roundToInt()}°"
    }

    fun isCacheStale(
        cache: WeatherCache?,
        nowEpochMs: Long,
        ttlMs: Long = DEFAULT_CACHE_TTL_MS,
    ): Boolean {
        if (cache == null || cache.updatedAtEpochMs <= 0L) {
            return true
        }
        return (nowEpochMs - cache.updatedAtEpochMs) >= ttlMs
    }
}
