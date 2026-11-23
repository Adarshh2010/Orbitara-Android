package com.orbitara.astrology.ui.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalPagePolicyTest {
    private val page = JournalEntry(
        id = "page",
        content = "Read at the cafe\u0301",
        mood = CosmicMood.CALM,
        astrologicalContext = "A quiet morning",
    )
    private val reading = JournalEntry(
        id = "ask:reading",
        content = "A quiet reply",
        mood = CosmicMood.REFLECTIVE,
        astrologicalContext = "Evening question",
    )
    private val journal = listOf(reading, page)

    @Test
    fun `search combines normalized terms across words and prompts`() {
        assertEquals(listOf(page), JournalPageFilter("CAFÉ\u00a0morning").entriesIn(journal))
        assertTrue(JournalPageFilter("quiet missing").entriesIn(journal).isEmpty())
        assertEquals(journal, JournalPageFilter("  ").entriesIn(journal))
    }

    @Test
    fun `filters keep original order and distinguish saved readings`() {
        assertEquals(listOf(reading), JournalPageFilter("quiet", JournalEntryKind.READINGS).entriesIn(journal))
        assertEquals(listOf(page), JournalPageFilter(kind = JournalEntryKind.WRITTEN).entriesIn(journal))
        assertEquals(journal, JournalPageFilter("quiet").entriesIn(journal))
    }
    @Test
    fun `reader selection survives insertions and chooses a neighbor after removal`() {
        val before = listOf("a", "b", "c")
        assertEquals("b", journalPageSelection("b", before, listOf("new", "a", "b", "c")))
        assertEquals("c", journalPageSelection("b", before, listOf("a", "c")))
        assertEquals("b", journalPageSelection("c", before, listOf("a", "b")))
        assertEquals(null, journalPageSelection("a", before, emptyList()))
    }

}
