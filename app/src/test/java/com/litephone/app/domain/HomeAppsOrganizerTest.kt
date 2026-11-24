package com.litephone.app.domain

import com.litephone.app.domain.model.FocusPersistedState
import com.litephone.app.domain.model.InstalledAppInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeAppsOrganizerTest {

    @Test
    fun `organize separates pinned apps in order, removes hidden apps, and sorts alphabetical by display label`() {
        val apps = listOf(
            InstalledAppInfo("com.example.youtube", "YouTube"),
            InstalledAppInfo("com.example.camera", "Camera"),
            InstalledAppInfo("com.example.notes", "Notes"),
            InstalledAppInfo("com.example.browser", "Browser"),
            InstalledAppInfo("com.android.settings", "Settings", isSystemApp = true),
        )
        val state = FocusPersistedState(
            pinnedPackages = listOf("com.example.notes", "com.example.camera", "com.missing.app"),
            hiddenPackages = setOf("com.example.browser"),
            renamedApps = mapOf("com.example.youtube" to "Alpha Video"),
            allowedPackages = setOf("com.example.notes", "com.android.settings"),
            mindfulPausePackages = setOf("com.example.youtube", "com.android.settings"),
        )

        val organized = HomeAppsOrganizer.organize(apps, state)

        assertEquals(
            listOf("com.example.notes", "com.example.camera"),
            organized.pinnedApps.map { it.packageName },
        )
        assertEquals(
            listOf("Alpha Video", "Settings"),
            organized.alphabeticalApps.map { it.displayLabel },
        )
        assertEquals(
            listOf("com.example.browser"),
            organized.hiddenApps.map { it.packageName },
        )
        assertEquals(
            listOf("Alpha Video", "Camera", "Notes", "Settings"),
            organized.allVisibleApps.map { it.displayLabel },
        )

        val youtube = organized.allVisibleApps.first { it.packageName == "com.example.youtube" }
        assertEquals("YouTube", youtube.originalLabel)
        assertTrue(youtube.isMindfulPaused)

        val settings = organized.allVisibleApps.first { it.packageName == "com.android.settings" }
        assertTrue(settings.isGuarded)
        assertTrue(settings.isSystemApp)
        assertFalse(settings.isFocusAllowed)
        assertFalse(settings.isMindfulPaused)
    }

    @Test
    fun `filterVisible prioritizes prefix matches and matches original label or package`() {
        val apps = listOf(
            InstalledAppInfo("com.example.notes", "Field Notes"),
            InstalledAppInfo("com.example.alpha", "Notebooks"),
            InstalledAppInfo("com.example.video", "YouTube"),
        )
        val state = FocusPersistedState(
            renamedApps = mapOf("com.example.video" to "Watch"),
        )
        val organized = HomeAppsOrganizer.organize(apps, state)

        val noteMatches = HomeAppsOrganizer.filterVisible(organized.allVisibleApps, "note")
        assertEquals(
            listOf("Notebooks", "Field Notes"),
            noteMatches.map { it.displayLabel },
        )

        val originalLabelMatches = HomeAppsOrganizer.filterVisible(organized.allVisibleApps, "YouTube")
        assertEquals(listOf("Watch"), originalLabelMatches.map { it.displayLabel })
    }

    @Test
    fun `sectionLetter normalizes letters and maps symbols or digits to hash`() {
        assertEquals('A', HomeAppsOrganizer.sectionLetter("alpha"))
        assertEquals('Z', HomeAppsOrganizer.sectionLetter("  Zoom"))
        assertEquals('#', HomeAppsOrganizer.sectionLetter("1Password"))
        assertEquals('#', HomeAppsOrganizer.sectionLetter(""))
    }
}
