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

    fun periodQuestion(period: Period): String {
        val first = period.first
        val last = period.last
        val dates = if (first.date == last.date) "on ${first.date}" else "on each date from ${first.date} to ${last.date}"
        val house = first.house?.let { " in the ${SkyAhead.ordinal(it)} house of my chart" }.orEmpty()
        val focus = first.house?.let { " The forecast describes this house as “${SkyAhead.HOUSE_THEMES[it - 1]}”." }.orEmpty()
        return "My weekly forecast shows the sidereal Moon in ${SkyAhead.SIGNS[first.sign]}$house at local noon $dates (${zone.id}).$focus What could that bring into focus for me?"
    }

    fun weekQuestion(lead: String?): String {
        val highlight = lead?.let { "My weekly forecast highlights “$it”. " }.orEmpty()
        return "${highlight}What deserves my attention in my chart from $start to ${start.plusDays(6)} (${zone.id})?"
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
