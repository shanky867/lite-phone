package com.litephone.app.domain

import com.litephone.app.domain.model.DisplayAppInfo
import com.litephone.app.domain.model.FocusPersistedState
import com.litephone.app.domain.model.InstalledAppInfo

/**
 * Organizes installed launcher apps into pinned favorites, alphabetical A-Z items,
 * and hidden apps with custom rename and policy flags applied.
 */
object HomeAppsOrganizer {

    data class OrganizedHomeApps(
        val pinnedApps: List<DisplayAppInfo> = emptyList(),
        val alphabeticalApps: List<DisplayAppInfo> = emptyList(),
        val hiddenApps: List<DisplayAppInfo> = emptyList(),
        val allVisibleApps: List<DisplayAppInfo> = emptyList(),
    )

    private val labelComparator = compareBy<DisplayAppInfo, String>(String.CASE_INSENSITIVE_ORDER) {
        it.displayLabel
    }.thenBy { it.packageName }

    fun organize(
        allLauncherApps: List<InstalledAppInfo>,
        state: FocusPersistedState,
    ): OrganizedHomeApps {
        if (allLauncherApps.isEmpty()) {
            return OrganizedHomeApps()
        }

        val pinnedSet = state.pinnedPackages.toSet()
        val mapped = allLauncherApps.map { app ->
            val pkg = app.packageName
            val customName = state.renamedApps[pkg]?.trim()?.takeIf { it.isNotEmpty() }
            val isHidden = pkg in state.hiddenPackages
            val isGuarded = BlockingPolicyEngine.isGuardedPackage(pkg)
            DisplayAppInfo(
                packageName = pkg,
                displayLabel = customName ?: app.label,
                originalLabel = app.label,
                isSystemApp = app.isSystemApp,
                isPinned = !isHidden && pkg in pinnedSet,
                isHidden = isHidden,
                isFocusAllowed = !isGuarded && pkg in state.allowedPackages,
                isMindfulPaused = !isGuarded && pkg in state.mindfulPausePackages,
                isGuarded = isGuarded,
                dailyLimitMinutes = if (isGuarded) null else state.appDailyLimitsMinutes[pkg],
                isHardBlockedOnLimit = !isGuarded && pkg in state.hardBlockOnLimitPackages,
                activityName = app.activityName,
            )
        }

        val hiddenApps = mapped
            .filter { it.isHidden }
            .sortedWith(labelComparator)

        val allVisibleApps = mapped
            .filterNot { it.isHidden }
            .sortedWith(labelComparator)

        val visibleByPackage = allVisibleApps.associateBy { it.packageName }
        val seenPinned = HashSet<String>()
        val pinnedApps = ArrayList<DisplayAppInfo>(state.pinnedPackages.size)
        for (pkg in state.pinnedPackages) {
            if (seenPinned.add(pkg)) {
                visibleByPackage[pkg]?.let { pinnedApps.add(it) }
            }
        }

        val alphabeticalApps = allVisibleApps.filterNot { it.packageName in seenPinned }

        return OrganizedHomeApps(
            pinnedApps = pinnedApps,
            alphabeticalApps = alphabeticalApps,
            hiddenApps = hiddenApps,
            allVisibleApps = allVisibleApps,
        )
    }

    /**
     * Filters [allVisibleApps] by [query] matching display label, original label, or package name,
     * placing prefix matches on display label first.
     */
    fun filterVisible(
        allVisibleApps: List<DisplayAppInfo>,
        query: String,
    ): List<DisplayAppInfo> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return allVisibleApps
        }
        val prefixMatches = ArrayList<DisplayAppInfo>()
        val otherMatches = ArrayList<DisplayAppInfo>()
        for (app in allVisibleApps) {
            when {
                app.displayLabel.startsWith(trimmed, ignoreCase = true) -> prefixMatches.add(app)
                app.displayLabel.contains(trimmed, ignoreCase = true) ||
                    app.originalLabel.contains(trimmed, ignoreCase = true) ||
                    app.packageName.contains(trimmed, ignoreCase = true) -> otherMatches.add(app)
            }
        }
        return prefixMatches + otherMatches
    }

    /** Returns the grouping header character ('A'..'Z' or '#') for a display label. */
    fun sectionLetter(label: String): Char {
        val first = label.trim().firstOrNull() ?: return '#'
        val upper = first.uppercaseChar()
        return if (upper in 'A'..'Z') upper else '#'
    }
}
