package com.litephone.app.phone

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.telecom.Call
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Voicemail
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.litephone.app.LitePhoneApplication
import com.litephone.app.ui.theme.LitePhoneTheme
import com.litephone.app.ui.theme.PillShape
import com.litephone.app.ui.theme.RollingCountdownText
import com.litephone.app.ui.theme.tabular
import kotlinx.coroutines.delay
import java.util.Locale

class InCallActivity : ComponentActivity() {

    private var proximityWakeLock: PowerManager.WakeLock? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenFlags()
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        proximityWakeLock = powerManager.newWakeLock(
            PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK,
            "LitePhone:InCall",
        ).apply {
            setReferenceCounted(false)
            acquire()
        }
        enableEdgeToEdge()

        val container = (application as LitePhoneApplication).container

        setContent {
            val focusState by container.focusRepository.state.collectAsStateWithLifecycle()
            val callState by LiteInCallService.callUiState.collectAsStateWithLifecycle()
            val vmState by PhoneManager.state.collectAsStateWithLifecycle()

            LaunchedEffect(callState?.telecomState) {
                val state = callState?.telecomState
                if (state == null || state == Call.STATE_DISCONNECTED) {
                    delay(650L)
                    if (LiteInCallService.callUiState.value == null ||
                        LiteInCallService.callUiState.value?.telecomState == Call.STATE_DISCONNECTED
                    ) {
                        finish()
                    }
                }
            }

            LitePhoneTheme(
                themeMode = focusState.themeMode,
                useDynamicColor = focusState.useDynamicColor,
            ) {
                InCallScreen(
                    callState = callState,
                    maxVoicemailSeconds = vmState.config.maxRecordingSeconds.coerceAtLeast(15),
                    quickRejectTemplates = vmState.config.quickRejectTemplates,
                    onAnswer = { LiteInCallService.activeInstance?.answerCurrentCall() },
                    onHangup = {
                        LiteInCallService.activeInstance?.hangupCurrentCall()
                        finish()
                    },
                    onSendToVoicemail = {
                        LiteInCallService.activeInstance?.sendCurrentCallToVoicemailNow()
                    },
                    onRejectWithQuickSms = { message ->
                        LiteInCallService.activeInstance?.rejectWithQuickSms(message)
                        finish()
                    },
                    onTakeOverFromVoicemail = {
                        LiteInCallService.activeInstance?.takeOverCallFromVoicemail()
                    },
                    onToggleMute = { LiteInCallService.activeInstance?.toggleMute() },
                    onToggleSpeaker = { LiteInCallService.activeInstance?.toggleSpeakerphone() },
                    onSendDtmf = { digit -> LiteInCallService.activeInstance?.sendDtmf(digit) },
                )
            }
        }
    }

    override fun onDestroy() {
        proximityWakeLock?.let { if (it.isHeld) it.release() }
        proximityWakeLock = null
        super.onDestroy()
    }

    private fun configureLockScreenFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InCallScreen(
    callState: ActiveCallUiState?,
    maxVoicemailSeconds: Int,
    quickRejectTemplates: List<String> = emptyList(),
    onAnswer: () -> Unit,
    onHangup: () -> Unit,
    onSendToVoicemail: () -> Unit,
    onRejectWithQuickSms: (String) -> Unit = {},
    onTakeOverFromVoicemail: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onSendDtmf: (Char) -> Unit,
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showKeypad by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(callState?.connectedAtEpochMs, callState?.telecomState) {
        while (callState?.telecomState == Call.STATE_ACTIVE) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val state = callState ?: ActiveCallUiState(number = "Ending call...", telecomState = Call.STATE_DISCONNECTED)
    val isRinging = state.telecomState == Call.STATE_RINGING
    val isVoicemailHandling = state.voicemailPhase == VoicemailPhase.PLAYING_GREETING ||
        state.voicemailPhase == VoicemailPhase.RECORDING_MESSAGE

    val statusBadgeText = when {
        state.voicemailPhase == VoicemailPhase.PLAYING_GREETING -> "Voicemail · Playing greeting"
        state.voicemailPhase == VoicemailPhase.RECORDING_MESSAGE -> "Voicemail · Recording message"
        isRinging -> "Incoming call"
        state.telecomState == Call.STATE_DIALING || state.telecomState == Call.STATE_CONNECTING -> "Calling..."
        state.telecomState == Call.STATE_HOLDING -> "On hold"
        state.telecomState == Call.STATE_DISCONNECTED -> "Call ended"
        state.connectedAtEpochMs != null -> formatElapsedCallSeconds(
            ((nowMs - state.connectedAtEpochMs).coerceAtLeast(0L)) / 1_000L,
        )
        else -> "Connected"
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Expressive Caller Hero Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(32.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val pulseTransition = rememberInfiniteTransition(label = "incomingRingPulse")
                    val badgePulseScale by pulseTransition.animateFloat(
                        initialValue = 0.97f,
                        targetValue = 1.04f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse,
                        ),
                        label = "ringBadgeScale",
                    )
                    Surface(
                        shape = PillShape,
                        color = if (isVoicemailHandling) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        modifier = if (isRinging) {
                            Modifier.graphicsLayer {
                                scaleX = badgePulseScale
                                scaleY = badgePulseScale
                            }
                        } else {
                            Modifier
                        },
                    ) {
                        RollingCountdownText(
                            text = statusBadgeText,
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = if (isVoicemailHandling) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }

                    if (isRinging && state.voicemailCountdownSeconds != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        RollingCountdownText(
                            text = when {
                                state.isScreenedUnknownCaller ->
                                    "Unknown Caller Screening · Sending to voicemail..."
                                state.isFocusAutoVoicemail ->
                                    "Focus Mode · Sending to voicemail in ${state.voicemailCountdownSeconds}s"
                                else ->
                                    "Auto-voicemail in ${state.voicemailCountdownSeconds}s"
                            },
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.primary,
                            rollUp = false,
                        )
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    Text(
                        text = state.displayName ?: state.number,
                        style = MaterialTheme.typography.displaySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (state.displayName != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = state.number,
                            style = MaterialTheme.typography.titleMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Middle Section: Active Voicemail Answering Machine Card OR Optional DTMF Keypad
            if (isVoicemailHandling) {
                val progressTarget = if (state.voicemailPhase == VoicemailPhase.PLAYING_GREETING) {
                    0.15f
                } else {
                    (state.voicemailRecordingSeconds.toFloat() / maxVoicemailSeconds.toFloat())
                        .coerceIn(0.05f, 1f)
                }
                val animatedProgress by animateFloatAsState(
                    targetValue = progressTarget,
                    label = "voicemailRecordProgress",
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Voicemail,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = if (state.voicemailPhase == VoicemailPhase.PLAYING_GREETING) {
                                    "Playing your greeting..."
                                } else {
                                    "Recording caller (${state.voicemailRecordingSeconds}s / ${maxVoicemailSeconds}s)"
                                },
                                style = MaterialTheme.typography.titleMedium.tabular(),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        LinearWavyProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        )

                        Text(
                            text = "Speaker routing is active so the caller hears your greeting and Lite Phone captures their message locally.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        FilledTonalButton(
                            onClick = onTakeOverFromVoicemail,
                            shape = PillShape,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhoneInTalk,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Pick Up & Talk Instead")
                        }
                    }
                }
            } else {
                AnimatedVisibility(visible = showKeypad && !isRinging) {
                    InCallDtmfPad(onDigit = onSendDtmf)
                }
            }

            // Bottom Action Controls
            if (isRinging) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (quickRejectTemplates.isNotEmpty() && state.number != "Unknown") {
                        Text(
                            text = "Quick SMS & Decline",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            quickRejectTemplates.forEach { template ->
                                Surface(
                                    onClick = { onRejectWithQuickSms(template) },
                                    shape = PillShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ) {
                                    Text(
                                        text = template,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }

                    FilledTonalButton(
                        onClick = onSendToVoicemail,
                        shape = PillShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Voicemail,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Send to Voicemail",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Button(
                            onClick = onHangup,
                            shape = PillShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 64.dp),
                        ) {
                            Icon(Icons.Rounded.CallEnd, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Decline", style = MaterialTheme.typography.titleMedium)
                        }

                        Button(
                            onClick = onAnswer,
                            shape = PillShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 64.dp),
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Answer", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (!isVoicemailHandling) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            InCallTogglePill(
                                label = if (state.isMuted) "Muted" else "Mute",
                                active = state.isMuted,
                                icon = if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                onClick = onToggleMute,
                                modifier = Modifier.weight(1f),
                            )
                            InCallTogglePill(
                                label = "Keypad",
                                active = showKeypad,
                                icon = Icons.Rounded.Dialpad,
                                onClick = { showKeypad = !showKeypad },
                                modifier = Modifier.weight(1f),
                            )
                            InCallTogglePill(
                                label = "Speaker",
                                active = state.isSpeakerOn,
                                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                onClick = onToggleSpeaker,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Button(
                        onClick = onHangup,
                        shape = PillShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 62.dp),
                    ) {
                        Icon(Icons.Rounded.CallEnd, contentDescription = null)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (isVoicemailHandling) "Stop Voicemail & Hang Up" else "End Call",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InCallTogglePill(
    label: String,
    active: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        onClick = onClick,
        shape = PillShape,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = if (active) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = if (active) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
        modifier = modifier,
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
private fun InCallDtmfPad(
    onDigit: (Char) -> Unit,
) {
    val rows = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9'),
        listOf('*', '0', '#'),
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { digit ->
                        FilledTonalButton(
                            onClick = { onDigit(digit) },
                            shape = PillShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                        ) {
                            Text(
                                text = digit.toString(),
                                style = MaterialTheme.typography.titleLarge.tabular(),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatElapsedCallSeconds(totalSeconds: Long): String {
    val hrs = totalSeconds / 3600L
    val mins = (totalSeconds % 3600L) / 60L
    val secs = totalSeconds % 60L
    return if (hrs > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}
