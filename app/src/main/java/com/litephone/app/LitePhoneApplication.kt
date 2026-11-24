package com.litephone.app

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.litephone.app.data.CalendarAgendaRepository
import com.litephone.app.data.FocusRepository
import com.litephone.app.data.InstalledAppsRepository
import com.litephone.app.data.MarkdownNotesRepository
import com.litephone.app.data.NotificationDigestRepository
import com.litephone.app.data.RssRepository
import com.litephone.app.data.ScreenTimeRepository
import com.litephone.app.data.SmsOtpRepository
import com.litephone.app.data.WeatherRepository
import com.litephone.app.system.DndController
import com.litephone.app.system.FocusSessionController
import com.litephone.app.system.LauncherWallpaperController
import com.litephone.app.system.MediaPlaybackController
import com.litephone.app.system.MindfulPauseController
import com.litephone.app.system.PermissionChecker
import com.litephone.app.system.SessionAlarmScheduler
import com.litephone.app.system.StepCounterTracker
import com.litephone.app.system.SystemPackageResolver
import com.litephone.app.system.WeeklyReportReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/**
 * Manual dependency container providing repositories, system controllers, and permission helpers
 * without reflection or heavyweight DI frameworks.
 */
class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val focusRepository: FocusRepository by lazy {
        FocusRepository(appContext)
    }

    val installedAppsRepository: InstalledAppsRepository by lazy {
        InstalledAppsRepository(appContext)
    }

    val systemPackageResolver: SystemPackageResolver by lazy {
        SystemPackageResolver(appContext)
    }

    val dndController: DndController by lazy {
        DndController(appContext)
    }

    val alarmScheduler: SessionAlarmScheduler by lazy {
        SessionAlarmScheduler(appContext)
    }

    val permissionChecker: PermissionChecker by lazy {
        PermissionChecker(appContext)
    }

    val weatherRepository: WeatherRepository by lazy {
        WeatherRepository(appContext)
    }

    val screenTimeRepository: ScreenTimeRepository by lazy {
        ScreenTimeRepository(appContext)
    }

    val mindfulPauseController: MindfulPauseController by lazy {
        MindfulPauseController()
    }

    val stepCounterTracker: StepCounterTracker by lazy {
        StepCounterTracker(appContext)
    }

    val wallpaperController: LauncherWallpaperController by lazy {
        LauncherWallpaperController(appContext)
    }

    val notificationDigestRepository: NotificationDigestRepository by lazy {
        NotificationDigestRepository()
    }

    val rssRepository: RssRepository by lazy {
        RssRepository(appContext)
    }

    val calendarAgendaRepository: CalendarAgendaRepository by lazy {
        CalendarAgendaRepository(appContext)
    }

    val mediaPlaybackController: MediaPlaybackController by lazy {
        MediaPlaybackController(appContext)
    }

    val smsOtpRepository: SmsOtpRepository by lazy {
        SmsOtpRepository(appContext)
    }

    val markdownNotesRepository: MarkdownNotesRepository by lazy {
        MarkdownNotesRepository(appContext)
    }

    val sessionController: FocusSessionController by lazy {
        FocusSessionController(
            context = appContext,
            focusRepository = focusRepository,
            dndController = dndController,
            alarmScheduler = alarmScheduler,
        )
    }

    fun onAppCreated() {
        appScope.launch {
            focusRepository
            focusRepository.expireScratchpadIfNeeded()
            sessionController.reconcileSessionState()
            WeeklyReportReceiver.scheduleNextSundayEvening(appContext)
        }
        registerUnlockAndLockReceiver()
    }

    private fun registerUnlockAndLockReceiver() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val action = intent?.action ?: return
                val nowMs = System.currentTimeMillis()
                val todayIso = Instant.ofEpochMilli(nowMs)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
                    .toString()

                if (action == Intent.ACTION_USER_PRESENT) {
                    appScope.launch {
                        focusRepository.recordPhoneUnlock(todayIso, nowMs)
                    }
                } else if (action == Intent.ACTION_SCREEN_ON) {
                    val state = focusRepository.state.value
                    if (state.lockScreenOverlayEnabled && state.activeSession == null) {
                        val lockIntent = Intent(appContext, LockScreenActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        runCatching { appContext.startActivity(lockIntent) }
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        ContextCompat.registerReceiver(
            appContext,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )
    }
}

class LitePhoneApplication : Application() {

    val container: AppContainer by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        AppContainer(this)
    }

    override fun onCreate() {
        super.onCreate()
        container.onAppCreated()
    }
}
