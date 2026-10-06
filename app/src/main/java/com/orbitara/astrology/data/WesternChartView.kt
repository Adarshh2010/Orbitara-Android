package com.orbitara.astrology.data

import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.floor

/**
 * The same chart, in the zodiac the rest of the app speaks.
 *
 * The chart service returns sidereal longitudes, the frame a North Indian kundali is drawn
 * in and must stay in. Everywhere else the reader meets their signs (Today's sign, the Sun
 * sign they know, the 2027 and compatibility reports) the zodiac is the seasonal one. When
 * the wheel named a different Sun sign from the rest of the app, the page needed a caption
 * explaining zodiac systems, and still read as a contradiction. The wheel, its placement
 * list, its reading sheets and the birth chart PDF therefore all read this view, so every
 * sign a reader sees outside the kundali agrees with the sign they already know.
 *
 * What changes: every longitude moves by the precession offset at the birth date, the sign
 * name follows, and the whole-sign houses are counted again from the shifted rising sign
 * (a planet near a sign edge can change house when its sign changes). Nakshatras are lunar
 * mansions measured in the sidereal frame and stay as they are.
 */
fun NatalChartData.westernView(birthDate: LocalDate?): NatalChartData {
    val offset = precessionOffset(birthDate)
    fun shift(lon: Double): Double =
        if (lon == 0.0 || !lon.isFinite()) lon else ((lon + offset) % 360.0 + 360.0) % 360.0

    val shifted = planets.map { p -> p.copy(longitude = shift(p.longitude)) }
    val asc = shifted.firstOrNull { it.name.equals("Ascendant", ignoreCase = true) }
        ?.longitude?.takeIf { it != 0.0 && it.isFinite() }
    val firstSign = asc?.let { floor(it / 30.0).toInt().coerceIn(0, 11) }

    val result = shifted.map { p ->
        if (p.longitude == 0.0 || !p.longitude.isFinite()) return@map p
        val sign = floor(p.longitude / 30.0).toInt().coerceIn(0, 11)
        p.copy(
            rasiName = WESTERN_SIGNS[sign],
            house = if (firstSign != null) ((sign - firstSign + 12) % 12) + 1 else p.house,
        )
    }
    fun signOf(name: String) = result.firstOrNull { it.name.equals(name, ignoreCase = true) }
        ?.takeIf { it.longitude != 0.0 }?.rasiName

    return copy(
        planets = result,
        sunSign = signOf("Sun") ?: sunSign,
        moonSign = signOf("Moon") ?: moonSign,
        ascendant = signOf("Ascendant") ?: ascendant,
    )
}

/** The reader's birth date from their profile, or null when it is incomplete. */
fun UserProfile.birthDateOrNull(): LocalDate? {
    val y = birthYear.toIntOrNull() ?: return null
    return runCatching { LocalDate.of(y, birthMonth, birthDay) }.getOrNull()
}

/** Lahiri precession offset at noon UTC of the birth date (J2000 value when unknown). */
private fun precessionOffset(date: LocalDate?): Double {
    val jd = date?.let {
        PlanetaryTransitEngine.julianDay(it.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli())
    } ?: 2_451_545.0
    return PlanetaryTransitEngine.ayanamsaAt(jd)
}

private val WESTERN_SIGNS = listOf(
    "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
    "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
)

/**
 * The same chart with every sign name in English, frame unchanged.
 *
 * Charts saved before the chart service's names were normalised can hold Sanskrit rashi names
 * ("Vrischika"); this repairs them on load so no screen shows them as the primary name.
 */
fun NatalChartData.withEnglishSigns(): NatalChartData = copy(
    planets = planets.map { p -> p.copy(rasiName = com.orbitara.astrology.data.reports.NatalSigns.english(p.rasiName)) },
    sunSign = com.orbitara.astrology.data.reports.NatalSigns.english(sunSign),
    moonSign = com.orbitara.astrology.data.reports.NatalSigns.english(moonSign),
    ascendant = com.orbitara.astrology.data.reports.NatalSigns.english(ascendant),
)
