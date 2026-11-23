package com.orbitara.astrology.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.BreakIterator
import java.util.Locale

/** An editable, process-only question supplied by another screen. */
internal object AskDraftHandoff {
    class Draft(val owner: String, val text: String, val topic: String)

    private val current = MutableStateFlow<Draft?>(null)
    val pending = current.asStateFlow()

    fun offer(owner: String, text: String, topic: String = "Growth") {
        current.value = Draft(owner, text, topic)
    }

    fun take(draft: Draft, currentOwner: String?): String? {
        if (!current.compareAndSet(draft, null)) return null
        return draft.text.takeIf { draft.owner == currentOwner }
    }

    fun clear() {
        current.value = null
    }
}

internal fun journalReflectionDraft(content: String, savedReading: Boolean): String {
    val text = content.trim()
    // The request limit is measured in UTF-16. Keep a complete character at the cutoff.
    val maxUnits = 5_200
    val sample = if (text.length <= maxUnits) text else {
        val characters = BreakIterator.getCharacterInstance(Locale.ROOT).apply { setText(text) }
        text.substring(0, characters.preceding(maxUnits + 1))
    }
    var words = 0
    val excludedWord = sample.indices.firstOrNull { index ->
        !sample[index].isWhitespace() && (index == 0 || sample[index - 1].isWhitespace()) && ++words == 241
    }
    val excerpt = sample.substring(0, excludedWord ?: sample.length).trimEnd()
    val quote = if (excerpt == text) excerpt else "$excerpt…"
    return if (savedReading) {
        "I saved this reading:\n\n“$quote”\n\nHelp me reflect on it without treating it as verified facts."
    } else {
        "Here is something I wrote in my journal:\n\n“$quote”\n\nHelp me reflect on it."
    }
}
