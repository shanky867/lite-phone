package com.litephone.app.ui.screens

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.litephone.app.domain.model.SessionOutcome
import com.litephone.app.domain.model.SessionRecord
import com.litephone.app.ui.components.ExpressiveAdaptiveContainer
import com.litephone.app.ui.components.ExpressiveHeroCard
import com.litephone.app.ui.components.ExpressiveShapeBadge
import com.litephone.app.ui.theme.MdSpacing
import com.litephone.app.ui.theme.PillShape
import com.litephone.app.ui.theme.tabular
import java.util.Date

@Composable
fun SessionSummaryScreen(
    summary: SessionRecord,
    currentStreakDays: Int,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = true) {
        onDone()
    }

    val context = LocalContext.current
    val isCompleted = summary.outcome == SessionOutcome.COMPLETED
    val timeRangeText = remember(summary.startEpochMs, summary.endEpochMs, context) {
        val formatter = DateFormat.getTimeFormat(context)
        "${formatter.format(Date(summary.startEpochMs))} – ${formatter.format(Date(summary.endEpochMs))}"
    }
    val focusedDurationText = remember(summary.actualDurationMs) {
        formatSummaryDuration(summary.actualDurationMs)
    }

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
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = MdSpacing.lg, vertical = 28.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(MdSpacing.sm))

                ExpressiveHeroCard(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MdSpacing.lg, vertical = MdSpacing.xl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val motionScheme = MaterialTheme.motionScheme
                        val badgeScale = remember { Animatable(0.6f) }
                        LaunchedEffect(summary.id) {
                            badgeScale.animateTo(
                                targetValue = 1f,
                                animationSpec = motionScheme.slowSpatialSpec(),
                            )
                        }
                        ExpressiveShapeBadge(
                            shape = MaterialShapes.Cookie9Sided.toShape(),
                            size = 76.dp,
                            containerColor = if (isCompleted) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            contentColor = if (isCompleted) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.graphicsLayer {
                                scaleX = badgeScale.value
                                scaleY = badgeScale.value
                            },
                        ) {
                            Icon(
                                imageVector = if (isCompleted) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.PauseCircle
                                },
                                contentDescription = null,
                                modifier = Modifier.size(36.dp),
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Text(
                            text = if (isCompleted) "Focus complete" else "Session ended early",
                            style = MaterialTheme.typography.headlineMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(modifier = Modifier.height(MdSpacing.xs))

                        Text(
                            text = if (isCompleted) {
                                "Your focus window finished cleanly. Welcome back."
                            } else {
                                "Every mindful stretch still supports calmer habits."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Surface(
                            shape = PillShape,
                            color = if (currentStreakDays > 0) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = MdSpacing.md, vertical = MdSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = if (currentStreakDays > 0) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when (currentStreakDays) {
                                        0 -> "Complete a session to start a streak"
                                        1 -> "1-day streak"
                                        else -> "$currentStreakDays-day streak"
                                    },
                                    style = MaterialTheme.typography.labelLargeEmphasized.tabular(),
                                    color = if (currentStreakDays > 0) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(MdSpacing.lg))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            SummaryMetricTile(
                                icon = Icons.Rounded.Timer,
                                value = focusedDurationText,
                                label = "Focused",
                                modifier = Modifier.weight(1f),
                            )
                            SummaryMetricTile(
                                icon = Icons.Rounded.Block,
                                value = summary.blockedAttempts.toString(),
                                label = if (summary.blockedAttempts == 1) {
                                    "Distraction paused"
                                } else {
                                    "Distractions paused"
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Spacer(modifier = Modifier.height(MdSpacing.md))

                        Text(
                            text = timeRangeText,
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(MdSpacing.lg))

                Button(
                    onClick = onDone,
                    shape = PillShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                ) {
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.labelLargeEmphasized,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricTile(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = MdSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.height(MdSpacing.xs))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmallEmphasized.tabular(),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun formatSummaryDuration(durationMs: Long): String {
    val safeMs = durationMs.coerceAtLeast(0L)
    val totalMinutes = safeMs / 60_000L
    if (totalMinutes < 1L) {
        val seconds = (safeMs / 1_000L).coerceAtLeast(0L)
        return "$seconds sec"
    }
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
        hours > 0L -> "${hours}h"
        else -> "$minutes min"
    }
}
