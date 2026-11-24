package com.litephone.app.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.litephone.app.domain.BlockingPolicyEngine
import com.litephone.app.domain.HomeAppsOrganizer
import com.litephone.app.domain.WeatherFormatter
import com.litephone.app.domain.model.CitySearchResult
import com.litephone.app.domain.model.DigestNotificationItem
import com.litephone.app.domain.model.DisplayAppInfo
import com.litephone.app.domain.model.HapticIntensity
import com.litephone.app.domain.model.HomeAlignment
import com.litephone.app.domain.model.WeatherConditionType
import com.litephone.app.ui.LitePhoneUiState
import com.litephone.app.ui.theme.PillShape
import com.litephone.app.ui.theme.RollingCountdownText
import com.litephone.app.ui.theme.expressiveCompactTransition
import com.litephone.app.ui.theme.springPressScale
import com.litephone.app.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsHomePage(
    uiState: LitePhoneUiState,
    searchQuery: String,
    isSearchExpanded: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSearchExpandedChange: (Boolean) -> Unit,
    loadAppIcon: suspend (String, String?) -> Drawable?,
    onLaunchApp: (String, String?) -> Unit,
    onLaunchDialer: () -> Unit,
    onOpenClock: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenSettings: () -> Unit,
    onTogglePinPackage: (String) -> Unit,
    onHidePackage: (String) -> Unit,
    onRenamePackage: (String, String) -> Unit,
    onToggleAllowedPackage: (String) -> Unit,
    onToggleMindfulPausePackage: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onUninstallApp: (String) -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRequestActivityRecognition: () -> Unit,
    onRequestCoarseLocation: () -> Unit,
    onRefreshWeather: () -> Unit,
    onUseCurrentLocationWeather: () -> Unit,
    onSearchCities: (String) -> Unit,
    onSelectWeatherCity: (CitySearchResult) -> Unit,
    onClearCitySearch: () -> Unit,
    onSetUseFahrenheit: (Boolean) -> Unit,
    onSetAppDailyLimitMinutes: (String, Int?) -> Unit = { _, _ -> },
    onToggleHardBlockOnLimit: (String) -> Unit = {},
    onDismissInlineNotifications: (String) -> Unit = {},
    onDismissDigestItem: (String) -> Unit = {},
    onClearAllDigest: () -> Unit = {},
    onTriggerNotificationIntent: (String) -> Boolean = { false },
    onRequestNotificationAccess: () -> Unit = {},
    onSetAutoDismissDigest: (Boolean) -> Unit = {},
    onLockScreen: () -> Unit = {},
    onExpandNotificationShade: () -> Unit = {},
    onRequestCalendarPermission: () -> Unit = {},
    onRequestReadSmsPermission: () -> Unit = {},
    onToggleMediaPlayPause: () -> Unit = {},
    onSkipMediaNext: () -> Unit = {},
    onSkipMediaPrevious: () -> Unit = {},
    onAddTask: (String) -> Unit = {},
    onToggleTaskCompleted: (String) -> Unit = {},
    onDeleteTask: (String) -> Unit = {},
    onClearCompletedTasks: () -> Unit = {},
    onSetDailyIntention: (String) -> Unit = {},
    onSaveNote: (String?, String) -> Unit = { _, _ -> },
    onDeleteNote: (String) -> Unit = {},
    onUpdateScratchpad: (String) -> Unit = {},
    onAddHabit: (String) -> Unit = {},
    onToggleHabitToday: (String) -> Unit = {},
    onDeleteHabit: (String) -> Unit = {},
    onAddCountdown: (String, Long) -> Unit = { _, _ -> },
    onDeleteCountdown: (String) -> Unit = {},
    homeResetSignal: Int = 0,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val motionScheme = MaterialTheme.motionScheme

    var actionSheetApp by remember { mutableStateOf<DisplayAppInfo?>(null) }
    var renameTargetApp by remember { mutableStateOf<DisplayAppInfo?>(null) }
    var showWeatherSheet by rememberSaveable { mutableStateOf(false) }
    var showScreenTimeSheet by rememberSaveable { mutableStateOf(false) }
    var showDigestSheet by rememberSaveable { mutableStateOf(false) }
    var showToolsSheet by rememberSaveable { mutableStateOf(false) }
    var showAgendaSheet by rememberSaveable { mutableStateOf(false) }
    var showIntentionDialog by rememberSaveable { mutableStateOf(false) }
    var showTasksInline by rememberSaveable { mutableStateOf(false) }
    var flashlightOn by rememberSaveable { mutableStateOf(false) }
    var isBrowsingAlphabet by rememberSaveable { mutableStateOf(false) }

    fun launchGoogleSearch(rawQuery: String) {
        val q = rawQuery.trim()
        if (q.isEmpty()) return
        val searchUrl = "https://www.google.com/search?q=${Uri.encode(q)}"
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(searchUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
        }
    }

    val pullDownThresholdPx = remember(density) { with(density) { 68.dp.toPx() } }
    val pullDownShadeConnection = remember(
        listState,
        uiState.persisted.swipeDownNotificationsEnabled,
        pullDownThresholdPx,
    ) {
        object : NestedScrollConnection {
            private var accumulatedPullDownPx = 0f
            private var triggeredInGesture = false

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f) {
                    accumulatedPullDownPx = 0f
                    triggeredInGesture = false
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (!uiState.persisted.swipeDownNotificationsEnabled) return Offset.Zero
                val isAtTop = listState.firstVisibleItemIndex == 0 &&
                    listState.firstVisibleItemScrollOffset == 0
                if (source == NestedScrollSource.UserInput && isAtTop && available.y > 0f) {
                    accumulatedPullDownPx += available.y
                    if (!triggeredInGesture && accumulatedPullDownPx >= pullDownThresholdPx) {
                        triggeredInGesture = true
                        accumulatedPullDownPx = 0f
                        onExpandNotificationShade()
                    }
                } else if (!isAtTop) {
                    accumulatedPullDownPx = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                accumulatedPullDownPx = 0f
                triggeredInGesture = false
                return Velocity.Zero
            }
        }
    }

    LaunchedEffect(homeResetSignal) {
        if (homeResetSignal > 0) {
            isBrowsingAlphabet = false
        }
    }

    BackHandler(enabled = isBrowsingAlphabet && searchQuery.isBlank() && !isSearchExpanded) {
        isBrowsingAlphabet = false
        coroutineScope.launch {
            listState.scrollToItem(0)
        }
    }

    val filteredSearchApps = remember(uiState.allVisibleApps, searchQuery) {
        HomeAppsOrganizer.filterVisible(uiState.allVisibleApps, searchQuery)
    }

    // Map each alphabet letter ('★', 'A'..'Z', '#') to its LazyColumn item index when browsing A-Z.
    val letterToListIndex = remember(uiState.alphabeticalApps) {
        val map = LinkedHashMap<Char, Int>()
        map['★'] = 0
        // In A-Z browse mode: 0 is clock header, 1 is "Back to favorites" chip, 2..N are alphabeticalApps
        val cursor = 2
        uiState.alphabeticalApps.forEachIndexed { index, app ->
            val letter = HomeAppsOrganizer.sectionLetter(app.displayLabel)
            if (!map.containsKey(letter)) {
                map[letter] = cursor + index
            }
        }
        map
    }

    val scrubberLetters = remember(letterToListIndex) {
        val letters = ArrayList<Char>(28)
        letters.add('★')
        for (c in 'A'..'Z') {
            if (letterToListIndex.containsKey(c)) {
                letters.add(c)
            }
        }
        if (letterToListIndex.containsKey('#')) {
            letters.add('#')
        }
        letters
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            MinimalAppsBottomBar(
                searchQuery = searchQuery,
                isSearchExpanded = isSearchExpanded,
                defaultDialerLabel = uiState.defaultDialerLabel,
                flashlightOn = flashlightOn,
                onSearchQueryChange = onSearchQueryChange,
                onSearchExpandedChange = onSearchExpandedChange,
                onSubmitSearch = {
                    val firstMatch = filteredSearchApps.firstOrNull()
                    if (firstMatch != null) {
                        onSearchQueryChange("")
                        onSearchExpandedChange(false)
                        onLaunchApp(firstMatch.packageName, firstMatch.activityName)
                    } else if (searchQuery.isNotBlank()) {
                        launchGoogleSearch(searchQuery)
                        onSearchQueryChange("")
                        onSearchExpandedChange(false)
                    }
                },
                onLaunchDialer = onLaunchDialer,
                onOpenTools = { showToolsSheet = true },
                onToggleFlashlight = {
                    flashlightOn = toggleDeviceFlashlight(context, flashlightOn)
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .pointerInput(uiState.persisted.doubleTapToLockEnabled) {
                    if (uiState.persisted.doubleTapToLockEnabled) {
                        detectTapGestures(
                            onDoubleTap = { onLockScreen() },
                        )
                    }
                },
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(pullDownShadeConnection),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 44.dp,
                    top = 18.dp,
                    bottom = 20.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                item(key = "__clock_glance__") {
                    MinimalClockGlanceHeader(
                        uiState = uiState,
                        onOpenClock = onOpenClock,
                        onOpenCalendar = onOpenCalendar,
                        onClickWeather = {
                            onClearCitySearch()
                            showWeatherSheet = true
                        },
                        onClickScreenTime = {
                            if (uiState.permissions.usageStatsGranted) {
                                showScreenTimeSheet = true
                            } else {
                                onRequestUsageAccess()
                            }
                        },
                        onClickSteps = {
                            if (!uiState.permissions.activityRecognitionGranted) {
                                onRequestActivityRecognition()
                            }
                        },
                        onClickDigest = {
                            showDigestSheet = true
                        },
                    )
                    AdaptiveGlanceStack(
                        uiState = uiState,
                        showTasksInline = showTasksInline,
                        onToggleTasksExpanded = { showTasksInline = !showTasksInline },
                        onClickIntention = { showIntentionDialog = true },
                        onClickAgenda = { showAgendaSheet = true },
                        onOpenTools = { showToolsSheet = true },
                        onToggleMediaPlayPause = onToggleMediaPlayPause,
                        onSkipMediaPrevious = onSkipMediaPrevious,
                        onSkipMediaNext = onSkipMediaNext,
                        onAddTask = onAddTask,
                        onToggleTaskCompleted = onToggleTaskCompleted,
                        onDeleteTask = onDeleteTask,
                        onClearCompletedTasks = onClearCompletedTasks,
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                }

                if (uiState.isLoadingApps && uiState.allVisibleApps.isEmpty()) {
                    item(key = "__loading_apps__") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(0.55f))
                            Text(
                                text = "Loading apps...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else if (searchQuery.isNotBlank()) {
                    if (filteredSearchApps.isEmpty()) {
                        item(key = "__empty_search__") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "No apps match \"${searchQuery.trim()}\"",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                GoogleSearchRow(
                                    query = searchQuery.trim(),
                                    onClick = {
                                        launchGoogleSearch(searchQuery)
                                        onSearchQueryChange("")
                                        onSearchExpandedChange(false)
                                    },
                                )
                                FilledTonalButton(
                                    onClick = { onSearchQueryChange("") },
                                    shape = PillShape,
                                ) {
                                    Text("Clear search")
                                }
                            }
                        }
                    } else {
                        items(
                            items = filteredSearchApps,
                            key = { "search_${it.packageName}" },
                        ) { app ->
                            NiagaraAppRow(
                                app = app,
                                leadingMarker = null,
                                isFavoriteHeader = false,
                                showIcon = uiState.persisted.showHomeAppIcons,
                                emphasize = false,
                                todayUsageMinutes = uiState.screenTime.usageMinutesFor(app.packageName),
                                inlineNotifications = uiState.inlineNotificationsByPackage[app.packageName].orEmpty(),
                                onClickNotification = { notif ->
                                    if (!onTriggerNotificationIntent(notif.key)) {
                                        onLaunchApp(app.packageName, app.activityName)
                                    }
                                },
                                onDismissNotifications = { onDismissInlineNotifications(app.packageName) },
                                loadAppIcon = loadAppIcon,
                                onClick = { onLaunchApp(app.packageName, app.activityName) },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    actionSheetApp = app
                                },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = motionScheme.fastEffectsSpec(),
                                    placementSpec = motionScheme.defaultSpatialSpec<IntOffset>(),
                                    fadeOutSpec = motionScheme.fastEffectsSpec(),
                                ),
                            )
                        }
                        item(key = "__google_search__") {
                            GoogleSearchRow(
                                query = searchQuery.trim(),
                                onClick = {
                                    launchGoogleSearch(searchQuery)
                                    onSearchQueryChange("")
                                    onSearchExpandedChange(false)
                                },
                            )
                        }
                    }
                } else {
                    if (!isBrowsingAlphabet) {
                        if (uiState.pinnedApps.isNotEmpty()) {
                            itemsIndexed(
                                items = uiState.pinnedApps,
                                key = { _, app -> "pin_${app.packageName}" },
                            ) { index, app ->
                                NiagaraAppRow(
                                    app = app,
                                    leadingMarker = if (index == 0) "Pinned" else null,
                                    isFavoriteHeader = index == 0,
                                    showIcon = uiState.persisted.showHomeAppIcons,
                                    emphasize = true,
                                    todayUsageMinutes = uiState.screenTime.usageMinutesFor(app.packageName),
                                    inlineNotifications = uiState.inlineNotificationsByPackage[app.packageName].orEmpty(),
                                    onClickNotification = { notif ->
                                        if (!onTriggerNotificationIntent(notif.key)) {
                                            onLaunchApp(app.packageName, app.activityName)
                                        }
                                    },
                                    onDismissNotifications = { onDismissInlineNotifications(app.packageName) },
                                    loadAppIcon = loadAppIcon,
                                    onClick = { onLaunchApp(app.packageName, app.activityName) },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        actionSheetApp = app
                                    },
                                    modifier = Modifier.animateItem(
                                    fadeInSpec = motionScheme.fastEffectsSpec(),
                                    placementSpec = motionScheme.defaultSpatialSpec<IntOffset>(),
                                    fadeOutSpec = motionScheme.fastEffectsSpec(),
                                ),
                                )
                            }
                        } else {
                            item(key = "__empty_pinned_hint__") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 32.dp, top = 8.dp, bottom = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "No pinned favorites yet. Slide the alphabet bar on the right or tap below to pin apps.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    FilledTonalButton(
                                        onClick = { isBrowsingAlphabet = true },
                                        shape = PillShape,
                                    ) {
                                        Text("Browse all apps")
                                    }
                                }
                            }
                        }
                    } else {
                        item(key = "__back_to_favorites__") {
                            NiagaraFooterActionRow(
                                icon = Icons.Rounded.Star,
                                label = "Back to favorites",
                                onClick = {
                                    isBrowsingAlphabet = false
                                    coroutineScope.launch {
                                        listState.scrollToItem(0)
                                    }
                                },
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 32.dp, top = 6.dp, bottom = 8.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f),
                            )
                        }

                        itemsIndexed(
                            items = uiState.alphabeticalApps,
                            key = { _, app -> "az_${app.packageName}" },
                        ) { index, app ->
                            val currentLetter = HomeAppsOrganizer.sectionLetter(app.displayLabel)
                            val previousLetter = if (index > 0) {
                                HomeAppsOrganizer.sectionLetter(uiState.alphabeticalApps[index - 1].displayLabel)
                            } else {
                                null
                            }
                            val showLetterBadge = currentLetter != previousLetter
                            NiagaraAppRow(
                                app = app,
                                leadingMarker = if (showLetterBadge) currentLetter.toString() else null,
                                isFavoriteHeader = false,
                                showIcon = uiState.persisted.showHomeAppIcons,
                                emphasize = false,
                                todayUsageMinutes = uiState.screenTime.usageMinutesFor(app.packageName),
                                inlineNotifications = emptyList(),
                                onClickNotification = {},
                                onDismissNotifications = {},
                                loadAppIcon = loadAppIcon,
                                onClick = {
                                    isBrowsingAlphabet = false
                                    onLaunchApp(app.packageName, app.activityName)
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    actionSheetApp = app
                                },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = motionScheme.fastEffectsSpec(),
                                    placementSpec = motionScheme.defaultSpatialSpec<IntOffset>(),
                                    fadeOutSpec = motionScheme.fastEffectsSpec(),
                                ),
                            )
                        }
                    }

                    // Niagara-style footer actions right at the end of the home screen list
                    item(key = "__niagara_end_actions__") {
                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 32.dp, bottom = 10.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        )
                        NiagaraFooterActionRow(
                            icon = Icons.Rounded.Search,
                            label = "Search apps",
                            onClick = { onSearchExpandedChange(true) },
                        )
                        NiagaraFooterActionRow(
                            icon = Icons.Rounded.Settings,
                            label = "Lite Phone settings",
                            onClick = onOpenSettings,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }

            // Niagara-style right-edge Alphabet Wave Scrubber
            if (searchQuery.isBlank() && scrubberLetters.size > 1) {
                NiagaraAlphabetWaveSidebar(
                    letters = scrubberLetters,
                    onLetterSelected = { letter ->
                        if (letter == '★') {
                            isBrowsingAlphabet = false
                            coroutineScope.launch {
                                listState.scrollToItem(0)
                            }
                        } else {
                            isBrowsingAlphabet = true
                            val targetIndex = letterToListIndex[letter]
                            if (targetIndex != null) {
                                coroutineScope.launch {
                                    listState.scrollToItem(targetIndex)
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(vertical = 28.dp),
                )
            }
        }
    }

    actionSheetApp?.let { rawTarget ->
        val target = uiState.allVisibleApps.firstOrNull { it.packageName == rawTarget.packageName } ?: rawTarget
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { actionSheetApp = null },
            sheetState = sheetState,
        ) {
            AppActionSheetContent(
                app = target,
                todayUsageMinutes = uiState.screenTime.usageMinutesFor(target.packageName),
                onTogglePin = {
                    onTogglePinPackage(target.packageName)
                    actionSheetApp = null
                },
                onRename = {
                    actionSheetApp = null
                    renameTargetApp = target
                },
                onToggleAllowed = {
                    onToggleAllowedPackage(target.packageName)
                    actionSheetApp = null
                },
                onToggleMindfulPause = {
                    onToggleMindfulPausePackage(target.packageName)
                    actionSheetApp = null
                },
                onSetDailyLimitMinutes = { minutes ->
                    onSetAppDailyLimitMinutes(target.packageName, minutes)
                },
                onToggleHardBlockOnLimit = {
                    onToggleHardBlockOnLimit(target.packageName)
                },
                onHide = {
                    onHidePackage(target.packageName)
                    actionSheetApp = null
                },
                onAppInfo = {
                    onOpenAppInfo(target.packageName)
                    actionSheetApp = null
                },
                onUninstall = {
                    onUninstallApp(target.packageName)
                    actionSheetApp = null
                },
            )
        }
    }

    renameTargetApp?.let { target ->
        RenameAppDialog(
            app = target,
            onDismiss = { renameTargetApp = null },
            onSave = { newLabel ->
                onRenamePackage(target.packageName, newLabel)
                renameTargetApp = null
            },
        )
    }

    if (showWeatherSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                showWeatherSheet = false
                onClearCitySearch()
            },
            sheetState = sheetState,
        ) {
            WeatherSetupSheetContent(
                uiState = uiState,
                onRefreshWeather = onRefreshWeather,
                onUseCurrentLocation = {
                    if (uiState.permissions.coarseLocationGranted) {
                        onUseCurrentLocationWeather()
                    } else {
                        onRequestCoarseLocation()
                    }
                },
                onSearchCities = onSearchCities,
                onSelectCity = { city ->
                    onSelectWeatherCity(city)
                },
                onSetUseFahrenheit = onSetUseFahrenheit,
            )
        }
    }

    if (showScreenTimeSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showScreenTimeSheet = false },
            sheetState = sheetState,
        ) {
            ScreenTimeSheetContent(
                uiState = uiState,
                onToggleMindfulPausePackage = onToggleMindfulPausePackage,
            )
        }
    }

    if (showDigestSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showDigestSheet = false },
            sheetState = sheetState,
        ) {
            NotificationDigestSheetContent(
                uiState = uiState,
                onRequestNotificationAccess = {
                    showDigestSheet = false
                    onRequestNotificationAccess()
                },
                onSetAutoDismissDigest = onSetAutoDismissDigest,
                onClickNotification = { item ->
                    showDigestSheet = false
                    if (!onTriggerNotificationIntent(item.key)) {
                        onLaunchApp(item.packageName, null)
                    }
                },
                onDismissItem = onDismissDigestItem,
                onClearAll = onClearAllDigest,
            )
        }
    }

    if (showToolsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showToolsSheet = false },
            sheetState = sheetState,
        ) {
            LiteToolsSheetContent(
                uiState = uiState,
                flashlightOn = flashlightOn,
                onToggleFlashlight = {
                    flashlightOn = toggleDeviceFlashlight(context, flashlightOn)
                },
                onSaveNote = onSaveNote,
                onDeleteNote = onDeleteNote,
                onUpdateScratchpad = onUpdateScratchpad,
                onAddHabit = onAddHabit,
                onToggleHabitToday = onToggleHabitToday,
                onDeleteHabit = onDeleteHabit,
                onAddCountdown = onAddCountdown,
                onDeleteCountdown = onDeleteCountdown,
                onRequestReadSmsPermission = {
                    showToolsSheet = false
                    onRequestReadSmsPermission()
                },
            )
        }
    }

    if (showAgendaSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAgendaSheet = false },
            sheetState = sheetState,
        ) {
            AgendaPreviewSheetContent(
                uiState = uiState,
                onRequestCalendarPermission = {
                    showAgendaSheet = false
                    onRequestCalendarPermission()
                },
                onOpenCalendar = {
                    showAgendaSheet = false
                    onOpenCalendar()
                },
            )
        }
    }

    if (showIntentionDialog) {
        val todayIso = remember(uiState.nowEpochMs) {
            Instant.ofEpochMilli(uiState.nowEpochMs).atZone(ZoneId.systemDefault()).toLocalDate().toString()
        }
        val currentIntention = uiState.persisted.awarenessHistory[todayIso]?.intentionText.orEmpty()
        var intentionDraft by rememberSaveable(currentIntention) {
            mutableStateOf(currentIntention)
        }
        AlertDialog(
            onDismissRequest = { showIntentionDialog = false },
            title = { Text("Today's main intention") },
            text = {
                OutlinedTextField(
                    value = intentionDraft,
                    onValueChange = { if (it.length <= 80) intentionDraft = it },
                    label = { Text("What matters most today?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSetDailyIntention(intentionDraft.trim())
                        showIntentionDialog = false
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (currentIntention.isNotBlank()) {
                        TextButton(
                            onClick = {
                                onSetDailyIntention("")
                                showIntentionDialog = false
                            },
                        ) {
                            Text("Clear")
                        }
                    }
                    TextButton(onClick = { showIntentionDialog = false }) {
                        Text("Cancel")
                    }
                }
            },
        )
    }
}

@Composable
private fun NiagaraAlphabetWaveSidebar(
    letters: List<Char>,
    onLetterSelected: (Char) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var sidebarHeightPx by remember { mutableFloatStateOf(1f) }
    var activeTouchY by remember { mutableStateOf<Float?>(null) }
    var activeLetter by remember { mutableStateOf<Char?>(null) }

    val activeIndex = remember(activeTouchY, sidebarHeightPx, letters) {
        val y = activeTouchY ?: return@remember -1
        if (letters.isEmpty() || sidebarHeightPx <= 0f) return@remember -1
        ((y / sidebarHeightPx) * letters.size).toInt().coerceIn(0, letters.lastIndex)
    }

    Box(
        modifier = modifier
            .fillMaxHeight(0.76f)
            .width(96.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        // Floating letter preview bubble when scrubbing
        val currentTouchY = activeTouchY
        val currentLetter = activeLetter
        if (currentTouchY != null && currentLetter != null) {
            val bubbleOffsetPx = (currentTouchY - with(density) { 24.dp.toPx() })
                .roundToInt()
                .coerceAtLeast(0)
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset(0, bubbleOffsetPx) }
                    .size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = currentLetter.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(34.dp)
                .onSizeChanged { size ->
                    sidebarHeightPx = size.height.toFloat().coerceAtLeast(1f)
                }
                .pointerInput(letters) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()

                        fun updateAt(y: Float) {
                            activeTouchY = y.coerceIn(0f, sidebarHeightPx)
                            val idx = ((activeTouchY!! / sidebarHeightPx) * letters.size)
                                .toInt()
                                .coerceIn(0, letters.lastIndex)
                            val chosen = letters[idx]
                            if (chosen != activeLetter) {
                                activeLetter = chosen
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onLetterSelected(chosen)
                            }
                        }

                        updateAt(down.position.y)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                            updateAt(change.position.y)
                        }
                        activeTouchY = null
                        activeLetter = null
                    }
                },
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            letters.forEachIndexed { index, letter ->
                val waveOffsetDp = if (activeIndex >= 0) {
                    val distance = abs(index - activeIndex).toFloat()
                    if (distance < 3.8f) {
                        val cosine = cos((distance / 3.8f) * (PI.toFloat() / 2f))
                        (-26f * cosine * cosine).dp
                    } else {
                        0.dp
                    }
                } else {
                    0.dp
                }
                val isSelected = index == activeIndex

                Text(
                    text = letter.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.offset(x = waveOffsetDp),
                )
            }
        }
    }
}

private data class MonochromeIconRender(
    val bitmap: ImageBitmap,
    val isPureMonochromeLayer: Boolean,
)

private fun buildMonochromeDuotoneMatrix(
    darkTone: Color,
    lightTone: Color,
): ColorMatrix {
    val dr = lightTone.red - darkTone.red
    val dg = lightTone.green - darkTone.green
    val db = lightTone.blue - darkTone.blue
    val wr = 0.2126f
    val wg = 0.7152f
    val wb = 0.0722f
    return ColorMatrix(
        floatArrayOf(
            dr * wr, dr * wg, dr * wb, 0f, darkTone.red * 255f,
            dg * wr, dg * wg, dg * wb, 0f, darkTone.green * 255f,
            db * wr, db * wg, db * wb, 0f, darkTone.blue * 255f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NiagaraAppRow(
    app: DisplayAppInfo,
    leadingMarker: String?,
    isFavoriteHeader: Boolean,
    showIcon: Boolean,
    emphasize: Boolean,
    todayUsageMinutes: Int = 0,
    inlineNotifications: List<DigestNotificationItem> = emptyList(),
    onClickNotification: (DigestNotificationItem) -> Unit = {},
    onDismissNotifications: () -> Unit = {},
    loadAppIcon: suspend (String, String?) -> Drawable?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expandedNotifications by rememberSaveable(app.packageName) { mutableStateOf(false) }
    val iconRender by produceState<MonochromeIconRender?>(
        initialValue = null,
        key1 = app.packageName,
        key2 = showIcon,
    ) {
        value = if (!showIcon) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val drawable = loadAppIcon(app.packageName, app.activityName) ?: return@runCatching null
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && drawable is AdaptiveIconDrawable) {
                        val mono = drawable.monochrome
                        if (mono != null) {
                            val size = 96
                            val inset = 14
                            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(bmp)
                            val copy = mono.constantState?.newDrawable()?.mutate() ?: mono.mutate()
                            copy.setBounds(-inset, -inset, size + inset, size + inset)
                            copy.draw(canvas)
                            return@runCatching MonochromeIconRender(
                                bitmap = bmp.asImageBitmap(),
                                isPureMonochromeLayer = true,
                            )
                        }
                    }
                    val width = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(128) ?: 96
                    val height = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(128) ?: 96
                    MonochromeIconRender(
                        bitmap = drawable.toBitmap(width = width, height = height).asImageBitmap(),
                        isPureMonochromeLayer = false,
                    )
                }.getOrNull()
            }
        }
    }

    val containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val foregroundTint = MaterialTheme.colorScheme.onSurface
    val duotoneColorFilter = remember(containerColor, foregroundTint) {
        ColorFilter.colorMatrix(
            buildMonochromeDuotoneMatrix(
                darkTone = containerColor,
                lightTone = foregroundTint,
            ),
        )
    }

    val rowInteraction = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .springPressScale(rowInteraction, pressedScale = 0.97f)
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                interactionSource = rowInteraction,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 4.dp, vertical = 9.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 34.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Niagara left-aligned marker column ('★' for favorites, 'A'..'Z' for first app of each letter)
            Box(
                modifier = Modifier.width(32.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (isFavoriteHeader) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Pinned",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                } else if (leadingMarker != null) {
                    Text(
                        text = leadingMarker,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (showIcon) {
                val currentIcon = iconRender
                Surface(
                    modifier = Modifier.size(36.dp),
                    shape = CircleShape,
                    color = containerColor,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (currentIcon != null) {
                            Image(
                                bitmap = currentIcon.bitmap,
                                contentDescription = null,
                                colorFilter = if (currentIcon.isPureMonochromeLayer) {
                                    ColorFilter.tint(foregroundTint)
                                } else {
                                    duotoneColorFilter
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                            )
                        } else {
                            Text(
                                text = app.displayLabel.firstOrNull()?.uppercase() ?: "?",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
            }

            Text(
                text = app.displayLabel,
                style = if (emphasize) {
                    MaterialTheme.typography.headlineSmall
                } else {
                    MaterialTheme.typography.titleLarge
                },
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            val dailyLimit = app.dailyLimitMinutes
            if (dailyLimit != null && dailyLimit > 0) {
                val isOverLimit = todayUsageMinutes >= dailyLimit
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = PillShape,
                    color = if (isOverLimit) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                ) {
                    Text(
                        text = "${todayUsageMinutes}m/${dailyLimit}m",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = if (isOverLimit) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            if (app.isMindfulPaused) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Rounded.HourglassBottom,
                    contentDescription = "Mindful Pause active",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        // Niagara-style inline expandable notification preview beneath pinned apps
        if (inlineNotifications.isNotEmpty()) {
            val previewOffset = if (showIcon) 82.dp else 32.dp
            val itemsToShow = if (expandedNotifications) {
                inlineNotifications
            } else {
                inlineNotifications.take(1)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = previewOffset),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                itemsToShow.forEachIndexed { idx, notif ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (!expandedNotifications && inlineNotifications.size > 1) {
                                    expandedNotifications = true
                                } else {
                                    onClickNotification(notif)
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val summaryText = buildString {
                                if (notif.title.isNotBlank() &&
                                    !notif.title.equals(app.displayLabel, ignoreCase = true)
                                ) {
                                    append(notif.title)
                                    if (notif.text.isNotBlank()) {
                                        append(" · ")
                                        append(notif.text)
                                    }
                                } else {
                                    append(notif.text.ifBlank { notif.title })
                                }
                            }
                            Text(
                                text = summaryText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (expandedNotifications) 2 else 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (idx == 0 && !expandedNotifications && inlineNotifications.size > 1) {
                                Surface(
                                    shape = PillShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                ) {
                                    Text(
                                        text = "+${inlineNotifications.size - 1}",
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            if (idx == 0) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss notification preview",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            expandedNotifications = false
                                            onDismissNotifications()
                                        },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NiagaraFooterActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(32.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MinimalClockGlanceHeader(
    uiState: LitePhoneUiState,
    onOpenClock: () -> Unit,
    onOpenCalendar: () -> Unit,
    onClickWeather: () -> Unit,
    onClickScreenTime: () -> Unit,
    onClickSteps: () -> Unit,
    onClickDigest: () -> Unit = {},
) {
    val context = LocalContext.current
    val persisted = uiState.persisted
    val clockText = remember(uiState.nowEpochMs / 1000L, context) {
        DateFormat.getTimeFormat(context).format(Date(uiState.nowEpochMs))
    }
    val dateText = remember(uiState.nowEpochMs / 60_000L) {
        val formatter = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault())
        Instant.ofEpochMilli(uiState.nowEpochMs)
            .atZone(ZoneId.systemDefault())
            .format(formatter)
    }

    val showWeather = persisted.showWeatherInClock
    val showScreenTime = persisted.showScreenTimeInClock
    val showSteps = persisted.showStepsInClock && (uiState.hasStepSensor || uiState.todaySteps > 0)
    val showBattery = persisted.showBatteryInClock && uiState.batteryStatus.percent >= 0
    val showDigest = persisted.notificationDigestEnabled
    val hasAnyGlance = showWeather || showScreenTime || showSteps || showBattery || showDigest

    val columnAlignment = when (persisted.homeAlignment) {
        HomeAlignment.LEFT -> Alignment.Start
        HomeAlignment.CENTER -> Alignment.CenterHorizontally
        HomeAlignment.RIGHT -> Alignment.End
    }
    val textAlign = when (persisted.homeAlignment) {
        HomeAlignment.LEFT -> TextAlign.Start
        HomeAlignment.CENTER -> TextAlign.Center
        HomeAlignment.RIGHT -> TextAlign.End
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp),
        horizontalAlignment = columnAlignment,
    ) {
        RollingCountdownText(
            text = clockText,
            style = MaterialTheme.typography.displayLarge.tabular(),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = textAlign,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenClock)
                .padding(vertical = 2.dp),
        )
        Text(
            text = dateText,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = textAlign,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenCalendar)
                .padding(vertical = 2.dp),
        )

        if (hasAnyGlance) {
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp, columnAlignment),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (showWeather) {
                    val cache = persisted.weatherCache
                    val weatherIcon = if (cache != null) {
                        weatherConditionIcon(WeatherFormatter.conditionType(cache.weatherCode))
                    } else {
                        Icons.Rounded.WbSunny
                    }
                    val weatherText = if (cache != null) {
                        val temp = WeatherFormatter.formatTemperature(
                            cache.temperatureCelsius,
                            persisted.useFahrenheit,
                        )
                        "$temp ${WeatherFormatter.conditionLabel(cache.weatherCode)}"
                    } else {
                        "Weather"
                    }
                    GlanceMetricItem(
                        icon = weatherIcon,
                        text = weatherText,
                        onClick = onClickWeather,
                    )
                }

                if (showScreenTime) {
                    val screenText = if (uiState.permissions.usageStatsGranted) {
                        formatDurationCompactMs(uiState.screenTime.totalDurationMs)
                    } else {
                        "Screen time"
                    }
                    GlanceMetricItem(
                        icon = Icons.Rounded.Schedule,
                        text = screenText,
                        onClick = onClickScreenTime,
                    )
                }

                if (showSteps) {
                    val stepsText = if (uiState.permissions.activityRecognitionGranted) {
                        val formatted = NumberFormat.getIntegerInstance(Locale.getDefault())
                            .format(uiState.todaySteps)
                        "$formatted steps"
                    } else {
                        "Steps"
                    }
                    GlanceMetricItem(
                        icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                        text = stepsText,
                        onClick = onClickSteps,
                    )
                }

                if (showBattery) {
                    val batteryIcon = if (uiState.batteryStatus.isCharging) {
                        Icons.Rounded.BatteryChargingFull
                    } else {
                        Icons.Rounded.BatteryStd
                    }
                    GlanceMetricItem(
                        icon = batteryIcon,
                        text = "${uiState.batteryStatus.percent}%",
                        onClick = null,
                    )
                }

                if (showDigest) {
                    val digestCount = uiState.digestNotifications.size
                    val digestText = if (digestCount > 0) {
                        "$digestCount digest"
                    } else {
                        "Digest"
                    }
                    GlanceMetricItem(
                        icon = Icons.Rounded.NotificationsNone,
                        text = digestText,
                        onClick = onClickDigest,
                    )
                }
            }
        }
    }
}

@Composable
private fun GlanceMetricItem(
    icon: ImageVector,
    text: String,
    onClick: (() -> Unit)?,
) {
    val modifier = if (onClick != null) {
        Modifier
            .clip(PillShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp)
    } else {
        Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun AdaptiveGlanceStack(
    uiState: LitePhoneUiState,
    showTasksInline: Boolean,
    onToggleTasksExpanded: () -> Unit,
    onClickIntention: () -> Unit,
    onClickAgenda: () -> Unit,
    onOpenTools: () -> Unit,
    onToggleMediaPlayPause: () -> Unit,
    onSkipMediaPrevious: () -> Unit,
    onSkipMediaNext: () -> Unit,
    onAddTask: (String) -> Unit,
    onToggleTaskCompleted: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onClearCompletedTasks: () -> Unit,
) {
    val persisted = uiState.persisted
    val context = LocalContext.current
    val nextEvent = uiState.calendarEvents.firstOrNull()
    val media = uiState.mediaPlayback
    val today = remember(uiState.nowEpochMs) {
        Instant.ofEpochMilli(uiState.nowEpochMs).atZone(ZoneId.systemDefault()).toLocalDate()
    }
    val todayIntention = persisted.awarenessHistory[today.toString()]?.intentionText.orEmpty()
    val nearestCountdown = remember(persisted.countdowns, today) {
        persisted.countdowns
            .filter { event ->
                val date = Instant.ofEpochMilli(event.targetEpochMs).atZone(ZoneId.systemDefault()).toLocalDate()
                !date.isBefore(today)
            }
            .minByOrNull { it.targetEpochMs }
    }
    val pendingTasksCount = remember(persisted.tasks) { persisted.tasks.count { !it.completed } }

    val motionScheme = MaterialTheme.motionScheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = motionScheme.defaultSpatialSpec(),
            )
            .padding(start = 4.dp, top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (persisted.dailyIntentionEnabled) {
            val hasIntention = todayIntention.isNotBlank()
            Surface(
                shape = PillShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .clip(PillShape)
                    .clickable(onClick = onClickIntention),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SelfImprovement,
                        contentDescription = null,
                        tint = if (hasIntention) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = if (hasIntention) todayIntention else "Set today's intention",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (hasIntention) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (nextEvent != null) {
            val eventTimeText = remember(nextEvent.startEpochMs, nextEvent.allDay, context) {
                if (nextEvent.allDay) {
                    "All day"
                } else {
                    DateFormat.getTimeFormat(context).format(Date(nextEvent.startEpochMs))
                }
            }
            Row(
                modifier = Modifier
                    .clip(PillShape)
                    .clickable(onClick = onClickAgenda)
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Event,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "${nextEvent.title} · $eventTimeText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else if (!uiState.permissions.readCalendarGranted) {
            Row(
                modifier = Modifier
                    .clip(PillShape)
                    .clickable(onClick = onClickAgenda)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Event,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "Connect calendar agenda",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                )
            }
        }

        if (media != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = media.title.ifBlank { "Now playing" },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!media.artist.isNullOrBlank()) {
                            Text(
                                text = media.artist,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(onClick = onSkipMediaPrevious, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous track",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onToggleMediaPlayPause, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (media.isPlaying) "Pause" else "Play",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onSkipMediaNext, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next track",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (nearestCountdown != null) {
                val targetDate = Instant.ofEpochMilli(nearestCountdown.targetEpochMs)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
                val days = ChronoUnit.DAYS.between(today, targetDate).coerceAtLeast(0)
                val label = if (days == 0L) "${nearestCountdown.title} · Today" else "${nearestCountdown.title} · ${days}d"
                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .clip(PillShape)
                        .clickable(onClick = onOpenTools),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HourglassBottom,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Surface(
                shape = PillShape,
                color = if (showTasksInline) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                modifier = Modifier
                    .clip(PillShape)
                    .clickable(onClick = onToggleTasksExpanded),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TaskAlt,
                        contentDescription = null,
                        tint = if (showTasksInline) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (pendingTasksCount > 0) "$pendingTasksCount tasks" else "Tasks",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = if (showTasksInline) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showTasksInline,
            enter = expandVertically(motionScheme.defaultSpatialSpec()) + fadeIn(motionScheme.defaultEffectsSpec()),
            exit = shrinkVertically(motionScheme.defaultSpatialSpec()) + fadeOut(motionScheme.defaultEffectsSpec()),
        ) {
            var newTaskText by rememberSaveable { mutableStateOf("") }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (persisted.tasks.isEmpty()) {
                        Text(
                            text = "No tasks yet. Add a quick focus item below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        persisted.tasks.forEach { task ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onToggleTaskCompleted(task.id) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (task.completed) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.RadioButtonUnchecked
                                    },
                                    contentDescription = null,
                                    tint = if (task.completed) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = task.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (task.completed) {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { onDeleteTask(task.id) },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete task",
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = newTaskText,
                            onValueChange = { newTaskText = it },
                            placeholder = { Text("Add quick task") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                val trimmed = newTaskText.trim()
                                if (trimmed.isNotEmpty()) {
                                    onAddTask(trimmed)
                                    newTaskText = ""
                                }
                            },
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add task")
                        }
                    }

                    if (persisted.tasks.any { it.completed }) {
                        TextButton(onClick = onClearCompletedTasks) {
                            Text("Clear completed")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoogleSearchRow(
    query: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.TravelExplore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = "Search Google for \"$query\"",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AgendaPreviewSheetContent(
    uiState: LitePhoneUiState,
    onRequestCalendarPermission: () -> Unit,
    onOpenCalendar: () -> Unit,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Upcoming Agenda",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (!uiState.permissions.readCalendarGranted) {
            Text(
                text = "Allow Calendar access to preview your next events offline on the home screen.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(onClick = onRequestCalendarPermission, shape = PillShape) {
                Text("Allow Calendar access")
            }
        } else if (uiState.calendarEvents.isEmpty()) {
            Text(
                text = "No upcoming events in the next 48 hours.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            uiState.calendarEvents.take(5).forEach { event ->
                val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()) }
                val dayLabel = Instant.ofEpochMilli(event.startEpochMs)
                    .atZone(ZoneId.systemDefault())
                    .format(dateFormatter)
                val timeLabel = if (event.allDay) {
                    "All day"
                } else {
                    DateFormat.getTimeFormat(context).format(Date(event.startEpochMs))
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = event.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "$dayLabel · $timeLabel",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
        OutlinedButton(onClick = onOpenCalendar, shape = PillShape) {
            Text("Open Calendar app")
        }
    }
}

@Composable
private fun MinimalAppsBottomBar(
    searchQuery: String,
    isSearchExpanded: Boolean,
    defaultDialerLabel: String,
    flashlightOn: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSearchExpandedChange: (Boolean) -> Unit,
    onSubmitSearch: () -> Unit,
    onLaunchDialer: () -> Unit,
    onOpenTools: () -> Unit,
    onToggleFlashlight: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(isSearchExpanded) {
        if (isSearchExpanded) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val motionScheme = MaterialTheme.motionScheme

    Surface(
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .pointerInput(Unit) {
                var dragSum = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragSum = 0f },
                    onVerticalDrag = { _, dragAmount -> dragSum += dragAmount },
                    onDragEnd = {
                        if (dragSum < -48f) {
                            onOpenTools()
                        }
                    },
                )
            },
    ) {
        AnimatedContent(
            targetState = isSearchExpanded,
            transitionSpec = { expressiveCompactTransition(motionScheme) },
            label = "bottomBarSearchMorph",
        ) { expanded ->
            if (expanded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester)
                            .testTag("home_search_field"),
                        singleLine = true,
                        shape = PillShape,
                        placeholder = { Text("Search apps or Google") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    if (searchQuery.isNotEmpty()) {
                                        onSearchQueryChange("")
                                    } else {
                                        onSearchExpandedChange(false)
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = if (searchQuery.isNotEmpty()) {
                                        Icons.Rounded.Clear
                                    } else {
                                        Icons.Rounded.Close
                                    },
                                    contentDescription = if (searchQuery.isNotEmpty()) {
                                        "Clear search"
                                    } else {
                                        "Close search"
                                    },
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
                    )
                }
            } else {
                val dialerInteraction = remember { MutableInteractionSource() }
                val toolsInteraction = remember { MutableInteractionSource() }
                val flashInteraction = remember { MutableInteractionSource() }
                val searchInteraction = remember { MutableInteractionSource() }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(
                        modifier = Modifier
                            .size(46.dp)
                            .springPressScale(dialerInteraction, 0.92f)
                            .clip(PillShape)
                            .clickable(
                                interactionSource = dialerInteraction,
                                indication = LocalIndication.current,
                                onClick = onLaunchDialer,
                            ),
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = defaultDialerLabel,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            modifier = Modifier
                                .height(46.dp)
                                .springPressScale(toolsInteraction, 0.92f)
                                .clip(PillShape)
                                .clickable(
                                    interactionSource = toolsInteraction,
                                    indication = LocalIndication.current,
                                    onClick = onOpenTools,
                                ),
                            shape = PillShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Apps,
                                    contentDescription = "Open tools",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Tools",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        val flashContainerColor by animateColorAsState(
                            targetValue = if (flashlightOn) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            animationSpec = motionScheme.fastEffectsSpec(),
                            label = "flashlightBg",
                        )
                        val flashIconTint by animateColorAsState(
                            targetValue = if (flashlightOn) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = motionScheme.fastEffectsSpec(),
                            label = "flashlightTint",
                        )

                        Surface(
                            modifier = Modifier
                                .size(46.dp)
                                .springPressScale(flashInteraction, 0.92f)
                                .clip(PillShape)
                                .clickable(
                                    interactionSource = flashInteraction,
                                    indication = LocalIndication.current,
                                    onClick = onToggleFlashlight,
                                ),
                            shape = PillShape,
                            color = flashContainerColor,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.FlashlightOn,
                                    contentDescription = if (flashlightOn) "Turn flashlight off" else "Turn flashlight on",
                                    tint = flashIconTint,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .size(46.dp)
                            .springPressScale(searchInteraction, 0.92f)
                            .clip(PillShape)
                            .clickable(
                                interactionSource = searchInteraction,
                                indication = LocalIndication.current,
                                onClick = { onSearchExpandedChange(true) },
                            ),
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search apps",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private val DAILY_LIMIT_PRESETS = listOf(null, 15, 30, 45, 60, 90, 120)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppActionSheetContent(
    app: DisplayAppInfo,
    todayUsageMinutes: Int = 0,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onToggleAllowed: () -> Unit,
    onToggleMindfulPause: () -> Unit,
    onSetDailyLimitMinutes: (Int?) -> Unit = {},
    onToggleHardBlockOnLimit: () -> Unit = {},
    onHide: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        Text(
            text = app.displayLabel,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (app.displayLabel != app.originalLabel) {
            Text(
                text = "Original: ${app.originalLabel}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = app.packageName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(16.dp))

        SheetActionRow(
            icon = Icons.Rounded.PushPin,
            label = if (app.isPinned) "Unpin from home" else "Pin to home",
            onClick = onTogglePin,
        )
        SheetActionRow(
            icon = Icons.Rounded.Edit,
            label = "Rename",
            onClick = onRename,
        )
        if (!app.isGuarded) {
            SheetActionRow(
                icon = Icons.Rounded.SelfImprovement,
                label = if (app.isFocusAllowed) {
                    "Remove from Lite Mode allowed"
                } else {
                    "Allow in Lite Mode"
                },
                onClick = onToggleAllowed,
            )
            SheetActionRow(
                icon = Icons.Rounded.HourglassBottom,
                label = if (app.isMindfulPaused) {
                    "Disable Mindful Pause"
                } else {
                    "Enable Mindful Pause"
                },
                onClick = onToggleMindfulPause,
            )

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Daily time limit",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (app.dailyLimitMinutes != null) {
                                "${todayUsageMinutes}m / ${app.dailyLimitMinutes}m today"
                            } else {
                                "Used ${todayUsageMinutes}m today"
                            },
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        DAILY_LIMIT_PRESETS.forEach { preset ->
                            val selected = app.dailyLimitMinutes == preset
                            FilterChip(
                                selected = selected,
                                onClick = { onSetDailyLimitMinutes(preset) },
                                label = {
                                    Text(
                                        text = when (preset) {
                                            null -> "Off"
                                            120 -> "2h"
                                            else -> "${preset}m"
                                        },
                                        style = MaterialTheme.typography.labelMedium.tabular(),
                                    )
                                },
                                shape = PillShape,
                            )
                        }
                    }

                    if (app.dailyLimitMinutes != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onToggleHardBlockOnLimit)
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Hard block until midnight",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (app.isHardBlockedOnLimit) {
                                        "Blocks app completely once limit is reached"
                                    } else {
                                        "Default: 15s Mindful Pause with +5m override"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = app.isHardBlockedOnLimit,
                                onCheckedChange = { onToggleHardBlockOnLimit() },
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
        SheetActionRow(
            icon = Icons.Rounded.VisibilityOff,
            label = "Hide from home",
            onClick = onHide,
        )
        SheetActionRow(
            icon = Icons.Rounded.Info,
            label = "App info",
            onClick = onAppInfo,
        )
        if (!app.isSystemApp) {
            SheetActionRow(
                icon = Icons.Rounded.DeleteOutline,
                label = "Uninstall",
                tint = MaterialTheme.colorScheme.error,
                onClick = onUninstall,
            )
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint,
        )
    }
}

@Composable
private fun RenameAppDialog(
    app: DisplayAppInfo,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var input by rememberSaveable(app.packageName) { mutableStateOf(app.displayLabel) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename app") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    singleLine = true,
                    label = { Text("Display name") },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (app.displayLabel != app.originalLabel) {
                    TextButton(onClick = { onSave("") }) {
                        Text("Reset to ${app.originalLabel}")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(input) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeatherSetupSheetContent(
    uiState: LitePhoneUiState,
    onRefreshWeather: () -> Unit,
    onUseCurrentLocation: () -> Unit,
    onSearchCities: (String) -> Unit,
    onSelectCity: (CitySearchResult) -> Unit,
    onSetUseFahrenheit: (Boolean) -> Unit,
) {
    var cityQuery by rememberSaveable { mutableStateOf("") }
    val cache = uiState.persisted.weatherCache
    val useF = uiState.persisted.useFahrenheit

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Weather",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (cache != null) {
                IconButton(
                    onClick = onRefreshWeather,
                    enabled = !uiState.isRefreshingWeather,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh weather",
                    )
                }
            }
        }

        if (cache != null) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cache.locationName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = WeatherFormatter.conditionLabel(cache.weatherCode),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = WeatherFormatter.formatTemperature(cache.temperatureCelsius, useF),
                        style = MaterialTheme.typography.headlineLarge.tabular(),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        if (uiState.isRefreshingWeather) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        uiState.weatherStatusMessage?.let { status ->
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = !useF,
                onClick = { onSetUseFahrenheit(false) },
                label = { Text("Celsius (°C)") },
                shape = PillShape,
            )
            FilterChip(
                selected = useF,
                onClick = { onSetUseFahrenheit(true) },
                label = { Text("Fahrenheit (°F)") },
                shape = PillShape,
            )
        }

        OutlinedButton(
            onClick = onUseCurrentLocation,
            shape = PillShape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = Icons.Rounded.MyLocation,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (uiState.permissions.coarseLocationGranted) {
                    "Use current location"
                } else {
                    "Allow approximate location"
                },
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
            placeholder = { Text("Or search a city") },
        )

        if (uiState.isSearchingCities) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (uiState.citySearchResults.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                uiState.citySearchResults.forEach { city ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                onSelectCity(city)
                                cityQuery = ""
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Text(
                            text = city.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreenTimeSheetContent(
    uiState: LitePhoneUiState,
    onToggleMindfulPausePackage: (String) -> Unit,
) {
    val snapshot = uiState.screenTime
    val maxDuration = snapshot.topApps.maxOfOrNull { it.durationMs }?.coerceAtLeast(1L) ?: 1L
    val pausedSet = uiState.persisted.mindfulPausePackages

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Today's screen time",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "${formatDurationCompactMs(snapshot.totalDurationMs)} total across apps today",
            style = MaterialTheme.typography.bodyMedium.tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (snapshot.topApps.isEmpty()) {
            Text(
                text = "No notable foreground app usage recorded yet today.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                snapshot.topApps.forEach { entry ->
                    val fraction = (entry.durationMs.toFloat() / maxDuration.toFloat())
                        .coerceIn(0.05f, 1f)
                    val isPaused = entry.packageName in pausedSet
                    val isGuarded = BlockingPolicyEngine.isGuardedPackage(entry.packageName)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = entry.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = formatDurationCompactMs(entry.durationMs),
                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                                if (!isGuarded) {
                                    IconButton(
                                        onClick = { onToggleMindfulPausePackage(entry.packageName) },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (isPaused) {
                                                Icons.Rounded.Check
                                            } else {
                                                Icons.Rounded.HourglassBottom
                                            },
                                            contentDescription = if (isPaused) {
                                                "Mindful Pause enabled"
                                            } else {
                                                "Enable Mindful Pause"
                                            },
                                            tint = if (isPaused) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun weatherConditionIcon(condition: WeatherConditionType): ImageVector = when (condition) {
    WeatherConditionType.CLEAR -> Icons.Rounded.WbSunny
    WeatherConditionType.PARTLY_CLOUDY -> Icons.Rounded.WbCloudy
    WeatherConditionType.CLOUDY -> Icons.Rounded.Cloud
    WeatherConditionType.FOG -> Icons.Rounded.CloudQueue
    WeatherConditionType.RAIN -> Icons.Rounded.WaterDrop
    WeatherConditionType.SNOW -> Icons.Rounded.AcUnit
    WeatherConditionType.STORM -> Icons.Rounded.Thunderstorm
}

@Composable
private fun NotificationDigestSheetContent(
    uiState: LitePhoneUiState,
    onRequestNotificationAccess: () -> Unit,
    onSetAutoDismissDigest: (Boolean) -> Unit,
    onClickNotification: (DigestNotificationItem) -> Unit,
    onDismissItem: (String) -> Unit,
    onClearAll: () -> Unit,
) {
    val items = uiState.digestNotifications
    val hasAccess = uiState.permissions.notificationListenerGranted

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Notification Digest",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Non-essential alerts batched out of your way",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (items.isNotEmpty()) {
                TextButton(onClick = onClearAll) {
                    Text("Clear all")
                }
            }
        }

        if (!hasAccess) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Enable Notification Access",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        text = "Allows Lite Phone to show inline previews beneath your pinned apps and batch non-essential notifications into this calm digest.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                    )
                    FilledTonalButton(
                        onClick = onRequestNotificationAccess,
                        shape = PillShape,
                    ) {
                        Text("Open Notification Access")
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        onSetAutoDismissDigest(!uiState.persisted.autoDismissDigestNotifications)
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
                            text = "Auto-silence non-essential shade alerts",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Automatically move non-pinned app notifications from the status bar into Digest",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = uiState.persisted.autoDismissDigestNotifications,
                        onCheckedChange = onSetAutoDismissDigest,
                    )
                }
            }
        }

        if (items.isEmpty()) {
            Text(
                text = "All caught up — no batched notifications right now.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = items,
                    key = { it.key },
                ) { item ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onClickNotification(item) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = item.appLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (item.text.isNotBlank()) {
                                    Text(
                                        text = item.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDismissItem(item.key) },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
