package com.orbitara.astrology.data

import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

/**
 * The arithmetic the chart reveal shows on screen, as plain functions of real inputs.
 *
 * Nothing here is decorative. Each function is the textbook form a reader can check by hand:
 *
 *  - Julian Day: Meeus, *Astronomical Algorithms* (2nd ed.), eq. 7.1, Gregorian calendar.
 *  - Greenwich mean sidereal time: Meeus eq. 12.4.
 *  - Mean obliquity: the linear term of Meeus 22.2, `23.4393° − 0.0000004°·D`, ample for display.
 *  - Ascendant: `atan2(cos θ, −(sin θ·cos ε + tan φ·sin ε))`, θ = local sidereal time.
 *    The often-quoted `atan2(−cos θ, …)` returns the descendant, 180° away.
 *  - Lahiri ayanamsa: the same linear model [PlanetaryTransitEngine] uses, so the precession
 *    figure on screen is the one every sidereal position in the app was shifted by.
 *
 * Pure Kotlin over doubles and java.time; no Android types, so it is unit-tested on the JVM.
 * The cast chart remains the source of truth for displayed positions; these values drive the
 * visual sequence and are checked against the chart before any of them is shown as a result.
 */
object ChartMath {

    const val J2000: Double = 2_451_545.0

    val SIGNS: List<String> = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
    )

    /** Every intermediate of Meeus 7.1, so the screen can print the working, not just the answer. */
    data class JulianDayWorking(
        /** Calendar year and month after the January/February shift (Y−1, M+12). */
        val year: Int,
        val month: Int,
        /** Day of the month plus the UT fraction of the day. */
        val day: Double,
        val a: Int,
        val b: Int,
        /** ⌊365.25·(Y + 4716)⌋ */
        val yearTerm: Int,
        /** ⌊30.6001·(M + 1)⌋ */
        val monthTerm: Int,
        val jd: Double,
        /** True when January or February was counted as month 13 or 14 of the previous year. */
        val shifted: Boolean,
    )

    fun julianDayWorking(year: Int, month: Int, dayWithFraction: Double): JulianDayWorking {
        var y = year
        var m = month
        val shifted = m <= 2
        if (shifted) { y -= 1; m += 12 }
        val a = floor(y / 100.0).toInt()
        val b = 2 - a + floor(a / 4.0).toInt()
        val yearTerm = floor(365.25 * (y + 4716)).toInt()
        val monthTerm = floor(30.6001 * (m + 1)).toInt()
        val jd = yearTerm + monthTerm + dayWithFraction + b - 1524.5
        return JulianDayWorking(y, m, dayWithFraction, a, b, yearTerm, monthTerm, jd, shifted)
    }

    fun julianDay(year: Int, month: Int, dayWithFraction: Double): Double =
        julianDayWorking(year, month, dayWithFraction).jd

    /** The UT fraction of the day, folded into the day of the month as Meeus expects. */
    fun dayWithFraction(utc: LocalDateTime): Double =
        utc.dayOfMonth + (utc.hour + utc.minute / 60.0 + utc.second / 3600.0) / 24.0

    fun julianDay(utc: LocalDateTime): Double =
        julianDay(utc.year, utc.monthValue, dayWithFraction(utc))

    fun daysSinceJ2000(jd: Double): Double = jd - J2000

    /** Greenwich mean sidereal time in degrees, Meeus 12.4. */
    fun gmstDeg(jd: Double): Double {
        val d = jd - J2000
        val t = d / 36_525.0
        return norm360(280.46061837 + 360.98564736629 * d + 0.000387933 * t * t - t * t * t / 38_710_000.0)
    }

    /** Local sidereal time: Greenwich sidereal time plus east longitude (west is negative). */
    fun lstDeg(gmstDeg: Double, eastLongitudeDeg: Double): Double = norm360(gmstDeg + eastLongitudeDeg)

    fun obliquityDeg(jd: Double): Double = 23.4393 - 0.0000004 * (jd - J2000)

    /**
     * Tropical ecliptic longitude rising on the eastern horizon.
     *
     * Latitude is held inside the polar circles: beyond them part of the ecliptic never rises and
     * the formula returns noise rather than a cusp, matching [PlanetaryTransitEngine].
     */
    fun ascendantDeg(lstDeg: Double, latitudeDeg: Double, obliquityDeg: Double): Double {
        val theta = Math.toRadians(lstDeg)
        val phi = Math.toRadians(latitudeDeg.coerceIn(-66.0, 66.0))
        val eps = Math.toRadians(obliquityDeg)
        return norm360(Math.toDegrees(atan2(cos(theta), -(sin(theta) * cos(eps) + tan(phi) * sin(eps)))))
    }

    /** Lahiri ayanamsa in degrees: tropical = sidereal + this. About 24.2° in 2026. */
    fun lahiriAyanamsaDeg(jd: Double): Double = 23.85306 + 0.0139552 * (jd - J2000) / 365.25

    fun norm360(deg: Double): Double = ((deg % 360.0) + 360.0) % 360.0

    /** 0 = Aries … 11 = Pisces. */
    fun signIndex(longitude: Double): Int = floor(norm360(longitude) / 30.0).toInt().coerceIn(0, 11)

    fun signOf(longitude: Double): String = SIGNS[signIndex(longitude)]

    fun degreeInSign(longitude: Double): Double = norm360(longitude) - signIndex(longitude) * 30.0

    /** Degrees to the nearer edge of the sign this longitude is in. */
    fun distanceToSignEdge(longitude: Double): Double = degreeInSign(longitude).let { min(it, 30.0 - it) }

    /** Shortest arc between two longitudes, 0..180. */
    fun separation(a: Double, b: Double): Double = abs(norm360(a - b + 180.0) - 180.0)

    /** "25° 56′", degrees and arc-minutes within the sign. */
    fun degreeMinutes(longitude: Double): String {
        val within = degreeInSign(longitude)
        var d = floor(within).toInt()
        var m = floor((within - d) * 60.0 + 1e-9).toInt()
        if (m >= 60) { d += 1; m -= 60 }
        return "$d° ${m.toString().padStart(2, '0')}′"
    }

    /** Fixed decimals, always with a point and an ASCII minus replaced by a true minus. */
    fun fixed(value: Double, places: Int): String =
        String.format(Locale.US, "%.${places}f", value).replace('-', '−')

    /** "28.61°N 77.21°E" */
    fun coordinates(latitude: Double, longitude: Double): String =
        "${fixed(abs(latitude), 2)}°${if (latitude < 0) "S" else "N"} " +
            "${fixed(abs(longitude), 2)}°${if (longitude < 0) "W" else "E"}"
}
