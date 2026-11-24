package com.litephone.app.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED,
    E_INK,
}

@Serializable
enum class LauncherFontStyle {
    SANS,
    SERIF,
    MONO,
}

@Serializable
enum class HomeAlignment {
    LEFT,
    CENTER,
    RIGHT,
}

@Serializable
enum class HapticIntensity {
    OFF,
    LIGHT,
    STRONG,
}

@Serializable
data class HomeTaskItem(
    val id: String,
    val text: String,
    val completed: Boolean = false,
    val createdAtEpochMs: Long = 0L,
)

@Serializable
data class HabitItem(
    val id: String,
    val name: String,
    val completedDatesIso: Set<String> = emptySet(),
)

@Serializable
data class CountdownEvent(
    val id: String,
    val title: String,
    val targetEpochMs: Long,
)

@Serializable
data class DailyAwarenessRecord(
    val dateIso: String,
    val pickups: Int = 0,
    val firstUnlockEpochMs: Long? = null,
    val screenTimeMinutes: Int = 0,
    val reflectionWorthIt: Boolean? = null,
    val intentionText: String = "",
)

@Serializable
data class RssFeedSource(
    val id: String,
    val name: String,
    val category: String,
    val url: String,
)

@Serializable
data class RssArticle(
    val id: String,
    val title: String,
    val link: String,
    val sourceName: String,
    val category: String,
    val summary: String,
    val pubDateText: String,
    val fetchedAtEpochMs: Long = 0L,
)

data class CalendarEventItem(
    val id: Long,
    val title: String,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val allDay: Boolean,
)

data class MediaPlaybackState(
    val title: String,
    val artist: String,
    val packageName: String,
    val isPlaying: Boolean,
)

data class SmsMessageItem(
    val id: Long,
    val address: String,
    val contactName: String?,
    val body: String,
    val timestampEpochMs: Long,
    val isIncoming: Boolean,
)

data class OtpEntry(
    val code: String,
    val sender: String,
    val body: String,
    val timestampEpochMs: Long,
)

@Serializable
enum class SessionOutcome {
    COMPLETED,
    ENDED_EARLY,
}

@Serializable
data class DndSnapshot(
    val previousFilter: Int,
    val appliedByLitePhone: Boolean,
)

@Serializable
data class WeatherCache(
    val locationName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val temperatureCelsius: Double = 0.0,
    val weatherCode: Int = 0,
    val updatedAtEpochMs: Long = 0L,
    val isManualLocation: Boolean = false,
)

@Serializable
data class DailyStepsSnapshot(
    val dateIso: String = "",
    val baselineSensorSteps: Long = -1L,
    val lastSensorSteps: Long = -1L,
    val todaySteps: Int = 0,
)

@Serializable
data class ActiveSession(
    val id: String,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val plannedDurationMs: Long,
    val blockedAttempts: Int = 0,
    val dndSnapshot: DndSnapshot? = null,
    val blockedByPackage: Map<String, Int> = emptyMap(),
    val strictLockMode: Boolean = false,
)

@Serializable
data class SessionRecord(
    val id: String,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val actualDurationMs: Long,
    val blockedAttempts: Int,
    val outcome: SessionOutcome,
    val blockedByPackage: Map<String, Int> = emptyMap(),
)

@Serializable
data class FocusPersistedState(
    val allowedPackages: Set<String> = emptySet(),
    val activeSession: ActiveSession? = null,
    val pendingSummary: SessionRecord? = null,
    val history: List<SessionRecord> = emptyList(),
    val autoDndEnabled: Boolean = true,
    val useDynamicColor: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    @SerialName("showMonochromeHomeIcons")
    val showHomeAppIcons: Boolean = true,
    val pinnedPackages: List<String> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val renamedApps: Map<String, String> = emptyMap(),
    val mindfulPausePackages: Set<String> = emptySet(),
    val mindfulPauseSeconds: Int = 5,
    val dailyFocusGoalMinutes: Int = 60,
    val showWeatherInClock: Boolean = true,
    val showScreenTimeInClock: Boolean = true,
    val showStepsInClock: Boolean = true,
    val showBatteryInClock: Boolean = true,
    val useFahrenheit: Boolean = false,
    val weatherCache: WeatherCache? = null,
    val dailySteps: DailyStepsSnapshot = DailyStepsSnapshot(),
    val hasCompletedSetup: Boolean = false,
    val autoMatchWallpaper: Boolean = true,
    val appDailyLimitsMinutes: Map<String, Int> = emptyMap(),
    val hardBlockOnLimitPackages: Set<String> = emptySet(),
    val notificationDigestEnabled: Boolean = true,
    val autoDismissDigestNotifications: Boolean = false,
    val doubleTapToLockEnabled: Boolean = true,
    val swipeDownNotificationsEnabled: Boolean = true,
    val strictLockModeDefault: Boolean = false,
    val fontStyle: LauncherFontStyle = LauncherFontStyle.SANS,
    val fontScale: Float = 1.0f,
    val fontWeightOffset: Int = 0,
    val homeAlignment: HomeAlignment = HomeAlignment.LEFT,
    val hapticIntensity: HapticIntensity = HapticIntensity.LIGHT,
    val nightDimWallpaperEnabled: Boolean = false,
    val batterySaverMinimalThresholdPercent: Int = 15,
    val lockScreenOverlayEnabled: Boolean = false,
    val dailyIntentionEnabled: Boolean = true,
    val bedtimeModeEnabled: Boolean = false,
    val bedtimeStartHour: Int = 22,
    val bedtimeStartMinute: Int = 0,
    val bedtimeEndHour: Int = 7,
    val bedtimeEndMinute: Int = 0,
    val screenTimeGoalMinutes: Int = 180,
    val tasks: List<HomeTaskItem> = emptyList(),
    val habits: List<HabitItem> = emptyList(),
    val countdowns: List<CountdownEvent> = emptyList(),
    val scratchpadText: String = "",
    val scratchpadUpdatedAtEpochMs: Long = 0L,
    val subscribedRssFeedIds: Set<String> = setOf("hn", "verge", "bbc_world", "nature"),
    val customRssFeeds: List<RssFeedSource> = emptyList(),
    val awarenessHistory: Map<String, DailyAwarenessRecord> = emptyMap(),
    val vipContactNumbers: Set<String> = emptySet(),
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isSystemApp: Boolean = false,
    val activityName: String? = null,
)

data class DailyFocusPoint(
    val dateIso: String,
    val dayLabel: String,
    val focusedMinutes: Int,
    val isToday: Boolean,
)

data class BlockedAppStat(
    val packageName: String,
    val count: Int,
)

data class TimeOfDayFocusBucket(
    val label: String,
    val focusedMinutes: Int,
)

data class FocusInsights(
    val todayFocusedMinutes: Int = 0,
    val todayBlockedAttempts: Int = 0,
    val currentStreakDays: Int = 0,
    val recentSessions: List<SessionRecord> = emptyList(),
    val weeklyDays: List<DailyFocusPoint> = emptyList(),
    val weekTotalFocusedMinutes: Int = 0,
    val topBlockedApps: List<BlockedAppStat> = emptyList(),
    val timeOfDayBuckets: List<TimeOfDayFocusBucket> = emptyList(),
    val completedSessionsCount: Int = 0,
    val endedEarlySessionsCount: Int = 0,
)

data class PermissionState(
    val accessibilityEnabled: Boolean = false,
    val dndAccessGranted: Boolean = false,
    val notificationsGranted: Boolean = true,
    val exactAlarmsGranted: Boolean = true,
    val isDefaultLauncher: Boolean = false,
    val isDefaultDialer: Boolean = false,
    val phonePermissionsGranted: Boolean = false,
    val usageStatsGranted: Boolean = false,
    val activityRecognitionGranted: Boolean = false,
    val coarseLocationGranted: Boolean = false,
    val notificationListenerGranted: Boolean = false,
    val readCalendarGranted: Boolean = false,
    val readSmsGranted: Boolean = false,
)

@Serializable
data class DigestNotificationItem(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val timestampEpochMs: Long,
    val isOngoing: Boolean = false,
)

data class BatteryStatus(
    val percent: Int = -1,
    val isCharging: Boolean = false,
)

data class AppScreenTimeEntry(
    val packageName: String,
    val label: String,
    val durationMs: Long,
) {
    val minutes: Int
        get() = (durationMs / 60_000L).toInt()
}

data class ScreenTimeSnapshot(
    val totalDurationMs: Long = 0L,
    val topApps: List<AppScreenTimeEntry> = emptyList(),
    val perPackageDurationMs: Map<String, Long> = emptyMap(),
    val updatedAtEpochMs: Long = 0L,
) {
    fun usageMinutesFor(packageName: String): Int =
        ((perPackageDurationMs[packageName] ?: 0L) / 60_000L).toInt()
}

enum class WeatherConditionType {
    CLEAR,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    RAIN,
    SNOW,
    STORM,
}

data class CitySearchResult(
    val name: String,
    val admin1: String?,
    val country: String?,
    val latitude: Double,
    val longitude: Double,
) {
    val displayName: String
        get() = listOfNotNull(
            name.takeIf { it.isNotBlank() },
            admin1?.takeIf { it.isNotBlank() },
            country?.takeIf { it.isNotBlank() },
        ).joinToString(", ")
}

data class DisplayAppInfo(
    val packageName: String,
    val displayLabel: String,
    val originalLabel: String,
    val isSystemApp: Boolean,
    val isPinned: Boolean,
    val isHidden: Boolean,
    val isFocusAllowed: Boolean,
    val isMindfulPaused: Boolean,
    val isGuarded: Boolean,
    val dailyLimitMinutes: Int? = null,
    val isHardBlockedOnLimit: Boolean = false,
    val activityName: String? = null,
)

data class SystemEnvironmentPackages(
    val homeLauncherPackages: Set<String> = emptySet(),
    val dialerPackages: Set<String> = emptySet(),
    val imePackages: Set<String> = emptySet(),
    val clockPackages: Set<String> = emptySet(),
)

sealed interface BlockingDecision {
    data object Allow : BlockingDecision
    data object RedirectToFocusHub : BlockingDecision
    data class Block(val packageName: String, val isSettingsGuard: Boolean) : BlockingDecision
    data object SessionExpired : BlockingDecision
}
