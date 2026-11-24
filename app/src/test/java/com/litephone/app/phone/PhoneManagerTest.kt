package com.litephone.app.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneManagerTest {

    @Test
    fun `t9DigitsForName maps letters and digits accurately`() {
        assertEquals("25423", PhoneManager.t9DigitsForName("Alice"))
        assertEquals("76426", PhoneManager.t9DigitsForName("Soham"))
        assertEquals("911", PhoneManager.t9DigitsForName("911"))
    }

    @Test
    fun `matchesSearchOrT9 matches name, phone number, and T9 digits`() {
        val contact = ContactEntry(
            id = 1L,
            name = "Soham Roy",
            number = "+1 (555) 234-5678",
            starred = true,
            t9Digits = PhoneManager.t9DigitsForName("Soham Roy"),
        )
        assertTrue(PhoneManager.matchesSearchOrT9(contact, "76426"))
        assertTrue(PhoneManager.matchesSearchOrT9(contact, "2345"))
        assertTrue(PhoneManager.matchesSearchOrT9(contact, "soham"))
        assertFalse(PhoneManager.matchesSearchOrT9(contact, "9999"))
    }

    @Test
    fun `encodeState and decodeState round-trip VoicemailPersistedState`() {
        val original = VoicemailPersistedState(
            config = VoicemailConfig(
                enabled = true,
                ringDelaySeconds = 20,
                autoVoicemailInFocus = false,
                useCustomAudioGreeting = true,
                greetingText = "Custom greeting text",
                maxRecordingSeconds = 90,
                autoSmsEnabled = true,
                autoSmsText = "Auto SMS reply",
                unknownCallerScreening = UnknownCallerScreeningMode.ALWAYS,
                quickRejectTemplates = listOf("Text me instead", "In a meeting"),
            ),
            items = listOf(
                VoicemailItem(
                    id = "vm-1",
                    number = "+15550001111",
                    contactName = "Mom",
                    timestampEpochMs = 1700000000000L,
                    durationSeconds = 24,
                    filePath = "/data/user/0/com.litephone.app/files/voicemails/vm_1.m4a",
                    isRead = false,
                ),
            ),
        )

        val json = PhoneManager.encodeState(original)
        val restored = PhoneManager.decodeState(json)
        assertEquals(original, restored)
    }

    @Test
    fun `canonicalPhoneKey and deduplicateContacts collapse formatted and international duplicates`() {
        assertEquals("9876543210", PhoneManager.canonicalPhoneKey("+91 98765 43210"))
        assertEquals("9876543210", PhoneManager.canonicalPhoneKey("098765-43210"))
        assertEquals("911", PhoneManager.canonicalPhoneKey("911"))

        val raw = listOf(
            ContactEntry(1L, "Alex", "9876543210", starred = false, t9Digits = "2539"),
            ContactEntry(2L, "Alex Work", "+91 98765 43210", starred = true, t9Digits = "25399675"),
            ContactEntry(3L, "Alex", "09876543210", starred = false, t9Digits = "2539"),
            ContactEntry(4L, "Alex", "5551234567", starred = false, t9Digits = "2539"),
        )
        val deduped = PhoneManager.deduplicateContacts(raw)
        assertEquals(2, deduped.size)
        assertEquals("Alex Work", deduped[0].name)
        assertEquals("+91 98765 43210", deduped[0].number)
        assertTrue(deduped[0].starred)
        assertEquals("5551234567", deduped[1].number)
    }

    @Test
    fun `computeVoicemailDelaySeconds enforces safe ring windows and VIP bypass`() {
        val base = VoicemailConfig(
            enabled = true,
            ringDelaySeconds = 20,
            autoVoicemailInFocus = true,
            unknownCallerScreening = UnknownCallerScreeningMode.DURING_FOCUS_ONLY,
        )
        assertNull(
            PhoneManager.computeVoicemailDelaySeconds(
                config = base.copy(enabled = false),
                focusActive = true,
                isKnownContact = false,
                isVipCaller = false,
            ),
        )
        assertEquals(
            20,
            PhoneManager.computeVoicemailDelaySeconds(base, focusActive = false, isKnownContact = true, isVipCaller = false),
        )
        assertEquals(
            10,
            PhoneManager.computeVoicemailDelaySeconds(
                base.copy(ringDelaySeconds = 5),
                focusActive = false,
                isKnownContact = true,
                isVipCaller = false,
            ),
        )
        assertEquals(
            12,
            PhoneManager.computeVoicemailDelaySeconds(base, focusActive = true, isKnownContact = true, isVipCaller = false),
        )
        assertEquals(
            8,
            PhoneManager.computeVoicemailDelaySeconds(base, focusActive = true, isKnownContact = false, isVipCaller = false),
        )
        assertEquals(
            20,
            PhoneManager.computeVoicemailDelaySeconds(base, focusActive = true, isKnownContact = false, isVipCaller = true),
        )
    }
}
