package com.orbitara.astrology.data

import kotlinx.datetime.LocalDate
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Civil-day and recent-opening rules used by the native library; Android uses the same window. */
object LibraryReadingPolicy {
    fun dayNumber(date: String): Long? = runCatching { LocalDate.parse(date).takeIf { it.year in 1..9999 }?.toEpochDays()?.toLong() }.getOrNull()
    fun recentJson(opened: String, day: Long): String = runCatching {
        if (day !in -719162L..2932896L) return "[]"
        val values = Json.decodeFromString<Map<String, Long>>(opened)
        Json.encodeToString(values.filterValues { it <= day && it >= day - 14 }.keys)
    }.getOrDefault("[]")
}
