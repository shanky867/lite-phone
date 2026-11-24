package com.litephone.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import com.litephone.app.domain.BlockingPolicyEngine
import com.litephone.app.domain.model.ActiveSession
import com.litephone.app.domain.model.DailyStepsSnapshot
import com.litephone.app.domain.model.DndSnapshot
import com.litephone.app.domain.model.FocusPersistedState
import com.litephone.app.domain.model.SessionOutcome
import com.litephone.app.domain.model.ThemeMode
import com.litephone.app.domain.model.WeatherCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FocusRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val createdScopes = mutableListOf<CoroutineScope>()
    private val createdRepos = mutableListOf<FocusRepository>()

    @After
    fun tearDown() = runBlocking {
        createdRepos.forEach { it.close() }
        createdScopes.forEach { scope ->
            scope.coroutineContext[Job]?.cancelAndJoin()
        }
    }

    private fun createTestDataStore(file: File): Pair<DataStore<FocusPersistedState>, CoroutineScope> {
        val dsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        createdScopes.add(dsScope)
        val dataStore = DataStoreFactory.create(
            serializer = FocusPersistedStateSerializer,
            corruptionHandler = ReplaceFileCorruptionHandler { FocusPersistedState() },
            scope = dsScope,
            produceFile = { file },
        )
        return dataStore to dsScope
    }

    private fun createRepository(
        file: File = File(tempFolder.root, "lite_phone_state.json"),
        onMirror: ((ActiveSession?) -> Unit)? = null,
    ): FocusRepository {
        val (dataStore, _) = createTestDataStore(file)
        return FocusRepository(dataStore, onMirror).also { createdRepos.add(it) }
    }

    @Test
    fun `initial load populates default state and sets isLoaded true`() = runBlocking {
        val repo = createRepository()
        repo.isLoaded.first { it }

        assertEquals(FocusPersistedState(), repo.state.value)
        assertNull(repo.readActiveSessionSnapshotSync())
    }

    @Test
    fun `startSession extendActiveSession and recordBlockedAttempt update state and mirror`() = runBlocking {
        val mirrorEvents = mutableListOf<ActiveSession?>()
        val repo = createRepository(onMirror = { mirrorEvents.add(it) })
        repo.isLoaded.first { it }

        assertNull(repo.extendActiveSession(60_000L))
        assertNull(repo.recordBlockedAttempt("com.instagram.android"))

        val dnd = DndSnapshot(previousFilter = 1, appliedByLitePhone = true)
        val started = repo.startSession(
            id = "s-100",
            startEpochMs = 10_000L,
            endEpochMs = 70_000L,
            plannedDurationMs = 60_000L,
            dndSnapshot = dnd,
        )
        assertEquals("s-100", started.id)
        assertEquals(started, repo.state.value.activeSession)
        assertEquals(started, repo.readActiveSessionSnapshotSync())

        val extended = repo.extendActiveSession(15 * 60_000L)
        assertNotNull(extended)
        assertEquals(70_000L + 15 * 60_000L, extended!!.endEpochMs)
        assertEquals(60_000L + 15 * 60_000L, extended.plannedDurationMs)

        val afterBlock1 = repo.recordBlockedAttempt("com.instagram.android")
        val afterBlock2 = repo.recordBlockedAttempt("com.youtube")
        assertEquals(1, afterBlock1?.blockedAttempts)
        assertEquals(2, afterBlock2?.blockedAttempts)
        assertEquals(afterBlock2, repo.readActiveSessionSnapshotSync())
        assertTrue(mirrorEvents.lastOrNull()?.blockedAttempts == 2)
    }

    @Test
    fun `completeActiveSession handles COMPLETED and ENDED_EARLY and dismissPendingSummary`() = runBlocking {
        val repo = createRepository()
        repo.isLoaded.first { it }

        assertNull(repo.completeActiveSession(SessionOutcome.COMPLETED, nowEpochMs = 50_000L))

        // First session: COMPLETED slightly late (reconcile case) caps duration at planned end
        repo.startSession(
            id = "s-1",
            startEpochMs = 1_000L,
            endEpochMs = 61_000L,
            plannedDurationMs = 60_000L,
        )
        repo.recordBlockedAttempt("com.tiktok")
        val completedRecord = repo.completeActiveSession(
            outcome = SessionOutcome.COMPLETED,
            nowEpochMs = 120_000L,
        )
        assertNotNull(completedRecord)
        assertEquals("s-1", completedRecord!!.id)
        assertEquals(61_000L, completedRecord.endEpochMs)
        assertEquals(60_000L, completedRecord.actualDurationMs)
        assertEquals(1, completedRecord.blockedAttempts)
        assertEquals(SessionOutcome.COMPLETED, completedRecord.outcome)
        assertNull(repo.state.value.activeSession)
        assertNull(repo.readActiveSessionSnapshotSync())
        assertEquals(completedRecord, repo.state.value.pendingSummary)

        repo.dismissPendingSummary()
        assertNull(repo.state.value.pendingSummary)

        // Second session: ENDED_EARLY records elapsed time until nowEpochMs and prepends history
        repo.startSession(
            id = "s-2",
            startEpochMs = 200_000L,
            endEpochMs = 500_000L,
            plannedDurationMs = 300_000L,
        )
        val earlyRecord = repo.completeActiveSession(
            outcome = SessionOutcome.ENDED_EARLY,
            nowEpochMs = 245_000L,
        )
        assertNotNull(earlyRecord)
        assertEquals("s-2", earlyRecord!!.id)
        assertEquals(245_000L, earlyRecord.endEpochMs)
        assertEquals(45_000L, earlyRecord.actualDurationMs)
        assertEquals(SessionOutcome.ENDED_EARLY, earlyRecord.outcome)
        assertEquals(listOf("s-2", "s-1"), repo.state.value.history.map { it.id })
    }

    @Test
    fun `toggleAllowedPackage and setAllowedPackages refuse guarded and Lite Phone packages`() = runBlocking {
        val repo = createRepository()
        repo.isLoaded.first { it }

        repo.toggleAllowedPackage("com.whatsapp")
        assertTrue("com.whatsapp" in repo.state.value.allowedPackages)

        repo.toggleAllowedPackage(BlockingPolicyEngine.LITE_PHONE_PACKAGE)
        for (guarded in BlockingPolicyEngine.GUARDED_SETTINGS_PACKAGES) {
            repo.toggleAllowedPackage(guarded)
        }
        assertEquals(setOf("com.whatsapp"), repo.state.value.allowedPackages)

        // Toggle off existing allowed app
        repo.toggleAllowedPackage("com.whatsapp")
        assertTrue(repo.state.value.allowedPackages.isEmpty())

        repo.setAllowedPackages(
            setOf(
                "com.slack",
                BlockingPolicyEngine.LITE_PHONE_PACKAGE,
                "com.android.settings",
                "com.google.android.packageinstaller",
                " ",
            ),
        )
        assertEquals(setOf("com.slack"), repo.state.value.allowedPackages)
    }

    @Test
    fun `theme and autoDnd preferences persist across DataStore reload`() = runBlocking {
        val stateFile = File(tempFolder.root, "persisted_state.json")
        val (ds1, scope1) = createTestDataStore(stateFile)
        val repo1 = FocusRepository(ds1)
        repo1.isLoaded.first { it }

        repo1.setAutoDndEnabled(false)
        repo1.setUseDynamicColor(false)
        repo1.setThemeMode(ThemeMode.DARK)
        repo1.toggleAllowedPackage("com.spotify.music")
        val active = repo1.startSession(
            id = "persist-session",
            startEpochMs = 5_000L,
            endEpochMs = 95_000L,
            plannedDurationMs = 90_000L,
        )

        repo1.close()
        scope1.coroutineContext[Job]?.cancelAndJoin()

        val (ds2, _) = createTestDataStore(stateFile)
        val repo2 = FocusRepository(ds2).also { createdRepos.add(it) }
        repo2.isLoaded.first { it }

        val loaded = repo2.state.value
        assertFalse(loaded.autoDndEnabled)
        assertFalse(loaded.useDynamicColor)
        assertEquals(ThemeMode.DARK, loaded.themeMode)
        assertEquals(setOf("com.spotify.music"), loaded.allowedPackages)
        assertEquals(active, loaded.activeSession)
        assertEquals(active, repo2.readActiveSessionSnapshotSync())
    }

    @Test
    fun `setSyncMirror updates synchronous snapshot before DataStore loads`() = runBlocking {
        val repo = createRepository()
        val session = ActiveSession(
            id = "mirror-only",
            startEpochMs = 100L,
            endEpochMs = 200L,
            plannedDurationMs = 100L,
        )
        repo.setSyncMirror(session)
        assertEquals(session, repo.readActiveSessionSnapshotSync())
        repo.setSyncMirror(null)
        assertNull(repo.readActiveSessionSnapshotSync())
    }

    @Test
    fun `corrupt JSON file recovers cleanly to default FocusPersistedState`() = runBlocking {
        val corruptFile = File(tempFolder.root, "corrupt_state.json")
        corruptFile.writeText("{ invalid json !!!")

        val repo = createRepository(file = corruptFile)
        repo.isLoaded.first { it }

        assertEquals(FocusPersistedState(), repo.state.value)
    }

    @Test
    fun `blockedByPackage pin hide rename mindful pause goal and glance settings persist cleanly`() = runBlocking {
        val stateFile = File(tempFolder.root, "enhanced_state.json")
        val (ds1, scope1) = createTestDataStore(stateFile)
        val repo1 = FocusRepository(ds1)
        repo1.isLoaded.first { it }

        repo1.startSession(
            id = "pkg-session",
            startEpochMs = 1_000L,
            endEpochMs = 61_000L,
            plannedDurationMs = 60_000L,
        )
        repo1.recordBlockedAttempt("com.instagram.android")
        repo1.recordBlockedAttempt("com.instagram.android")
        repo1.recordBlockedAttempt("com.youtube")
        val summary = repo1.completeActiveSession(SessionOutcome.COMPLETED, nowEpochMs = 65_000L)
        assertEquals(mapOf("com.instagram.android" to 2, "com.youtube" to 1), summary?.blockedByPackage)

        repo1.togglePinnedPackage("com.example.notes")
        repo1.togglePinnedPackage("com.example.camera")
        repo1.hidePackage("com.example.camera") // hides and unpins
        repo1.renamePackage("com.example.notes", "  Journal  ")
        repo1.toggleMindfulPausePackage("com.instagram.android")
        repo1.toggleMindfulPausePackage("com.android.settings") // guarded: refused
        repo1.setMindfulPauseSeconds(99) // clamped to 30
        repo1.setDailyFocusGoalMinutes(120)
        repo1.setShowHomeAppIcons(true)
        repo1.setUseFahrenheit(true)
        val cache = WeatherCache(
            locationName = "Portland",
            latitude = 45.5,
            longitude = -122.6,
            temperatureCelsius = 18.0,
            weatherCode = 1,
            updatedAtEpochMs = 999L,
            isManualLocation = true,
        )
        repo1.updateWeatherCache(cache)
        val steps = DailyStepsSnapshot(
            dateIso = "2026-11-22",
            baselineSensorSteps = 100L,
            lastSensorSteps = 600L,
            todaySteps = 500,
        )
        repo1.updateDailySteps(steps)
        repo1.setSetupCompleted(true)

        repo1.close()
        scope1.coroutineContext[Job]?.cancelAndJoin()

        val (ds2, _) = createTestDataStore(stateFile)
        val repo2 = FocusRepository(ds2).also { createdRepos.add(it) }
        repo2.isLoaded.first { it }

        val loaded = repo2.state.value
        assertEquals(listOf("com.example.notes"), loaded.pinnedPackages)
        assertEquals(setOf("com.example.camera"), loaded.hiddenPackages)
        assertEquals(mapOf("com.example.notes" to "Journal"), loaded.renamedApps)
        assertEquals(setOf("com.instagram.android"), loaded.mindfulPausePackages)
        assertEquals(30, loaded.mindfulPauseSeconds)
        assertEquals(120, loaded.dailyFocusGoalMinutes)
        assertTrue(loaded.showHomeAppIcons)
        assertTrue(loaded.useFahrenheit)
        assertEquals(cache, loaded.weatherCache)
        assertEquals(steps, loaded.dailySteps)
        assertTrue(loaded.hasCompletedSetup)
        assertEquals(
            mapOf("com.instagram.android" to 2, "com.youtube" to 1),
            loaded.history.first().blockedByPackage,
        )
    }

    @Test
    fun `tasks scratchpad TTL VIP contacts and JSON backup export import behave cleanly`() = runBlocking {
        val repo1 = createRepository(file = File(tempFolder.root, "tools_backup_1.json"))
        repo1.isLoaded.first { it }

        repo1.addTask("Write unit tests", nowEpochMs = 1_000L)
        val taskId = repo1.state.value.tasks.first().id
        repo1.toggleTaskCompleted(taskId)
        assertTrue(repo1.state.value.tasks.first().completed)

        repo1.updateScratchpad("Quick temporary note", nowEpochMs = 10_000L)
        repo1.expireScratchpadIfNeeded(nowEpochMs = 10_000L + 60_000L)
        assertEquals("Quick temporary note", repo1.state.value.scratchpadText)
        repo1.expireScratchpadIfNeeded(nowEpochMs = 10_000L + 24 * 60 * 60_000L + 1L)
        assertEquals("", repo1.state.value.scratchpadText)

        repo1.toggleVipContactNumber("+1 (415) 555-0199")
        assertTrue(repo1.isVipNumberSync("4155550199"))
        assertFalse(repo1.isVipNumberSync("4155550000"))

        repo1.setThemeMode(ThemeMode.AMOLED)
        repo1.addHabit("Meditate")
        repo1.addCountdown("Exam", targetEpochMs = 99_999L)
        val exportedJson = repo1.exportSettingsJson()

        val repo2 = createRepository(file = File(tempFolder.root, "tools_backup_2.json"))
        repo2.isLoaded.first { it }
        assertTrue(repo2.importSettingsJson("{ bad json").isFailure)
        assertTrue(repo2.importSettingsJson(exportedJson).isSuccess)

        val restored = repo2.state.value
        assertEquals(ThemeMode.AMOLED, restored.themeMode)
        assertEquals(1, restored.tasks.size)
        assertEquals("Write unit tests", restored.tasks.first().text)
        assertEquals("Meditate", restored.habits.first().name)
        assertEquals("Exam", restored.countdowns.first().title)
        assertTrue(repo2.isVipNumberSync("5550199"))
    }
}
