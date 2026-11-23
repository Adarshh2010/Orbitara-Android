package com.orbitara.astrology.data

import java.time.LocalDate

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

    @Test
    fun `personal day follows the civil day across month and year boundaries`() {
        assertEquals(6, NumerologyEngine.personalDay(18, 7, LocalDate.of(2026, 12, 31)))
        assertEquals(2, NumerologyEngine.personalDay(18, 7, LocalDate.of(2027, 1, 1)))
        assertEquals(3, NumerologyEngine.personalDay(18, 7, LocalDate.of(2027, 1, 2)))
    }

    @Test
    fun `personal day keeps leap birthdays and omits invalid ones`() {
        assertNotNull(NumerologyEngine.personalDay(29, 2, LocalDate.of(2026, 11, 21)))
        assertNull(NumerologyEngine.personalDay(30, 2, LocalDate.of(2026, 11, 21)))
        (1..9).forEach { number ->
            assertTrue(NumerologyEngine.personalDayMeaning(number).orEmpty().isNotBlank())
        }
    }
}
