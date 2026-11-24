package com.litephone.app.ui

import android.content.Intent
import android.graphics.drawable.Drawable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.litephone.app.AppContainer
import com.litephone.app.data.MarkdownNote
import com.litephone.app.data.RssCatalog
import com.litephone.app.domain.BlockingPolicyEngine
import com.litephone.app.domain.HomeAppsOrganizer
import com.litephone.app.domain.InsightsCalculator
import com.litephone.app.domain.StepCounterCalculator
import com.litephone.app.domain.WeatherFormatter
import com.litephone.app.domain.model.AppScreenTimeEntry
import com.litephone.app.domain.model.BatteryStatus
import com.litephone.app.domain.model.CalendarEventItem
import com.litephone.app.domain.model.CitySearchResult
import com.litephone.app.domain.model.DailyStepsSnapshot
import com.litephone.app.domain.model.DigestNotificationItem
import com.litephone.app.domain.model.DisplayAppInfo
import com.litephone.app.domain.model.FocusInsights
import com.litephone.app.domain.model.FocusPersistedState
import com.litephone.app.domain.model.HapticIntensity
import com.litephone.app.domain.model.HomeAlignment
import com.litephone.app.domain.model.InstalledAppInfo
import com.litephone.app.domain.model.LauncherFontStyle
import com.litephone.app.domain.model.MediaPlaybackState
import com.litephone.app.domain.model.OtpEntry
import com.litephone.app.domain.model.PermissionState
import com.litephone.app.domain.model.RssArticle
import com.litephone.app.domain.model.ScreenTimeSnapshot
import com.litephone.app.domain.model.SessionOutcome
import com.litephone.app.domain.model.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId

data class LitePhoneUiState(
    val persisted: FocusPersistedState = FocusPersistedState(),
    val insights: FocusInsights = FocusInsights(),
    val permissions: PermissionState = PermissionState(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val allLauncherApps: List<InstalledAppInfo> = emptyList(),
    val isLoadingApps: Boolean = false,
    val nowEpochMs: Long = System.currentTimeMillis(),
    val remainingMs: Long = 0L,
    /** Elapsed fraction in [0f, 1f] of the active session (0f at start, 1f at completion). */
    val progressFraction: Float = 0f,
    val allowedAppInfos: List<InstalledAppInfo> = emptyList(),
    val defaultDialerLabel: String = "Phone",
    val pinnedApps: List<DisplayAppInfo> = emptyList(),
    val alphabeticalApps: List<DisplayAppInfo> = emptyList(),
    val hiddenApps: List<DisplayAppInfo> = emptyList(),
    val allVisibleApps: List<DisplayAppInfo> = emptyList(),
    val batteryStatus: BatteryStatus = BatteryStatus(),
    val screenTime: ScreenTimeSnapshot = ScreenTimeSnapshot(),
    val todaySteps: Int = 0,
    val hasStepSensor: Boolean = false,
    val isRefreshingWeather: Boolean = false,
    val weatherStatusMessage: String? = null,
    val citySearchResults: List<CitySearchResult> = emptyList(),
    val isSearchingCities: Boolean = false,
    val isStateLoaded: Boolean = true,
    val inlineNotificationsByPackage: Map<String, List<DigestNotificationItem>> = emptyMap(),
    val digestNotifications: List<DigestNotificationItem> = emptyList(),
    val rssArticles: List<RssArticle> = emptyList(),
    val isRefreshingRss: Boolean = false,
    val calendarEvents: List<CalendarEventItem> = emptyList(),
    val mediaPlayback: MediaPlaybackState? = null,
    val markdownNotes: List<MarkdownNote> = emptyList(),
    val recentOtps: List<OtpEntry> = emptyList(),
    val topApps7d: List<AppScreenTimeEntry> = emptyList(),
    val topApps30d: List<AppScreenTimeEntry> = emptyList(),
    val isLowBatteryMinimal: Boolean = false,
)

private data class RepoSnapshot(
    val persisted: FocusPersistedState,
    val isStateLoaded: Boolean,
    val installedApps: List<InstalledAppInfo>,
    val allLauncherApps: List<InstalledAppInfo>,
    val isLoadingApps: Boolean,
)

private data class RuntimeSnapshot(
    val permissions: PermissionState,
    val nowEpochMs: Long,
    val defaultDialerLabel: String,
    val inlineNotificationsByPackage: Map<String, List<DigestNotificationItem>>,
    val digestNotifications: List<DigestNotificationItem>,
)

private data class WeatherUiTransientState(
    val isRefreshing: Boolean = false,
    val statusMessage: String? = null,
    val cityResults: List<CitySearchResult> = emptyList(),
    val isSearchingCities: Boolean = false,
)

private data class GlanceSnapshot(
    val batteryStatus: BatteryStatus,
    val screenTime: ScreenTimeSnapshot,
    val liveSteps: DailyStepsSnapshot?,
    val weatherTransient: WeatherUiTransientState,
)

private data class ToolsAndFeedsSnapshot(
    val rssArticles: List<RssArticle> = emptyList(),
    val isRefreshingRss: Boolean = false,
    val calendarEvents: List<CalendarEventItem> = emptyList(),
    val mediaPlayback: MediaPlaybackState? = null,
    val markdownNotes: List<MarkdownNote> = emptyList(),
    val recentOtps: List<OtpEntry> = emptyList(),
    val topApps7d: List<AppScreenTimeEntry> = emptyList(),
    val topApps30d: List<AppScreenTimeEntry> = emptyList(),
)

private data class TrendsAndExtras(
    val calendarEvents: List<CalendarEventItem> = emptyList(),
    val recentOtps: List<OtpEntry> = emptyList(),
    val topApps7d: List<AppScreenTimeEntry> = emptyList(),
    val topApps30d: List<AppScreenTimeEntry> = emptyList(),
)

class LitePhoneViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val permissionsState = MutableStateFlow(container.permissionChecker.checkPermissions())
    private val nowEpochMsState = MutableStateFlow(System.currentTimeMillis())
    private val defaultDialerLabelState = MutableStateFlow(
        container.systemPackageResolver.getDefaultDialerLabel().ifBlank { "Phone" },
    )
    private val batteryStatusState = MutableStateFlow(BatteryStatus())
    private val screenTimeState = MutableStateFlow(ScreenTimeSnapshot())
    private val liveStepsState = MutableStateFlow<DailyStepsSnapshot?>(null)
    private val weatherTransientState = MutableStateFlow(WeatherUiTransientState())
    private val trendsAndExtrasState = MutableStateFlow(TrendsAndExtras())

    private val stepMutex = Mutex()
    private val weatherMutex = Mutex()
    private var citySearchJob: Job? = null
    private var lastPersistedStepSnapshot: DailyStepsSnapshot? = null

    private val toolsAndFeedsFlow = combine(
        container.rssRepository.articles,
        container.rssRepository.isRefreshing,
        container.mediaPlaybackController.mediaState,
        container.markdownNotesRepository.notes,
        trendsAndExtrasState,
    ) { rssList, rssRefreshing, media, notes, extras ->
        ToolsAndFeedsSnapshot(
            rssArticles = rssList,
            isRefreshingRss = rssRefreshing,
            calendarEvents = extras.calendarEvents,
            mediaPlayback = media,
            markdownNotes = notes,
            recentOtps = extras.recentOtps,
            topApps7d = extras.topApps7d,
            topApps30d = extras.topApps30d,
        )
    }

    private val repoSnapshotFlow = combine(
        container.focusRepository.state,
        container.focusRepository.isLoaded,
        container.installedAppsRepository.apps,
        container.installedAppsRepository.allLauncherApps,
        container.installedAppsRepository.isLoading,
    ) { persisted, isLoaded, apps, allApps, isLoading ->
        RepoSnapshot(
            persisted = persisted,
            isStateLoaded = isLoaded,
            installedApps = apps,
            allLauncherApps = allApps,
            isLoadingApps = isLoading,
        )
    }

    private val runtimeSnapshotFlow = combine(
        permissionsState,
        nowEpochMsState,
        defaultDialerLabelState,
        container.notificationDigestRepository.inlineByPackage,
        container.notificationDigestRepository.digestItems,
    ) { permissions, nowEpochMs, dialerLabel, inlineByPkg, digestList ->
        RuntimeSnapshot(
            permissions = permissions,
            nowEpochMs = nowEpochMs,
            defaultDialerLabel = dialerLabel,
            inlineNotificationsByPackage = inlineByPkg,
            digestNotifications = digestList,
        )
    }

    private val glanceSnapshotFlow = combine(
        batteryStatusState,
        screenTimeState,
        liveStepsState,
        weatherTransientState,
    ) { battery, screenTime, liveSteps, weatherTransient ->
        GlanceSnapshot(
            batteryStatus = battery,
            screenTime = screenTime,
            liveSteps = liveSteps,
            weatherTransient = weatherTransient,
        )
    }

    val uiState: StateFlow<LitePhoneUiState> = combine(
        repoSnapshotFlow,
        runtimeSnapshotFlow,
        glanceSnapshotFlow,
        toolsAndFeedsFlow,
    ) { repo, runtime, glance, toolsFeeds ->
        val activeSession = repo.persisted.activeSession
        val nowMs = runtime.nowEpochMs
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
        val renamedApps = repo.persisted.renamedApps
        val allowedAppInfos = repo.persisted.allowedPackages
            .asSequence()
            .filterNot { pkg ->
                pkg == BlockingPolicyEngine.LITE_PHONE_PACKAGE ||
                    BlockingPolicyEngine.isGuardedPackage(pkg)
            }
            .map { pkg ->
                val baseInfo = appsByPackage[pkg]
                val rawLabel = baseInfo?.label ?: container.installedAppsRepository.getAppLabel(pkg)
                val customLabel = renamedApps[pkg]?.trim()?.takeIf { it.isNotEmpty() }
                InstalledAppInfo(
                    packageName = pkg,
                    label = customLabel ?: rawLabel,
                    isSystemApp = baseInfo?.isSystemApp ?: false,
                )
            }
            .sortedBy { it.label.lowercase() }
            .toList()

        val organizedApps = HomeAppsOrganizer.organize(
            allLauncherApps = repo.allLauncherApps,
            state = repo.persisted,
        )

        val todayDateIso = Instant.ofEpochMilli(nowMs)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .toString()

        val effectiveStepsSnapshot = when {
            glance.liveSteps != null &&
                glance.liveSteps.dateIso == todayDateIso &&
                (
                    repo.persisted.dailySteps.dateIso != todayDateIso ||
                        glance.liveSteps.todaySteps >= repo.persisted.dailySteps.todaySteps
                    ) -> glance.liveSteps

            else -> repo.persisted.dailySteps
        }

        val todaySteps = StepCounterCalculator.effectiveTodaySteps(
            snapshot = effectiveStepsSnapshot,
            todayDateIso = todayDateIso,
        )

        val lowBatteryThreshold = repo.persisted.batterySaverMinimalThresholdPercent
        val isLowBatteryMinimal = lowBatteryThreshold > 0 &&
            glance.batteryStatus.percent in 1..lowBatteryThreshold &&
            !glance.batteryStatus.isCharging

        LitePhoneUiState(
            persisted = repo.persisted,
            insights = InsightsCalculator.calculate(repo.persisted.history, nowMs),
            permissions = runtime.permissions,
            installedApps = repo.installedApps,
            allLauncherApps = repo.allLauncherApps,
            isLoadingApps = repo.isLoadingApps,
            nowEpochMs = nowMs,
            remainingMs = remainingMs,
            progressFraction = progressFraction,
            allowedAppInfos = allowedAppInfos,
            defaultDialerLabel = runtime.defaultDialerLabel,
            pinnedApps = organizedApps.pinnedApps,
            alphabeticalApps = organizedApps.alphabeticalApps,
            hiddenApps = organizedApps.hiddenApps,
            allVisibleApps = organizedApps.allVisibleApps,
            batteryStatus = glance.batteryStatus,
            screenTime = glance.screenTime,
            todaySteps = todaySteps,
            hasStepSensor = container.stepCounterTracker.hasStepSensor,
            isRefreshingWeather = glance.weatherTransient.isRefreshing,
            weatherStatusMessage = glance.weatherTransient.statusMessage,
            citySearchResults = glance.weatherTransient.cityResults,
            isSearchingCities = glance.weatherTransient.isSearchingCities,
            isStateLoaded = repo.isStateLoaded,
            inlineNotificationsByPackage = runtime.inlineNotificationsByPackage,
            digestNotifications = runtime.digestNotifications,
            rssArticles = toolsFeeds.rssArticles,
            isRefreshingRss = toolsFeeds.isRefreshingRss,
            calendarEvents = toolsFeeds.calendarEvents,
            mediaPlayback = toolsFeeds.mediaPlayback,
            markdownNotes = toolsFeeds.markdownNotes,
            recentOtps = toolsFeeds.recentOtps,
            topApps7d = toolsFeeds.topApps7d,
            topApps30d = toolsFeeds.topApps30d,
            isLowBatteryMinimal = isLowBatteryMinimal,
        )
    }.stateIn(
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
            allLauncherApps = container.installedAppsRepository.allLauncherApps.value,
            isLoadingApps = container.installedAppsRepository.isLoading.value,
            nowEpochMs = nowEpochMsState.value,
            defaultDialerLabel = defaultDialerLabelState.value,
            hasStepSensor = container.stepCounterTracker.hasStepSensor,
            isStateLoaded = container.focusRepository.isLoaded.value,
        ),
    )

    init {
        refreshPermissions()
        refreshInstalledApps()
        refreshNotes()
        refreshRssFeeds(force = false)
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
        permissionsState.value = container.permissionChecker.checkPermissions()
        val resolvedDialer = container.systemPackageResolver.getDefaultDialerLabel()
        if (resolvedDialer.isNotBlank()) {
            defaultDialerLabelState.value = resolvedDialer
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            container.installedAppsRepository.refreshApps()
        }
    }

    fun reconcileSessionState() {
        nowEpochMsState.value = System.currentTimeMillis()
        viewModelScope.launch {
            container.sessionController.reconcileSessionState()
        }
    }

    fun startDurationSession(durationMs: Long) {
        viewModelScope.launch {
            container.sessionController.startSession(durationMs)
            nowEpochMsState.value = System.currentTimeMillis()
        }
    }

    fun startUntilTimeSession(endEpochMs: Long) {
        viewModelScope.launch {
            container.sessionController.startSessionUntil(endEpochMs)
            nowEpochMsState.value = System.currentTimeMillis()
        }
    }

    fun extendSession(additionalMs: Long = 15 * 60_000L) {
        viewModelScope.launch {
            container.sessionController.extendSession(additionalMs)
            nowEpochMsState.value = System.currentTimeMillis()
        }
    }

    fun confirmEmergencyExit() {
        viewModelScope.launch {
            container.sessionController.finishSession(SessionOutcome.ENDED_EARLY)
            nowEpochMsState.value = System.currentTimeMillis()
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

    fun setAutoDndEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.focusRepository.setAutoDndEnabled(enabled)
        }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            container.focusRepository.setUseDynamicColor(enabled)
        }
    }

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            container.focusRepository.setThemeMode(themeMode)
        }
    }

    fun setShowHomeAppIcons(enabled: Boolean) {
        viewModelScope.launch {
            container.focusRepository.setShowHomeAppIcons(enabled)
        }
    }

    fun setSetupCompleted(completed: Boolean = true) {
        viewModelScope.launch {
            container.focusRepository.setSetupCompleted(completed)
        }
    }

    fun setAutoMatchWallpaper(enabled: Boolean) {
        viewModelScope.launch {
            container.focusRepository.setAutoMatchWallpaper(enabled)
        }
    }

    fun applyMatchingWallpaper(
        backgroundColorArgb: Int,
        surfaceContainerArgb: Int,
        primaryAccentArgb: Int,
        isDark: Boolean,
        dimAtNight: Boolean = false,
        force: Boolean = false,
    ) {
        viewModelScope.launch {
            container.wallpaperController.applyMatchingWallpaper(
                backgroundColorArgb = backgroundColorArgb,
                surfaceContainerArgb = surfaceContainerArgb,
                primaryAccentArgb = primaryAccentArgb,
                isDark = isDark,
                dimAtNight = dimAtNight,
                force = force,
            )
        }
    }

    fun togglePinnedPackage(packageName: String) {
        viewModelScope.launch {
            container.focusRepository.togglePinnedPackage(packageName)
        }
    }

    fun hidePackage(packageName: String) {
        viewModelScope.launch {
            container.focusRepository.hidePackage(packageName)
        }
    }

    fun unhidePackage(packageName: String) {
        viewModelScope.launch {
            container.focusRepository.unhidePackage(packageName)
        }
    }

    fun renamePackage(packageName: String, customLabel: String) {
        viewModelScope.launch {
            container.focusRepository.renamePackage(packageName, customLabel)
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

    fun setDailyFocusGoalMinutes(minutes: Int) {
        viewModelScope.launch {
            container.focusRepository.setDailyFocusGoalMinutes(minutes)
        }
    }

    fun setShowWeatherInClock(enabled: Boolean) {
        viewModelScope.launch {
            container.focusRepository.setShowWeatherInClock(enabled)
        }
    }

    fun setShowScreenTimeInClock(enabled: Boolean) {
        viewModelScope.launch {
            container.focusRepository.setShowScreenTimeInClock(enabled)
        }
    }

    fun setShowStepsInClock(enabled: Boolean) {
        viewModelScope.launch {
            container.focusRepository.setShowStepsInClock(enabled)
        }
    }

    fun setShowBatteryInClock(enabled: Boolean) {
        viewModelScope.launch {
            container.focusRepository.setShowBatteryInClock(enabled)
        }
    }

    fun setUseFahrenheit(enabled: Boolean) {
        viewModelScope.launch {
            container.focusRepository.setUseFahrenheit(enabled)
        }
    }

    fun updateBatteryStatus(percent: Int, isCharging: Boolean) {
        val safePercent = if (percent in 0..100) percent else -1
        batteryStatusState.value = BatteryStatus(percent = safePercent, isCharging = isCharging)
    }

    fun onStepSensorReading(totalStepsSinceBoot: Long) {
        viewModelScope.launch {
            stepMutex.withLock {
                val todayIso = Instant.ofEpochMilli(System.currentTimeMillis())
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
                    .toString()
                val persisted = container.focusRepository.state.value.dailySteps
                val current = liveStepsState.value?.takeIf { it.dateIso == todayIso } ?: persisted
                val updated = StepCounterCalculator.update(
                    previous = current,
                    currentSensorTotal = totalStepsSinceBoot,
                    todayDateIso = todayIso,
                )
                if (updated != current) {
                    liveStepsState.value = updated
                    val persistedBaseline = lastPersistedStepSnapshot ?: persisted
                    val shouldPersist = persistedBaseline.dateIso != updated.dateIso ||
                        persistedBaseline.baselineSensorSteps != updated.baselineSensorSteps ||
                        (updated.todaySteps - persistedBaseline.todaySteps) >= STEP_PERSIST_BATCH
                    if (shouldPersist) {
                        lastPersistedStepSnapshot = updated
                        container.focusRepository.updateDailySteps(updated)
                    }
                }
            }
        }
    }

    fun refreshScreenTime() {
        val perms = container.permissionChecker.checkPermissions()
        permissionsState.value = perms
        if (!perms.usageStatsGranted) {
            screenTimeState.value = ScreenTimeSnapshot()
            return
        }
        viewModelScope.launch {
            val nowMs = System.currentTimeMillis()
            val snapshot = container.screenTimeRepository.queryTodayScreenTime(
                nowEpochMs = nowMs,
                labelResolver = ::getDisplayAppLabel,
            )
            screenTimeState.value = snapshot
            val todayIso = Instant.ofEpochMilli(nowMs)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .toString()
            container.focusRepository.updateDailyAwarenessScreenTime(
                dateIso = todayIso,
                minutes = (snapshot.totalDurationMs / 60_000L).toInt(),
            )
            val apps7d = container.screenTimeRepository.queryMultiDayTopApps(7, nowMs, ::getDisplayAppLabel)
            val apps30d = container.screenTimeRepository.queryMultiDayTopApps(30, nowMs, ::getDisplayAppLabel)
            trendsAndExtrasState.update { it.copy(topApps7d = apps7d, topApps30d = apps30d) }
        }
    }

    fun refreshWeatherIfStale() {
        val persisted = container.focusRepository.state.value
        if (!persisted.showWeatherInClock) return
        if (WeatherFormatter.isCacheStale(persisted.weatherCache, System.currentTimeMillis())) {
            refreshWeatherNow()
        }
    }

    fun refreshWeatherNow() {
        viewModelScope.launch {
            weatherMutex.withLock {
                val persisted = container.focusRepository.state.value
                val cache = persisted.weatherCache
                val hasCoarseLocation = container.permissionChecker.checkPermissions().coarseLocationGranted
                if (cache == null && !hasCoarseLocation) {
                    return@withLock
                }

                weatherTransientState.update { it.copy(isRefreshing = true, statusMessage = null) }
                try {
                    val result = if (cache != null && cache.isManualLocation) {
                        container.weatherRepository.fetchWeather(
                            lat = cache.latitude,
                            lon = cache.longitude,
                            locationName = cache.locationName,
                            isManual = true,
                        )
                    } else if (hasCoarseLocation) {
                        val coords = container.weatherRepository.resolveCoarseLocation()
                        if (coords != null) {
                            val city = container.weatherRepository.reverseGeocodeCity(
                                coords.first,
                                coords.second,
                            )
                            container.weatherRepository.fetchWeather(
                                lat = coords.first,
                                lon = coords.second,
                                locationName = city,
                                isManual = false,
                            )
                        } else if (cache != null) {
                            container.weatherRepository.fetchWeather(
                                lat = cache.latitude,
                                lon = cache.longitude,
                                locationName = cache.locationName,
                                isManual = cache.isManualLocation,
                            )
                        } else {
                            Result.failure(IllegalStateException("Location unavailable right now. Choose a city below."))
                        }
                    } else if (cache != null) {
                        container.weatherRepository.fetchWeather(
                            lat = cache.latitude,
                            lon = cache.longitude,
                            locationName = cache.locationName,
                            isManual = cache.isManualLocation,
                        )
                    } else {
                        Result.failure(IllegalStateException("Choose a city or allow approximate location."))
                    }

                    result.onSuccess { fresh ->
                        container.focusRepository.updateWeatherCache(fresh)
                        weatherTransientState.update { it.copy(statusMessage = null) }
                    }.onFailure { err ->
                        weatherTransientState.update {
                            it.copy(statusMessage = err.message ?: "Unable to refresh weather")
                        }
                    }
                } finally {
                    weatherTransientState.update { it.copy(isRefreshing = false) }
                }
            }
        }
    }

    fun selectWeatherCity(city: CitySearchResult) {
        viewModelScope.launch {
            weatherMutex.withLock {
                weatherTransientState.update {
                    it.copy(isRefreshing = true, statusMessage = null, cityResults = emptyList())
                }
                try {
                    val result = container.weatherRepository.fetchWeather(
                        lat = city.latitude,
                        lon = city.longitude,
                        locationName = city.name,
                        isManual = true,
                    )
                    result.onSuccess { fresh ->
                        container.focusRepository.updateWeatherCache(fresh)
                        weatherTransientState.update { it.copy(statusMessage = null) }
                    }.onFailure { err ->
                        weatherTransientState.update {
                            it.copy(statusMessage = err.message ?: "Unable to fetch weather for ${city.name}")
                        }
                    }
                } finally {
                    weatherTransientState.update { it.copy(isRefreshing = false) }
                }
            }
        }
    }

    fun useCurrentLocationForWeather() {
        viewModelScope.launch {
            weatherMutex.withLock {
                val hasPermission = container.permissionChecker.checkPermissions().coarseLocationGranted
                if (!hasPermission) {
                    weatherTransientState.update {
                        it.copy(statusMessage = "Approximate location permission is not granted.")
                    }
                    return@withLock
                }
                weatherTransientState.update { it.copy(isRefreshing = true, statusMessage = null) }
                try {
                    val coords = container.weatherRepository.resolveCoarseLocation()
                    if (coords == null) {
                        weatherTransientState.update {
                            it.copy(statusMessage = "Location unavailable right now. Pick a city below.")
                        }
                        return@withLock
                    }
                    val city = container.weatherRepository.reverseGeocodeCity(coords.first, coords.second)
                    val result = container.weatherRepository.fetchWeather(
                        lat = coords.first,
                        lon = coords.second,
                        locationName = city,
                        isManual = false,
                    )
                    result.onSuccess { fresh ->
                        container.focusRepository.updateWeatherCache(fresh)
                        weatherTransientState.update { it.copy(statusMessage = null) }
                    }.onFailure { err ->
                        weatherTransientState.update {
                            it.copy(statusMessage = err.message ?: "Unable to fetch local weather")
                        }
                    }
                } finally {
                    weatherTransientState.update { it.copy(isRefreshing = false) }
                }
            }
        }
    }

    fun searchWeatherCities(query: String) {
        citySearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            weatherTransientState.update {
                it.copy(cityResults = emptyList(), isSearchingCities = false)
            }
            return
        }
        citySearchJob = viewModelScope.launch {
            weatherTransientState.update { it.copy(isSearchingCities = true) }
            delay(300L)
            val result = container.weatherRepository.searchCities(trimmed)
            result.onSuccess { cities ->
                weatherTransientState.update {
                    it.copy(cityResults = cities, isSearchingCities = false)
                }
            }.onFailure { err ->
                weatherTransientState.update {
                    it.copy(
                        cityResults = emptyList(),
                        isSearchingCities = false,
                        statusMessage = err.message ?: "City search failed",
                    )
                }
            }
        }
    }

    fun clearCitySearch() {
        citySearchJob?.cancel()
        weatherTransientState.update {
            it.copy(cityResults = emptyList(), isSearchingCities = false, statusMessage = null)
        }
    }

    fun hasMindfulPausePass(packageName: String): Boolean =
        container.mindfulPauseController.hasActivePass(packageName)

    fun grantMindfulPausePass(packageName: String) {
        container.mindfulPauseController.grantPass(packageName)
    }

    suspend fun loadAppIcon(packageName: String, activityName: String? = null): Drawable? =
        container.installedAppsRepository.loadAppIcon(packageName, activityName)

    fun getAppLabel(packageName: String): String =
        container.installedAppsRepository.getAppLabel(packageName)

    fun getDisplayAppLabel(packageName: String): String {
        val custom = container.focusRepository.state.value.renamedApps[packageName]
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        return custom ?: container.installedAppsRepository.getAppLabel(packageName)
    }

    fun getLaunchIntent(packageName: String, activityName: String? = null): Intent? =
        container.installedAppsRepository.getLaunchIntent(packageName, activityName)

    fun getDefaultDialerLaunchIntent(): Intent? =
        container.systemPackageResolver.getDefaultDialerLaunchIntent()

    fun getDefaultClockLaunchIntent(): Intent? =
        container.systemPackageResolver.getDefaultClockLaunchIntent()

    fun getDefaultCalendarLaunchIntent(): Intent? =
        container.systemPackageResolver.getDefaultCalendarLaunchIntent()

    fun createAccessibilitySettingsIntent(): Intent =
        container.permissionChecker.createAccessibilitySettingsIntent()

    fun createAppDetailsSettingsIntent(): Intent =
        container.permissionChecker.createAppDetailsSettingsIntent()

    fun createAppDetailsIntent(packageName: String): Intent =
        container.permissionChecker.createAppDetailsIntent(packageName)

    fun createUninstallIntent(packageName: String): Intent =
        container.permissionChecker.createUninstallIntent(packageName)

    fun createDndSettingsIntent(): Intent =
        container.permissionChecker.createDndSettingsIntent()

    fun createExactAlarmSettingsIntent(): Intent =
        container.permissionChecker.createExactAlarmSettingsIntent()

    fun createNotificationSettingsIntent(): Intent =
        container.permissionChecker.createNotificationSettingsIntent()

    fun createUsageAccessSettingsIntent(): Intent =
        container.permissionChecker.createUsageAccessSettingsIntent()

    fun createRequestDefaultLauncherIntent(): Intent? =
        container.permissionChecker.createRequestDefaultLauncherIntent()

    fun createRequestDefaultDialerIntent(): Intent? =
        container.permissionChecker.createRequestDefaultDialerIntent()

    fun createHomeSettingsIntent(): Intent =
        container.permissionChecker.createHomeSettingsIntent()

    fun createNotificationListenerSettingsIntent(): Intent =
        container.permissionChecker.createNotificationListenerSettingsIntent()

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

    fun setNotificationDigestEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.focusRepository.setNotificationDigestEnabled(enabled)
        }
    }

    fun setAutoDismissDigestNotifications(enabled: Boolean) {
        viewModelScope.launch {
            container.focusRepository.setAutoDismissDigestNotifications(enabled)
        }
    }

    fun setDoubleTapToLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.focusRepository.setDoubleTapToLockEnabled(enabled)
        }
    }

    fun setSwipeDownNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.focusRepository.setSwipeDownNotificationsEnabled(enabled)
        }
    }

    fun setStrictLockModeDefault(enabled: Boolean) {
        viewModelScope.launch {
            container.focusRepository.setStrictLockModeDefault(enabled)
        }
    }

    fun dismissInlineNotificationsForPackage(packageName: String) {
        container.notificationDigestRepository.dismissInlineForPackage(packageName)
    }

    fun dismissDigestItem(key: String) {
        container.notificationDigestRepository.dismissDigestItem(key)
    }

    fun clearAllDigest() {
        container.notificationDigestRepository.clearAllDigest()
    }

    fun triggerNotificationIntent(key: String): Boolean =
        container.notificationDigestRepository.triggerNotificationIntent(key)

    fun refreshRssFeeds(force: Boolean = true) {
        viewModelScope.launch {
            val state = container.focusRepository.state.value
            val allFeeds = RssCatalog.allAvailableFeeds(state.customRssFeeds)
            val subscribed = allFeeds.filter { it.id in state.subscribedRssFeedIds }
            container.rssRepository.refreshFeeds(subscribed, force = force)
        }
    }

    fun toggleRssFeedSubscription(feedId: String) {
        viewModelScope.launch {
            container.focusRepository.toggleRssFeedSubscription(feedId)
            refreshRssFeeds(force = true)
        }
    }

    fun addCustomRssFeed(name: String, url: String, category: String = "Custom") {
        viewModelScope.launch {
            container.focusRepository.addCustomRssFeed(name, url, category)
            refreshRssFeeds(force = true)
        }
    }

    fun removeCustomRssFeed(feedId: String) {
        viewModelScope.launch {
            container.focusRepository.removeCustomRssFeed(feedId)
            refreshRssFeeds(force = true)
        }
    }

    fun refreshCalendarAndMediaAndOtps() {
        container.mediaPlaybackController.refresh()
        viewModelScope.launch {
            val calEvents = container.calendarAgendaRepository.queryUpcomingEvents()
            val otps = container.smsOtpRepository.loadRecentOtps()
            container.focusRepository.expireScratchpadIfNeeded()
            trendsAndExtrasState.update {
                it.copy(calendarEvents = calEvents, recentOtps = otps)
            }
        }
    }

    fun refreshNotes() {
        viewModelScope.launch {
            container.markdownNotesRepository.refresh()
        }
    }

    fun saveMarkdownNote(fileName: String?, content: String) {
        viewModelScope.launch {
            container.markdownNotesRepository.saveNote(fileName, content)
        }
    }

    fun deleteMarkdownNote(fileName: String) {
        viewModelScope.launch {
            container.markdownNotesRepository.deleteNote(fileName)
        }
    }

    fun toggleMediaPlayPause() = container.mediaPlaybackController.togglePlayPause()
    fun skipMediaNext() = container.mediaPlaybackController.skipNext()
    fun skipMediaPrevious() = container.mediaPlaybackController.skipPrevious()

    fun addTask(text: String) {
        viewModelScope.launch { container.focusRepository.addTask(text) }
    }

    fun toggleTaskCompleted(taskId: String) {
        viewModelScope.launch { container.focusRepository.toggleTaskCompleted(taskId) }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch { container.focusRepository.deleteTask(taskId) }
    }

    fun clearCompletedTasks() {
        viewModelScope.launch { container.focusRepository.clearCompletedTasks() }
    }

    fun addHabit(name: String) {
        viewModelScope.launch { container.focusRepository.addHabit(name) }
    }

    fun toggleHabitToday(habitId: String) {
        val todayIso = Instant.ofEpochMilli(System.currentTimeMillis())
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .toString()
        viewModelScope.launch { container.focusRepository.toggleHabitForDate(habitId, todayIso) }
    }

    fun deleteHabit(habitId: String) {
        viewModelScope.launch { container.focusRepository.deleteHabit(habitId) }
    }

    fun addCountdown(title: String, targetEpochMs: Long) {
        viewModelScope.launch { container.focusRepository.addCountdown(title, targetEpochMs) }
    }

    fun deleteCountdown(id: String) {
        viewModelScope.launch { container.focusRepository.deleteCountdown(id) }
    }

    fun updateScratchpad(text: String) {
        viewModelScope.launch { container.focusRepository.updateScratchpad(text) }
    }

    fun setDailyIntention(text: String) {
        val todayIso = Instant.ofEpochMilli(System.currentTimeMillis())
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .toString()
        viewModelScope.launch { container.focusRepository.setDailyIntention(todayIso, text) }
    }

    fun setEndOfDayReflection(worthIt: Boolean) {
        val todayIso = Instant.ofEpochMilli(System.currentTimeMillis())
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .toString()
        viewModelScope.launch { container.focusRepository.setEndOfDayReflection(todayIso, worthIt) }
    }

    fun setFontStyle(style: LauncherFontStyle) {
        viewModelScope.launch { container.focusRepository.setFontStyle(style) }
    }

    fun setFontScale(scale: Float) {
        viewModelScope.launch { container.focusRepository.setFontScale(scale) }
    }

    fun setFontWeightOffset(offset: Int) {
        viewModelScope.launch { container.focusRepository.setFontWeightOffset(offset) }
    }

    fun setHomeAlignment(alignment: HomeAlignment) {
        viewModelScope.launch { container.focusRepository.setHomeAlignment(alignment) }
    }

    fun setHapticIntensity(intensity: HapticIntensity) {
        viewModelScope.launch { container.focusRepository.setHapticIntensity(intensity) }
    }

    fun setNightDimWallpaperEnabled(enabled: Boolean) {
        viewModelScope.launch { container.focusRepository.setNightDimWallpaperEnabled(enabled) }
    }

    fun setBatterySaverMinimalThresholdPercent(percent: Int) {
        viewModelScope.launch { container.focusRepository.setBatterySaverMinimalThresholdPercent(percent) }
    }

    fun setLockScreenOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch { container.focusRepository.setLockScreenOverlayEnabled(enabled) }
    }

    fun setDailyIntentionEnabled(enabled: Boolean) {
        viewModelScope.launch { container.focusRepository.setDailyIntentionEnabled(enabled) }
    }

    fun setScreenTimeGoalMinutes(minutes: Int) {
        viewModelScope.launch { container.focusRepository.setScreenTimeGoalMinutes(minutes) }
    }

    fun toggleBedtimeMode(enabled: Boolean) {
        viewModelScope.launch {
            container.focusRepository.setBedtimeModeEnabled(enabled)
            if (enabled) {
                container.dndController.applyFocusDndIfAllowed()
            } else {
                container.dndController.restoreDnd(null)
            }
        }
    }

    fun setBedtimeSchedule(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
        viewModelScope.launch {
            container.focusRepository.setBedtimeSchedule(startHour, startMinute, endHour, endMinute)
        }
    }

    fun exportSettingsJson(): String = container.focusRepository.exportSettingsJson()

    fun importSettingsJson(rawJson: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = container.focusRepository.importSettingsJson(rawJson)
            onResult(result.isSuccess)
        }
    }

    companion object {
        private const val STEP_PERSIST_BATCH = 5

        fun provideFactory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(LitePhoneViewModel::class.java)) {
                        return LitePhoneViewModel(container) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
    }
}
