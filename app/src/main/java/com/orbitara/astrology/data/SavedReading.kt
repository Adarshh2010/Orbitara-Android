package com.orbitara.astrology.data

import com.orbitara.astrology.ui.journal.CosmicMood
import com.orbitara.astrology.ui.journal.JournalEntry

/** Explicitly saved readings survive a chat reset; ordinary chat messages do not. */
object SavedReading {
    fun id(messageId: String): String = "ask:$messageId"

    fun entry(messageId: String, question: String, answer: String): JournalEntry {
        require(messageId.isNotBlank() && answer.isNotBlank())
        return JournalEntry(
            id = id(messageId),
            content = answer.trim(),
            mood = CosmicMood.REFLECTIVE,
            astrologicalContext = "Saved from Ask" + question.trim().takeIf { it.isNotEmpty() }?.let { " · $it" }.orEmpty(),
        )
    }
}

/** Re-saving/editing an entry is atomic and cannot duplicate its ID. */
internal fun upsertJournalEntry(entries: List<JournalEntry>, entry: JournalEntry): List<JournalEntry> =
    listOf(entry) + entries.filterNot { it.id == entry.id }
