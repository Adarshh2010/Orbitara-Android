package com.orbitara.astrology.data

import com.orbitara.astrology.data.readings.NumberStories
import com.orbitara.astrology.data.readings.SoulNumbers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NumberStepsTest {
    private fun read(name: String, d: java.time.LocalDate, kind: NumberStories.Kind) = SoulNumbers.read(
        java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFD), d.dayOfMonth, d.monthValue, d.year.toString(), 2026,
    ).results.firstOrNull { it.kind == kind }?.number

    @Test fun theLifePathShownIsTheLifePathRead() {
        var d = java.time.LocalDate.of(1950, 1, 1)
        while (d.year < 2012) {
            assertEquals(d.toString(), read("", d, NumberStories.Kind.LIFE_PATH), NumberSteps.lifePath(d.dayOfMonth, d.monthValue, d.year).final)
            d = d.plusDays(1)
        }
        assertEquals("8 + 3 + 7 = 18, 1 + 8 = 9", NumberSteps.lifePath(8, 3, 1996).lines.last().replace('\u00A0', ' '))
    }

    @Test fun theNameNumbersShownAreTheNameNumbersRead() {
        val d = java.time.LocalDate.of(1996, 3, 8)
        listOf("Marsh Rivera", "José Núñez", "Adarsh Upadhyay", "Zoë", "Li", "Anne-Marie O'Neill", "Sky", "Björk Guðmundsdóttir").forEach { name ->
            assertEquals(name, read(name, d, NumberStories.Kind.SOUL_URGE), NumberSteps.soulUrge(name)?.final)
            assertEquals(name, read(name, d, NumberStories.Kind.DESTINY), NumberSteps.destiny(name)?.final)
        }
        assertNull(NumberSteps.destiny("अदर्श"))
    }
}
