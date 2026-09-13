package com.orbitara.astrology.data

import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs

/**
 * Computes the real 2027 sky, in the frame Orbitara actually uses.
 *
 * ## Why this replaces hardcoded prose
 *
 * The previous 2027 forecast asserted its astronomy as literal strings:
 *
 *     "Saturn in Aries Ingress / April 2027 – Ongoing"
 *     "Jupiter Ingress: Cancer to Leo / June 2027 Transition"
 *     "Total Lunar Eclipse (Blood Moon) / February 20, 2027"
 *
 * Every one of those is wrong for a product that computes sidereal Lahiri positions
 * everywhere else — the natal wheel, the transit notifications, the compatibility engine.
 * Checked against this app's own ephemeris:
 *
 *  - Saturn enters *sidereal* Aries on 2027-06-06, retrogrades back into Pisces on
 *    2027-10-16, and does not re-enter until 2028. Tropically it entered Aries in early 2026.
 *    "April 2027, ongoing" is true in neither frame.
 *  - The Feb 20 2027 full moon sits 0.95 deg from the ecliptic — a *penumbral* eclipse at
 *    most. A total ("blood moon") umbral eclipse needs under 0.47 deg. 2027 contains no
 *    total lunar eclipse at all.
 *
 * Rather than fix the strings by hand — which would rot again the next year and could not be
 * trusted for 2028 — this derives the year's ingresses, stations and eclipses from
 * [PlanetaryTransitEngine], the same series the rest of the app trusts. Nothing here is
 * asserted; everything is computed, and a boundary that falls outside the scan window is
 * returned as null instead of guessed. §43 of the product brief in one sentence: if a
 * calculation is unavailable, do not invent it.
 *
 * The [ayanamsaNote] is stamped onto anything this produces so the report can state its
 * frame plainly (§44): these are sidereal Lahiri positions, and they differ from the tropical
 * dates a Western almanac prints by close to a whole sign.
 */
object Transit2027Engine {

    const val YEAR = 2027

    val ayanamsaNote: String =
        "Positions are sidereal, on the Lahiri ayanamsa (~24 degrees) — the same frame as your " +
            "birth chart. Dates therefore differ from a Western tropical almanac by close to one sign."

    /** A slow planet's stay in one sidereal sign during the year window. */
    data class SignWindow(
        val planet: String,
        val sign: String,
        val entered: LocalDate?,   // null = began before the scan window
        val leaves: LocalDate?,    // null = continues past the scan window
        val leavesRetrograde: Boolean,
    )

    /** A retrograde or direct station, with the sidereal degree it turned at. */
    data class Station(
        val planet: String,
        val date: LocalDate,
        val retrograde: Boolean,     // true = turned retrograde, false = turned direct
        val sign: String,
        val degreeInSign: Double,
    )

    /** A retrograde span with both ends, so the report can name a window, not a point. */
    data class RetrogradeWindow(
        val planet: String,
        val begins: LocalDate,
        val ends: LocalDate?,        // null = still retrograde past the window
        val sign: String,
    )

    enum class EclipseKind { SOLAR_CENTRAL, SOLAR_PARTIAL, LUNAR_PENUMBRAL, LUNAR_PARTIAL, LUNAR_TOTAL }

    /**
     * An eclipse derived from the Moon's ecliptic latitude at a syzygy.
     *
     * [confident] is false when the latitude lands within 0.15 deg of a classification
     * boundary, where the truncated Meeus series this app carries is no longer decisive. The
     * report downgrades an unconfident eclipse to "a notable lunation near the nodes" rather
     * than naming a type it cannot stand behind.
     */
    data class Eclipse(
        val date: LocalDate,
        val kind: EclipseKind,
        val sunSign: String,
        val moonSign: String,
        val latitudeDeg: Double,
        val confident: Boolean,
    ) {
        val solar: Boolean get() = kind == EclipseKind.SOLAR_CENTRAL || kind == EclipseKind.SOLAR_PARTIAL
    }

    data class Sky2027(
        val jupiter: List<SignWindow>,
        val saturn: List<SignWindow>,
        val mars: List<SignWindow>,
        val stations: List<Station>,
        val retrogrades: List<RetrogradeWindow>,
        val eclipses: List<Eclipse>,
        val ayanamsaNote: String = Transit2027Engine.ayanamsaNote,
    )

    private val RASHI = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
    )

    // ── JD <-> date plumbing ────────────────────────────────────────────────────

    private fun jd(date: LocalDate): Double =
        CompatibilitySynastryEngine.computeJulianDay(date.year, date.monthValue, date.dayOfMonth)

    private fun jdToDate(jdVal: Double): LocalDate =
        java.time.Instant.ofEpochMilli(((jdVal - 2_440_587.5) * 86_400_000.0).toLong())
            .atZone(ZoneOffset.UTC).toLocalDate()

    private fun sidereal(name: String, jdVal: Double): Double =
        PlanetaryTransitEngine.currentPositions(jdVal).first { it.name == name }.longitude

    private fun speed(name: String, jdVal: Double): Double =
        PlanetaryTransitEngine.currentPositions(jdVal).first { it.name == name }.speedDegPerDay

    private fun signIndex(lon: Double): Int = (lon / 30.0).toInt().coerceIn(0, 11)

    // ── Ingresses ────────────────────────────────────────────────────────────────

    /**
     * Every sidereal sign change of [name] within [from]..[to], each returned as a window with
     * both boundaries located by bisection to under a day. A window whose entry precedes the
     * scan or whose exit follows it carries a null there — a fact about the search span, never
     * a guessed date.
     */
    private fun signWindows(name: String, from: LocalDate, to: LocalDate, stepDays: Double): List<SignWindow> {
        val startJd = jd(from)
        val endJd = jd(to)
        val windows = mutableListOf<SignWindow>()

        var segStartJd: Double? = null   // when current sign began (null if before scan)
        var currentSign = signIndex(sidereal(name, startJd))
        var prevJd = startJd
        var t = startJd + stepDays
        while (t <= endJd) {
            val sign = signIndex(sidereal(name, t))
            if (sign != currentSign) {
                val boundary = bisectSignChange(name, prevJd, t, currentSign)
                windows.add(
                    SignWindow(
                        planet = name,
                        sign = RASHI[currentSign],
                        entered = segStartJd?.let(::jdToDate),
                        leaves = jdToDate(boundary),
                        leavesRetrograde = speed(name, boundary) < 0.0,
                    )
                )
                segStartJd = boundary
                currentSign = sign
            }
            prevJd = t
            t += stepDays
        }
        // Trailing window, still open at the end of the scan.
        windows.add(
            SignWindow(
                planet = name,
                sign = RASHI[currentSign],
                entered = segStartJd?.let(::jdToDate),
                leaves = null,
                leavesRetrograde = false,
            )
        )
        return windows
    }

    private fun bisectSignChange(name: String, loJd: Double, hiJd: Double, startSign: Int): Double {
        var lo = loJd
        var hi = hiJd
        repeat(24) {
            val mid = (lo + hi) / 2.0
            if (signIndex(sidereal(name, mid)) == startSign) lo = mid else hi = mid
        }
        return hi
    }

    // ── Stations & retrograde windows ─────────────────────────────────────────────

    private fun stationsOf(name: String, from: LocalDate, to: LocalDate): List<Station> {
        val startJd = jd(from)
        val endJd = jd(to)
        val out = mutableListOf<Station>()
        var prev = speed(name, startJd)
        var t = startJd + 1.0
        while (t <= endJd) {
            val cur = speed(name, t)
            if (prev > 0 && cur < 0) out.add(makeStation(name, t - 1.0, t, retrograde = true))
            if (prev < 0 && cur > 0) out.add(makeStation(name, t - 1.0, t, retrograde = false))
            prev = cur
            t += 1.0
        }
        return out
    }

    private fun makeStation(name: String, loJd: Double, hiJd: Double, retrograde: Boolean): Station {
        var lo = loJd
        var hi = hiJd
        repeat(20) {
            val mid = (lo + hi) / 2.0
            val s = speed(name, mid)
            // Converge on the sign change of speed.
            if ((retrograde && s > 0) || (!retrograde && s < 0)) lo = mid else hi = mid
        }
        val lon = sidereal(name, hi)
        return Station(
            planet = name,
            date = jdToDate(hi),
            retrograde = retrograde,
            sign = RASHI[signIndex(lon)],
            degreeInSign = lon % 30.0,
        )
    }

    /** Pair each retrograde station with the following direct station into a labelled window. */
    private fun retrogradeWindows(stations: List<Station>): List<RetrogradeWindow> {
        val out = mutableListOf<RetrogradeWindow>()
        val byPlanet = stations.groupBy { it.planet }
        for ((planet, list) in byPlanet) {
            val sorted = list.sortedBy { it.date }
            var i = 0
            while (i < sorted.size) {
                val s = sorted[i]
                if (s.retrograde) {
                    val next = sorted.getOrNull(i + 1)?.takeIf { !it.retrograde }
                    out.add(RetrogradeWindow(planet, s.date, next?.date, s.sign))
                    i += if (next != null) 2 else 1
                } else {
                    i++
                }
            }
        }
        return out.sortedBy { it.begins }
    }

    // ── Eclipses ──────────────────────────────────────────────────────────────────

    private fun eclipses(from: LocalDate, to: LocalDate): List<Eclipse> {
        val startJd = jd(from)
        val endJd = jd(to)
        val out = mutableListOf<Eclipse>()

        fun elong(j: Double) = PlanetaryTransitEngine.norm360(
            PlanetaryTransitEngine.moonLongitude(j) - PlanetaryTransitEngine.sunLongitude(j)
        )

        var prev = elong(startJd)
        var t = startJd + 0.05
        while (t <= endJd) {
            val cur = elong(t)
            // New moon: elongation wraps 360 -> 0.
            if (cur < prev) classifyIfEclipse(bisectNew(::elong, t - 0.05, t), solar = true)?.let(out::add)
            // Full moon: elongation crosses 180.
            if (prev < 180 && cur >= 180) classifyIfEclipse(bisectFull(::elong, t - 0.05, t), solar = false)?.let(out::add)
            prev = cur
            t += 0.05
        }
        return out
    }

    private fun bisectNew(elong: (Double) -> Double, loJd: Double, hiJd: Double): Double {
        var lo = loJd; var hi = hiJd
        repeat(40) { val mid = (lo + hi) / 2.0; if (elong(mid) > 180) lo = mid else hi = mid }
        return hi
    }

    private fun bisectFull(elong: (Double) -> Double, loJd: Double, hiJd: Double): Double {
        var lo = loJd; var hi = hiJd
        repeat(40) { val mid = (lo + hi) / 2.0; if (elong(mid) < 180) lo = mid else hi = mid }
        return hi
    }

    private fun classifyIfEclipse(jdVal: Double, solar: Boolean): Eclipse? {
        val beta = PlanetaryTransitEngine.moonLatitude(jdVal)
        val b = abs(beta)
        val sunLon = sidereal("Sun", jdVal)
        val moonLon = sidereal("Moon", jdVal)
        val date = jdToDate(jdVal)
        fun near(limit: Double) = abs(b - limit) < 0.15
        val sunSign = RASHI[signIndex(sunLon)]
        val moonSign = RASHI[signIndex(moonLon)]

        return if (solar) {
            when {
                b >= 1.57 && !near(1.57) -> null
                near(1.57) || near(0.90) ->
                    Eclipse(date, EclipseKind.SOLAR_PARTIAL, sunSign, moonSign, beta, confident = false)
                b < 0.90 -> Eclipse(date, EclipseKind.SOLAR_CENTRAL, sunSign, moonSign, beta, confident = true)
                else -> Eclipse(date, EclipseKind.SOLAR_PARTIAL, sunSign, moonSign, beta, confident = true)
            }
        } else {
            when {
                b >= 1.55 && !near(1.55) -> null
                near(1.55) || near(1.03) || near(0.47) ->
                    Eclipse(date, EclipseKind.LUNAR_PENUMBRAL, sunSign, moonSign, beta, confident = false)
                b < 0.47 -> Eclipse(date, EclipseKind.LUNAR_TOTAL, sunSign, moonSign, beta, confident = true)
                b < 1.03 -> Eclipse(date, EclipseKind.LUNAR_PARTIAL, sunSign, moonSign, beta, confident = true)
                else -> Eclipse(date, EclipseKind.LUNAR_PENUMBRAL, sunSign, moonSign, beta, confident = true)
            }
        }
    }

    // ── Public entry point ──────────────────────────────────────────────────────

    /**
     * Compute the year's slow-planet windows, stations, retrograde spans and eclipses.
     *
     * Scans a wide window around 2027 so a Jupiter or Saturn stay that began in 2026 or ends
     * in 2028 is bounded correctly rather than reported as starting on Jan 1. Costs a few
     * thousand longitude evaluations — pure arithmetic, safe off the main thread.
     */
    fun compute(): Sky2027 {
        val wideFrom = LocalDate.of(2025, 6, 1)
        val wideTo = LocalDate.of(2028, 6, 30)
        val yearFrom = LocalDate.of(YEAR, 1, 1)
        val yearTo = LocalDate.of(YEAR, 12, 31)

        val jupiter = signWindows("Jupiter", wideFrom, wideTo, 2.0).filterYear(yearFrom, yearTo)
        val saturn = signWindows("Saturn", wideFrom, wideTo, 2.0).filterYear(yearFrom, yearTo)
        val mars = signWindows("Mars", yearFrom, yearTo, 1.0)

        val stations = listOf("Mercury", "Venus", "Mars", "Jupiter", "Saturn")
            .flatMap { stationsOf(it, yearFrom, yearTo) }
            .sortedBy { it.date }

        return Sky2027(
            jupiter = jupiter,
            saturn = saturn,
            mars = mars,
            stations = stations,
            retrogrades = retrogradeWindows(stations),
            eclipses = eclipses(yearFrom, yearTo),
        )
    }

    /** Keep only windows that overlap the calendar year at all. */
    private fun List<SignWindow>.filterYear(from: LocalDate, to: LocalDate): List<SignWindow> =
        filter { w ->
            val entered = w.entered ?: LocalDate.MIN
            val leaves = w.leaves ?: LocalDate.MAX
            !(leaves.isBefore(from) || entered.isAfter(to))
        }

    /** All transits touching a given month, for building a month's real astronomical context. */
    fun transitsInMonth(sky: Sky2027, month: Int): MonthTransits {
        val monthStart = LocalDate.of(YEAR, month, 1)
        val monthEnd = monthStart.plusMonths(1).minusDays(1)
        fun inMonth(d: LocalDate?) = d != null && !d.isBefore(monthStart) && !d.isAfter(monthEnd)

        val ingresses = (sky.jupiter + sky.saturn + sky.mars)
            .filter { inMonth(it.entered) || inMonth(it.leaves) }
        val stations = sky.stations.filter { inMonth(it.date) }
        val eclipses = sky.eclipses.filter { inMonth(it.date) }
        val activeRetro = sky.retrogrades.filter { r ->
            val ends = r.ends ?: LocalDate.MAX
            !(ends.isBefore(monthStart) || r.begins.isAfter(monthEnd))
        }
        return MonthTransits(month, ingresses, stations, eclipses, activeRetro)
    }

    data class MonthTransits(
        val month: Int,
        val ingresses: List<SignWindow>,
        val stations: List<Station>,
        val eclipses: List<Eclipse>,
        val activeRetrogrades: List<RetrogradeWindow>,
    )
}
