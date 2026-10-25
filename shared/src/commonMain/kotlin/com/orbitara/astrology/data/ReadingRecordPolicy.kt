package com.orbitara.astrology.data

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ReadingRecordDay(val dateKey: String, val headline: String, val text: String)

/** The words actually shown, dated; scores and future prefetches never become records. */
object ReadingRecordPolicy {
    const val MAX_DAYS = 120
    private val json = Json { ignoreUnknownKeys = true }

    /** Android's ReadingRecord.merge: replace that date, sort newest first, keep 120 days. */
    fun merge(existing: List<ReadingRecordDay>, day: ReadingRecordDay, max: Int = MAX_DAYS): List<ReadingRecordDay> =
        (listOf(day) + existing.filterNot { it.dateKey == day.dateKey })
            .sortedByDescending { it.dateKey }
            .take(max)

    /** Value boundary for native storage. A malformed store must never be overwritten. */
    fun recordJson(existing: String, incoming: String): String? = runCatching {
        val days = json.decodeFromString<List<ReadingRecordDay>>(existing)
        val day = json.decodeFromString<ReadingRecordDay>(incoming)
        require(validDate(day.dateKey) && days.all { validDate(it.dateKey) })
        if (day.text.isBlank()) return@runCatching json.encodeToString(days)
        json.encodeToString(merge(days, day.copy(headline = day.headline.trim(), text = day.text.trim())))
    }.getOrNull()

    /** Today then the six earlier calendar dates, including leap days/year boundaries. */
    fun window(today: String): List<String> {
        val date = runCatching { LocalDate.parse(today) }.getOrNull() ?: return emptyList()
        if (date.toString() != today) return emptyList()
        return (0..6).map { (date - DatePeriod(days = it)).toString() }
    }

    fun validDate(key: String): Boolean = runCatching { LocalDate.parse(key).toString() == key }.getOrDefault(false)
}
