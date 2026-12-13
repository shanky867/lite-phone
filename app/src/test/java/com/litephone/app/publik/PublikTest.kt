package com.litephone.app.publik

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PublikTest {

    @Test
    fun `constants match listing slug and non-ai configuration`() {
        assertEquals("lite-phone", APP_SLUG)
        assertFalse(USES_AI)
    }

    @Test
    fun `isSafePublikLink allows only publik origin URLs`() {
        assertTrue(isSafePublikLink("https://publikhq.com/claim/abc"))
        assertTrue(isSafePublikLink("https://publikhq.com/embed/claim/abc?x=1"))
        assertFalse(isSafePublikLink(null))
        assertFalse(isSafePublikLink(""))
        assertFalse(isSafePublikLink("http://publikhq.com/claim/abc"))
        assertFalse(isSafePublikLink("https://evil.example/claim/abc"))
        assertFalse(isSafePublikLink("https://publikhq.com.evil.com/claim/abc"))
    }

    @Test
    fun `isEmbedClaimUrl and isEmbedDoneUrl enforce expected embed paths`() {
        assertTrue(isEmbedClaimUrl("https://publikhq.com/embed/claim/code123"))
        assertFalse(isEmbedClaimUrl("https://publikhq.com/claim/code123"))
        assertFalse(isEmbedClaimUrl("https://publikhq.com/embed/claim/code 123"))
        assertFalse(isEmbedClaimUrl("https://publikhq.com/embed/claim/code\\123"))
        assertFalse(isEmbedClaimUrl("https://evil.example/embed/claim/code123"))

        assertTrue(isEmbedDoneUrl("https://publikhq.com/embed/done"))
        assertTrue(isEmbedDoneUrl("https://publikhq.com/embed/done?status=ok"))
        assertFalse(isEmbedDoneUrl("https://publikhq.com/embed/claim/code123"))
        assertFalse(isEmbedDoneUrl("https://evil.example/embed/done"))
    }

    @Test
    fun `embedUrlFor prefers embed url and falls back to rewritten claim url`() {
        assertEquals(
            "https://publikhq.com/embed/claim/fromEmbed",
            embedUrlFor(
                embed = "https://publikhq.com/embed/claim/fromEmbed",
                claim = "https://publikhq.com/claim/fromClaim",
            ),
        )
        assertEquals(
            "https://publikhq.com/embed/claim/fromClaim",
            embedUrlFor(
                embed = null,
                claim = "https://publikhq.com/claim/fromClaim",
            ),
        )
        assertNull(
            embedUrlFor(
                embed = "https://evil.example/embed/claim/bad",
                claim = "https://publikhq.com/claim/fromClaim",
            ),
        )
        assertNull(
            embedUrlFor(
                embed = null,
                claim = "https://evil.example/claim/bad",
            ),
        )
    }
}
