package com.orbitara.astrology.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/**
 * The Moon as it is actually seen from one place on Earth at one moment.
 *
 * ## What genuinely differs by location, and what does not
 *
 * This distinction is the whole point of the file, and getting it wrong in either direction
 * produces a dishonest app.
 *
 * **The same for everyone**, to well under a percent: the illuminated fraction. Phase is set
 * by the Sun–Earth–Moon geometry, so at a given *instant* a viewer in Mumbai and a viewer in
 * London see the same 43%-lit Moon. Rendering a different percentage per country would be
 * inventing data.
 *
 * **Genuinely different**, and previously not modelled at all:
 *
 * - **The local date and time.** The instant matters, and "today" is not the same interval in
 *   IST and BST. See [ObserverLocation] and `AstrologyApiClient.currentSkyPositions` for the
 *   companion fix, because the old code took a device wall clock and stamped it with the
 *   *birth place's* UTC offset — a mismatch of hours for anyone who had moved country.
 * - **Whether the Moon is even up.** [altitudeDeg] and [isUpNow].
 * - **Moonrise and moonset.** These swing by hours with latitude and longitude, and at high
 *   latitudes the Moon can fail to rise or set on a given day at all — which is why
 *   [moonrise] and [moonset] are nullable rather than defaulted.
 * - **The orientation of the lit edge.** This is the difference a user in India would
 *   actually notice against a UK screenshot: near the equator a crescent lies on its back
 *   like a bowl, at UK latitudes it stands up like a D, and south of the equator it mirrors
 *   entirely. [brightLimbTiltDeg] is that angle, measured for this observer.
 *
 * One implementation, because there were three. The backend `/moon-phase` handler, an
 * `AstronomicalMoonCalculator` in the Home card, and [PlanetaryTransitEngine]'s own
 * `moonPhaseName` each computed phase differently and could disagree on the same day — so the
 * Home card, the widget and the push notification could name three different phases. The
 * first two also stepped a *mean* synodic cycle from a fixed epoch, and real new moons wander
 * up to about fourteen hours either side of the mean, which is enough to name the wrong phase
 * near a boundary. This computes the true elongation from the ephemeris instead.
 */
data class LocalMoonSky(
    /** The observer's own calendar date, not UTC's. */
    val localDate: LocalDate,
    val zoneId: String,
    /** Human label for where this was computed, e.g. "Kolkata". Blank when unknown. */
    val placeLabel: String,
    val latitude: Double,
    val longitude: Double,
    /** 0–100, rounded. The same for every observer at this instant. */
    val illuminatedPercent: Int,
    /** 0.0 at new, 1.0 at full. */
    val illuminatedFraction: Double,
    /** Moon's angular distance ahead of the Sun, 0–360°. Sets the phase and its direction. */
    val elongationDeg: Double,
    val isWaxing: Boolean,
    val ageDays: Double,
    val phaseName: String,
    /** Degrees above the observer's horizon right now; negative when below it. */
    val altitudeDeg: Double,
    val isUpNow: Boolean,
    /**
     * Apparent rotation of the lit edge for this observer, in degrees.
     *
     * The position angle of the bright limb measured from celestial north, minus the
     * parallactic angle, which is what converts "north" into "up as this person is standing".
     * 0° points the lit side at the observer's zenith; ±90° puts it left or right.
     */
    val brightLimbTiltDeg: Double,
    /** Null when the Moon does not cross the horizon in that direction on this local day. */
    val moonrise: LocalTime?,
    val moonset: LocalTime?,
    /** Sidereal (Lahiri) rashi the Moon occupies, matching the rest of the app. */
    val moonRashi: String,
    /**
     * Western (tropical) sign the Moon is in, in English — what a reader in the US, UK or
     * Australia means by "the Moon is in Scorpio". Home shows this one.
     */
    val moonSignWestern: String = "",
)

object LocalMoon {

    private val WESTERN_SIGNS = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
    )

    private const val SYNODIC_MONTH = 29.530588853

    /**
     * Standard altitude of the Moon's centre at rise and set.
     *
     * Not zero: the Moon's own semidiameter lifts its upper limb over the horizon before its
     * centre gets there, and atmospheric refraction lifts the whole disc further. Meeus's
     * value for the Moon is +0.125°.
     */
    private const val MOON_HORIZON_DEG = 0.125

    /** Sampling interval for the rise/set scan. */
    private const val SCAN_STEP_MINUTES = 10L

    fun at(
        latitude: Double,
        longitude: Double,
        zone: ZoneId = ZoneId.systemDefault(),
        instant: Instant = Instant.now(),
        placeLabel: String = "",
    ): LocalMoonSky {
        // Clamped off the poles, where the parallactic angle's tan(latitude) diverges. A
        // fraction of a degree of observer latitude is immaterial to anything here.
        val lat = latitude.coerceIn(-89.5, 89.5)
        val jd = PlanetaryTransitEngine.julianDay(instant.toEpochMilli())

        val sunLon = PlanetaryTransitEngine.sunLongitude(jd)
        val moonLon = PlanetaryTransitEngine.moonLongitude(jd)
        val elongation = PlanetaryTransitEngine.norm360(moonLon - sunLon)

        // k = (1 − cos ψ) / 2, the illuminated fraction for elongation ψ. Exact at the
        // quarters and the syzygies; the Moon's few degrees of ecliptic latitude change it by
        // far less than the rounding to a whole percent.
        val fraction = ((1.0 - cos(Math.toRadians(elongation))) / 2.0).coerceIn(0.0, 1.0)

        val obliquity = obliquityDeg(jd)
        val moonEq = toEquatorial(moonLon, PlanetaryTransitEngine.moonLatitude(jd), obliquity)
        val sunEq = toEquatorial(sunLon, 0.0, obliquity)

        val altitude = altitudeDeg(moonEq, lat, longitude, jd)
        val localDate = ZonedDateTime.ofInstant(instant, zone).toLocalDate()
        val (rise, set) = riseAndSet(localDate, zone, lat, longitude)

        val rashiIndex = floor(siderealMoonLongitude(moonLon, jd) / 30.0).toInt().coerceIn(0, 11)

        return LocalMoonSky(
            localDate = localDate,
            zoneId = zone.id,
            placeLabel = placeLabel,
            latitude = latitude,
            longitude = longitude,
            illuminatedPercent = Math.round(fraction * 100.0).toInt().coerceIn(0, 100),
            illuminatedFraction = fraction,
            elongationDeg = elongation,
            isWaxing = elongation < 180.0,
            ageDays = Math.round(elongation / 360.0 * SYNODIC_MONTH * 10.0) / 10.0,
            phaseName = phaseNameFor(elongation),
            altitudeDeg = altitude,
            isUpNow = altitude > MOON_HORIZON_DEG,
            brightLimbTiltDeg = brightLimbTilt(sunEq, moonEq, lat, longitude, jd),
            moonrise = rise,
            moonset = set,
            moonRashi = RASHI_NAMES[rashiIndex],
            moonSignWestern = WESTERN_SIGNS[floor(moonLon / 30.0).toInt().coerceIn(0, 11)],
        )
    }

    /**
     * The eight conventional phases, from the true elongation.
     *
     * The quarters get a 22.5° window each, matching the widths
     * [PlanetaryTransitEngine.moonPhaseName] already used, so rerouting that function through
     * here changed no notification copy — it only made it agree with the Home card.
     */
    fun phaseNameFor(elongationDeg: Double): String = when {
        elongationDeg < 11.25 -> "New Moon"
        elongationDeg < 78.75 -> "Waxing Crescent"
        elongationDeg < 101.25 -> "First Quarter"
        elongationDeg < 168.75 -> "Waxing Gibbous"
        elongationDeg < 191.25 -> "Full Moon"
        elongationDeg < 258.75 -> "Waning Gibbous"
        elongationDeg < 281.25 -> "Last Quarter"
        elongationDeg < 348.75 -> "Waning Crescent"
        else -> "New Moon"
    }

    /** Moon's elongation from the Sun in degrees — the one definition of phase in the app. */
    fun elongationDeg(jd: Double = PlanetaryTransitEngine.julianDay()): Double =
        PlanetaryTransitEngine.norm360(
            PlanetaryTransitEngine.moonLongitude(jd) - PlanetaryTransitEngine.sunLongitude(jd)
        )

    // ── Coordinate machinery ──────────────────────────────────────────────────

    private data class Equatorial(val raDeg: Double, val decDeg: Double)

    /** Mean obliquity of the ecliptic, Laskar's series truncated to the cubic term. */
    private fun obliquityDeg(jd: Double): Double {
        val t = (jd - 2_451_545.0) / 36_525.0
        return 23.439291 - 0.0130042 * t - 1.64e-7 * t * t + 5.04e-7 * t * t * t
    }

    private fun toEquatorial(lonDeg: Double, latDeg: Double, obliquityDeg: Double): Equatorial {
        val l = Math.toRadians(lonDeg)
        val b = Math.toRadians(latDeg)
        val e = Math.toRadians(obliquityDeg)
        val ra = atan2(sin(l) * cos(e) - tan(b) * sin(e), cos(l))
        val dec = asin(sin(b) * cos(e) + cos(b) * sin(e) * sin(l))
        return Equatorial(
            PlanetaryTransitEngine.norm360(Math.toDegrees(ra)),
            Math.toDegrees(dec),
        )
    }

    /** Greenwich mean sidereal time in degrees. */
    private fun gmstDeg(jd: Double): Double {
        val d = jd - 2_451_545.0
        val t = d / 36_525.0
        return PlanetaryTransitEngine.norm360(
            280.46061837 + 360.98564736629 * d + 0.000387933 * t * t - t * t * t / 38_710_000.0
        )
    }

    /** Local hour angle of [eq] in degrees, east longitude positive. */
    private fun hourAngleDeg(eq: Equatorial, longitudeDeg: Double, jd: Double): Double =
        PlanetaryTransitEngine.norm360(gmstDeg(jd) + longitudeDeg - eq.raDeg)

    private fun altitudeDeg(
        eq: Equatorial,
        latitudeDeg: Double,
        longitudeDeg: Double,
        jd: Double,
    ): Double {
        val h = Math.toRadians(hourAngleDeg(eq, longitudeDeg, jd))
        val phi = Math.toRadians(latitudeDeg)
        val dec = Math.toRadians(eq.decDeg)
        return Math.toDegrees(asin(sin(phi) * sin(dec) + cos(phi) * cos(dec) * cos(h)))
    }

    /**
     * Apparent tilt of the lit edge, in degrees, for this observer.
     *
     * Two angles, and the second is the one that makes it local. The position angle of the
     * bright limb χ is measured from celestial north, which is an Earth-wide quantity. The
     * parallactic angle q is the angle between celestial north and the observer's own
     * vertical, and it depends on their latitude and the Moon's hour angle. χ − q is therefore
     * the rotation as that person, standing where they are, actually sees it — which is why a
     * crescent lies on its back in Mumbai, stands upright in London, and appears mirrored in
     * Sydney.
     */
    private fun brightLimbTilt(
        sun: Equatorial,
        moon: Equatorial,
        latitudeDeg: Double,
        longitudeDeg: Double,
        jd: Double,
    ): Double {
        val dRa = Math.toRadians(sun.raDeg - moon.raDeg)
        val decSun = Math.toRadians(sun.decDeg)
        val decMoon = Math.toRadians(moon.decDeg)
        val chi = atan2(
            cos(decSun) * sin(dRa),
            sin(decSun) * cos(decMoon) - cos(decSun) * sin(decMoon) * cos(dRa),
        )

        val h = Math.toRadians(hourAngleDeg(moon, longitudeDeg, jd))
        val phi = Math.toRadians(latitudeDeg)
        val q = atan2(sin(h), tan(phi) * cos(decMoon) - sin(decMoon) * cos(h))

        return normSigned180(Math.toDegrees(chi - q))
    }

    /**
     * Moonrise and moonset within the observer's own local day.
     *
     * Found by scanning altitude across the day and interpolating the horizon crossings,
     * rather than by the closed-form iterative method. The scan is 145 cheap evaluations and
     * it is honest about the cases the closed form has to special-case anyway: at high
     * latitudes the Moon genuinely may not rise, or not set, on a given date, and because the
     * lunar day runs about 24h50m there are dates with no moonrise even in London. Those come
     * back as null instead of a fabricated time.
     */
    private fun riseAndSet(
        localDate: LocalDate,
        zone: ZoneId,
        latitudeDeg: Double,
        longitudeDeg: Double,
    ): Pair<LocalTime?, LocalTime?> {
        val startOfDay = ZonedDateTime.of(localDate, LocalTime.MIDNIGHT, zone)
        var rise: LocalTime? = null
        var set: LocalTime? = null

        fun altitudeAt(minutes: Long): Double {
            val moment = startOfDay.plusMinutes(minutes)
            val jd = PlanetaryTransitEngine.julianDay(moment.toInstant().toEpochMilli())
            val eq = toEquatorial(
                PlanetaryTransitEngine.moonLongitude(jd),
                PlanetaryTransitEngine.moonLatitude(jd),
                obliquityDeg(jd),
            )
            return altitudeDeg(eq, latitudeDeg, longitudeDeg, jd) - MOON_HORIZON_DEG
        }

        var previousMinute = 0L
        var previous = altitudeAt(0L)
        var minute = SCAN_STEP_MINUTES
        val totalMinutes = java.time.Duration.between(startOfDay, startOfDay.plusDays(1)).toMinutes()
        while (minute <= totalMinutes) {
            val current = altitudeAt(minute)
            if (previous != current && (previous < 0) != (current < 0)) {
                // Linear interpolation is ample: across ten minutes the Moon's altitude is
                // near enough straight, and the residual is seconds.
                val crossing = previousMinute + (minute - previousMinute) *
                    (-previous / (current - previous))
                val time = startOfDay.plusMinutes(Math.round(crossing)).toLocalTime()
                if (current > 0) {
                    if (rise == null) rise = time
                } else {
                    if (set == null) set = time
                }
            }
            previousMinute = minute
            previous = current
            minute += SCAN_STEP_MINUTES
        }
        return rise to set
    }

    /** Lahiri sidereal longitude, matching the ayanamsa the rest of the app requests. */
    private fun siderealMoonLongitude(tropicalDeg: Double, jd: Double): Double {
        val yearsSinceJ2000 = (jd - 2_451_545.0) / 365.25
        val ayanamsa = 23.85306 + 0.0139552 * yearsSinceJ2000
        return PlanetaryTransitEngine.norm360(tropicalDeg - ayanamsa)
    }

    private fun normSigned180(deg: Double): Double {
        var v = PlanetaryTransitEngine.norm360(deg)
        if (v > 180.0) v -= 360.0
        return if (abs(v) < 1e-9) 0.0 else v
    }

    private val RASHI_NAMES = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
    )
}
