package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NumerologyEngineTest {

    @Test
    fun `personal year uses birthday and target calendar year`() {
        // 18 -> 9, July -> 7, 2026 -> 1; 9 + 7 + 1 = 17 -> 8.
        assertEquals(8, NumerologyEngine.personalYear(18, 7, 2026))
    }

    @Test
    fun `leap day is accepted without inventing a birth year`() {
        assertNotNull(NumerologyEngine.personalYear(29, 2, 2026))
    }

    @Test
    fun `impossible birthdays are rejected`() {
        assertNull(NumerologyEngine.personalYear(31, 2, 2026))
        assertNull(NumerologyEngine.personalYear(0, 7, 2026))
    }

    @Test
    fun `every personal year has an interpretation`() {
        (1..9).forEach { number ->
            assertTrue(NumerologyEngine.personalYearMeaning(number).orEmpty().isNotBlank())
        }
    }
}
