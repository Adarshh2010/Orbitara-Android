package com.orbitara.astrology.data

import com.orbitara.astrology.widget.widgetQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class PersonalDayTest {
    @Test fun `personal day follows year then month then day`() {
        // Personal year 3 + 3 + (2+0+2+6=1) = 7, month 7 + 10 = 8, day 8 + 12 = 20 -> 2.
        assertEquals(2, NumerologyEngine.personalDay(12, 3, LocalDate.of(2026, 10, 12)))
    }

    @Test fun `an impossible birthday has no number`() {
        assertNull(NumerologyEngine.personalDay(31, 2, LocalDate.of(2026, 10, 12)))
    }

    @Test fun `the widget question is stable for a day and changes with Another`() {
        val day = LocalDate.of(2026, 10, 12)
        assertEquals(widgetQuestion(day, 0), widgetQuestion(day, 0))
        assertNotEquals(widgetQuestion(day, 0).second, widgetQuestion(day, 1).second)
    }
}
