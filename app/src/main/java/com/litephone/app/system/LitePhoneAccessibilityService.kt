package com.litephone.app.system

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import com.litephone.app.LitePhoneApplication
import com.litephone.app.domain.BlockingPolicyEngine
import com.litephone.app.domain.model.BlockingDecision
import com.litephone.app.domain.model.FocusPersistedState
import com.litephone.app.domain.model.SessionOutcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Monitors foreground window transitions during active focus sessions and for configured daily
 * limits / Mindful Pause, delegating policy decisions to [BlockingPolicyEngine].
 */
class LitePhoneAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lastClassByPackage = HashMap<String, String>()

    private var lastBlockedPackage: String? = null
    private var lastBlockedElapsedMs: Long = 0L
    private var lastRedirectElapsedMs: Long = 0L
    private var lastMindfulPausePackage: String? = null
    private var lastMindfulPauseElapsedMs: Long = 0L
    private var sessionExpireJob: Job? = null
    private val lastUsageRefreshByPackage = ConcurrentHashMap<String, Long>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        val app = applicationContext as? LitePhoneApplication ?: return
        serviceScope.launch {
            app.container.sessionController.reconcileSessionState()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return
        }

        val app = applicationContext as? LitePhoneApplication ?: return
        val repository = app.container.focusRepository
        val state = if (repository.isLoaded.value) {
            repository.state.value
        } else {
            val syncActive = repository.readActiveSessionSnapshotSync() ?: return
            FocusPersistedState(
                activeSession = syncActive,
                allowedPackages = repository.readAllowedPackagesSnapshotSync(),
            )
        }
        val env = app.container.systemPackageResolver.getEnvironmentPackages()
        val nowEpochMs = System.currentTimeMillis()
        val eventPkg = event.packageName?.toString()?.takeIf(String::isNotBlank) ?: return

        if (state.activeSession == null) {
            if (lastClassByPackage.isNotEmpty()) {
                lastClassByPackage.clear()
            }
            val hasGracePass = app.container.mindfulPauseController.hasActivePass(
                packageName = eventPkg,
                nowEpochMs = nowEpochMs,
            )
            val todayMinutes = app.container.screenTimeRepository.getCachedUsageMinutes(eventPkg)
            val action = BlockingPolicyEngine.evaluateDailyLimit(
                packageName = eventPkg,
                todayUsageMinutes = todayMinutes,
                state = state,
                env = env,
                hasActiveGracePass = hasGracePass,
            )
            when (action) {
                BlockingPolicyEngine.DailyLimitAction.HARD_BLOCK -> {
                    triggerBlock(app, eventPkg, isSettingsGuard = false)
                    return
                }
                BlockingPolicyEngine.DailyLimitAction.SOFT_FRICTION_PAUSE -> {
                    triggerMindfulPause(eventPkg, isDailyLimitReached = true)
                    return
                }
                BlockingPolicyEngine.DailyLimitAction.ALLOW -> Unit
            }
            // Refresh usage stats throttled per-package so mid-use daily limits fire without returning.
            if (eventPkg in state.appDailyLimitsMinutes && !hasGracePass) {
                val nowElapsed = SystemClock.elapsedRealtime()
                val lastRefresh = lastUsageRefreshByPackage[eventPkg] ?: 0L
                if (nowElapsed - lastRefresh >= USAGE_REFRESH_THROTTLE_MS) {
                    lastUsageRefreshByPackage[eventPkg] = nowElapsed
                    serviceScope.launch {
                        val snapshot = app.container.screenTimeRepository.queryTodayScreenTime(
                            nowEpochMs = System.currentTimeMillis(),
                            labelResolver = app.container.installedAppsRepository::getAppLabel,
                        )
                        val refreshedMinutes = snapshot.usageMinutesFor(eventPkg)
                        val latestState = repository.state.value
                        if (latestState.activeSession != null) {
                            return@launch
                        }
                        when (
                            BlockingPolicyEngine.evaluateDailyLimit(
                                packageName = eventPkg,
                                todayUsageMinutes = refreshedMinutes,
                                state = latestState,
                                env = env,
                                hasActiveGracePass = app.container.mindfulPauseController.hasActivePass(
                                    packageName = eventPkg,
                                    nowEpochMs = System.currentTimeMillis(),
                                ),
                            )
                        ) {
                            BlockingPolicyEngine.DailyLimitAction.HARD_BLOCK ->
                                triggerBlock(app, eventPkg, isSettingsGuard = false)
                            BlockingPolicyEngine.DailyLimitAction.SOFT_FRICTION_PAUSE ->
                                triggerMindfulPause(eventPkg, isDailyLimitReached = true)
                            BlockingPolicyEngine.DailyLimitAction.ALLOW -> Unit
                        }
                    }
                }
            }
            if (
                BlockingPolicyEngine.shouldTriggerMindfulPause(
                    packageName = eventPkg,
                    state = state,
                    env = env,
                    hasActiveGracePass = hasGracePass,
                )
            ) {
                triggerMindfulPause(eventPkg, isDailyLimitReached = false)
            }
            return
        }

        val eventCls = event.className?.toString()?.takeIf(String::isNotBlank)
        val effectiveCls = if (eventCls != null && !isGenericViewClass(eventCls)) {
            if (lastClassByPackage.size > 64) {
                lastClassByPackage.clear()
            }
            lastClassByPackage[eventPkg] = eventCls
            eventCls
        } else {
            lastClassByPackage[eventPkg] ?: eventCls
        }
        when (val decision = BlockingPolicyEngine.evaluate(eventPkg, effectiveCls, state, env, nowEpochMs)) {
            BlockingDecision.SessionExpired -> {
                triggerSessionExpired(app)
            }
            is BlockingDecision.Block -> {
                triggerBlock(app, decision.packageName, decision.isSettingsGuard)
            }
            BlockingDecision.RedirectToFocusHub -> {
                triggerRedirectToFocusHub()
            }
            BlockingDecision.Allow -> Unit
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun triggerBlock(
        app: LitePhoneApplication,
        packageName: String,
        isSettingsGuard: Boolean,
    ) {
        val nowElapsed = SystemClock.elapsedRealtime()
        if (packageName == lastBlockedPackage && nowElapsed - lastBlockedElapsedMs < BLOCK_DEBOUNCE_MS) {
            return
        }
        lastBlockedPackage = packageName
        lastBlockedElapsedMs = nowElapsed

        serviceScope.launch {
            app.container.focusRepository.recordBlockedAttempt(packageName)
        }

        val intent = Intent().apply {
            component = ComponentName(this@LitePhoneAccessibilityService, BLOCKED_ACTIVITY_CLASS)
            putExtra(EXTRA_BLOCKED_PACKAGE, packageName)
            putExtra(EXTRA_IS_SETTINGS_GUARD, isSettingsGuard)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        runCatching { startActivity(intent) }
    }

    private fun triggerRedirectToFocusHub() {
        val nowElapsed = SystemClock.elapsedRealtime()
        if (nowElapsed - lastRedirectElapsedMs < REDIRECT_DEBOUNCE_MS) {
            return
        }
        lastRedirectElapsedMs = nowElapsed

        val intent = Intent().apply {
            component = ComponentName(this@LitePhoneAccessibilityService, MAIN_ACTIVITY_CLASS)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        }
        runCatching { startActivity(intent) }
    }

    private fun triggerMindfulPause(
        packageName: String,
        isDailyLimitReached: Boolean,
    ) {
        val nowElapsed = SystemClock.elapsedRealtime()
        if (
            packageName == lastMindfulPausePackage &&
            nowElapsed - lastMindfulPauseElapsedMs < MINDFUL_PAUSE_DEBOUNCE_MS
        ) {
            return
        }
        lastMindfulPausePackage = packageName
        lastMindfulPauseElapsedMs = nowElapsed

        val intent = Intent().apply {
            component = ComponentName(this@LitePhoneAccessibilityService, MAIN_ACTIVITY_CLASS)
            putExtra(EXTRA_MINDFUL_PAUSE_PACKAGE, packageName)
            putExtra(EXTRA_IS_DAILY_LIMIT_REACHED, isDailyLimitReached)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        }
        runCatching { startActivity(intent) }
    }

    private fun isGenericViewClass(className: String): Boolean =
        className.startsWith("android.widget.") || className.startsWith("android.view.")

    private fun triggerSessionExpired(app: LitePhoneApplication) {
        if (sessionExpireJob?.isActive == true) {
            return
        }
        sessionExpireJob = serviceScope.launch {
            app.container.sessionController.finishSession(SessionOutcome.COMPLETED)
        }
    }

    companion object {
        private const val BLOCK_DEBOUNCE_MS = 550L
        private const val REDIRECT_DEBOUNCE_MS = 500L
        private const val MINDFUL_PAUSE_DEBOUNCE_MS = 1_500L
        private const val USAGE_REFRESH_THROTTLE_MS = 60_000L
        private const val MAIN_ACTIVITY_CLASS = "com.litephone.app.MainActivity"
        private const val BLOCKED_ACTIVITY_CLASS = "com.litephone.app.BlockedAppActivity"
        private const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
        private const val EXTRA_IS_SETTINGS_GUARD = "extra_is_settings_guard"
        private const val EXTRA_MINDFUL_PAUSE_PACKAGE = "extra_mindful_pause_package"
        const val EXTRA_IS_DAILY_LIMIT_REACHED = "extra_is_daily_limit_reached"
    }
}
