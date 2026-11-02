package com.orbitara.astrology.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** The same small picks on Today and its exported card. Missing data stays absent. */
object DailyReadingPresentation {
    data class Pick(val label: String, val value: String)

    /** [date] adds Carry, the day ruler's object (see [LuckyWhy.carry]); null leaves it out. */
    fun picks(
        colour: String,
        embrace: List<String>,
        release: List<String>,
        date: kotlinx.datetime.LocalDate? = null,
    ): List<Pick> = buildList {
        colour.trim().takeIf(String::isNotEmpty)?.let { add(Pick("Wear", it)) }
        date?.let { add(Pick("Carry", LuckyWhy.carryFor(it))) }
        embrace.firstOrNull(String::isNotBlank)?.trim()?.let { add(Pick("Try", it)) }
        release.firstOrNull(String::isNotBlank)?.trim()?.let { add(Pick("Not today", it)) }
    }

    /** JSON is the native boundary; a bad/missing date never invents a weekday pick. */
    fun presentJson(text: String, colour: String, embrace: List<String>, release: List<String>, day: String): String {
        val date = runCatching { kotlinx.datetime.LocalDate.parse(day) }.getOrNull()
        val rows = picks(colour, embrace, release, date).map { pick ->
            val why = date?.let {
                when (pick.label) {
                    "Wear" -> LuckyWhy.colour(colour, it)
                    "Carry" -> LuckyWhy.carry(it)
                    else -> null
                }
            }
            DailyPick(pick.label, pick.value.replaceFirstChar { it.uppercase() }, why?.let { DailyPickExplanation(it.first, it.second) })
        }
        return Json.encodeToString(DailyReadingViewData(isShort(text), rows))
    }

    fun isShort(text: String): Boolean = text.trim().split(Regex("\\s+")).count(String::isNotBlank) <= 75
}

@Serializable data class DailyPickExplanation(val title: String, val body: String)
@Serializable data class DailyPick(val label: String, val value: String, val explanation: DailyPickExplanation? = null)
@Serializable data class DailyReadingViewData(val shortReading: Boolean, val picks: List<DailyPick>)
