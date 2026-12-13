package com.litephone.app.domain.model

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
    val strictLockModeDefault: Boolean = false,
    val dailyFocusGoalMinutes: Int = 60,
    val mindfulPausePackages: Set<String> = emptySet(),
    val mindfulPauseSeconds: Int = 5,
    val appDailyLimitsMinutes: Map<String, Int> = emptyMap(),
    val hardBlockOnLimitPackages: Set<String> = emptySet(),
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
    val usageStatsGranted: Boolean = false,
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
