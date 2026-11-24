package com.litephone.app

import android.Manifest
import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.litephone.app.domain.BlockingPolicyEngine
import com.litephone.app.domain.model.ThemeMode
import com.litephone.app.phone.DialerActivity
import com.litephone.app.system.LitePhoneAccessibilityService
import com.litephone.app.ui.LitePhoneViewModel
import com.litephone.app.ui.screens.AllowedAppsScreen
import com.litephone.app.ui.screens.EmergencyExitScreen
import com.litephone.app.ui.screens.FocusHubScreen
import com.litephone.app.ui.screens.HomeScreen
import com.litephone.app.ui.screens.LauncherSettingsScreen
import com.litephone.app.ui.screens.MindfulPauseAppsScreen
import com.litephone.app.ui.screens.MindfulPauseScreen
import com.litephone.app.ui.screens.PermissionsScreen
import com.litephone.app.ui.screens.SessionSummaryScreen
import com.litephone.app.ui.screens.SetupScreen
import com.litephone.app.ui.theme.LitePhoneTheme
import com.litephone.app.ui.theme.expressiveScreenTransition
import java.time.Instant
import java.time.ZoneId

private enum class SetupDestination {
    HOME,
    SETTINGS,
    SETUP,
    ALLOWED_APPS,
    MINDFUL_PAUSE_APPS,
    PERMISSIONS,
}

class MainActivity : ComponentActivity() {

    private val homeIntentSignal = mutableIntStateOf(0)
    private val mindfulPauseIntentPackage = mutableStateOf<String?>(null)
    private val mindfulPauseIsDailyLimit = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeExtraMindfulPause(intent)

        val container = (application as LitePhoneApplication).container

        setContent {
            val viewModel: LitePhoneViewModel = viewModel(
                factory = LitePhoneViewModel.provideFactory(container),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            var setupDestination by rememberSaveable { mutableStateOf(SetupDestination.HOME) }
            var returnToSettingsOnSubscreenBack by rememberSaveable { mutableStateOf(false) }
            var hasAutoTriggeredSetup by rememberSaveable { mutableStateOf(false) }
            var showEmergencyExit by rememberSaveable { mutableStateOf(false) }
            var hasRequestedNotifications by rememberSaveable { mutableStateOf(false) }
            var hasRequestedActivityRecognition by rememberSaveable { mutableStateOf(false) }
            var hasRequestedCoarseLocation by rememberSaveable { mutableStateOf(false) }
            var hasRequestedCalendar by rememberSaveable { mutableStateOf(false) }
            var hasRequestedSms by rememberSaveable { mutableStateOf(false) }

            val pendingMindfulPause by mindfulPauseIntentPackage

            LaunchedEffect(uiState.isStateLoaded, uiState.persisted.hasCompletedSetup) {
                if (uiState.isStateLoaded && !uiState.persisted.hasCompletedSetup && !hasAutoTriggeredSetup) {
                    hasAutoTriggeredSetup = true
                    setupDestination = SetupDestination.SETUP
                }
            }

            val currentHomeSignal by homeIntentSignal
            LaunchedEffect(currentHomeSignal) {
                if (currentHomeSignal > 0) {
                    if (setupDestination != SetupDestination.SETUP) {
                        setupDestination = SetupDestination.HOME
                        returnToSettingsOnSubscreenBack = false
                    }
                    showEmergencyExit = false
                }
            }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { granted ->
                viewModel.refreshPermissions()
                if (!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val showRationale = ActivityCompat.shouldShowRequestPermissionRationale(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS,
                    )
                    if (!showRationale && hasRequestedNotifications) {
                        launchIntentWithFallback(
                            primary = viewModel.createNotificationSettingsIntent(),
                            fallback = viewModel.createAppDetailsSettingsIntent(),
                        )
                    }
                }
            }

            val activityRecognitionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { granted ->
                viewModel.refreshPermissions()
                if (!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val showRationale = ActivityCompat.shouldShowRequestPermissionRationale(
                        this@MainActivity,
                        Manifest.permission.ACTIVITY_RECOGNITION,
                    )
                    if (!showRationale && hasRequestedActivityRecognition) {
                        launchSafeIntent(viewModel.createAppDetailsSettingsIntent())
                    }
                }
            }

            val coarseLocationLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { granted ->
                viewModel.refreshPermissions()
                if (granted) {
                    viewModel.useCurrentLocationForWeather()
                } else {
                    val showRationale = ActivityCompat.shouldShowRequestPermissionRationale(
                        this@MainActivity,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    )
                    if (!showRationale && hasRequestedCoarseLocation) {
                        launchSafeIntent(viewModel.createAppDetailsSettingsIntent())
                    }
                }
            }

            val defaultLauncherRoleLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult(),
            ) {
                viewModel.refreshPermissions()
            }

            val uninstallAppLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult(),
            ) {
                viewModel.refreshInstalledApps()
            }

            val calendarPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { granted ->
                viewModel.refreshPermissions()
                viewModel.refreshCalendarAndMediaAndOtps()
                if (!granted) {
                    val showRationale = ActivityCompat.shouldShowRequestPermissionRationale(
                        this@MainActivity,
                        Manifest.permission.READ_CALENDAR,
                    )
                    if (!showRationale && hasRequestedCalendar) {
                        launchSafeIntent(viewModel.createAppDetailsSettingsIntent())
                    }
                }
            }

            val smsPermissionsLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions(),
            ) {
                viewModel.refreshPermissions()
                viewModel.refreshCalendarAndMediaAndOtps()
                val readGranted = ContextCompat.checkSelfPermission(
                    this@MainActivity,
                    Manifest.permission.READ_SMS,
                ) == PackageManager.PERMISSION_GRANTED
                if (!readGranted) {
                    val showRationale = ActivityCompat.shouldShowRequestPermissionRationale(
                        this@MainActivity,
                        Manifest.permission.READ_SMS,
                    )
                    if (!showRationale && hasRequestedSms) {
                        launchSafeIntent(viewModel.createAppDetailsSettingsIntent())
                    }
                }
            }

            val exportBackupLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/json"),
            ) { uri ->
                if (uri != null) {
                    val result = runCatching {
                        val jsonText = viewModel.exportSettingsJson()
                        contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                            writer.write(jsonText)
                        } ?: error("Unable to open output stream")
                    }
                    Toast.makeText(
                        this@MainActivity,
                        if (result.isSuccess) "Backup exported" else "Export failed",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }

            val importBackupLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument(),
            ) { uri ->
                if (uri != null) {
                    val rawJson = runCatching {
                        contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                    if (rawJson.isNullOrBlank()) {
                        Toast.makeText(this@MainActivity, "Unable to read backup file", Toast.LENGTH_SHORT).show()
                    } else {
                        viewModel.importSettingsJson(rawJson) { success ->
                            Toast.makeText(
                                this@MainActivity,
                                if (success) "Backup imported" else "Invalid backup JSON",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                }
            }

            fun requestSetDefaultLauncher() {
                val roleIntent = viewModel.createRequestDefaultLauncherIntent()
                if (roleIntent != null) {
                    val launched = runCatching {
                        defaultLauncherRoleLauncher.launch(roleIntent)
                    }.isSuccess
                    if (!launched) {
                        launchIntentWithFallback(
                            primary = viewModel.createHomeSettingsIntent(),
                            fallback = viewModel.createAppDetailsSettingsIntent(),
                        )
                    }
                } else {
                    launchIntentWithFallback(
                        primary = viewModel.createHomeSettingsIntent(),
                        fallback = viewModel.createAppDetailsSettingsIntent(),
                    )
                }
            }

            fun requestActivityRecognitionPermission() {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    viewModel.refreshPermissions()
                    return
                }
                val granted = ContextCompat.checkSelfPermission(
                    this@MainActivity,
                    Manifest.permission.ACTIVITY_RECOGNITION,
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    viewModel.refreshPermissions()
                    return
                }
                val canPrompt = !hasRequestedActivityRecognition ||
                    ActivityCompat.shouldShowRequestPermissionRationale(
                        this@MainActivity,
                        Manifest.permission.ACTIVITY_RECOGNITION,
                    )
                if (canPrompt) {
                    hasRequestedActivityRecognition = true
                    activityRecognitionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                } else {
                    launchSafeIntent(viewModel.createAppDetailsSettingsIntent())
                }
            }

            fun requestCoarseLocationPermission() {
                val granted = ContextCompat.checkSelfPermission(
                    this@MainActivity,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    viewModel.refreshPermissions()
                    viewModel.useCurrentLocationForWeather()
                    return
                }
                val canPrompt = !hasRequestedCoarseLocation ||
                    ActivityCompat.shouldShowRequestPermissionRationale(
                        this@MainActivity,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    )
                if (canPrompt) {
                    hasRequestedCoarseLocation = true
                    coarseLocationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                } else {
                    launchSafeIntent(viewModel.createAppDetailsSettingsIntent())
                }
            }

            fun openUsageAccessSettings() {
                launchIntentWithFallback(
                    primary = viewModel.createUsageAccessSettingsIntent(),
                    fallback = viewModel.createAppDetailsSettingsIntent(),
                )
            }

            fun requestCalendarPermission() {
                val granted = ContextCompat.checkSelfPermission(
                    this@MainActivity,
                    Manifest.permission.READ_CALENDAR,
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    viewModel.refreshPermissions()
                    viewModel.refreshCalendarAndMediaAndOtps()
                    return
                }
                val canPrompt = !hasRequestedCalendar ||
                    ActivityCompat.shouldShowRequestPermissionRationale(
                        this@MainActivity,
                        Manifest.permission.READ_CALENDAR,
                    )
                if (canPrompt) {
                    hasRequestedCalendar = true
                    calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                } else {
                    launchSafeIntent(viewModel.createAppDetailsSettingsIntent())
                }
            }

            fun requestSmsPermissions() {
                val readGranted = ContextCompat.checkSelfPermission(
                    this@MainActivity,
                    Manifest.permission.READ_SMS,
                ) == PackageManager.PERMISSION_GRANTED
                if (readGranted) {
                    viewModel.refreshPermissions()
                    viewModel.refreshCalendarAndMediaAndOtps()
                    return
                }
                val canPrompt = !hasRequestedSms ||
                    ActivityCompat.shouldShowRequestPermissionRationale(
                        this@MainActivity,
                        Manifest.permission.READ_SMS,
                    )
                if (canPrompt) {
                    hasRequestedSms = true
                    smsPermissionsLauncher.launch(
                        arrayOf(Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS),
                    )
                } else {
                    launchSafeIntent(viewModel.createAppDetailsSettingsIntent())
                }
            }

            fun requestNotificationsPermission() {
                val needsRuntimeRequest =
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) != PackageManager.PERMISSION_GRANTED
                if (needsRuntimeRequest) {
                    val canPrompt = !hasRequestedNotifications ||
                        ActivityCompat.shouldShowRequestPermissionRationale(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS,
                        )
                    if (canPrompt) {
                        hasRequestedNotifications = true
                        notificationPermissionLauncher.launch(
                            Manifest.permission.POST_NOTIFICATIONS,
                        )
                    } else {
                        launchIntentWithFallback(
                            primary = viewModel.createNotificationSettingsIntent(),
                            fallback = viewModel.createAppDetailsSettingsIntent(),
                        )
                    }
                } else {
                    launchIntentWithFallback(
                        primary = viewModel.createNotificationSettingsIntent(),
                        fallback = viewModel.createAppDetailsSettingsIntent(),
                    )
                }
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            val hasActiveSession by rememberUpdatedState(uiState.persisted.activeSession != null)

            DisposableEffect(lifecycleOwner, viewModel) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        viewModel.reconcileSessionState()
                        viewModel.refreshPermissions()
                        if (!hasActiveSession) {
                            viewModel.refreshInstalledApps()
                            viewModel.refreshScreenTime()
                            viewModel.refreshWeatherIfStale()
                            viewModel.refreshCalendarAndMediaAndOtps()
                            viewModel.refreshNotes()
                        }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            DisposableEffect(this@MainActivity) {
                val packageReceiver = object : BroadcastReceiver() {
                    override fun onReceive(context: Context?, intent: Intent?) {
                        viewModel.refreshInstalledApps()
                    }
                }
                val packageFilter = IntentFilter().apply {
                    addAction(Intent.ACTION_PACKAGE_ADDED)
                    addAction(Intent.ACTION_PACKAGE_REMOVED)
                    addAction(Intent.ACTION_PACKAGE_REPLACED)
                    addDataScheme("package")
                }
                ContextCompat.registerReceiver(
                    this@MainActivity,
                    packageReceiver,
                    packageFilter,
                    ContextCompat.RECEIVER_EXPORTED,
                )
                onDispose {
                    runCatching { unregisterReceiver(packageReceiver) }
                }
            }

            DisposableEffect(this@MainActivity) {
                val batteryReceiver = object : BroadcastReceiver() {
                    override fun onReceive(context: Context?, intent: Intent?) {
                        updateBatteryFromIntent(intent, viewModel)
                    }
                }
                val batteryFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
                val sticky = ContextCompat.registerReceiver(
                    this@MainActivity,
                    batteryReceiver,
                    batteryFilter,
                    ContextCompat.RECEIVER_NOT_EXPORTED,
                )
                updateBatteryFromIntent(sticky, viewModel)
                onDispose {
                    runCatching { unregisterReceiver(batteryReceiver) }
                }
            }

            val shouldListenSteps = uiState.hasStepSensor &&
                uiState.permissions.activityRecognitionGranted &&
                uiState.persisted.showStepsInClock &&
                !hasActiveSession

            DisposableEffect(shouldListenSteps) {
                if (shouldListenSteps) {
                    val unregister = container.stepCounterTracker.register { totalSteps ->
                        viewModel.onStepSensorReading(totalSteps)
                    }
                    onDispose {
                        unregister()
                    }
                } else {
                    onDispose {}
                }
            }

            val activeSession = uiState.persisted.activeSession
            val pendingSummary = uiState.persisted.pendingSummary

            LaunchedEffect(activeSession?.id) {
                if (activeSession != null) {
                    setupDestination = SetupDestination.HOME
                    returnToSettingsOnSubscreenBack = false
                    mindfulPauseIntentPackage.value = null
                } else {
                    showEmergencyExit = false
                }
            }

            val launchDialer: () -> Unit = {
                launchAppWithAnimation(Intent(this@MainActivity, DialerActivity::class.java))
            }

            val launchAppWithMindfulCheck: (String, String?) -> Unit = { packageName, activityName ->
                val stateSnapshot = uiState.persisted
                val hasPass = viewModel.hasMindfulPausePass(packageName)
                val todayUsage = uiState.screenTime.usageMinutesFor(packageName)
                val limitMinutes = stateSnapshot.appDailyLimitsMinutes[packageName]
                val isOverDailyLimit = stateSnapshot.activeSession == null &&
                    limitMinutes != null &&
                    limitMinutes > 0 &&
                    todayUsage >= limitMinutes &&
                    !BlockingPolicyEngine.isGuardedPackage(packageName)

                when {
                    isOverDailyLimit && packageName in stateSnapshot.hardBlockOnLimitPackages -> {
                        val blockedIntent = Intent(this@MainActivity, BlockedAppActivity::class.java).apply {
                            putExtra(BlockedAppActivity.EXTRA_BLOCKED_PACKAGE, packageName)
                            putExtra(BlockedAppActivity.EXTRA_IS_SETTINGS_GUARD, false)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        }
                        launchSafeIntent(blockedIntent)
                    }
                    isOverDailyLimit && !hasPass -> {
                        mindfulPauseIsDailyLimit.value = true
                        mindfulPauseIntentPackage.value = packageName
                    }
                    stateSnapshot.activeSession == null &&
                        packageName in stateSnapshot.mindfulPausePackages &&
                        !BlockingPolicyEngine.isGuardedPackage(packageName) &&
                        !hasPass -> {
                        mindfulPauseIsDailyLimit.value = false
                        mindfulPauseIntentPackage.value = packageName
                    }
                    else -> {
                        launchAppWithAnimation(viewModel.getLaunchIntent(packageName))
                    }
                }
            }

            val systemDark = isSystemInDarkTheme()
            val forceMinimalTheme = uiState.isLowBatteryMinimal || uiState.persisted.bedtimeModeEnabled
            val effectiveThemeMode = if (forceMinimalTheme) ThemeMode.AMOLED else uiState.persisted.themeMode
            val isDarkEffective = when (effectiveThemeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT, ThemeMode.E_INK -> false
                ThemeMode.DARK, ThemeMode.AMOLED -> true
            }
            val isNightHour = remember(uiState.nowEpochMs / 60_000L) {
                val hour = Instant.ofEpochMilli(uiState.nowEpochMs)
                    .atZone(ZoneId.systemDefault())
                    .hour
                hour >= 21 || hour < 6
            }
            val shouldDimWallpaper = uiState.persisted.nightDimWallpaperEnabled && isNightHour

            LitePhoneTheme(
                themeMode = uiState.persisted.themeMode,
                useDynamicColor = uiState.persisted.useDynamicColor,
                fontStyle = uiState.persisted.fontStyle,
                fontScale = uiState.persisted.fontScale,
                fontWeightOffset = uiState.persisted.fontWeightOffset,
                isLowBatteryMinimal = forceMinimalTheme,
            ) {
                val bgArgb = MaterialTheme.colorScheme.background.toArgb()
                val surfaceLowArgb = MaterialTheme.colorScheme.surfaceContainerLow.toArgb()
                val primaryArgb = MaterialTheme.colorScheme.primary.toArgb()
                val motionScheme = MaterialTheme.motionScheme

                LaunchedEffect(
                    uiState.isStateLoaded,
                    uiState.persisted.autoMatchWallpaper,
                    bgArgb,
                    surfaceLowArgb,
                    primaryArgb,
                    isDarkEffective,
                    shouldDimWallpaper,
                ) {
                    if (uiState.isStateLoaded && uiState.persisted.autoMatchWallpaper) {
                        viewModel.applyMatchingWallpaper(
                            backgroundColorArgb = bgArgb,
                            surfaceContainerArgb = surfaceLowArgb,
                            primaryAccentArgb = primaryArgb,
                            isDark = isDarkEffective,
                            dimAtNight = shouldDimWallpaper,
                            force = false,
                        )
                    }
                }

                LitePhoneRootContent(
                    activeSessionPresent = activeSession != null,
                    pendingSummaryPresent = pendingSummary != null,
                    mindfulPausePackage = pendingMindfulPause,
                    setupDestination = setupDestination,
                    focusContent = {
                        AnimatedContent(
                            targetState = showEmergencyExit,
                            transitionSpec = { expressiveScreenTransition(motionScheme) },
                            label = "focusOverlayTransition",
                        ) { inEmergencyExit ->
                            if (inEmergencyExit) {
                                EmergencyExitScreen(
                                    remainingMs = uiState.remainingMs,
                                    onBackToFocus = { showEmergencyExit = false },
                                    onConfirmEmergencyExit = {
                                        showEmergencyExit = false
                                        viewModel.confirmEmergencyExit()
                                    },
                                )
                            } else {
                                FocusHubScreen(
                                    uiState = uiState,
                                    onLaunchApp = { packageName, activityName ->
                                        launchAppWithAnimation(viewModel.getLaunchIntent(packageName, activityName))
                                    },
                                    onLaunchDialer = launchDialer,
                                    onExtendFifteenMinutes = { viewModel.extendSession() },
                                    onOpenEmergencyExit = { showEmergencyExit = true },
                                )
                            }
                        }
                    },
                    summaryContent = {
                        if (pendingSummary != null) {
                            SessionSummaryScreen(
                                summary = pendingSummary,
                                currentStreakDays = uiState.insights.currentStreakDays,
                                onDone = viewModel::dismissPendingSummary,
                            )
                        }
                    },
                    mindfulPauseContent = { pkg ->
                        val isDailyLimit by mindfulPauseIsDailyLimit
                        MindfulPauseScreen(
                            appLabel = viewModel.getDisplayAppLabel(pkg),
                            pauseSeconds = uiState.persisted.mindfulPauseSeconds,
                            isDailyLimitReached = isDailyLimit,
                            todayUsageMinutes = uiState.screenTime.usageMinutesFor(pkg),
                            dailyLimitMinutes = uiState.persisted.appDailyLimitsMinutes[pkg],
                            onStayHere = {
                                mindfulPauseIntentPackage.value = null
                                mindfulPauseIsDailyLimit.value = false
                            },
                            onProceedToApp = {
                                viewModel.grantMindfulPausePass(pkg)
                                mindfulPauseIntentPackage.value = null
                                mindfulPauseIsDailyLimit.value = false
                                launchAppWithAnimation(viewModel.getLaunchIntent(pkg))
                            },
                        )
                    },
                    setupContent = { destination ->
                        when (destination) {
                            SetupDestination.HOME -> HomeScreen(
                                uiState = uiState,
                                onStartDurationSession = viewModel::startDurationSession,
                                onStartUntilTimeSession = viewModel::startUntilTimeSession,
                                onToggleAutoDnd = viewModel::setAutoDndEnabled,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetUseDynamicColor = viewModel::setUseDynamicColor,
                                onOpenAllowedApps = {
                                    viewModel.refreshInstalledApps()
                                    returnToSettingsOnSubscreenBack = false
                                    setupDestination = SetupDestination.ALLOWED_APPS
                                },
                                onOpenPermissions = {
                                    viewModel.refreshPermissions()
                                    returnToSettingsOnSubscreenBack = false
                                    setupDestination = SetupDestination.PERMISSIONS
                                },
                                onOpenSetup = {
                                    viewModel.refreshPermissions()
                                    viewModel.refreshInstalledApps()
                                    returnToSettingsOnSubscreenBack = false
                                    setupDestination = SetupDestination.SETUP
                                },
                                onOpenSettings = {
                                    viewModel.refreshPermissions()
                                    viewModel.refreshInstalledApps()
                                    setupDestination = SetupDestination.SETTINGS
                                },
                                onLaunchDialer = launchDialer,
                                onSetDefaultLauncher = { requestSetDefaultLauncher() },
                                loadAppIcon = viewModel::loadAppIcon,
                                onLaunchApp = launchAppWithMindfulCheck,
                                onOpenClock = {
                                    launchSafeIntent(viewModel.getDefaultClockLaunchIntent())
                                },
                                onOpenCalendar = {
                                    launchSafeIntent(viewModel.getDefaultCalendarLaunchIntent())
                                },
                                onOpenMindfulPauseApps = {
                                    viewModel.refreshInstalledApps()
                                    returnToSettingsOnSubscreenBack = false
                                    setupDestination = SetupDestination.MINDFUL_PAUSE_APPS
                                },
                                onSetShowHomeAppIcons = viewModel::setShowHomeAppIcons,
                                onTogglePinPackage = viewModel::togglePinnedPackage,
                                onHidePackage = viewModel::hidePackage,
                                onUnhidePackage = viewModel::unhidePackage,
                                onRenamePackage = viewModel::renamePackage,
                                onToggleAllowedPackage = viewModel::toggleAllowedPackage,
                                onToggleMindfulPausePackage = viewModel::toggleMindfulPausePackage,
                                onOpenAppInfo = { pkg ->
                                    launchSafeIntent(viewModel.createAppDetailsIntent(pkg))
                                },
                                onUninstallApp = { pkg ->
                                    val uninstallIntent = viewModel.createUninstallIntent(pkg)
                                    val launched = runCatching {
                                        uninstallAppLauncher.launch(uninstallIntent)
                                    }.isSuccess
                                    if (!launched) {
                                        launchSafeIntent(
                                            uninstallIntent.apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            },
                                        )
                                    }
                                },
                                onSetDailyFocusGoalMinutes = viewModel::setDailyFocusGoalMinutes,
                                onSetShowWeatherInClock = viewModel::setShowWeatherInClock,
                                onSetShowScreenTimeInClock = viewModel::setShowScreenTimeInClock,
                                onSetShowStepsInClock = viewModel::setShowStepsInClock,
                                onSetShowBatteryInClock = viewModel::setShowBatteryInClock,
                                onSetUseFahrenheit = viewModel::setUseFahrenheit,
                                onRequestUsageAccess = { openUsageAccessSettings() },
                                onRequestActivityRecognition = { requestActivityRecognitionPermission() },
                                onRequestCoarseLocation = { requestCoarseLocationPermission() },
                                onRefreshWeather = viewModel::refreshWeatherNow,
                                onUseCurrentLocationWeather = viewModel::useCurrentLocationForWeather,
                                onSearchCities = viewModel::searchWeatherCities,
                                onSelectWeatherCity = viewModel::selectWeatherCity,
                                onClearCitySearch = viewModel::clearCitySearch,
                                onSetAppDailyLimitMinutes = viewModel::setAppDailyLimitMinutes,
                                onToggleHardBlockOnLimit = viewModel::toggleHardBlockOnLimit,
                                onDismissInlineNotifications = viewModel::dismissInlineNotificationsForPackage,
                                onDismissDigestItem = viewModel::dismissDigestItem,
                                onClearAllDigest = viewModel::clearAllDigest,
                                onTriggerNotificationIntent = viewModel::triggerNotificationIntent,
                                onRequestNotificationAccess = {
                                    launchIntentWithFallback(
                                        primary = viewModel.createNotificationListenerSettingsIntent(),
                                        fallback = viewModel.createAppDetailsSettingsIntent(),
                                    )
                                },
                                onSetAutoDismissDigest = viewModel::setAutoDismissDigestNotifications,
                                onLockScreen = { lockScreenNow() },
                                onExpandNotificationShade = { expandNotificationShadeNow() },
                                onSetStrictLockMode = viewModel::setStrictLockModeDefault,
                                onRefreshFeeds = { viewModel.refreshRssFeeds(force = true) },
                                onToggleFeedSubscription = viewModel::toggleRssFeedSubscription,
                                onAddCustomFeed = { name, url -> viewModel.addCustomRssFeed(name, url) },
                                onRemoveCustomFeed = viewModel::removeCustomRssFeed,
                                onRequestCalendarPermission = { requestCalendarPermission() },
                                onRequestReadSmsPermission = { requestSmsPermissions() },
                                onToggleMediaPlayPause = viewModel::toggleMediaPlayPause,
                                onSkipMediaNext = viewModel::skipMediaNext,
                                onSkipMediaPrevious = viewModel::skipMediaPrevious,
                                onAddTask = viewModel::addTask,
                                onToggleTaskCompleted = viewModel::toggleTaskCompleted,
                                onDeleteTask = viewModel::deleteTask,
                                onClearCompletedTasks = viewModel::clearCompletedTasks,
                                onSetDailyIntention = viewModel::setDailyIntention,
                                onSaveNote = viewModel::saveMarkdownNote,
                                onDeleteNote = viewModel::deleteMarkdownNote,
                                onUpdateScratchpad = viewModel::updateScratchpad,
                                onAddHabit = viewModel::addHabit,
                                onToggleHabitToday = viewModel::toggleHabitToday,
                                onDeleteHabit = viewModel::deleteHabit,
                                onAddCountdown = viewModel::addCountdown,
                                onDeleteCountdown = viewModel::deleteCountdown,
                                onSetScreenTimeGoalMinutes = viewModel::setScreenTimeGoalMinutes,
                                onSetEndOfDayReflection = viewModel::setEndOfDayReflection,
                                onToggleBedtimeMode = viewModel::toggleBedtimeMode,
                                resolveAppLabel = viewModel::getDisplayAppLabel,
                                homeResetSignal = currentHomeSignal,
                            )

                            SetupDestination.SETTINGS -> LauncherSettingsScreen(
                                uiState = uiState,
                                onBack = { setupDestination = SetupDestination.HOME },
                                onOpenSetup = {
                                    viewModel.refreshPermissions()
                                    viewModel.refreshInstalledApps()
                                    returnToSettingsOnSubscreenBack = true
                                    setupDestination = SetupDestination.SETUP
                                },
                                onOpenPermissions = {
                                    viewModel.refreshPermissions()
                                    returnToSettingsOnSubscreenBack = true
                                    setupDestination = SetupDestination.PERMISSIONS
                                },
                                onOpenAllowedApps = {
                                    viewModel.refreshInstalledApps()
                                    returnToSettingsOnSubscreenBack = true
                                    setupDestination = SetupDestination.ALLOWED_APPS
                                },
                                onOpenMindfulPauseApps = {
                                    viewModel.refreshInstalledApps()
                                    returnToSettingsOnSubscreenBack = true
                                    setupDestination = SetupDestination.MINDFUL_PAUSE_APPS
                                },
                                onSetDefaultLauncher = { requestSetDefaultLauncher() },
                                onToggleAutoDnd = viewModel::setAutoDndEnabled,
                                onSetDailyFocusGoalMinutes = viewModel::setDailyFocusGoalMinutes,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetUseDynamicColor = viewModel::setUseDynamicColor,
                                onSetShowHomeAppIcons = viewModel::setShowHomeAppIcons,
                                onSetAutoMatchWallpaper = viewModel::setAutoMatchWallpaper,
                                onApplyMatchingWallpaperNow = {
                                    viewModel.applyMatchingWallpaper(
                                        backgroundColorArgb = bgArgb,
                                        surfaceContainerArgb = surfaceLowArgb,
                                        primaryAccentArgb = primaryArgb,
                                        isDark = isDarkEffective,
                                        dimAtNight = shouldDimWallpaper,
                                        force = true,
                                    )
                                },
                                onSetShowWeatherInClock = viewModel::setShowWeatherInClock,
                                onSetShowScreenTimeInClock = viewModel::setShowScreenTimeInClock,
                                onSetShowStepsInClock = viewModel::setShowStepsInClock,
                                onSetShowBatteryInClock = viewModel::setShowBatteryInClock,
                                onSetUseFahrenheit = viewModel::setUseFahrenheit,
                                onUnhidePackage = viewModel::unhidePackage,
                                onLaunchApp = launchAppWithMindfulCheck,
                                onSetDoubleTapToLock = viewModel::setDoubleTapToLockEnabled,
                                onSetSwipeDownNotifications = viewModel::setSwipeDownNotificationsEnabled,
                                onSetNotificationDigestEnabled = viewModel::setNotificationDigestEnabled,
                                onSetAutoDismissDigestNotifications = viewModel::setAutoDismissDigestNotifications,
                                onSetFontStyle = viewModel::setFontStyle,
                                onSetFontScale = viewModel::setFontScale,
                                onSetFontWeightOffset = viewModel::setFontWeightOffset,
                                onSetHomeAlignment = viewModel::setHomeAlignment,
                                onSetHapticIntensity = viewModel::setHapticIntensity,
                                onSetNightDimWallpaperEnabled = viewModel::setNightDimWallpaperEnabled,
                                onSetBatterySaverMinimalThresholdPercent = viewModel::setBatterySaverMinimalThresholdPercent,
                                onSetLockScreenOverlayEnabled = viewModel::setLockScreenOverlayEnabled,
                                onSetDailyIntentionEnabled = viewModel::setDailyIntentionEnabled,
                                onToggleBedtimeMode = viewModel::toggleBedtimeMode,
                                onSetBedtimeSchedule = viewModel::setBedtimeSchedule,
                                onSetScreenTimeGoalMinutes = viewModel::setScreenTimeGoalMinutes,
                                onExportBackup = {
                                    exportBackupLauncher.launch("lite-phone-backup.json")
                                },
                                onImportBackup = {
                                    importBackupLauncher.launch(arrayOf("application/json", "text/*"))
                                },
                                onOpenDefaultLauncherRecovery = {
                                    launchIntentWithFallback(
                                        primary = viewModel.createHomeSettingsIntent(),
                                        fallback = viewModel.createAppDetailsSettingsIntent(),
                                    )
                                },
                            )

                            SetupDestination.SETUP -> SetupScreen(
                                uiState = uiState,
                                onSetDefaultLauncher = { requestSetDefaultLauncher() },
                                onOpenAccessibilitySettings = {
                                    launchIntentWithFallback(
                                        primary = viewModel.createAccessibilitySettingsIntent(),
                                        fallback = viewModel.createAppDetailsSettingsIntent(),
                                    )
                                },
                                onOpenAppInfoSettings = {
                                    launchSafeIntent(viewModel.createAppDetailsSettingsIntent())
                                },
                                onOpenDndSettings = {
                                    launchIntentWithFallback(
                                        primary = viewModel.createDndSettingsIntent(),
                                        fallback = viewModel.createAppDetailsSettingsIntent(),
                                    )
                                },
                                onRequestNotifications = { requestNotificationsPermission() },
                                onOpenExactAlarmSettings = {
                                    launchIntentWithFallback(
                                        primary = viewModel.createExactAlarmSettingsIntent(),
                                        fallback = viewModel.createAppDetailsSettingsIntent(),
                                    )
                                },
                                onRequestUsageAccess = { openUsageAccessSettings() },
                                onRequestActivityRecognition = { requestActivityRecognitionPermission() },
                                onRequestCoarseLocation = { requestCoarseLocationPermission() },
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetUseDynamicColor = viewModel::setUseDynamicColor,
                                onSetShowHomeAppIcons = viewModel::setShowHomeAppIcons,
                                onSetShowWeatherInClock = viewModel::setShowWeatherInClock,
                                onSetShowScreenTimeInClock = viewModel::setShowScreenTimeInClock,
                                onSetShowStepsInClock = viewModel::setShowStepsInClock,
                                onSetShowBatteryInClock = viewModel::setShowBatteryInClock,
                                onSetUseFahrenheit = viewModel::setUseFahrenheit,
                                onSearchCities = viewModel::searchWeatherCities,
                                onSelectWeatherCity = viewModel::selectWeatherCity,
                                onUseCurrentLocationWeather = viewModel::useCurrentLocationForWeather,
                                onTogglePinPackage = viewModel::togglePinnedPackage,
                                onToggleAllowedPackage = viewModel::toggleAllowedPackage,
                                onToggleMindfulPausePackage = viewModel::toggleMindfulPausePackage,
                                onSetMindfulPauseSeconds = viewModel::setMindfulPauseSeconds,
                                onSetDailyFocusGoalMinutes = viewModel::setDailyFocusGoalMinutes,
                                onFinishSetup = {
                                    viewModel.setSetupCompleted(true)
                                    setupDestination = if (returnToSettingsOnSubscreenBack) {
                                        returnToSettingsOnSubscreenBack = false
                                        SetupDestination.SETTINGS
                                    } else {
                                        SetupDestination.HOME
                                    }
                                },
                            )

                            SetupDestination.ALLOWED_APPS -> AllowedAppsScreen(
                                uiState = uiState,
                                onToggleAllowedPackage = viewModel::toggleAllowedPackage,
                                loadAppIcon = viewModel::loadAppIcon,
                                onBack = {
                                    setupDestination = if (returnToSettingsOnSubscreenBack) {
                                        SetupDestination.SETTINGS
                                    } else {
                                        SetupDestination.HOME
                                    }
                                },
                            )

                            SetupDestination.MINDFUL_PAUSE_APPS -> MindfulPauseAppsScreen(
                                uiState = uiState,
                                onToggleMindfulPausePackage = viewModel::toggleMindfulPausePackage,
                                onSetMindfulPauseSeconds = viewModel::setMindfulPauseSeconds,
                                loadAppIcon = viewModel::loadAppIcon,
                                onBack = {
                                    setupDestination = if (returnToSettingsOnSubscreenBack) {
                                        SetupDestination.SETTINGS
                                    } else {
                                        SetupDestination.HOME
                                    }
                                },
                            )

                            SetupDestination.PERMISSIONS -> PermissionsScreen(
                                permissions = uiState.permissions,
                                onOpenAccessibilitySettings = {
                                    launchIntentWithFallback(
                                        primary = viewModel.createAccessibilitySettingsIntent(),
                                        fallback = viewModel.createAppDetailsSettingsIntent(),
                                    )
                                },
                                onOpenAppInfoSettings = {
                                    launchSafeIntent(viewModel.createAppDetailsSettingsIntent())
                                },
                                onOpenDndSettings = {
                                    launchIntentWithFallback(
                                        primary = viewModel.createDndSettingsIntent(),
                                        fallback = viewModel.createAppDetailsSettingsIntent(),
                                    )
                                },
                                onRequestNotifications = { requestNotificationsPermission() },
                                onOpenExactAlarmSettings = {
                                    launchIntentWithFallback(
                                        primary = viewModel.createExactAlarmSettingsIntent(),
                                        fallback = viewModel.createAppDetailsSettingsIntent(),
                                    )
                                },
                                onBack = {
                                    setupDestination = if (returnToSettingsOnSubscreenBack) {
                                        SetupDestination.SETTINGS
                                    } else {
                                        SetupDestination.HOME
                                    }
                                },
                                onSetDefaultLauncher = { requestSetDefaultLauncher() },
                                onSetDefaultDialer = launchDialer,
                                onOpenNotificationListenerSettings = {
                                    launchIntentWithFallback(
                                        primary = viewModel.createNotificationListenerSettingsIntent(),
                                        fallback = viewModel.createAppDetailsSettingsIntent(),
                                    )
                                },
                                onRequestUsageAccess = { openUsageAccessSettings() },
                                onRequestActivityRecognition = { requestActivityRecognitionPermission() },
                                onRequestCoarseLocation = { requestCoarseLocationPermission() },
                            )
                        }
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeExtraMindfulPause(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            mindfulPauseIntentPackage.value = null
            mindfulPauseIsDailyLimit.value = false
            homeIntentSignal.intValue += 1
        }
    }

    private fun consumeExtraMindfulPause(intent: Intent?) {
        val pkg = intent?.getStringExtra(EXTRA_MINDFUL_PAUSE_PACKAGE)?.takeIf { it.isNotBlank() }
        if (pkg != null) {
            mindfulPauseIsDailyLimit.value = intent.getBooleanExtra(
                LitePhoneAccessibilityService.EXTRA_IS_DAILY_LIMIT_REACHED,
                false,
            )
            mindfulPauseIntentPackage.value = pkg
        }
    }

    private fun lockScreenNow() {
        val locked = LitePhoneAccessibilityService.activeInstance?.lockScreen() == true
        if (!locked) {
            android.widget.Toast.makeText(
                this,
                "Enable Focus Guard (Accessibility) to double-tap lock",
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private fun expandNotificationShadeNow() {
        val expandedViaA11y =
            LitePhoneAccessibilityService.activeInstance?.expandNotificationsShade() == true
        if (expandedViaA11y) return
        runCatching {
            val statusBarService = getSystemService("statusbar") ?: return
            val statusBarManager = Class.forName("android.app.StatusBarManager")
            val expandMethod = statusBarManager.getMethod("expandNotificationsPanel")
            expandMethod.invoke(statusBarService)
        }
    }

    private fun updateBatteryFromIntent(intent: Intent?, viewModel: LitePhoneViewModel) {
        if (intent == null) return
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val percent = if (level >= 0 && scale > 0) {
            ((level * 100f) / scale.toFloat()).toInt().coerceIn(0, 100)
        } else {
            -1
        }
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        viewModel.updateBatteryStatus(percent = percent, isCharging = isCharging)
    }

    private fun launchAppWithAnimation(intent: Intent?) {
        if (intent == null) return
        val decor = window.decorView
        val opts = runCatching {
            ActivityOptions.makeClipRevealAnimation(
                decor,
                decor.width / 2,
                (decor.height * 0.55f).toInt(),
                96,
                96,
            ).toBundle()
        }.getOrNull()
        val launched = if (opts != null) {
            runCatching { startActivity(intent, opts) }.isSuccess
        } else {
            false
        }
        if (!launched) {
            runCatching { startActivity(intent) }
        }
    }

    private fun launchSafeIntent(intent: Intent?) {
        if (intent == null) return
        runCatching { startActivity(intent) }
    }

    private fun launchIntentWithFallback(primary: Intent, fallback: Intent) {
        val launched = runCatching { startActivity(primary) }.isSuccess
        if (!launched) {
            runCatching { startActivity(fallback) }
        }
    }

    companion object {
        const val EXTRA_MINDFUL_PAUSE_PACKAGE = "extra_mindful_pause_package"
    }
}

@Composable
private fun LitePhoneRootContent(
    activeSessionPresent: Boolean,
    pendingSummaryPresent: Boolean,
    mindfulPausePackage: String?,
    setupDestination: SetupDestination,
    focusContent: @Composable () -> Unit,
    summaryContent: @Composable () -> Unit,
    mindfulPauseContent: @Composable (String) -> Unit,
    setupContent: @Composable (SetupDestination) -> Unit,
) {
    // Strict session gating: active focus session renders ONLY FocusHubScreen or EmergencyExitScreen.
    when {
        activeSessionPresent -> focusContent()
        pendingSummaryPresent -> summaryContent()
        mindfulPausePackage != null -> mindfulPauseContent(mindfulPausePackage)
        else -> {
            val motionScheme = MaterialTheme.motionScheme
            AnimatedContent(
                targetState = setupDestination,
                transitionSpec = { expressiveScreenTransition(motionScheme) },
                label = "setupDestinationTransition",
            ) { destination ->
                setupContent(destination)
            }
        }
    }
}
