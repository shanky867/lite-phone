package com.litephone.app.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import com.litephone.app.domain.model.CitySearchResult
import com.litephone.app.domain.model.ThemeMode
import com.litephone.app.ui.LitePhoneUiState
import com.litephone.app.ui.theme.PillShape
import com.litephone.app.ui.theme.tabular

private const val TOTAL_SETUP_STEPS = 4
private val SETUP_GOAL_OPTIONS = listOf(30, 60, 90, 120, 180, 240)
private val SETUP_PAUSE_SECONDS = listOf(5, 10, 15)

private enum class StepFourListTab {
    ALLOWED_IN_FOCUS,
    MINDFUL_PAUSE,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(
    uiState: LitePhoneUiState,
    onSetDefaultLauncher: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onOpenDndSettings: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRequestActivityRecognition: () -> Unit,
    onRequestCoarseLocation: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetUseDynamicColor: (Boolean) -> Unit,
    onSetShowHomeAppIcons: (Boolean) -> Unit,
    onSetShowWeatherInClock: (Boolean) -> Unit,
    onSetShowScreenTimeInClock: (Boolean) -> Unit,
    onSetShowStepsInClock: (Boolean) -> Unit,
    onSetShowBatteryInClock: (Boolean) -> Unit,
    onSetUseFahrenheit: (Boolean) -> Unit,
    onSearchCities: (String) -> Unit,
    onSelectWeatherCity: (CitySearchResult) -> Unit,
    onUseCurrentLocationWeather: () -> Unit,
    onTogglePinPackage: (String) -> Unit,
    onToggleAllowedPackage: (String) -> Unit,
    onToggleMindfulPausePackage: (String) -> Unit,
    onSetMindfulPauseSeconds: (Int) -> Unit,
    onSetDailyFocusGoalMinutes: (Int) -> Unit,
    onFinishSetup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var currentStep by rememberSaveable { mutableIntStateOf(0) }

    BackHandler(enabled = true) {
        if (currentStep > 0) {
            currentStep -= 1
        } else {
            onFinishSetup()
        }
    }

    val stepTitle = when (currentStep) {
        0 -> "Core permissions"
        1 -> "Home & clock glance"
        2 -> "Pin favorite apps"
        else -> "Focus & mindful habits"
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Lite Phone Setup",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "Step ${currentStep + 1} of $TOTAL_SETUP_STEPS · $stepTitle",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    TextButton(onClick = onFinishSetup) {
                        Text("Skip")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                ),
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (currentStep > 0) {
                        OutlinedButton(
                            onClick = { currentStep -= 1 },
                            shape = PillShape,
                            modifier = Modifier.heightIn(min = 50.dp),
                        ) {
                            Text("Back")
                        }
                    }

                    Button(
                        onClick = {
                            if (currentStep < TOTAL_SETUP_STEPS - 1) {
                                currentStep += 1
                            } else {
                                onFinishSetup()
                            }
                        },
                        shape = PillShape,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp),
                    ) {
                        Text(
                            text = if (currentStep < TOTAL_SETUP_STEPS - 1) {
                                "Continue"
                            } else {
                                "Finish setup"
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LinearProgressIndicator(
                progress = { (currentStep + 1).toFloat() / TOTAL_SETUP_STEPS.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(6.dp)
                    .clip(PillShape),
            )

            Spacer(modifier = Modifier.height(8.dp))

            when (currentStep) {
                0 -> SetupStepCorePermissions(
                    uiState = uiState,
                    onSetDefaultLauncher = onSetDefaultLauncher,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onOpenAppInfoSettings = onOpenAppInfoSettings,
                    onOpenDndSettings = onOpenDndSettings,
                    onRequestNotifications = onRequestNotifications,
                    onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                )

                1 -> SetupStepHomeAndGlance(
                    uiState = uiState,
                    onSetThemeMode = onSetThemeMode,
                    onSetUseDynamicColor = onSetUseDynamicColor,
                    onSetShowHomeAppIcons = onSetShowHomeAppIcons,
                    onSetShowWeatherInClock = onSetShowWeatherInClock,
                    onSetShowScreenTimeInClock = onSetShowScreenTimeInClock,
                    onSetShowStepsInClock = onSetShowStepsInClock,
                    onSetShowBatteryInClock = onSetShowBatteryInClock,
                    onSetUseFahrenheit = onSetUseFahrenheit,
                    onRequestUsageAccess = onRequestUsageAccess,
                    onRequestActivityRecognition = onRequestActivityRecognition,
                    onRequestCoarseLocation = onRequestCoarseLocation,
                    onSearchCities = onSearchCities,
                    onSelectWeatherCity = onSelectWeatherCity,
                    onUseCurrentLocationWeather = onUseCurrentLocationWeather,
                )

                2 -> SetupStepPinFavorites(
                    uiState = uiState,
                    onTogglePinPackage = onTogglePinPackage,
                )

                else -> SetupStepFocusAndMindful(
                    uiState = uiState,
                    onSetDailyFocusGoalMinutes = onSetDailyFocusGoalMinutes,
                    onSetMindfulPauseSeconds = onSetMindfulPauseSeconds,
                    onToggleAllowedPackage = onToggleAllowedPackage,
                    onToggleMindfulPausePackage = onToggleMindfulPausePackage,
                )
            }
        }
    }
}

@Composable
private fun SetupStepCorePermissions(
    uiState: LitePhoneUiState,
    onSetDefaultLauncher: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onOpenDndSettings: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
) {
    val permissions = uiState.permissions
    var showRestrictedGuide by rememberSaveable(permissions.accessibilityEnabled) {
        mutableStateOf(!permissions.accessibilityEnabled)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Set Lite Phone as your calm home launcher and turn on Focus Guard so distracting apps pause during sessions.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            SetupPermissionCard(
                icon = Icons.Rounded.Home,
                title = "Default Home Launcher",
                description = "Replaces your cluttered home screen with a minimal app list and swipe-left Focus page.",
                granted = permissions.isDefaultLauncher,
                actionLabel = if (permissions.isDefaultLauncher) "Change Home App" else "Set as Default Home",
                onAction = onSetDefaultLauncher,
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SetupCardHeaderRow(
                        icon = Icons.Rounded.Shield,
                        title = "Focus Guard (Accessibility)",
                        granted = permissions.accessibilityEnabled,
                        badge = if (permissions.accessibilityEnabled) "Active" else "Required",
                    )
                    Text(
                        text = "Detects foreground app launches locally so non-allowed apps pause during Lite Mode and Mindful Pause.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onOpenAccessibilitySettings,
                        shape = PillShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            if (permissions.accessibilityEnabled) {
                                "Accessibility Settings"
                            } else {
                                "Enable Focus Guard"
                            },
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showRestrictedGuide = !showRestrictedGuide },
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Greyed out on Android 13+?",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Icon(
                                    imageVector = if (showRestrictedGuide) {
                                        Icons.Rounded.ExpandLess
                                    } else {
                                        Icons.Rounded.ExpandMore
                                    },
                                    contentDescription = null,
                                )
                            }
                            AnimatedVisibility(visible = showRestrictedGuide) {
                                Column(modifier = Modifier.padding(top = 8.dp)) {
                                    Text(
                                        text = "1. Tap Open App Info → tap ⋮ in top-right → Allow restricted settings.\n2. Return to Accessibility and turn on Lite Phone Focus Guard.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    FilledTonalButton(
                                        onClick = onOpenAppInfoSettings,
                                        shape = PillShape,
                                    ) {
                                        Text("Open App Info")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            SetupPermissionCard(
                icon = Icons.Rounded.DoNotDisturbOn,
                title = "Do Not Disturb Access",
                description = "Silences notifications automatically during focus sessions while keeping calls & alarms audible.",
                granted = permissions.dndAccessGranted,
                actionLabel = if (permissions.dndAccessGranted) "DND Granted" else "Grant DND Access",
                onAction = onOpenDndSettings,
            )
        }

        item {
            SetupPermissionCard(
                icon = Icons.Rounded.Notifications,
                title = "Notifications & Exact Timer",
                description = "Shows the quiet focus countdown notification and finishes sessions on time.",
                granted = permissions.notificationsGranted && permissions.exactAlarmsGranted,
                actionLabel = when {
                    !permissions.notificationsGranted -> "Allow Notifications"
                    !permissions.exactAlarmsGranted -> "Allow Exact Alarms"
                    else -> "Granted"
                },
                onAction = {
                    if (!permissions.notificationsGranted) {
                        onRequestNotifications()
                    } else {
                        onOpenExactAlarmSettings()
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupStepHomeAndGlance(
    uiState: LitePhoneUiState,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetUseDynamicColor: (Boolean) -> Unit,
    onSetShowHomeAppIcons: (Boolean) -> Unit,
    onSetShowWeatherInClock: (Boolean) -> Unit,
    onSetShowScreenTimeInClock: (Boolean) -> Unit,
    onSetShowStepsInClock: (Boolean) -> Unit,
    onSetShowBatteryInClock: (Boolean) -> Unit,
    onSetUseFahrenheit: (Boolean) -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRequestActivityRecognition: () -> Unit,
    onRequestCoarseLocation: () -> Unit,
    onSearchCities: (String) -> Unit,
    onSelectWeatherCity: (CitySearchResult) -> Unit,
    onUseCurrentLocationWeather: () -> Unit,
) {
    val persisted = uiState.persisted
    val permissions = uiState.permissions
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    var cityQuery by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Customize your front screen appearance and what appears beneath the minimal clock.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            ThemeMode.SYSTEM to "System",
                            ThemeMode.LIGHT to "Light",
                            ThemeMode.DARK to "Dark",
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = persisted.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(label) },
                                shape = PillShape,
                            )
                        }
                    }

                    SetupToggleRow(
                        title = "Show app icons on home",
                        subtitle = "Off for pure text minimalism, on for subtle icons.",
                        checked = persisted.showHomeAppIcons,
                        onCheckedChange = onSetShowHomeAppIcons,
                    )

                    if (supportsDynamic) {
                        SetupToggleRow(
                            title = "Dynamic wallpaper colors",
                            subtitle = "Off uses the warm Botanical Calm palette.",
                            checked = persisted.useDynamicColor,
                            onCheckedChange = onSetUseDynamicColor,
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Clock glance metrics",
                        style = MaterialTheme.typography.titleMedium,
                    )

                    SetupToggleRow(
                        title = "Weather",
                        subtitle = persisted.weatherCache?.let { "Configured: ${it.locationName}" }
                            ?: "Show temperature & sky conditions under the clock.",
                        checked = persisted.showWeatherInClock,
                        onCheckedChange = onSetShowWeatherInClock,
                    )

                    if (persisted.showWeatherInClock) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    if (permissions.coarseLocationGranted) {
                                        onUseCurrentLocationWeather()
                                    } else {
                                        onRequestCoarseLocation()
                                    }
                                },
                                shape = PillShape,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MyLocation,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (permissions.coarseLocationGranted) {
                                        "Use location"
                                    } else {
                                        "Allow location"
                                    },
                                )
                            }
                            FilterChip(
                                selected = !persisted.useFahrenheit,
                                onClick = { onSetUseFahrenheit(false) },
                                label = { Text("°C") },
                            )
                            FilterChip(
                                selected = persisted.useFahrenheit,
                                onClick = { onSetUseFahrenheit(true) },
                                label = { Text("°F") },
                            )
                        }

                        OutlinedTextField(
                            value = cityQuery,
                            onValueChange = {
                                cityQuery = it
                                onSearchCities(it)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = PillShape,
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null)
                            },
                            placeholder = { Text("Or type a city name") },
                        )

                        if (uiState.citySearchResults.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                uiState.citySearchResults.take(4).forEach { city ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                onSelectWeatherCity(city)
                                                cityQuery = ""
                                            },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                    ) {
                                        Text(
                                            text = city.displayName,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    SetupToggleRow(
                        title = "Today's screen time",
                        subtitle = if (permissions.usageStatsGranted) {
                            "Usage Access granted"
                        } else {
                            "Requires Usage Access permission"
                        },
                        checked = persisted.showScreenTimeInClock,
                        onCheckedChange = onSetShowScreenTimeInClock,
                    )
                    if (persisted.showScreenTimeInClock && !permissions.usageStatsGranted) {
                        FilledTonalButton(
                            onClick = onRequestUsageAccess,
                            shape = PillShape,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QueryStats,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Allow Usage Access")
                        }
                    }

                    SetupToggleRow(
                        title = "Daily steps",
                        subtitle = when {
                            !uiState.hasStepSensor -> "Step sensor not available on this device"
                            permissions.activityRecognitionGranted -> "Activity permission granted"
                            else -> "Requires Physical Activity permission"
                        },
                        checked = persisted.showStepsInClock,
                        onCheckedChange = onSetShowStepsInClock,
                    )
                    if (
                        persisted.showStepsInClock &&
                        uiState.hasStepSensor &&
                        !permissions.activityRecognitionGranted
                    ) {
                        FilledTonalButton(
                            onClick = onRequestActivityRecognition,
                            shape = PillShape,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.DirectionsWalk,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Allow Activity Recognition")
                        }
                    }

                    SetupToggleRow(
                        title = "Battery percentage",
                        subtitle = "Shows current battery level & charging indicator.",
                        checked = persisted.showBatteryInClock,
                        onCheckedChange = onSetShowBatteryInClock,
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupStepPinFavorites(
    uiState: LitePhoneUiState,
    onTogglePinPackage: (String) -> Unit,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val pinnedSet = remember(uiState.persisted.pinnedPackages) {
        uiState.persisted.pinnedPackages.toSet()
    }
    val filteredApps = remember(uiState.allLauncherApps, searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            uiState.allLauncherApps
        } else {
            uiState.allLauncherApps.filter {
                it.label.contains(trimmed, ignoreCase = true) ||
                    it.packageName.contains(trimmed, ignoreCase = true)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Text(
            text = "Pick a few everyday apps to pin at the top of your front screen (${pinnedSet.size} pinned).",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp),
        )

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = PillShape,
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null)
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                    }
                }
            },
            placeholder = { Text("Search apps to pin") },
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            items(filteredApps, key = { it.packageName }) { app ->
                val isPinned = app.packageName in pinnedSet
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onTogglePinPackage(app.packageName) },
                    shape = RoundedCornerShape(18.dp),
                    color = if (isPinned) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = null,
                                tint = if (isPinned) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Switch(
                            checked = isPinned,
                            onCheckedChange = { onTogglePinPackage(app.packageName) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupStepFocusAndMindful(
    uiState: LitePhoneUiState,
    onSetDailyFocusGoalMinutes: (Int) -> Unit,
    onSetMindfulPauseSeconds: (Int) -> Unit,
    onToggleAllowedPackage: (String) -> Unit,
    onToggleMindfulPausePackage: (String) -> Unit,
) {
    var selectedTab by rememberSaveable { mutableStateOf(StepFourListTab.ALLOWED_IN_FOCUS) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val persisted = uiState.persisted

    val filteredApps = remember(uiState.installedApps, searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            uiState.installedApps
        } else {
            uiState.installedApps.filter {
                it.label.contains(trimmed, ignoreCase = true) ||
                    it.packageName.contains(trimmed, ignoreCase = true)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Daily focus goal",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SETUP_GOAL_OPTIONS.forEach { mins ->
                            FilterChip(
                                selected = persisted.dailyFocusGoalMinutes == mins,
                                onClick = { onSetDailyFocusGoalMinutes(mins) },
                                label = { Text(formatMinutesCompact(mins)) },
                            )
                        }
                    }
                }
            }
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = selectedTab == StepFourListTab.ALLOWED_IN_FOCUS,
                    onClick = { selectedTab = StepFourListTab.ALLOWED_IN_FOCUS },
                    label = { Text("Allowed in Focus (${persisted.allowedPackages.size})") },
                    shape = PillShape,
                )
                FilterChip(
                    selected = selectedTab == StepFourListTab.MINDFUL_PAUSE,
                    onClick = { selectedTab = StepFourListTab.MINDFUL_PAUSE },
                    label = { Text("Mindful Pause (${persisted.mindfulPausePackages.size})") },
                    shape = PillShape,
                )
            }
        }

        if (selectedTab == StepFourListTab.MINDFUL_PAUSE) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HourglassBottom,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Breathing pause delay:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SETUP_PAUSE_SECONDS.forEach { sec ->
                        FilterChip(
                            selected = persisted.mindfulPauseSeconds == sec,
                            onClick = { onSetMindfulPauseSeconds(sec) },
                            label = { Text("${sec}s") },
                        )
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = PillShape,
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                placeholder = {
                    Text(
                        if (selectedTab == StepFourListTab.ALLOWED_IN_FOCUS) {
                            "Search apps allowed during focus"
                        } else {
                            "Search distracting apps to pause"
                        },
                    )
                },
            )
        }

        items(filteredApps, key = { "${selectedTab.name}_${it.packageName}" }) { app ->
            val isChecked = if (selectedTab == StepFourListTab.ALLOWED_IN_FOCUS) {
                app.packageName in persisted.allowedPackages
            } else {
                app.packageName in persisted.mindfulPausePackages
            }
            val onToggle = {
                if (selectedTab == StepFourListTab.ALLOWED_IN_FOCUS) {
                    onToggleAllowedPackage(app.packageName)
                } else {
                    onToggleMindfulPausePackage(app.packageName)
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onToggle),
                shape = RoundedCornerShape(18.dp),
                color = if (isChecked) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = isChecked,
                        onCheckedChange = { onToggle() },
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupPermissionCard(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SetupCardHeaderRow(
                icon = icon,
                title = title,
                granted = granted,
                badge = if (granted) "Ready" else "Setup",
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (granted) {
                OutlinedButton(
                    onClick = onAction,
                    shape = PillShape,
                ) {
                    Text(actionLabel)
                }
            } else {
                FilledTonalButton(
                    onClick = onAction,
                    shape = PillShape,
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
private fun SetupCardHeaderRow(
    icon: ImageVector,
    title: String,
    granted: Boolean,
    badge: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Surface(
            shape = PillShape,
            color = if (granted) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (granted) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (granted) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                )
            }
        }
    }
}

@Composable
private fun SetupToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
