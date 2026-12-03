package com.orbitara.astrology.data

/**
 * Every question this reader has asked, so none is put in front of them again: not on Home, Ask's
 * opening page, the quick popup or a notification. The library keeps every question. Fingerprints
 * only, never the words; the app stores them and hands them back here on launch.
 */
object AskedQuestions {
    const val MAX = 3000

    var keys: Set<String> = emptySet()
        private set

    fun load(saved: List<String>) { keys = saved.filterTo(LinkedHashSet()) { it.isNotBlank() } }

    /** The keys to save once [question] has been asked. */
    fun record(question: String): List<String> {
        if (question.isNotBlank()) keys = (keys + keyOf(question)).toList().takeLast(MAX).toSet()
        return keys.toList()
    }

    /** A fingerprint of the question, the same however it is spaced, cased or punctuated. */
    fun keyOf(question: String): String {
        var hash = -0x340d631b7bdddcdbL
        for (ch in question) {
            if (!ch.isLetterOrDigit()) continue
            hash = (hash xor ch.lowercaseChar().code.toLong()) * 0x100000001b3L
        }
        return hash.toULong().toString(16)
    }

    fun clear() { keys = emptySet() }

    fun unasked(questions: List<String>): List<String> = questions.notYetAsked()
}

/** The questions not asked yet. Someone who has asked every one of them sees the list again. */
fun List<String>.notYetAsked(asked: Set<String> = AskedQuestions.keys): List<String> =
    if (asked.isEmpty()) this
    else filter { AskedQuestions.keyOf(it) !in asked }.ifEmpty { this }
