package com.litephone.app.phone

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.VideoProfile
import android.telephony.SmsManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.litephone.app.LitePhoneApplication
import com.litephone.app.R
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale

enum class VoicemailPhase {
    IDLE,
    COUNTDOWN,
    PLAYING_GREETING,
    RECORDING_MESSAGE,
}

data class ActiveCallUiState(
    val number: String = "Unknown",
    val displayName: String? = null,
    val telecomState: Int = Call.STATE_NEW,
    val connectedAtEpochMs: Long? = null,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val voicemailPhase: VoicemailPhase = VoicemailPhase.IDLE,
    val voicemailCountdownSeconds: Int? = null,
    val voicemailRecordingSeconds: Int = 0,
    val isFocusAutoVoicemail: Boolean = false,
    val isScreenedUnknownCaller: Boolean = false,
)

class LiteInCallService : InCallService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var currentCall: Call? = null
    private var ringCountdownJob: Job? = null
    private var voicemailJob: Job? = null
    private var activeRecorder: MediaRecorder? = null
    private var activeRecordingFile: File? = null
    private var recordingStartedAtMs: Long = 0L
    private var activeGreetingPlayer: MediaPlayer? = null
    private var ttsEngine: TextToSpeech? = null

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            syncCallUiState(call)
            if (state == Call.STATE_RINGING) {
                showIncomingCallNotification(call)
                if (ringCountdownJob?.isActive != true && voicemailJob?.isActive != true) {
                    maybeScheduleAutoVoicemail(call)
                }
            } else {
                ringCountdownJob?.cancel()
                ringCountdownJob = null
                cancelIncomingCallNotification()
                if (voicemailJob?.isActive != true) {
                    _callUiState.update {
                        it?.copy(
                            voicemailPhase = VoicemailPhase.IDLE,
                            voicemailCountdownSeconds = null,
                        )
                    }
                }
            }
            if (state == Call.STATE_DISCONNECTED || state == Call.STATE_DISCONNECTING) {
                finalizeVoicemailIfRecording(call)
            }
        }

        override fun onDetailsChanged(call: Call, details: Call.Details?) {
            syncCallUiState(call)
        }
    }

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        PhoneManager.ensureLoaded(applicationContext)
    }

    override fun onDestroy() {
        cancelIncomingCallNotification()
        stopVoicemailPipeline(saveRecording = true)
        ttsEngine?.shutdown()
        ttsEngine = null
        if (activeInstance === this) {
            activeInstance = null
        }
        _callUiState.value = null
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        currentCall?.unregisterCallback(callCallback)
        currentCall = call
        call.registerCallback(callCallback)
        syncCallUiState(call)

        if (call.state == Call.STATE_RINGING) {
            showIncomingCallNotification(call)
            maybeScheduleAutoVoicemail(call)
        }

        val launchIntent = Intent(this, InCallActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        runCatching { startActivity(launchIntent) }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        call.unregisterCallback(callCallback)
        cancelIncomingCallNotification()
        finalizeVoicemailIfRecording(call)
        ringCountdownJob?.cancel()
        ringCountdownJob = null
        if (currentCall === call) {
            currentCall = null
            _callUiState.value = null
        }
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        super.onCallAudioStateChanged(audioState)
        if (audioState != null) {
            _callUiState.update { existing ->
                existing?.copy(
                    isMuted = audioState.isMuted,
                    isSpeakerOn = (audioState.route and CallAudioState.ROUTE_SPEAKER) != 0,
                )
            }
        }
    }

    fun answerCurrentCall() {
        val call = currentCall ?: return
        ringCountdownJob?.cancel()
        ringCountdownJob = null
        cancelIncomingCallNotification()
        _callUiState.update {
            it?.copy(voicemailPhase = VoicemailPhase.IDLE, voicemailCountdownSeconds = null)
        }
        runCatching { call.answer(VideoProfile.STATE_AUDIO_ONLY) }
    }

    fun hangupCurrentCall() {
        val call = currentCall ?: return
        ringCountdownJob?.cancel()
        ringCountdownJob = null
        cancelIncomingCallNotification()
        finalizeVoicemailIfRecording(call)
        runCatching {
            if (call.state == Call.STATE_RINGING) {
                call.reject(false, null)
            } else {
                call.disconnect()
            }
        }
    }

    fun sendCurrentCallToVoicemailNow() {
        val call = currentCall ?: return
        ringCountdownJob?.cancel()
        ringCountdownJob = null
        startOnDeviceVoicemail(call)
    }

    fun rejectWithQuickSms(message: String) {
        val call = currentCall ?: return
        val number = call.details?.handle?.schemeSpecificPart?.takeIf { it.isNotBlank() }
            ?: _callUiState.value?.number
            ?: return
        PhoneManager.sendQuickSms(applicationContext, number, message)
        hangupCurrentCall()
    }

    fun takeOverCallFromVoicemail() {
        stopVoicemailPipeline(saveRecording = false)
        setSpeakerphone(false)
        _callUiState.update {
            it?.copy(
                voicemailPhase = VoicemailPhase.IDLE,
                voicemailCountdownSeconds = null,
                voicemailRecordingSeconds = 0,
            )
        }
    }

    fun toggleMute() {
        val currentlyMuted = _callUiState.value?.isMuted ?: false
        setMuted(!currentlyMuted)
        _callUiState.update { it?.copy(isMuted = !currentlyMuted) }
    }

    fun toggleSpeakerphone() {
        val currentlySpeaker = _callUiState.value?.isSpeakerOn ?: false
        setSpeakerphone(!currentlySpeaker)
    }

    fun sendDtmf(digit: Char) {
        val call = currentCall ?: return
        serviceScope.launch {
            runCatching {
                call.playDtmfTone(digit)
                delay(140L)
                call.stopDtmfTone()
            }
        }
    }

    private fun setSpeakerphone(enabled: Boolean) {
        val route = if (enabled) {
            CallAudioState.ROUTE_SPEAKER
        } else {
            CallAudioState.ROUTE_WIRED_OR_EARPIECE
        }
        runCatching { setAudioRoute(route) }
        _callUiState.update { it?.copy(isSpeakerOn = enabled) }
    }

    private fun syncCallUiState(call: Call) {
        val rawNumber = call.details?.handle?.schemeSpecificPart?.takeIf { it.isNotBlank() } ?: "Unknown"
        val resolvedName = _callUiState.value?.takeIf { it.number == rawNumber }?.displayName
            ?: PhoneManager.resolveContactNameSync(applicationContext, rawNumber)
        val nowConnectedAt = when {
            call.state == Call.STATE_ACTIVE -> _callUiState.value?.connectedAtEpochMs ?: System.currentTimeMillis()
            else -> _callUiState.value?.connectedAtEpochMs
        }
        val audio = callAudioState
        val current = _callUiState.value
        _callUiState.value = ActiveCallUiState(
            number = rawNumber,
            displayName = resolvedName,
            telecomState = call.state,
            connectedAtEpochMs = nowConnectedAt,
            isMuted = audio?.isMuted ?: current?.isMuted ?: false,
            isSpeakerOn = if (audio != null) {
                (audio.route and CallAudioState.ROUTE_SPEAKER) != 0
            } else {
                current?.isSpeakerOn ?: false
            },
            voicemailPhase = current?.voicemailPhase ?: VoicemailPhase.IDLE,
            voicemailCountdownSeconds = current?.voicemailCountdownSeconds,
            voicemailRecordingSeconds = current?.voicemailRecordingSeconds ?: 0,
            isFocusAutoVoicemail = current?.isFocusAutoVoicemail ?: false,
            isScreenedUnknownCaller = current?.isScreenedUnknownCaller ?: false,
        )
    }

    private fun maybeScheduleAutoVoicemail(call: Call) {
        if (ringCountdownJob?.isActive == true || voicemailJob?.isActive == true) return
        val config = PhoneManager.readStateSync(applicationContext).config
        if (!config.enabled) return

        val focusRepo = (applicationContext as? LitePhoneApplication)?.container?.focusRepository
        val activeSession = focusRepo?.readActiveSessionSnapshotSync()
        val focusActive = activeSession != null && activeSession.endEpochMs > System.currentTimeMillis()
        val rawNumber = call.details?.handle?.schemeSpecificPart?.takeIf { it.isNotBlank() } ?: ""
        val isVipCaller = rawNumber.isNotBlank() && focusRepo?.isVipNumberSync(rawNumber) == true
        val isKnownContact = rawNumber.isNotBlank() &&
            (_callUiState.value?.displayName != null ||
                PhoneManager.resolveContactNameSync(applicationContext, rawNumber) != null)
        val initialDelaySeconds = PhoneManager.computeVoicemailDelaySeconds(
            config = config,
            focusActive = focusActive,
            isKnownContact = isKnownContact,
            isVipCaller = isVipCaller,
        ) ?: return
        val shouldScreenUnknown = !isVipCaller && !isKnownContact && when (config.unknownCallerScreening) {
            UnknownCallerScreeningMode.ALWAYS -> true
            UnknownCallerScreeningMode.DURING_FOCUS_ONLY -> focusActive
            UnknownCallerScreeningMode.OFF -> false
        }
        val isFocusAuto = !isVipCaller && focusActive && config.autoVoicemailInFocus

        ringCountdownJob?.cancel()
        ringCountdownJob = serviceScope.launch {
            var remaining = initialDelaySeconds
            while (isActive && remaining > 0 && call.state == Call.STATE_RINGING) {
                _callUiState.update {
                    it?.copy(
                        voicemailPhase = VoicemailPhase.COUNTDOWN,
                        voicemailCountdownSeconds = remaining,
                        isFocusAutoVoicemail = isFocusAuto,
                        isScreenedUnknownCaller = shouldScreenUnknown,
                    )
                }
                delay(1_000L)
                remaining -= 1
            }
            if (isActive && call.state == Call.STATE_RINGING) {
                startOnDeviceVoicemail(call)
            }
        }
    }

    private fun showIncomingCallNotification(call: Call) {
        val notificationManager = getSystemService(NotificationManager::class.java) ?: return
        if (notificationManager.getNotificationChannel(INCOMING_CALL_CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                INCOMING_CALL_CHANNEL_ID,
                "Incoming calls",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Alerts and full-screen ring notifications for incoming calls"
                setSound(null, null)
            }
            notificationManager.createNotificationChannel(channel)
        }
        val rawNumber = call.details?.handle?.schemeSpecificPart?.takeIf { it.isNotBlank() } ?: "Unknown"
        val callerTitle = PhoneManager.resolveContactNameSync(applicationContext, rawNumber) ?: rawNumber
        val fullScreenIntent = Intent(this, InCallActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            INCOMING_CALL_REQ_CODE,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, INCOMING_CALL_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(callerTitle)
            .setContentText("Incoming call")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .build()
        notificationManager.notify(INCOMING_CALL_NOTIF_ID, notification)
    }

    private fun cancelIncomingCallNotification() {
        getSystemService(NotificationManager::class.java)?.cancel(INCOMING_CALL_NOTIF_ID)
    }

    /**
     * shortcut: stock unrooted Android forbids direct uplink audio injection or raw VOICE_DOWNLINK capture;
     * routes greeting + mic recording over speakerphone acoustic path, upgrade if privileged carrier/OEM APIs exist.
     */
    private fun startOnDeviceVoicemail(call: Call) {
        if (voicemailJob?.isActive == true) return
        val config = PhoneManager.readStateSync(applicationContext).config

        voicemailJob = serviceScope.launch {
            _callUiState.update {
                it?.copy(
                    voicemailPhase = VoicemailPhase.PLAYING_GREETING,
                    voicemailCountdownSeconds = null,
                    voicemailRecordingSeconds = 0,
                )
            }
            if (call.state == Call.STATE_RINGING) {
                runCatching { call.answer(VideoProfile.STATE_AUDIO_ONLY) }
                delay(900L)
            }
            setMuted(false)
            setSpeakerphone(true)
            delay(350L)

            if (call.state == Call.STATE_DISCONNECTED || call.state == Call.STATE_DISCONNECTING) {
                return@launch
            }

            playConfiguredGreeting(config)
            if (!isActive || call.state == Call.STATE_DISCONNECTED) return@launch

            playBeepTone()
            delay(420L)
            if (!isActive || call.state == Call.STATE_DISCONNECTED) return@launch

            _callUiState.update {
                it?.copy(
                    voicemailPhase = VoicemailPhase.RECORDING_MESSAGE,
                    voicemailRecordingSeconds = 0,
                )
            }

            val started = startRecordingCallerMessage()
            val maxSeconds = config.maxRecordingSeconds.coerceIn(15, 180)
            var elapsed = 0
            while (isActive && elapsed < maxSeconds && call.state != Call.STATE_DISCONNECTED) {
                delay(1_000L)
                elapsed += 1
                _callUiState.update {
                    it?.copy(voicemailRecordingSeconds = elapsed)
                }
            }

            if (started) {
                finalizeVoicemailIfRecording(call)
            }
            if (call.state != Call.STATE_DISCONNECTED && call.state != Call.STATE_DISCONNECTING) {
                runCatching { call.disconnect() }
            }
        }
    }

    private suspend fun playConfiguredGreeting(config: VoicemailConfig) {
        if (config.useCustomAudioGreeting && PhoneManager.hasCustomGreetingFile(applicationContext)) {
            val file = PhoneManager.getCustomGreetingFile(applicationContext)
            val finished = CompletableDeferred<Unit>()
            val player = MediaPlayer()
            activeGreetingPlayer = player
            val started = runCatching {
                player.setDataSource(file.absolutePath)
                player.setOnCompletionListener { finished.complete(Unit) }
                player.setOnErrorListener { _, _, _ ->
                    finished.complete(Unit)
                    true
                }
                player.prepare()
                player.start()
            }.isSuccess
            if (started) {
                withTimeoutOrNull(30_000L) { finished.await() }
            }
            runCatching { player.release() }
            activeGreetingPlayer = null
        } else {
            val text = config.greetingText.trim()
                .ifEmpty { "Please leave a message after the tone." }
            speakGreetingTts(text)
        }
    }

    private suspend fun speakGreetingTts(text: String) {
        val ready = CompletableDeferred<Boolean>()
        val done = CompletableDeferred<Unit>()
        val utteranceId = "lite_vm_greeting"

        val engine = TextToSpeech(applicationContext) { status ->
            ready.complete(status == TextToSpeech.SUCCESS)
        }
        ttsEngine = engine
        val initialized = withTimeoutOrNull(4_000L) { ready.await() } == true
        if (!initialized) {
            delay(1_500L)
            return
        }
        runCatching { engine.language = Locale.getDefault() }
        engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(id: String?) = Unit
                override fun onDone(id: String?) {
                    done.complete(Unit)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    done.complete(Unit)
                }
            },
        )
        val speakResult = runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }.getOrDefault(TextToSpeech.ERROR)
        if (speakResult == TextToSpeech.SUCCESS) {
            withTimeoutOrNull(25_000L) { done.await() }
        } else {
            delay(1_500L)
        }
    }

    private fun playBeepTone() {
        runCatching {
            val toneGen = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 85)
            toneGen.startTone(ToneGenerator.TONE_SUP_PIP, 360)
        }
    }

    private fun startRecordingCallerMessage(): Boolean {
        val hasMic = ContextCompat.checkSelfPermission(
            applicationContext,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) return false

        val outputFile = PhoneManager.createNewVoicemailFile(applicationContext)
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(applicationContext)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        val started = runCatching {
            recorder.setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioEncodingBitRate(64_000)
            recorder.setAudioSamplingRate(16_000)
            recorder.setOutputFile(outputFile.absolutePath)
            recorder.prepare()
            recorder.start()
        }.isSuccess

        return if (started) {
            activeRecorder = recorder
            activeRecordingFile = outputFile
            recordingStartedAtMs = System.currentTimeMillis()
            true
        } else {
            runCatching { recorder.release() }
            runCatching { outputFile.delete() }
            false
        }
    }

    private fun finalizeVoicemailIfRecording(call: Call) {
        val file = activeRecordingFile
        val startedAt = recordingStartedAtMs
        val wasVoicemailActive = _callUiState.value?.voicemailPhase == VoicemailPhase.PLAYING_GREETING ||
            _callUiState.value?.voicemailPhase == VoicemailPhase.RECORDING_MESSAGE

        stopVoicemailPipeline(saveRecording = true)

        if (file != null && file.exists() && file.length() > 256L) {
            val durationSec = ((System.currentTimeMillis() - startedAt) / 1_000L)
                .toInt()
                .coerceAtLeast(1)
            val number = call.details?.handle?.schemeSpecificPart?.takeIf { it.isNotBlank() }
                ?: _callUiState.value?.number
                ?: "Unknown"
            val contactName = _callUiState.value?.displayName
                ?: PhoneManager.resolveContactNameSync(applicationContext, number)
            PhoneManager.addVoicemail(
                context = applicationContext,
                item = VoicemailItem(
                    number = number,
                    contactName = contactName,
                    timestampEpochMs = System.currentTimeMillis(),
                    durationSeconds = durationSec,
                    filePath = file.absolutePath,
                    isRead = false,
                ),
            )
            maybeSendAutoSms(number)
        } else if (wasVoicemailActive) {
            val number = call.details?.handle?.schemeSpecificPart?.takeIf { it.isNotBlank() }
                ?: _callUiState.value?.number
            if (!number.isNullOrBlank() && number != "Unknown") {
                maybeSendAutoSms(number)
            }
        }
    }

    private fun stopVoicemailPipeline(saveRecording: Boolean) {
        voicemailJob?.cancel()
        voicemailJob = null
        runCatching { activeGreetingPlayer?.stop() }
        runCatching { activeGreetingPlayer?.release() }
        activeGreetingPlayer = null
        runCatching { ttsEngine?.stop() }

        val recorder = activeRecorder
        val file = activeRecordingFile
        activeRecorder = null
        activeRecordingFile = null
        recordingStartedAtMs = 0L

        if (recorder != null) {
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
        }
        if (!saveRecording && file != null) {
            runCatching { file.delete() }
        }
    }

    private fun maybeSendAutoSms(number: String) {
        val config = PhoneManager.readStateSync(applicationContext).config
        if (!config.autoSmsEnabled) return
        val message = config.autoSmsText.trim()
        if (message.isEmpty() || number.isBlank() || number == "Unknown") return
        val hasSmsPerm = ContextCompat.checkSelfPermission(
            applicationContext,
            Manifest.permission.SEND_SMS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasSmsPerm) return

        runCatching {
            val smsManager = applicationContext.getSystemService(SmsManager::class.java)
            smsManager?.sendTextMessage(number, null, message, null, null)
        }
    }

    companion object {
        private const val INCOMING_CALL_CHANNEL_ID = "lite_phone_incoming_calls"
        private const val INCOMING_CALL_REQ_CODE = 6101
        private const val INCOMING_CALL_NOTIF_ID = 6102

        @Volatile
        var activeInstance: LiteInCallService? = null
            private set

        private val _callUiState = MutableStateFlow<ActiveCallUiState?>(null)
        val callUiState: StateFlow<ActiveCallUiState?> = _callUiState.asStateFlow()
    }
}
