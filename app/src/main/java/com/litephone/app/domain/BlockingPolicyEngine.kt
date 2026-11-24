package com.litephone.app.domain

import com.litephone.app.domain.model.BlockingDecision
import com.litephone.app.domain.model.FocusPersistedState
import com.litephone.app.domain.model.SystemEnvironmentPackages

/**
 * Pure domain evaluator deciding whether the foreground app/window should be allowed,
 * blocked, redirected to Lite Phone Focus Hub, or trigger session completion.
 */
object BlockingPolicyEngine {

    const val LITE_PHONE_PACKAGE = "com.litephone.app"

    val GUARDED_SETTINGS_PACKAGES: Set<String> = setOf(
        "com.android.settings",
        "com.samsung.android.settings",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.miui.securitycenter",
        "com.oplus.safecenter",
        "com.coloros.safecenter",
        "com.huawei.systemmanager",
    )

    private val ESSENTIAL_DIALER_PACKAGES: Set<String> = setOf(
        "com.android.server.telecom",
        "com.android.phone",
        "com.android.incallui",
        "com.samsung.android.incallui",
        "com.google.android.dialer",
        "com.android.dialer",
        "com.android.emergency",
    )

    val ESSENTIAL_BIOMETRIC_PACKAGES: Set<String> = setOf(
        // Samsung One UI
        "com.samsung.android.biometrics.app.setting",
        "com.samsung.android.authfw",
        "com.samsung.android.samsungpass",
        "com.samsung.android.samsungpassautofill",
        "com.samsung.faceservice",
        "com.samsung.android.smartface",
        "com.samsung.android.smartface.overlay",
        // AOSP / Android 14+
        "com.android.credentialmanager",
        "com.android.biometric",
        // Other OEMs
        "com.miui.face",
        "com.miui.biometrics",
        "com.xiaomi.biometric",
        "com.oplus.biometrics",
        "com.coloros.biometrics",
        "com.oneplus.biometrics",
        "com.vivo.fingerprintui",
        "com.vivo.faceui",
        "com.huawei.biometric",
        "com.hihonor.biometric",
    )

    private val CREDENTIAL_CONFIRM_CLASS_PATTERNS: List<String> = listOf(
        "confirmdevicecredential",
        "confirmlockpattern",
        "confirmlockpassword",
        "confirmlockpin",
        "biometricprompt",
        "authcredential",
    )

    private val ALARM_CLASS_PATTERNS: List<String> = listOf(
        "alarmalert",
        "alarmactivity",
        "alertactivity",
        "firealarm",
        "ringing",
        "alarmdismiss",
        "snooze",
    )

    /** Returns true if [packageName] is a guarded system settings or installer package. */
    fun isGuardedPackage(packageName: String): Boolean = packageName in GUARDED_SETTINGS_PACKAGES

    private fun isCredentialConfirmClass(className: String?): Boolean =
        className != null &&
            CREDENTIAL_CONFIRM_CLASS_PATTERNS.any { pattern ->
                className.contains(pattern, ignoreCase = true)
            }

    /** Evaluates the blocking decision for [packageName] and optional [className] at [nowEpochMs]. */
    fun evaluate(
        packageName: String,
        className: String?,
        state: FocusPersistedState,
        env: SystemEnvironmentPackages,
        nowEpochMs: Long,
    ): BlockingDecision {
        val activeSession = state.activeSession
        val inBedtime = state.bedtimeModeEnabled
        if (activeSession == null && !inBedtime) {
            return BlockingDecision.Allow
        }
        if (activeSession != null && nowEpochMs >= activeSession.endEpochMs) {
            return BlockingDecision.SessionExpired
        }
        if (
            packageName == LITE_PHONE_PACKAGE ||
            packageName == "com.android.systemui" ||
            packageName == "android" ||
            packageName in env.imePackages ||
            packageName in ESSENTIAL_BIOMETRIC_PACKAGES
        ) {
            return BlockingDecision.Allow
        }
        if (isGuardedPackage(packageName)) {
            return if (isCredentialConfirmClass(className)) {
                BlockingDecision.Allow
            } else {
                BlockingDecision.Block(packageName = packageName, isSettingsGuard = true)
            }
        }
        if (packageName in env.homeLauncherPackages) {
            return BlockingDecision.RedirectToFocusHub
        }
        if (packageName in env.dialerPackages || packageName in ESSENTIAL_DIALER_PACKAGES) {
            return BlockingDecision.Allow
        }
        if (inBedtime && activeSession == null) {
            // In Bedtime Mode, only the Alarm/Clock app (in addition to Dialer) stays accessible.
            return if (packageName in env.clockPackages) {
                BlockingDecision.Allow
            } else {
                BlockingDecision.Block(packageName = packageName, isSettingsGuard = false)
            }
        }
        if (
            packageName in env.clockPackages &&
            className != null &&
            ALARM_CLASS_PATTERNS.any { pattern -> className.contains(pattern, ignoreCase = true) }
        ) {
            return BlockingDecision.Allow
        }
        if (packageName in state.allowedPackages) {
            return BlockingDecision.Allow
        }
        return BlockingDecision.Block(packageName = packageName, isSettingsGuard = false)
    }

    /**
     * Evaluates whether opening [packageName] outside an active focus session should show
     * the calm Mindful Pause interstitial.
     */
    fun shouldTriggerMindfulPause(
        packageName: String,
        state: FocusPersistedState,
        env: SystemEnvironmentPackages,
        hasActiveGracePass: Boolean,
    ): Boolean {
        if (state.activeSession != null || hasActiveGracePass) {
            return false
        }
        if (
            packageName.isBlank() ||
            packageName == LITE_PHONE_PACKAGE ||
            packageName == "com.android.systemui" ||
            packageName == "android" ||
            packageName in env.imePackages ||
            packageName in env.homeLauncherPackages ||
            packageName in ESSENTIAL_BIOMETRIC_PACKAGES ||
            packageName in ESSENTIAL_DIALER_PACKAGES ||
            packageName in env.dialerPackages ||
            isGuardedPackage(packageName)
        ) {
            return false
        }
        return packageName in state.mindfulPausePackages
    }

    enum class DailyLimitAction {
        ALLOW,
        SOFT_FRICTION_PAUSE,
        HARD_BLOCK,
    }

    /**
     * Evaluates whether [packageName] has reached its configured daily time limit outside
     * an active focus session.
     */
    fun evaluateDailyLimit(
        packageName: String,
        todayUsageMinutes: Int,
        state: FocusPersistedState,
        env: SystemEnvironmentPackages,
        hasActiveGracePass: Boolean,
    ): DailyLimitAction {
        if (state.activeSession != null) return DailyLimitAction.ALLOW
        if (
            packageName.isBlank() ||
            packageName == LITE_PHONE_PACKAGE ||
            packageName == "com.android.systemui" ||
            packageName == "android" ||
            packageName in env.imePackages ||
            packageName in env.homeLauncherPackages ||
            packageName in ESSENTIAL_BIOMETRIC_PACKAGES ||
            packageName in ESSENTIAL_DIALER_PACKAGES ||
            packageName in env.dialerPackages ||
            isGuardedPackage(packageName)
        ) {
            return DailyLimitAction.ALLOW
        }
        val limitMinutes = state.appDailyLimitsMinutes[packageName] ?: return DailyLimitAction.ALLOW
        if (limitMinutes <= 0 || todayUsageMinutes < limitMinutes) {
            return DailyLimitAction.ALLOW
        }
        if (packageName in state.hardBlockOnLimitPackages) {
            return DailyLimitAction.HARD_BLOCK
        }
        return if (hasActiveGracePass) {
            DailyLimitAction.ALLOW
        } else {
            DailyLimitAction.SOFT_FRICTION_PAUSE
        }
    }
}
