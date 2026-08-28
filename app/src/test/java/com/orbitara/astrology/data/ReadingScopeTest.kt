package com.orbitara.astrology.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingScopeTest {
    @Test
    fun `preset horoscope declares general guidance`() {
        val result = PreGeneratedContent.dailyHoroscope(
            UserProfile(birthDay = 8, zodiacSign = zodiacSigns.first { it.name == "Aries" }),
        )

        assertTrue(result.isGeneralGuidance)
        assertFalse(result.text.contains("today's transit", ignoreCase = true))
    }
}
