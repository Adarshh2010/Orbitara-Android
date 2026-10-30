package com.orbitara.astrology.data

/** The same small picks on Today and its exported card. Missing data stays absent. */
internal object DailyReadingPresentation {
    data class Pick(val label: String, val value: String)

    /** [date] adds Carry, the day ruler's object (see [LuckyWhy.carry]); null leaves it out. */
    fun picks(
        colour: String,
        embrace: List<String>,
        release: List<String>,
        date: java.time.LocalDate? = null,
    ): List<Pick> = buildList {
        colour.trim().takeIf(String::isNotEmpty)?.let { add(Pick("Wear", it)) }
        date?.let { add(Pick("Carry", LuckyWhy.carryFor(it))) }
        embrace.firstOrNull(String::isNotBlank)?.trim()?.let { add(Pick("Try", it)) }
        release.firstOrNull(String::isNotBlank)?.trim()?.let { add(Pick("Not today", it)) }
    }

    fun isShort(text: String): Boolean = text.trim().split(Regex("\\s+")).count(String::isNotBlank) <= 75
}
