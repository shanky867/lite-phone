package com.litephone.app.ui

import android.content.Intent
import android.graphics.drawable.Drawable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.litephone.app.AppContainer
import com.litephone.app.domain.BlockingPolicyEngine
import com.litephone.app.domain.InsightsCalculator
import com.litephone.app.domain.model.FocusInsights
import com.litephone.app.domain.model.FocusPersistedState
import com.litephone.app.domain.model.InstalledAppInfo
import com.litephone.app.domain.model.PermissionState
import com.litephone.app.domain.model.ScreenTimeSnapshot
import com.litephone.app.domain.model.SessionOutcome
import com.litephone.app.domain.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class LitePhoneUiState(
    val persisted: FocusPersistedState = FocusPersistedState(),
    val insights: FocusInsights = FocusInsights(),
    val permissions: PermissionState = PermissionState(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val isLoadingApps: Boolean = false,
    val nowEpochMs: Long = System.currentTimeMillis(),
    val remainingMs: Long = 0L,
    /** Elapsed fraction in [0f, 1f] of the active session (0f at start, 1f at completion). */
    val progressFraction: Float = 0f,
    val allowedAppInfos: List<InstalledAppInfo> = emptyList(),
    val defaultDialerLabel: String = "Phone",
    val screenTime: ScreenTimeSnapshot = ScreenTimeSnapshot(),
    val isStateLoaded: Boolean = true,
)

private data class RepoSnapshot(
    val persisted: FocusPersistedState,
    val isStateLoaded: Boolean,
    val installedApps: List<InstalledAppInfo>,
    val isLoadingApps: Boolean,
)

class LitePhoneViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val permissionsState = MutableStateFlow(PermissionState())
    private val nowEpochMsState = MutableStateFlow(System.currentTimeMillis())
    private val defaultDialerLabelState = MutableStateFlow("Phone")
    private val screenTimeState = MutableStateFlow(ScreenTimeSnapshot())

    private val repoSnapshotFlow = combine(
        container.focusRepository.state,
        container.focusRepository.isLoaded,
        container.installedAppsRepository.apps,
        container.installedAppsRepository.isLoading,
    ) { persisted, isLoaded, apps, isLoading ->
        RepoSnapshot(
            persisted = persisted,
            isStateLoaded = isLoaded,
            installedApps = apps,
            isLoadingApps = isLoading,
        )
    }

    val uiState: StateFlow<LitePhoneUiState> = combine(
        repoSnapshotFlow,
        permissionsState,
        nowEpochMsState,
        defaultDialerLabelState,
        screenTimeState,
    ) { repo, permissions, nowMs, dialerLabel, screenTime ->
        val activeSession = repo.persisted.activeSession
        val remainingMs = if (activeSession != null) {
            (activeSession.endEpochMs - nowMs).coerceAtLeast(0L)
        } else {
            0L
        }
        val progressFraction = if (activeSession != null) {
            val totalSpan = (activeSession.endEpochMs - activeSession.startEpochMs).coerceAtLeast(1L)
            val elapsed = (nowMs - activeSession.startEpochMs).coerceIn(0L, totalSpan)
            (elapsed.toDouble() / totalSpan.toDouble()).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

        val appsByPackage = repo.installedApps.associateBy { it.packageName }
        val allowedAppInfos = repo.persisted.allowedPackages
            .asSequence()
            .filterNot { pkg ->
                pkg == BlockingPolicyEngine.LITE_PHONE_PACKAGE ||
                    BlockingPolicyEngine.isGuardedPackage(pkg)
            }
            .map { pkg ->
                val baseInfo = appsByPackage[pkg]
                val label = baseInfo?.label ?: container.installedAppsRepository.getAppLabel(pkg)
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    isSystemApp = baseInfo?.isSystemApp ?: false,
                    activityName = baseInfo?.activityName,
                )
            }
            .sortedBy { it.label.lowercase() }
            .toList()

        LitePhoneUiState(
            persisted = repo.persisted,
            insights = InsightsCalculator.calculate(repo.persisted.history, nowMs),
            permissions = permissions,
            installedApps = repo.installedApps,
            isLoadingApps = repo.isLoadingApps,
            nowEpochMs = nowMs,
            remainingMs = remainingMs,
            progressFraction = progressFraction,
            allowedAppInfos = allowedAppInfos,
            defaultDialerLabel = dialerLabel,
            screenTime = screenTime,
            isStateLoaded = repo.isStateLoaded,
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LitePhoneUiState(
            persisted = container.focusRepository.state.value,
            insights = InsightsCalculator.calculate(
                container.focusRepository.state.value.history,
                nowEpochMsState.value,
            ),
            permissions = permissionsState.value,
            installedApps = container.installedAppsRepository.apps.value,
            isLoadingApps = container.installedAppsRepository.isLoading.value,
            nowEpochMs = nowEpochMsState.value,
            defaultDialerLabel = defaultDialerLabelState.value,
            isStateLoaded = container.focusRepository.isLoaded.value,
        ),
    )

    init {
        refreshPermissions()
        refreshInstalledApps()
        observeActiveSessionTicker()
    }

    private fun observeActiveSessionTicker() {
        viewModelScope.launch {
            container.focusRepository.state
                .map { it.activeSession?.let { s -> s.id to s.endEpochMs } }
                .distinctUntilChanged()
                .collectLatest { sessionKey ->
                    var reconciledForSession = false
                    while (isActive) {
                        val now = System.currentTimeMillis()
                        nowEpochMsState.value = now
                        if (sessionKey != null) {
                            if (now >= sessionKey.second && !reconciledForSession) {
                                reconciledForSession = true
                                container.sessionController.reconcileSessionState()
                            }
                            delay(1_000L)
                        } else {
                            val delayToNextMinute = (60_000L - (now % 60_000L)).coerceIn(500L, 15_000L)
                            delay(delayToNextMinute)
                        }
                    }
                }
        }
    }

    fun refreshPermissions() {
        viewModelScope.launch(Dispatchers.IO) {
            val checked = container.permissionChecker.checkPermissions()
            permissionsState.value = checked
            defaultDialerLabelState.value = container.systemPackageResolver.getDefaultDialerLabel()
            if (checked.usageStatsGranted) {
                screenTimeState.value = container.screenTimeRepository.queryTodayScreenTime(
                    nowEpochMs = System.currentTimeMillis(),
                    labelResolver = ::getDisplayAppLabel,
                )
            }
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            container.installedAppsRepository.refreshApps()
        }
    }

    fun refreshInstalledAppsIfEmpty() {
        if (container.installedAppsRepository.apps.value.isEmpty()) {
            refreshInstalledApps()
        }
    }

    fun refreshScreenTime() {
        if (!permissionsState.value.usageStatsGranted) return
        viewModelScope.launch(Dispatchers.IO) {
            screenTimeState.value = container.screenTimeRepository.queryTodayScreenTime(
                nowEpochMs = System.currentTimeMillis(),
                labelResolver = ::getDisplayAppLabel,
            )
        }
    }

    fun reconcileSessionState() {
        viewModelScope.launch {
            container.sessionController.reconcileSessionState()
        }
    }

    fun startDurationSession(durationMs: Long) {
        viewModelScope.launch {
            container.sessionController.startSession(durationMs)
        }
    }

    fun startUntilTimeSession(endEpochMs: Long) {
        viewModelScope.launch {
            container.sessionController.startSessionUntil(endEpochMs)
        }
    }

    fun extendSession(additionalMs: Long = 15 * 60_000L) {
        viewModelScope.launch {
            container.sessionController.extendSession(additionalMs)
        }
    }

    fun confirmEmergencyExit() {
        viewModelScope.launch {
            container.sessionController.finishSession(SessionOutcome.ENDED_EARLY)
        }
    }

    fun dismissPendingSummary() {
        viewModelScope.launch {
            container.focusRepository.dismissPendingSummary()
        }
    }

    fun toggleAllowedPackage(packageName: String) {
        viewModelScope.launch {
            container.focusRepository.toggleAllowedPackage(packageName)
        }
    }

    fun toggleMindfulPausePackage(packageName: String) {
        viewModelScope.launch {
            container.focusRepository.toggleMindfulPausePackage(packageName)
        }
    }

    fun setMindfulPauseSeconds(seconds: Int) {
        viewModelScope.launch {
            container.focusRepository.setMindfulPauseSeconds(seconds)
        }
    }

    fun setAppDailyLimitMinutes(packageName: String, minutes: Int?) {
        viewModelScope.launch {
            container.focusRepository.setAppDailyLimitMinutes(packageName, minutes)
        }
    }

    fun toggleHardBlockOnLimit(packageName: String) {
        viewModelScope.launch {
            container.focusRepository.toggleHardBlockOnLimit(packageName)
        }
    }

    fun hasMindfulPausePass(packageName: String): Boolean =
        container.mindfulPauseController.hasActivePass(packageName)

    fun grantMindfulPausePass(packageName: String) {
        container.mindfulPauseController.grantPass(packageName)
    }

    fun setDailyFocusGoalMinutes(minutes: Int) {
        viewModelScope.launch {
            container.focusRepository.setDailyFocusGoalMinutes(minutes)
        }
    }

    fun setAutoDndEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.focusRepository.setAutoDndEnabled(enabled)
        }
    }

    fun setStrictLockModeDefault(enabled: Boolean) {
        viewModelScope.launch {
            container.focusRepository.setStrictLockModeDefault(enabled)
        }
    }

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            container.focusRepository.setThemeMode(themeMode)
        }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            container.focusRepository.setUseDynamicColor(enabled)
        }
    }

    suspend fun loadAppIcon(packageName: String, activityName: String? = null): Drawable? =
        container.installedAppsRepository.loadAppIcon(packageName, activityName)

    fun getLaunchIntent(packageName: String, activityName: String? = null): Intent? =
        container.installedAppsRepository.getLaunchIntent(packageName, activityName)

    fun getDefaultDialerLaunchIntent(): Intent? =
        container.systemPackageResolver.getDefaultDialerLaunchIntent()

    fun getDisplayAppLabel(packageName: String): String {
        val installed = container.installedAppsRepository.apps.value
            .firstOrNull { it.packageName == packageName }
            ?.label
        return installed ?: container.installedAppsRepository.getAppLabel(packageName)
    }

    fun createAccessibilitySettingsIntent(): Intent =
        container.permissionChecker.createAccessibilitySettingsIntent()

    fun createAppDetailsSettingsIntent(): Intent =
        container.permissionChecker.createAppDetailsSettingsIntent()

    fun createDndSettingsIntent(): Intent =
        container.permissionChecker.createDndSettingsIntent()

    fun createExactAlarmSettingsIntent(): Intent =
        container.permissionChecker.createExactAlarmSettingsIntent()

    fun createNotificationSettingsIntent(): Intent =
        container.permissionChecker.createNotificationSettingsIntent()

    fun createUsageAccessSettingsIntent(): Intent =
        container.permissionChecker.createUsageAccessSettingsIntent()

    companion object {
        fun provideFactory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return LitePhoneViewModel(container) as T
                }
            }
    }
}
