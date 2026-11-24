package com.litephone.app.system

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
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

/**
 * Monitors foreground window transitions and visible application windows during active focus sessions,
 * delegating blocking/redirect/expiry policy to [BlockingPolicyEngine].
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

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = this
        val app = applicationContext as? LitePhoneApplication ?: return
        serviceScope.launch {
            app.container.sessionController.reconcileSessionState()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val eventType = event.eventType
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) {
            return
        }

        val app = applicationContext as? LitePhoneApplication ?: return
        val repository = app.container.focusRepository
        val state = if (repository.isLoaded.value) {
            repository.state.value
        } else {
            val syncActive = repository.readActiveSessionSnapshotSync() ?: return
            FocusPersistedState(activeSession = syncActive)
        }
        val env = app.container.systemPackageResolver.getEnvironmentPackages()
        val nowEpochMs = System.currentTimeMillis()
        if (state.activeSession == null && !state.bedtimeModeEnabled) {
            if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                val eventPkg = event.packageName?.toString()?.takeIf(String::isNotBlank) ?: return
                val hasGracePass = app.container.mindfulPauseController.hasActivePass(
                    packageName = eventPkg,
                    nowEpochMs = nowEpochMs,
                )
                val todayMinutes = app.container.screenTimeRepository.getCachedUsageMinutes(eventPkg)
                when (
                    BlockingPolicyEngine.evaluateDailyLimit(
                        packageName = eventPkg,
                        todayUsageMinutes = todayMinutes,
                        state = state,
                        env = env,
                        hasActiveGracePass = hasGracePass,
                    )
                ) {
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
            }
            return
        }

        var pendingRedirect = false

        if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val eventPkg = event.packageName?.toString()?.takeIf(String::isNotBlank)
            val eventCls = event.className?.toString()?.takeIf(String::isNotBlank)
            if (eventPkg != null) {
                val effectiveCls = if (eventCls != null && !isGenericViewClass(eventCls)) {
                    lastClassByPackage[eventPkg] = eventCls
                    eventCls
                } else {
                    lastClassByPackage[eventPkg] ?: eventCls
                }
                when (val decision = BlockingPolicyEngine.evaluate(eventPkg, effectiveCls, state, env, nowEpochMs)) {
                    BlockingDecision.SessionExpired -> {
                        triggerSessionExpired(app)
                        return
                    }
                    is BlockingDecision.Block -> {
                        triggerBlock(app, decision.packageName, decision.isSettingsGuard)
                        return
                    }
                    BlockingDecision.RedirectToFocusHub -> {
                        pendingRedirect = true
                    }
                    BlockingDecision.Allow -> Unit
                }
            }
        }

        val visibleAppPackages = collectVisibleApplicationPackages()
        if (eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED && visibleAppPackages.isNotEmpty()) {
            lastClassByPackage.keys.retainAll(visibleAppPackages)
        }

        for (pkg in visibleAppPackages) {
            val decision = BlockingPolicyEngine.evaluate(
                packageName = pkg,
                className = lastClassByPackage[pkg],
                state = state,
                env = env,
                nowEpochMs = nowEpochMs,
            )
            when (decision) {
                BlockingDecision.SessionExpired -> {
                    triggerSessionExpired(app)
                    return
                }
                is BlockingDecision.Block -> {
                    triggerBlock(app, decision.packageName, decision.isSettingsGuard)
                    return
                }
                BlockingDecision.RedirectToFocusHub -> {
                    pendingRedirect = true
                }
                BlockingDecision.Allow -> Unit
            }
        }

        if (pendingRedirect) {
            triggerRedirectToFocusHub()
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    fun lockScreen(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) }.getOrDefault(false)
        } else {
            false
        }
    }

    fun expandNotificationsShade(): Boolean =
        runCatching { performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) }.getOrDefault(false)

    private fun collectVisibleApplicationPackages(): Set<String> {
        val currentWindows = runCatching { windows }.getOrNull() ?: return emptySet()
        if (currentWindows.isEmpty()) return emptySet()
        val packages = LinkedHashSet<String>(currentWindows.size)
        for (window in currentWindows) {
            if (window.type == AccessibilityWindowInfo.TYPE_APPLICATION) {
                extractWindowPackage(window)?.let { packages.add(it) }
            }
        }
        return packages
    }

    private fun extractWindowPackage(window: AccessibilityWindowInfo): String? {
        val root = runCatching { window.root }.getOrNull() ?: return null
        return try {
            root.packageName?.toString()?.takeIf(String::isNotBlank)
        } finally {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                @Suppress("DEPRECATION")
                runCatching { root.recycle() }
            }
        }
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
        @Volatile
        var activeInstance: LitePhoneAccessibilityService? = null
            private set

        private const val BLOCK_DEBOUNCE_MS = 550L
        private const val REDIRECT_DEBOUNCE_MS = 500L
        private const val MINDFUL_PAUSE_DEBOUNCE_MS = 1_500L
        private const val MAIN_ACTIVITY_CLASS = "com.litephone.app.MainActivity"
        private const val BLOCKED_ACTIVITY_CLASS = "com.litephone.app.BlockedAppActivity"
        private const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
        private const val EXTRA_IS_SETTINGS_GUARD = "extra_is_settings_guard"
        private const val EXTRA_MINDFUL_PAUSE_PACKAGE = "extra_mindful_pause_package"
        const val EXTRA_IS_DAILY_LIMIT_REACHED = "extra_is_daily_limit_reached"
    }
}
