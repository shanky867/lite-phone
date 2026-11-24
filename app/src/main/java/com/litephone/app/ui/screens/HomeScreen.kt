package com.litephone.app.ui.screens

import android.graphics.drawable.Drawable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.absoluteValue
import com.litephone.app.domain.model.CitySearchResult
import com.litephone.app.domain.model.ThemeMode
import com.litephone.app.ui.LitePhoneUiState
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    uiState: LitePhoneUiState,
    onStartDurationSession: (Long) -> Unit,
    onStartUntilTimeSession: (Long) -> Unit,
    onToggleAutoDnd: (Boolean) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetUseDynamicColor: (Boolean) -> Unit,
    onOpenAllowedApps: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenSetup: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onLaunchDialer: () -> Unit = {},
    onSetDefaultLauncher: () -> Unit = {},
    loadAppIcon: suspend (String, String?) -> Drawable? = { _, _ -> null },
    onLaunchApp: (String, String?) -> Unit = { _, _ -> },
    onOpenClock: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onOpenMindfulPauseApps: () -> Unit = {},
    onSetShowHomeAppIcons: (Boolean) -> Unit = {},
    onTogglePinPackage: (String) -> Unit = {},
    onHidePackage: (String) -> Unit = {},
    onUnhidePackage: (String) -> Unit = {},
    onRenamePackage: (String, String) -> Unit = { _, _ -> },
    onToggleAllowedPackage: (String) -> Unit = {},
    onToggleMindfulPausePackage: (String) -> Unit = {},
    onOpenAppInfo: (String) -> Unit = {},
    onUninstallApp: (String) -> Unit = {},
    onSetDailyFocusGoalMinutes: (Int) -> Unit = {},
    onSetShowWeatherInClock: (Boolean) -> Unit = {},
    onSetShowScreenTimeInClock: (Boolean) -> Unit = {},
    onSetShowStepsInClock: (Boolean) -> Unit = {},
    onSetShowBatteryInClock: (Boolean) -> Unit = {},
    onSetUseFahrenheit: (Boolean) -> Unit = {},
    onRequestUsageAccess: () -> Unit = {},
    onRequestActivityRecognition: () -> Unit = {},
    onRequestCoarseLocation: () -> Unit = {},
    onRefreshWeather: () -> Unit = {},
    onUseCurrentLocationWeather: () -> Unit = {},
    onSearchCities: (String) -> Unit = {},
    onSelectWeatherCity: (CitySearchResult) -> Unit = {},
    onClearCitySearch: () -> Unit = {},
    onSetAppDailyLimitMinutes: (String, Int?) -> Unit = { _, _ -> },
    onToggleHardBlockOnLimit: (String) -> Unit = {},
    onDismissInlineNotifications: (String) -> Unit = {},
    onDismissDigestItem: (String) -> Unit = {},
    onClearAllDigest: () -> Unit = {},
    onTriggerNotificationIntent: (String) -> Boolean = { false },
    onRequestNotificationAccess: () -> Unit = {},
    onSetAutoDismissDigest: (Boolean) -> Unit = {},
    onLockScreen: () -> Unit = {},
    onExpandNotificationShade: () -> Unit = {},
    onSetStrictLockMode: (Boolean) -> Unit = {},
    onRefreshFeeds: () -> Unit = {},
    onToggleFeedSubscription: (String) -> Unit = {},
    onAddCustomFeed: (String, String) -> Unit = { _, _ -> },
    onRemoveCustomFeed: (String) -> Unit = {},
    onRequestCalendarPermission: () -> Unit = {},
    onRequestReadSmsPermission: () -> Unit = {},
    onToggleMediaPlayPause: () -> Unit = {},
    onSkipMediaNext: () -> Unit = {},
    onSkipMediaPrevious: () -> Unit = {},
    onAddTask: (String) -> Unit = {},
    onToggleTaskCompleted: (String) -> Unit = {},
    onDeleteTask: (String) -> Unit = {},
    onClearCompletedTasks: () -> Unit = {},
    onSetDailyIntention: (String) -> Unit = {},
    onSaveNote: (String?, String) -> Unit = { _, _ -> },
    onDeleteNote: (String) -> Unit = {},
    onUpdateScratchpad: (String) -> Unit = {},
    onAddHabit: (String) -> Unit = {},
    onToggleHabitToday: (String) -> Unit = {},
    onDeleteHabit: (String) -> Unit = {},
    onAddCountdown: (String, Long) -> Unit = { _, _ -> },
    onDeleteCountdown: (String) -> Unit = {},
    onSetScreenTimeGoalMinutes: (Int) -> Unit = {},
    onSetEndOfDayReflection: (Boolean) -> Unit = {},
    onToggleBedtimeMode: (Boolean) -> Unit = {},
    resolveAppLabel: (String) -> String = { pkg ->
        uiState.persisted.renamedApps[pkg]?.trim()?.takeIf { it.isNotEmpty() }
            ?: uiState.allLauncherApps.firstOrNull { it.packageName == pkg }?.label
            ?: pkg
    },
    homeResetSignal: Int = 0,
    initialPage: Int = 1,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(
        initialPage = initialPage.coerceIn(0, 2),
        pageCount = { 3 },
    )
    val coroutineScope = rememberCoroutineScope()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(homeResetSignal) {
        if (homeResetSignal > 0) {
            searchQuery = ""
            isSearchExpanded = false
            if (pagerState.currentPage != 1) {
                pagerState.animateScrollToPage(1)
            }
        }
    }

    val shouldInterceptBack = pagerState.currentPage != 1 ||
        isSearchExpanded ||
        searchQuery.isNotEmpty() ||
        uiState.permissions.isDefaultLauncher

    BackHandler(enabled = shouldInterceptBack) {
        when {
            pagerState.currentPage != 1 -> {
                coroutineScope.launch {
                    pagerState.animateScrollToPage(1)
                }
            }
            isSearchExpanded || searchQuery.isNotEmpty() -> {
                searchQuery = ""
                isSearchExpanded = false
            }
        }
    }

    HorizontalPager(
        state = pagerState,
        modifier = modifier.fillMaxSize(),
    ) { page ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                        .absoluteValue
                        .coerceIn(0f, 1f)
                    val scale = 1f - 0.04f * pageOffset
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - 0.25f * pageOffset
                },
        ) {
            when (page) {
                0 -> RssFeedPage(
                    uiState = uiState,
                    onRefreshFeeds = onRefreshFeeds,
                    onToggleFeedSubscription = onToggleFeedSubscription,
                    onAddCustomFeed = onAddCustomFeed,
                    onRemoveCustomFeed = onRemoveCustomFeed,
                )

                1 -> AppsHomePage(
                    uiState = uiState,
                    searchQuery = searchQuery,
                    isSearchExpanded = isSearchExpanded,
                    onSearchQueryChange = { searchQuery = it },
                    onSearchExpandedChange = { expanded ->
                        isSearchExpanded = expanded
                        if (!expanded) {
                            searchQuery = ""
                        }
                    },
                    loadAppIcon = loadAppIcon,
                    onLaunchApp = onLaunchApp,
                    onLaunchDialer = onLaunchDialer,
                    onOpenClock = onOpenClock,
                    onOpenCalendar = onOpenCalendar,
                    onOpenSettings = onOpenSettings,
                    onTogglePinPackage = onTogglePinPackage,
                    onHidePackage = onHidePackage,
                    onRenamePackage = onRenamePackage,
                    onToggleAllowedPackage = onToggleAllowedPackage,
                    onToggleMindfulPausePackage = onToggleMindfulPausePackage,
                    onOpenAppInfo = onOpenAppInfo,
                    onUninstallApp = onUninstallApp,
                    onRequestUsageAccess = onRequestUsageAccess,
                    onRequestActivityRecognition = onRequestActivityRecognition,
                    onRequestCoarseLocation = onRequestCoarseLocation,
                    onRefreshWeather = onRefreshWeather,
                    onUseCurrentLocationWeather = onUseCurrentLocationWeather,
                    onSearchCities = onSearchCities,
                    onSelectWeatherCity = onSelectWeatherCity,
                    onClearCitySearch = onClearCitySearch,
                    onSetUseFahrenheit = onSetUseFahrenheit,
                    onSetAppDailyLimitMinutes = onSetAppDailyLimitMinutes,
                    onToggleHardBlockOnLimit = onToggleHardBlockOnLimit,
                    onDismissInlineNotifications = onDismissInlineNotifications,
                    onDismissDigestItem = onDismissDigestItem,
                    onClearAllDigest = onClearAllDigest,
                    onTriggerNotificationIntent = onTriggerNotificationIntent,
                    onRequestNotificationAccess = onRequestNotificationAccess,
                    onSetAutoDismissDigest = onSetAutoDismissDigest,
                    onLockScreen = onLockScreen,
                    onExpandNotificationShade = onExpandNotificationShade,
                    onRequestCalendarPermission = onRequestCalendarPermission,
                    onRequestReadSmsPermission = onRequestReadSmsPermission,
                    onToggleMediaPlayPause = onToggleMediaPlayPause,
                    onSkipMediaNext = onSkipMediaNext,
                    onSkipMediaPrevious = onSkipMediaPrevious,
                    onAddTask = onAddTask,
                    onToggleTaskCompleted = onToggleTaskCompleted,
                    onDeleteTask = onDeleteTask,
                    onClearCompletedTasks = onClearCompletedTasks,
                    onSetDailyIntention = onSetDailyIntention,
                    onSaveNote = onSaveNote,
                    onDeleteNote = onDeleteNote,
                    onUpdateScratchpad = onUpdateScratchpad,
                    onAddHabit = onAddHabit,
                    onToggleHabitToday = onToggleHabitToday,
                    onDeleteHabit = onDeleteHabit,
                    onAddCountdown = onAddCountdown,
                    onDeleteCountdown = onDeleteCountdown,
                    homeResetSignal = homeResetSignal,
                )

                else -> FocusPage(
                    uiState = uiState,
                    onStartDurationSession = onStartDurationSession,
                    onStartUntilTimeSession = onStartUntilTimeSession,
                    onSetDailyFocusGoalMinutes = onSetDailyFocusGoalMinutes,
                    onOpenPermissions = onOpenPermissions,
                    resolveAppLabel = resolveAppLabel,
                    onSetStrictLockMode = onSetStrictLockMode,
                    onSetScreenTimeGoalMinutes = onSetScreenTimeGoalMinutes,
                    onSetEndOfDayReflection = onSetEndOfDayReflection,
                    onToggleBedtimeMode = onToggleBedtimeMode,
                )
            }
        }
    }
}
