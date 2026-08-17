package com.orbitara.astrology.ui.onboarding

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BirthDateValidationTest {

    @Test
    fun rejectsDatesThatDoNotExist() {
        assertFalse(isValidCalendarDate(day = 31, month = 4, year = 1990))
        assertFalse(isValidCalendarDate(day = 30, month = 2, year = 2000))
        assertFalse(isValidCalendarDate(day = 29, month = 2, year = 2001))
        assertFalse(isValidCalendarDate(day = 0, month = 1, year = 1990))
        assertFalse(isValidCalendarDate(day = 1, month = 13, year = 1990))
    }

    @Test
    fun acceptsLeapDayOnlyInLeapYears() {
        assertTrue(isValidCalendarDate(day = 29, month = 2, year = 2000))
        assertTrue(isValidCalendarDate(day = 29, month = 2, year = 2024))
        assertFalse(isValidCalendarDate(day = 29, month = 2, year = 1900))
    }

    @Test
    fun allowsLeapDayWhileYearIsNotYetSelected() {
        assertTrue(isValidCalendarDate(day = 29, month = 2, year = null))
    }
}
