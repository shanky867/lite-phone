package com.litephone.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import com.litephone.app.domain.BlockingPolicyEngine
import com.litephone.app.domain.model.ActiveSession
import com.litephone.app.domain.model.CountdownEvent
import com.litephone.app.domain.model.DailyAwarenessRecord
import com.litephone.app.domain.model.DailyStepsSnapshot
import com.litephone.app.domain.model.DndSnapshot
import com.litephone.app.domain.model.FocusPersistedState
import com.litephone.app.domain.model.HabitItem
import com.litephone.app.domain.model.HapticIntensity
import com.litephone.app.domain.model.HomeAlignment
import com.litephone.app.domain.model.HomeTaskItem
import com.litephone.app.domain.model.LauncherFontStyle
import com.litephone.app.domain.model.RssFeedSource
import com.litephone.app.domain.model.SessionOutcome
import com.litephone.app.domain.model.SessionRecord
import com.litephone.app.domain.model.ThemeMode
import com.litephone.app.domain.model.WeatherCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * Serializer for [FocusPersistedState] backed by kotlinx.serialization JSON.
 */
internal object FocusPersistedStateSerializer : Serializer<FocusPersistedState> {

    internal val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override val defaultValue: FocusPersistedState = FocusPersistedState()

    override suspend fun readFrom(input: InputStream): FocusPersistedState {
        val raw = input.readBytes().decodeToString()
        if (raw.isBlank()) {
            return defaultValue
        }
        return try {
            json.decodeFromString(FocusPersistedState.serializer(), raw)
        } catch (e: SerializationException) {
            throw CorruptionException("Failed to deserialize FocusPersistedState", e)
        }
    }

    override suspend fun writeTo(t: FocusPersistedState, output: OutputStream) {
        val encoded = json.encodeToString(FocusPersistedState.serializer(), t)
        output.write(encoded.encodeToByteArray())
        output.flush()
    }
}

/**
 * Single source of truth for persisted Lite Phone focus state, settings, session history,
 * and a synchronous cold-boot mirror of the active session.
 */
class FocusRepository private constructor(
    private val dataStore: DataStore<FocusPersistedState>,
    private val sharedPrefs: SharedPreferences?,
    private val onActiveSessionMirror: ((ActiveSession?) -> Unit)?,
) {

    constructor(context: Context) : this(
        dataStore = createDataStore(context.applicationContext),
        sharedPrefs = context.applicationContext.getSharedPreferences(
            SYNC_MIRROR_PREFS_NAME,
            Context.MODE_PRIVATE,
        ),
        onActiveSessionMirror = null,
    )

    internal constructor(
        dataStore: DataStore<FocusPersistedState>,
        onActiveSessionMirror: ((ActiveSession?) -> Unit)? = null,
    ) : this(
        dataStore = dataStore,
        sharedPrefs = null,
        onActiveSessionMirror = onActiveSessionMirror,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()
    private var hasLocalWrites = false

    private val _state = MutableStateFlow(FocusPersistedState())
    val state: StateFlow<FocusPersistedState> = _state.asStateFlow()

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    @Volatile
    private var mirroredSession: ActiveSession? = null

    init {
        scope.launch {
            dataStore.data
                .catch { error ->
                    if (error is IOException) {
                        emit(FocusPersistedState())
                    } else {
                        throw error
                    }
                }
                .collect { persisted ->
                    writeMutex.withLock {
                        if (!hasLocalWrites) {
                            persistSyncMirror(persisted.activeSession, commit = false)
                            _state.value = persisted
                            _isLoaded.value = true
                        }
                    }
                }
        }
    }

    /**
     * Reads the active session snapshot synchronously, suitable for cold-boot accessibility checks
     * before DataStore has emitted its initial state.
     */
    fun readActiveSessionSnapshotSync(): ActiveSession? {
        val prefs = sharedPrefs
        if (prefs != null) {
            val raw = prefs.getString(KEY_ACTIVE_SESSION, null) ?: return null
            return try {
                FocusPersistedStateSerializer.json.decodeFromString(ActiveSession.serializer(), raw)
            } catch (_: Exception) {
                null
            }
        }
        return mirroredSession
    }

    /**
     * Updates the synchronous mirror directly; primarily used for testing and mirror recovery.
     */
    fun setSyncMirror(session: ActiveSession?) {
        mirroredSession = session
        val prefs = sharedPrefs
        if (prefs != null) {
            val editor = prefs.edit()
            if (session == null) {
                editor.remove(KEY_ACTIVE_SESSION)
            } else {
                editor.putString(
                    KEY_ACTIVE_SESSION,
                    FocusPersistedStateSerializer.json.encodeToString(
                        ActiveSession.serializer(),
                        session,
                    ),
                )
            }
            editor.apply()
        }
        onActiveSessionMirror?.invoke(session)
    }

    /** Starts and persists a new [ActiveSession], returning the created session. */
    suspend fun startSession(
        id: String = UUID.randomUUID().toString(),
        startEpochMs: Long,
        endEpochMs: Long,
        plannedDurationMs: Long,
        dndSnapshot: DndSnapshot? = null,
        strictLockMode: Boolean = false,
    ): ActiveSession {
        val created = ActiveSession(
            id = id,
            startEpochMs = startEpochMs,
            endEpochMs = endEpochMs,
            plannedDurationMs = plannedDurationMs,
            blockedAttempts = 0,
            dndSnapshot = dndSnapshot,
            strictLockMode = strictLockMode,
        )
        updateAndSync { current ->
            current.copy(
                activeSession = created,
                pendingSummary = null,
            )
        }
        return created
    }

    /** Extends the currently active session by [additionalMs], or returns null if none is active. */
    suspend fun extendActiveSession(additionalMs: Long): ActiveSession? {
        val updated = updateAndSync { current ->
            val active = current.activeSession ?: return@updateAndSync current
            if (additionalMs <= 0L) {
                return@updateAndSync current
            }
            current.copy(
                activeSession = active.copy(
                    endEpochMs = active.endEpochMs + additionalMs,
                    plannedDurationMs = active.plannedDurationMs + additionalMs,
                ),
            )
        }
        return updated.activeSession
    }

    /** Increments blocked attempt counter for the active session, returning it or null if none. */
    suspend fun recordBlockedAttempt(packageName: String): ActiveSession? {
        if (packageName.isBlank()) {
            return _state.value.activeSession
        }
        val updated = updateAndSync { current ->
            val active = current.activeSession ?: return@updateAndSync current
            val updatedByPkg = active.blockedByPackage + (
                packageName to ((active.blockedByPackage[packageName] ?: 0) + 1)
                )
            current.copy(
                activeSession = active.copy(
                    blockedAttempts = active.blockedAttempts + 1,
                    blockedByPackage = updatedByPkg,
                ),
            )
        }
        return updated.activeSession
    }

    /**
     * Completes the active session with [outcome], clears `activeSession`, prepends the resulting
     * [SessionRecord] to `history`, and sets `pendingSummary`. Returns null if no session is active.
     */
    suspend fun completeActiveSession(
        outcome: SessionOutcome,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): SessionRecord? {
        var createdRecord: SessionRecord? = null
        updateAndSync { current ->
            val active = current.activeSession
            if (active == null) {
                createdRecord = null
                return@updateAndSync current
            }
            val safePlannedEnd = active.endEpochMs.coerceAtLeast(active.startEpochMs)
            val effectiveEndEpochMs = when (outcome) {
                SessionOutcome.COMPLETED -> safePlannedEnd
                SessionOutcome.ENDED_EARLY -> nowEpochMs.coerceIn(
                    minimumValue = active.startEpochMs,
                    maximumValue = safePlannedEnd,
                )
            }
            val actualDurationMs = (effectiveEndEpochMs - active.startEpochMs).coerceAtLeast(0L)
            val record = SessionRecord(
                id = active.id,
                startEpochMs = active.startEpochMs,
                endEpochMs = effectiveEndEpochMs,
                actualDurationMs = actualDurationMs,
                blockedAttempts = active.blockedAttempts,
                outcome = outcome,
                blockedByPackage = active.blockedByPackage,
            )
            createdRecord = record
            current.copy(
                activeSession = null,
                pendingSummary = record,
                history = listOf(record) + current.history,
            )
        }
        return createdRecord
    }

    /** Clears the pending session summary once acknowledged by the user. */
    suspend fun dismissPendingSummary() {
        updateAndSync { current ->
            if (current.pendingSummary == null) {
                current
            } else {
                current.copy(pendingSummary = null)
            }
        }
    }

    /**
     * Toggles [packageName] in `allowedPackages`, refusing guarded system/installer packages
     * and Lite Phone itself.
     */
    suspend fun toggleAllowedPackage(packageName: String) {
        if (
            packageName.isBlank() ||
            packageName == BlockingPolicyEngine.LITE_PHONE_PACKAGE ||
            BlockingPolicyEngine.isGuardedPackage(packageName)
        ) {
            return
        }
        updateAndSync { current ->
            val updatedAllowed = if (packageName in current.allowedPackages) {
                current.allowedPackages - packageName
            } else {
                current.allowedPackages + packageName
            }
            current.copy(allowedPackages = updatedAllowed)
        }
    }

    /** Replaces `allowedPackages` while filtering out Lite Phone and guarded system packages. */
    suspend fun setAllowedPackages(packages: Set<String>) {
        val sanitized = packages.filterNotTo(LinkedHashSet()) { pkg ->
            pkg.isBlank() ||
                pkg == BlockingPolicyEngine.LITE_PHONE_PACKAGE ||
                BlockingPolicyEngine.isGuardedPackage(pkg)
        }
        updateAndSync { current ->
            current.copy(allowedPackages = sanitized)
        }
    }

    /** Persists whether Automatic Do Not Disturb is enabled for future sessions. */
    suspend fun setAutoDndEnabled(enabled: Boolean) {
        updateAndSync { current ->
            current.copy(autoDndEnabled = enabled)
        }
    }

    /** Persists whether Material You dynamic colors should be used on Android 12+. */
    suspend fun setUseDynamicColor(enabled: Boolean) {
        updateAndSync { current ->
            current.copy(useDynamicColor = enabled)
        }
    }

    /** Persists the selected [ThemeMode]. */
    suspend fun setThemeMode(themeMode: ThemeMode) {
        updateAndSync { current ->
            current.copy(themeMode = themeMode)
        }
    }

    /** Persists whether app icons appear alongside labels on the home screen. */
    suspend fun setShowHomeAppIcons(enabled: Boolean) {
        updateAndSync { current ->
            current.copy(showHomeAppIcons = enabled)
        }
    }

    /** Pins or unpins [packageName] on the front home screen, unhiding it when pinned. */
    suspend fun togglePinnedPackage(packageName: String) {
        if (packageName.isBlank() || packageName == BlockingPolicyEngine.LITE_PHONE_PACKAGE) {
            return
        }
        updateAndSync { current ->
            val updatedPinned = if (packageName in current.pinnedPackages) {
                current.pinnedPackages.filterNot { it == packageName }
            } else {
                current.pinnedPackages + packageName
            }
            current.copy(
                pinnedPackages = updatedPinned,
                hiddenPackages = current.hiddenPackages - packageName,
            )
        }
    }

    /** Hides [packageName] from the front home screen and removes any pin for it. */
    suspend fun hidePackage(packageName: String) {
        if (packageName.isBlank() || packageName == BlockingPolicyEngine.LITE_PHONE_PACKAGE) {
            return
        }
        updateAndSync { current ->
            current.copy(
                hiddenPackages = current.hiddenPackages + packageName,
                pinnedPackages = current.pinnedPackages.filterNot { it == packageName },
            )
        }
    }

    /** Restores a previously hidden [packageName] back to the front home screen. */
    suspend fun unhidePackage(packageName: String) {
        if (packageName.isBlank()) return
        updateAndSync { current ->
            current.copy(hiddenPackages = current.hiddenPackages - packageName)
        }
    }

    /** Sets or clears a custom home display label for [packageName]. */
    suspend fun renamePackage(packageName: String, customLabel: String) {
        if (packageName.isBlank() || packageName == BlockingPolicyEngine.LITE_PHONE_PACKAGE) {
            return
        }
        val normalized = customLabel.trim().take(MAX_CUSTOM_LABEL_LENGTH)
        updateAndSync { current ->
            val updatedMap = if (normalized.isEmpty()) {
                current.renamedApps - packageName
            } else {
                current.renamedApps + (packageName to normalized)
            }
            current.copy(renamedApps = updatedMap)
        }
    }

    /** Toggles [packageName] in the Mindful Pause list, refusing guarded or self packages. */
    suspend fun toggleMindfulPausePackage(packageName: String) {
        if (
            packageName.isBlank() ||
            packageName == BlockingPolicyEngine.LITE_PHONE_PACKAGE ||
            BlockingPolicyEngine.isGuardedPackage(packageName)
        ) {
            return
        }
        updateAndSync { current ->
            val updated = if (packageName in current.mindfulPausePackages) {
                current.mindfulPausePackages - packageName
            } else {
                current.mindfulPausePackages + packageName
            }
            current.copy(mindfulPausePackages = updated)
        }
    }

    /** Persists the breathing countdown duration in seconds (`3..30`) for Mindful Pause. */
    suspend fun setMindfulPauseSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(MIN_PAUSE_SECONDS, MAX_PAUSE_SECONDS)
        updateAndSync { current ->
            current.copy(mindfulPauseSeconds = clamped)
        }
    }

    /** Persists the daily focus target in minutes (`15..720`). */
    suspend fun setDailyFocusGoalMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(MIN_GOAL_MINUTES, MAX_GOAL_MINUTES)
        updateAndSync { current ->
            current.copy(dailyFocusGoalMinutes = clamped)
        }
    }

    suspend fun setShowWeatherInClock(enabled: Boolean) {
        updateAndSync { current -> current.copy(showWeatherInClock = enabled) }
    }

    suspend fun setShowScreenTimeInClock(enabled: Boolean) {
        updateAndSync { current -> current.copy(showScreenTimeInClock = enabled) }
    }

    suspend fun setShowStepsInClock(enabled: Boolean) {
        updateAndSync { current -> current.copy(showStepsInClock = enabled) }
    }

    suspend fun setShowBatteryInClock(enabled: Boolean) {
        updateAndSync { current -> current.copy(showBatteryInClock = enabled) }
    }

    suspend fun setUseFahrenheit(enabled: Boolean) {
        updateAndSync { current -> current.copy(useFahrenheit = enabled) }
    }

    suspend fun updateWeatherCache(cache: WeatherCache?) {
        updateAndSync { current -> current.copy(weatherCache = cache) }
    }

    suspend fun updateDailySteps(snapshot: DailyStepsSnapshot) {
        updateAndSync { current -> current.copy(dailySteps = snapshot) }
    }

    /** Marks the guided onboarding setup flow as completed (or resets it). */
    suspend fun setSetupCompleted(completed: Boolean = true) {
        updateAndSync { current -> current.copy(hasCompletedSetup = completed) }
    }

    /** Persists whether the system wallpaper should automatically match the launcher theme. */
    suspend fun setAutoMatchWallpaper(enabled: Boolean) {
        updateAndSync { current -> current.copy(autoMatchWallpaper = enabled) }
    }

    /** Sets or clears a daily screen-time budget in minutes (`5..720`) for [packageName]. */
    suspend fun setAppDailyLimitMinutes(packageName: String, minutes: Int?) {
        if (
            packageName.isBlank() ||
            packageName == BlockingPolicyEngine.LITE_PHONE_PACKAGE ||
            BlockingPolicyEngine.isGuardedPackage(packageName)
        ) {
            return
        }
        updateAndSync { current ->
            if (minutes == null || minutes <= 0) {
                current.copy(
                    appDailyLimitsMinutes = current.appDailyLimitsMinutes - packageName,
                    hardBlockOnLimitPackages = current.hardBlockOnLimitPackages - packageName,
                )
            } else {
                val clamped = minutes.coerceIn(5, 720)
                current.copy(
                    appDailyLimitsMinutes = current.appDailyLimitsMinutes + (packageName to clamped),
                )
            }
        }
    }

    /** Toggles whether [packageName] hard-blocks until midnight once its daily time limit is reached. */
    suspend fun toggleHardBlockOnLimit(packageName: String) {
        if (
            packageName.isBlank() ||
            packageName == BlockingPolicyEngine.LITE_PHONE_PACKAGE ||
            BlockingPolicyEngine.isGuardedPackage(packageName)
        ) {
            return
        }
        updateAndSync { current ->
            val updated = if (packageName in current.hardBlockOnLimitPackages) {
                current.hardBlockOnLimitPackages - packageName
            } else {
                current.hardBlockOnLimitPackages + packageName
            }
            current.copy(hardBlockOnLimitPackages = updated)
        }
    }

    suspend fun setNotificationDigestEnabled(enabled: Boolean) {
        updateAndSync { current -> current.copy(notificationDigestEnabled = enabled) }
    }

    suspend fun setAutoDismissDigestNotifications(enabled: Boolean) {
        updateAndSync { current -> current.copy(autoDismissDigestNotifications = enabled) }
    }

    suspend fun setDoubleTapToLockEnabled(enabled: Boolean) {
        updateAndSync { current -> current.copy(doubleTapToLockEnabled = enabled) }
    }

    suspend fun setSwipeDownNotificationsEnabled(enabled: Boolean) {
        updateAndSync { current -> current.copy(swipeDownNotificationsEnabled = enabled) }
    }

    suspend fun setStrictLockModeDefault(enabled: Boolean) {
        updateAndSync { current -> current.copy(strictLockModeDefault = enabled) }
    }

    suspend fun setFontStyle(style: LauncherFontStyle) {
        updateAndSync { current -> current.copy(fontStyle = style) }
    }

    suspend fun setFontScale(scale: Float) {
        val clamped = scale.coerceIn(0.85f, 1.25f)
        updateAndSync { current -> current.copy(fontScale = clamped) }
    }

    suspend fun setFontWeightOffset(offset: Int) {
        val clamped = offset.coerceIn(-1, 1)
        updateAndSync { current -> current.copy(fontWeightOffset = clamped) }
    }

    suspend fun setHomeAlignment(alignment: HomeAlignment) {
        updateAndSync { current -> current.copy(homeAlignment = alignment) }
    }

    suspend fun setHapticIntensity(intensity: HapticIntensity) {
        updateAndSync { current -> current.copy(hapticIntensity = intensity) }
    }

    suspend fun setNightDimWallpaperEnabled(enabled: Boolean) {
        updateAndSync { current -> current.copy(nightDimWallpaperEnabled = enabled) }
    }

    suspend fun setBatterySaverMinimalThresholdPercent(percent: Int) {
        val clamped = percent.coerceIn(0, 50)
        updateAndSync { current -> current.copy(batterySaverMinimalThresholdPercent = clamped) }
    }

    suspend fun setLockScreenOverlayEnabled(enabled: Boolean) {
        updateAndSync { current -> current.copy(lockScreenOverlayEnabled = enabled) }
    }

    suspend fun setDailyIntentionEnabled(enabled: Boolean) {
        updateAndSync { current -> current.copy(dailyIntentionEnabled = enabled) }
    }

    suspend fun setBedtimeModeEnabled(enabled: Boolean) {
        updateAndSync { current -> current.copy(bedtimeModeEnabled = enabled) }
    }

    suspend fun setBedtimeSchedule(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
        updateAndSync { current ->
            current.copy(
                bedtimeStartHour = startHour.coerceIn(0, 23),
                bedtimeStartMinute = startMinute.coerceIn(0, 59),
                bedtimeEndHour = endHour.coerceIn(0, 23),
                bedtimeEndMinute = endMinute.coerceIn(0, 59),
            )
        }
    }

    suspend fun setScreenTimeGoalMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(30, 720)
        updateAndSync { current -> current.copy(screenTimeGoalMinutes = clamped) }
    }

    // --- Home To-Do Tasks ---
    suspend fun addTask(text: String, nowEpochMs: Long = System.currentTimeMillis()) {
        val cleaned = text.trim().take(160)
        if (cleaned.isEmpty()) return
        updateAndSync { current ->
            val created = HomeTaskItem(
                id = UUID.randomUUID().toString(),
                text = cleaned,
                completed = false,
                createdAtEpochMs = nowEpochMs,
            )
            current.copy(tasks = listOf(created) + current.tasks)
        }
    }

    suspend fun toggleTaskCompleted(taskId: String) {
        updateAndSync { current ->
            current.copy(
                tasks = current.tasks.map { task ->
                    if (task.id == taskId) task.copy(completed = !task.completed) else task
                },
            )
        }
    }

    suspend fun deleteTask(taskId: String) {
        updateAndSync { current ->
            current.copy(tasks = current.tasks.filterNot { it.id == taskId })
        }
    }

    suspend fun clearCompletedTasks() {
        updateAndSync { current ->
            current.copy(tasks = current.tasks.filterNot { it.completed })
        }
    }

    // --- Habits ---
    suspend fun addHabit(name: String) {
        val cleaned = name.trim().take(60)
        if (cleaned.isEmpty()) return
        updateAndSync { current ->
            val created = HabitItem(id = UUID.randomUUID().toString(), name = cleaned)
            current.copy(habits = current.habits + created)
        }
    }

    suspend fun toggleHabitForDate(habitId: String, dateIso: String) {
        if (dateIso.isBlank()) return
        updateAndSync { current ->
            current.copy(
                habits = current.habits.map { habit ->
                    if (habit.id != habitId) {
                        habit
                    } else {
                        val updatedDates = if (dateIso in habit.completedDatesIso) {
                            habit.completedDatesIso - dateIso
                        } else {
                            habit.completedDatesIso + dateIso
                        }
                        habit.copy(completedDatesIso = updatedDates)
                    }
                },
            )
        }
    }

    suspend fun deleteHabit(habitId: String) {
        updateAndSync { current ->
            current.copy(habits = current.habits.filterNot { it.id == habitId })
        }
    }

    // --- Countdowns ---
    suspend fun addCountdown(title: String, targetEpochMs: Long) {
        val cleaned = title.trim().take(60)
        if (cleaned.isEmpty()) return
        updateAndSync { current ->
            val created = CountdownEvent(
                id = UUID.randomUUID().toString(),
                title = cleaned,
                targetEpochMs = targetEpochMs,
            )
            current.copy(countdowns = (current.countdowns + created).sortedBy { it.targetEpochMs })
        }
    }

    suspend fun deleteCountdown(id: String) {
        updateAndSync { current ->
            current.copy(countdowns = current.countdowns.filterNot { it.id == id })
        }
    }

    // --- 24h Self-Clearing Scratchpad ---
    suspend fun updateScratchpad(text: String, nowEpochMs: Long = System.currentTimeMillis()) {
        updateAndSync { current ->
            current.copy(
                scratchpadText = text.take(8_000),
                scratchpadUpdatedAtEpochMs = if (text.isEmpty()) 0L else nowEpochMs,
            )
        }
    }

    suspend fun expireScratchpadIfNeeded(nowEpochMs: Long = System.currentTimeMillis()) {
        val snapshot = _state.value
        if (
            snapshot.scratchpadText.isNotEmpty() &&
            snapshot.scratchpadUpdatedAtEpochMs > 0L &&
            nowEpochMs - snapshot.scratchpadUpdatedAtEpochMs >= SCRATCHPAD_TTL_MS
        ) {
            updateAndSync { current ->
                if (
                    current.scratchpadText.isNotEmpty() &&
                    current.scratchpadUpdatedAtEpochMs > 0L &&
                    nowEpochMs - current.scratchpadUpdatedAtEpochMs >= SCRATCHPAD_TTL_MS
                ) {
                    current.copy(scratchpadText = "", scratchpadUpdatedAtEpochMs = 0L)
                } else {
                    current
                }
            }
        }
    }

    // --- RSS Subscriptions ---
    suspend fun toggleRssFeedSubscription(feedId: String) {
        if (feedId.isBlank()) return
        updateAndSync { current ->
            val updated = if (feedId in current.subscribedRssFeedIds) {
                current.subscribedRssFeedIds - feedId
            } else {
                current.subscribedRssFeedIds + feedId
            }
            current.copy(subscribedRssFeedIds = updated)
        }
    }

    suspend fun addCustomRssFeed(name: String, url: String, category: String = "Custom") {
        val cleanedUrl = url.trim()
        if (!cleanedUrl.startsWith("http://") && !cleanedUrl.startsWith("https://")) return
        val cleanedName = name.trim().ifEmpty { cleanedUrl.removePrefix("https://").removePrefix("http://").substringBefore('/') }
        val id = "custom_${cleanedUrl.hashCode().toUInt()}"
        updateAndSync { current ->
            val feed = RssFeedSource(
                id = id,
                name = cleanedName.take(40),
                category = category.trim().ifEmpty { "Custom" },
                url = cleanedUrl,
            )
            val deduped = current.customRssFeeds.filterNot { it.id == id || it.url.equals(cleanedUrl, ignoreCase = true) }
            current.copy(
                customRssFeeds = deduped + feed,
                subscribedRssFeedIds = current.subscribedRssFeedIds + id,
            )
        }
    }

    suspend fun removeCustomRssFeed(feedId: String) {
        updateAndSync { current ->
            current.copy(
                customRssFeeds = current.customRssFeeds.filterNot { it.id == feedId },
                subscribedRssFeedIds = current.subscribedRssFeedIds - feedId,
            )
        }
    }

    // --- Awareness & Accountability ---
    suspend fun recordPhoneUnlock(dateIso: String, nowEpochMs: Long) {
        if (dateIso.isBlank()) return
        updateAndSync { current ->
            val existing = current.awarenessHistory[dateIso] ?: DailyAwarenessRecord(dateIso = dateIso)
            val updatedRecord = existing.copy(
                pickups = existing.pickups + 1,
                firstUnlockEpochMs = existing.firstUnlockEpochMs ?: nowEpochMs,
            )
            current.copy(
                awarenessHistory = pruneOldAwareness(current.awarenessHistory + (dateIso to updatedRecord)),
            )
        }
    }

    suspend fun updateDailyAwarenessScreenTime(dateIso: String, minutes: Int) {
        if (dateIso.isBlank()) return
        val safeMinutes = minutes.coerceAtLeast(0)
        updateAndSync { current ->
            val existing = current.awarenessHistory[dateIso] ?: DailyAwarenessRecord(dateIso = dateIso)
            if (existing.screenTimeMinutes == safeMinutes) return@updateAndSync current
            val updated = existing.copy(screenTimeMinutes = safeMinutes)
            current.copy(
                awarenessHistory = pruneOldAwareness(current.awarenessHistory + (dateIso to updated)),
            )
        }
    }

    suspend fun setDailyIntention(dateIso: String, intentionText: String) {
        if (dateIso.isBlank()) return
        val cleaned = intentionText.trim().take(120)
        updateAndSync { current ->
            val existing = current.awarenessHistory[dateIso] ?: DailyAwarenessRecord(dateIso = dateIso)
            val updated = existing.copy(intentionText = cleaned)
            current.copy(awarenessHistory = current.awarenessHistory + (dateIso to updated))
        }
    }

    suspend fun setEndOfDayReflection(dateIso: String, worthIt: Boolean) {
        if (dateIso.isBlank()) return
        updateAndSync { current ->
            val existing = current.awarenessHistory[dateIso] ?: DailyAwarenessRecord(dateIso = dateIso)
            val updated = existing.copy(reflectionWorthIt = worthIt)
            current.copy(awarenessHistory = current.awarenessHistory + (dateIso to updated))
        }
    }

    // --- VIP Contacts ---
    suspend fun toggleVipContactNumber(rawNumber: String) {
        val normalized = normalizePhoneNumberKey(rawNumber)
        if (normalized.isEmpty()) return
        updateAndSync { current ->
            val updated = if (normalized in current.vipContactNumbers) {
                current.vipContactNumbers - normalized
            } else {
                current.vipContactNumbers + normalized
            }
            current.copy(vipContactNumbers = updated)
        }
    }

    fun isVipNumberSync(rawNumber: String): Boolean {
        val key = normalizePhoneNumberKey(rawNumber)
        if (key.isEmpty()) return false
        return _state.value.vipContactNumbers.any { vip ->
            vip == key || (vip.length >= 7 && key.length >= 7 && vip.takeLast(7) == key.takeLast(7))
        }
    }

    // --- JSON Backup Export / Import ---
    fun exportSettingsJson(): String {
        val exportable = _state.value.copy(
            activeSession = null,
            pendingSummary = null,
        )
        return FocusPersistedStateSerializer.json.encodeToString(
            FocusPersistedState.serializer(),
            exportable,
        )
    }

    suspend fun importSettingsJson(rawJson: String): Result<Unit> {
        val parsed = runCatching {
            FocusPersistedStateSerializer.json.decodeFromString(
                FocusPersistedState.serializer(),
                rawJson,
            )
        }
        val imported = parsed.getOrElse { return Result.failure(it) }
        updateAndSync { current ->
            imported.copy(
                activeSession = current.activeSession,
                pendingSummary = current.pendingSummary,
                hasCompletedSetup = true,
            )
        }
        return Result.success(Unit)
    }

    private fun pruneOldAwareness(
        history: Map<String, DailyAwarenessRecord>,
    ): Map<String, DailyAwarenessRecord> {
        if (history.size <= MAX_AWARENESS_DAYS) return history
        return history.entries
            .sortedByDescending { it.key }
            .take(MAX_AWARENESS_DAYS)
            .associate { it.key to it.value }
    }

    internal fun close() {
        scope.cancel()
    }

    private suspend fun updateAndSync(
        transform: (FocusPersistedState) -> FocusPersistedState,
    ): FocusPersistedState {
        return writeMutex.withLock {
            hasLocalWrites = true
            val updated = dataStore.updateData(transform)
            persistSyncMirror(updated.activeSession, commit = true)
            _state.value = updated
            _isLoaded.value = true
            updated
        }
    }

    private suspend fun persistSyncMirror(session: ActiveSession?, commit: Boolean) {
        mirroredSession = session
        val prefs = sharedPrefs
        if (prefs != null) {
            val encoded = session?.let {
                FocusPersistedStateSerializer.json.encodeToString(ActiveSession.serializer(), it)
            }
            if (commit) {
                withContext(Dispatchers.IO) {
                    val editor = prefs.edit()
                    if (encoded == null) {
                        editor.remove(KEY_ACTIVE_SESSION)
                    } else {
                        editor.putString(KEY_ACTIVE_SESSION, encoded)
                    }
                    editor.commit()
                }
            } else {
                val editor = prefs.edit()
                if (encoded == null) {
                    editor.remove(KEY_ACTIVE_SESSION)
                } else {
                    editor.putString(KEY_ACTIVE_SESSION, encoded)
                }
                editor.apply()
            }
        }
        onActiveSessionMirror?.invoke(session)
    }

    companion object {
        private const val DATASTORE_FILE_NAME = "lite_phone_state.json"
        private const val SYNC_MIRROR_PREFS_NAME = "lite_phone_sync_mirror"
        private const val KEY_ACTIVE_SESSION = "active_session_json"
        private const val MAX_CUSTOM_LABEL_LENGTH = 40
        private const val MIN_PAUSE_SECONDS = 3
        private const val MAX_PAUSE_SECONDS = 30
        private const val MIN_GOAL_MINUTES = 15
        private const val MAX_GOAL_MINUTES = 720
        private const val SCRATCHPAD_TTL_MS = 24 * 60 * 60_000L
        private const val MAX_AWARENESS_DAYS = 45

        fun normalizePhoneNumberKey(rawNumber: String): String =
            rawNumber.filter { it.isDigit() }

        private fun createDataStore(appContext: Context): DataStore<FocusPersistedState> {
            val targetFile = File(appContext.filesDir, "datastore/$DATASTORE_FILE_NAME").apply {
                parentFile?.mkdirs()
            }
            return DataStoreFactory.create(
                serializer = FocusPersistedStateSerializer,
                corruptionHandler = ReplaceFileCorruptionHandler { FocusPersistedState() },
                scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
                produceFile = { targetFile },
            )
        }
    }
}
