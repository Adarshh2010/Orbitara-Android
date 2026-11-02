package com.orbitara.astrology.data

import com.orbitara.astrology.data.moments.MomentEngine
import com.orbitara.astrology.data.moments.MomentLines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MomentLinesTest {
    private val banned = Regex("""\b(cosmic|celestial|universe|journeys?|energy|energies|sacred|auras?|AI)\b""", RegexOption.IGNORE_CASE)

    @Test fun everyPartHasTheRecycleLineAndShortLines() {
        for (part in MomentEngine.Part.entries) {
            val lines = MomentLines.forPart(part)
            assertTrue(part.name, "Recycle the waste, not your same stories." in lines)
            assertTrue(part.name, lines.size >= 10)
            lines.forEach { assertTrue(it, it.length <= 64 && !banned.containsMatchIn(it) && it.endsWith(".")) }
        }
    }

    @Test fun thePickHoldsForThePartOfTheDay() {
        val a = MomentLines.pick("reader", 20758, MomentEngine.Part.EVENING)
        assertEquals(a, MomentLines.pick("reader", 20758, MomentEngine.Part.EVENING))
        assertTrue(a in MomentLines.forPart(MomentEngine.Part.EVENING))
    }

    @Test fun theSkyReadsInPlainWords() {
        assertEquals("Saturn is pressing on your Sun today", MomentLines.sky(MomentEngine.Contact("Saturn", "Sun", "square")))
        assertEquals("Venus is easing your Moon today", MomentLines.sky(MomentEngine.Contact("Venus", "Moon", "trine")))
    }
}
