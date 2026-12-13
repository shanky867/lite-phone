package com.litephone.app

import android.app.Application
import android.content.Context
import com.litephone.app.data.FocusRepository
import com.litephone.app.data.InstalledAppsRepository
import com.litephone.app.data.ScreenTimeRepository
import com.litephone.app.system.DndController
import com.litephone.app.system.FocusSessionController
import com.litephone.app.system.MindfulPauseController
import com.litephone.app.system.PermissionChecker
import com.litephone.app.system.SessionAlarmScheduler
import com.litephone.app.system.SystemPackageResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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

    val screenTimeRepository: ScreenTimeRepository by lazy {
        ScreenTimeRepository(appContext)
    }

    val mindfulPauseController: MindfulPauseController by lazy {
        MindfulPauseController()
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
            focusRepository.isLoaded.first { it }
            sessionController.reconcileSessionState()
        }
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
