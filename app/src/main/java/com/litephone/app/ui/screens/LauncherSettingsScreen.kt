package com.litephone.app.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.litephone.app.domain.model.DisplayAppInfo
import com.litephone.app.domain.model.HapticIntensity
import com.litephone.app.domain.model.HomeAlignment
import com.litephone.app.domain.model.LauncherFontStyle
import com.litephone.app.domain.model.ThemeMode
import com.litephone.app.ui.LitePhoneUiState
import com.litephone.app.ui.theme.PillShape
import com.litephone.app.ui.theme.tabular
import java.util.Locale
import kotlin.math.roundToInt

private val SETTINGS_GOAL_PRESETS = listOf(30, 60, 90, 120, 180, 240)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LauncherSettingsScreen(
    uiState: LitePhoneUiState,
    onBack: () -> Unit,
    onOpenSetup: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenAllowedApps: () -> Unit,
    onOpenMindfulPauseApps: () -> Unit,
    onSetDefaultLauncher: () -> Unit,
    onToggleAutoDnd: (Boolean) -> Unit,
    onSetDailyFocusGoalMinutes: (Int) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetUseDynamicColor: (Boolean) -> Unit,
    onSetShowHomeAppIcons: (Boolean) -> Unit,
    onSetAutoMatchWallpaper: (Boolean) -> Unit,
    onApplyMatchingWallpaperNow: () -> Unit,
    onSetShowWeatherInClock: (Boolean) -> Unit,
    onSetShowScreenTimeInClock: (Boolean) -> Unit,
    onSetShowStepsInClock: (Boolean) -> Unit,
    onSetShowBatteryInClock: (Boolean) -> Unit,
    onSetUseFahrenheit: (Boolean) -> Unit,
    onUnhidePackage: (String) -> Unit,
    onLaunchApp: (String, String?) -> Unit,
    onSetDoubleTapToLock: (Boolean) -> Unit = {},
    onSetSwipeDownNotifications: (Boolean) -> Unit = {},
    onSetNotificationDigestEnabled: (Boolean) -> Unit = {},
    onSetAutoDismissDigestNotifications: (Boolean) -> Unit = {},
    onSetFontStyle: (LauncherFontStyle) -> Unit = {},
    onSetFontScale: (Float) -> Unit = {},
    onSetFontWeightOffset: (Int) -> Unit = {},
    onSetHomeAlignment: (HomeAlignment) -> Unit = {},
    onSetHapticIntensity: (HapticIntensity) -> Unit = {},
    onSetNightDimWallpaperEnabled: (Boolean) -> Unit = {},
    onSetBatterySaverMinimalThresholdPercent: (Int) -> Unit = {},
    onSetLockScreenOverlayEnabled: (Boolean) -> Unit = {},
    onSetDailyIntentionEnabled: (Boolean) -> Unit = {},
    onToggleBedtimeMode: (Boolean) -> Unit = {},
    onSetBedtimeSchedule: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    onSetScreenTimeGoalMinutes: (Int) -> Unit = {},
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onOpenDefaultLauncherRecovery: () -> Unit = onSetDefaultLauncher,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val persisted = uiState.persisted
    val permissions = uiState.permissions
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    var showHiddenAppsSheet by rememberSaveable { mutableStateOf(false) }
    var showDailyGoalDialog by rememberSaveable { mutableStateOf(false) }
    var showPrivacyPledgeDialog by rememberSaveable { mutableStateOf(false) }

    val missingCorePermissions = !permissions.accessibilityEnabled ||
        !permissions.isDefaultLauncher ||
        !permissions.dndAccessGranted ||
        !permissions.notificationsGranted ||
        !permissions.exactAlarmsGranted

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                title = {
                    Text(
                        text = "Lite Phone settings",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                ),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!permissions.isDefaultLauncher) {
                item {
                    SettingsNavRowCard(
                        icon = Icons.Rounded.Home,
                        title = "Set as Default Home",
                        subtitle = "Make Lite Phone your everyday Niagara-style home screen",
                        badgeText = "Action",
                        onClick = onSetDefaultLauncher,
                    )
                }
            }

            item {
                SettingsSectionHeader("Focus & Mindful Habits")
            }

            item {
                SettingsNavRowCard(
                    icon = Icons.Rounded.Apps,
                    title = "Allowed apps in Lite Mode",
                    subtitle = if (uiState.allowedAppInfos.isEmpty()) {
                        "Calls & alarms only"
                    } else {
                        "${uiState.allowedAppInfos.size} apps allowed during focus"
                    },
                    onClick = onOpenAllowedApps,
                )
            }

            item {
                SettingsNavRowCard(
                    icon = Icons.Rounded.HourglassBottom,
                    title = "Mindful Pause apps",
                    subtitle = if (persisted.mindfulPausePackages.isEmpty()) {
                        "No apps selected · ${persisted.mindfulPauseSeconds}s breath"
                    } else {
                        "${persisted.mindfulPausePackages.size} apps · ${persisted.mindfulPauseSeconds}s breath before opening"
                    },
                    onClick = onOpenMindfulPauseApps,
                )
            }

            item {
                SettingsNavRowCard(
                    icon = Icons.Rounded.Flag,
                    title = "Daily focus goal",
                    subtitle = "${formatMinutesCompact(persisted.dailyFocusGoalMinutes)} target per day",
                    onClick = { showDailyGoalDialog = true },
                )
            }

            item {
                SettingsSwitchRowCard(
                    icon = Icons.Rounded.DoNotDisturbOn,
                    title = "Automatic Do Not Disturb",
                    subtitle = "Silence alerts during Lite Mode while keeping calls & alarms audible",
                    checked = persisted.autoDndEnabled,
                    onCheckedChange = onToggleAutoDnd,
                )
            }

            item {
                SettingsSectionHeader("Appearance & Wallpaper")
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Theme mode",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                ThemeMode.SYSTEM to "System",
                                ThemeMode.LIGHT to "Light",
                                ThemeMode.DARK to "Dark",
                                ThemeMode.AMOLED to "AMOLED",
                                ThemeMode.E_INK to "E-Ink",
                            ).forEach { (mode, label) ->
                                FilterChip(
                                    selected = persisted.themeMode == mode,
                                    onClick = { onSetThemeMode(mode) },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TextFields,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Typography & Sizing",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                LauncherFontStyle.SANS to "Sans",
                                LauncherFontStyle.SERIF to "Serif",
                                LauncherFontStyle.MONO to "Mono",
                            ).forEach { (style, label) ->
                                FilterChip(
                                    selected = persisted.fontStyle == style,
                                    onClick = { onSetFontStyle(style) },
                                    label = { Text(label) },
                                )
                            }
                        }
                        Text(
                            text = "Font scale · ${(persisted.fontScale * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(
                            value = persisted.fontScale,
                            onValueChange = onSetFontScale,
                            valueRange = 0.85f..1.25f,
                            steps = 7,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                -1 to "Light",
                                0 to "Regular",
                                1 to "Bold",
                            ).forEach { (offset, label) ->
                                FilterChip(
                                    selected = persisted.fontWeightOffset == offset,
                                    onClick = { onSetFontWeightOffset(offset) },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FormatAlignLeft,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Home clock alignment & Haptics",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                HomeAlignment.LEFT to "Left",
                                HomeAlignment.CENTER to "Center",
                                HomeAlignment.RIGHT to "Right",
                            ).forEach { (alignment, label) ->
                                FilterChip(
                                    selected = persisted.homeAlignment == alignment,
                                    onClick = { onSetHomeAlignment(alignment) },
                                    label = { Text(label) },
                                )
                            }
                        }
                        Text(
                            text = "Haptics",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                HapticIntensity.OFF to "Off",
                                HapticIntensity.LIGHT to "Light",
                                HapticIntensity.STRONG to "Strong",
                            ).forEach { (intensity, label) ->
                                FilterChip(
                                    selected = persisted.hapticIntensity == intensity,
                                    onClick = { onSetHapticIntensity(intensity) },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Wallpaper,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Column {
                                    Text(
                                        text = "Match wallpaper to launcher",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Automatically syncs a calm minimalist system wallpaper to your active theme.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Switch(
                                checked = persisted.autoMatchWallpaper,
                                onCheckedChange = onSetAutoMatchWallpaper,
                            )
                        }
                        FilledTonalButton(
                            onClick = onApplyMatchingWallpaperNow,
                            shape = PillShape,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Apply matching wallpaper now")
                        }
                    }
                }
            }

            item {
                SettingsSwitchRowCard(
                    icon = null,
                    title = "Auto-dim wallpaper at night",
                    subtitle = "Blend matching wallpaper darker between 21:00 and 06:00",
                    checked = persisted.nightDimWallpaperEnabled,
                    onCheckedChange = onSetNightDimWallpaperEnabled,
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BatterySaver,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Low-battery AMOLED minimal trigger",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = if (persisted.batterySaverMinimalThresholdPercent == 0) {
                                "Disabled"
                            } else {
                                "Switches to pure AMOLED when battery drops to <= ${persisted.batterySaverMinimalThresholdPercent}%"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(0, 10, 15, 20, 30).forEach { pct ->
                                FilterChip(
                                    selected = persisted.batterySaverMinimalThresholdPercent == pct,
                                    onClick = { onSetBatterySaverMinimalThresholdPercent(pct) },
                                    label = { Text(if (pct == 0) "Off" else "$pct%") },
                                )
                            }
                        }
                    }
                }
            }

            item {
                SettingsSwitchRowCard(
                    icon = Icons.Rounded.Apps,
                    title = "Show app icons on home",
                    subtitle = "Off for pure text minimalism, on for subtle icons in the Niagara list",
                    checked = persisted.showHomeAppIcons,
                    onCheckedChange = onSetShowHomeAppIcons,
                )
            }

            item {
                SettingsSwitchRowCard(
                    icon = Icons.Rounded.Palette,
                    title = if (persisted.useDynamicColor && supportsDynamic) {
                        "Dynamic Color"
                    } else {
                        "Botanical Calm Palette"
                    },
                    subtitle = if (supportsDynamic) {
                        "Use Android 12+ system colors, or turn off for warm linen & forest sage"
                    } else {
                        "Using warm linen & forest sage palette"
                    },
                    checked = persisted.useDynamicColor && supportsDynamic,
                    enabled = supportsDynamic,
                    onCheckedChange = onSetUseDynamicColor,
                )
            }

            item {
                SettingsSectionHeader("Clock Glance")
            }

            item {
                SettingsSwitchRowCard(
                    icon = null,
                    title = "Weather",
                    subtitle = "Show temperature & sky conditions under the clock",
                    checked = persisted.showWeatherInClock,
                    onCheckedChange = onSetShowWeatherInClock,
                )
            }

            if (persisted.showWeatherInClock) {
                item {
                    SettingsSwitchRowCard(
                        icon = null,
                        title = "Use Fahrenheit (°F)",
                        subtitle = "Switch temperature display between °C and °F",
                        checked = persisted.useFahrenheit,
                        onCheckedChange = onSetUseFahrenheit,
                    )
                }
            }

            item {
                SettingsSwitchRowCard(
                    icon = null,
                    title = "Today's screen time",
                    subtitle = "Show total daily foreground app time under the clock",
                    checked = persisted.showScreenTimeInClock,
                    onCheckedChange = onSetShowScreenTimeInClock,
                )
            }

            item {
                SettingsSwitchRowCard(
                    icon = null,
                    title = "Daily steps",
                    subtitle = if (uiState.hasStepSensor) {
                        "Show today's step count under the clock"
                    } else {
                        "Step counter sensor not detected on this device"
                    },
                    checked = persisted.showStepsInClock,
                    onCheckedChange = onSetShowStepsInClock,
                )
            }

            item {
                SettingsSwitchRowCard(
                    icon = null,
                    title = "Battery percentage",
                    subtitle = "Show battery level & charging indicator",
                    checked = persisted.showBatteryInClock,
                    onCheckedChange = onSetShowBatteryInClock,
                )
            }

            item {
                SettingsSectionHeader("Home Gestures & Notification Digest")
            }

            item {
                SettingsSwitchRowCard(
                    icon = null,
                    title = "Double-tap to lock screen",
                    subtitle = "Double-tap empty space on the home screen to lock immediately (uses Focus Guard)",
                    checked = persisted.doubleTapToLockEnabled,
                    onCheckedChange = onSetDoubleTapToLock,
                )
            }

            item {
                SettingsSwitchRowCard(
                    icon = null,
                    title = "Swipe down for notification shade",
                    subtitle = "Pull down from the top of the home screen list to expand the Android notification panel",
                    checked = persisted.swipeDownNotificationsEnabled,
                    onCheckedChange = onSetSwipeDownNotifications,
                )
            }

            item {
                SettingsSwitchRowCard(
                    icon = null,
                    title = "Calm Notification Digest",
                    subtitle = "Show inline notification previews under pinned apps and batch non-essential alerts into Digest",
                    checked = persisted.notificationDigestEnabled,
                    onCheckedChange = onSetNotificationDigestEnabled,
                )
            }

            if (persisted.notificationDigestEnabled) {
                item {
                    SettingsSwitchRowCard(
                        icon = null,
                        title = "Auto-silence non-essential shade alerts",
                        subtitle = "Automatically dismiss non-pinned app notifications from the status bar after capturing them in Digest",
                        checked = persisted.autoDismissDigestNotifications,
                        onCheckedChange = onSetAutoDismissDigestNotifications,
                    )
                }
            }

            item {
                SettingsSectionHeader("Wellbeing, Bedtime & Lock Screen")
            }

            item {
                SettingsSwitchRowCard(
                    icon = Icons.Rounded.Lock,
                    title = "Minimalist lock screen overlay",
                    subtitle = "Show calm clock, weather, media controls & digest when screen turns on",
                    checked = persisted.lockScreenOverlayEnabled,
                    onCheckedChange = onSetLockScreenOverlayEnabled,
                )
            }

            item {
                SettingsSwitchRowCard(
                    icon = Icons.Rounded.Flag,
                    title = "Daily intention banner",
                    subtitle = "Pin one short focus intention under the home screen clock",
                    checked = persisted.dailyIntentionEnabled,
                    onCheckedChange = onSetDailyIntentionEnabled,
                )
            }

            item {
                val scheduleText = String.format(
                    Locale.getDefault(),
                    "%02d:%02d – %02d:%02d",
                    persisted.bedtimeStartHour,
                    persisted.bedtimeStartMinute,
                    persisted.bedtimeEndHour,
                    persisted.bedtimeEndMinute,
                )
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bedtime,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Column {
                                    Text(
                                        text = "Bedtime mode",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Phone & Clock only · Window $scheduleText",
                                        style = MaterialTheme.typography.bodySmall.tabular(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = persisted.bedtimeModeEnabled,
                                onCheckedChange = onToggleBedtimeMode,
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                Triple("21:30–06:00", 21 to 30, 6 to 0),
                                Triple("22:00–07:00", 22 to 0, 7 to 0),
                                Triple("23:00–07:30", 23 to 0, 7 to 30),
                                Triple("00:00–08:00", 0 to 0, 8 to 0),
                            ).forEach { (label, start, end) ->
                                val selected = persisted.bedtimeStartHour == start.first &&
                                    persisted.bedtimeStartMinute == start.second &&
                                    persisted.bedtimeEndHour == end.first &&
                                    persisted.bedtimeEndMinute == end.second
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSetBedtimeSchedule(start.first, start.second, end.first, end.second) },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                }
            }

            item {
                SettingsSectionHeader("Home Apps & Setup")
            }

            item {
                SettingsNavRowCard(
                    icon = Icons.Rounded.Visibility,
                    title = "Hidden apps",
                    subtitle = if (uiState.hiddenApps.isEmpty()) {
                        "No hidden apps"
                    } else {
                        "${uiState.hiddenApps.size} hidden from home screen"
                    },
                    onClick = { showHiddenAppsSheet = true },
                )
            }

            item {
                SettingsNavRowCard(
                    icon = if (permissions.accessibilityEnabled) {
                        Icons.Rounded.VerifiedUser
                    } else {
                        Icons.Rounded.Shield
                    },
                    title = "Permissions & Focus Guard",
                    subtitle = if (missingCorePermissions) {
                        "Some permissions need attention"
                    } else {
                        "All core permissions active"
                    },
                    badgeText = if (missingCorePermissions) "Review" else null,
                    onClick = onOpenPermissions,
                )
            }

            item {
                SettingsNavRowCard(
                    icon = Icons.Rounded.Tune,
                    title = "Guided setup wizard",
                    subtitle = "Re-run the 4-step Lite Phone onboarding setup",
                    onClick = onOpenSetup,
                )
            }

            item {
                SettingsSectionHeader("Backup, Recovery & Privacy")
            }

            item {
                SettingsNavRowCard(
                    icon = Icons.Rounded.Upload,
                    title = "Export JSON backup",
                    subtitle = "Save pinned apps, focus settings, tasks, habits & RSS feeds to a file",
                    onClick = onExportBackup,
                )
            }

            item {
                SettingsNavRowCard(
                    icon = Icons.Rounded.Download,
                    title = "Import JSON backup",
                    subtitle = "Restore configuration from a Lite Phone JSON backup file",
                    onClick = onImportBackup,
                )
            }

            item {
                SettingsNavRowCard(
                    icon = Icons.Rounded.Home,
                    title = "Switch default home launcher",
                    subtitle = "Open Android Home app settings to switch back anytime",
                    onClick = onOpenDefaultLauncherRecovery,
                )
            }

            item {
                SettingsNavRowCard(
                    icon = Icons.Rounded.PrivacyTip,
                    title = "Privacy & offline-first pledge",
                    subtitle = "Zero telemetry, zero ads, 100% local data ownership",
                    onClick = { showPrivacyPledgeDialog = true },
                )
            }

            item {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (showPrivacyPledgeDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyPledgeDialog = false },
            title = { Text("Privacy & Offline-First Pledge") },
            text = {
                Text(
                    "• Zero analytics, zero ad SDKs, zero cloud accounts.\n" +
                        "• Tasks, Markdown notes, habits, countdowns, awareness history, and backups stay strictly on your device.\n" +
                        "• Network is used only when you refresh Open-Meteo Weather or RSS/Atom feeds you subscribed to.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyPledgeDialog = false }) {
                    Text("Got it")
                }
            },
        )
    }

    if (showHiddenAppsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showHiddenAppsSheet = false },
            sheetState = sheetState,
        ) {
            SettingsHiddenAppsSheet(
                hiddenApps = uiState.hiddenApps,
                onUnhidePackage = onUnhidePackage,
                onLaunchApp = { pkg, _ ->
                    showHiddenAppsSheet = false
                    onLaunchApp(pkg, null)
                },
            )
        }
    }

    if (showDailyGoalDialog) {
        SettingsDailyGoalDialog(
            initialGoalMinutes = persisted.dailyFocusGoalMinutes,
            onDismiss = { showDailyGoalDialog = false },
            onConfirm = { mins ->
                onSetDailyFocusGoalMinutes(mins)
                showDailyGoalDialog = false
            },
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
    )
}

@Composable
private fun SettingsNavRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String? = null,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (badgeText != null) {
                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.padding(end = 6.dp),
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsSwitchRowCard(
    icon: ImageVector?,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = onCheckedChange,
            )
        }
    }
}

@Composable
private fun SettingsHiddenAppsSheet(
    hiddenApps: List<DisplayAppInfo>,
    onUnhidePackage: (String) -> Unit,
    onLaunchApp: (String, String?) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Hidden apps",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        if (hiddenApps.isEmpty()) {
            Text(
                text = "Long-press any app on the home screen to hide it here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(hiddenApps, key = { it.packageName }) { app ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onLaunchApp(app.packageName, app.activityName) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.displayLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            TextButton(onClick = { onUnhidePackage(app.packageName) }) {
                                Text("Unhide")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsDailyGoalDialog(
    initialGoalMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var goalMinutes by remember { mutableIntStateOf(initialGoalMinutes.coerceIn(15, 720)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Daily focus goal") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SETTINGS_GOAL_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = goalMinutes == preset,
                            onClick = { goalMinutes = preset },
                            label = { Text(formatMinutesCompact(preset)) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalIconButton(
                        onClick = { goalMinutes = (goalMinutes - 15).coerceAtLeast(15) },
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease goal")
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(
                        text = formatMinutesCompact(goalMinutes),
                        style = MaterialTheme.typography.headlineSmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    FilledTonalIconButton(
                        onClick = { goalMinutes = (goalMinutes + 15).coerceAtMost(720) },
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase goal")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(goalMinutes) }) {
                Text("Save goal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
