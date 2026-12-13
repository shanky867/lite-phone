package com.litephone.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.litephone.app.domain.model.ActiveSession
import com.litephone.app.ui.components.ExpressiveAdaptiveContainer
import com.litephone.app.ui.components.ExpressiveHeroCard
import com.litephone.app.ui.theme.LitePhoneTheme
import com.litephone.app.ui.theme.MdSpacing
import com.litephone.app.ui.theme.PillShape
import com.litephone.app.ui.theme.tabular
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class BlockedAppActivity : ComponentActivity() {

    private var blockedPackageState = mutableStateOf("")
    private var isSettingsGuardState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                splashScreen.setOnExitAnimationListener { splashScreenView ->
                    splashScreenView.remove()
                }
            }
        }
        enableEdgeToEdge()
        updateFromIntent(intent)

        val container = (application as LitePhoneApplication).container

        setContent {
            val persisted by container.focusRepository.state.collectAsStateWithLifecycle()
            val isLoaded by container.focusRepository.isLoaded.collectAsStateWithLifecycle()
            val blockedPackage by blockedPackageState
            val isSettingsGuard by isSettingsGuardState

            var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

            val activeSession = persisted.activeSession

            LaunchedEffect(
                isLoaded,
                activeSession,
                blockedPackage,
                persisted.hardBlockOnLimitPackages,
            ) {
                if (
                    isLoaded &&
                    activeSession == null &&
                    blockedPackage !in persisted.hardBlockOnLimitPackages &&
                    !isFinishing
                ) {
                    finish()
                }
            }

            LaunchedEffect(activeSession?.id, activeSession?.endEpochMs) {
                if (activeSession == null) return@LaunchedEffect
                var reconciled = false
                while (isActive) {
                    val now = System.currentTimeMillis()
                    nowEpochMs = now
                    if (now >= activeSession.endEpochMs && !reconciled) {
                        reconciled = true
                        container.sessionController.reconcileSessionState()
                    }
                    delay(1_000L)
                }
            }

            val appLabel = remember(blockedPackage) {
                if (blockedPackage.isBlank()) {
                    "This app"
                } else {
                    container.installedAppsRepository.getAppLabel(blockedPackage)
                        .ifBlank { blockedPackage }
                }
            }

            LitePhoneTheme(
                themeMode = persisted.themeMode,
                useDynamicColor = persisted.useDynamicColor,
            ) {
                if (activeSession != null) {
                    BlockShieldScreen(
                        appLabel = appLabel,
                        isSettingsGuard = isSettingsGuard,
                        activeSession = activeSession,
                        nowEpochMs = nowEpochMs,
                        onReturnToLitePhone = ::returnToLitePhone,
                    )
                } else {
                    DailyLimitHardBlockScreen(
                        appLabel = appLabel,
                        limitMinutes = persisted.appDailyLimitsMinutes[blockedPackage],
                        onReturnToLitePhone = ::returnToLitePhone,
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        updateFromIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        val container = (application as LitePhoneApplication).container
        lifecycleScope.launch {
            container.sessionController.reconcileSessionState()
        }
    }

    private fun updateFromIntent(intent: Intent?) {
        blockedPackageState.value = intent?.getStringExtra(EXTRA_BLOCKED_PACKAGE).orEmpty()
        isSettingsGuardState.value = intent?.getBooleanExtra(EXTRA_IS_SETTINGS_GUARD, false) ?: false
    }

    private fun returnToLitePhone() {
        val mainIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        }
        startActivity(mainIntent)
        finish()
    }

    companion object {
        const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
        const val EXTRA_IS_SETTINGS_GUARD = "extra_is_settings_guard"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockShieldScreen(
    appLabel: String,
    isSettingsGuard: Boolean,
    activeSession: ActiveSession,
    nowEpochMs: Long,
    onReturnToLitePhone: () -> Unit,
) {
    BackHandler(enabled = true) {
        onReturnToLitePhone()
    }

    val zoneId = remember { ZoneId.systemDefault() }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }

    val remainingMs = (activeSession.endEpochMs - nowEpochMs).coerceAtLeast(0L)
    val totalSpan = (activeSession.endEpochMs - activeSession.startEpochMs).coerceAtLeast(1L)
    val elapsed = (nowEpochMs - activeSession.startEpochMs).coerceIn(0L, totalSpan)
    val progress = (elapsed.toDouble() / totalSpan.toDouble()).toFloat().coerceIn(0f, 1f)

    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "blockShieldProgress",
    )

    val endsAtText = remember(activeSession.endEpochMs) {
        "Ends at ${Instant.ofEpochMilli(activeSession.endEpochMs).atZone(zoneId).format(timeFormatter)}"
    }
    val countdownText = remember(remainingMs) {
        formatShieldCountdown(remainingMs)
    }
    val attemptNumber = activeSession.blockedAttempts.coerceAtLeast(1)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        ExpressiveAdaptiveContainer(
            maxWidth = 600.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = MdSpacing.lg, vertical = 28.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                        Text(
                            text = "Distraction #$attemptNumber paused",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }

                    Surface(
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Text(
                            text = endsAtText,
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = if (isSettingsGuard) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.size(80.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isSettingsGuard) {
                                    Icons.Rounded.Lock
                                } else {
                                    Icons.Rounded.PauseCircle
                                },
                                contentDescription = null,
                                modifier = Modifier.size(38.dp),
                                tint = if (isSettingsGuard) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (isSettingsGuard) "Settings is locked" else appLabel,
                            style = MaterialTheme.typography.headlineLargeEmphasized,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = if (isSettingsGuard) {
                                "Keep focus active until your timer completes."
                            } else {
                                "Paused while focusing"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }

                    ExpressiveHeroCard(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = MdSpacing.lg, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text(
                                text = countdownText,
                                style = MaterialTheme.typography.displayMedium.tabular(),
                                color = MaterialTheme.colorScheme.onSurface,
                            )

                            LinearWavyProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = "Time remaining in Lite Mode",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                ) {
                    Button(
                        onClick = onReturnToLitePhone,
                        shape = PillShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp),
                    ) {
                        Text(
                            text = "Return to Lite Phone",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                        )
                    }
                    Spacer(modifier = Modifier.height(MdSpacing.xxs))
                }
            }
        }
    }
}

@Composable
private fun DailyLimitHardBlockScreen(
    appLabel: String,
    limitMinutes: Int?,
    onReturnToLitePhone: () -> Unit,
) {
    BackHandler(enabled = true) {
        onReturnToLitePhone()
    }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        ExpressiveAdaptiveContainer(
            maxWidth = 600.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = MdSpacing.lg, vertical = 28.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Text(
                        text = if (limitMinutes != null) {
                            "Daily limit (${limitMinutes}m) reached"
                        } else {
                            "Daily limit reached"
                        },
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(80.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(38.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Text(
                        text = appLabel,
                        style = MaterialTheme.typography.headlineLargeEmphasized,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Paused until midnight by your daily limit.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                Button(
                    onClick = onReturnToLitePhone,
                    shape = PillShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                ) {
                    Text(
                        text = "Return to Lite Phone",
                        style = MaterialTheme.typography.labelLargeEmphasized,
                    )
                }
            }
        }
    }
}

private fun formatShieldCountdown(remainingMs: Long): String {
    val totalSeconds = (remainingMs.coerceAtLeast(0L) + 999L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
