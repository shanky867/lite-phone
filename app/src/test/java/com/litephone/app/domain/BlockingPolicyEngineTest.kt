package com.litephone.app.domain

import com.litephone.app.domain.model.ActiveSession
import com.litephone.app.domain.model.BlockingDecision
import com.litephone.app.domain.model.FocusPersistedState
import com.litephone.app.domain.model.SystemEnvironmentPackages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockingPolicyEngineTest {

    private val defaultSession = ActiveSession(
        id = "session-1",
        startEpochMs = 1_000L,
        endEpochMs = 10_000L,
        plannedDurationMs = 9_000L,
    )

    private val defaultEnv = SystemEnvironmentPackages(
        homeLauncherPackages = setOf("com.google.android.apps.nexuslauncher"),
        dialerPackages = setOf("com.custom.dialer"),
        imePackages = setOf("com.google.android.inputmethod.latin"),
        clockPackages = setOf("com.google.android.deskclock"),
    )

    @Test
    fun `when no active session everything is allowed`() {
        val state = FocusPersistedState(activeSession = null)

        assertEquals(
            BlockingDecision.Allow,
            BlockingPolicyEngine.evaluate("com.instagram.android", null, state, defaultEnv, 5_000L),
        )
        assertEquals(
            BlockingDecision.Allow,
            BlockingPolicyEngine.evaluate("com.android.settings", null, state, defaultEnv, 5_000L),
        )
        assertEquals(
            BlockingDecision.Allow,
            BlockingPolicyEngine.evaluate(
                "com.google.android.apps.nexuslauncher",
                null,
                state,
                defaultEnv,
                5_000L,
            ),
        )
    }

    @Test
    fun `cold boot snapshot preserves allowedPackages during active focus session`() {
        val state = FocusPersistedState(
            activeSession = defaultSession,
            allowedPackages = setOf("com.example.allowed"),
        )
        assertEquals(
            BlockingDecision.Allow,
            BlockingPolicyEngine.evaluate("com.example.allowed", null, state, defaultEnv, 5_000L),
        )
        assertEquals(
            BlockingDecision.Block("com.example.blocked", isSettingsGuard = false),
            BlockingPolicyEngine.evaluate("com.example.blocked", null, state, defaultEnv, 5_000L),
        )
    }

    @Test
    fun `when current time reaches or passes endEpochMs returns SessionExpired`() {
        val state = FocusPersistedState(
            allowedPackages = setOf("com.whatsapp"),
            activeSession = defaultSession,
        )

        assertEquals(
            BlockingDecision.SessionExpired,
            BlockingPolicyEngine.evaluate("com.whatsapp", null, state, defaultEnv, 10_000L),
        )
        assertEquals(
            BlockingDecision.SessionExpired,
            BlockingPolicyEngine.evaluate("com.android.settings", null, state, defaultEnv, 15_000L),
        )
        assertEquals(
            BlockingDecision.SessionExpired,
            BlockingPolicyEngine.evaluate(
                BlockingPolicyEngine.LITE_PHONE_PACKAGE,
                null,
                state,
                defaultEnv,
                10_000L,
            ),
        )
    }

    @Test
    fun `core system packages and active IMEs are always allowed during session`() {
        val state = FocusPersistedState(activeSession = defaultSession)

        val alwaysAllowed = listOf(
            BlockingPolicyEngine.LITE_PHONE_PACKAGE,
            "com.android.systemui",
            "android",
            "com.google.android.inputmethod.latin",
        )

        for (pkg in alwaysAllowed) {
            assertEquals(
                "Expected Allow for $pkg",
                BlockingDecision.Allow,
                BlockingPolicyEngine.evaluate(pkg, null, state, defaultEnv, 9_999L),
            )
        }
    }

    @Test
    fun `guarded settings and installer packages are blocked with isSettingsGuard even if in allowedPackages`() {
        for (guardedPkg in BlockingPolicyEngine.GUARDED_SETTINGS_PACKAGES) {
            assertTrue(BlockingPolicyEngine.isGuardedPackage(guardedPkg))

            val state = FocusPersistedState(
                allowedPackages = setOf(guardedPkg),
                activeSession = defaultSession,
            )
            assertEquals(
                BlockingDecision.Block(packageName = guardedPkg, isSettingsGuard = true),
                BlockingPolicyEngine.evaluate(guardedPkg, null, state, defaultEnv, 5_000L),
            )
        }

        assertFalse(BlockingPolicyEngine.isGuardedPackage("com.whatsapp"))
    }

    @Test
    fun `home launcher redirects to focus hub even if present in allowedPackages`() {
        val state = FocusPersistedState(
            allowedPackages = setOf("com.google.android.apps.nexuslauncher"),
            activeSession = defaultSession,
        )

        assertEquals(
            BlockingDecision.RedirectToFocusHub,
            BlockingPolicyEngine.evaluate(
                "com.google.android.apps.nexuslauncher",
                "com.android.launcher3.Launcher",
                state,
                defaultEnv,
                5_000L,
            ),
        )
    }

    @Test
    fun `essential dialer and emergency packages are allowed`() {
        val state = FocusPersistedState(activeSession = defaultSession)
        val expectedAllowed = listOf(
            "com.custom.dialer",
            "com.android.server.telecom",
            "com.android.phone",
            "com.android.incallui",
            "com.samsung.android.incallui",
            "com.google.android.dialer",
            "com.android.dialer",
            "com.android.emergency",
        )

        for (pkg in expectedAllowed) {
            assertEquals(
                "Expected Allow for dialer/emergency $pkg",
                BlockingDecision.Allow,
                BlockingPolicyEngine.evaluate(pkg, null, state, defaultEnv, 5_000L),
            )
        }
    }

    @Test
    fun `clock package allows ringing alarm dismissal classes but blocks normal clock screens`() {
        val state = FocusPersistedState(activeSession = defaultSession)
        val clockPkg = "com.google.android.deskclock"

        val alarmClasses = listOf(
            "com.google.android.deskclock.alarms.AlarmActivity",
            "com.sec.android.app.clockpackage.alarm.activity.AlarmAlertActivity",
            "com.vendor.clock.AlertActivity",
            "com.vendor.clock.FireAlarmScreen",
            "com.vendor.clock.RingingActivity",
            "com.vendor.clock.AlarmDismissActivity",
            "com.vendor.clock.SNOOZE_CONFIRM",
        )
        for (alarmClass in alarmClasses) {
            assertEquals(
                "Expected Allow for alarm class $alarmClass",
                BlockingDecision.Allow,
                BlockingPolicyEngine.evaluate(clockPkg, alarmClass, state, defaultEnv, 5_000L),
            )
        }

        assertEquals(
            BlockingDecision.Block(packageName = clockPkg, isSettingsGuard = false),
            BlockingPolicyEngine.evaluate(
                clockPkg,
                "com.google.android.deskclock.DeskClock",
                state,
                defaultEnv,
                5_000L,
            ),
        )
        assertEquals(
            BlockingDecision.Block(packageName = clockPkg, isSettingsGuard = false),
            BlockingPolicyEngine.evaluate(clockPkg, null, state, defaultEnv, 5_000L),
        )

        // Normal clock is allowed when user explicitly allowlisted the clock package.
        val allowlistedClockState = state.copy(allowedPackages = setOf(clockPkg))
        assertEquals(
            BlockingDecision.Allow,
            BlockingPolicyEngine.evaluate(
                clockPkg,
                "com.google.android.deskclock.DeskClock",
                allowlistedClockState,
                defaultEnv,
                5_000L,
            ),
        )

        // Non-clock app cannot bypass blocking via an alarm-like class name.
        assertEquals(
            BlockingDecision.Block(packageName = "com.evil.app", isSettingsGuard = false),
            BlockingPolicyEngine.evaluate(
                "com.evil.app",
                "com.evil.app.AlarmActivity",
                state,
                defaultEnv,
                5_000L,
            ),
        )
    }

    @Test
    fun `allowlisted apps are allowed and non-allowlisted apps are blocked`() {
        val state = FocusPersistedState(
            allowedPackages = setOf("com.spotify.music", "com.slack"),
            activeSession = defaultSession,
        )

        assertEquals(
            BlockingDecision.Allow,
            BlockingPolicyEngine.evaluate("com.spotify.music", null, state, defaultEnv, 5_000L),
        )
        assertEquals(
            BlockingDecision.Block(packageName = "com.reddit.frontpage", isSettingsGuard = false),
            BlockingPolicyEngine.evaluate("com.reddit.frontpage", null, state, defaultEnv, 5_000L),
        )
    }

    @Test
    fun `shouldTriggerMindfulPause applies only outside focus session for configured non-system apps without grace pass`() {
        val pausedPackage = "com.instagram.android"
        val idleState = FocusPersistedState(
            activeSession = null,
            mindfulPausePackages = setOf(
                pausedPackage,
                "com.android.settings",
                "com.google.android.apps.nexuslauncher",
            ),
        )

        assertTrue(
            BlockingPolicyEngine.shouldTriggerMindfulPause(
                packageName = pausedPackage,
                state = idleState,
                env = defaultEnv,
                hasActiveGracePass = false,
            ),
        )
        assertFalse(
            BlockingPolicyEngine.shouldTriggerMindfulPause(
                packageName = pausedPackage,
                state = idleState,
                env = defaultEnv,
                hasActiveGracePass = true,
            ),
        )
        assertFalse(
            BlockingPolicyEngine.shouldTriggerMindfulPause(
                packageName = pausedPackage,
                state = idleState.copy(activeSession = defaultSession),
                env = defaultEnv,
                hasActiveGracePass = false,
            ),
        )
        assertFalse(
            BlockingPolicyEngine.shouldTriggerMindfulPause(
                packageName = "com.android.settings",
                state = idleState,
                env = defaultEnv,
                hasActiveGracePass = false,
            ),
        )
        assertFalse(
            BlockingPolicyEngine.shouldTriggerMindfulPause(
                packageName = "com.google.android.apps.nexuslauncher",
                state = idleState,
                env = defaultEnv,
                hasActiveGracePass = false,
            ),
        )
        assertFalse(
            BlockingPolicyEngine.shouldTriggerMindfulPause(
                packageName = BlockingPolicyEngine.LITE_PHONE_PACKAGE,
                state = idleState,
                env = defaultEnv,
                hasActiveGracePass = false,
            ),
        )
    }

    @Test
    fun `essential biometric and credential packages are allowed during focus and exempt from mindful pause`() {
        val activeState = FocusPersistedState(activeSession = defaultSession)
        val idleState = FocusPersistedState(
            activeSession = null,
            mindfulPausePackages = BlockingPolicyEngine.ESSENTIAL_BIOMETRIC_PACKAGES + "com.google.android.dialer",
        )

        assertTrue("com.samsung.android.biometrics.app.setting" in BlockingPolicyEngine.ESSENTIAL_BIOMETRIC_PACKAGES)
        assertTrue("com.samsung.android.authfw" in BlockingPolicyEngine.ESSENTIAL_BIOMETRIC_PACKAGES)
        assertTrue("com.android.credentialmanager" in BlockingPolicyEngine.ESSENTIAL_BIOMETRIC_PACKAGES)

        for (bioPkg in BlockingPolicyEngine.ESSENTIAL_BIOMETRIC_PACKAGES) {
            assertEquals(
                "Expected Allow for biometric package $bioPkg with null class",
                BlockingDecision.Allow,
                BlockingPolicyEngine.evaluate(bioPkg, null, activeState, defaultEnv, 5_000L),
            )
            assertEquals(
                "Expected Allow for biometric package $bioPkg with generic view class",
                BlockingDecision.Allow,
                BlockingPolicyEngine.evaluate(bioPkg, "android.widget.FrameLayout", activeState, defaultEnv, 5_000L),
            )
            assertFalse(
                "Expected shouldTriggerMindfulPause=false for biometric package $bioPkg",
                BlockingPolicyEngine.shouldTriggerMindfulPause(
                    packageName = bioPkg,
                    state = idleState,
                    env = defaultEnv,
                    hasActiveGracePass = false,
                ),
            )
        }

        assertFalse(
            BlockingPolicyEngine.shouldTriggerMindfulPause(
                packageName = "com.google.android.dialer",
                state = idleState,
                env = defaultEnv,
                hasActiveGracePass = false,
            ),
        )
    }

    @Test
    fun `device credential confirmation activities in Settings are allowed while regular Settings stay blocked`() {
        val state = FocusPersistedState(activeSession = defaultSession)
        val allowedCredentialClasses = listOf(
            "com.android.settings" to "com.android.settings.password.ConfirmDeviceCredentialActivity",
            "com.android.settings" to "com.android.settings.password.ConfirmDeviceCredentialActivity\$InternalActivity",
            "com.samsung.android.settings" to "com.samsung.android.settings.knox.ConfirmDeviceCredentialActivityBridge",
            "com.android.settings" to "com.android.settings.password.ConfirmLockPIN",
            "com.android.settings" to "com.android.settings.password.ConfirmLockPattern",
            "com.android.settings" to "com.android.settings.password.ConfirmLockPassword",
            "com.android.settings" to "com.android.settings.biometrics.BiometricPromptActivity",
        )

        for ((pkg, cls) in allowedCredentialClasses) {
            assertEquals(
                "Expected Allow for credential screen $pkg / $cls",
                BlockingDecision.Allow,
                BlockingPolicyEngine.evaluate(pkg, cls, state, defaultEnv, 5_000L),
            )
        }

        val blockedSettingsScreens = listOf(
            "com.android.settings" to "com.android.settings.Settings",
            "com.android.settings" to "com.android.settings.SubSettings",
            "com.samsung.android.settings" to "com.samsung.android.settings.biometrics.BiometricsDisclaimerWithConfirmLock",
            "com.android.settings" to null,
        )

        for ((pkg, cls) in blockedSettingsScreens) {
            assertEquals(
                "Expected Block(isSettingsGuard=true) for $pkg / $cls",
                BlockingDecision.Block(packageName = pkg, isSettingsGuard = true),
                BlockingPolicyEngine.evaluate(pkg, cls, state, defaultEnv, 5_000L),
            )
        }
    }

    @Test
    fun `evaluateDailyLimit returns SOFT_FRICTION_PAUSE or HARD_BLOCK when daily budget is reached`() {
        val pkg = "com.instagram.android"
        val softLimitState = FocusPersistedState(
            activeSession = null,
            appDailyLimitsMinutes = mapOf(pkg to 30),
            hardBlockOnLimitPackages = emptySet(),
        )
        val hardLimitState = softLimitState.copy(
            hardBlockOnLimitPackages = setOf(pkg),
        )

        // Under daily limit -> ALLOW
        assertEquals(
            BlockingPolicyEngine.DailyLimitAction.ALLOW,
            BlockingPolicyEngine.evaluateDailyLimit(pkg, 29, softLimitState, defaultEnv, hasActiveGracePass = false),
        )

        // At/over limit without grace pass -> SOFT_FRICTION_PAUSE
        assertEquals(
            BlockingPolicyEngine.DailyLimitAction.SOFT_FRICTION_PAUSE,
            BlockingPolicyEngine.evaluateDailyLimit(pkg, 30, softLimitState, defaultEnv, hasActiveGracePass = false),
        )

        // With active +5m grace pass -> ALLOW
        assertEquals(
            BlockingPolicyEngine.DailyLimitAction.ALLOW,
            BlockingPolicyEngine.evaluateDailyLimit(pkg, 34, softLimitState, defaultEnv, hasActiveGracePass = true),
        )

        // With hard block enabled -> HARD_BLOCK even if grace pass is true
        assertEquals(
            BlockingPolicyEngine.DailyLimitAction.HARD_BLOCK,
            BlockingPolicyEngine.evaluateDailyLimit(pkg, 30, hardLimitState, defaultEnv, hasActiveGracePass = true),
        )
    }
}
