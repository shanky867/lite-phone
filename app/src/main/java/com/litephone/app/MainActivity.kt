package com.litephone.app

import android.Manifest
import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.litephone.app.publik.Publik
import com.litephone.app.publik.PublikGate
import com.litephone.app.system.LitePhoneAccessibilityService
import com.litephone.app.ui.LitePhoneViewModel
import com.litephone.app.ui.screens.AllowedAppsScreen
import com.litephone.app.ui.screens.EmergencyExitScreen
import com.litephone.app.ui.screens.FocusHubScreen
import com.litephone.app.ui.screens.FocusPage
import com.litephone.app.ui.screens.FocusSettingsScreen
import com.litephone.app.ui.screens.MindfulPauseAppsScreen
import com.litephone.app.ui.screens.MindfulPauseScreen
import com.litephone.app.ui.screens.PermissionsScreen
import com.litephone.app.ui.screens.SessionSummaryScreen
import com.litephone.app.ui.theme.LitePhoneTheme
import com.litephone.app.ui.theme.expressiveScreenTransition
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AppDestination {
    FOCUS,
    ALLOWED_APPS,
    APP_LIMITS,
    SETTINGS,
    PERMISSIONS,
}

class MainActivity : ComponentActivity() {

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

            var destination by rememberSaveable { mutableStateOf(AppDestination.FOCUS) }
            var returnToSettingsOnSubscreenBack by rememberSaveable { mutableStateOf(false) }
            var showEmergencyExit by rememberSaveable { mutableStateOf(false) }
            var hasRequestedNotifications by rememberSaveable { mutableStateOf(false) }
            var countAppUse by rememberSaveable {
                mutableStateOf(Publik.isCountUseEnabled(this@MainActivity))
            }

            val pendingMindfulPause by mindfulPauseIntentPackage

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

            fun openUsageAccessSettings() {
                launchIntentWithFallback(
                    primary = viewModel.createUsageAccessSettingsIntent(),
                    fallback = viewModel.createAppDetailsSettingsIntent(),
                )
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
            val resumeScope = rememberCoroutineScope()

            DisposableEffect(lifecycleOwner, viewModel) {
                var deferredResumeJob: Job? = null
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        viewModel.reconcileSessionState()
                        viewModel.refreshPermissions()
                        if (!hasActiveSession) {
                            viewModel.refreshInstalledAppsIfEmpty()
                            deferredResumeJob?.cancel()
                            deferredResumeJob = resumeScope.launch {
                                delay(350L)
                                viewModel.refreshScreenTime()
                            }
                        }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    deferredResumeJob?.cancel()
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

            val activeSession = uiState.persisted.activeSession
            val pendingSummary = uiState.persisted.pendingSummary

            LaunchedEffect(activeSession?.id) {
                if (activeSession != null) {
                    destination = AppDestination.FOCUS
                    returnToSettingsOnSubscreenBack = false
                    mindfulPauseIntentPackage.value = null
                } else {
                    showEmergencyExit = false
                }
            }

            val launchDialer: () -> Unit = {
                launchAppWithAnimation(viewModel.getDefaultDialerLaunchIntent())
            }

            LitePhoneTheme(
                themeMode = uiState.persisted.themeMode,
                useDynamicColor = uiState.persisted.useDynamicColor,
            ) {
                val motionScheme = MaterialTheme.motionScheme

                PublikGate {
                    LitePhoneRootContent(
                    activeSessionPresent = activeSession != null,
                    pendingSummaryPresent = pendingSummary != null,
                    mindfulPausePackage = pendingMindfulPause,
                    destination = destination,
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
                    mainContent = { current ->
                        when (current) {
                            AppDestination.FOCUS -> FocusPage(
                                uiState = uiState,
                                onStartDurationSession = viewModel::startDurationSession,
                                onStartUntilTimeSession = viewModel::startUntilTimeSession,
                                onSetDailyFocusGoalMinutes = viewModel::setDailyFocusGoalMinutes,
                                onOpenPermissions = {
                                    viewModel.refreshPermissions()
                                    returnToSettingsOnSubscreenBack = false
                                    destination = AppDestination.PERMISSIONS
                                },
                                onOpenAllowedApps = {
                                    viewModel.refreshInstalledApps()
                                    returnToSettingsOnSubscreenBack = false
                                    destination = AppDestination.ALLOWED_APPS
                                },
                                onOpenAppLimits = {
                                    viewModel.refreshInstalledApps()
                                    viewModel.refreshScreenTime()
                                    returnToSettingsOnSubscreenBack = false
                                    destination = AppDestination.APP_LIMITS
                                },
                                onOpenSettings = {
                                    viewModel.refreshPermissions()
                                    destination = AppDestination.SETTINGS
                                },
                                resolveAppLabel = viewModel::getDisplayAppLabel,
                                onSetStrictLockMode = viewModel::setStrictLockModeDefault,
                            )

                            AppDestination.ALLOWED_APPS -> AllowedAppsScreen(
                                uiState = uiState,
                                onToggleAllowedPackage = viewModel::toggleAllowedPackage,
                                loadAppIcon = { pkg -> viewModel.loadAppIcon(pkg) },
                                onBack = {
                                    destination = if (returnToSettingsOnSubscreenBack) {
                                        AppDestination.SETTINGS
                                    } else {
                                        AppDestination.FOCUS
                                    }
                                },
                            )

                            AppDestination.APP_LIMITS -> MindfulPauseAppsScreen(
                                uiState = uiState,
                                onToggleMindfulPausePackage = viewModel::toggleMindfulPausePackage,
                                onSetMindfulPauseSeconds = viewModel::setMindfulPauseSeconds,
                                onSetAppDailyLimitMinutes = viewModel::setAppDailyLimitMinutes,
                                onToggleHardBlockOnLimit = viewModel::toggleHardBlockOnLimit,
                                onRequestUsageAccess = { openUsageAccessSettings() },
                                loadAppIcon = viewModel::loadAppIcon,
                                onBack = {
                                    destination = if (returnToSettingsOnSubscreenBack) {
                                        AppDestination.SETTINGS
                                    } else {
                                        AppDestination.FOCUS
                                    }
                                },
                            )

                            AppDestination.SETTINGS -> FocusSettingsScreen(
                                uiState = uiState,
                                onOpenAllowedApps = {
                                    viewModel.refreshInstalledApps()
                                    returnToSettingsOnSubscreenBack = true
                                    destination = AppDestination.ALLOWED_APPS
                                },
                                onOpenAppLimits = {
                                    viewModel.refreshInstalledApps()
                                    viewModel.refreshScreenTime()
                                    returnToSettingsOnSubscreenBack = true
                                    destination = AppDestination.APP_LIMITS
                                },
                                onOpenPermissions = {
                                    viewModel.refreshPermissions()
                                    returnToSettingsOnSubscreenBack = true
                                    destination = AppDestination.PERMISSIONS
                                },
                                onSetAutoDndEnabled = viewModel::setAutoDndEnabled,
                                onSetStrictLockModeDefault = viewModel::setStrictLockModeDefault,
                                onSetDailyFocusGoalMinutes = viewModel::setDailyFocusGoalMinutes,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetUseDynamicColor = viewModel::setUseDynamicColor,
                                countAppUse = countAppUse,
                                onSetCountAppUse = { enabled ->
                                    countAppUse = enabled
                                    Publik.setCountUse(this@MainActivity, enabled)
                                },
                                onSignOutPublik = {
                                    Publik.signOut(this@MainActivity)
                                    destination = AppDestination.FOCUS
                                },
                                onBack = { destination = AppDestination.FOCUS },
                            )

                            AppDestination.PERMISSIONS -> PermissionsScreen(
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
                                onRequestUsageAccess = { openUsageAccessSettings() },
                                onBack = {
                                    destination = if (returnToSettingsOnSubscreenBack) {
                                        AppDestination.SETTINGS
                                    } else {
                                        AppDestination.FOCUS
                                    }
                                },
                            )
                        }
                    },
                )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeExtraMindfulPause(intent)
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
    destination: AppDestination,
    focusContent: @Composable () -> Unit,
    summaryContent: @Composable () -> Unit,
    mindfulPauseContent: @Composable (String) -> Unit,
    mainContent: @Composable (AppDestination) -> Unit,
) {
    // Strict session gating: active focus session renders ONLY FocusHubScreen or EmergencyExitScreen.
    when {
        activeSessionPresent -> focusContent()
        pendingSummaryPresent -> summaryContent()
        mindfulPausePackage != null -> mindfulPauseContent(mindfulPausePackage)
        else -> {
            val motionScheme = MaterialTheme.motionScheme
            AnimatedContent(
                targetState = destination,
                transitionSpec = { expressiveScreenTransition(motionScheme) },
                label = "appDestinationTransition",
            ) { current ->
                mainContent(current)
            }
        }
    }
}
