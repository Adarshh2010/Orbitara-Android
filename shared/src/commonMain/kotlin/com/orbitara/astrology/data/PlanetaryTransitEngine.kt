package com.orbitara.astrology.data

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan
import kotlin.concurrent.Volatile
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn

/**
 * Real-time planetary position calculator and transit event detector.
 *
 * Uses simplified Jean Meeus ("Astronomical Algorithms") formulas — accuracy ~1–2°,
 * which is plenty for astrological notification triggers. No external native library
 * needed; pure Kotlin math.
 *
 * Coordinates are tropical ecliptic longitude in degrees [0, 360).
 */
object PlanetaryTransitEngine {

    // ── Data types ────────────────────────────────────────────────────────────

    data class LivePlanet(
        val name: String,
        val symbol: String,
        val longitude: Double,          // 0–360° ecliptic longitude
        val rashiIndex: Int,            // 0=Aries … 11=Pisces
        val rashiName: String,
        val isRetrograde: Boolean,
        val speedDegPerDay: Double      // negative = retrograde
    )

    enum class TransitEventType {
        MOON_NEW, MOON_FULL, MOON_QUARTER,
        PLANET_SIGN_INGRESS,            // planet enters new rashi
        CONJUNCTION,                    // two planets within ORB_DEGREES
        OPPOSITION,                     // 180° ± ORB_DEGREES
        RETROGRADE_STATION,             // planet just turned retrograde
        DIRECT_STATION,                 // planet just turned direct
        NATAL_ASPECT                    // transit planet hits a natal planet
    }

    data class TransitEvent(
        val type: TransitEventType,
        val primaryPlanet: String,
        val secondaryPlanet: String? = null,
        val rashiName: String? = null,
        val affectedNatalHouse: Int? = null,    // from user's natal chart
        val affectedNatalPlanet: String? = null,
        val exactDegree: Double? = null,
        val priority: Int                        // 1 (low) – 10 (rare/high)
    )

    // ── Constants ─────────────────────────────────────────────────────────────

    private const val ORB_CONJUNCTION = 8.0
    private const val ORB_OPPOSITION  = 8.0
    private const val ORB_NATAL       = 6.0

    private val RASHI_NAMES = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces"
    )

    // ── Julian Day ────────────────────────────────────────────────────────────

    /** Julian Day Number from a Unix epoch millisecond timestamp. */
    fun julianDay(epochMs: Long = Clock.System.now().toEpochMilliseconds()): Double {
        return epochMs / 86_400_000.0 + 2_440_587.5
    }

    /**
     * One slow planet's stay in one sign, with the real dates it starts and ends.
     *
     * [enteredOn] and [leavesOn] are null when the boundary lies outside the search span
     * rather than being guessed at. A null is a fact about how far we looked; a fabricated
     * date is a fact about nothing.
     */
    data class SignStay(
        val planet: String,
        val rashiName: String,
        val rashiIndex: Int,
        val enteredOn: LocalDate?,
        val leavesOn: LocalDate?,
        val isRetrograde: Boolean,
        /**
         * True when the planet is moving backwards at [leavesOn], so it is dipping out of the
         * sign and will return, not departing for the next two decades.
         *
         * This is not a detail. Verifying this function against a published ephemeris turned up
         * Jupiter "leaving" Cancer 153 days after entering it — correct, but only because it
         * retrogrades back into Gemini and then returns. Reported flat, that date would tell a
         * reader their Jupiter window closes in November when in practice it reopens, which is
         * the kind of wrong that a reader checks and catches.
         */
        val leavesWhileRetrograde: Boolean = false,
    )

    /**
     * When each named planet entered its current sign, and when it leaves.
     *
     * ## Why this exists
     *
     * The reading is allowed to say "marriage talks go best between August and March" only if
     * something actually computed those months. Before this, the only real dated ranges
     * available to a reading were the Vimshottari dasha boundaries; transits reached the model
     * as bare current signs — "Saturn in Kumbha" — with no dates at all. A model asked to be
     * specific about timing, holding no timing data, invents months. This closes that gap for
     * the two planets whose sign changes actually carry the timing weight in Vedic practice.
     *
     * Restricted to slow movers on purpose. Sampling the Moon this way would be meaningless —
     * it changes sign every two and a half days — and the Sun's ingress dates are fixed
     * enough to be uninteresting. Jupiter and Saturn are the ones a reader is told to wait for.
     *
     * ## Method
     *
     * Coarse forward scan in [stepDays] steps until the sign index changes, then bisect the
     * bracketing interval to under a day. Backwards likewise for the entry date. Bisection is
     * used rather than dividing the remaining arc by the planet's daily speed because these
     * planets station and go retrograde: near a station the speed approaches zero and a linear
     * estimate diverges, while bisection only needs the sign index on either side.
     *
     * Retrograde re-entry is not modelled. A planet that leaves a sign, turns, and dips back
     * in would have several boundaries in the span; this reports the first crossing, which is
     * why the prompt wording says "leaves around" rather than "is out of this sign after".
     *
     * Costs nothing: pure arithmetic over the same series [currentPositions] uses, no network,
     * and typically a few hundred longitude evaluations. Safe on a background dispatcher.
     */
    private var cachedSignStaysDate: LocalDate? = null
    private var cachedSignStays: List<SignStay>? = null

    fun signStays(
        names: List<String> = listOf("Jupiter", "Saturn"),
        atMs: Long = Clock.System.now().toEpochMilliseconds(),
        horizonDays: Int = 1_100,
        lookbackDays: Int = 1_100,
        stepDays: Double = 4.0,
    ): List<SignStay> {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        val cached = cachedSignStays
        if (cachedSignStaysDate == today && cached != null && names == listOf("Jupiter", "Saturn")) {
            return cached
        }
        val nowJd = julianDay(atMs)
        val now = currentPositions(nowJd).associateBy { it.name }

        fun signAt(name: String, jd: Double): Int? =
            currentPositions(jd).firstOrNull { it.name == name }?.rashiIndex

        /** First jd in (from, from + dir*spanDays] where the sign differs, or null. */
        fun findBoundary(name: String, startSign: Int, dir: Int, spanDays: Int): Double? {
            var previous = nowJd
            var travelled = 0.0
            while (travelled < spanDays) {
                val next = nowJd + dir * (travelled + stepDays)
                val sign = signAt(name, next) ?: return null
                if (sign != startSign) {
                    // Bracketed between `previous` and `next`. Bisect to under a day.
                    var lo = previous
                    var hi = next
                    repeat(12) {
                        val mid = (lo + hi) / 2.0
                        val midSign = signAt(name, mid) ?: return null
                        if (midSign == startSign) lo = mid else hi = mid
                    }
                    return hi
                }
                previous = next
                travelled += stepDays
            }
            return null
        }

        fun toDate(jd: Double): LocalDate =
            Instant.fromEpochMilliseconds(((jd - 2_440_587.5) * 86_400_000.0).toLong())
                .toLocalDateTime(TimeZone.UTC)
                .date

        val result = names.mapNotNull { name ->
            val planet = now[name] ?: return@mapNotNull null
            val sign = planet.rashiIndex
            val exitJd = findBoundary(name, sign, +1, horizonDays)
            SignStay(
                planet = name,
                rashiName = planet.rashiName,
                rashiIndex = sign,
                enteredOn = findBoundary(name, sign, -1, lookbackDays)?.let(::toDate),
                leavesOn = exitJd?.let(::toDate),
                isRetrograde = planet.isRetrograde,
                // Direction of travel at the crossing itself, not today's direction. A planet
                // can be direct now and retrograde by the time it reaches the cusp.
                leavesWhileRetrograde = exitJd?.let { jd ->
                    (currentPositions(jd).firstOrNull { it.name == name }?.speedDegPerDay
                        ?: 0.0) < 0.0
                } ?: false,
            )
        }
        if (names == listOf("Jupiter", "Saturn")) {
            cachedSignStays = result
            cachedSignStaysDate = today
        }
        return result
    }

    /** One sign change of a slow planet: the day it enters a sign, and its direction then. */
    data class Ingress(
        val planet: String,
        val rashiIndex: Int,
        val rashiName: String,
        val on: LocalDate,
        val retrograde: Boolean,
    )

    @Volatile private var cachedIngresses: List<Ingress>? = null
    @Volatile private var cachedIngressesDate: LocalDate? = null

    /**
     * Every sign change of Jupiter and Saturn from today to [years] ahead, from the same
     * longitude series as [signStays]: stepped every [stepDays] and each crossing bisected to
     * under a day. This is what lets a reading name a real window years out ("Jupiter enters
     * your 7th house in mid-2031") instead of stopping at the current stay. Cached per day.
     */
    fun ingressesAhead(years: Int = 10, atMs: Long = Clock.System.now().toEpochMilliseconds(), stepDays: Double = 5.0): List<Ingress> {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        cachedIngresses?.let { if (cachedIngressesDate == today && years == 10) return it }
        val startJd = julianDay(atMs)
        val endJd = startJd + years * 365.25
        fun signOf(name: String, jd: Double): Int {
            val lon = toSidereal(tropicalLongitudeOf(name, jd) ?: 0.0, jd)
            return floor(norm360(lon) / 30.0).toInt().coerceIn(0, 11)
        }
        fun toDate(jd: Double): LocalDate =
            Instant.fromEpochMilliseconds(((jd - 2_440_587.5) * 86_400_000.0).toLong())
                .toLocalDateTime(TimeZone.UTC)
                .date
        val out = mutableListOf<Ingress>()
        for (name in listOf("Jupiter", "Saturn")) {
            var prevJd = startJd
            var prevSign = signOf(name, prevJd)
            var jd = startJd + stepDays
            while (jd <= endJd) {
                val sign = signOf(name, jd)
                if (sign != prevSign) {
                    var lo = prevJd
                    var hi = jd
                    repeat(14) {
                        val mid = (lo + hi) / 2.0
                        if (signOf(name, mid) == prevSign) lo = mid else hi = mid
                    }
                    out += Ingress(
                        planet = name,
                        rashiIndex = sign,
                        rashiName = RASHI_NAMES[sign],
                        on = toDate(hi),
                        retrograde = tropicalSpeed(name, hi) < 0.0,
                    )
                    prevSign = sign
                }
                prevJd = jd
                jd += stepDays
            }
        }
        val sorted = out.sortedBy { it.on }
        if (years == 10) {
            cachedIngresses = sorted
            cachedIngressesDate = today
        }
        return sorted
    }

    /**
     * Greenwich mean sidereal time at [jd], in degrees. Meeus, Astronomical Algorithms 12.4.
     *
     * Needed for the ascendant, which is the one chart value that depends on *where* as well as
     * *when*: two people born in the same second in Delhi and London share every planetary
     * longitude and share no houses at all.
     */
    fun gmstDeg(jd: Double): Double {
        val t = T(jd)
        return norm360(
            280.46061837 +
                360.98564736629 * (jd - 2_451_545.0) +
                0.000387933 * t * t -
                t * t * t / 38_710_000.0
        )
    }

    /** Mean obliquity of the ecliptic at [jd], in degrees. Meeus 22.2. */
    fun meanObliquityDeg(jd: Double): Double {
        val t = T(jd)
        return 23.439291111 - 0.0130041667 * t - 1.638889e-7 * t * t + 5.036111e-7 * t * t * t
    }

    /**
     * Sidereal longitude of the ascendant at [jd] for an observer at [latDeg], [lonEastDeg].
     *
     * The rising degree of the ecliptic. Derived rather than fetched because it is pure
     * spherical trigonometry over values already available here, which means a chart can be
     * cast with no network and no API key — see [LocalNatalChart].
     *
     *     tan(Asc) = cos(RAMC) / -(sin(RAMC)·cos(ε) + tan(φ)·sin(ε))
     *
     * evaluated with atan2 so the quadrant is resolved without case analysis. RAMC is the local
     * sidereal time; east longitude is positive, matching the sign convention used by
     * [GeoLocationProvider].
     *
     * Latitude is clamped just inside the polar circles. Beyond them `tan(φ)` runs away and the
     * ascendant is genuinely undefined for part of the year — the ecliptic never crosses the
     * horizon — so a value there would be arithmetic noise rather than a house cusp.
     *
     * Returns a **sidereal** longitude on the same Lahiri ayanamsa as every other placement in
     * this app, so it can be compared with them directly.
     */
    fun ascendantSiderealDeg(jd: Double, latDeg: Double, lonEastDeg: Double): Double {
        val ramc = rad(norm360(gmstDeg(jd) + lonEastDeg))
        val e = rad(meanObliquityDeg(jd))
        val phi = rad(latDeg.coerceIn(-66.0, 66.0))
        val tropical = norm360(
            toDegrees(
                atan2(
                    cos(ramc),
                    -(sin(ramc) * cos(e) + tan(phi) * sin(e))
                )
            )
        )
        return toSidereal(tropical, jd)
    }

    /** Julian centuries since J2000.0 */
    private fun T(jd: Double) = (jd - 2_451_545.0) / 36_525.0

    private fun rad(deg: Double) = toRadians(deg)

    /** Internal so [LocalMoon] shares this engine's angle handling rather than copying it. */
    internal fun norm360(d: Double): Double {
        var v = d % 360.0
        if (v < 0) v += 360.0
        return v
    }

    // ── Planet longitude formulas (Meeus simplified) ──────────────────────────

    /** Sun tropical longitude, ~0.01° accuracy */
    internal fun sunLongitude(jd: Double): Double {
        val D = jd - 2_451_545.0
        val g = norm360(357.529 + 0.98560028 * D)   // mean anomaly
        val q = norm360(280.459 + 0.98564736 * D)   // mean longitude
        return norm360(q + 1.915 * sin(rad(g)) + 0.020 * sin(rad(2 * g)))
    }

    /** Moon tropical longitude, truncated Meeus 47.A periodic series, ecliptic of date.
     * The evection and variation terms are positive; reversing their signs displaces
     * the Moon by several degrees. Independent Horizons fixtures guard that regression.
     */
    internal fun moonLongitude(jd: Double): Double {
        val t = T(jd)
        val t2 = t * t
        val t3 = t2 * t
        val t4 = t3 * t
        val l = norm360(218.3164477 + 481267.88123421 * t - .0015786 * t2 + t3 / 538841 - t4 / 65194000)
        val d = norm360(297.8501921 + 445267.1114034 * t - .0018819 * t2 + t3 / 545868 - t4 / 113065000)
        val m = norm360(357.5291092 + 35999.0502909 * t - .0001536 * t2 + t3 / 24490000)
        val mp = norm360(134.9633964 + 477198.8675055 * t + .0087414 * t2 + t3 / 69699 - t4 / 14712000)
        val f = norm360(93.2720950 + 483202.0175233 * t - .0036539 * t2 - t3 / 3526000 + t4 / 863310000)
        val e = 1 - .002516 * t - .0000074 * t2
        val correction =
            6.288774 * sin(rad(mp)) +
            1.274027 * sin(rad(2 * d - mp)) +
            .658314 * sin(rad(2 * d)) +
            .213618 * sin(rad(2 * mp)) -
            .185116 * e * sin(rad(m)) -
            .114332 * sin(rad(2 * f)) +
            .058793 * sin(rad(2 * d - 2 * mp)) +
            .057066 * e * sin(rad(2 * d - m - mp)) +
            .053322 * sin(rad(2 * d + mp)) +
            .045758 * e * sin(rad(2 * d - m)) -
            .040923 * e * sin(rad(m - mp)) -
            .034720 * sin(rad(d)) -
            .030383 * e * sin(rad(m + mp)) +
            .015327 * sin(rad(2 * d - 2 * f)) -
            .012528 * sin(rad(mp + 2 * f)) +
            .010980 * sin(rad(mp - 2 * f)) +
            .010675 * sin(rad(4 * d - mp)) +
            .010034 * sin(rad(3 * mp)) +
            .008548 * sin(rad(4 * d - 2 * mp)) -
            .007888 * e * sin(rad(2 * d + m - mp))
        return norm360(l + correction)
    }

    /**
     * Moon ecliptic latitude in degrees, truncated Meeus series (~0.1° accuracy).
     *
     * Needed by [LocalMoon] and not by anything here: the Moon's declination, and therefore
     * whether it is above a given observer's horizon and at what angle its lit edge appears,
     * depends on latitude as much as longitude. The Moon strays up to ±5.15° from the
     * ecliptic, which is several times the width of the horizon band that decides a moonrise
     * time, so treating it as ecliptic-bound would put rise and set out by tens of minutes.
     */
    internal fun moonLatitude(jd: Double): Double {
        val D = jd - 2_451_545.0
        val M  = norm360(134.963 + 13.064993 * D)   // Moon mean anomaly
        val F  = norm360(93.272  + 13.229350 * D)   // argument of latitude
        val Ds = norm360(297.85  + 12.190749 * D)   // mean elongation
        return 5.128 * sin(rad(F)) +
            0.2806 * sin(rad(M + F)) +
            0.2777 * sin(rad(M - F)) +
            0.1732 * sin(rad(2 * Ds - F))
    }

    // ── Geocentric planet longitudes (Keplerian, Standish elements) ───────────
    //
    // What was here before, and why it had to go:
    //
    //     private fun planetLongitude(jd, L0, dailyMotion) = norm360(L0 + dailyMotion * D)
    //
    // A mean longitude advancing at a constant rate. Mean motion is monotonic, so the
    // day-over-day difference this engine uses as `speedDegPerDay` was *always* exactly
    // `dailyMotion` — a positive constant. Three consequences, all silent:
    //
    //  1. `isRetrograde` was permanently false for Mercury, Venus, Mars, Jupiter and
    //     Saturn. The field existed, was computed, and could not ever be true.
    //  2. RETROGRADE_STATION and DIRECT_STATION were unreachable code. Their detection
    //     asks whether speed changed sign; it never changed at all. Every bespoke
    //     retrograde notification template in TransitNotificationCopyEngine — including
    //     the Mercury retrograde copy, the single most culturally recognised transit in
    //     astrology — was dead.
    //  3. Sign positions for the slow planets drifted from truth without bound, because a
    //     mean longitude ignores the equation of centre entirely.
    //
    // Retrograde motion is not a correction to a planet's own path; it is a *geocentric*
    // illusion produced by Earth overtaking, or being overtaken by, the planet. No
    // heliocentric-only formula can produce it. So this now solves both orbits and
    // subtracts them:
    //
    //     heliocentric planet  −  heliocentric Earth  =  geocentric vector  →  longitude
    //
    // Elements are the JPL/Standish approximate Keplerian set (Explanatory Supplement to
    // the Astronomical Almanac), valid 1800–2050, which is the standard published source
    // for exactly this purpose. Accuracy is well inside a degree for the inner planets —
    // better than the ~1–3° the old mean-motion code claimed and never achieved — and,
    // crucially, retrograde arcs and stations come out of it for free because they are a
    // real feature of the geometry rather than something bolted on.

    /**
     * Keplerian orbital elements and their per-century rates.
     *
     * Angles in degrees, [a] in AU. Fields follow the published table order so they can be
     * checked against it line by line.
     */
    private data class Orbit(
        val a: Double, val aDot: Double,
        val e: Double, val eDot: Double,
        val inc: Double, val incDot: Double,
        val meanLong: Double, val meanLongDot: Double,
        val longPeri: Double, val longPeriDot: Double,
        val longNode: Double, val longNodeDot: Double,
    )

    private object Orbits {
        val MERCURY = Orbit(
            0.38709927, 0.00000037, 0.20563593, 0.00001906,
            7.00497902, -0.00594749, 252.25032350, 149472.67411175,
            77.45779628, 0.16047689, 48.33076593, -0.12534081
        )
        val VENUS = Orbit(
            0.72333566, 0.00000390, 0.00677672, -0.00004107,
            3.39467605, -0.00078890, 181.97909950, 58517.81538729,
            131.60246718, 0.00268329, 76.67984255, -0.27769418
        )

        /**
         * Earth–Moon barycentre. Present as a subtrahend, not as a body we report:
         * every geocentric longitude below is measured from here.
         */
        val EARTH = Orbit(
            1.00000261, 0.00000562, 0.01671123, -0.00004392,
            -0.00001531, -0.01294668, 100.46457166, 35999.37244981,
            102.93768193, 0.32327364, 0.0, 0.0
        )
        val MARS = Orbit(
            1.52371034, 0.00001847, 0.09339410, 0.00007882,
            1.84969142, -0.00813131, -4.55343205, 19140.30268499,
            -23.94362959, 0.44441088, 49.55953891, -0.29257343
        )
        val JUPITER = Orbit(
            5.20288700, -0.00011607, 0.04838624, -0.00013253,
            1.30439695, -0.00183714, 34.39644051, 3034.74612775,
            14.72847983, 0.21252668, 100.47390909, 0.20469106
        )
        val SATURN = Orbit(
            9.53667594, -0.00125060, 0.05386179, -0.00050991,
            2.48599187, 0.00193609, 49.95424423, 1222.49362201,
            92.59887831, -0.41897216, 113.66242448, -0.28867794
        )
    }

    /** Heliocentric ecliptic rectangular coordinates, in AU. */
    private data class Vec3(val x: Double, val y: Double, val z: Double)

    /**
     * Solve Kepler's equation `E - e·sin E = M` for the eccentric anomaly.
     *
     * Newton-Raphson. Converges in three or four iterations at solar-system
     * eccentricities; the cap and tolerance exist so a pathological input cannot spin
     * here on a background thread that is building a notification.
     */
    private fun eccentricAnomaly(meanAnomalyRad: Double, e: Double): Double {
        var eA = meanAnomalyRad
        repeat(12) {
            val delta = (eA - e * sin(eA) - meanAnomalyRad) / (1.0 - e * cos(eA))
            eA -= delta
            if (abs(delta) < 1e-10) return eA
        }
        return eA
    }

    /** Heliocentric position of [orbit] at Julian day [jd]. */
    private fun heliocentric(orbit: Orbit, jd: Double): Vec3 {
        val t = T(jd)

        val a = orbit.a + orbit.aDot * t
        val e = orbit.e + orbit.eDot * t
        val inc = rad(orbit.inc + orbit.incDot * t)
        val meanLong = orbit.meanLong + orbit.meanLongDot * t
        val longPeri = orbit.longPeri + orbit.longPeriDot * t
        val node = rad(orbit.longNode + orbit.longNodeDot * t)

        // Argument of perihelion, and the mean anomaly wrapped to ±180° before the solver
        // so Newton-Raphson starts near the root rather than a revolution away from it.
        val argPeri = rad(longPeri - toDegrees(node))
        var meanAnomaly = (meanLong - longPeri) % 360.0
        if (meanAnomaly > 180.0) meanAnomaly -= 360.0
        if (meanAnomaly < -180.0) meanAnomaly += 360.0

        val eA = eccentricAnomaly(rad(meanAnomaly), e)

        // Position in the orbital plane, perihelion on the +x axis.
        val xOrb = a * (cos(eA) - e)
        val yOrb = a * kotlin.math.sqrt(1.0 - e * e) * sin(eA)

        val cosArg = cos(argPeri); val sinArg = sin(argPeri)
        val cosNode = cos(node);   val sinNode = sin(node)
        val cosInc = cos(inc);     val sinInc = sin(inc)

        return Vec3(
            x = (cosArg * cosNode - sinArg * sinNode * cosInc) * xOrb +
                (-sinArg * cosNode - cosArg * sinNode * cosInc) * yOrb,
            y = (cosArg * sinNode + sinArg * cosNode * cosInc) * xOrb +
                (-sinArg * sinNode + cosArg * cosNode * cosInc) * yOrb,
            z = (sinArg * sinInc) * xOrb + (cosArg * sinInc) * yOrb,
        )
    }

    /**
     * Approximate geocentric tropical longitude of [orbit], in degrees.
     *
     * This is the quantity astrology actually uses, and the one that goes retrograde.
     */
    private fun geocentricLongitude(orbit: Orbit, jd: Double): Double {
        val planet = heliocentric(orbit, jd)
        val earth = heliocentric(Orbits.EARTH, jd)
        // JPL elements are referred to the J2000 ecliptic. A tropical chart uses the
        // equinox of date, so carry longitude forward with general precession first.
        // Without this, a 2049 chart is displaced by roughly 0.69 degrees before
        // the separate Lahiri conversion is applied. The omitted ecliptic tilt and
        // apparent-place corrections are below this Keplerian model's resolution.
        val t = T(jd)
        val precession = (5029.0966 * t + 1.11113 * t * t - .000006 * t * t * t) / 3600.0
        return norm360(
            toDegrees(kotlin.math.atan2(planet.y - earth.y, planet.x - earth.x)) + precession
        )
    }

    // ── Sidereal conversion ───────────────────────────────────────────────────

    /**
     * Lahiri ayanamsa in degrees — the tropical-to-sidereal offset.
     *
     * Everything above computes tropical longitude, but every *other* source of positions
     * in this app is sidereal: AstrologyApiClient requests Prokerala with `ayanamsa=1`
     * (Lahiri), and the natal chart this engine compares transits against is therefore
     * sidereal too. The offset is currently about 24°, which is four fifths of a sign, so
     * mixing the two frames was not a rounding error:
     *
     *  - Rashi names in notification copy disagreed with the rashi shown on the user's own
     *    chart, roughly four times out of five.
     *  - NATAL_ASPECT used a 6° orb to compare a tropical transit longitude against a
     *    sidereal natal longitude, so it fired on pairs that were nowhere near each other
     *    and stayed silent on the ones that were.
     *
     * Converting here, once, at the boundary where positions are published, keeps a single
     * frame for the whole app. Aspect *separations* are unaffected either way, since a
     * common offset cancels in a difference — which is why the moon-phase code needed no
     * change.
     *
     * J2000 value 23°51'11" with the standard precession rate of ~50.24"/year.
     */
    private fun ayanamsaDeg(jd: Double): Double {
        val yearsSinceJ2000 = (jd - 2_451_545.0) / 365.25
        return 23.85306 + 0.0139552 * yearsSinceJ2000
    }

    /** Tropical longitude to sidereal, on the Lahiri ayanamsa. */
    internal fun toSidereal(tropicalDeg: Double, jd: Double): Double =
        norm360(tropicalDeg - ayanamsaDeg(jd))

    // ── Tropical (Western) access ─────────────────────────────────────────────
    //
    // The paid Western reports ("Your 2027", compatibility) work in the tropical zodiac, the
    // frame every longitude above is computed in before [toSidereal] shifts it. These expose
    // that tropical value directly, from the same series, so the reports never re-derive it.

    /** The seven bodies the Western reports use, in traditional order. */
    val WESTERN_BODIES: List<String> =
        listOf("Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn")

    /** Tropical ecliptic longitude of [name] at [jd], or null for an unknown body. */
    fun tropicalLongitudeOf(name: String, jd: Double): Double? = when (name) {
        "Sun" -> sunLongitude(jd)
        "Moon" -> moonLongitude(jd)
        "Mercury" -> geocentricLongitude(Orbits.MERCURY, jd)
        "Venus" -> geocentricLongitude(Orbits.VENUS, jd)
        "Mars" -> geocentricLongitude(Orbits.MARS, jd)
        "Jupiter" -> geocentricLongitude(Orbits.JUPITER, jd)
        "Saturn" -> geocentricLongitude(Orbits.SATURN, jd)
        else -> null
    }

    /** Tropical longitudes of Sun, Moon, Mercury, Venus, Mars, Jupiter and Saturn at [jd]. */
    fun tropicalLongitudes(jd: Double): Map<String, Double> {
        val out = LinkedHashMap<String, Double>()
        for (name in WESTERN_BODIES) {
            tropicalLongitudeOf(name, jd)?.let { out[name] = it }
        }
        return out
    }

    /**
     * Tropical daily motion of [name] at [jd], in degrees per day; negative = retrograde.
     * Centred difference across one day, as in [currentPositions]. 0 for an unknown body.
     */
    fun tropicalSpeed(name: String, jd: Double): Double {
        val ahead = tropicalLongitudeOf(name, jd + 0.5) ?: return 0.0
        val behind = tropicalLongitudeOf(name, jd - 0.5) ?: return 0.0
        return norm360(ahead - behind + 180.0) - 180.0
    }

    /** Lahiri ayanamsa at [jd], in degrees: tropical = sidereal + this. */
    fun ayanamsaAt(jd: Double): Double = ayanamsaDeg(jd)

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Every planet's position right now, or at [jd].
     *
     * Longitudes are **sidereal** (Lahiri), matching the natal charts this engine's events
     * are compared against and the rashi the user sees on their own chart. See
     * [ayanamsaDeg] for why that matters.
     *
     * Speed is a centred difference across two days rather than a backward difference
     * across one. A backward difference reports the average speed over the day that has
     * already passed, so it detects a station a day late and, near a station where the
     * curve is flattest, can report the wrong sign entirely. Centred on [jd] it is both
     * more accurate and correctly dated — which is the whole point of an engine whose job
     * is to notice a station on the day it happens.
     */
    fun currentPositions(jd: Double = julianDay()): List<LivePlanet> {
        /** Tropical longitude of [name] at [atJd]. The one place bodies are enumerated. */
        fun tropicalLongitude(name: String, atJd: Double): Double = when (name) {
            "Sun" -> sunLongitude(atJd)
            "Moon" -> moonLongitude(atJd)
            "Mercury" -> geocentricLongitude(Orbits.MERCURY, atJd)
            "Venus" -> geocentricLongitude(Orbits.VENUS, atJd)
            "Mars" -> geocentricLongitude(Orbits.MARS, atJd)
            "Jupiter" -> geocentricLongitude(Orbits.JUPITER, atJd)
            "Saturn" -> geocentricLongitude(Orbits.SATURN, atJd)
            else -> 0.0
        }

        fun makePlanet(name: String, symbol: String): LivePlanet {
            val lon = toSidereal(tropicalLongitude(name, jd), jd)

            // Centred difference: (λ(t+½) − λ(t−½)) over one day.
            val ahead = toSidereal(tropicalLongitude(name, jd + 0.5), jd + 0.5)
            val behind = toSidereal(tropicalLongitude(name, jd - 0.5), jd - 0.5)
            // Wrapped through ±180° so a planet crossing 0° Aries does not read as a
            // 359°-per-day retrograde lurch.
            val speed = norm360(ahead - behind + 180.0) - 180.0

            val rashi = floor(lon / 30.0).toInt().coerceIn(0, 11)
            return LivePlanet(
                name = name, symbol = symbol,
                longitude = lon, rashiIndex = rashi,
                rashiName = RASHI_NAMES[rashi],
                // The Sun and Moon are never retrograde as seen from Earth. Guarded
                // explicitly rather than trusted to the arithmetic, because a numerical
                // wobble here would produce the one claim that instantly discredits an
                // astrology app to anyone who knows the subject.
                isRetrograde = speed < 0 && name != "Sun" && name != "Moon",
                speedDegPerDay = speed
            )
        }

        return listOf(
            makePlanet("Sun", "☉"),
            makePlanet("Moon", "☽"),
            makePlanet("Mercury", "☿"),
            makePlanet("Venus", "♀"),
            makePlanet("Mars", "♂"),
            makePlanet("Jupiter", "♃"),
            makePlanet("Saturn", "♄"),
        )
    }

    /** Angular separation between two ecliptic longitudes, unsigned [0, 180]. */
    fun angularSeparation(a: Double, b: Double): Double {
        val d = abs(a - b) % 360.0
        return if (d > 180.0) 360.0 - d else d
    }

    private fun angularSep(a: Double, b: Double): Double = angularSeparation(a, b)

    /**
     * Detect transit events happening RIGHT NOW — for driving notification copy.
     * Pass the user's natal chart to personalise natal-aspect events.
     */
    fun detectEvents(
        natalChart: NatalChartData? = null,
        jd: Double = julianDay()
    ): List<TransitEvent> {
        val events = mutableListOf<TransitEvent>()
        val planets = currentPositions(jd)
        val planetMap = planets.associateBy { it.name }

        val sun  = planetMap["Sun"]  ?: return events
        val moon = planetMap["Moon"] ?: return events

        // ── Moon phase ───────────────────────────────────────────────────────
        val moonSunSep = angularSep(moon.longitude, sun.longitude)
        when {
            moonSunSep < 10.0 -> events += TransitEvent(
                TransitEventType.MOON_NEW, "Moon", "Sun",
                rashiName = moon.rashiName, priority = 9)
            abs(moonSunSep - 180.0) < 10.0 -> events += TransitEvent(
                TransitEventType.MOON_FULL, "Moon", "Sun",
                rashiName = moon.rashiName, priority = 9)
            abs(moonSunSep - 90.0) < 8.0 || abs(moonSunSep - 270.0) < 8.0 ->
                events += TransitEvent(
                    TransitEventType.MOON_QUARTER, "Moon", "Sun",
                    rashiName = moon.rashiName, priority = 6)
        }

        // ── Planetary conjunctions ───────────────────────────────────────────
        val outer = listOf("Mercury","Venus","Mars","Jupiter","Saturn")
        for (i in outer.indices) {
            for (j in i + 1 until outer.size) {
                val a = planetMap[outer[i]] ?: continue
                val b = planetMap[outer[j]] ?: continue
                val sep = angularSep(a.longitude, b.longitude)
                if (sep <= ORB_CONJUNCTION) {
                    val priority = when {
                        "Jupiter" in listOf(a.name, b.name) || "Saturn" in listOf(a.name, b.name) -> 8
                        "Mars" in listOf(a.name, b.name) -> 7
                        else -> 6
                    }
                    events += TransitEvent(
                        TransitEventType.CONJUNCTION, a.name, b.name,
                        rashiName = a.rashiName, exactDegree = sep, priority = priority)
                }
                if (abs(sep - 180.0) <= ORB_OPPOSITION) {
                    events += TransitEvent(
                        TransitEventType.OPPOSITION, a.name, b.name,
                        exactDegree = sep, priority = 7)
                }
            }
        }

        // ── Retrograde / Direct stations (speed crossed zero in last 24 hrs) ─
        val jdY = jd - 1.0
        val yesterdayMap = currentPositions(jdY).associateBy { it.name }
        for (p in planets) {
            val y = yesterdayMap[p.name] ?: continue
            if (y.speedDegPerDay > 0 && p.speedDegPerDay < 0) {
                events += TransitEvent(TransitEventType.RETROGRADE_STATION,
                    p.name, rashiName = p.rashiName,
                    priority = if (p.name == "Mercury") 10 else 8)
            }
            if (y.speedDegPerDay < 0 && p.speedDegPerDay > 0) {
                events += TransitEvent(TransitEventType.DIRECT_STATION,
                    p.name, rashiName = p.rashiName,
                    priority = if (p.name == "Mercury") 9 else 7)
            }
        }

        // ── Transit conjunctions to natal planets ────────────────────────────
        if (natalChart != null) {
            for (transit in planets) {
                for (natal in natalChart.planets) {
                    val sep = angularSep(transit.longitude, natal.longitude)
                    if (sep <= ORB_NATAL && transit.name != natal.name) {
                        events += TransitEvent(
                            TransitEventType.NATAL_ASPECT,
                            primaryPlanet = transit.name,
                            secondaryPlanet = natal.name,
                            affectedNatalHouse = natal.house,
                            affectedNatalPlanet = natal.name,
                            exactDegree = sep,
                            priority = when (natal.name) {
                                "Sun", "Moon", "Ascendant" -> 8
                                "Jupiter", "Saturn" -> 7
                                else -> 5
                            }
                        )
                    }
                }
            }
        }

        return events.sortedByDescending { it.priority }
    }

    /**
     * Position through the lunation as a percentage (0 = new, 50 = full, 100 = back to new).
     *
     * This is elongation scaled, not illuminated fraction — at 25% the Moon is at first
     * quarter and is 50% *lit*. Kept as-is because its callers use it as a cycle position, and
     * [LocalMoon.LocalMoonSky.illuminatedPercent] is the quantity to show a user.
     */
    fun moonPhasePercent(jd: Double = julianDay()): Float =
        (LocalMoon.elongationDeg(jd) / 3.6).toFloat()

    /**
     * Human readable moon phase name.
     *
     * Delegates to [LocalMoon] so the widget, the push notifications and the Home card cannot
     * name different phases on the same day, which they could when each carried its own
     * thresholds and its own idea of the lunar cycle.
     */
    fun moonPhaseName(jd: Double = julianDay()): String =
        LocalMoon.phaseNameFor(LocalMoon.elongationDeg(jd))
}
