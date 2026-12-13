package com.litephone.app.ui.screens

import android.graphics.drawable.Drawable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.litephone.app.domain.model.InstalledAppInfo
import com.litephone.app.ui.LitePhoneUiState
import com.litephone.app.ui.components.ExpressiveAdaptiveContainer
import com.litephone.app.ui.components.ExpressiveAppTopBar
import com.litephone.app.ui.components.ExpressiveEmptyState
import com.litephone.app.ui.components.ExpressiveSearchBar
import com.litephone.app.ui.components.ExpressiveSegmentedSelector
import com.litephone.app.ui.components.ExpressiveTopBarIconButton
import com.litephone.app.ui.components.MonochromeAppIcon
import com.litephone.app.ui.components.expressiveGroupItemShape
import com.litephone.app.ui.theme.MdSpacing
import com.litephone.app.ui.theme.PillShape
import com.litephone.app.ui.theme.springPressScale
import com.litephone.app.ui.theme.tabular

private enum class MindfulPauseFilter {
    ALL,
    ACTIVE,
}

private val PAUSE_DURATION_OPTIONS = listOf(5, 10, 15)
private val DAILY_LIMIT_OPTIONS = listOf<Int?>(null, 15, 30, 45, 60, 90, 120)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MindfulPauseAppsScreen(
    uiState: LitePhoneUiState,
    onToggleMindfulPausePackage: (String) -> Unit,
    onSetMindfulPauseSeconds: (Int) -> Unit,
    onSetAppDailyLimitMinutes: (String, Int?) -> Unit,
    onToggleHardBlockOnLimit: (String) -> Unit,
    onRequestUsageAccess: () -> Unit,
    loadAppIcon: suspend (String, String?) -> Drawable?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(MindfulPauseFilter.ALL) }
    var limitTargetApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

    val pausedPackages = uiState.persisted.mindfulPausePackages
    val limitMap = uiState.persisted.appDailyLimitsMinutes
    val hardBlockPackages = uiState.persisted.hardBlockOnLimitPackages
    val pauseSeconds = uiState.persisted.mindfulPauseSeconds
    val activeCount = remember(uiState.installedApps, pausedPackages, limitMap) {
        uiState.installedApps.count { it.packageName in pausedPackages || it.packageName in limitMap }
    }

    val filteredApps = remember(uiState.installedApps, pausedPackages, limitMap, searchQuery, filter) {
        val trimmedQuery = searchQuery.trim()
        uiState.installedApps.filter { app ->
            val matchesFilter = when (filter) {
                MindfulPauseFilter.ALL -> true
                MindfulPauseFilter.ACTIVE ->
                    app.packageName in pausedPackages || app.packageName in limitMap
            }
            val matchesQuery = trimmedQuery.isEmpty() ||
                app.label.contains(trimmedQuery, ignoreCase = true) ||
                app.packageName.contains(trimmedQuery, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ExpressiveAppTopBar(
                title = "App limits & Pause",
                subtitle = if (activeCount == 0) {
                    "No rules configured"
                } else {
                    "$activeCount active · ${pauseSeconds}s breath"
                },
                navigationIcon = {
                    ExpressiveTopBarIconButton(
                        onClick = onBack,
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                    )
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        ExpressiveAdaptiveContainer(
            maxWidth = 840.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MdSpacing.md),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Rounded.HourglassBottom,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Outside focus sessions, toggle Mindful Pause for a calm breath or tap Limit to cap daily usage.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.height(MdSpacing.sm))
                        ExpressiveSegmentedSelector(
                            options = PAUSE_DURATION_OPTIONS,
                            selected = pauseSeconds,
                            onSelect = onSetMindfulPauseSeconds,
                            label = { "${it}s breath" },
                        )
                    }
                }

                if (!uiState.permissions.usageStatsGranted) {
                    Spacer(modifier = Modifier.height(MdSpacing.xs))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MdSpacing.md),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QueryStats,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Grant Usage Access so daily limits track screen time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            FilledTonalButton(
                                onClick = onRequestUsageAccess,
                                shape = PillShape,
                            ) {
                                Text("Grant", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(MdSpacing.sm))

                ExpressiveSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search installed apps",
                    modifier = Modifier.padding(horizontal = MdSpacing.md),
                )

                Spacer(modifier = Modifier.height(MdSpacing.xs))

                ExpressiveSegmentedSelector(
                    options = MindfulPauseFilter.entries,
                    selected = filter,
                    onSelect = { filter = it },
                    label = { item ->
                        when (item) {
                            MindfulPauseFilter.ALL -> "All (${uiState.installedApps.size})"
                            MindfulPauseFilter.ACTIVE -> "Active ($activeCount)"
                        }
                    },
                    modifier = Modifier.padding(horizontal = MdSpacing.md),
                )

                Spacer(modifier = Modifier.height(MdSpacing.xs))

                when {
                    uiState.isLoadingApps && uiState.installedApps.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(MdSpacing.xl),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            LinearWavyProgressIndicator(
                                modifier = Modifier.fillMaxWidth(0.65f),
                            )
                            Spacer(modifier = Modifier.height(MdSpacing.md))
                            Text(
                                text = "Loading installed apps...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    filteredApps.isEmpty() -> {
                        ExpressiveEmptyState(
                            icon = if (filter == MindfulPauseFilter.ACTIVE && activeCount == 0) {
                                Icons.Rounded.HourglassBottom
                            } else {
                                Icons.Rounded.SearchOff
                            },
                            title = if (filter == MindfulPauseFilter.ACTIVE && activeCount == 0) {
                                "No app limits or pauses yet"
                            } else {
                                "No matching apps"
                            },
                            subtitle = if (filter == MindfulPauseFilter.ACTIVE && activeCount == 0) {
                                "Switch to All to pick apps for Mindful Pause or daily time limits."
                            } else {
                                "Try a different app name or clear your search filter."
                            },
                            actionLabel = if (filter == MindfulPauseFilter.ACTIVE && activeCount == 0) {
                                "Browse all apps"
                            } else if (searchQuery.isNotBlank()) {
                                "Clear search"
                            } else {
                                null
                            },
                            onAction = {
                                if (filter == MindfulPauseFilter.ACTIVE && activeCount == 0) {
                                    filter = MindfulPauseFilter.ALL
                                } else {
                                    searchQuery = ""
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = MdSpacing.md, vertical = MdSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(MdSpacing.xxs),
                        ) {
                            itemsIndexed(
                                items = filteredApps,
                                key = { _, it -> it.packageName },
                            ) { index, app ->
                                val limitMinutes = limitMap[app.packageName]
                                val isHardBlock = app.packageName in hardBlockPackages
                                val todayMinutes = uiState.screenTime.usageMinutesFor(app.packageName)
                                MindfulPauseAppRow(
                                    index = index,
                                    count = filteredApps.size,
                                    app = app,
                                    isPaused = app.packageName in pausedPackages,
                                    limitMinutes = limitMinutes,
                                    isHardBlock = isHardBlock,
                                    todayMinutes = todayMinutes,
                                    showUsage = uiState.permissions.usageStatsGranted,
                                    loadAppIcon = loadAppIcon,
                                    onToggle = { onToggleMindfulPausePackage(app.packageName) },
                                    onOpenLimitDialog = { limitTargetApp = app },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    limitTargetApp?.let { target ->
        val currentLimit = limitMap[target.packageName]
        val isHardBlock = target.packageName in hardBlockPackages
        AppDailyLimitDialog(
            appLabel = target.label,
            currentLimitMinutes = currentLimit,
            isHardBlock = isHardBlock,
            onDismiss = { limitTargetApp = null },
            onSelectLimit = { minutes ->
                onSetAppDailyLimitMinutes(target.packageName, minutes)
            },
            onToggleHardBlock = {
                onToggleHardBlockOnLimit(target.packageName)
            },
        )
    }
}

@Composable
private fun MindfulPauseAppRow(
    index: Int,
    count: Int,
    app: InstalledAppInfo,
    isPaused: Boolean,
    limitMinutes: Int?,
    isHardBlock: Boolean,
    todayMinutes: Int,
    showUsage: Boolean,
    loadAppIcon: suspend (String, String?) -> Drawable?,
    onToggle: () -> Unit,
    onOpenLimitDialog: () -> Unit,
) {
    val shape = expressiveGroupItemShape(index, count)
    val interactionSource = remember { MutableInteractionSource() }
    val hasLimit = limitMinutes != null && limitMinutes > 0
    val containerColor = if (isPaused || hasLimit) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor = if (isPaused || hasLimit) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val secondaryColor = if (isPaused || hasLimit) {
        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val subtitleText = remember(app.packageName, limitMinutes, isHardBlock, todayMinutes, showUsage) {
        val parts = ArrayList<String>(3)
        if (showUsage && todayMinutes > 0) {
            parts.add("Today ${formatMinutesCompact(todayMinutes)}")
        }
        if (limitMinutes != null && limitMinutes > 0) {
            parts.add(
                if (isHardBlock) {
                    "Limit ${formatMinutesCompact(limitMinutes)} · Hard block"
                } else {
                    "Limit ${formatMinutesCompact(limitMinutes)}"
                },
            )
        }
        if (parts.isEmpty()) app.packageName else parts.joinToString(" · ")
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .springPressScale(interactionSource, pressedScale = 0.985f)
            .clip(shape)
            .toggleable(
                value = isPaused,
                interactionSource = interactionSource,
                indication = ripple(),
                role = Role.Switch,
                onValueChange = { onToggle() },
            ),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = MdSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonochromeAppIcon(
                packageName = app.packageName,
                label = app.label,
                loadAppIcon = { pkg -> loadAppIcon(pkg, app.activityName) },
                size = 42.dp,
                highlighted = isPaused || hasLimit,
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = secondaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                modifier = Modifier
                    .clip(PillShape)
                    .clickable(onClick = onOpenLimitDialog),
                shape = PillShape,
                color = if (hasLimit) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (hasLimit) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            ) {
                Text(
                    text = if (hasLimit && limitMinutes != null) formatMinutesCompact(limitMinutes) else "Limit",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Switch(
                checked = isPaused,
                onCheckedChange = null,
                thumbContent = if (isPaused) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(SwitchDefaults.IconSize),
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppDailyLimitDialog(
    appLabel: String,
    currentLimitMinutes: Int?,
    isHardBlock: Boolean,
    onDismiss: () -> Unit,
    onSelectLimit: (Int?) -> Unit,
    onToggleHardBlock: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Daily limit · $appLabel",
                style = MaterialTheme.typography.titleLargeEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Set a daily time budget. When reached, Lite Phone pauses or blocks the app until midnight.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DAILY_LIMIT_OPTIONS.forEach { option ->
                        FilterChip(
                            selected = currentLimitMinutes == option,
                            onClick = { onSelectLimit(option) },
                            shape = PillShape,
                            label = {
                                Text(
                                    text = if (option == null) "Off" else formatMinutesCompact(option),
                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                )
                            },
                        )
                    }
                }
                if (currentLimitMinutes != null && currentLimitMinutes > 0) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .toggleable(
                                value = isHardBlock,
                                role = Role.Switch,
                                onValueChange = { onToggleHardBlock() },
                            ),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Hard block when limit reached",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Block until midnight instead of +5 min pause override",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = isHardBlock,
                                onCheckedChange = null,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        },
    )
}
