package com.orbitara.astrology.ui.journal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class JournalSharingTest {
    @Test fun shareExcerptPreservesTheWritersPunctuation() {
        assertEquals("I *really* needed this. It's mine.", journalShareExcerpt("  I *really* needed this.\nIt's mine.  "))
    }

    @Test fun excerptStopsAtAWordWithoutAddingOtherEntryText() {
        val content = "These are my chosen words. " + "Private remaining text. ".repeat(30)
        val excerpt = journalShareExcerpt(content)
        assertTrue(excerpt.codePointCount(0, excerpt.length) <= JOURNAL_SHARE_LIMIT)
        assertTrue(content.startsWith(excerpt))
        assertFalse(excerpt.endsWith(" "))
    }

    @Test fun longEmojiTextDoesNotLeaveAHalfSurrogateAtTheEnd() {
        val excerpt = journalShareExcerpt("🌙".repeat(300))
        assertEquals(JOURNAL_SHARE_LIMIT, excerpt.codePointCount(0, excerpt.length))
        assertTrue(Character.isLowSurrogate(excerpt.last()))
        assertTrue(Character.isHighSurrogate(excerpt[excerpt.lastIndex - 1]))
    }

    @Test fun everyThemeCyclesAndHandlesDatesBeforeTheReferenceDate() {
        val date = LocalDate.of(1900, 1, 1)
        JournalTheme.entries.forEach { theme ->
            val choices = theme.starters
            assertEquals(choices.toSet(), choices.indices.map { JournalPrompts.forTheme(theme, date, it) }.toSet())
            assertEquals(JournalPrompts.forTheme(theme, date), JournalPrompts.forTheme(theme, date, choices.size))
        }
    }
}
