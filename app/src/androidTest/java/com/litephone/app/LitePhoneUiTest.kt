package com.litephone.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.down
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.up
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.litephone.app.domain.HomeAppsOrganizer
import com.litephone.app.domain.model.ActiveSession
import com.litephone.app.domain.model.BatteryStatus
import com.litephone.app.domain.model.BlockedAppStat
import com.litephone.app.domain.model.DailyFocusPoint
import com.litephone.app.domain.model.DndSnapshot
import com.litephone.app.domain.model.FocusInsights
import com.litephone.app.domain.model.FocusPersistedState
import com.litephone.app.domain.model.InstalledAppInfo
import com.litephone.app.domain.model.PermissionState
import com.litephone.app.domain.model.ScreenTimeSnapshot
import com.litephone.app.domain.model.SessionOutcome
import com.litephone.app.domain.model.SessionRecord
import com.litephone.app.domain.model.ThemeMode
import com.litephone.app.domain.model.WeatherCache
import com.litephone.app.ui.LitePhoneUiState
import com.litephone.app.ui.screens.AllAppsScreen
import com.litephone.app.ui.screens.EMERGENCY_EXIT_PHRASE
import com.litephone.app.ui.screens.EmergencyExitScreen
import com.litephone.app.ui.screens.FocusHubScreen
import com.litephone.app.ui.screens.HomeScreen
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
    fun homeScreen_durationUntilToggleAndPresetSelection() {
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
                isDefaultLauncher = true,
            ),
            nowEpochMs = 1_700_000_000_000L,
        )

        composeRule.setContent {
            LitePhoneTheme(themeMode = ThemeMode.LIGHT, useDynamicColor = false) {
                HomeScreen(
                    uiState = uiState,
                    onStartDurationSession = { startedDurationMs = it },
                    onStartUntilTimeSession = {},
                    onToggleAutoDnd = {},
                    onSetThemeMode = {},
                    onSetUseDynamicColor = {},
                    onOpenAllowedApps = {},
                    onOpenPermissions = {},
                    initialPage = 2,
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
    fun appsHomePage_displaysClockGlanceAppsLongPressActionsAndSwipesLeftToFocus() {
        var launchedPkg: String? = null
        var pinnedPkg: String? = null
        var dialerLaunched = false

        val launcherApps = listOf(
            InstalledAppInfo("com.example.messages", "Messages"),
            InstalledAppInfo("com.example.camera", "Camera"),
            InstalledAppInfo("com.example.notes", "Field Notes"),
        )
        val persisted = FocusPersistedState(
            themeMode = ThemeMode.LIGHT,
            useDynamicColor = false,
            pinnedPackages = listOf("com.example.messages"),
            weatherCache = WeatherCache(
                locationName = "Seattle",
                temperatureCelsius = 22.0,
                weatherCode = 0,
                updatedAtEpochMs = 1_700_000_000_000L,
            ),
        )
        val organized = HomeAppsOrganizer.organize(launcherApps, persisted)

        val uiState = LitePhoneUiState(
            persisted = persisted,
            permissions = PermissionState(
                accessibilityEnabled = true,
                dndAccessGranted = true,
                notificationsGranted = true,
                exactAlarmsGranted = true,
                isDefaultLauncher = true,
                usageStatsGranted = true,
                activityRecognitionGranted = true,
            ),
            allLauncherApps = launcherApps,
            pinnedApps = organized.pinnedApps,
            alphabeticalApps = organized.alphabeticalApps,
            allVisibleApps = organized.allVisibleApps,
            batteryStatus = BatteryStatus(percent = 84, isCharging = false),
            screenTime = ScreenTimeSnapshot(totalDurationMs = 84 * 60_000L),
            todaySteps = 4_280,
            hasStepSensor = true,
            nowEpochMs = 1_700_000_000_000L,
            defaultDialerLabel = "Phone",
        )

        composeRule.setContent {
            LitePhoneTheme(themeMode = ThemeMode.LIGHT, useDynamicColor = false) {
                HomeScreen(
                    uiState = uiState,
                    onStartDurationSession = {},
                    onStartUntilTimeSession = {},
                    onToggleAutoDnd = {},
                    onSetThemeMode = {},
                    onSetUseDynamicColor = {},
                    onOpenAllowedApps = {},
                    onOpenPermissions = {},
                    onLaunchDialer = { dialerLaunched = true },
                    onLaunchApp = { launchedPkg = it },
                    onTogglePinPackage = { pinnedPkg = it },
                )
            }
        }

        // Front screen shows clock glance metrics and pinned apps while hiding unpinned A-Z apps.
        composeRule.onNodeWithText("22° Clear").assertIsDisplayed()
        composeRule.onNodeWithText("1h 24m").assertIsDisplayed()
        composeRule.onNodeWithText("84%").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Pinned").assertIsDisplayed()
        composeRule.onNodeWithText("Messages").assertIsDisplayed()
        composeRule.onNodeWithText("Camera").assertDoesNotExist()
        composeRule.onNodeWithText("Field Notes").assertDoesNotExist()
        composeRule.onNodeWithText("Lite Phone settings").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Start Lite Mode").assertDoesNotExist()

        composeRule.onNodeWithText("Messages").performClick()
        assertEquals("com.example.messages", launchedPkg)

        composeRule.onNodeWithContentDescription("Phone").performClick()
        assertTrue(dialerLaunched)

        // Long-press opens the app action sheet.
        composeRule.onNodeWithText("Messages").performTouchInput { longClick() }
        composeRule.onNodeWithText("Unpin from home").assertIsDisplayed().performClick()
        assertEquals("com.example.messages", pinnedPkg)

        // Swiping left moves to the Focus page.
        composeRule.onRoot().performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Start Lite Mode").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun focusPage_displaysDailyGoalWeeklyChartAndTopPausedApps() {
        val launcherApps = listOf(
            InstalledAppInfo("com.instagram.android", "Instagram"),
        )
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
                isDefaultLauncher = true,
            ),
            allLauncherApps = launcherApps,
            nowEpochMs = 1_700_000_000_000L,
        )

        composeRule.setContent {
            LitePhoneTheme(themeMode = ThemeMode.LIGHT, useDynamicColor = false) {
                HomeScreen(
                    uiState = uiState,
                    onStartDurationSession = {},
                    onStartUntilTimeSession = {},
                    onToggleAutoDnd = {},
                    onSetThemeMode = {},
                    onSetUseDynamicColor = {},
                    onOpenAllowedApps = {},
                    onOpenPermissions = {},
                    initialPage = 2,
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
    fun allAppsScreen_displaysAllAppsFiltersSearchAndLaunches() {
        var launchedPkg: String? = null

        val uiState = LitePhoneUiState(
            persisted = FocusPersistedState(
                allowedPackages = setOf("com.example.notes"),
                themeMode = ThemeMode.LIGHT,
                useDynamicColor = false,
            ),
            allLauncherApps = listOf(
                InstalledAppInfo("com.example.camera", "Camera"),
                InstalledAppInfo("com.example.notes", "Field Notes"),
                InstalledAppInfo("com.android.settings", "Settings"),
            ),
        )

        composeRule.setContent {
            LitePhoneTheme(themeMode = ThemeMode.LIGHT, useDynamicColor = false) {
                AllAppsScreen(
                    uiState = uiState,
                    loadAppIcon = { null },
                    onLaunchApp = { launchedPkg = it },
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("All apps").assertIsDisplayed()
        composeRule.onNodeWithText("Camera").assertIsDisplayed()
        composeRule.onNodeWithText("Field Notes").assertIsDisplayed()
        composeRule.onNodeWithText("Focus").assertIsDisplayed()
        composeRule.onNodeWithText("Settings").assertIsDisplayed()

        composeRule.onNode(hasSetTextAction()).performTextInput("sett")
        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        composeRule.onNodeWithText("Camera").assertDoesNotExist()
        composeRule.onNodeWithText("Field Notes").assertDoesNotExist()

        composeRule.onNodeWithText("Settings").performClick()
        assertEquals("com.android.settings", launchedPkg)

        composeRule.onNodeWithContentDescription("Clear search").performClick()
        composeRule.onNodeWithText("Camera").assertIsDisplayed()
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
            allLauncherApps = listOf(
                InstalledAppInfo("com.example.music", "Calm Audio"),
                InstalledAppInfo("com.example.notes", "Field Notes"),
                InstalledAppInfo("com.android.settings", "Settings"),
            ),
            defaultDialerLabel = "Phone",
        )

        composeRule.setContent {
            LitePhoneTheme(themeMode = ThemeMode.LIGHT, useDynamicColor = false) {
                FocusHubScreen(
                    uiState = uiState,
                    onLaunchApp = { launchedPkg = it },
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
        composeRule.onNodeWithText("End Focus Session")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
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
