package com.litephone.app.system

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.litephone.app.LitePhoneApplication
import com.litephone.app.R
import com.litephone.app.domain.model.ActiveSession
import com.litephone.app.domain.model.SessionOutcome
import com.litephone.app.domain.model.SessionRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Date

/**
 * Foreground special-use service displaying the silent ongoing focus timer notification
 * and completing the session promptly once its scheduled end time arrives.
 */
class FocusSessionService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannels(this)
        val app = applicationContext as? LitePhoneApplication
        val repo = app?.container?.focusRepository
        val session = repo?.state?.value?.activeSession ?: repo?.readActiveSessionSnapshotSync()

        // Always enter foreground immediately to satisfy Android's foreground service start contract.
        val notification = buildOngoingNotification(this, session, System.currentTimeMillis())
        val foregroundType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, ONGOING_NOTIFICATION_ID, notification, foregroundType)

        if (app == null || repo == null) {
            stopForegroundAndSelf(startId)
            return START_NOT_STICKY
        }

        if (session == null && repo.isLoaded.value) {
            stopForegroundAndSelf(startId)
            return START_NOT_STICKY
        }

        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            runTickerLoop(app, startId)
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        tickerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private suspend fun runTickerLoop(app: LitePhoneApplication, startId: Int) {
        val repo = app.container.focusRepository
        if (!repo.isLoaded.value) {
            withTimeoutOrNull(REPOSITORY_LOAD_TIMEOUT_MS) {
                repo.isLoaded.first { it }
            }
        }
        val notificationManager = getSystemService(NotificationManager::class.java)
        while (serviceScope.isActive) {
            val active = repo.state.value.activeSession
            if (active == null) {
                stopForegroundAndSelf(startId)
                break
            }
            val now = System.currentTimeMillis()
            if (now >= active.endEpochMs) {
                app.container.sessionController.finishSession(SessionOutcome.COMPLETED)
                stopForegroundAndSelf(startId)
                break
            }
            notificationManager?.notify(
                ONGOING_NOTIFICATION_ID,
                buildOngoingNotification(this@FocusSessionService, active, now),
            )
            val remainingMs = (active.endEpochMs - now).coerceAtLeast(0L)
            delay(minOf(TICK_INTERVAL_MS, remainingMs.coerceAtLeast(MIN_TICK_MS)))
        }
    }

    private fun stopForegroundAndSelf(startId: Int) {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    companion object {
        const val CHANNEL_FOCUS_SESSION = "lite_phone_focus_session"
        const val CHANNEL_SESSION_COMPLETE = "lite_phone_session_complete"

        private const val ONGOING_NOTIFICATION_ID = 2001
        private const val COMPLETION_NOTIFICATION_ID = 2002
        private const val REQUEST_CODE_OPEN_HUB = 2101
        private const val REQUEST_CODE_OPEN_SUMMARY = 2102
        private const val TICK_INTERVAL_MS = 5_000L
        private const val MIN_TICK_MS = 250L
        private const val REPOSITORY_LOAD_TIMEOUT_MS = 5_000L

        fun start(context: Context) {
            val appContext = context.applicationContext
            ensureChannels(appContext)
            val intent = Intent(appContext, FocusSessionService::class.java)
            try {
                ContextCompat.startForegroundService(appContext, intent)
            } catch (_: IllegalStateException) {
                // Background FGS restriction (e.g. OEM/Android 15 edge cases): alarm & AccessibilityService still enforce the session.
            }
        }

        fun stop(context: Context) {
            val appContext = context.applicationContext
            appContext.stopService(Intent(appContext, FocusSessionService::class.java))
        }

        fun postCompletionNotification(context: Context, record: SessionRecord) {
            val appContext = context.applicationContext
            ensureChannels(appContext)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            val nm = appContext.getSystemService(NotificationManager::class.java) ?: return
            if (!nm.areNotificationsEnabled()) {
                return
            }
            val durationText = formatFocusedDuration(record.actualDurationMs)
            val attemptsText = if (record.blockedAttempts == 1) {
                "1 distraction paused"
            } else {
                "${record.blockedAttempts} distractions paused"
            }
            val notification = NotificationCompat.Builder(appContext, CHANNEL_SESSION_COMPLETE)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("Focus session complete")
                .setContentText("Focused for $durationText · $attemptsText")
                .setContentIntent(createMainActivityPendingIntent(appContext, REQUEST_CODE_OPEN_SUMMARY))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()

            runCatching {
                nm.notify(COMPLETION_NOTIFICATION_ID, notification)
            }
        }

        private fun ensureChannels(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val ongoingChannel = NotificationChannel(
                CHANNEL_FOCUS_SESSION,
                "Active focus session",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Silent ongoing countdown while Lite Phone focus mode is active."
                setShowBadge(false)
            }
            val completeChannel = NotificationChannel(
                CHANNEL_SESSION_COMPLETE,
                "Session complete",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Summary alert when your focus session completes."
            }
            nm.createNotificationChannel(ongoingChannel)
            nm.createNotificationChannel(completeChannel)
        }

        private fun buildOngoingNotification(
            context: Context,
            session: ActiveSession?,
            nowEpochMs: Long,
        ): Notification {
            val contentText = if (session != null) {
                val remainingMs = (session.endEpochMs - nowEpochMs).coerceAtLeast(0L)
                val remainingText = formatRemaining(remainingMs)
                val endTimeText = DateFormat.getTimeFormat(context).format(Date(session.endEpochMs))
                "Lite Phone active · $remainingText · Ends at $endTimeText"
            } else {
                "Lite Phone active"
            }
            return NotificationCompat.Builder(context, CHANNEL_FOCUS_SESSION)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("Lite Phone")
                .setContentText(contentText)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(createMainActivityPendingIntent(context, REQUEST_CODE_OPEN_HUB))
                .build()
        }

        private fun createMainActivityPendingIntent(context: Context, requestCode: Int): PendingIntent {
            val intent = Intent().apply {
                component = ComponentName(context, "com.litephone.app.MainActivity")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun formatRemaining(remainingMs: Long): String {
            if (remainingMs < 60_000L) {
                val seconds = (remainingMs / 1_000L).coerceAtLeast(1L)
                return "${seconds}s left"
            }
            val totalMinutes = ((remainingMs + 59_999L) / 60_000L).toInt()
            if (totalMinutes < 60) {
                return "${totalMinutes}m left"
            }
            val hours = totalMinutes / 60
            val minutes = totalMinutes % 60
            return if (minutes == 0) {
                "${hours}h left"
            } else {
                "${hours}h ${minutes}m left"
            }
        }

        private fun formatFocusedDuration(actualDurationMs: Long): String {
            val totalMinutes = (actualDurationMs / 60_000L).toInt()
            if (totalMinutes < 1) {
                val seconds = (actualDurationMs / 1_000L).coerceAtLeast(1L)
                return "${seconds}s"
            }
            val hours = totalMinutes / 60
            val minutes = totalMinutes % 60
            return when {
                hours == 0 -> "${minutes}m"
                minutes == 0 -> "${hours}h"
                else -> "${hours}h ${minutes}m"
            }
        }
    }
}
