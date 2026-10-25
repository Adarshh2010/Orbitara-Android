package com.orbitara.astrology.ui.journal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class JournalPromptsTest {
    private val day = LocalDate.of(2026, 10, 12)

    @Test fun theSameDayAlwaysAsksTheSameQuestion() {
        assertEquals(JournalPrompts.forDate(day), JournalPrompts.forDate(day))
    }

    @Test fun consecutiveDaysAskDifferentQuestions() {
        assertNotEquals(JournalPrompts.forDate(day), JournalPrompts.forDate(day.plusDays(1)))
    }

    @Test fun anotherPromptCyclesThroughEveryQuestion() {
        val seen = JournalPrompts.all.indices.map { JournalPrompts.forDate(day, it) }.toSet()
        assertEquals(JournalPrompts.all.toSet(), seen)
    }

    @Test fun weekCountIgnoresDuplicatesAndOlderDays() {
        val dates = listOf(day, day, day.minusDays(2), day.minusDays(6), day.minusDays(7), day.plusDays(1))
        assertEquals(3, JournalPrompts.daysWrittenThisWeek(dates, day))
    }

    @Test fun everyThemeHasTwelveDistinctQuestionsAndCyclesWithoutRepeating() {
        assertEquals(96, JournalPrompts.all.size)
        for (theme in JournalTheme.entries) {
            assertEquals(12, theme.starters.distinct().size)
            assertEquals(theme.starters.toSet(), (0 until 12).map { JournalPrompts.forTheme(theme, day, it) }.toSet())
            assertTrue(theme.starters.none { it.contains('…') || it.contains('·') || it.contains('•') })
        }
    }
}
