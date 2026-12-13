package com.litephone.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.down
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.up
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.litephone.app.domain.model.ActiveSession
import com.litephone.app.domain.model.BlockedAppStat
import com.litephone.app.domain.model.DailyFocusPoint
import com.litephone.app.domain.model.DndSnapshot
import com.litephone.app.domain.model.FocusInsights
import com.litephone.app.domain.model.FocusPersistedState
import com.litephone.app.domain.model.InstalledAppInfo
import com.litephone.app.domain.model.PermissionState
import com.litephone.app.domain.model.SessionOutcome
import com.litephone.app.domain.model.SessionRecord
import com.litephone.app.domain.model.ThemeMode
import com.litephone.app.ui.LitePhoneUiState
import com.litephone.app.ui.screens.EMERGENCY_EXIT_PHRASE
import com.litephone.app.ui.screens.EmergencyExitScreen
import com.litephone.app.ui.screens.FocusHubScreen
import com.litephone.app.ui.screens.FocusPage
import com.litephone.app.ui.screens.MindfulPauseScreen
import com.litephone.app.ui.screens.SessionSummaryScreen
import com.litephone.app.ui.theme.LitePhoneTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LitePhoneUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun focusPage_durationUntilToggleAndPresetSelection() {
        var startedDurationMs: Long? = null

        val uiState = LitePhoneUiState(
            persisted = FocusPersistedState(
                themeMode = ThemeMode.LIGHT,
                useDynamicColor = false,
            ),
            permissions = PermissionState(
                accessibilityEnabled = true,
                dndAccessGranted = true,
                notificationsGranted = true,
                exactAlarmsGranted = true,
            ),
            nowEpochMs = 1_700_000_000_000L,
        )

        composeRule.setContent {
            LitePhoneTheme(themeMode = ThemeMode.LIGHT, useDynamicColor = false) {
                FocusPage(
                    uiState = uiState,
                    onStartDurationSession = { startedDurationMs = it },
                    onStartUntilTimeSession = {},
                    onSetDailyFocusGoalMinutes = {},
                    onOpenPermissions = {},
                    onOpenAllowedApps = {},
                    onOpenAppLimits = {},
                    onOpenSettings = {},
                    resolveAppLabel = { it },
                )
            }
        }

        composeRule.onNodeWithText("Duration").assertIsDisplayed().assertIsOn()
        composeRule.onNodeWithText("Until Time").assertIsDisplayed()
        composeRule.onNodeWithText("45 min").assertIsDisplayed()

        composeRule.onNodeWithText("30m").performClick()
        composeRule.onNodeWithText("30 min").assertIsDisplayed()
        composeRule.onNodeWithText("30m").assertIsOn()

        composeRule.onNodeWithText("Start Lite Mode").performScrollTo().performClick()
        assertEquals(30 * 60_000L, startedDurationMs)

        composeRule.onNodeWithText("Until Time").performClick()
        composeRule.onNodeWithText("Until Time").assertIsOn()
        composeRule.onNodeWithText("Pick time").assertIsDisplayed()

        composeRule.onNodeWithText("Duration").performClick()
        composeRule.onNodeWithText("Duration").assertIsOn()
        composeRule.onNodeWithText("15m").assertIsDisplayed()
    }

    @Test
    fun focusPage_displaysDailyGoalWeeklyChartAndTopPausedApps() {
        val insights = FocusInsights(
            todayFocusedMinutes = 45,
            todayBlockedAttempts = 5,
            currentStreakDays = 4,
            weeklyDays = listOf(
                DailyFocusPoint("2026-11-16", "Mon", 30, false),
                DailyFocusPoint("2026-11-17", "Tue", 60, false),
                DailyFocusPoint("2026-11-18", "Wed", 0, false),
                DailyFocusPoint("2026-11-19", "Thu", 45, false),
                DailyFocusPoint("2026-11-20", "Fri", 20, false),
                DailyFocusPoint("2026-11-21", "Sat", 15, false),
                DailyFocusPoint("2026-11-22", "Sun", 45, true),
            ),
            weekTotalFocusedMinutes = 215,
            topBlockedApps = listOf(BlockedAppStat("com.instagram.android", 5)),
        )
        val uiState = LitePhoneUiState(
            persisted = FocusPersistedState(
                themeMode = ThemeMode.LIGHT,
                useDynamicColor = false,
                dailyFocusGoalMinutes = 60,
            ),
            insights = insights,
            permissions = PermissionState(
                accessibilityEnabled = true,
                dndAccessGranted = true,
                notificationsGranted = true,
                exactAlarmsGranted = true,
            ),
            installedApps = listOf(InstalledAppInfo("com.instagram.android", "Instagram")),
            nowEpochMs = 1_700_000_000_000L,
        )

        composeRule.setContent {
            LitePhoneTheme(themeMode = ThemeMode.LIGHT, useDynamicColor = false) {
                FocusPage(
                    uiState = uiState,
                    onStartDurationSession = {},
                    onStartUntilTimeSession = {},
                    onSetDailyFocusGoalMinutes = {},
                    onOpenPermissions = {},
                    onOpenAllowedApps = {},
                    onOpenAppLimits = {},
                    onOpenSettings = {},
                    resolveAppLabel = { pkg ->
                        if (pkg == "com.instagram.android") "Instagram" else pkg
                    },
                )
            }
        }

        composeRule.onNodeWithText("Goal: 1h").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("45m / 1h · 75%").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Last 7 days").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Week: 3h 35m").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Top paused apps").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Instagram").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("5 paused").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun focusPage_startsSessionAndPromptsFocusGuardWhenAccessibilityDisabled() {
        var startedDurationMs: Long? = null
        var openedPermissions = false
        val uiState = LitePhoneUiState(
            persisted = FocusPersistedState(
                themeMode = ThemeMode.LIGHT,
                useDynamicColor = false,
            ),
            permissions = PermissionState(
                accessibilityEnabled = false,
            ),
            nowEpochMs = 1_700_000_000_000L,
        )

        composeRule.setContent {
            LitePhoneTheme(themeMode = ThemeMode.LIGHT, useDynamicColor = false) {
                FocusPage(
                    uiState = uiState,
                    onStartDurationSession = { startedDurationMs = it },
                    onStartUntilTimeSession = {},
                    onSetDailyFocusGoalMinutes = {},
                    onOpenPermissions = { openedPermissions = true },
                    onOpenAllowedApps = {},
                    onOpenAppLimits = {},
                    onOpenSettings = {},
                    resolveAppLabel = { it },
                )
            }
        }

        composeRule.onNodeWithText("Enable Focus Guard (Accessibility) to block other apps. Tap to set up.")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Start Lite Mode").performScrollTo().performClick()
        assertFalse(openedPermissions)
        assertTrue((startedDurationMs ?: 0L) > 0L)
    }

    @Test
    fun mindfulPauseScreen_enforcesCountdownBeforeEnablingOpenButton() {
        var stayedHere = false
        var proceeded = false

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            LitePhoneTheme(themeMode = ThemeMode.LIGHT, useDynamicColor = false) {
                MindfulPauseScreen(
                    appLabel = "Instagram",
                    pauseSeconds = 5,
                    onStayHere = { stayedHere = true },
                    onProceedToApp = { proceeded = true },
                )
            }
        }

        composeRule.onNodeWithText("Take a breath").assertIsDisplayed()
        composeRule.onNodeWithText("Pause before opening Instagram").assertIsDisplayed()
        composeRule.onNodeWithTag("mindful_pause_open_button").assertIsNotEnabled()
        assertFalse(proceeded)

        repeat(60) {
            composeRule.mainClock.advanceTimeBy(100L)
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("mindful_pause_open_button")
            .assertIsEnabled()
            .performClick()
        assertTrue(proceeded)

        composeRule.onNodeWithText("Stay here").performClick()
        assertTrue(stayedHere)
    }

    @Test
    fun focusHubScreen_rendersTextOnlyAppsHidesAllAppsAndTriggersControls() {
        var launchedPkg: String? = null
        var launchedDialer = false
        var extended = false
        var openedEmergencyExit = false

        val nowMs = 1_700_000_000_000L
        val activeSession = ActiveSession(
            id = "session-1",
            startEpochMs = nowMs - 5 * 60_000L,
            endEpochMs = nowMs + 25 * 60_000L,
            plannedDurationMs = 30 * 60_000L,
            blockedAttempts = 2,
            dndSnapshot = DndSnapshot(previousFilter = 1, appliedByLitePhone = true),
        )
        val uiState = LitePhoneUiState(
            persisted = FocusPersistedState(
                allowedPackages = setOf("com.example.notes", "com.example.music"),
                activeSession = activeSession,
                themeMode = ThemeMode.LIGHT,
                useDynamicColor = false,
            ),
            nowEpochMs = nowMs,
            remainingMs = 25 * 60_000L,
            progressFraction = 5f / 30f,
            allowedAppInfos = listOf(
                InstalledAppInfo("com.example.music", "Calm Audio"),
                InstalledAppInfo("com.example.notes", "Field Notes"),
            ),
            defaultDialerLabel = "Phone",
        )

        composeRule.setContent {
            LitePhoneTheme(themeMode = ThemeMode.LIGHT, useDynamicColor = false) {
                FocusHubScreen(
                    uiState = uiState,
                    onLaunchApp = { pkg, _ -> launchedPkg = pkg },
                    onLaunchDialer = { launchedDialer = true },
                    onExtendFifteenMinutes = { extended = true },
                    onOpenEmergencyExit = { openedEmergencyExit = true },
                )
            }
        }

        composeRule.onNodeWithText("25:00").assertIsDisplayed()
        composeRule.onNodeWithText("DND on").assertIsDisplayed()
        composeRule.onNodeWithText("2 paused").assertIsDisplayed()
        composeRule.onNodeWithText("Phone").assertIsDisplayed()
        composeRule.onNodeWithText("Calm Audio").assertIsDisplayed()
        composeRule.onNodeWithText("Field Notes").assertIsDisplayed()
        composeRule.onNodeWithText("All apps").assertDoesNotExist()
        composeRule.onNodeWithText("Settings").assertDoesNotExist()

        composeRule.onNodeWithText("Field Notes").performClick()
        assertEquals("com.example.notes", launchedPkg)

        composeRule.onNodeWithText("Phone").performClick()
        assertTrue(launchedDialer)

        composeRule.onNodeWithText("+15 min").performClick()
        assertTrue(extended)

        composeRule.onNodeWithText("Emergency exit").performClick()
        assertTrue(openedEmergencyExit)
    }

    @Test
    fun emergencyExitScreen_requiresContinuousHoldAndConfirmationPhrase() {
        var returnedToFocus = false
        var confirmedExit = false

        composeRule.setContent {
            LitePhoneTheme(themeMode = ThemeMode.LIGHT, useDynamicColor = false) {
                EmergencyExitScreen(
                    remainingMs = 15 * 60_000L,
                    onBackToFocus = { returnedToFocus = true },
                    onConfirmEmergencyExit = { confirmedExit = true },
                )
            }
        }

        composeRule.onNodeWithText("Hold for 10s...").assertIsDisplayed()
        composeRule.onNodeWithTag("emergency_phrase_field").assertDoesNotExist()
        composeRule.onNodeWithText("End Focus Session").assertDoesNotExist()

        // Releasing early resets the 10s hold and keeps Step 2 locked.
        composeRule.onNodeWithTag("emergency_hold_target").performScrollTo()
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("emergency_hold_target").performTouchInput {
            down(center)
        }
        repeat(30) {
            composeRule.mainClock.advanceTimeBy(100L)
        }
        composeRule.onNodeWithTag("emergency_hold_target").performTouchInput {
            up()
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Hold for 10s...").assertIsDisplayed()
        composeRule.onNodeWithTag("emergency_phrase_field").assertDoesNotExist()

        // Holding continuously for 10 seconds unlocks Step 2.
        composeRule.onNodeWithTag("emergency_hold_target").performScrollTo()
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("emergency_hold_target").performTouchInput {
            down(center)
        }
        repeat(110) {
            composeRule.mainClock.advanceTimeBy(100L)
        }
        composeRule.onNodeWithTag("emergency_hold_target").performTouchInput {
            up()
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Step 1 unlocked").assertIsDisplayed()
        composeRule.onNodeWithTag("emergency_phrase_field").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("End Focus Session").performScrollTo().assertIsNotEnabled()

        // Arbitrary text must NOT unlock exit.
        composeRule.onNodeWithTag("emergency_phrase_field").performTextInput("let me out")
        composeRule.onNodeWithText("End Focus Session").performScrollTo().assertIsNotEnabled()
        assertFalse(confirmedExit)

        // Exact phrase (even with surrounding whitespace / differing case) enables exit.
        composeRule.onNodeWithTag("emergency_phrase_field")
            .performTextReplacement("  $EMERGENCY_EXIT_PHRASE  ")
        Espresso.closeSoftKeyboard()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("End Focus Session")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(confirmedExit)

        composeRule.onNodeWithText("Return to focus").performScrollTo().performClick()
        assertTrue(returnedToFocus)
    }

    @Test
    fun sessionSummaryScreen_displaysDurationBlockedAttemptsAndTriggersDone() {
        var doneClicked = false
        val record = SessionRecord(
            id = "summary-1",
            startEpochMs = 1_700_000_000_000L,
            endEpochMs = 1_700_001_500_000L,
            actualDurationMs = 25 * 60_000L,
            blockedAttempts = 4,
            outcome = SessionOutcome.COMPLETED,
        )

        composeRule.setContent {
            LitePhoneTheme(themeMode = ThemeMode.LIGHT, useDynamicColor = false) {
                SessionSummaryScreen(
                    summary = record,
                    currentStreakDays = 3,
                    onDone = { doneClicked = true },
                )
            }
        }

        composeRule.onNodeWithText("Focus complete").assertIsDisplayed()
        composeRule.onNodeWithText("25 min").assertIsDisplayed()
        composeRule.onNodeWithText("4").assertIsDisplayed()
        composeRule.onNodeWithText("Distractions paused").assertIsDisplayed()
        composeRule.onNodeWithText("3-day streak").assertIsDisplayed()

        composeRule.onNodeWithText("Done").performScrollTo().performClick()
        assertTrue(doneClicked)
    }
}
