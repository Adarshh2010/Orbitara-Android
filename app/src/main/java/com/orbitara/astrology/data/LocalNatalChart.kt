package com.orbitara.astrology.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.math.floor

/**
 * Casts a real natal chart on the device, with no network and no API key.
 *
 * ## Why this exists
 *
 * It replaces a fabricated chart. When the ephemeris service could not be reached, the previous
 * fallback returned `NatalChartResult.Success` carrying seven hardcoded placements — Sun in Leo,
 * Moon in Cancer, Leo rising — for every user, with no longitudes at all. On screen that is not
 * a degraded chart, it is somebody else's chart presented as yours: a reader whose profile header
 * correctly said "Pisces Sun" was shown a wheel claiming Leo, and because each placement carried
 * `longitude = 0.0` by default, all seven bodies plotted at the same angle and the wheel's
 * conjunction-stacking spread them down one radius as a diagonal line of dots.
 *
 * The fallback was also `BuildConfig.DEBUG`-gated, which sounds prudent and is not: it meant the
 * failure it papered over was invisible during development and unhandled in release.
 *
 * ## Why a local cast is the right fallback rather than an error
 *
 * Nothing about a natal chart requires a server. The positions are a function of one instant and
 * one place, and [PlanetaryTransitEngine] already computes sidereal longitudes for the classical
 * seven plus the ayanamsa — the same series whose sign-ingress dates were checked against a
 * published Lahiri ephemeris and agreed to within a few days. The ascendant is spherical
 * trigonometry over the sidereal time. So the honest fallback is not "we cannot show your chart",
 * it is the chart, computed here.
 *
 * ## What it deliberately does not include
 *
 * Nakshatra and its lord, and the outer planets, are left blank rather than approximated. The
 * prompt layer forbids the reading from naming a nakshatra that is not present verbatim, so an
 * absent field degrades a reading; a wrong one corrupts it. Rahu and Ketu are included, being the
 * mean lunar node and its opposite, which is well-defined arithmetic.
 *
 * Houses are whole-sign from the ascendant, matching [AstrologyApiClient]'s convention for
 * API-sourced charts so a house number means the same thing whichever path produced it.
 */
object LocalNatalChart {

    /** The classical seven, with the glyphs the rest of the app already uses. */
    private val BODIES = listOf(
        "Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn",
    )

    private val RASHI = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
    )

    /** Sign rulers, so `rasiLord` is populated for the prompt and the chart sheet. */
    private val RASHI_LORD = listOf(
        "Mars", "Venus", "Mercury", "Moon", "Sun", "Mercury",
        "Venus", "Mars", "Jupiter", "Saturn", "Saturn", "Jupiter",
    )

    internal fun signRuler(rashi: Int): String = RASHI_LORD[rashi - 1]

    /**
     * Cast the chart for a birth moment, or null if the moment cannot be resolved.
     *
     * @param birthDate calendar date of birth.
     * @param birthTime24 local wall-clock time as `HH:mm`.
     * @param utcOffset the offset in force at the birth instant at the birth place — not
     *   today's offset for that zone. An hour of error moves the ascendant about 15 degrees,
     *   which is half a sign, so this is the input the whole chart's house structure rests on.
     * @param latitude birth latitude, north positive.
     * @param longitude birth longitude, east positive.
     */
    fun cast(
        birthDate: LocalDate,
        birthTime24: String,
        utcOffset: ZoneOffset,
        latitude: Double,
        longitude: Double,
    ): NatalChartData? {
        val localTime = runCatching { LocalTime.parse(birthTime24) }.getOrNull() ?: return null
        val instant = LocalDateTime.of(birthDate, localTime).toInstant(utcOffset)
        val jd = PlanetaryTransitEngine.julianDay(instant.toEpochMilli())

        val positions = runCatching { PlanetaryTransitEngine.currentPositions(jd) }
            .getOrNull()
            ?.associateBy { it.name }
            ?: return null

        val ascendant = runCatching {
            PlanetaryTransitEngine.ascendantSiderealDeg(jd, latitude, longitude)
        }.getOrNull() ?: return null

        val ascSign = signIndex(ascendant)

        fun place(name: String, longitudeDeg: Double, retrograde: Boolean, id: Int): PlanetPosition {
            val sign = signIndex(longitudeDeg)
            return PlanetPosition(
                id = id,
                name = name,
                longitude = longitudeDeg,
                isRetrograde = retrograde,
                rasiName = RASHI[sign],
                rasiLord = signRuler(sign + 1),
                // Blank on purpose. See the class KDoc: an absent nakshatra degrades a
                // reading, an invented one corrupts it.
                nakshatraName = "",
                nakshatraLord = "",
                // Degrees within the sign, formatted exactly as the API path formats it
                // (Locale.US, two decimals) so both sources print identically.
                degree = String.format(java.util.Locale.US, "%.2f°", longitudeDeg - sign * 30.0),
                house = ((sign - ascSign + 12) % 12) + 1,
            )
        }

        val planets = mutableListOf<PlanetPosition>()

        // The ascendant first, as a body in the list. Every consumer — the wheel, the poster,
        // the Vedic grid — resolves orientation by looking for a placement named "Ascendant"
        // and reading its longitude, so it has to be here and it has to carry a real one.
        planets += PlanetPosition(
            id = 100,
            name = "Ascendant",
            longitude = ascendant,
            isRetrograde = false,
            rasiName = RASHI[ascSign],
            rasiLord = signRuler(ascSign + 1),
            degree = String.format(java.util.Locale.US, "%.2f°", ascendant - ascSign * 30.0),
            house = 1,
        )

        BODIES.forEachIndexed { index, name ->
            val body = positions[name] ?: return@forEachIndexed
            planets += place(name, body.longitude, body.isRetrograde, index)
        }

        // Rahu and Ketu: the mean ascending node and the point opposite it. Always retrograde
        // by convention, which is a real property of the mean node's motion rather than a
        // display quirk.
        val rahu = meanNodeSidereal(jd)
        planets += place("Rahu", rahu, true, 7).copy(id = 7)
        planets += place("Ketu", norm360(rahu + 180.0), true, 8).copy(id = 8)

        return NatalChartData(
            planets = planets,
            moonSign = planets.firstOrNull { it.name == "Moon" }?.rasiName.orEmpty(),
            ascendant = RASHI[ascSign],
            sunSign = planets.firstOrNull { it.name == "Sun" }?.rasiName.orEmpty(),
            calculation = ChartCalculation.local(),
        )
    }

    /**
     * Sidereal longitude of the mean lunar ascending node. Meeus 47.7, converted to the same
     * Lahiri ayanamsa as everything else.
     *
     * The *mean* node rather than the true node, deliberately: Vedic practice uses the mean
     * node, and the two differ by up to about 1.5 degrees.
     */
    private fun meanNodeSidereal(jd: Double): Double {
        val t = (jd - 2_451_545.0) / 36_525.0
        val tropical = norm360(
            125.0445479 - 1934.1362891 * t + 0.0020754 * t * t +
                t * t * t / 467_441.0 - t * t * t * t / 60_616_000.0
        )
        return PlanetaryTransitEngine.toSidereal(tropical, jd)
    }

    /**
     * Cast the chart directly from a UserProfile with reliable fallbacks.
     */
    /**
     * The reader's chart from their own birth details, or an empty chart when those details
     * are incomplete. It used to fill gaps with 1 January 1998 in London, which drew a
     * stranger's chart and labelled it theirs; an empty chart lets each screen say what is
     * missing instead.
     */
    suspend fun castForProfile(userProfile: UserProfile): NatalChartData {
        val birthYear = userProfile.birthYear.trim().toIntOrNull() ?: return NatalChartData()
        val birthDate = runCatching {
            LocalDate.of(birthYear, userProfile.birthMonth, userProfile.birthDay)
        }.getOrNull() ?: return NatalChartData()
        if (userProfile.birthPlace.isBlank()) return NatalChartData()

        val birthTime = parseBirthTimeTo24Hour(userProfile.birthTime) ?: "12:00"
        val birthLocal = runCatching { LocalDateTime.of(birthDate, LocalTime.parse(birthTime)) }.getOrNull()
            ?: return NatalChartData()
        val geo = runCatching { GeoLocationProvider.getCoordinates(userProfile.birthPlace, birthLocal) }.getOrNull()
            ?: return NatalChartData()
        val offset = runCatching { ZoneOffset.of(geo.timezoneOffset) }.getOrNull() ?: return NatalChartData()
        return cast(birthDate, birthTime, offset, geo.latitude, geo.longitude) ?: NatalChartData()
    }

    private fun signIndex(longitudeDeg: Double): Int =
        floor(norm360(longitudeDeg) / 30.0).toInt().coerceIn(0, 11)

    private fun norm360(deg: Double): Double = ((deg % 360.0) + 360.0) % 360.0
}
