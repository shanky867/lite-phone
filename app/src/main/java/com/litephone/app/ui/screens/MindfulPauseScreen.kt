package com.litephone.app.ui.screens

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.litephone.app.ui.components.ExpressiveAdaptiveContainer
import com.litephone.app.ui.theme.ExpressiveEmphasizedEasing
import com.litephone.app.ui.theme.MdSpacing
import com.litephone.app.ui.theme.PillShape
import com.litephone.app.ui.theme.RollingCountdownText
import com.litephone.app.ui.theme.tabular
import kotlinx.coroutines.delay
import kotlin.math.ceil

@Composable
fun MindfulPauseScreen(
    appLabel: String,
    pauseSeconds: Int,
    onStayHere: () -> Unit,
    onProceedToApp: () -> Unit,
    isDailyLimitReached: Boolean = false,
    todayUsageMinutes: Int = 0,
    dailyLimitMinutes: Int? = null,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = true) {
        onStayHere()
    }

    val effectiveSeconds = if (isDailyLimitReached) {
        maxOf(15, pauseSeconds)
    } else {
        pauseSeconds
    }
    val safeDurationMs = remember(effectiveSeconds) {
        effectiveSeconds.coerceIn(3, 30) * 1_000L
    }
    var remainingMs by remember(appLabel, safeDurationMs) {
        mutableLongStateOf(safeDurationMs)
    }

    LaunchedEffect(appLabel, safeDurationMs) {
        var elapsedMs = 0L
        var lastWallMs = SystemClock.elapsedRealtime()
        remainingMs = safeDurationMs
        while (elapsedMs < safeDurationMs) {
            delay(50L)
            val nowWallMs = SystemClock.elapsedRealtime()
            val delta = (nowWallMs - lastWallMs).coerceAtLeast(0L)
            lastWallMs = nowWallMs
            elapsedMs += maxOf(50L, delta)
            remainingMs = (safeDurationMs - elapsedMs).coerceAtLeast(0L)
        }
        remainingMs = 0L
    }

    val isUnlocked = remainingMs <= 0L
    val secondsLeft = ceil(remainingMs.toDouble() / 1_000.0)
        .toInt()
        .coerceAtLeast(0)

    val infiniteTransition = rememberInfiniteTransition(label = "mindfulBreath")
    val breathScale by infiniteTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_600, easing = ExpressiveEmphasizedEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathScale",
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val containerColor = MaterialTheme.colorScheme.primaryContainer

    Scaffold(
        modifier = modifier.fillMaxSize(),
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
                color = if (isDailyLimitReached) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
            ) {
                Text(
                    text = if (isDailyLimitReached && dailyLimitMinutes != null) {
                        "Daily Limit · ${todayUsageMinutes}m / ${dailyLimitMinutes}m today"
                    } else if (isDailyLimitReached) {
                        "Daily Time Limit Reached"
                    } else {
                        "Mindful Pause"
                    },
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = if (isDailyLimitReached) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Box(
                    modifier = Modifier.size(180.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val sweepFraction = if (safeDurationMs > 0L) {
                        (remainingMs.toFloat() / safeDurationMs.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val maxRadius = size.minDimension / 2f
                        drawCircle(
                            color = containerColor.copy(alpha = 0.45f),
                            radius = maxRadius * breathScale,
                        )
                        drawCircle(
                            color = primaryColor.copy(alpha = 0.16f),
                            radius = maxRadius * (0.58f + (breathScale - 0.72f) * 0.65f),
                        )
                        drawArc(
                            color = primaryColor.copy(alpha = 0.75f),
                            startAngle = -90f,
                            sweepAngle = 360f * sweepFraction,
                            useCenter = false,
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                    RollingCountdownText(
                        text = if (isUnlocked) "Ready" else "${secondsLeft}s",
                        style = MaterialTheme.typography.displaySmallEmphasized.tabular(),
                        color = MaterialTheme.colorScheme.onBackground,
                        rollUp = false,
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (isDailyLimitReached) "Time limit reached" else "Take a breath",
                        style = MaterialTheme.typography.headlineLargeEmphasized,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = when {
                            isDailyLimitReached && isUnlocked ->
                                "You've reached today's budget for $appLabel. Need 5 more minutes?"
                            isDailyLimitReached ->
                                "You've used $appLabel for ${todayUsageMinutes}m today."
                            isUnlocked ->
                                "Still want to open $appLabel?"
                            else ->
                                "Pause before opening $appLabel"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                Button(
                    onClick = onStayHere,
                    shape = PillShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                ) {
                    Text(
                        text = if (isDailyLimitReached) "Close $appLabel" else "Stay here",
                        style = MaterialTheme.typography.labelLargeEmphasized,
                    )
                }

                OutlinedButton(
                    onClick = onProceedToApp,
                    enabled = isUnlocked,
                    shape = PillShape,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isUnlocked) {
                            MaterialTheme.colorScheme.outline
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("mindful_pause_open_button"),
                ) {
                    Text(
                        text = when {
                            !isUnlocked -> "Wait ${secondsLeft}s..."
                            isDailyLimitReached -> "+5 min override"
                            else -> "Open $appLabel"
                        },
                        style = MaterialTheme.typography.labelLargeEmphasized.tabular(),
                    )
                }

                Spacer(modifier = Modifier.height(MdSpacing.xxs))
            }
        }
        }
    }
}
