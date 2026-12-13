package com.litephone.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.litephone.app.ui.LitePhoneUiState
import com.litephone.app.ui.components.ExpressiveAdaptiveContainer
import com.litephone.app.ui.components.ExpressiveGroupItem
import com.litephone.app.ui.components.ExpressiveHeroCard
import com.litephone.app.ui.components.ExpressiveSectionHeader
import com.litephone.app.ui.theme.ExpressiveEmphasizedEasing
import com.litephone.app.ui.theme.MdSpacing
import com.litephone.app.ui.theme.PillShape
import com.litephone.app.ui.theme.RollingCountdownText
import com.litephone.app.ui.theme.tabular
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusHubScreen(
    uiState: LitePhoneUiState,
    onLaunchApp: (String, String?) -> Unit,
    onLaunchDialer: () -> Unit,
    onExtendFifteenMinutes: () -> Unit,
    onOpenEmergencyExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Hardware/gesture back must never dismiss Focus Hub during an active session.
    BackHandler(enabled = true) {}

    val activeSession = uiState.persisted.activeSession
    val zoneId = remember { ZoneId.systemDefault() }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }

    val currentTimeText = remember(uiState.nowEpochMs) {
        Instant.ofEpochMilli(uiState.nowEpochMs).atZone(zoneId).format(timeFormatter)
    }
    val endsAtText = remember(activeSession?.endEpochMs) {
        activeSession?.let { session ->
            "Ends at ${Instant.ofEpochMilli(session.endEpochMs).atZone(zoneId).format(timeFormatter)}"
        }
    }
    val countdownText = remember(uiState.remainingMs) {
        formatFocusCountdown(uiState.remainingMs)
    }

    val animatedProgress by animateFloatAsState(
        targetValue = uiState.progressFraction.coerceIn(0f, 1f),
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "focusHubProgress",
    )
    val pulseTransition = rememberInfiniteTransition(label = "focusPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_400, easing = ExpressiveEmphasizedEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "focusDotScale",
    )
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_400, easing = ExpressiveEmphasizedEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "focusDotAlpha",
    )

    val dialerLabel = uiState.defaultDialerLabel.ifBlank { "Phone" }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        ExpressiveAdaptiveContainer(
            maxWidth = 640.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = MdSpacing.lg, vertical = MdSpacing.md),
            ) {
            // Calm expressive top row: live time + status pills
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = currentTimeText,
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 6.dp),
                )

                if (endsAtText != null) {
                    FocusStatusPill(
                        text = endsAtText,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (activeSession?.dndSnapshot?.appliedByLitePhone == true) {
                    FocusStatusPill(
                        text = "DND on",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }

                val blockedCount = activeSession?.blockedAttempts ?: 0
                if (blockedCount > 0) {
                    FocusStatusPill(
                        text = "$blockedCount paused",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Expressive Hero Timer
            ExpressiveHeroCard(
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MdSpacing.lg, vertical = MdSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .graphicsLayer {
                                    scaleX = pulseScale
                                    scaleY = pulseScale
                                    alpha = pulseAlpha
                                }
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                        Text(
                            text = "Lite Mode",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    RollingCountdownText(
                        text = countdownText,
                        style = MaterialTheme.typography.displayLargeEmphasized.tabular(),
                        color = MaterialTheme.colorScheme.onSurface,
                        rollUp = false,
                    )

                    LinearWavyProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                }
            }

            Spacer(modifier = Modifier.height(MdSpacing.lg))

            ExpressiveSectionHeader(
                title = "Available apps",
                modifier = Modifier.padding(bottom = MdSpacing.xs),
            )

            // Strictly text-only allowed apps list (zero app icons)
            val totalAppRows = 1 + uiState.allowedAppInfos.size
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                contentPadding = PaddingValues(bottom = MdSpacing.sm),
            ) {
                item(key = "__essential_dialer__") {
                    TextOnlyAppRow(
                        index = 0,
                        count = totalAppRows,
                        label = dialerLabel,
                        tag = "Calls",
                        onClick = onLaunchDialer,
                    )
                }

                itemsIndexed(
                    items = uiState.allowedAppInfos,
                    key = { _, it -> it.packageName },
                ) { idx, app ->
                    TextOnlyAppRow(
                        index = idx + 1,
                        count = totalAppRows,
                        label = app.label,
                        tag = null,
                        onClick = { onLaunchApp(app.packageName, app.activityName) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(MdSpacing.sm))

            // Quiet bottom controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = onExtendFifteenMinutes,
                    shape = PillShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = "+15 min",
                        style = MaterialTheme.typography.labelLargeEmphasized.tabular(),
                    )
                }

                if (activeSession?.strictLockMode == true) {
                    FocusStatusPill(
                        text = "Strict lock active",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    TextButton(
                        onClick = onOpenEmergencyExit,
                        shape = PillShape,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    ) {
                        Text(
                            text = "Emergency exit",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun FocusStatusPill(
    text: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = PillShape,
        color = containerColor,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.tabular(),
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun TextOnlyAppRow(
    index: Int,
    count: Int,
    label: String,
    tag: String?,
    onClick: () -> Unit,
) {
    ExpressiveGroupItem(
        index = index,
        count = count,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (tag != null) {
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
    }
}

private fun formatFocusCountdown(remainingMs: Long): String {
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
