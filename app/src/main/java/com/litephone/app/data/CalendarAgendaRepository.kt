package com.litephone.app.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.litephone.app.domain.model.CalendarEventItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Read-only local query against [CalendarContract.Instances] returning upcoming events in the
 * next 48 hours without holding write access.
 */
class CalendarAgendaRepository(context: Context) {

    private val appContext: Context = context.applicationContext

    suspend fun queryUpcomingEvents(
        nowEpochMs: Long = System.currentTimeMillis(),
        limit: Int = 5,
    ): List<CalendarEventItem> = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CALENDAR) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return@withContext emptyList()
        }
        val windowEndMs = nowEpochMs + WINDOW_MS
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, nowEpochMs)
        ContentUris.appendId(builder, windowEndMs)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
        )

        val results = ArrayList<CalendarEventItem>(limit)
        runCatching {
            appContext.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID)
                val titleCol = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val beginCol = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val endCol = cursor.getColumnIndex(CalendarContract.Instances.END)
                val allDayCol = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)

                while (cursor.moveToNext() && results.size < limit) {
                    val title = (if (titleCol >= 0) cursor.getString(titleCol) else null)?.trim().orEmpty()
                    if (title.isEmpty()) continue
                    val begin = if (beginCol >= 0) cursor.getLong(beginCol) else nowEpochMs
                    val end = if (endCol >= 0) cursor.getLong(endCol) else begin
                    if (end < nowEpochMs) continue
                    val id = if (idCol >= 0) cursor.getLong(idCol) else results.size.toLong()
                    val allDay = if (allDayCol >= 0) cursor.getInt(allDayCol) == 1 else false
                    results.add(
                        CalendarEventItem(
                            id = id,
                            title = title,
                            startEpochMs = begin,
                            endEpochMs = end,
                            allDay = allDay,
                        ),
                    )
                }
            }
        }
        results
    }

    private companion object {
        const val WINDOW_MS = 48 * 60 * 60_000L
    }
}
