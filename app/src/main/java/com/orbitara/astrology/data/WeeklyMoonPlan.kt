package com.orbitara.astrology.data

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Uses local calendar days so the forecast holds seven dates across clock changes. */
internal data class WeeklyMoonPlan(val start: LocalDate, val zone: ZoneId) {
    data class Day(val date: LocalDate, val sign: Int, val house: Int?)
    data class Period(val first: Day, val last: Day = first)

    fun days(rising: Int?, signAt: (ZonedDateTime) -> Int? = ::siderealMoonSign): List<Day> {
        val knownRising = rising?.takeIf { it in 0..11 }
        return (0L..6L).mapNotNull { offset ->
            val date = start.plusDays(offset)
            val noon = date.atTime(12, 0).atZone(zone)
            if (noon.toLocalDate() != date) return@mapNotNull null
            val sign = signAt(noon)?.takeIf { it in 0..11 } ?: return@mapNotNull null
            Day(date, sign, SkyAhead.houseOf(sign, knownRising))
        }
    }

    // Read like a person typed it: it shows in the chat as the reader's own question. Dates are the
    // reader's local days; the Moon was sampled at local noon, so no exact change time is claimed.
    private val dayFormat = java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.ENGLISH)

    fun periodQuestion(period: Period): String {
        val first = period.first
        val last = period.last
        val dates = if (first.date == last.date) "on ${dayFormat.format(first.date)}"
            else "from ${dayFormat.format(first.date)} to ${dayFormat.format(last.date)}"
        val house = first.house?.let { " in my ${SkyAhead.ordinal(it)} house" }.orEmpty()
        val focus = first.house?.let { " The forecast says that part of my chart is about “${SkyAhead.HOUSE_THEMES[it - 1]}”." }.orEmpty()
        return "The Moon is in ${SkyAhead.SIGNS[first.sign]} (Vedic)$house $dates.$focus What could that bring up for me?"
    }

    fun weekQuestion(lead: String?): String {
        val highlight = lead?.let { "This week's forecast highlights “$it”. " }.orEmpty()
        return "${highlight}What should I pay attention to from ${dayFormat.format(start)} to ${dayFormat.format(start.plusDays(6))}?"
    }

    /** A day's own question for Ask, written like a person typed it. */
    fun dayQuestion(day: Day): String {
        val house = day.house?.let { " in my ${SkyAhead.ordinal(it)} house" }.orEmpty()
        return "The Moon is in ${SkyAhead.SIGNS[day.sign]} (Vedic)$house on ${dayFormat.format(day.date)}. What will that day be like for me, and what is it good for?"
    }

    fun periods(days: List<Day>): List<Period> = buildList {
        for (day in days) {
            val current = lastOrNull()
            if (current != null && current.last.sign == day.sign && current.last.date.plusDays(1) == day.date) {
                set(lastIndex, current.copy(last = day))
            } else {
                add(Period(day))
            }
        }
    }
}

private fun siderealMoonSign(noon: ZonedDateTime): Int? {
    val jd = PlanetaryTransitEngine.julianDay(noon.toInstant().toEpochMilli())
    val longitude = PlanetaryTransitEngine.tropicalLongitudeOf("Moon", jd)?.takeIf { it.isFinite() } ?: return null
    val sidereal = longitude - PlanetaryTransitEngine.ayanamsaAt(jd)
    return (((sidereal % 360 + 360) % 360) / 30).toInt()
}

/** What a day is good for while the Moon passes through each house (1 = first). */
internal val MOON_HOUSE_GOOD_FOR = listOf(
    "a fresh start, a new look, putting yourself first",
    "budgeting, a planned purchase, a treat you have earned",
    "the message you have put off, short trips, learning something",
    "time at home, family, a slow evening",
    "a date, play, making something just for joy",
    "clearing your list, exercise, a health appointment",
    "a talk with your partner, agreements, meeting someone new",
    "honest conversations, shared money, letting something go",
    "planning a trip, a course, a big-picture talk",
    "a pitch, a meeting with your boss, work people will see",
    "friends, a group plan, saying a wish out loud",
    "rest, sleep, finishing things quietly",
)
