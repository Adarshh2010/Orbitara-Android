package com.orbitara.astrology.data.reports

import com.orbitara.astrology.data.PlanetaryTransitEngine
import kotlinx.datetime.LocalDate
import kotlin.math.floor

/**
 * Western (tropical) charts for the paid reports, cast on the phone from
 * [PlanetaryTransitEngine]'s own series. No network except the birth-place lookup that the
 * big three in Explore already makes, and never an invented place or time: without both, the
 * chart has no rising sign and the Moon is only stated when it kept one sign all day.
 */
object WesternCharts {

    val SIGNS: List<String> = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
    )

    /** Sun, Moon, Mercury, Venus, Mars, Jupiter, Saturn. */
    val BODIES: List<String> = listOf("Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn")

    private const val JD_UNIX_EPOCH = 2_440_587.5

    fun norm360(deg: Double): Double {
        var v = deg % 360.0
        if (v < 0) v += 360.0
        return v
    }

    fun signIndexOf(longitude: Double): Int = floor(norm360(longitude) / 30.0).toInt().coerceIn(0, 11)

    fun signOf(longitude: Double): String = SIGNS[signIndexOf(longitude)]

    /** Fire, Earth, Air or Water. */
    fun elementOf(sign: String): String = when (SIGNS.indexOf(sign) % 4) {
        0 -> "Fire"
        1 -> "Earth"
        2 -> "Air"
        3 -> "Water"
        else -> "Fire"
    }

    /** Cardinal, Fixed or Mutable. */
    fun modalityOf(sign: String): String = when (SIGNS.indexOf(sign) % 3) {
        0 -> "Cardinal"
        1 -> "Fixed"
        2 -> "Mutable"
        else -> "Cardinal"
    }

    /** Whole-sign house of [sign] counted from [baseSign] (the base sign is house 1). 1..12. */
    fun houseFrom(baseSign: String, sign: String): Int {
        val base = SIGNS.indexOf(baseSign)
        val target = SIGNS.indexOf(sign)
        if (base < 0 || target < 0) return 1
        return ((target - base + 12) % 12) + 1
    }

    /** Julian day at [hourUtc] hours UTC on [date]. */
    fun jdOf(date: LocalDate, hourUtc: Double = 12.0): Double =
        date.toEpochDays().toDouble() + JD_UNIX_EPOCH + hourUtc / 24.0

    /** The UTC calendar date that contains [jd]. */
    fun dateOfJd(jd: Double): LocalDate = LocalDate.fromEpochDays(floor(jd - JD_UNIX_EPOCH).toInt())

    fun placement(body: String, longitude: Double): WesternPlacement {
        val lon = norm360(longitude)
        return WesternPlacement(
            body = body,
            sign = signOf(lon),
            degreeInSign = lon - signIndexOf(lon) * 30.0,
            longitude = lon,
        )
    }

    private fun placementsAt(jd: Double): Map<String, WesternPlacement> {
        val out = LinkedHashMap<String, WesternPlacement>()
        for ((body, lon) in PlanetaryTransitEngine.tropicalLongitudes(jd)) {
            out[body] = placement(body, lon)
        }
        return out
    }

    /**
     * A chart from the birth date alone: the seven bodies at 12:00 UTC. The Moon counts as
     * certain only when its sign is the same at 00:00 and 23:59 UTC that day. No rising sign.
     */
    fun castDate(name: String, date: LocalDate): WesternChart {
        val placements = placementsAt(jdOf(date, 12.0))
        val moonStart = PlanetaryTransitEngine.tropicalLongitudeOf("Moon", jdOf(date, 0.0)) ?: 0.0
        val moonEnd = PlanetaryTransitEngine.tropicalLongitudeOf("Moon", jdOf(date, 23.0 + 59.0 / 60.0)) ?: 0.0
        return WesternChart(
            name = name,
            birthDate = date,
            placements = placements,
            rising = null,
            moonCertain = signIndexOf(moonStart) == signIndexOf(moonEnd),
            hasBirthTime = false,
        )
    }

}
