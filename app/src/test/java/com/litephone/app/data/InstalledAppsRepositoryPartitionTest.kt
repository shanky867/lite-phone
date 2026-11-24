package com.litephone.app.data

import com.litephone.app.domain.BlockingPolicyEngine
import com.litephone.app.domain.model.InstalledAppInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InstalledAppsRepositoryPartitionTest {

    @Test
    fun `partitionLauncherApps includes guarded apps in allLauncherApps but excludes them from allowlist`() {
        val entries = listOf(
            InstalledAppInfo(BlockingPolicyEngine.LITE_PHONE_PACKAGE, "Lite Phone"),
            InstalledAppInfo("com.android.settings", "Settings"),
            InstalledAppInfo("com.google.android.packageinstaller", "Package installer"),
            InstalledAppInfo("com.chrome.beta", "chrome"),
            InstalledAppInfo("com.alpha.notes", "Alpha Notes"),
            InstalledAppInfo("com.alpha.notes", "Alpha Notes Duplicate"),
        )

        val partitioned = InstalledAppsRepository.partitionLauncherApps(entries)

        assertEquals(
            listOf("Alpha Notes", "chrome", "Package installer", "Settings"),
            partitioned.allLauncherApps.map { it.label },
        )
        assertTrue(partitioned.allLauncherApps.any { it.packageName == "com.android.settings" })
        assertFalse(
            partitioned.allLauncherApps.any {
                it.packageName == BlockingPolicyEngine.LITE_PHONE_PACKAGE
            },
        )

        assertEquals(
            listOf("Alpha Notes", "chrome"),
            partitioned.allowlistApps.map { it.label },
        )
        assertFalse(partitioned.allowlistApps.any { it.packageName == "com.android.settings" })
        assertFalse(
            partitioned.allowlistApps.any {
                it.packageName == "com.google.android.packageinstaller"
            },
        )
    }
}
