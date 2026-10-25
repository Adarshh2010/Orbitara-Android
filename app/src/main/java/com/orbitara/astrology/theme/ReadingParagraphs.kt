package com.orbitara.astrology.theme

import java.text.BreakIterator
import java.util.Locale

/** Adds breathing room to long editorial prose without dropping or rewriting a sentence. */
internal fun readingParagraphs(text: String): List<String> =
    text.trim().split(Regex("\\n\\s*\\n")).filter(String::isNotBlank).flatMap { original ->
        val paragraph = original.trim()
        if (paragraph.length <= 360) return@flatMap listOf(paragraph)
        val breaks = BreakIterator.getSentenceInstance(Locale.ROOT).apply { setText(paragraph) }
        buildList {
            var start = breaks.first()
            var end = breaks.next()
            val group = StringBuilder()
            while (end != BreakIterator.DONE) {
                val sentence = paragraph.substring(start, end)
                if (group.isNotEmpty() && group.length + sentence.length > 360) {
                    add(group.toString().trim())
                    group.clear()
                }
                group.append(sentence)
                start = end
                end = breaks.next()
            }
            if (group.isNotBlank()) add(group.toString().trim())
        }
    }
