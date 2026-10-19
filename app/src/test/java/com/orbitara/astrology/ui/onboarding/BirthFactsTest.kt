package com.orbitara.astrology.ui.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class BirthFactsTest {

    @Test fun `the confirm card reads the birthday back as a person`() {
        val birth = LocalDate.of(1999, 1, 14)
        assertEquals(27, BirthFacts.age(birth, LocalDate.of(2026, 10, 20)))
        assertEquals(26, BirthFacts.age(LocalDate.of(1999, 12, 1), LocalDate.of(2026, 10, 20)))
        // 14 Jan 1999 was a Thursday; the new Moon was on the 17th.
        assertEquals("Born on a Thursday, with the Sun in Capricorn under a waning crescent Moon.", BirthFacts.line(birth))
        // Full Moon of 31 Jan 1999, new Moon of 17 Jan 1999.
        assertEquals("a full Moon", BirthFacts.moonPhase(LocalDate.of(1999, 1, 31)))
        assertEquals("a new Moon", BirthFacts.moonPhase(LocalDate.of(1999, 1, 17)))
    }

    @Test fun `dates are typed in the reader's own order`() {
        assertTrue(monthFirst(Locale.US))
        assertTrue(!monthFirst(Locale("en", "IN")))
        assertTrue(!monthFirst(Locale.UK))
    }
}
