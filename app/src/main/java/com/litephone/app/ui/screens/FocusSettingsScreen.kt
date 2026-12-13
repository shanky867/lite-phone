package com.litephone.app.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.litephone.app.domain.model.ThemeMode
import com.litephone.app.ui.LitePhoneUiState
import com.litephone.app.ui.components.ExpressiveAdaptiveContainer
import com.litephone.app.ui.components.ExpressiveAppTopBar
import com.litephone.app.ui.components.ExpressiveGroupItem
import com.litephone.app.ui.components.ExpressiveSectionHeader
import com.litephone.app.ui.components.ExpressiveSettingSwitchRow
import com.litephone.app.ui.components.ExpressiveSettingValueRow
import com.litephone.app.ui.components.ExpressiveTopBarIconButton
import com.litephone.app.ui.theme.MdSpacing
import com.litephone.app.ui.theme.PillShape

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FocusSettingsScreen(
    uiState: LitePhoneUiState,
    onOpenAllowedApps: () -> Unit,
    onOpenAppLimits: () -> Unit,
    onOpenPermissions: () -> Unit,
    onSetAutoDndEnabled: (Boolean) -> Unit,
    onSetStrictLockModeDefault: (Boolean) -> Unit,
    onSetDailyFocusGoalMinutes: (Int) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetUseDynamicColor: (Boolean) -> Unit,
    countAppUse: Boolean = true,
    onSetCountAppUse: (Boolean) -> Unit = {},
    onSignOutPublik: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    var showDailyGoalDialog by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val persisted = uiState.persisted

    val limitsAndPausesCount = (persisted.mindfulPausePackages + persisted.appDailyLimitsMinutes.keys).size
    val permissionSummary = if (uiState.permissions.accessibilityEnabled) {
        "Focus Guard active"
    } else {
        "Setup needed"
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ExpressiveAppTopBar(
                title = "Settings",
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
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = MdSpacing.md, vertical = MdSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
            ) {
                item {
                    ExpressiveSectionHeader(title = "Focus Blocker")
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xxs)) {
                        ExpressiveSettingValueRow(
                            index = 0,
                            count = 5,
                            icon = Icons.Rounded.Apps,
                            title = "Allowed apps",
                            subtitle = "Apps accessible during active focus sessions",
                            value = "${persisted.allowedPackages.size} apps",
                            onClick = onOpenAllowedApps,
                        )
                        ExpressiveSettingValueRow(
                            index = 1,
                            count = 5,
                            icon = Icons.Rounded.HourglassBottom,
                            title = "App limits & Mindful Pause",
                            subtitle = "Daily time budgets and breathing prompts",
                            value = if (limitsAndPausesCount == 0) "None" else "$limitsAndPausesCount active",
                            onClick = onOpenAppLimits,
                        )
                        ExpressiveSettingSwitchRow(
                            index = 2,
                            count = 5,
                            icon = Icons.Rounded.DoNotDisturbOn,
                            title = "Auto Do Not Disturb",
                            subtitle = "Silence notifications during sessions and restore afterward",
                            checked = persisted.autoDndEnabled,
                            onCheckedChange = onSetAutoDndEnabled,
                        )
                        ExpressiveSettingSwitchRow(
                            index = 3,
                            count = 5,
                            icon = Icons.Rounded.Lock,
                            title = "Strict lock mode by default",
                            subtitle = "Disables Emergency Exit until the timer completes",
                            checked = persisted.strictLockModeDefault,
                            onCheckedChange = onSetStrictLockModeDefault,
                        )
                        ExpressiveSettingValueRow(
                            index = 4,
                            count = 5,
                            icon = Icons.Rounded.Flag,
                            title = "Daily focus goal",
                            subtitle = "Target focused minutes per day",
                            value = formatMinutesCompact(persisted.dailyFocusGoalMinutes),
                            onClick = { showDailyGoalDialog = true },
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(MdSpacing.xs))
                    ExpressiveSectionHeader(title = "Permissions")
                }

                item {
                    ExpressiveSettingValueRow(
                        index = 0,
                        count = 1,
                        icon = Icons.Rounded.Shield,
                        title = "Setup & permissions",
                        subtitle = "Focus Guard, Usage Access, DND, Notifications & Alarms",
                        value = permissionSummary,
                        onClick = onOpenPermissions,
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(MdSpacing.xs))
                    ExpressiveSectionHeader(title = "Appearance")
                }

                item {
                    val showDynamicToggle = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        persisted.themeMode != ThemeMode.AMOLED &&
                        persisted.themeMode != ThemeMode.E_INK
                    val appearanceCount = if (showDynamicToggle) 2 else 1

                    Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xxs)) {
                        ExpressiveGroupItem(
                            index = 0,
                            count = appearanceCount,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    androidx.compose.material3.Icon(
                                        imageVector = Icons.Rounded.Palette,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "Theme",
                                        style = MaterialTheme.typography.titleSmallEmphasized,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    ThemeMode.entries.forEach { mode ->
                                        FilterChip(
                                            selected = persisted.themeMode == mode,
                                            onClick = { onSetThemeMode(mode) },
                                            shape = PillShape,
                                            label = {
                                                Text(
                                                    text = when (mode) {
                                                        ThemeMode.SYSTEM -> "System"
                                                        ThemeMode.LIGHT -> "Light"
                                                        ThemeMode.DARK -> "Dark"
                                                        ThemeMode.AMOLED -> "AMOLED"
                                                        ThemeMode.E_INK -> "E-Ink"
                                                    },
                                                    style = MaterialTheme.typography.labelLarge,
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        if (showDynamicToggle) {
                            ExpressiveSettingSwitchRow(
                                index = 1,
                                count = appearanceCount,
                                icon = Icons.Rounded.ColorLens,
                                title = "Dynamic color",
                                subtitle = "Match system wallpaper palette (Android 12+)",
                                checked = persisted.useDynamicColor,
                                onCheckedChange = onSetUseDynamicColor,
                            )
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(MdSpacing.xs))
                    ExpressiveSectionHeader(title = "publik")
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xxs)) {
                        ExpressiveSettingSwitchRow(
                            index = 0,
                            count = 2,
                            icon = Icons.Rounded.Analytics,
                            title = "Count app use",
                            subtitle = "Send anonymous app-opened counts to publik",
                            checked = countAppUse,
                            onCheckedChange = onSetCountAppUse,
                        )
                        ExpressiveSettingValueRow(
                            index = 1,
                            count = 2,
                            icon = Icons.AutoMirrored.Rounded.Logout,
                            title = "Sign out of publik",
                            subtitle = "Clear this phone's publik sign-in",
                            value = "Sign out",
                            onClick = onSignOutPublik,
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(MdSpacing.md))
                }
            }
        }
    }

    if (showDailyGoalDialog) {
        SettingsDailyGoalDialog(
            initialGoalMinutes = persisted.dailyFocusGoalMinutes,
            onDismiss = { showDailyGoalDialog = false },
            onConfirm = { newGoal ->
                onSetDailyFocusGoalMinutes(newGoal)
                showDailyGoalDialog = false
            },
        )
    }
}
