package com.litephone.app.phone

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.CallLog
import android.provider.ContactsContract
import android.telecom.TelecomManager
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.litephone.app.data.FocusPersistedStateSerializer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File
import java.util.UUID

@Serializable
enum class UnknownCallerScreeningMode {
    OFF,
    DURING_FOCUS_ONLY,
    ALWAYS,
}

@Serializable
data class VoicemailConfig(
    val enabled: Boolean = true,
    val ringDelaySeconds: Int = 20,
    val autoVoicemailInFocus: Boolean = false,
    val useCustomAudioGreeting: Boolean = false,
    val greetingText: String = "Hi, I cannot come to the phone right now. Please leave your name and message after the tone.",
    val maxRecordingSeconds: Int = 60,
    val autoSmsEnabled: Boolean = false,
    val autoSmsText: String = "I missed your call and recorded a voicemail on Lite Phone. I'll get back to you soon.",
    val unknownCallerScreening: UnknownCallerScreeningMode = UnknownCallerScreeningMode.OFF,
    val quickRejectTemplates: List<String> = listOf(
        "In a focus session — please text me.",
        "Can't talk right now, I'll call you back soon.",
        "On my way!",
    ),
)

@Serializable
data class VoicemailItem(
    val id: String = UUID.randomUUID().toString(),
    val number: String,
    val contactName: String? = null,
    val timestampEpochMs: Long,
    val durationSeconds: Int,
    val filePath: String,
    val isRead: Boolean = false,
)

@Serializable
data class VoicemailPersistedState(
    val config: VoicemailConfig = VoicemailConfig(),
    val items: List<VoicemailItem> = emptyList(),
)

data class ContactEntry(
    val id: Long,
    val name: String,
    val number: String,
    val starred: Boolean,
    val t9Digits: String,
)

data class CallLogEntry(
    val id: Long,
    val number: String,
    val name: String?,
    val type: Int,
    val timestampEpochMs: Long,
    val durationSeconds: Long,
)

object PhoneManager {

    private const val VOICEMAIL_DIR = "voicemails"
    private const val STATE_FILE_NAME = "voicemail_state.json"
    private const val CUSTOM_GREETING_FILE_NAME = "custom_greeting.m4a"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    @Volatile
    private var isInitialized = false

    private val _state = MutableStateFlow(VoicemailPersistedState())
    val state: StateFlow<VoicemailPersistedState> = _state.asStateFlow()

    fun ensureLoaded(context: Context) {
        if (isInitialized) return
        val appContext = context.applicationContext
        scope.launch {
            mutex.withLock {
                if (isInitialized) return@withLock
                val stateFile = getStateFile(appContext)
                if (stateFile.exists()) {
                    val raw = runCatching { stateFile.readText() }.getOrDefault("")
                    _state.value = decodeState(raw)
                }
                isInitialized = true
            }
        }
    }

    fun readStateSync(context: Context): VoicemailPersistedState {
        if (isInitialized) return _state.value
        val file = getStateFile(context.applicationContext)
        if (!file.exists()) return VoicemailPersistedState()
        val raw = runCatching { file.readText() }.getOrDefault("")
        val decoded = decodeState(raw)
        _state.value = decoded
        isInitialized = true
        return decoded
    }

    fun updateConfig(context: Context, transform: (VoicemailConfig) -> VoicemailConfig) {
        updateState(context) { current ->
            current.copy(config = transform(current.config))
        }
    }

    fun addVoicemail(context: Context, item: VoicemailItem) {
        updateState(context) { current ->
            current.copy(items = listOf(item) + current.items)
        }
    }

    fun markVoicemailRead(context: Context, id: String) {
        updateState(context) { current ->
            current.copy(
                items = current.items.map { item ->
                    if (item.id == id && !item.isRead) item.copy(isRead = true) else item
                },
            )
        }
    }

    fun deleteVoicemail(context: Context, id: String) {
        updateState(context) { current ->
            val target = current.items.firstOrNull { it.id == id }
            if (target != null) {
                runCatching { File(target.filePath).delete() }
            }
            current.copy(items = current.items.filterNot { it.id == id })
        }
    }

    fun getVoicemailDirectory(context: Context): File =
        File(context.applicationContext.filesDir, VOICEMAIL_DIR).apply { mkdirs() }

    fun getCustomGreetingFile(context: Context): File =
        File(getVoicemailDirectory(context), CUSTOM_GREETING_FILE_NAME)

    fun hasCustomGreetingFile(context: Context): Boolean {
        val file = getCustomGreetingFile(context)
        return file.exists() && file.length() > 256L
    }

    fun createNewVoicemailFile(context: Context, timestampMs: Long = System.currentTimeMillis()): File =
        File(getVoicemailDirectory(context), "vm_$timestampMs.m4a")

    fun isDefaultDialer(context: Context): Boolean {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleHeld = runCatching {
                appContext.getSystemService(RoleManager::class.java)
                    ?.isRoleHeld(RoleManager.ROLE_DIALER) == true
            }.getOrDefault(false)
            if (roleHeld) return true
        }
        val telecom = appContext.getSystemService(TelecomManager::class.java)
        return runCatching { telecom?.defaultDialerPackage == appContext.packageName }.getOrDefault(false)
    }

    fun createRequestDefaultDialerIntent(context: Context): Intent? {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = appContext.getSystemService(RoleManager::class.java)
            val roleIntent = runCatching {
                if (roleManager != null &&
                    roleManager.isRoleAvailable(RoleManager.ROLE_DIALER) &&
                    !roleManager.isRoleHeld(RoleManager.ROLE_DIALER)
                ) {
                    roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER)
                } else {
                    null
                }
            }.getOrNull()
            if (roleIntent != null) return roleIntent
        }
        return Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
            putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, appContext.packageName)
        }
    }

    fun hasCorePhonePermissions(context: Context): Boolean {
        val required = listOf(
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.RECORD_AUDIO,
        )
        return required.all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun placeCall(context: Context, rawNumber: String) {
        val cleaned = rawNumber.trim()
        if (cleaned.isEmpty()) return
        val uri = Uri.fromParts("tel", cleaned, null)
        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE,
        ) == PackageManager.PERMISSION_GRANTED

        if (hasCallPermission) {
            val telecom = context.getSystemService(TelecomManager::class.java)
            val placed = runCatching {
                telecom?.placeCall(uri, Bundle())
                telecom != null
            }.getOrDefault(false)
            if (placed) return

            val callIntent = Intent(Intent.ACTION_CALL, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(callIntent) }.isSuccess) return
        }

        val dialIntent = Intent(Intent.ACTION_DIAL, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(dialIntent) }
    }

    fun sendQuickSms(context: Context, rawNumber: String, message: String): Boolean {
        val cleaned = rawNumber.trim()
        val text = message.trim()
        if (cleaned.isEmpty() || cleaned == "Unknown" || text.isEmpty()) return false
        val hasSmsPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasSmsPerm) {
            val sentDirect = runCatching {
                val smsManager = context.getSystemService(SmsManager::class.java)
                smsManager?.sendTextMessage(cleaned, null, text, null, null)
                smsManager != null
            }.getOrDefault(false)
            if (sentDirect) return true
        }
        return runCatching {
            val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", cleaned, null)).apply {
                putExtra("sms_body", text)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(smsIntent)
            true
        }.getOrDefault(false)
    }

    suspend fun loadContacts(context: Context): List<ContactEntry> = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return@withContext emptyList()
        }
        val entries = ArrayList<ContactEntry>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.STARRED,
        )
        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.STARRED} DESC, ${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} ASC",
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val starCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.STARRED)
                while (cursor.moveToNext()) {
                    val id = if (idCol >= 0) cursor.getLong(idCol) else 0L
                    val name = (if (nameCol >= 0) cursor.getString(nameCol) else null)?.trim().orEmpty()
                    val number = (if (numCol >= 0) cursor.getString(numCol) else null)?.trim().orEmpty()
                    if (name.isEmpty() || number.isEmpty()) continue
                    val starred = if (starCol >= 0) cursor.getInt(starCol) == 1 else false
                    entries.add(
                        ContactEntry(
                            id = id,
                            name = name,
                            number = number,
                            starred = starred,
                            t9Digits = t9DigitsForName(name),
                        ),
                    )
                }
            }
        }
        deduplicateContacts(entries)
    }

    suspend fun loadCallLogs(context: Context, limit: Int = 80): List<CallLogEntry> =
        withContext(Dispatchers.IO) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return@withContext emptyList()
            }
            val list = ArrayList<CallLogEntry>()
            val projection = arrayOf(
                CallLog.Calls._ID,
                CallLog.Calls.NUMBER,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION,
            )
            runCatching {
                context.contentResolver.query(
                    CallLog.Calls.CONTENT_URI,
                    projection,
                    null,
                    null,
                    "${CallLog.Calls.DATE} DESC",
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndex(CallLog.Calls._ID)
                    val numCol = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                    val nameCol = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                    val typeCol = cursor.getColumnIndex(CallLog.Calls.TYPE)
                    val dateCol = cursor.getColumnIndex(CallLog.Calls.DATE)
                    val durCol = cursor.getColumnIndex(CallLog.Calls.DURATION)
                    while (cursor.moveToNext() && list.size < limit) {
                        val number = (if (numCol >= 0) cursor.getString(numCol) else null)?.trim().orEmpty()
                        if (number.isEmpty()) continue
                        list.add(
                            CallLogEntry(
                                id = if (idCol >= 0) cursor.getLong(idCol) else list.size.toLong(),
                                number = number,
                                name = (if (nameCol >= 0) cursor.getString(nameCol) else null)?.takeIf { it.isNotBlank() },
                                type = if (typeCol >= 0) cursor.getInt(typeCol) else CallLog.Calls.INCOMING_TYPE,
                                timestampEpochMs = if (dateCol >= 0) cursor.getLong(dateCol) else 0L,
                                durationSeconds = if (durCol >= 0) cursor.getLong(durCol) else 0L,
                            ),
                        )
                    }
                }
            }
            list
        }

    fun resolveContactNameSync(context: Context, rawNumber: String): String? {
        val cleaned = rawNumber.trim()
        if (cleaned.isEmpty()) return null
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        val lookupUri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(cleaned),
        )
        return runCatching {
            context.contentResolver.query(
                lookupUri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0)?.takeIf { it.isNotBlank() } else null
            }
        }.getOrNull()
    }

    internal fun computeVoicemailDelaySeconds(
        config: VoicemailConfig,
        focusActive: Boolean,
        isKnownContact: Boolean,
        isVipCaller: Boolean,
    ): Int? {
        if (!config.enabled) return null
        val normalDelay = config.ringDelaySeconds.coerceIn(10, 60)
        val shouldScreenUnknown = !isVipCaller && !isKnownContact && when (config.unknownCallerScreening) {
            UnknownCallerScreeningMode.ALWAYS -> true
            UnknownCallerScreeningMode.DURING_FOCUS_ONLY -> focusActive
            UnknownCallerScreeningMode.OFF -> false
        }
        val isFocusAuto = !isVipCaller && focusActive && config.autoVoicemailInFocus
        return when {
            shouldScreenUnknown -> minOf(normalDelay, 8)
            isFocusAuto -> minOf(normalDelay, 12)
            else -> normalDelay
        }
    }

    internal fun canonicalPhoneKey(rawNumber: String): String {
        val digits = rawNumber.filter { it.isDigit() }
        if (digits.isEmpty()) return rawNumber.trim().lowercase()
        return if (digits.length >= 10) {
            digits.takeLast(10)
        } else {
            digits.trimStart('0').ifEmpty { digits }
        }
    }

    internal fun deduplicateContacts(raw: List<ContactEntry>): List<ContactEntry> {
        val byKey = LinkedHashMap<String, ContactEntry>(raw.size)
        for (entry in raw) {
            val key = canonicalPhoneKey(entry.number)
            val existing = byKey[key]
            if (existing == null) {
                byKey[key] = entry
            } else {
                val preferredName = if (entry.name.length > existing.name.length) entry.name else existing.name
                val preferredNumber = when {
                    entry.number.startsWith("+") && !existing.number.startsWith("+") -> entry.number
                    existing.number.startsWith("+") && !entry.number.startsWith("+") -> existing.number
                    entry.number.length > existing.number.length -> entry.number
                    else -> existing.number
                }
                byKey[key] = existing.copy(
                    name = preferredName,
                    number = preferredNumber,
                    starred = existing.starred || entry.starred,
                    t9Digits = t9DigitsForName(preferredName),
                )
            }
        }
        return byKey.values.sortedWith(
            compareByDescending<ContactEntry> { it.starred }
                .thenBy { it.name.lowercase() },
        )
    }

    internal fun normalizeNumber(number: String): String =
        number.filter { it.isDigit() || it == '+' }

    internal fun t9DigitsForName(name: String): String = buildString(name.length) {
        for (ch in name.lowercase()) {
            when (ch) {
                'a', 'b', 'c' -> append('2')
                'd', 'e', 'f' -> append('3')
                'g', 'h', 'i' -> append('4')
                'j', 'k', 'l' -> append('5')
                'm', 'n', 'o' -> append('6')
                'p', 'q', 'r', 's' -> append('7')
                't', 'u', 'v' -> append('8')
                'w', 'x', 'y', 'z' -> append('9')
                in '0'..'9' -> append(ch)
            }
        }
    }

    internal fun matchesSearchOrT9(contact: ContactEntry, query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        val digitsOnly = normalizeNumber(trimmed)
        if (contact.name.contains(trimmed, ignoreCase = true)) return true
        if (digitsOnly.isNotEmpty()) {
            if (normalizeNumber(contact.number).contains(digitsOnly)) return true
            if (contact.t9Digits.contains(digitsOnly)) return true
        }
        return false
    }

    internal fun encodeState(state: VoicemailPersistedState): String =
        FocusPersistedStateSerializer.json.encodeToString(VoicemailPersistedState.serializer(), state)

    internal fun decodeState(raw: String): VoicemailPersistedState {
        if (raw.isBlank()) return VoicemailPersistedState()
        return runCatching {
            FocusPersistedStateSerializer.json.decodeFromString(VoicemailPersistedState.serializer(), raw)
        }.getOrDefault(VoicemailPersistedState())
    }

    private fun getStateFile(appContext: Context): File =
        File(getVoicemailDirectory(appContext), STATE_FILE_NAME)

    private fun updateState(
        context: Context,
        transform: (VoicemailPersistedState) -> VoicemailPersistedState,
    ) {
        val appContext = context.applicationContext
        scope.launch {
            mutex.withLock {
                if (!isInitialized) {
                    val file = getStateFile(appContext)
                    if (file.exists()) {
                        _state.value = decodeState(runCatching { file.readText() }.getOrDefault(""))
                    }
                    isInitialized = true
                }
                val updated = transform(_state.value)
                _state.value = updated
                runCatching {
                    getStateFile(appContext).writeText(encodeState(updated))
                }
            }
        }
    }
}
