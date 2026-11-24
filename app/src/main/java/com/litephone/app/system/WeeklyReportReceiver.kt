package com.litephone.app.system

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.litephone.app.LitePhoneApplication
import com.litephone.app.MainActivity
import com.litephone.app.R
import com.litephone.app.domain.AwarenessCalculator
import com.litephone.app.domain.InsightsCalculator
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/**
 * Schedules a gentle Sunday evening weekly awareness report summarizing focus hours,
 * daily pickups, and under-goal streaks.
 */
class WeeklyReportReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext as? LitePhoneApplication ?: return
        val state = app.container.focusRepository.state.value
        val nowMs = System.currentTimeMillis()
        val insights = InsightsCalculator.calculate(state.history, nowMs)
        val pickups7d = AwarenessCalculator.lastNDaysPickups(state.awarenessHistory, 7).sumOf { it.second }
        val avgPickups = pickups7d / 7
        val focusHrs = insights.weekTotalFocusedMinutes / 60
        val focusRemMins = insights.weekTotalFocusedMinutes % 60
        val focusStr = if (focusHrs > 0) "${focusHrs}h ${focusRemMins}m" else "${focusRemMins}m"

        ensureChannel(context)
        val openAppIntent = PendingIntent.getActivity(
            context,
            REPORT_REQ_CODE,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Weekly Lite Phone Report")
            .setContentText("Focus: $focusStr · Avg $avgPickups pickups/day · ${insights.currentStreakDays}d streak")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .build()

        context.getSystemService(NotificationManager::class.java)?.notify(REPORT_NOTIF_ID, notification)
        scheduleNextSundayEvening(context)
    }

    companion object {
        private const val CHANNEL_ID = "lite_phone_weekly_report"
        private const val REPORT_REQ_CODE = 8801
        private const val REPORT_NOTIF_ID = 8802

        fun scheduleNextSundayEvening(context: Context) {
            val zone = ZoneId.systemDefault()
            val now = ZonedDateTime.now(zone)
            var nextSunday = now.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
                .withHour(20)
                .withMinute(0)
                .withSecond(0)
                .withNano(0)
            if (!nextSunday.isAfter(now)) {
                nextSunday = nextSunday.plusWeeks(1)
            }
            val triggerMs = nextSunday.toInstant().toEpochMilli()
            val intent = Intent(context, WeeklyReportReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                REPORT_REQ_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            alarmManager.setInexactRepeating(
                AlarmManager.RTC,
                triggerMs,
                AlarmManager.INTERVAL_DAY * 7L,
                pi,
            )
        }

        private fun ensureChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "Weekly Awareness Reports",
                        NotificationManager.IMPORTANCE_DEFAULT,
                    ),
                )
            }
        }
    }
}
