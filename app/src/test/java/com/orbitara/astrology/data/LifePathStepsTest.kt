package com.orbitara.astrology.data

import com.orbitara.astrology.data.readings.NumberStories
import com.orbitara.astrology.data.readings.SoulNumbers
import org.junit.Assert.assertEquals
import org.junit.Test

class LifePathStepsTest {
    @Test fun theShownWorkingAlwaysEndsOnTheSameNumberAsTheReading() {
        var d = java.time.LocalDate.of(1950, 1, 1)
        while (d.year < 2012) {
            val shown = LifePathSteps.of(d.dayOfMonth, d.monthValue, d.year).final
            val read = SoulNumbers.read("", d.dayOfMonth, d.monthValue, d.year.toString(), 2026)
                .results.first { it.kind == NumberStories.Kind.LIFE_PATH }.number
            assertEquals(d.toString(), read, shown)
            d = d.plusDays(1)
        }
        assertEquals("8 + 3 + 7 = 18,  1 + 8 = 9", LifePathSteps.of(8, 3, 1996).line)
    }
}
