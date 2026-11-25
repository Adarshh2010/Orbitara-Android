package com.orbitara.astrology.data

import android.content.Context

/**
 * The questions Ask has recently suggested and the ones the reader asked, newest first, so the
 * suggestions on Ask's empty page are new on every visit (FeaturedQuestions.fresh puts these
 * last). Kept on the device: it is a courtesy, not account data. iOS: AskSuggestionMemory.swift.
 */
object AskSuggestionMemory {
    private const val PREFS = "ask_suggestion_memory"
    private const val KEY = "recent"
    private const val SEP = "\u001F"
    private const val MAX = 40

    fun recent(context: Context): List<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?.split(SEP)?.filter { it.isNotBlank() }.orEmpty()

    /** Adds [questions] as the newest, dropping older copies and anything past the limit. */
    fun remember(context: Context, questions: List<String>) {
        val fresh = questions.map { it.trim() }.filter { it.isNotEmpty() }
        if (fresh.isEmpty()) return
        val keys = fresh.map { FeaturedQuestions.sameQuestionKey(it) }.toSet()
        val kept = recent(context).filter { FeaturedQuestions.sameQuestionKey(it) !in keys }
        val next = (fresh + kept).take(MAX)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, next.joinToString(SEP)).apply()
    }
}
