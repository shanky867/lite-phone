package com.litephone.app.ui.screens

import android.content.Context
import android.text.format.DateFormat
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.Date

internal fun computeUntilEndEpochMs(
    nowEpochMs: Long,
    hour: Int,
    minute: Int,
): Pair<Long, Boolean> {
    val zone = ZoneId.systemDefault()
    val nowZdt = Instant.ofEpochMilli(nowEpochMs).atZone(zone)
    val todayCandidate = nowZdt.toLocalDate()
        .atTime(LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        .atZone(zone)
    val todayMs = todayCandidate.toInstant().toEpochMilli()
    return if (todayMs > nowEpochMs) {
        todayMs to false
    } else {
        todayCandidate.plusDays(1).toInstant().toEpochMilli() to true
    }
}

internal fun formatClockTime(context: Context, epochMs: Long): String =
    DateFormat.getTimeFormat(context).format(Date(epochMs))

internal fun formatDurationHuman(durationMs: Long): String {
    val totalMinutes = (durationMs.coerceAtLeast(0L) + 30_000L) / 60_000L
    if (totalMinutes < 1L) {
        val secs = (durationMs / 1_000L).coerceAtLeast(1L)
        return "$secs sec"
    }
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
        hours > 0L -> "${hours}h"
        else -> "$minutes min"
    }
}

internal fun formatMinutesCompact(totalMinutes: Int): String {
    val safe = totalMinutes.coerceAtLeast(0)
    val h = safe / 60
    val m = safe % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

internal fun formatDurationCompactMs(durationMs: Long): String {
    val totalMinutes = (durationMs.coerceAtLeast(0L) / 60_000L).toInt()
    return formatMinutesCompact(totalMinutes)
}
