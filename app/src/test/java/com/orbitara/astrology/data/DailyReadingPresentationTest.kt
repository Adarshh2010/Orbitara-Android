package com.orbitara.astrology.data

import org.junit.Assert.*
import org.junit.Test

class DailyReadingPresentationTest {
    @Test fun `missing picks stay absent and blank items are skipped`() {
        assertTrue(DailyReadingPresentation.picks("", emptyList(), listOf(" ")).isEmpty())
        val picks = DailyReadingPresentation.picks(" Blue ", listOf("", "Ask one question"), listOf("Late scrolling"))
        assertEquals(listOf("Wear", "Try", "Not today"), picks.map { it.label })
        assertEquals(listOf("Blue", "Ask one question", "Late scrolling"), picks.map { it.value })
    }

    @Test fun `carry comes from the day ruler and changes week to week`() {
        val tuesday = java.time.LocalDate.of(2026, 10, 27)
        val picks = DailyReadingPresentation.picks("Red", emptyList(), emptyList(), tuesday)
        assertEquals(listOf("Wear", "Carry"), picks.map { it.label })
        assertTrue(picks[1].value in listOf("Something iron", "A red pen"))
        assertNotEquals(LuckyWhy.carryFor(tuesday), LuckyWhy.carryFor(tuesday.plusWeeks(1)))
    }

    @Test fun `short readings remain complete across paragraph breaks`() {
        assertTrue(DailyReadingPresentation.isShort("word ".repeat(37) + "\n\n" + "word\t".repeat(38)))
        assertFalse(DailyReadingPresentation.isShort("word ".repeat(76)))
    }

    @Test fun `fallback headlines do not invent deadlines`() {
        val headline = HeadlineGuard.concreteFallback("Pisces", java.time.LocalDate.of(2026, 10, 30))
        assertFalse(headline.contains("before"))
        assertFalse(headline.contains("after"))
        assertFalse(HeadlineGuard.isVague(headline))
    }
}
