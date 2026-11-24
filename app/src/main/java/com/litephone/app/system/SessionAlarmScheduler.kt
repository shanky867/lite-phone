package com.litephone.app.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Schedules and cancels the wake-up alarm that finalizes a focus session at its target end time.
 */
class SessionAlarmScheduler(context: Context) {

    private val appContext: Context = context.applicationContext
    private val alarmManager: AlarmManager? =
        appContext.getSystemService(AlarmManager::class.java)

    fun canScheduleExactAlarms(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return true
        }
        return alarmManager?.canScheduleExactAlarms() == true
    }

    fun scheduleSessionEnd(endEpochMs: Long) {
        val am = alarmManager ?: return
        val pendingIntent = createPendingIntent(PendingIntent.FLAG_UPDATE_CURRENT) ?: return

        if (canScheduleExactAlarms()) {
            try {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endEpochMs, pendingIntent)
                return
            } catch (_: SecurityException) {
                // Fall back to inexact allow-while-idle alarm if exact alarm permission was revoked.
            }
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endEpochMs, pendingIntent)
    }

    fun cancelSessionEnd() {
        val pendingIntent = createPendingIntent(PendingIntent.FLAG_NO_CREATE) ?: return
        alarmManager?.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun createPendingIntent(flags: Int): PendingIntent? {
        val intent = Intent(appContext, SessionEndReceiver::class.java).apply {
            action = ACTION_SESSION_END
        }
        return PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_SESSION_END,
            intent,
            flags or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_SESSION_END = "com.litephone.app.ACTION_SESSION_END"
        private const val REQUEST_CODE_SESSION_END = 1001
    }
}
