package com.litephone.app.ui.screens

import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.litephone.app.domain.AwarenessCalculator
import com.litephone.app.domain.CalculatorEngine
import com.litephone.app.ui.LitePhoneUiState
import com.litephone.app.ui.theme.PillShape
import com.litephone.app.ui.theme.expressiveCompactTransition
import com.litephone.app.ui.theme.tabular
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class LiteToolTab {
    QUICK_SETTINGS,
    NOTES,
    HABITS,
    CALC,
    OTPS,
}

/**
 * Unified offline Mini Tools & Quick Settings Hub accessible via the bottom Tools button
 * or swipe-up gesture without cluttering the Niagara home screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiteToolsSheetContent(
    uiState: LitePhoneUiState,
    flashlightOn: Boolean,
    onToggleFlashlight: () -> Unit,
    onSaveNote: (fileName: String?, content: String) -> Unit,
    onDeleteNote: (fileName: String) -> Unit,
    onUpdateScratchpad: (String) -> Unit,
    onAddHabit: (String) -> Unit,
    onToggleHabitToday: (String) -> Unit,
    onDeleteHabit: (String) -> Unit,
    onAddCountdown: (title: String, targetEpochMs: Long) -> Unit,
    onDeleteCountdown: (String) -> Unit,
    onRequestReadSmsPermission: () -> Unit,
) {
    var selectedTab by rememberSaveable { mutableStateOf(LiteToolTab.QUICK_SETTINGS) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Lite Tools",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(
                LiteToolTab.QUICK_SETTINGS to "Quick",
                LiteToolTab.NOTES to "Notes",
                LiteToolTab.HABITS to "Habits",
                LiteToolTab.CALC to "Calc",
                LiteToolTab.OTPS to "OTPs",
            ).forEach { (tab, label) ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    label = { Text(label) },
                    shape = PillShape,
                )
            }
        }

        val motionScheme = MaterialTheme.motionScheme
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = { expressiveCompactTransition(motionScheme) },
            label = "liteToolsTabSwitch",
        ) { tab ->
            when (tab) {
                LiteToolTab.QUICK_SETTINGS -> QuickSettingsToolPane(
                    flashlightOn = flashlightOn,
                    onToggleFlashlight = onToggleFlashlight,
                )

                LiteToolTab.NOTES -> NotesAndScratchpadToolPane(
                    uiState = uiState,
                    onSaveNote = onSaveNote,
                    onDeleteNote = onDeleteNote,
                    onUpdateScratchpad = onUpdateScratchpad,
                )

                LiteToolTab.HABITS -> HabitsAndCountdownsToolPane(
                    uiState = uiState,
                    onAddHabit = onAddHabit,
                    onToggleHabitToday = onToggleHabitToday,
                    onDeleteHabit = onDeleteHabit,
                    onAddCountdown = onAddCountdown,
                    onDeleteCountdown = onDeleteCountdown,
                )

                LiteToolTab.CALC -> CalculatorAndConverterToolPane()

                LiteToolTab.OTPS -> OtpViewerToolPane(
                    uiState = uiState,
                    onRequestReadSmsPermission = onRequestReadSmsPermission,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickSettingsToolPane(
    flashlightOn: Boolean,
    onToggleFlashlight: () -> Unit,
) {
    val context = LocalContext.current
    val notifManager = remember(context) { context.getSystemService(NotificationManager::class.java) }
    var dndActive by remember {
        mutableStateOf(
            (notifManager?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL) !=
                NotificationManager.INTERRUPTION_FILTER_ALL,
        )
    }

    val initialBrightness = remember(context) {
        runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        }.getOrDefault(128).toFloat() / 255f
    }
    var brightness by remember { mutableFloatStateOf(initialBrightness.coerceIn(0.05f, 1f)) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QuickTilePill(
                icon = if (flashlightOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                label = if (flashlightOn) "Flashlight On" else "Flashlight",
                highlighted = flashlightOn,
                onClick = onToggleFlashlight,
            )
            QuickTilePill(
                icon = Icons.Rounded.DoNotDisturbOn,
                label = if (dndActive) "DND On" else "DND Off",
                highlighted = dndActive,
                onClick = {
                    if (notifManager?.isNotificationPolicyAccessGranted == true) {
                        val next = !dndActive
                        notifManager.setInterruptionFilter(
                            if (next) {
                                NotificationManager.INTERRUPTION_FILTER_PRIORITY
                            } else {
                                NotificationManager.INTERRUPTION_FILTER_ALL
                            },
                        )
                        dndActive = next
                    } else {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                },
                            )
                        }
                    }
                },
            )
            QuickTilePill(
                icon = Icons.Rounded.Wifi,
                label = "Wi-Fi",
                highlighted = false,
                onClick = {
                    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Intent(Settings.Panel.ACTION_WIFI)
                    } else {
                        Intent(Settings.ACTION_WIFI_SETTINGS)
                    }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    runCatching { context.startActivity(intent) }
                },
            )
            QuickTilePill(
                icon = Icons.Rounded.Bluetooth,
                label = "Bluetooth",
                highlighted = false,
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            },
                        )
                    }
                },
            )
            QuickTilePill(
                icon = Icons.Rounded.WifiTethering,
                label = "Hotspot",
                highlighted = false,
                onClick = {
                    val launched = runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            },
                        )
                    }.isSuccess
                    if (!launched) {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_SETTINGS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                },
                            )
                        }
                    }
                },
            )
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Brightness", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${(brightness * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = brightness,
                    onValueChange = { level ->
                        brightness = level
                        if (Settings.System.canWrite(context)) {
                            runCatching {
                                Settings.System.putInt(
                                    context.contentResolver,
                                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
                                )
                                Settings.System.putInt(
                                    context.contentResolver,
                                    Settings.System.SCREEN_BRIGHTNESS,
                                    (level * 255f).toInt().coerceIn(8, 255),
                                )
                            }
                        }
                    },
                )
                if (!Settings.System.canWrite(context)) {
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null),
                                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) },
                                )
                            }
                        },
                    ) {
                        Text("Allow system brightness control")
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickTilePill(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = PillShape,
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = Modifier
            .clip(PillShape)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (highlighted) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotesAndScratchpadToolPane(
    uiState: LitePhoneUiState,
    onSaveNote: (fileName: String?, content: String) -> Unit,
    onDeleteNote: (fileName: String) -> Unit,
    onUpdateScratchpad: (String) -> Unit,
) {
    var mode by rememberSaveable { mutableIntStateOf(0) } // 0 = Markdown Notes, 1 = 24h Scratchpad
    var editingFileName by rememberSaveable { mutableStateOf<String?>(null) }
    var noteDraft by rememberSaveable { mutableStateOf("") }
    var scratchDraft by rememberSaveable(uiState.persisted.scratchpadText) {
        mutableStateOf(uiState.persisted.scratchpadText)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = mode == 0,
                onClick = { mode = 0 },
                label = { Text("Markdown Notes") },
                shape = PillShape,
            )
            FilterChip(
                selected = mode == 1,
                onClick = { mode = 1 },
                label = { Text("24h Scratchpad") },
                shape = PillShape,
            )
        }

        if (mode == 0) {
            OutlinedTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                maxLines = 7,
                shape = RoundedCornerShape(18.dp),
                placeholder = { Text("# Title\nQuick Markdown note...") },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        onSaveNote(editingFileName, noteDraft)
                        editingFileName = null
                        noteDraft = ""
                    },
                    enabled = noteDraft.isNotBlank(),
                    shape = PillShape,
                ) {
                    Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (editingFileName != null) "Update .md" else "Save .md")
                }
                if (editingFileName != null) {
                    TextButton(
                        onClick = {
                            editingFileName = null
                            noteDraft = ""
                        },
                    ) {
                        Text("New note")
                    }
                }
            }

            if (uiState.markdownNotes.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                uiState.markdownNotes.forEach { note ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                editingFileName = note.fileName
                                noteDraft = note.content
                            },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = note.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = note.fileName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onDeleteNote(note.fileName) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete note")
                            }
                        }
                    }
                }
            }
        } else {
            val remainingHours = remember(uiState.persisted.scratchpadUpdatedAtEpochMs, uiState.nowEpochMs) {
                val updated = uiState.persisted.scratchpadUpdatedAtEpochMs
                if (updated <= 0L) 24 else ((24 * 60 * 60_000L - (uiState.nowEpochMs - updated)).coerceAtLeast(0L) / 3_600_000L).toInt()
            }
            Text(
                text = "Auto-clears 24h after last edit · ~${remainingHours}h left",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = scratchDraft,
                onValueChange = {
                    scratchDraft = it
                    onUpdateScratchpad(it)
                },
                modifier = Modifier.fillMaxWidth(),
                minLines = 5,
                maxLines = 9,
                shape = RoundedCornerShape(18.dp),
                placeholder = { Text("Temporary scratchpad — cleared automatically after 24 hours...") },
            )
            if (scratchDraft.isNotEmpty()) {
                TextButton(
                    onClick = {
                        scratchDraft = ""
                        onUpdateScratchpad("")
                    },
                ) {
                    Text("Clear scratchpad now")
                }
            }
        }
    }
}

@Composable
private fun HabitsAndCountdownsToolPane(
    uiState: LitePhoneUiState,
    onAddHabit: (String) -> Unit,
    onToggleHabitToday: (String) -> Unit,
    onDeleteHabit: (String) -> Unit,
    onAddCountdown: (title: String, targetEpochMs: Long) -> Unit,
    onDeleteCountdown: (String) -> Unit,
) {
    var habitDraft by rememberSaveable { mutableStateOf("") }
    var countdownTitle by rememberSaveable { mutableStateOf("") }
    var countdownDays by rememberSaveable { mutableStateOf("14") }
    val today = remember(uiState.nowEpochMs) {
        Instant.ofEpochMilli(uiState.nowEpochMs).atZone(ZoneId.systemDefault()).toLocalDate()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Habit Tracker", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = habitDraft,
                onValueChange = { habitDraft = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = PillShape,
                placeholder = { Text("New daily habit (e.g. Read 20m)") },
            )
            FilledTonalButton(
                onClick = {
                    if (habitDraft.isNotBlank()) {
                        onAddHabit(habitDraft)
                        habitDraft = ""
                    }
                },
                shape = PillShape,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add habit")
            }
        }

        uiState.persisted.habits.forEach { habit ->
            val doneToday = today.toString() in habit.completedDatesIso
            val streak = AwarenessCalculator.habitStreakDays(habit, today)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onToggleHabitToday(habit.id) },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (doneToday) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.RadioButtonUnchecked
                        },
                        contentDescription = null,
                        tint = if (doneToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(habit.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${streak}d streak",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(onClick = { onDeleteHabit(habit.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete habit")
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

        Text("Exam & Deadline Countdowns", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = countdownTitle,
                onValueChange = { countdownTitle = it },
                modifier = Modifier.weight(0.62f),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                placeholder = { Text("Event title") },
            )
            OutlinedTextField(
                value = countdownDays,
                onValueChange = { countdownDays = it.filter { ch -> ch.isDigit() } },
                modifier = Modifier.weight(0.38f),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                placeholder = { Text("Days") },
            )
            FilledTonalButton(
                onClick = {
                    val days = countdownDays.toLongOrNull() ?: 0L
                    if (countdownTitle.isNotBlank() && days > 0L) {
                        val target = today.plusDays(days)
                            .atStartOfDay(ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli()
                        onAddCountdown(countdownTitle, target)
                        countdownTitle = ""
                    }
                },
                shape = PillShape,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add countdown")
            }
        }

        val formatter = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }
        uiState.persisted.countdowns.forEach { ev ->
            val targetDate = Instant.ofEpochMilli(ev.targetEpochMs).atZone(ZoneId.systemDefault()).toLocalDate()
            val daysLeft = (targetDate.toEpochDay() - today.toEpochDay()).coerceAtLeast(0L)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Event,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ev.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${daysLeft}d left · ${targetDate.format(formatter)}",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { onDeleteCountdown(ev.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove countdown")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalculatorAndConverterToolPane() {
    var mode by rememberSaveable { mutableIntStateOf(0) } // 0 = Calc, 1 = Units
    var expr by rememberSaveable { mutableStateOf("") }
    var unitCategory by rememberSaveable { mutableStateOf(CalculatorEngine.UnitCategory.LENGTH) }
    var unitInput by rememberSaveable { mutableStateOf("1") }
    var fromUnit by rememberSaveable { mutableStateOf("km") }
    var toUnit by rememberSaveable { mutableStateOf("mi") }

    val evalResult = remember(expr) { CalculatorEngine.evaluateExpression(expr) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = mode == 0,
                onClick = { mode = 0 },
                label = { Text("Calculator") },
                shape = PillShape,
            )
            FilterChip(
                selected = mode == 1,
                onClick = { mode = 1 },
                label = { Text("Unit Converter") },
                shape = PillShape,
            )
        }

        if (mode == 0) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = expr,
                        onValueChange = { expr = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        placeholder = { Text("e.g. (125 * 4) + 18%") },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = evalResult?.let { "= $it" } ?: if (expr.isBlank()) "0" else "...",
                            style = MaterialTheme.typography.headlineMedium.tabular(),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (evalResult != null) {
                            TextButton(onClick = { expr = evalResult.replace(",", "") }) {
                                Text("Use result")
                            }
                        }
                    }
                }
            }
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CalculatorEngine.UnitCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = unitCategory == cat,
                        onClick = {
                            unitCategory = cat
                            fromUnit = cat.units.first()
                            toUnit = cat.units.getOrElse(1) { cat.units.first() }
                        },
                        label = { Text(cat.label) },
                        shape = PillShape,
                    )
                }
            }

            OutlinedTextField(
                value = unitInput,
                onValueChange = { unitInput = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = PillShape,
                leadingIcon = { Icon(Icons.Rounded.Calculate, contentDescription = null) },
                placeholder = { Text("Value") },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("From", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        unitCategory.units.forEach { u ->
                            FilterChip(
                                selected = fromUnit == u,
                                onClick = { fromUnit = u },
                                label = { Text(u) },
                                shape = PillShape,
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("To", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        unitCategory.units.forEach { u ->
                            FilterChip(
                                selected = toUnit == u,
                                onClick = { toUnit = u },
                                label = { Text(u) },
                                shape = PillShape,
                            )
                        }
                    }
                }
            }

            val parsedVal = unitInput.toDoubleOrNull()
            val converted = parsedVal?.let {
                CalculatorEngine.formatNumber(
                    CalculatorEngine.convertUnit(it, fromUnit, toUnit, unitCategory),
                )
            }
            Text(
                text = if (converted != null) "$unitInput $fromUnit = $converted $toUnit" else "Enter a number",
                style = MaterialTheme.typography.titleLarge.tabular(),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun OtpViewerToolPane(
    uiState: LitePhoneUiState,
    onRequestReadSmsPermission: () -> Unit,
) {
    val context = LocalContext.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!uiState.permissions.readSmsGranted) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Allow SMS Read Access", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Lets Lite Phone show recent SMS verification OTP codes in one clean spot for 1-tap copy.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    FilledTonalButton(onClick = onRequestReadSmsPermission, shape = PillShape) {
                        Text("Grant SMS Read")
                    }
                }
            }
        } else if (uiState.recentOtps.isEmpty()) {
            Row(
                modifier = Modifier.padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.LockClock, contentDescription = null)
                Text(
                    text = "No recent SMS verification codes found.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(uiState.recentOtps) { otp ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                val clipboard = context.getSystemService(ClipboardManager::class.java)
                                clipboard?.setPrimaryClip(ClipData.newPlainText("OTP", otp.code))
                                Toast.makeText(context, "Copied ${otp.code}", Toast.LENGTH_SHORT).show()
                            },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = otp.code,
                                    style = MaterialTheme.typography.headlineSmall.tabular(),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "${otp.sender} · ${otp.body}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy OTP",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

fun toggleDeviceFlashlight(context: Context, currentlyOn: Boolean): Boolean {
    val cameraManager = context.getSystemService(CameraManager::class.java) ?: return false
    return runCatching {
        val camId = cameraManager.cameraIdList.firstOrNull { id ->
            cameraManager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return false
        val target = !currentlyOn
        cameraManager.setTorchMode(camId, target)
        target
    }.getOrDefault(currentlyOn)
}
