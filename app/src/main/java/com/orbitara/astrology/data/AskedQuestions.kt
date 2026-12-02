package com.orbitara.astrology.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Every question this reader has asked, so none is put in front of them again: not on Home,
 * Ask's opening page, the quick popup, the widget or a notification. The full library and its
 * search keep every question, so one can always be asked again on purpose. Kept on the phone as
 * fingerprints, never the words, and wiped on sign-out with everything
 * else that belongs to one person ([AccountScopedData]).
 *
 * [keys] is Compose state: a list on screen drops a question the moment it is asked.
 */
object AskedQuestions {
    const val PREFS = "orbitara_asked_questions"
    private const val KEY = "keys"
    private const val SEP = "\u001F"
    private const val MAX = 3000

    var keys: Set<String> by mutableStateOf(emptySet())
        private set

    fun load(context: Context) {
        keys = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?.split(SEP)?.filterTo(LinkedHashSet()) { it.isNotBlank() }.orEmpty()
    }

    fun record(context: Context, question: String) {
        if (question.isBlank()) return
        val key = keyOf(question)
        if (key in keys) return
        keys = (keys + key).toList().takeLast(MAX).toSet()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, keys.joinToString(SEP)).apply()
    }

    /** A fingerprint of the question, the same however it is spaced, cased or punctuated. */
    internal fun keyOf(question: String): String {
        // FNV-1a over the letters and digits only. Cheap, because every list on Home and Ask is
        // checked against it on the main thread.
        var hash = -0x340d631b7bdddcdbL
        for (ch in question) {
            if (!ch.isLetterOrDigit()) continue
            hash = (hash xor ch.lowercaseChar().code.toLong()) * 0x100000001b3L
        }
        return java.lang.Long.toHexString(hash)
    }

    internal fun replaceForTest(questions: List<String>) { keys = questions.map { keyOf(it) }.toSet() }

    internal fun clear() { keys = emptySet() }
}

/** The questions not asked yet. Someone who has asked every one of them sees the list again. */
fun List<String>.notYetAsked(asked: Set<String> = AskedQuestions.keys): List<String> =
    if (asked.isEmpty()) this
    else filter { AskedQuestions.keyOf(it) !in asked }.ifEmpty { this }
