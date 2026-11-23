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
