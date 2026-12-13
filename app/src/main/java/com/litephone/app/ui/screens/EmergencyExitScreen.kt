package com.litephone.app.ui.screens

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.litephone.app.ui.components.ExpressiveAdaptiveContainer
import com.litephone.app.ui.theme.MdSpacing
import com.litephone.app.ui.theme.PillShape
import com.litephone.app.ui.theme.tabular
import kotlinx.coroutines.delay
import kotlin.math.ceil

const val EMERGENCY_EXIT_PHRASE = "I choose to break focus"

private const val EMERGENCY_HOLD_DURATION_MS = 10_000L
private const val EMERGENCY_HOLD_TICK_MS = 50L

@Composable
fun EmergencyExitScreen(
    remainingMs: Long,
    onBackToFocus: () -> Unit,
    onConfirmEmergencyExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = true) {
        onBackToFocus()
    }

    val haptic = LocalHapticFeedback.current
    var isHolding by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var isHoldCompleted by rememberSaveable { mutableStateOf(false) }
    var phraseInput by rememberSaveable { mutableStateOf("") }

    if (isHoldCompleted && holdProgress < 1f) {
        holdProgress = 1f
    }

    LaunchedEffect(isHolding, isHoldCompleted) {
        if (isHolding && !isHoldCompleted) {
            var elapsedMs = 0L
            var lastWallMs = SystemClock.elapsedRealtime()
            while (isHolding && elapsedMs < EMERGENCY_HOLD_DURATION_MS) {
                delay(EMERGENCY_HOLD_TICK_MS)
                if (!isHolding) break
                val nowWallMs = SystemClock.elapsedRealtime()
                val wallDelta = (nowWallMs - lastWallMs).coerceAtLeast(0L)
                lastWallMs = nowWallMs
                elapsedMs += maxOf(EMERGENCY_HOLD_TICK_MS, wallDelta)
                holdProgress = (elapsedMs.toFloat() / EMERGENCY_HOLD_DURATION_MS).coerceIn(0f, 1f)
            }
            if (isHolding && elapsedMs >= EMERGENCY_HOLD_DURATION_MS) {
                holdProgress = 1f
                isHoldCompleted = true
                isHolding = false
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        } else if (!isHoldCompleted) {
            holdProgress = 0f
        }
    }

    val motionScheme = MaterialTheme.motionScheme
    val animatedHoldProgress by animateFloatAsState(
        targetValue = holdProgress,
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "emergencyHoldProgress",
    )
    val holdCardScale by animateFloatAsState(
        targetValue = if (isHolding) 0.97f else 1f,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "emergencyHoldScale",
    )

    val remainingHoldSeconds = ceil(((1f - holdProgress) * 10f).toDouble())
        .toInt()
        .coerceIn(0, 10)

    val isPhraseValid = isHoldCompleted &&
        phraseInput.trim().equals(EMERGENCY_EXIT_PHRASE, ignoreCase = true)

    val holdContainerColor by animateColorAsState(
        targetValue = when {
            isHoldCompleted -> MaterialTheme.colorScheme.primaryContainer
            isHolding -> MaterialTheme.colorScheme.tertiaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "holdSurfaceColor",
    )

    val holdContentColor by animateColorAsState(
        targetValue = when {
            isHoldCompleted -> MaterialTheme.colorScheme.onPrimaryContainer
            isHolding -> MaterialTheme.colorScheme.onTertiaryContainer
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "holdContentColor",
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        ExpressiveAdaptiveContainer(
            maxWidth = 600.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = MdSpacing.lg, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = "Emergency Exit",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }

                if (remainingMs > 0L) {
                    Surface(
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Text(
                            text = "${formatCompactRemaining(remainingMs)} left",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Pause before leaving",
                    style = MaterialTheme.typography.headlineLargeEmphasized,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Staying in Lite Mode protects your attention. If you truly need to stop early, complete both deliberate steps below.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Prominent effortless path back to focus
            Button(
                onClick = onBackToFocus,
                shape = PillShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
            ) {
                Text(
                    text = "Return to focus",
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }

            // Step 1: 10-second continuous press-and-hold
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Step 1 · Hold for 10 seconds",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (isHoldCompleted) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Step 1 complete",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    Text(
                        text = if (isHoldCompleted) {
                            "Hold requirement complete. Step 2 is unlocked below."
                        } else {
                            "Press and hold the pad below continuously for 10 seconds. Releasing early resets progress."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = holdContainerColor,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isHolding) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = holdCardScale
                                scaleY = holdCardScale
                            }
                            .testTag("emergency_hold_target")
                            .semantics(mergeDescendants = true) {
                                role = Role.Button
                                contentDescription = if (isHoldCompleted) {
                                    "Hold completed"
                                } else {
                                    "Press and hold for 10 seconds to unlock step 2"
                                }
                                if (!isHoldCompleted) {
                                    customActions = listOf(
                                        CustomAccessibilityAction("Unlock step 2 via accessibility") {
                                            holdProgress = 1f
                                            isHoldCompleted = true
                                            isHolding = false
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            true
                                        },
                                    )
                                }
                            }
                            .pointerInput(isHoldCompleted) {
                                if (!isHoldCompleted) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        isHolding = true
                                        waitForUpOrCancellation()
                                        isHolding = false
                                        if (!isHoldCompleted) {
                                            holdProgress = 0f
                                        }
                                    }
                                }
                            },
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = if (isHoldCompleted) {
                                        Icons.Rounded.LockOpen
                                    } else {
                                        Icons.Rounded.TouchApp
                                    },
                                    contentDescription = null,
                                    tint = holdContentColor,
                                )
                                Text(
                                    text = when {
                                        isHoldCompleted -> "Step 1 unlocked"
                                        isHolding -> "Hold for ${remainingHoldSeconds}s..."
                                        else -> "Hold for 10s..."
                                    },
                                    style = MaterialTheme.typography.titleMedium.tabular(),
                                    color = holdContentColor,
                                    textAlign = TextAlign.Center,
                                )
                            }

                            LinearWavyProgressIndicator(
                                progress = { animatedHoldProgress },
                                modifier = Modifier.fillMaxWidth(),
                                color = if (isHoldCompleted) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.tertiary
                                },
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            )
                        }
                    }
                }
            }

            // Step 2: Confirmation phrase (unlocked only after 10s continuous hold)
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Step 2 · Intentional confirmation",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isHoldCompleted) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )

                    if (!isHoldCompleted) {
                        Text(
                            text = "Locked until you complete the 10-second hold above.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    AnimatedVisibility(
                        visible = isHoldCompleted,
                        enter = fadeIn(motionScheme.defaultEffectsSpec()) +
                            expandVertically(motionScheme.defaultSpatialSpec()),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text(
                                text = "Type the phrase: \"$EMERGENCY_EXIT_PHRASE\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            OutlinedTextField(
                                value = phraseInput,
                                onValueChange = { phraseInput = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("emergency_phrase_field"),
                                label = { Text("Confirmation phrase") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (isPhraseValid) {
                                            onConfirmEmergencyExit()
                                        }
                                    },
                                ),
                                shape = MaterialTheme.shapes.medium,
                            )

                            OutlinedButton(
                                onClick = onConfirmEmergencyExit,
                                enabled = isPhraseValid,
                                shape = PillShape,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isPhraseValid) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp),
                            ) {
                                Text(
                                    text = "End Focus Session",
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(MdSpacing.xs))
        }
        }
    }
}

private fun formatCompactRemaining(remainingMs: Long): String {
    val totalSeconds = (remainingMs.coerceAtLeast(0L) + 999L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0L -> String.format("%d:%02d:%02d", hours, minutes, seconds)
        else -> String.format("%02d:%02d", minutes, seconds)
    }
}
