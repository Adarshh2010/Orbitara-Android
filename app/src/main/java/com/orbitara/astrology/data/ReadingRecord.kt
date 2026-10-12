package com.orbitara.astrology.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

/**
 * The written part of each day's reading, kept exactly as the reader saw it.
 *
 * Orbitara's position is that it shows its work. A reading you can go back to a week later,
 * unchanged and dated, is the plainest form of that: nothing is rewritten after the fact.
 * Only words are kept — the headline and the reading. Scores, colours and lucky numbers are
 * not part of the record.
 *
 * Separate from the daily horoscope cache, which lives in the encrypted profile file and is
 * pruned after a week to keep that file fast. This store is small, plain and capped.
 * Per-account: wiped by [AccountScopedData] on sign-out.
 */
object ReadingRecord {
    const val PREFS = "orbitara_reading_record"
    private const val KEY_DAYS = "days"
    const val MAX_DAYS = 120

    @Serializable
    data class Day(val dateKey: String, val headline: String, val text: String)

    private val json = Json { ignoreUnknownKeys = true }

    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Newest first. A damaged store reads as empty rather than taking Home down. */
    @Synchronized
    fun days(context: Context): List<Day> {
        val raw = prefs(context).getString(KEY_DAYS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<Day>>(raw) }.getOrDefault(emptyList())
    }

    @Synchronized
    fun record(context: Context, dateKey: String, headline: String, text: String) {
        if (text.isBlank()) return
        val existing = days(context)
        val updated = merge(existing, Day(dateKey, headline.trim(), text.trim()), MAX_DAYS)
        if (updated == existing) return
        prefs(context).edit().putString(KEY_DAYS, json.encodeToString<List<Day>>(updated)).apply()
        _revision.value += 1
    }

    /** Replaces the same date, keeps the newest [max] days, newest first. */
    internal fun merge(existing: List<Day>, day: Day, max: Int): List<Day> =
        (listOf(day) + existing.filterNot { it.dateKey == day.dateKey })
            .sortedByDescending { it.dateKey }
            .take(max)
}
