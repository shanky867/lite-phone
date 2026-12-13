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
import com.litephone.app.domain.model.DndSnapshot
import com.litephone.app.domain.model.FocusPersistedState
import com.litephone.app.domain.model.SessionOutcome
import com.litephone.app.domain.model.SessionRecord
import com.litephone.app.domain.model.ThemeMode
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

    @Volatile
    private var mirroredAllowedPackages: Set<String> = emptySet()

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
                            persistSyncMirror(
                                session = persisted.activeSession,
                                allowedPackages = persisted.allowedPackages,
                                commit = false,
                            )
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

    fun readAllowedPackagesSnapshotSync(): Set<String> {
        val prefs = sharedPrefs
        if (prefs != null) {
            return prefs.getStringSet(KEY_ALLOWED_PACKAGES, null)?.toSet() ?: mirroredAllowedPackages
        }
        return mirroredAllowedPackages
    }

    /**
     * Updates the synchronous mirror directly; primarily used for testing and mirror recovery.
     */
    fun setSyncMirror(session: ActiveSession?, allowedPackages: Set<String> = _state.value.allowedPackages) {
        mirroredSession = session
        mirroredAllowedPackages = allowedPackages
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
            editor.putStringSet(KEY_ALLOWED_PACKAGES, allowedPackages)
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
        if (packageName.isBlank() || _state.value.activeSession == null) {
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

    /** Persists whether Strict Lock Mode is enabled by default for future sessions. */
    suspend fun setStrictLockModeDefault(enabled: Boolean) {
        updateAndSync { current ->
            current.copy(strictLockModeDefault = enabled)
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

    /** Persists the daily focus target in minutes (`15..720`). */
    suspend fun setDailyFocusGoalMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(MIN_GOAL_MINUTES, MAX_GOAL_MINUTES)
        updateAndSync { current ->
            current.copy(dailyFocusGoalMinutes = clamped)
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

    internal fun close() {
        scope.cancel()
    }

    private suspend fun updateAndSync(
        transform: (FocusPersistedState) -> FocusPersistedState,
    ): FocusPersistedState {
        return writeMutex.withLock {
            hasLocalWrites = true
            val updated = dataStore.updateData(transform)
            persistSyncMirror(
                session = updated.activeSession,
                allowedPackages = updated.allowedPackages,
                commit = true,
            )
            _state.value = updated
            _isLoaded.value = true
            updated
        }
    }

    private suspend fun persistSyncMirror(
        session: ActiveSession?,
        allowedPackages: Set<String>,
        commit: Boolean,
    ) {
        mirroredSession = session
        mirroredAllowedPackages = allowedPackages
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
                    editor.putStringSet(KEY_ALLOWED_PACKAGES, allowedPackages)
                    editor.commit()
                }
            } else {
                val editor = prefs.edit()
                if (encoded == null) {
                    editor.remove(KEY_ACTIVE_SESSION)
                } else {
                    editor.putString(KEY_ACTIVE_SESSION, encoded)
                }
                editor.putStringSet(KEY_ALLOWED_PACKAGES, allowedPackages)
                editor.apply()
            }
        }
        onActiveSessionMirror?.invoke(session)
    }

    companion object {
        private const val DATASTORE_FILE_NAME = "lite_phone_state.json"
        private const val SYNC_MIRROR_PREFS_NAME = "lite_phone_sync_mirror"
        private const val KEY_ACTIVE_SESSION = "active_session_json"
        private const val KEY_ALLOWED_PACKAGES = "allowed_packages_set"
        private const val MIN_PAUSE_SECONDS = 3
        private const val MAX_PAUSE_SECONDS = 30
        private const val MIN_GOAL_MINUTES = 15
        private const val MAX_GOAL_MINUTES = 720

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
