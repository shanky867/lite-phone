package com.litephone.app.phone

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.provider.CallLog
import android.speech.tts.TextToSpeech
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Voicemail
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonSize
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.litephone.app.LitePhoneApplication
import com.litephone.app.data.SmsOtpRepository
import com.litephone.app.domain.model.SmsMessageItem
import com.litephone.app.system.CallbackReminderReceiver
import com.litephone.app.ui.theme.LitePhoneTheme
import com.litephone.app.ui.theme.PillShape
import com.litephone.app.ui.theme.expressiveTabTransition
import com.litephone.app.ui.theme.springPressScale
import com.litephone.app.ui.theme.tabular
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private enum class DialerTab {
    KEYPAD,
    RECENTS,
    CONTACTS,
    MESSAGES,
    VOICEMAIL,
}

private val RING_DELAY_OPTIONS = listOf(10, 15, 20, 30)

class DialerActivity : ComponentActivity() {

    private val initialNumberState = mutableStateOf("")
    private val initialTabState = mutableStateOf(DialerTab.KEYPAD)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        PhoneManager.ensureLoaded(applicationContext)
        consumeDialIntent(intent)
        consumeInitialTab(intent)

        val container = (application as LitePhoneApplication).container

        setContent {
            val focusState by container.focusRepository.state.collectAsStateWithLifecycle()
            val voicemailState by PhoneManager.state.collectAsStateWithLifecycle()
            val coroutineScope = rememberCoroutineScope()

            var dialedNumber by rememberSaveable { mutableStateOf(initialNumberState.value) }
            LaunchedEffect(initialNumberState.value) {
                if (initialNumberState.value.isNotEmpty()) {
                    dialedNumber = initialNumberState.value
                }
            }

            LitePhoneTheme(
                themeMode = focusState.themeMode,
                useDynamicColor = focusState.useDynamicColor,
                fontStyle = focusState.fontStyle,
                fontScale = focusState.fontScale,
                fontWeightOffset = focusState.fontWeightOffset,
            ) {
                DialerRootScreen(
                    initialTab = initialTabState.value,
                    voicemailState = voicemailState,
                    vipContactNumbers = focusState.vipContactNumbers,
                    dialedNumber = dialedNumber,
                    onDialedNumberChange = { dialedNumber = it },
                    onToggleVipNumber = { num ->
                        coroutineScope.launch {
                            container.focusRepository.toggleVipContactNumber(num)
                        }
                    },
                    onBack = { finish() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeDialIntent(intent)
        consumeInitialTab(intent)
    }

    private fun consumeInitialTab(intent: Intent?) {
        val tabName = intent?.getStringExtra("initialTab") ?: return
        val tab = runCatching { DialerTab.valueOf(tabName) }.getOrNull() ?: return
        initialTabState.value = tab
    }

    private fun consumeDialIntent(intent: Intent?) {
        val number = intent?.data?.schemeSpecificPart?.trim().orEmpty()
        if (number.isNotEmpty()) {
            initialNumberState.value = number
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialerRootScreen(
    initialTab: DialerTab = DialerTab.KEYPAD,
    voicemailState: VoicemailPersistedState,
    vipContactNumbers: Set<String>,
    dialedNumber: String,
    onDialedNumberChange: (String) -> Unit,
    onToggleVipNumber: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val smsOtpRepository = remember(context) { SmsOtpRepository(context.applicationContext) }

    var currentTab by rememberSaveable { mutableStateOf(initialTab) }
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }

    var isDefaultDialer by remember { mutableStateOf(PhoneManager.isDefaultDialer(context)) }
    var hasCorePerms by remember { mutableStateOf(PhoneManager.hasCorePhonePermissions(context)) }
    var hasSmsPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var hasReadSmsPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var contacts by remember { mutableStateOf<List<ContactEntry>>(emptyList()) }
    var callLogs by remember { mutableStateOf<List<CallLogEntry>>(emptyList()) }
    var smsMessages by remember { mutableStateOf<List<SmsMessageItem>>(emptyList()) }

    fun refreshPhoneData() {
        isDefaultDialer = PhoneManager.isDefaultDialer(context)
        hasCorePerms = PhoneManager.hasCorePhonePermissions(context)
        hasSmsPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
            PackageManager.PERMISSION_GRANTED
        hasReadSmsPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED
        scope.launch {
            contacts = PhoneManager.loadContacts(context)
            callLogs = PhoneManager.loadCallLogs(context)
            smsMessages = if (hasReadSmsPerm) smsOtpRepository.loadRecentMessages(limit = 80) else emptyList()
        }
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        refreshPhoneData()
    }

    val defaultDialerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        refreshPhoneData()
    }

    fun requestCorePhonePermissions(includeSms: Boolean = false) {
        val perms = buildList {
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.READ_CALL_LOG)
            add(Manifest.permission.RECORD_AUDIO)
            if (includeSms) {
                add(Manifest.permission.SEND_SMS)
                add(Manifest.permission.READ_SMS)
            }
        }.toTypedArray()
        permissionsLauncher.launch(perms)
    }

    fun requestSmsInboxPermissions() {
        permissionsLauncher.launch(
            arrayOf(Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS),
        )
    }

    fun requestDefaultDialerRole() {
        val intent = PhoneManager.createRequestDefaultDialerIntent(context)
        if (intent != null) {
            runCatching { defaultDialerLauncher.launch(intent) }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPhoneData()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val unreadVoicemailCount = remember(voicemailState.items) {
        voicemailState.items.count { !it.isRead }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                title = {
                    val topTitle = when (currentTab) {
                        DialerTab.KEYPAD -> "Phone"
                        DialerTab.RECENTS -> "Recents"
                        DialerTab.CONTACTS -> "Contacts"
                        DialerTab.MESSAGES -> "Messages"
                        DialerTab.VOICEMAIL -> "Voicemail"
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = topTitle,
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        if (unreadVoicemailCount > 0) {
                            Surface(
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "$unreadVoicemailCount new VM",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showSettingsSheet = true }) {
                        BadgedBox(
                            badge = {
                                if (!isDefaultDialer || !hasCorePerms) {
                                    Badge(containerColor = MaterialTheme.colorScheme.tertiary)
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Voicemail & Dialer settings",
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                ),
            )
        },
        bottomBar = {
            DialerBottomTabBar(
                currentTab = currentTab,
                unreadVoicemailCount = unreadVoicemailCount,
                onSelectTab = { tab ->
                    currentTab = tab
                    when (tab) {
                        DialerTab.RECENTS, DialerTab.CONTACTS -> if (!hasCorePerms) requestCorePhonePermissions()
                        DialerTab.MESSAGES -> if (hasReadSmsPerm) refreshPhoneData()
                        else -> Unit
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
        ) {
            if (!isDefaultDialer) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable {
                            requestDefaultDialerRole()
                            if (!hasCorePerms) requestCorePhonePermissions()
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Set as Default Phone",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = "Required for the expressive in-call screen & on-device voicemail pickup.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        FilledTonalButton(
                            onClick = {
                                requestDefaultDialerRole()
                                if (!hasCorePerms) requestCorePhonePermissions()
                            },
                            shape = PillShape,
                        ) {
                            Text("Enable")
                        }
                    }
                }
            }

            val motionScheme = MaterialTheme.motionScheme
            AnimatedContent(
                targetState = currentTab,
                transitionSpec = {
                    val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                    expressiveTabTransition(motionScheme, dir)
                },
                modifier = Modifier.weight(1f),
                label = "dialerTabSwitch",
            ) { activeTab ->
                when (activeTab) {
                    DialerTab.KEYPAD -> ExpressiveKeypadView(
                        dialedNumber = dialedNumber,
                        contacts = contacts,
                        onDialedNumberChange = onDialedNumberChange,
                        onPlaceCall = { numberToCall ->
                            val hasCallPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CALL_PHONE,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!hasCallPerm) {
                                requestCorePhonePermissions()
                            }
                            PhoneManager.placeCall(context, numberToCall)
                        },
                        onOpenVoicemailTab = { currentTab = DialerTab.VOICEMAIL },
                        modifier = Modifier.fillMaxSize(),
                    )

                    DialerTab.RECENTS -> ExpressiveRecentsView(
                        callLogs = callLogs,
                        hasPermissions = hasCorePerms,
                        onRequestPermissions = { requestCorePhonePermissions() },
                        onCallNumber = { num -> PhoneManager.placeCall(context, num) },
                        onScheduleCallback = { number, label, delayMins ->
                            CallbackReminderReceiver.schedule(context, number, label, delayMins)
                            Toast.makeText(
                                context,
                                "Callback reminder in ${delayMins}m",
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        modifier = Modifier.fillMaxSize(),
                    )

                    DialerTab.CONTACTS -> ExpressiveContactsView(
                        contacts = contacts,
                        vipContactNumbers = vipContactNumbers,
                        hasPermissions = hasCorePerms,
                        onRequestPermissions = { requestCorePhonePermissions() },
                        onCallNumber = { num -> PhoneManager.placeCall(context, num) },
                        onToggleVipNumber = onToggleVipNumber,
                        modifier = Modifier.fillMaxSize(),
                    )

                    DialerTab.MESSAGES -> ExpressiveMessagesTabView(
                        messages = smsMessages,
                        hasReadSmsPerm = hasReadSmsPerm,
                        onRequestSmsPermissions = { requestSmsInboxPermissions() },
                        onSendSms = { number, body ->
                            val sent = PhoneManager.sendQuickSms(context, number, body)
                            if (sent) {
                                Toast.makeText(context, "Message dispatched", Toast.LENGTH_SHORT).show()
                                refreshPhoneData()
                            }
                            sent
                        },
                        onCallNumber = { num -> PhoneManager.placeCall(context, num) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    DialerTab.VOICEMAIL -> ExpressiveVoicemailTabView(
                        voicemailState = voicemailState,
                        onOpenSettings = { showSettingsSheet = true },
                        onMarkRead = { id -> PhoneManager.markVoicemailRead(context, id) },
                        onDelete = { id -> PhoneManager.deleteVoicemail(context, id) },
                        onCallBack = { num -> PhoneManager.placeCall(context, num) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    if (showSettingsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = sheetState,
        ) {
            VoicemailSettingsSheetContent(
                config = voicemailState.config,
                isDefaultDialer = isDefaultDialer,
                hasCorePerms = hasCorePerms,
                hasSmsPerm = hasSmsPerm,
                onRequestDefaultDialer = { requestDefaultDialerRole() },
                onRequestCorePerms = { includeSms -> requestCorePhonePermissions(includeSms) },
                onUpdateConfig = { transform ->
                    PhoneManager.updateConfig(context, transform)
                },
            )
        }
    }
}

private data class DialerNavItem(
    val tab: DialerTab,
    val icon: ImageVector,
    val contentDescription: String,
    val badgeCount: Int = 0,
)

@Composable
private fun DialerBottomTabBar(
    currentTab: DialerTab,
    unreadVoicemailCount: Int,
    onSelectTab: (DialerTab) -> Unit,
) {
    val navItems = remember(unreadVoicemailCount) {
        listOf(
            DialerNavItem(DialerTab.KEYPAD, Icons.Rounded.Dialpad, "Keypad"),
            DialerNavItem(DialerTab.RECENTS, Icons.Rounded.History, "Recents"),
            DialerNavItem(DialerTab.CONTACTS, Icons.Rounded.Person, "Contacts"),
            DialerNavItem(DialerTab.MESSAGES, Icons.Rounded.Sms, "Messages"),
            DialerNavItem(DialerTab.VOICEMAIL, Icons.Rounded.Voicemail, "Voicemail", unreadVoicemailCount),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Surface(
            shape = PillShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val motionScheme = MaterialTheme.motionScheme
                navItems.forEach { item ->
                    val isSelected = currentTab == item.tab
                    val pillColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        },
                        animationSpec = motionScheme.fastEffectsSpec(),
                        label = "tabPillBg_${item.tab.name}",
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = motionScheme.fastEffectsSpec(),
                        label = "tabIconTint_${item.tab.name}",
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.12f else 1f,
                        animationSpec = motionScheme.fastSpatialSpec(),
                        label = "tabIconScale_${item.tab.name}",
                    )
                    Surface(
                        shape = PillShape,
                        color = pillColor,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(PillShape)
                            .semantics { selected = isSelected }
                            .clickable { onSelectTab(item.tab) },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (item.badgeCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge {
                                            Text(
                                                text = if (item.badgeCount > 9) "9+" else item.badgeCount.toString(),
                                                style = MaterialTheme.typography.labelSmall.tabular(),
                                            )
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.contentDescription,
                                        tint = iconTint,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            },
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.contentDescription,
                                    tint = iconTint,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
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

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun ExpressiveKeypadView(
    dialedNumber: String,
    contacts: List<ContactEntry>,
    onDialedNumberChange: (String) -> Unit,
    onPlaceCall: (String) -> Unit,
    onOpenVoicemailTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current

    val speedDialContacts = remember(contacts) {
        val starred = contacts.filter { it.starred }
        if (starred.isNotEmpty()) {
            starred.take(5)
        } else {
            contacts.take(4)
        }
    }

    val matchedContact = remember(dialedNumber, contacts) {
        val trimmed = dialedNumber.trim()
        if (trimmed.length < 2) {
            null
        } else {
            contacts.firstOrNull { PhoneManager.matchesSearchOrT9(it, trimmed) }
        }
    }

    val keypadRows = remember {
        listOf(
            listOf("1" to "VM", "2" to "ABC", "3" to "DEF"),
            listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
            listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
            listOf("*" to "", "0" to "+", "#" to ""),
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Number display, Speed-Dial strip & inline T9 contact match card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (speedDialContacts.isNotEmpty() && dialedNumber.isEmpty()) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    speedDialContacts.forEach { entry ->
                        Surface(
                            shape = PillShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .clip(PillShape)
                                .clickable { onPlaceCall(entry.number) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Call,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = entry.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = dialedNumber.ifEmpty { "Enter number" },
                style = if (dialedNumber.length > 13) {
                    MaterialTheme.typography.headlineLarge.tabular()
                } else {
                    MaterialTheme.typography.displayMedium.tabular()
                },
                color = if (dialedNumber.isEmpty()) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (matchedContact != null) {
                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .clip(PillShape)
                        .clickable {
                            onDialedNumberChange(matchedContact.number)
                            onPlaceCall(matchedContact.number)
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "${matchedContact.name} · ${matchedContact.number}",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(32.dp))
            }
        }

        // Tactile Expressive Keypad Grid
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            keypadRows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    row.forEach { (digit, sub) ->
                        val digitInteraction = remember { MutableInteractionSource() }
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp)
                                .springPressScale(digitInteraction, pressedScale = 0.92f)
                                .clip(RoundedCornerShape(24.dp))
                                .combinedClickable(
                                    interactionSource = digitInteraction,
                                    indication = LocalIndication.current,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onDialedNumberChange(dialedNumber + digit)
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        when (digit) {
                                            "0" -> onDialedNumberChange(dialedNumber + "+")
                                            "1" -> onOpenVoicemailTab()
                                        }
                                    },
                                ),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = digit,
                                    style = MaterialTheme.typography.headlineMedium.tabular(),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (sub.isNotEmpty()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Call Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FilledTonalIconButton(
                onClick = onOpenVoicemailTab,
                modifier = Modifier.size(56.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Voicemail,
                    contentDescription = "Open Voicemail",
                )
            }

            val callInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = {
                    if (dialedNumber.isNotBlank()) {
                        onPlaceCall(dialedNumber)
                    }
                },
                enabled = dialedNumber.isNotBlank(),
                interactionSource = callInteraction,
                shape = PillShape,
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp)
                    .springPressScale(callInteraction, pressedScale = 0.96f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Call",
                    style = MaterialTheme.typography.titleLarge,
                )
            }

            Surface(
                shape = PillShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .size(56.dp)
                    .clip(PillShape)
                    .combinedClickable(
                        onClick = {
                            if (dialedNumber.isNotEmpty()) {
                                onDialedNumberChange(dialedNumber.dropLast(1))
                            }
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDialedNumberChange("")
                        },
                    ),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = "Backspace",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpressiveRecentsView(
    callLogs: List<CallLogEntry>,
    hasPermissions: Boolean,
    onRequestPermissions: () -> Unit,
    onCallNumber: (String) -> Unit,
    onScheduleCallback: (number: String, label: String?, delayMinutes: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val filteredLogs = remember(callLogs, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            callLogs.take(40)
        } else {
            callLogs.filter {
                it.number.contains(q, ignoreCase = true) ||
                    (it.name?.contains(q, ignoreCase = true) == true)
            }
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = PillShape,
            placeholder = { Text("Search recent calls") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Clear")
                    }
                }
            },
        )

        if (!hasPermissions) {
            PhonePermissionRequiredCard(onRequestPermissions = onRequestPermissions)
        }

        if (filteredLogs.isEmpty()) {
            Text(
                text = if (searchQuery.isBlank()) "No recent calls yet." else "No matching calls.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp, start = 4.dp),
            )
        } else {
            val motionScheme = MaterialTheme.motionScheme
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 20.dp),
            ) {
                items(filteredLogs, key = { "log_${it.id}" }) { entry ->
                    val callIcon = when (entry.type) {
                        CallLog.Calls.OUTGOING_TYPE -> Icons.AutoMirrored.Rounded.CallMade
                        CallLog.Calls.MISSED_TYPE, CallLog.Calls.REJECTED_TYPE -> Icons.AutoMirrored.Rounded.CallMissed
                        else -> Icons.AutoMirrored.Rounded.CallReceived
                    }
                    val isMissed = entry.type == CallLog.Calls.MISSED_TYPE
                    val relativeTime = remember(entry.timestampEpochMs) {
                        DateUtils.getRelativeTimeSpanString(
                            entry.timestampEpochMs,
                            System.currentTimeMillis(),
                            DateUtils.MINUTE_IN_MILLIS,
                            DateUtils.FORMAT_ABBREV_RELATIVE,
                        ).toString()
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = motionScheme.fastEffectsSpec(),
                                placementSpec = motionScheme.defaultSpatialSpec<IntOffset>(),
                                fadeOutSpec = motionScheme.fastEffectsSpec(),
                            )
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onCallNumber(entry.number) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = callIcon,
                                    contentDescription = null,
                                    tint = if (isMissed) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = entry.name ?: entry.number,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (entry.name != null) {
                                            "${entry.number} · $relativeTime"
                                        } else {
                                            relativeTime
                                        },
                                        style = MaterialTheme.typography.bodySmall.tabular(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                CallbackChip("15m") {
                                    onScheduleCallback(entry.number, entry.name, 15)
                                }
                                CallbackChip("1h") {
                                    onScheduleCallback(entry.number, entry.name, 60)
                                }
                                Icon(
                                    imageVector = Icons.Rounded.Call,
                                    contentDescription = "Call",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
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
private fun ExpressiveContactsView(
    contacts: List<ContactEntry>,
    vipContactNumbers: Set<String>,
    hasPermissions: Boolean,
    onRequestPermissions: () -> Unit,
    onCallNumber: (String) -> Unit,
    onToggleVipNumber: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val filteredContacts = remember(contacts, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) contacts else contacts.filter { PhoneManager.matchesSearchOrT9(it, q) }
    }
    val (vipContacts, regularContacts) = remember(filteredContacts, vipContactNumbers) {
        filteredContacts.partition { isNumberInVipSet(it.number, vipContactNumbers) }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = PillShape,
            placeholder = { Text("Search contacts or T9") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Clear")
                    }
                }
            },
        )

        if (!hasPermissions) {
            PhonePermissionRequiredCard(onRequestPermissions = onRequestPermissions)
        }

        if (filteredContacts.isEmpty()) {
            Text(
                text = if (searchQuery.isBlank()) "No contacts found." else "No contacts match \"${searchQuery.trim()}\".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp, start = 4.dp),
            )
        } else {
            val motionScheme = MaterialTheme.motionScheme
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 20.dp),
            ) {
                if (vipContacts.isNotEmpty()) {
                    item(key = "__vip_header__") {
                        Text(
                            text = "VIP callers (ring through Focus)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                    items(
                        items = vipContacts,
                        key = { "vip_${it.id}_${it.number}" },
                    ) { contact ->
                        ContactListRow(
                            contact = contact,
                            isVip = true,
                            onCallNumber = onCallNumber,
                            onToggleVipNumber = onToggleVipNumber,
                            modifier = Modifier.animateItem(
                                fadeInSpec = motionScheme.fastEffectsSpec(),
                                placementSpec = motionScheme.defaultSpatialSpec<IntOffset>(),
                                fadeOutSpec = motionScheme.fastEffectsSpec(),
                            ),
                        )
                    }
                }

                if (regularContacts.isNotEmpty()) {
                    item(key = "__all_contacts_header__") {
                        Text(
                            text = "All contacts (★ VIP bypasses Focus screening)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = if (vipContacts.isNotEmpty()) 10.dp else 4.dp, bottom = 4.dp),
                        )
                    }
                    items(
                        items = regularContacts,
                        key = { "contact_${it.id}_${it.number}" },
                    ) { contact ->
                        ContactListRow(
                            contact = contact,
                            isVip = false,
                            onCallNumber = onCallNumber,
                            onToggleVipNumber = onToggleVipNumber,
                            modifier = Modifier.animateItem(
                                fadeInSpec = motionScheme.fastEffectsSpec(),
                                placementSpec = motionScheme.defaultSpatialSpec<IntOffset>(),
                                fadeOutSpec = motionScheme.fastEffectsSpec(),
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhonePermissionRequiredCard(
    onRequestPermissions: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Allow Call Log & Contacts",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "Grant access to view recent calls and search your contacts directly from Lite Phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(
                onClick = onRequestPermissions,
                shape = PillShape,
            ) {
                Text("Allow Permissions")
            }
        }
    }
}

@Composable
private fun ContactListRow(
    contact: ContactEntry,
    isVip: Boolean,
    onCallNumber: (String) -> Unit,
    onToggleVipNumber: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable { onCallNumber(contact.number) },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = contact.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = contact.number,
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(
                    onClick = { onToggleVipNumber(contact.number) },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = if (isVip) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (isVip) "Remove VIP" else "Mark VIP caller",
                        tint = if (isVip) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = "Call",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private fun isNumberInVipSet(rawNumber: String, vips: Set<String>): Boolean {
    val digits = rawNumber.filter { it.isDigit() }
    if (digits.isEmpty()) return false
    return vips.any { vip ->
        val vipDigits = vip.filter { it.isDigit() }
        vipDigits == digits || (vipDigits.length >= 7 && digits.length >= 7 && vipDigits.takeLast(7) == digits.takeLast(7))
    }
}

@Composable
private fun CallbackChip(
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = PillShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .clip(PillShape)
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ExpressiveMessagesTabView(
    messages: List<SmsMessageItem>,
    hasReadSmsPerm: Boolean,
    onRequestSmsPermissions: () -> Unit,
    onSendSms: (number: String, body: String) -> Boolean,
    onCallNumber: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var replyTargetAddress by rememberSaveable { mutableStateOf<String?>(null) }
    var replyTargetLabel by rememberSaveable { mutableStateOf("") }
    var replyBody by rememberSaveable { mutableStateOf("") }

    val filteredMessages = remember(messages, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            messages
        } else {
            messages.filter {
                it.address.contains(q, ignoreCase = true) ||
                    (it.contactName?.contains(q, ignoreCase = true) == true) ||
                    it.body.contains(q, ignoreCase = true)
            }
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!hasReadSmsPerm) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Companion SMS Inbox",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "View recent SMS offline & send distraction-free replies without changing your default RCS messaging app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FilledTonalButton(
                        onClick = onRequestSmsPermissions,
                        shape = PillShape,
                    ) {
                        Text("Allow SMS Access")
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = PillShape,
                placeholder = { Text("Search messages") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear")
                        }
                    }
                },
            )

            val motionScheme = MaterialTheme.motionScheme
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 20.dp),
            ) {
                items(filteredMessages, key = { "sms_${it.id}_${it.timestampEpochMs}" }) { item ->
                    val senderLabel = item.contactName ?: item.address
                    val relativeTime = remember(item.timestampEpochMs) {
                        DateUtils.getRelativeTimeSpanString(
                            item.timestampEpochMs,
                            System.currentTimeMillis(),
                            DateUtils.MINUTE_IN_MILLIS,
                            DateUtils.FORMAT_ABBREV_RELATIVE,
                        ).toString()
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = motionScheme.fastEffectsSpec(),
                                placementSpec = motionScheme.defaultSpatialSpec<IntOffset>(),
                                fadeOutSpec = motionScheme.fastEffectsSpec(),
                            )
                            .clip(RoundedCornerShape(20.dp))
                            .clickable {
                                replyTargetAddress = item.address
                                replyTargetLabel = senderLabel
                                replyBody = ""
                            },
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = senderLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (item.isIncoming) relativeTime else "You · $relativeTime",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = item.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }

    val activeTarget = replyTargetAddress
    if (activeTarget != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { replyTargetAddress = null },
            sheetState = sheetState,
        ) {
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
                            text = "Reply to $replyTargetLabel",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = activeTarget,
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = {
                            replyTargetAddress = null
                            onCallNumber(activeTarget)
                        },
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = "Call", tint = MaterialTheme.colorScheme.primary)
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "In Focus Mode — will reply later.",
                        "Calling you back shortly.",
                        "On my way!",
                        "Can't talk right now.",
                    ).forEach { template ->
                        Surface(
                            shape = PillShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(PillShape)
                                .clickable { replyBody = template },
                        ) {
                            Text(
                                text = template,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = replyBody,
                    onValueChange = { replyBody = it },
                    label = { Text("Quick SMS reply") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4,
                )

                Button(
                    onClick = {
                        if (onSendSms(activeTarget, replyBody)) {
                            replyTargetAddress = null
                        }
                    },
                    enabled = replyBody.isNotBlank(),
                    shape = PillShape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Send SMS")
                }
            }
        }
    }
}

@Composable
private fun ExpressiveVoicemailTabView(
    voicemailState: VoicemailPersistedState,
    onOpenSettings: () -> Unit,
    onMarkRead: (String) -> Unit,
    onDelete: (String) -> Unit,
    onCallBack: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var playingId by remember { mutableStateOf<String?>(null) }
    var playbackFraction by remember { mutableFloatStateOf(0f) }
    var activePlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopCurrentPlayback() {
        runCatching { activePlayer?.stop() }
        runCatching { activePlayer?.release() }
        activePlayer = null
        playingId = null
        playbackFraction = 0f
    }

    DisposableEffect(Unit) {
        onDispose { stopCurrentPlayback() }
    }

    LaunchedEffect(playingId) {
        val player = activePlayer
        while (isActive && playingId != null && player != null) {
            val fraction = runCatching {
                val dur = player.duration.coerceAtLeast(1)
                (player.currentPosition.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            }.getOrDefault(0f)
            playbackFraction = fraction
            delay(150L)
        }
    }

    val config = voicemailState.config
    val modeSummary = if (config.enabled) {
        val greetingKind = if (config.useCustomAudioGreeting) "Custom voice" else "TTS greeting"
        val focusNote = if (config.autoVoicemailInFocus) " · Focus auto-pickup" else ""
        "Active · ${config.ringDelaySeconds}s ring delay · $greetingKind$focusNote"
    } else {
        "On-Device Voicemail paused"
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "__vm_status_banner__") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(onClick = onOpenSettings),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "On-Device Voicemail",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = modeSummary,
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    FilledTonalButton(
                        onClick = onOpenSettings,
                        shape = PillShape,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Configure")
                    }
                }
            }
        }

        if (voicemailState.items.isEmpty()) {
            item(key = "__vm_empty__") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Voicemail,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = "No voicemails yet",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Unanswered calls or calls sent to voicemail during Focus Mode will play your greeting and save the caller's audio right here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        } else {
            items(voicemailState.items, key = { it.id }) { item ->
                val isPlaying = playingId == item.id
                val animatedProgress by animateFloatAsState(
                    targetValue = if (isPlaying) playbackFraction else 0f,
                    label = "vmPlayProgress",
                )
                val relativeTime = remember(item.timestampEpochMs) {
                    DateUtils.getRelativeTimeSpanString(
                        item.timestampEpochMs,
                        System.currentTimeMillis(),
                        DateUtils.MINUTE_IN_MILLIS,
                        DateUtils.FORMAT_ABBREV_RELATIVE,
                    ).toString()
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (!item.isRead) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = item.contactName ?: item.number,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!item.isRead) {
                                        Surface(
                                            shape = PillShape,
                                            color = MaterialTheme.colorScheme.primary,
                                        ) {
                                            Text(
                                                text = "New",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = buildString {
                                        if (item.contactName != null) {
                                            append(item.number)
                                            append(" · ")
                                        }
                                        append(relativeTime)
                                        append(" · ")
                                        append("${item.durationSeconds}s")
                                    },
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (isPlaying) {
                            LinearWavyProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onClick = {
                                    if (isPlaying) {
                                        stopCurrentPlayback()
                                    } else {
                                        stopCurrentPlayback()
                                        onMarkRead(item.id)
                                        val file = File(item.filePath)
                                        if (file.exists()) {
                                            val player = MediaPlayer()
                                            val ok = runCatching {
                                                player.setDataSource(file.absolutePath)
                                                player.setOnCompletionListener {
                                                    stopCurrentPlayback()
                                                }
                                                player.prepare()
                                                player.start()
                                            }.isSuccess
                                            if (ok) {
                                                activePlayer = player
                                                playingId = item.id
                                            } else {
                                                runCatching { player.release() }
                                            }
                                        }
                                    }
                                },
                                shape = PillShape,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isPlaying) "Pause" else "Play")
                            }

                            FilledTonalButton(
                                onClick = { onCallBack(item.number) },
                                shape = PillShape,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Call,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Call")
                            }

                            IconButton(
                                onClick = {
                                    if (isPlaying) stopCurrentPlayback()
                                    onDelete(item.id)
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete voicemail",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoicemailSettingsSheetContent(
    config: VoicemailConfig,
    isDefaultDialer: Boolean,
    hasCorePerms: Boolean,
    hasSmsPerm: Boolean,
    onRequestDefaultDialer: () -> Unit,
    onRequestCorePerms: (Boolean) -> Unit,
    onUpdateConfig: ((VoicemailConfig) -> VoicemailConfig) -> Unit,
) {
    val context = LocalContext.current

    var greetingDraft by remember(config.greetingText) { mutableStateOf(config.greetingText) }
    var smsDraft by remember(config.autoSmsText) { mutableStateOf(config.autoSmsText) }
    var hasCustomGreeting by remember { mutableStateOf(PhoneManager.hasCustomGreetingFile(context)) }

    var isRecordingCustomGreeting by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var customRecorder by remember { mutableStateOf<MediaRecorder?>(null) }

    var isPlayingPreview by remember { mutableStateOf(false) }
    var previewPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var previewTts by remember { mutableStateOf<TextToSpeech?>(null) }

    fun stopCustomGreetingRecorder() {
        val rec = customRecorder
        customRecorder = null
        isRecordingCustomGreeting = false
        if (rec != null) {
            runCatching { rec.stop() }
            runCatching { rec.release() }
        }
        hasCustomGreeting = PhoneManager.hasCustomGreetingFile(context)
    }

    fun stopPreviewPlayback() {
        runCatching { previewPlayer?.stop() }
        runCatching { previewPlayer?.release() }
        previewPlayer = null
        runCatching { previewTts?.stop() }
        isPlayingPreview = false
    }

    DisposableEffect(Unit) {
        onDispose {
            stopCustomGreetingRecorder()
            stopPreviewPlayback()
            previewTts?.shutdown()
            previewTts = null
        }
    }

    LaunchedEffect(isRecordingCustomGreeting) {
        recordingSeconds = 0
        while (isActive && isRecordingCustomGreeting && recordingSeconds < 30) {
            delay(1_000L)
            recordingSeconds += 1
        }
        if (isRecordingCustomGreeting && recordingSeconds >= 30) {
            stopCustomGreetingRecorder()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Voicemail & Dialer Settings",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )

        // Permissions & Role readiness card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Readiness",
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = onRequestDefaultDialer,
                        shape = PillShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (isDefaultDialer) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Default Phone")
                        } else {
                            Text("Set Default Phone")
                        }
                    }

                    FilledTonalButton(
                        onClick = { onRequestCorePerms(config.autoSmsEnabled) },
                        shape = PillShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (hasCorePerms) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Permissions OK")
                        } else {
                            Text("Grant Mic & Calls")
                        }
                    }
                }
            }
        }

        // Master Voicemail Toggle & Triggers
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "On-Device Voicemail",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Auto-answers unanswered calls, plays your greeting, and records a message locally.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = config.enabled,
                        onCheckedChange = { enabled ->
                            onUpdateConfig { it.copy(enabled = enabled) }
                        },
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Text(
                    text = "Ring delay before voicemail pickup",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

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
                    RING_DELAY_OPTIONS.forEach { seconds ->
                        ToggleButton(
                            checked = config.ringDelaySeconds == seconds,
                            onCheckedChange = {
                                onUpdateConfig { it.copy(ringDelaySeconds = seconds) }
                            },
                            buttonSize = ToggleButtonSize.Small,
                            shapes = ToggleButtonDefaults.shapesFor(ToggleButtonSize.Small),
                            colors = presetColors,
                        ) {
                            Text(
                                text = "${seconds}s",
                                style = MaterialTheme.typography.labelLarge.tabular(),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-voicemail during Focus Sessions",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "Immediately routes incoming calls to voicemail while Lite Mode is running.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = config.autoVoicemailInFocus,
                        onCheckedChange = { enabled ->
                            onUpdateConfig { it.copy(autoVoicemailInFocus = enabled) }
                        },
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Text(
                    text = "Unknown caller screening (non-contacts)",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = "Automatically intercepts numbers not in your Contacts and routes them straight to on-device voicemail.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val screeningColors = ToggleButtonDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                    )
                    listOf(
                        UnknownCallerScreeningMode.OFF to "Off",
                        UnknownCallerScreeningMode.DURING_FOCUS_ONLY to "Focus Only",
                        UnknownCallerScreeningMode.ALWAYS to "Always",
                    ).forEach { (mode, label) ->
                        ToggleButton(
                            checked = config.unknownCallerScreening == mode,
                            onCheckedChange = { checked ->
                                if (checked) {
                                    onUpdateConfig { it.copy(unknownCallerScreening = mode) }
                                }
                            },
                            buttonSize = ToggleButtonSize.Small,
                            shapes = ToggleButtonDefaults.shapesFor(ToggleButtonSize.Small),
                            colors = screeningColors,
                        ) {
                            Text(label)
                        }
                    }
                }
            }
        }

        // Greeting Configuration Card (TTS vs Custom Voice)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Voicemail Greeting",
                    style = MaterialTheme.typography.titleMedium,
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val greetingColors = ToggleButtonDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                    )
                    listOf(
                        false to "Text-to-Speech",
                        true to "Custom Voice",
                    ).forEach { (useCustom, label) ->
                        ToggleButton(
                            checked = config.useCustomAudioGreeting == useCustom,
                            onCheckedChange = { checked ->
                                if (checked) onUpdateConfig { it.copy(useCustomAudioGreeting = useCustom) }
                            },
                            buttonSize = ToggleButtonSize.Small,
                            shapes = ToggleButtonDefaults.shapesFor(ToggleButtonSize.Small),
                            colors = greetingColors,
                        ) {
                            Text(label)
                        }
                    }
                }

                if (!config.useCustomAudioGreeting) {
                    OutlinedTextField(
                        value = greetingDraft,
                        onValueChange = { text ->
                            greetingDraft = text
                            onUpdateConfig { it.copy(greetingText = text) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        label = { Text("Spoken greeting script") },
                        minLines = 2,
                        maxLines = 4,
                    )

                    FilledTonalButton(
                        onClick = {
                            stopPreviewPlayback()
                            isPlayingPreview = true
                            val tts = TextToSpeech(context) { status ->
                                if (status == TextToSpeech.SUCCESS) {
                                    previewTts?.language = Locale.getDefault()
                                    previewTts?.speak(
                                        greetingDraft.ifBlank { "Please leave a message after the tone." },
                                        TextToSpeech.QUEUE_FLUSH,
                                        null,
                                        "preview_vm",
                                    )
                                }
                                isPlayingPreview = false
                            }
                            previewTts = tts
                        },
                        shape = PillShape,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Preview TTS Greeting")
                    }
                } else {
                    Text(
                        text = if (isRecordingCustomGreeting) {
                            "Recording custom greeting... (${recordingSeconds}s / 30s)"
                        } else if (hasCustomGreeting) {
                            "Custom voice greeting saved and ready."
                        } else {
                            "Record a short voice greeting (up to 30 seconds)."
                        },
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = if (isRecordingCustomGreeting) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                if (isRecordingCustomGreeting) {
                                    stopCustomGreetingRecorder()
                                } else {
                                    val hasMic = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!hasMic) {
                                        onRequestCorePerms(false)
                                        return@Button
                                    }
                                    stopPreviewPlayback()
                                    val targetFile = PhoneManager.getCustomGreetingFile(context)
                                    val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        MediaRecorder(context)
                                    } else {
                                        @Suppress("DEPRECATION")
                                        MediaRecorder()
                                    }
                                    val started = runCatching {
                                        recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
                                        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                                        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                                        recorder.setAudioEncodingBitRate(64_000)
                                        recorder.setAudioSamplingRate(16_000)
                                        recorder.setOutputFile(targetFile.absolutePath)
                                        recorder.prepare()
                                        recorder.start()
                                    }.isSuccess
                                    if (started) {
                                        customRecorder = recorder
                                        isRecordingCustomGreeting = true
                                    } else {
                                        runCatching { recorder.release() }
                                    }
                                }
                            },
                            shape = PillShape,
                            colors = if (isRecordingCustomGreeting) {
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                )
                            } else {
                                ButtonDefaults.buttonColors()
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = if (isRecordingCustomGreeting) {
                                    Icons.Rounded.Stop
                                } else {
                                    Icons.Rounded.FiberManualRecord
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isRecordingCustomGreeting) "Stop" else "Record")
                        }

                        if (hasCustomGreeting && !isRecordingCustomGreeting) {
                            OutlinedButton(
                                onClick = {
                                    if (isPlayingPreview) {
                                        stopPreviewPlayback()
                                    } else {
                                        val file = PhoneManager.getCustomGreetingFile(context)
                                        if (file.exists()) {
                                            val player = MediaPlayer()
                                            val ok = runCatching {
                                                player.setDataSource(file.absolutePath)
                                                player.setOnCompletionListener {
                                                    stopPreviewPlayback()
                                                }
                                                player.prepare()
                                                player.start()
                                            }.isSuccess
                                            if (ok) {
                                                previewPlayer = player
                                                isPlayingPreview = true
                                            } else {
                                                runCatching { player.release() }
                                            }
                                        }
                                    }
                                },
                                shape = PillShape,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = if (isPlayingPreview) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isPlayingPreview) "Stop" else "Play")
                            }
                        }
                    }
                }
            }
        }

        // Auto-SMS Fallback Configuration Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-SMS Follow-Up",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Text the caller automatically after voicemail answers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = config.autoSmsEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateConfig { it.copy(autoSmsEnabled = enabled) }
                            if (enabled && !hasSmsPerm) {
                                onRequestCorePerms(true)
                            }
                        },
                    )
                }

                if (config.autoSmsEnabled) {
                    OutlinedTextField(
                        value = smsDraft,
                        onValueChange = { text ->
                            smsDraft = text
                            onUpdateConfig { it.copy(autoSmsText = text) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        label = { Text("Auto-SMS message") },
                        minLines = 2,
                        maxLines = 3,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}
