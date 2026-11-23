package com.orbitara.astrology.ui.journal

import java.text.Normalizer
import java.util.Locale

private val journalSpace = Regex("[\\s\\p{Z}]+")

internal enum class JournalEntryKind(val label: String) {
    ALL("All"),
    WRITTEN("Written entries"),
    READINGS("Saved readings"),
}

internal data class JournalPageFilter(
    val query: String = "",
    val kind: JournalEntryKind = JournalEntryKind.ALL,
) {
    fun entriesIn(entries: List<JournalEntry>): List<JournalEntry> {
        val terms = normalized(query).splitToSequence(journalSpace).filter { it.isNotEmpty() }.toList()
        return entries.filter { entry ->
            if (kind != JournalEntryKind.ALL && (kind == JournalEntryKind.READINGS) != entry.isSavedReading) {
                return@filter false
            }
            if (terms.isEmpty()) return@filter true
            val content = normalized(entry.content)
            val context = normalized(entry.astrologicalContext)
            terms.all { it in content || it in context }
        }
    }

    private fun normalized(text: String) = Normalizer.normalize(text, Normalizer.Form.NFC).lowercase(Locale.ROOT)
}

/** Retain the open page across sync, or move to its closest surviving position. */
internal fun journalPageSelection(id: String?, before: List<String>, after: List<String>): String? {
    if (after.isEmpty()) return null
    if (id != null && id in after) return id
    val position = id?.let(before::indexOf)?.coerceAtLeast(0) ?: 0
    return after[position.coerceAtMost(after.lastIndex)]
}
