package com.orbitara.astrology.data

import org.junit.Assert.*
import org.junit.Test

class SavedReadingTest {
    @Test fun savingTheSameAnswerCannotDuplicateTheJournalEntry() {
        val first = SavedReading.entry("answer-1", "How can I handle change?", "Leave room for a different routine.")
        val other = SavedReading.entry("answer-2", "What about work?", "Start with the task you can finish.")
        val updated = first.copy(content = "My edited reflection")
        val result = upsertJournalEntry(listOf(first, other), updated)
        assertEquals(listOf(updated, other), result)
        assertEquals(2, result.map { it.id }.distinct().size)
        assertEquals(first.date, result.first().date)
    }

    @Test fun savedAnswerRetainsItsQuestionAndExactWordsWithoutSavingTheWholeChat() {
        val entry = SavedReading.entry("abc", "  Why do I avoid routine?  ", "  Try a little variety.  ")
        assertEquals("ask:abc", entry.id)
        assertEquals("Try a little variety.", entry.content)
        assertEquals("Saved from Ask · Why do I avoid routine?", entry.astrologicalContext)
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptyAnswersCannotBecomeSavedReadings() {
        SavedReading.entry("abc", "Hello", " ")
    }
}
