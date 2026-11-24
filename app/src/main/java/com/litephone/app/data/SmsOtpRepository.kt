package com.litephone.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.litephone.app.domain.model.OtpEntry
import com.litephone.app.domain.model.SmsMessageItem
import com.litephone.app.phone.PhoneManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Read-only local helper over [Telephony.Sms] powering Lite Phone's companion minimal SMS inbox
 * and the built-in recent OTP extractor without replacing the user's RCS messaging app.
 */
class SmsOtpRepository(context: Context) {

    private val appContext: Context = context.applicationContext

    suspend fun loadRecentMessages(limit: Int = 120): List<SmsMessageItem> =
        withContext(Dispatchers.IO) {
            if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_SMS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return@withContext emptyList()
            }
            val list = ArrayList<SmsMessageItem>(limit)
            val projection = arrayOf(
                Telephony.Sms._ID,
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE,
            )
            runCatching {
                appContext.contentResolver.query(
                    Telephony.Sms.CONTENT_URI,
                    projection,
                    null,
                    null,
                    "${Telephony.Sms.DATE} DESC",
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndex(Telephony.Sms._ID)
                    val addrCol = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                    val bodyCol = cursor.getColumnIndex(Telephony.Sms.BODY)
                    val dateCol = cursor.getColumnIndex(Telephony.Sms.DATE)
                    val typeCol = cursor.getColumnIndex(Telephony.Sms.TYPE)

                    while (cursor.moveToNext() && list.size < limit) {
                        val address = (if (addrCol >= 0) cursor.getString(addrCol) else null)?.trim().orEmpty()
                        val body = (if (bodyCol >= 0) cursor.getString(bodyCol) else null)?.trim().orEmpty()
                        if (address.isEmpty() || body.isEmpty()) continue
                        val timestamp = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                        val type = if (typeCol >= 0) cursor.getInt(typeCol) else Telephony.Sms.MESSAGE_TYPE_INBOX
                        val id = if (idCol >= 0) cursor.getLong(idCol) else list.size.toLong()
                        val contactName = PhoneManager.resolveContactNameSync(appContext, address)
                        list.add(
                            SmsMessageItem(
                                id = id,
                                address = address,
                                contactName = contactName,
                                body = body,
                                timestampEpochMs = timestamp,
                                isIncoming = type == Telephony.Sms.MESSAGE_TYPE_INBOX,
                            ),
                        )
                    }
                }
            }
            list
        }

    suspend fun loadRecentOtps(limit: Int = 15): List<OtpEntry> = withContext(Dispatchers.IO) {
        val recent = loadRecentMessages(limit = 80)
        recent.mapNotNull { sms ->
            if (!sms.isIncoming) return@mapNotNull null
            val code = extractOtpCode(sms.body) ?: return@mapNotNull null
            OtpEntry(
                code = code,
                sender = sms.contactName ?: sms.address,
                body = sms.body,
                timestampEpochMs = sms.timestampEpochMs,
            )
        }.take(limit)
    }

    companion object {
        private val OTP_KEYWORD_REGEX = Regex(
            pattern = "\\b(otp|code|verify|verification|passcode|pin|login|auth|security)\\b",
            option = RegexOption.IGNORE_CASE,
        )
        private val CODE_DIGIT_REGEX = Regex("(?<!\\d)\\d{4,8}(?!\\d)")

        /** Extracts a 4-to-8 digit OTP verification code when verification keywords appear in [body]. */
        internal fun extractOtpCode(body: String): String? {
            if (body.isBlank() || !OTP_KEYWORD_REGEX.containsMatchIn(body)) return null
            val allMatches = CODE_DIGIT_REGEX.findAll(body).map { it.value }.toList()
            if (allMatches.isEmpty()) return null
            // Reject likely calendar years (e.g. 2025, 2026) when choosing an OTP candidate.
            return allMatches.firstOrNull { !(it.length == 4 && it.startsWith("20")) }
        }
    }
}
