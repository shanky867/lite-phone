package com.litephone.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmsOtpRepositoryTest {

    @Test
    fun `extractOtpCode finds verification codes and ignores non-OTP numbers`() {
        assertEquals(
            "482910",
            SmsOtpRepository.extractOtpCode("Your login verification code is 482910. Valid for 5 mins."),
        )
        assertEquals(
            "9182",
            SmsOtpRepository.extractOtpCode("OTP: 9182 to confirm sign in"),
        )
        assertNull(
            SmsOtpRepository.extractOtpCode("Hey, let us meet at 4500 Market Street around 1830."),
        )
        assertNull(
            SmsOtpRepository.extractOtpCode("Your verification PIN expires on 2026."),
        )
    }
}
