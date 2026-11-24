package com.litephone.app.system

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.litephone.app.R

/**
 * Schedules and posts one-tap callback reminder notifications from missed or recent calls.
 */
class CallbackReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val rawNumber = intent?.getStringExtra(EXTRA_NUMBER)?.trim().orEmpty()
        val contactLabel = intent?.getStringExtra(EXTRA_LABEL)?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: rawNumber.ifEmpty { "Caller" }
        if (rawNumber.isEmpty()) return

        ensureChannel(context)
        val callIntent = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", rawNumber, null)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val callPendingIntent = PendingIntent.getActivity(
            context,
            rawNumber.hashCode(),
            callIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Call back $contactLabel")
            .setContentText(rawNumber)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(callPendingIntent)
            .addAction(0, "Call now", callPendingIntent)
            .build()

        context.getSystemService(NotificationManager::class.java)
            ?.notify(NOTIF_ID_BASE + (rawNumber.hashCode() and 0x0FFF), notification)
    }

    companion object {
        private const val CHANNEL_ID = "lite_phone_callbacks"
        private const val NOTIF_ID_BASE = 7200
        private const val EXTRA_NUMBER = "extra_callback_number"
        private const val EXTRA_LABEL = "extra_callback_label"

        fun schedule(
            context: Context,
            number: String,
            label: String?,
            delayMinutes: Int,
        ) {
            if (number.isBlank() || delayMinutes <= 0) return
            val triggerAtMs = System.currentTimeMillis() + delayMinutes * 60_000L
            val intent = Intent(context, CallbackReminderReceiver::class.java).apply {
                putExtra(EXTRA_NUMBER, number)
                putExtra(EXTRA_LABEL, label.orEmpty())
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                (number + delayMinutes).hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
            }
        }

        private fun ensureChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "Callback Reminders",
                        NotificationManager.IMPORTANCE_HIGH,
                    ),
                )
            }
        }
    }
}
