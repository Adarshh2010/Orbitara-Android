package com.orbitara.astrology.data

import android.content.Context
import java.time.LocalDate
import java.time.ZoneId

/**
 * Where the planets are in this reader's own houses today, from their saved birth chart and the
 * real sky. Empty without a known birth time: a house is never guessed.
 */
internal object YourSkyToday {
    val PLANETS = listOf("Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn")

    fun rising(context: Context, profile: UserProfile): Int? = runCatching {
        if (profile.hasUnknownBirthTime()) return null
        val chart = ChartCacheManager.getChart(context, profile) ?: NatalChartCache.get(profile) ?: return null
        if (chart.calculation?.usedNoonReference == true || !chart.hasReaderHouses()) return null
        KundaliChartLayout.ascendantRashi(chart)
    }.getOrNull()

    /** The planet's house at local noon, counted from [rising] in the sidereal zodiac. */
    fun house(planet: String, rising: Int, date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Int? = runCatching {
        val jd = PlanetaryTransitEngine.julianDay(date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli())
        val tropical = PlanetaryTransitEngine.tropicalLongitudeOf(planet, jd)?.takeIf { it.isFinite() } ?: return null
        val sidereal = (((tropical - PlanetaryTransitEngine.ayanamsaAt(jd)) % 360.0) + 360.0) % 360.0
        PlanetHouses.house((sidereal / 30.0).toInt().coerceIn(0, 11), rising)
    }.getOrNull()

    fun notice(rising: Int, date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): SkyNotices.Notice? {
        val planet = SkyNotices.planetFor(date.toEpochDay())
        return house(planet, rising, date, zone)?.let { SkyNotices.of(planet, it, date.toEpochDay()) }
    }

    /**
     * The same, for a reader with no birth time: houses counted from their Sun sign in the Western
     * zodiac, as daily horoscopes are. [paragraph] says so.
     */
    fun solarNotice(sunSign: String, date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): SkyNotices.Notice? = runCatching {
        val sun = SkyAhead.SIGNS.indexOfFirst { it.equals(sunSign.trim(), ignoreCase = true) }.takeIf { it >= 0 } ?: return null
        val planet = SkyNotices.planetFor(date.toEpochDay())
        val jd = PlanetaryTransitEngine.julianDay(date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli())
        val lon = PlanetaryTransitEngine.tropicalLongitudeOf(planet, jd)?.takeIf { it.isFinite() } ?: return null
        val sign = ((((lon % 360.0) + 360.0) % 360.0) / 30.0).toInt().coerceIn(0, 11)
        SkyNotices.of(planet, PlanetHouses.house(sign, sun), date.toEpochDay())
    }.getOrNull()

    /** The Moon's star at birth, only from a chart cast with a real birth time. */
    fun birthStar(chart: NatalChartData?): BirthStars.Star? {
        if (chart == null || chart.calculation?.usedNoonReference == true || !chart.hasReaderHouses()) return null
        val moon = chart.getPlanet("Moon") ?: return null
        return BirthStars.named(moon.nakshatraName) ?: moon.longitude.takeIf { it != 0.0 }?.let(BirthStars::at)
    }

    /** Today's paragraph: the day, their name on some days, the fact, what they may notice, what helps. */
    fun paragraph(notice: SkyNotices.Notice, firstName: String?, date: LocalDate, solar: Boolean = false): String {
        val place = "${notice.planet} is in your ${SkyAhead.ordinal(notice.house)} house" + if (solar) " from your Sun sign" else ""
        val day = date.format(java.time.format.DateTimeFormatter.ofPattern("d MMMM", java.util.Locale.ENGLISH))
        val name = firstName?.trim().orEmpty()
        val opening = when (date.toEpochDay().mod(4L).toInt()) {
            0 -> if (name.isEmpty()) "$place today." else "$name, $place today."
            1 -> "On $day, $place."
            2 -> "$place right now."
            else -> if (name.isEmpty()) "As $day begins, $place." else "As $day begins for you, $name, $place."
        }
        val help = PlanetHouses.meaning(notice.planet, notice.house)?.trim()
        return listOfNotNull(opening, notice.line, help).joinToString(" ")
    }

    /** What Ask is told, so an answer can use the same facts the reader saw. */
    fun askFacts(profile: UserProfile, chart: NatalChartData?, rising: Int?, date: LocalDate): String = buildList {
        if (profile.birthDay in 1..31) BirthdayNumbers.meaning(profile.birthDay)?.let { add("Birthday number ${profile.birthDay}: $it") }
        if (rising != null && chart != null) {
            birthStar(chart)?.let { add("Birth star ${it.name}: ${it.you} Watch for: ${it.watch}") }
            chart.planets.filter { it.isRetrograde }.forEach { p ->
                BirthRetrogrades.meaning(p.name)?.let { add("${p.name} retrograde at birth: $it") }
            }
            PLANETS.forEach { p ->
                val h = house(p, rising, date) ?: return@forEach
                PlanetHouses.meaning(p, h)?.let { add("$p now in their ${SkyAhead.ordinal(h)} house: $it") }
            }
        }
    }.takeIf { it.isNotEmpty() }?.joinToString(
        "\n",
        prefix = "Traditional meanings of their own placements (background: use only what fits the question, in your own words; they describe a tendency, never proof of what happened or of what another person feels):\n",
    ).orEmpty()
}
