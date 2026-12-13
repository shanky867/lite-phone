package com.litephone.app.system

import android.content.Context
import com.litephone.app.data.FocusRepository
import com.litephone.app.domain.model.SessionOutcome
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Single serialized coordinator for focus session lifecycle transitions (start, extend, finish, reconcile),
 * ensuring DataStore state, DND snapshot, AlarmManager, and FocusSessionService stay consistent.
 */
class FocusSessionController(
    context: Context,
    private val focusRepository: FocusRepository,
    private val dndController: DndController,
    private val alarmScheduler: SessionAlarmScheduler,
) {

    private val appContext: Context = context.applicationContext
    private val mutex = Mutex()

    suspend fun startSession(durationMs: Long) {
        if (durationMs <= 0L) return
        val now = System.currentTimeMillis()
        startSessionInternal(startEpochMs = now, endEpochMs = now + durationMs)
    }

    suspend fun startSessionUntil(endEpochMs: Long, strictLockMode: Boolean? = null) {
        val now = System.currentTimeMillis()
        if (endEpochMs <= now) return
        startSessionInternal(startEpochMs = now, endEpochMs = endEpochMs, strictLockOverride = strictLockMode)
    }

    suspend fun extendSession(additionalMs: Long) {
        if (additionalMs <= 0L) return
        mutex.withLock {
            awaitRepositoryLoaded()
            val active = focusRepository.state.value.activeSession ?: return
            val now = System.currentTimeMillis()
            if (now >= active.endEpochMs) {
                finishSessionLocked(SessionOutcome.COMPLETED, now)
                return
            }
            val updated = focusRepository.extendActiveSession(additionalMs) ?: return
            alarmScheduler.scheduleSessionEnd(updated.endEpochMs)
            FocusSessionService.start(appContext)
        }
    }

    suspend fun finishSession(outcome: SessionOutcome) {
        mutex.withLock {
            awaitRepositoryLoaded()
            finishSessionLocked(outcome, System.currentTimeMillis())
        }
    }

    suspend fun reconcileSessionState() {
        mutex.withLock {
            awaitRepositoryLoaded()
            val active = focusRepository.state.value.activeSession
            if (active == null) {
                alarmScheduler.cancelSessionEnd()
                FocusSessionService.stop(appContext)
                return
            }
            val now = System.currentTimeMillis()
            if (now >= active.endEpochMs) {
                finishSessionLocked(SessionOutcome.COMPLETED, now)
            } else {
                alarmScheduler.scheduleSessionEnd(active.endEpochMs)
                FocusSessionService.start(appContext)
            }
        }
    }

    private suspend fun startSessionInternal(
        startEpochMs: Long,
        endEpochMs: Long,
        strictLockOverride: Boolean? = null,
    ) {
        mutex.withLock {
            awaitRepositoryLoaded()
            val existing = focusRepository.state.value.activeSession
            if (existing != null) {
                if (startEpochMs >= existing.endEpochMs) {
                    finishSessionLocked(SessionOutcome.COMPLETED, startEpochMs)
                } else {
                    alarmScheduler.scheduleSessionEnd(existing.endEpochMs)
                    FocusSessionService.start(appContext)
                    return
                }
            }

            val currentState = focusRepository.state.value
            val dndSnapshot = if (currentState.autoDndEnabled) {
                dndController.applyFocusDndIfAllowed()
            } else {
                null
            }
            val plannedDurationMs = (endEpochMs - startEpochMs).coerceAtLeast(1L)
            val created = focusRepository.startSession(
                startEpochMs = startEpochMs,
                endEpochMs = endEpochMs,
                plannedDurationMs = plannedDurationMs,
                dndSnapshot = dndSnapshot,
                strictLockMode = strictLockOverride ?: currentState.strictLockModeDefault,
            )
            alarmScheduler.scheduleSessionEnd(created.endEpochMs)
            FocusSessionService.start(appContext)
        }
    }

    private suspend fun finishSessionLocked(outcome: SessionOutcome, nowEpochMs: Long) {
        val active = focusRepository.state.value.activeSession
        if (active == null) {
            alarmScheduler.cancelSessionEnd()
            FocusSessionService.stop(appContext)
            return
        }
        alarmScheduler.cancelSessionEnd()
        val record = focusRepository.completeActiveSession(outcome, nowEpochMs)
        dndController.restoreDnd(active.dndSnapshot)
        FocusSessionService.stop(appContext)
        if (outcome == SessionOutcome.COMPLETED && record != null) {
            FocusSessionService.postCompletionNotification(appContext, record)
        }
    }

    private suspend fun awaitRepositoryLoaded() {
        if (!focusRepository.isLoaded.value) {
            withTimeoutOrNull(REPOSITORY_LOAD_TIMEOUT_MS) {
                focusRepository.isLoaded.first { it }
            }
        }
    }

    private companion object {
        const val REPOSITORY_LOAD_TIMEOUT_MS = 5_000L
    }
}
