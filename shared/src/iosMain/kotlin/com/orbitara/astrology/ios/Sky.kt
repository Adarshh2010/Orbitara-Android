package com.orbitara.astrology.ios

import com.orbitara.astrology.data.BirthClock
import com.orbitara.astrology.data.LocalMoon
import com.orbitara.astrology.data.LocalMoonSky
import com.orbitara.astrology.data.LocalNatalChart
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.PlanetaryTransitEngine
import com.orbitara.astrology.data.westernView
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toInstant

/**
 * The engine, shaped for Swift.
 *
 * Kotlin default arguments and kotlinx-datetime types do not cross into Swift cleanly, so these
 * take epoch milliseconds and IANA zone ids (`TimeZone.current.identifier` on the Swift side) and
 * return the same engine objects the Android app works with.
 */
object Sky {

    /** Every planet's sidereal position at [epochMs]. */
    fun positions(epochMs: Long): List<PlanetaryTransitEngine.LivePlanet> =
        PlanetaryTransitEngine.currentPositions(PlanetaryTransitEngine.julianDay(epochMs))

    /** The Moon as seen from [latitude], [longitude] in [zoneId] at [epochMs]. */
    fun moon(latitude: Double, longitude: Double, zoneId: String, epochMs: Long, placeLabel: String): LocalMoonSky =
        LocalMoon.at(latitude, longitude, TimeZone.of(zoneId), Instant.fromEpochMilliseconds(epochMs), placeLabel)

    /** The phase name every surface uses, from the true elongation at [epochMs]. */
    fun moonPhaseName(epochMs: Long): String =
        PlanetaryTransitEngine.moonPhaseName(PlanetaryTransitEngine.julianDay(epochMs))

    /**
     * The reader's chart cast on the phone, as Android's LocalNatalChart casts it: sidereal
     * (Lahiri), whole-sign houses from the ascendant, Rahu and Ketu. [time24] is "HH:mm";
     * [zoneId] is the birth place's IANA zone, whose offset at the birth moment is used.
     * Null for a date or time that does not parse.
     */
    fun castNatal(
        year: Int,
        month: Int,
        day: Int,
        time24: String,
        zoneId: String,
        latitude: Double,
        longitude: Double,
    ): NatalChartData? {
        val date = runCatching { LocalDate(year, month, day) }.getOrNull() ?: return null
        val normalized = BirthClock.normalize(time24) ?: return null
        val time = LocalTime.parse(normalized)
        val zone = runCatching { TimeZone.of(zoneId) }.getOrNull() ?: return null
        val offset = zone.offsetAt(LocalDateTime(date, time).toInstant(zone))
        return LocalNatalChart.cast(date, normalized, offset, latitude, longitude)
    }

    /** [chart] in the Western (seasonal) zodiac, as every screen but the kundali shows it. */
    fun westernView(chart: NatalChartData, year: Int, month: Int, day: Int): NatalChartData =
        chart.westernView(runCatching { LocalDate(year, month, day) }.getOrNull())
}

/**
 * "Your sky ahead", "Your week" and the Moon ritual, shaped for Swift: a rising sign of -1 means
 * the birth time is unknown, dates come back as ISO strings ("2027-01-07"), and the zone is an
 * IANA id. See [com.orbitara.astrology.data.SkyAhead].
 */
object SkyAheadBridge {
    private fun rising(sign: Int): Int? = sign.takeIf { it in 0..11 }

    fun ahead(risingSign: Int, epochMs: Long, zoneId: String): List<com.orbitara.astrology.data.SkyAhead.Item> =
        com.orbitara.astrology.data.SkyAhead.ahead(rising(risingSign), epochMs, TimeZone.of(zoneId))

    fun week(risingSign: Int, epochMs: Long, zoneId: String): com.orbitara.astrology.data.SkyAhead.Week =
        com.orbitara.astrology.data.SkyAhead.week(rising(risingSign), epochMs, TimeZone.of(zoneId))

    fun nextRitual(risingSign: Int, epochMs: Long, zoneId: String): com.orbitara.astrology.data.SkyAhead.Ritual? =
        com.orbitara.astrology.data.SkyAhead.nextRitual(rising(risingSign), epochMs, TimeZone.of(zoneId))

    /** The house number, or 0 without a rising sign. */
    fun house(item: com.orbitara.astrology.data.SkyAhead.Item): Int = item.house ?: 0

    fun isoDate(item: com.orbitara.astrology.data.SkyAhead.Item): String = item.on.toString()

    fun isNewMoon(item: com.orbitara.astrology.data.SkyAhead.Item): Boolean =
        item.kind == com.orbitara.astrology.data.SkyAhead.Kind.NEW_MOON

    /** Sidereal sign 0–11 of a sidereal longitude in degrees. */
    fun signOf(siderealLongitude: Double): Int =
        ((PlanetaryTransitEngine.norm360(siderealLongitude) / 30.0).toInt()) % 12
}

/** A chapter with its dates as "2027-01-07". */
data class SkyChapter(val planet: String, val title: String, val body: String, val since: String, val until: String)

/**
 * Today in the reader's own houses (Android: YourSkyToday). The rising sign is 0 to 11, or -1
 * without a birth time: a house is never guessed, only counted from the Sun sign and said so.
 */
object YourSkyBridge {
    private val planets = listOf("Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn")

    fun chapters(risingSign: Int, epochMs: Long, zoneId: String): List<SkyChapter> = runCatching {
        com.orbitara.astrology.data.SkyAhead.chapters(risingSign.takeIf { it in 0..11 }, epochMs, TimeZone.of(zoneId))
            .map { SkyChapter(it.planet, it.title, it.body, it.since.toString(), it.until.toString()) }
    }.getOrDefault(emptyList())

    private fun noonJd(date: LocalDate, zoneId: String): Double = PlanetaryTransitEngine.julianDay(
        LocalDateTime(date, LocalTime(12, 0)).toInstant(TimeZone.of(zoneId)).toEpochMilliseconds())

    private fun house(planet: String, rising: Int, date: LocalDate, zoneId: String): Int? = runCatching {
        val jd = noonJd(date, zoneId)
        val lon = PlanetaryTransitEngine.tropicalLongitudeOf(planet, jd)?.takeIf { it.isFinite() } ?: return null
        com.orbitara.astrology.data.PlanetHouses.house(SkyAheadBridge.signOf(lon - PlanetaryTransitEngine.ayanamsaAt(jd)), rising)
    }.getOrNull()

    fun notice(risingSign: Int, isoDate: String, zoneId: String): com.orbitara.astrology.data.SkyNotices.Notice? {
        if (risingSign !in 0..11) return null
        val date = LocalDate.parse(isoDate)
        val day = date.toEpochDays().toLong()
        val planet = com.orbitara.astrology.data.SkyNotices.planetFor(day)
        return house(planet, risingSign, date, zoneId)?.let { com.orbitara.astrology.data.SkyNotices.of(planet, it, day) }
    }

    /** With no birth time: houses counted from the Sun sign in the Western zodiac. */
    fun solarNotice(sunSign: String, isoDate: String, zoneId: String): com.orbitara.astrology.data.SkyNotices.Notice? = runCatching {
        val sun = com.orbitara.astrology.data.SkyAhead.SIGNS.indexOfFirst { it.equals(sunSign.trim(), ignoreCase = true) }.takeIf { it >= 0 } ?: return null
        val date = LocalDate.parse(isoDate)
        val day = date.toEpochDays().toLong()
        val planet = com.orbitara.astrology.data.SkyNotices.planetFor(day)
        val lon = PlanetaryTransitEngine.tropicalLongitudeOf(planet, noonJd(date, zoneId))?.takeIf { it.isFinite() } ?: return null
        com.orbitara.astrology.data.SkyNotices.of(planet, com.orbitara.astrology.data.PlanetHouses.house(SkyAheadBridge.signOf(lon), sun), day)
    }.getOrNull()

    /** Today's paragraph: the day, their name on some days, the fact, what they may notice, what helps. */
    fun paragraph(notice: com.orbitara.astrology.data.SkyNotices.Notice, firstName: String, isoDate: String, solar: Boolean): String {
        val date = LocalDate.parse(isoDate)
        val place = "${notice.planet} is in your ${com.orbitara.astrology.data.SkyAhead.ordinal(notice.house)} house" + if (solar) " from your Sun sign" else ""
        val day = "${date.day} ${date.month.name.lowercase().replaceFirstChar { it.uppercase() }}"
        val name = firstName.trim()
        val opening = when (date.toEpochDays().toLong().mod(4L).toInt()) {
            0 -> if (name.isEmpty()) "$place today." else "$name, $place today."
            1 -> "On $day, $place."
            2 -> "$place right now."
            else -> if (name.isEmpty()) "As $day begins, $place." else "As $day begins for you, $name, $place."
        }
        val help = com.orbitara.astrology.data.PlanetHouses.meaning(notice.planet, notice.house)?.trim()
        return listOfNotNull(opening, notice.line, help).joinToString(" ")
    }

    /** The Moon's star of a chart cast with a real birth time. */
    fun birthStar(chart: NatalChartData?): com.orbitara.astrology.data.BirthStars.Star? {
        val moon = chart?.getPlanet("Moon") ?: return null
        return com.orbitara.astrology.data.BirthStars.named(moon.nakshatraName)
            ?: moon.longitude.takeIf { it != 0.0 }?.let(com.orbitara.astrology.data.BirthStars::at)
    }

    /** What Ask is told, so an answer can use the same facts the reader saw. */
    fun askFacts(birthDay: Int, chart: NatalChartData?, risingSign: Int, isoDate: String, zoneId: String): String = buildList {
        if (birthDay in 1..31) com.orbitara.astrology.data.BirthdayNumbers.meaning(birthDay)?.let { add("Birthday number $birthDay: $it") }
        if (chart != null && risingSign in 0..11) {
            birthStar(chart)?.let { add("Birth star ${it.name}: ${it.you} Watch for: ${it.watch}") }
            chart.planets.filter { it.isRetrograde }.forEach { p ->
                com.orbitara.astrology.data.BirthRetrogrades.meaning(p.name)?.let { add("${p.name} retrograde at birth: $it") }
            }
            val date = LocalDate.parse(isoDate)
            planets.forEach { p ->
                val h = house(p, risingSign, date, zoneId) ?: return@forEach
                com.orbitara.astrology.data.PlanetHouses.meaning(p, h)?.let { add("$p now in their ${com.orbitara.astrology.data.SkyAhead.ordinal(h)} house: $it") }
            }
        }
    }.takeIf { it.isNotEmpty() }?.joinToString(
        "\n",
        prefix = "Traditional meanings of their own placements (background: use only what fits the question, in your own words; they describe a tendency, never proof of what happened or of what another person feels):\n",
    ).orEmpty()
}
