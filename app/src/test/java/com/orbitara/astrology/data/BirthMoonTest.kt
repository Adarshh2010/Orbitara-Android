package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class BirthMoonTest {
    private fun born(d: LocalDate, time: String) =
        BirthMoon.of(LocalNatalChart.cast(d, time, ZoneOffset.UTC, 51.5, -0.12))!!

    @Test fun knownMoonsComeOutRight() {
        // Full Moon: 5 March 1996, 09:23 UT. New Moon: 19 March 1996, 10:45 UT.
        assertTrue(born(LocalDate.of(1996, 3, 5), "09:23").percent >= 99)
        assertEquals("Full moon", born(LocalDate.of(1996, 3, 5), "09:23").phase)
        assertTrue(born(LocalDate.of(1996, 3, 19), "10:45").percent <= 1)
        assertNull(BirthMoon.of(null))
    }
}
