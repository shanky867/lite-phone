package com.litephone.app.ui.screens

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.TimePickerDisplayMode
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.litephone.app.domain.AwarenessCalculator
import com.litephone.app.domain.InsightsCalculator
import com.litephone.app.domain.model.DailyFocusPoint
import com.litephone.app.domain.model.SessionOutcome
import com.litephone.app.domain.model.SessionRecord
import com.litephone.app.domain.model.TimeOfDayFocusBucket
import com.litephone.app.ui.LitePhoneUiState
import com.litephone.app.ui.theme.PillShape
import com.litephone.app.ui.theme.RollingCountdownText
import com.litephone.app.ui.theme.expressiveTabTransition
import com.litephone.app.ui.theme.tabular
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class FocusScheduleMode {
    DURATION,
    UNTIL_TIME,
}

private data class DurationPreset(
    val id: String,
    val label: String,
    val durationMs: Long,
)

private val DURATION_PRESETS = listOf(
    DurationPreset("15m", "15m", 15 * 60_000L),
    DurationPreset("25m", "25m", 25 * 60_000L),
    DurationPreset("30m", "30m", 30 * 60_000L),
    DurationPreset("45m", "45m", 45 * 60_000L),
    DurationPreset("1h", "1h", 60 * 60_000L),
    DurationPreset("2h", "2h", 120 * 60_000L),
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FocusPage(
    uiState: LitePhoneUiState,
    onStartDurationSession: (Long) -> Unit,
    onStartUntilTimeSession: (Long) -> Unit,
    onSetDailyFocusGoalMinutes: (Int) -> Unit,
    onOpenPermissions: () -> Unit,
    resolveAppLabel: (String) -> String,
    onSetStrictLockMode: (Boolean) -> Unit = {},
    onSetScreenTimeGoalMinutes: (Int) -> Unit = {},
    onSetEndOfDayReflection: (Boolean) -> Unit = {},
    onToggleBedtimeMode: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    var scheduleMode by rememberSaveable { mutableStateOf(FocusScheduleMode.DURATION) }
    var selectedDurationMs by rememberSaveable { mutableLongStateOf(45 * 60_000L) }
    var isCustomDuration by rememberSaveable { mutableStateOf(false) }
    var showCustomDurationDialog by rememberSaveable { mutableStateOf(false) }

    val initialTargetTime = remember {
        val zone = ZoneId.systemDefault()
        val future = Instant.ofEpochMilli(System.currentTimeMillis() + 60 * 60_000L)
            .atZone(zone)
        val roundedMin = ((future.minute + 4) / 5) * 5
        if (roundedMin >= 60) {
            val rolled = future.plusHours(1).withMinute(0)
            rolled.hour to rolled.minute
        } else {
            future.hour to roundedMin
        }
    }
    var targetHour by rememberSaveable { mutableIntStateOf(initialTargetTime.first) }
    var targetMinute by rememberSaveable { mutableIntStateOf(initialTargetTime.second) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var timePickerDisplayMode by remember { mutableStateOf(TimePickerDisplayMode.Picker) }

    var showHistorySheet by rememberSaveable { mutableStateOf(false) }
    var showDailyGoalDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    text = "Focus",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            item {
                HeroFocusCard(
                    uiState = uiState,
                    scheduleMode = scheduleMode,
                    onScheduleModeChange = { scheduleMode = it },
                    selectedDurationMs = selectedDurationMs,
                    isCustomDuration = isCustomDuration,
                    onSelectPreset = { preset ->
                        isCustomDuration = false
                        selectedDurationMs = preset.durationMs
                    },
                    onOpenCustomDuration = { showCustomDurationDialog = true },
                    targetHour = targetHour,
                    targetMinute = targetMinute,
                    onOpenTimePicker = { showTimePicker = true },
                    onSetStrictLockMode = onSetStrictLockMode,
                    onStartFocus = {
                        if (!uiState.permissions.accessibilityEnabled) {
                            onOpenPermissions()
                        } else if (scheduleMode == FocusScheduleMode.DURATION) {
                            onStartDurationSession(selectedDurationMs)
                        } else {
                            val endEpoch = computeUntilEndEpochMs(
                                nowEpochMs = uiState.nowEpochMs,
                                hour = targetHour,
                                minute = targetMinute,
                            ).first
                            onStartUntilTimeSession(endEpoch)
                        }
                    },
                )
            }

            item {
                FocusInsightsCard(
                    uiState = uiState,
                    resolveAppLabel = resolveAppLabel,
                    onOpenDailyGoal = { showDailyGoalDialog = true },
                    onShowAllHistory = { showHistorySheet = true },
                )
            }

            item {
                BedtimeModeCard(
                    uiState = uiState,
                    onToggleBedtimeMode = onToggleBedtimeMode,
                )
            }

            item {
                AwarenessAndTrendsCard(
                    uiState = uiState,
                    onSetScreenTimeGoalMinutes = onSetScreenTimeGoalMinutes,
                    onSetEndOfDayReflection = onSetEndOfDayReflection,
                )
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showCustomDurationDialog) {
        CustomDurationDialog(
            initialDurationMs = selectedDurationMs,
            onDismiss = { showCustomDurationDialog = false },
            onConfirm = { newDurationMs ->
                selectedDurationMs = newDurationMs
                isCustomDuration = true
                showCustomDurationDialog = false
            },
        )
    }

    if (showDailyGoalDialog) {
        SettingsDailyGoalDialog(
            initialGoalMinutes = uiState.persisted.dailyFocusGoalMinutes,
            onDismiss = { showDailyGoalDialog = false },
            onConfirm = { newGoalMinutes ->
                onSetDailyFocusGoalMinutes(newGoalMinutes)
                showDailyGoalDialog = false
            },
        )
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = targetHour,
            initialMinute = targetMinute,
            is24Hour = DateFormat.is24HourFormat(context),
        )
        TimePickerDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        targetHour = timePickerState.hour
                        targetMinute = timePickerState.minute
                        showTimePicker = false
                    },
                ) {
                    Text("Set time")
                }
            },
            title = {
                TimePickerDialogDefaults.Title(displayMode = timePickerDisplayMode)
            },
            modeToggleButton = {
                TimePickerDialogDefaults.DisplayModeToggle(
                    onDisplayModeChange = {
                        timePickerDisplayMode = if (timePickerDisplayMode == TimePickerDisplayMode.Picker) {
                            TimePickerDisplayMode.Input
                        } else {
                            TimePickerDisplayMode.Picker
                        }
                    },
                    displayMode = timePickerDisplayMode,
                )
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel")
                }
            },
        ) {
            if (timePickerDisplayMode == TimePickerDisplayMode.Input) {
                TimeInput(state = timePickerState)
            } else {
                TimePicker(state = timePickerState)
            }
        }
    }

    if (showHistorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            sheetState = sheetState,
        ) {
            SessionHistorySheetContent(
                history = uiState.persisted.history,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroFocusCard(
    uiState: LitePhoneUiState,
    scheduleMode: FocusScheduleMode,
    onScheduleModeChange: (FocusScheduleMode) -> Unit,
    selectedDurationMs: Long,
    isCustomDuration: Boolean,
    onSelectPreset: (DurationPreset) -> Unit,
    onOpenCustomDuration: () -> Unit,
    targetHour: Int,
    targetMinute: Int,
    onOpenTimePicker: () -> Unit,
    onSetStrictLockMode: (Boolean) -> Unit = {},
    onStartFocus: () -> Unit,
) {
    val context = LocalContext.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            ButtonGroup(
                overflowIndicator = { ButtonGroupDefaults.OverflowIndicator(menuState = it) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                toggleableItem(
                    checked = scheduleMode == FocusScheduleMode.DURATION,
                    label = "Duration",
                    onCheckedChange = { checked ->
                        if (checked) onScheduleModeChange(FocusScheduleMode.DURATION)
                    },
                    weight = 1f,
                )
                toggleableItem(
                    checked = scheduleMode == FocusScheduleMode.UNTIL_TIME,
                    label = "Until Time",
                    onCheckedChange = { checked ->
                        if (checked) onScheduleModeChange(FocusScheduleMode.UNTIL_TIME)
                    },
                    weight = 1f,
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            val motionScheme = MaterialTheme.motionScheme
            AnimatedContent(
                targetState = scheduleMode,
                transitionSpec = {
                    val dir = if (targetState == FocusScheduleMode.UNTIL_TIME) 1 else -1
                    expressiveTabTransition(motionScheme, dir)
                },
                label = "scheduleModeSwitch",
            ) { mode ->
                if (mode == FocusScheduleMode.DURATION) {
                    val endTimeFormatted = remember(uiState.nowEpochMs, selectedDurationMs, context) {
                        formatClockTime(context, uiState.nowEpochMs + selectedDurationMs)
                    }
                    val durationHuman = remember(selectedDurationMs) {
                        formatDurationHuman(selectedDurationMs)
                    }

                    Column {
                        RollingCountdownText(
                            text = durationHuman,
                            style = MaterialTheme.typography.displaySmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Focus for $durationHuman · until $endTimeFormatted",
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val presetColors = ToggleButtonDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                checkedContainerColor = MaterialTheme.colorScheme.primary,
                                checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                            )

                            DURATION_PRESETS.forEach { preset ->
                                val checked = !isCustomDuration && selectedDurationMs == preset.durationMs
                                ToggleButton(
                                    checked = checked,
                                    onCheckedChange = { onSelectPreset(preset) },
                                    buttonSize = ToggleButtonSize.Small,
                                    shapes = ToggleButtonDefaults.shapesFor(ToggleButtonSize.Small),
                                    colors = presetColors,
                                ) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelLarge.tabular(),
                                    )
                                }
                            }

                            ToggleButton(
                                checked = isCustomDuration,
                                onCheckedChange = { onOpenCustomDuration() },
                                buttonSize = ToggleButtonSize.Small,
                                shapes = ToggleButtonDefaults.shapesFor(ToggleButtonSize.Small),
                                colors = presetColors,
                            ) {
                                Text(
                                    text = "Custom",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                } else {
                    val (untilEpochMs, rollsTomorrow) = remember(uiState.nowEpochMs, targetHour, targetMinute) {
                        computeUntilEndEpochMs(uiState.nowEpochMs, targetHour, targetMinute)
                    }
                    val untilDurationMs = (untilEpochMs - uiState.nowEpochMs).coerceAtLeast(60_000L)
                    val formattedTargetClock = remember(untilEpochMs, context) {
                        formatClockTime(context, untilEpochMs)
                    }

                    Column {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .clickable(onClick = onOpenTimePicker),
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(
                                        text = if (rollsTomorrow) "Ends tomorrow at" else "Ends today at",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = formattedTargetClock,
                                        style = MaterialTheme.typography.displaySmall.tabular(),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Surface(
                                    shape = PillShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Pick time",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Focus for ${formatDurationHuman(untilDurationMs)} · until $formattedTargetClock",
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        onSetStrictLockMode(!uiState.persisted.strictLockModeDefault)
                    }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Strict lock mode",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Disables Emergency Exit until the timer finishes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = uiState.persisted.strictLockModeDefault,
                    onCheckedChange = onSetStrictLockMode,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onStartFocus,
                shape = PillShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Start Lite Mode",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun FocusInsightsCard(
    uiState: LitePhoneUiState,
    resolveAppLabel: (String) -> String,
    onOpenDailyGoal: () -> Unit,
    onShowAllHistory: () -> Unit,
) {
    val context = LocalContext.current
    val insights = uiState.insights
    val recentPreview = insights.recentSessions.take(3)
    val goalMinutes = uiState.persisted.dailyFocusGoalMinutes.coerceAtLeast(15)
    val todayMinutes = insights.todayFocusedMinutes.coerceAtLeast(0)
    val goalProgressRaw = (todayMinutes.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)
    val animatedGoalProgress by animateFloatAsState(
        targetValue = goalProgressRaw,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "dailyFocusGoalProgress",
    )
    val goalPercent = ((todayMinutes.toDouble() / goalMinutes.toDouble()) * 100.0)
        .roundToInt()
        .coerceAtLeast(0)

    val weeklySeries = remember(insights.weeklyDays, uiState.persisted.history, uiState.nowEpochMs) {
        if (insights.weeklyDays.isNotEmpty()) {
            insights.weeklyDays
        } else {
            InsightsCalculator.buildSevenDaySeries(uiState.persisted.history, uiState.nowEpochMs)
        }
    }

    val timeBuckets = remember(insights.timeOfDayBuckets) {
        if (insights.timeOfDayBuckets.isNotEmpty()) {
            insights.timeOfDayBuckets
        } else {
            InsightsCalculator.defaultTimeOfDayBuckets()
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Focus stats",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Surface(
                    modifier = Modifier
                        .clip(PillShape)
                        .clickable(onClick = onOpenDailyGoal),
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Flag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Goal: ${formatMinutesCompact(goalMinutes)}",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Radial Daily Goal Gauge + KPI tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                DailyGoalArcGauge(
                    progress = animatedGoalProgress,
                    percentText = "$goalPercent%",
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (todayMinutes >= goalMinutes) {
                            "Daily goal reached · ${formatMinutesCompact(todayMinutes)} / ${formatMinutesCompact(goalMinutes)}"
                        } else {
                            "${formatMinutesCompact(todayMinutes)} / ${formatMinutesCompact(goalMinutes)} · $goalPercent%"
                        },
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InsightMetricTile(
                            label = "Today",
                            value = formatMinutesCompact(insights.todayFocusedMinutes),
                            modifier = Modifier.weight(1f),
                        )
                        InsightMetricTile(
                            label = "Streak",
                            value = "${insights.currentStreakDays}d",
                            modifier = Modifier.weight(1f),
                        )
                        InsightMetricTile(
                            label = "Blocked",
                            value = insights.todayBlockedAttempts.toString(),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Graph 1: 7-Day Bar + Trend Line Chart
            WeeklyFocusChartSection(
                weeklyDays = weeklySeries,
                weekTotalMinutes = insights.weekTotalFocusedMinutes,
                dailyGoalMinutes = goalMinutes,
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Graph 2: Time-of-Day Rhythm Distribution Graph
            TimeOfDayRhythmGraph(
                buckets = timeBuckets,
            )

            // Graph 3: Top Paused Apps Horizontal Bar Graph
            if (insights.topBlockedApps.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Top paused apps",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))
                val maxBlocked = insights.topBlockedApps.maxOf { it.count }.coerceAtLeast(1)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    insights.topBlockedApps.forEach { stat ->
                        val label = resolveAppLabel(stat.packageName)
                        val ratio = (stat.count.toFloat() / maxBlocked.toFloat()).coerceIn(0.08f, 1f)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${stat.count} paused",
                                        style = MaterialTheme.typography.labelMedium.tabular(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(PillShape),
                                    color = MaterialTheme.colorScheme.tertiary,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                )
                            }
                        }
                    }
                }
            }

            if (recentPreview.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Recent sessions",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (insights.recentSessions.size > 3 || uiState.persisted.history.size > 3) {
                        TextButton(onClick = onShowAllHistory) {
                            Text("See all (${uiState.persisted.history.size})")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recentPreview.forEach { record ->
                        SessionRecordRow(
                            record = record,
                            context = context,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyGoalArcGauge(
    progress: Float,
    percentText: String,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Box(
        modifier = Modifier.size(84.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 9.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            drawArc(
                color = primaryColor,
                startAngle = 135f,
                sweepAngle = 270f * progress.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
        Text(
            text = percentText,
            style = MaterialTheme.typography.titleMedium.tabular(),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun WeeklyFocusChartSection(
    weeklyDays: List<DailyFocusPoint>,
    weekTotalMinutes: Int,
    dailyGoalMinutes: Int,
) {
    val maxScaleMinutes = maxOf(
        dailyGoalMinutes,
        weeklyDays.maxOfOrNull { it.focusedMinutes } ?: 0,
        30,
    )
    val barColorToday = MaterialTheme.colorScheme.primary
    val barColorPast = MaterialTheme.colorScheme.secondaryContainer
    val barColorEmpty = MaterialTheme.colorScheme.surfaceContainerHighest
    val trendLineColor = MaterialTheme.colorScheme.primary
    val goalLineColor = MaterialTheme.colorScheme.outlineVariant

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Last 7 days",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Week: ${formatMinutesCompact(weekTotalMinutes)}",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp),
            ) {
                val count = weeklyDays.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.44f).coerceAtLeast(8.dp.toPx())
                val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

                val goalRatio = (dailyGoalMinutes.toFloat() / maxScaleMinutes.toFloat()).coerceIn(0f, 1f)
                val goalY = size.height * (1f - goalRatio)
                drawLine(
                    color = goalLineColor,
                    start = Offset(0f, goalY),
                    end = Offset(size.width, goalY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                )

                val trendPath = Path()
                val pointOffsets = ArrayList<Offset>(count)

                weeklyDays.forEachIndexed { index, point ->
                    val fraction = (point.focusedMinutes.toFloat() / maxScaleMinutes.toFloat())
                        .coerceIn(0f, 1f)
                    val barHeight = if (point.focusedMinutes <= 0) {
                        6.dp.toPx()
                    } else {
                        (size.height * fraction).coerceAtLeast(10.dp.toPx())
                    }
                    val centerX = index * slotWidth + slotWidth / 2f
                    val left = centerX - barWidth / 2f
                    val top = size.height - barHeight
                    val fillColor = when {
                        point.focusedMinutes <= 0 -> barColorEmpty
                        point.isToday -> barColorToday
                        else -> barColorPast
                    }
                    drawRoundRect(
                        color = fillColor,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = corner,
                    )

                    val pointY = (size.height - (size.height * fraction)).coerceIn(4.dp.toPx(), size.height - 4.dp.toPx())
                    val pt = Offset(centerX, pointY)
                    pointOffsets.add(pt)
                    if (index == 0) {
                        trendPath.moveTo(pt.x, pt.y)
                    } else {
                        trendPath.lineTo(pt.x, pt.y)
                    }
                }

                if (weeklyDays.any { it.focusedMinutes > 0 }) {
                    drawPath(
                        path = trendPath,
                        color = trendLineColor.copy(alpha = 0.75f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                    )
                    pointOffsets.forEach { pt ->
                        drawCircle(
                            color = trendLineColor,
                            radius = 3.dp.toPx(),
                            center = pt,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                weeklyDays.forEach { point ->
                    Text(
                        text = point.dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (point.isToday) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeOfDayRhythmGraph(
    buckets: List<TimeOfDayFocusBucket>,
) {
    val maxBucketMinutes = (buckets.maxOfOrNull { it.focusedMinutes } ?: 0).coerceAtLeast(30)
    val activeColor = MaterialTheme.colorScheme.tertiary
    val emptyColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Focus rhythm by time of day",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val peak = buckets.maxByOrNull { it.focusedMinutes }?.takeIf { it.focusedMinutes > 0 }
                if (peak != null) {
                    Text(
                        text = "Peak: ${peak.label}",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
            ) {
                val count = buckets.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.52f).coerceAtLeast(10.dp.toPx())
                val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

                buckets.forEachIndexed { index, bucket ->
                    val ratio = (bucket.focusedMinutes.toFloat() / maxBucketMinutes.toFloat())
                        .coerceIn(0f, 1f)
                    val barHeight = if (bucket.focusedMinutes <= 0) {
                        5.dp.toPx()
                    } else {
                        (size.height * ratio).coerceAtLeast(9.dp.toPx())
                    }
                    val left = index * slotWidth + (slotWidth - barWidth) / 2f
                    val top = size.height - barHeight
                    drawRoundRect(
                        color = if (bucket.focusedMinutes > 0) activeColor else emptyColor,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = corner,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                buckets.forEach { bucket ->
                    Text(
                        text = bucket.label,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun InsightMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SessionRecordRow(
    record: SessionRecord,
    context: Context,
) {
    val isCompleted = record.outcome == SessionOutcome.COMPLETED
    val endTime = remember(record.endEpochMs, context) {
        DateFormat.getTimeFormat(context).format(Date(record.endEpochMs))
    }
    val dateStr = remember(record.endEpochMs, context) {
        DateFormat.getMediumDateFormat(context).format(Date(record.endEpochMs))
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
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
                    text = if (isCompleted) "Focus complete" else "Ended early",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isCompleted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                Text(
                    text = "$dateStr · $endTime",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatDurationHuman(record.actualDurationMs),
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (record.blockedAttempts > 0) {
                    Text(
                        text = "${record.blockedAttempts} paused",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomDurationDialog(
    initialDurationMs: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    val totalInitialMinutes = (initialDurationMs / 60_000L).toInt().coerceIn(5, 720)
    var hours by remember { mutableIntStateOf(totalInitialMinutes / 60) }
    var minutes by remember { mutableIntStateOf(totalInitialMinutes % 60) }
    val totalMinutes = (hours * 60) + minutes

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Custom duration",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DurationStepperColumn(
                        label = "Hours",
                        value = hours,
                        onDecrement = {
                            if (hours > 0) hours -= 1
                        },
                        onIncrement = {
                            if (hours < 12) hours += 1
                        },
                    )
                    DurationStepperColumn(
                        label = "Minutes",
                        value = minutes,
                        onDecrement = {
                            minutes = if (minutes >= 5) minutes - 5 else 55
                        },
                        onIncrement = {
                            minutes = (minutes + 5) % 60
                        },
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (totalMinutes > 0) {
                        "Total: ${formatDurationHuman(totalMinutes * 60_000L)}"
                    } else {
                        "Choose at least 1 minute"
                    },
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = if (totalMinutes > 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = totalMinutes >= 1,
                onClick = { onConfirm(totalMinutes * 60_000L) },
            ) {
                Text("Set duration")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun DurationStepperColumn(
    label: String,
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        FilledTonalIconButton(onClick = onIncrement) {
            Icon(Icons.Rounded.Add, contentDescription = "Increase $label")
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value.toString().padStart(2, '0'),
            style = MaterialTheme.typography.headlineMedium.tabular(),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(4.dp))
        FilledTonalIconButton(onClick = onDecrement) {
            Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label")
        }
    }
}

@Composable
private fun SessionHistorySheetContent(
    history: List<SessionRecord>,
) {
    val context = LocalContext.current
    val sorted = remember(history) {
        history.sortedByDescending { it.endEpochMs }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
    ) {
        Text(
            text = "Recent sessions",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(modifier = Modifier.height(14.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(sorted, key = { it.id }) { record ->
                SessionRecordRow(
                    record = record,
                    context = context,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BedtimeModeCard(
    uiState: LitePhoneUiState,
    onToggleBedtimeMode: (Boolean) -> Unit,
) {
    val persisted = uiState.persisted
    val scheduleText = remember(
        persisted.bedtimeStartHour,
        persisted.bedtimeStartMinute,
        persisted.bedtimeEndHour,
        persisted.bedtimeEndMinute,
    ) {
        String.format(
            Locale.getDefault(),
            "%02d:%02d – %02d:%02d",
            persisted.bedtimeStartHour,
            persisted.bedtimeStartMinute,
            persisted.bedtimeEndHour,
            persisted.bedtimeEndMinute,
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Bedtime,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Bedtime mode",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Phone & Clock only · Schedule $scheduleText",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = persisted.bedtimeModeEnabled,
                onCheckedChange = onToggleBedtimeMode,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AwarenessAndTrendsCard(
    uiState: LitePhoneUiState,
    onSetScreenTimeGoalMinutes: (Int) -> Unit,
    onSetEndOfDayReflection: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val persisted = uiState.persisted
    val today = remember(uiState.nowEpochMs) {
        Instant.ofEpochMilli(uiState.nowEpochMs).atZone(ZoneId.systemDefault()).toLocalDate()
    }
    val todayIso = today.toString()
    val todayRecord = persisted.awarenessHistory[todayIso]
    val streakDays = remember(persisted.awarenessHistory, persisted.screenTimeGoalMinutes, today) {
        AwarenessCalculator.screenTimeUnderGoalStreak(
            history = persisted.awarenessHistory,
            goalMinutes = persisted.screenTimeGoalMinutes,
            today = today,
        )
    }
    val firstUnlockLabel = remember(todayRecord?.firstUnlockEpochMs, context) {
        todayRecord?.firstUnlockEpochMs?.let { DateFormat.getTimeFormat(context).format(Date(it)) } ?: "—"
    }
    var trendDays by rememberSaveable { mutableIntStateOf(7) }
    val trendApps = if (trendDays == 7) uiState.topApps7d else uiState.topApps30d
    val maxDurationMs = trendApps.maxOfOrNull { it.durationMs }?.coerceAtLeast(1L) ?: 1L

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Phone awareness",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${streakDays}d under goal",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AwarenessStatColumn(
                    label = "Pickups",
                    value = (todayRecord?.pickups ?: 0).toString(),
                )
                AwarenessStatColumn(
                    label = "First unlock",
                    value = firstUnlockLabel,
                )
                AwarenessStatColumn(
                    label = "Daily goal",
                    value = "${persisted.screenTimeGoalMinutes / 60}h ${persisted.screenTimeGoalMinutes % 60}m",
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(90, 120, 180, 240).forEach { goalMins ->
                    FilterChip(
                        selected = persisted.screenTimeGoalMinutes == goalMins,
                        onClick = { onSetScreenTimeGoalMinutes(goalMins) },
                        label = {
                            Text(
                                text = "${goalMins / 60}h${if (goalMins % 60 == 0) "" else " ${goalMins % 60}m"}",
                                style = MaterialTheme.typography.labelSmall.tabular(),
                            )
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "App trends",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = trendDays == 7,
                        onClick = { trendDays = 7 },
                        label = { Text("7d") },
                    )
                    FilterChip(
                        selected = trendDays == 30,
                        onClick = { trendDays = 30 },
                        label = { Text("30d") },
                    )
                }
            }

            if (trendApps.isEmpty()) {
                Text(
                    text = "Usage trends appear once Usage Access has recorded data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val motionScheme = MaterialTheme.motionScheme
                trendApps.take(5).forEach { entry ->
                    val ratio = (entry.durationMs.toFloat() / maxDurationMs.toFloat()).coerceIn(0f, 1f)
                    val animatedRatio by animateFloatAsState(
                        targetValue = ratio,
                        animationSpec = motionScheme.defaultEffectsSpec(),
                        label = "trendBar_${entry.packageName}",
                    )
                    val hrs = entry.minutes / 60
                    val mins = entry.minutes % 60
                    val durLabel = if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = entry.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = durLabel,
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { animatedRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(PillShape),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Was today's screen time worth it?",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = todayRecord?.reflectionWorthIt == true,
                        onClick = { onSetEndOfDayReflection(true) },
                        label = { Text("Yes, intentional") },
                    )
                    FilterChip(
                        selected = todayRecord?.reflectionWorthIt == false,
                        onClick = { onSetEndOfDayReflection(false) },
                        label = { Text("Not really") },
                    )
                }
            }
        }
    }
}

@Composable
private fun AwarenessStatColumn(
    label: String,
    value: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.tabular(),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
