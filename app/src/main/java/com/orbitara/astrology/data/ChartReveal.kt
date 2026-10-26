package com.orbitara.astrology.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Which zodiac the reveal resolves into.
 *
 * The chart is cast sidereal (Lahiri). The Big Three, the daily horoscope and the reports speak
 * the tropical zodiac (see [com.orbitara.astrology.data.reports.NatalSigns.SYSTEM_WESTERN]), and
 * the app's readers are Western, so onboarding resolves in [Western]: the main math path is
 * JD → GMST → LST → ASC → sign with no precession step. [Vedic] adds the precession beat to the
 * film and shows the Sanskrit rashi name beside the English one.
 */
enum class ZodiacFrame { Western, Vedic }

/** The three placements the reveal resolves, in the order they are read. */
enum class RevealPoint(val label: String, val chartName: String) {
    Rising("Rising", "Ascendant"),
    Moon("Moon", "Moon"),
    Sun("Sun", "Sun"),
}

/**
 * One resolved placement. [longitude] is in the reveal's frame; [westernSign] and [vedicSign]
 * are both carried so the screen can say so honestly when the two zodiacs disagree.
 */
data class RevealPlacement(
    val point: RevealPoint,
    val longitude: Double,
    val westernSign: String?,
    val vedicSign: String?,
) {
    val sign: String get() = ChartMath.signOf(longitude)
    val signIndex: Int get() = ChartMath.signIndex(longitude)
    val degreeLabel: String get() = ChartMath.degreeMinutes(longitude)
}

/**
 * Everything the reveal prints, derived from the real birth inputs and the cast chart.
 *
 * Fields are null until the value genuinely exists: coordinates arrive with the geocode, positions
 * with the cast. The film reads these and says less when one is missing; it never fills a gap.
 */
data class ChartRevealFacts(
    val frame: ZodiacFrame,
    val knownTime: Boolean,
    val birthDate: LocalDate?,
    /** The birth date in the reader's locale: "14 Mar 1996" (UK), "Mar 14, 1996" (US). */
    val dateLabel: String,
    /** "06:42" or "6:42 AM" per the device's clock setting; null when the time is unknown. */
    val timeLabel: String?,
    val placeLabel: String,
    val placeShort: String,
    val latitude: Double?,
    val longitude: Double?,
    val utcOffset: String?,
    /** The birth instant in UT (local noon when the time is unknown). */
    val utc: LocalDateTime?,
    val julian: ChartMath.JulianDayWorking?,
    val gmst: Double?,
    val lst: Double?,
    val obliquity: Double?,
    /** Tropical ascendant from the arithmetic above. */
    val ascendantComputed: Double?,
    /** Tropical ascendant the screen shows: the chart's when present, otherwise the arithmetic. */
    val ascendantTropical: Double?,
    /** False when chart and formula differ by more than a degree; the formula is then not shown. */
    val ascendantFormulaAgrees: Boolean,
    /** Lahiri ayanamsa in degrees, as applied to this chart (tropical = sidereal + this). */
    val ayanamsa: Double?,
    val rising: RevealPlacement?,
    val moon: RevealPlacement?,
    val sun: RevealPlacement?,
) {
    val hasCoordinates: Boolean get() = latitude != null && longitude != null && utcOffset != null
    val hasPositions: Boolean get() = sun != null || moon != null
    val jd: Double? get() = julian?.jd
    val daysFromJ2000: Double? get() = julian?.jd?.let { ChartMath.daysSinceJ2000(it) }

    val coordinatesLabel: String?
        get() = if (latitude != null && longitude != null) ChartMath.coordinates(latitude, longitude) else null

    /** "14 Mar 1996 · 06:42 · 28.61°N 77.21°E" — the one line the reveal begins and ends on. */
    val inputsLine: String
        get() = listOf(dateLabel, timeLabel ?: "time unknown", coordinatesLabel ?: placeShort)
            .filter { it.isNotBlank() }
            .joinToString("  ·  ")

    /** The longitude the ring is turned by, so the ascendant sits on the eastern horizon. */
    val ringRotation: Double get() = rising?.longitude ?: 0.0

    fun placement(point: RevealPoint): RevealPlacement? = when (point) {
        RevealPoint.Rising -> rising
        RevealPoint.Moon -> moon
        RevealPoint.Sun -> sun
    }
}

object ChartReveal {

    fun dateLabel(date: LocalDate, locale: Locale): String =
        date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

    /** A resolved "HH:mm" birth time in the device's 12- or 24-hour convention. */
    fun timeLabel(time24: String, locale: Locale, use24Hour: Boolean): String {
        val t = runCatching { LocalTime.parse(time24) }.getOrNull() ?: return time24
        return t.format(if (use24Hour) DateTimeFormatter.ofPattern("HH:mm", locale) else DateTimeFormatter.ofPattern("h:mm a", locale))
    }

    /** The birth wall-clock moment the chart is cast from: noon when the time is unknown. */
    fun birthLocal(profile: UserProfile): LocalDateTime? {
        val date = profile.birthDateOrNull() ?: return null
        val time = parseBirthTimeTo24Hour(profile.birthTime) ?: "12:00"
        return runCatching { LocalDateTime.of(date, LocalTime.parse(time)) }.getOrNull()
    }

    private fun offsetOrNull(offset: String?): ZoneOffset? =
        offset?.let { runCatching { ZoneOffset.of(it) }.getOrNull() }

    /**
     * Builds the facts from what is known so far.
     *
     * [latitude], [longitude] and [utcOffset] come from the cast chart's own record when present,
     * otherwise from the geocode the cast has already resolved. [chart] is the raw sidereal chart,
     * or null while positions are still being calculated.
     */
    fun facts(
        profile: UserProfile,
        latitude: Double?,
        longitude: Double?,
        utcOffset: String?,
        chart: NatalChartData?,
        frame: ZodiacFrame = ZodiacFrame.Western,
        locale: Locale = Locale.UK,
        use24Hour: Boolean = true,
    ): ChartRevealFacts {
        val knownTime = !profile.hasUnknownBirthTime()
        val date: LocalDate? = profile.birthDateOrNull()
        val local = birthLocal(profile)
        val calc = chart?.calculation
        val lat = calc?.birthLatitude?.takeIf { it.isFinite() } ?: latitude?.takeIf { it.isFinite() }
        val lon = calc?.birthLongitude?.takeIf { it.isFinite() } ?: longitude?.takeIf { it.isFinite() }
        val offset = calc?.birthUtcOffset?.takeIf { offsetOrNull(it) != null } ?: utcOffset?.takeIf { offsetOrNull(it) != null }
        val utc = if (local != null) offsetOrNull(offset)?.let { local.toInstant(it).atOffset(ZoneOffset.UTC).toLocalDateTime() } else null
        val julian = utc?.let { ChartMath.julianDayWorking(it.year, it.monthValue, ChartMath.dayWithFraction(it)) }
        val jd = julian?.jd
        val gmst = jd?.let { ChartMath.gmstDeg(it) }
        val lst = if (gmst != null && lon != null) ChartMath.lstDeg(gmst, lon) else null
        val obliquity = jd?.let { ChartMath.obliquityDeg(it) }
        val ascComputed = if (knownTime && lst != null && lat != null && obliquity != null) {
            ChartMath.ascendantDeg(lst, lat, obliquity)
        } else null

        val western = chart?.westernView(date)
        fun real(c: NatalChartData?, name: String): Double? =
            c?.getPlanet(name)?.longitude?.takeIf { it != 0.0 && it.isFinite() }?.let { ChartMath.norm360(it) }

        val ayanamsa = run {
            val sid = real(chart, "Sun")
            val trop = real(western, "Sun")
            if (sid != null && trop != null) ChartMath.norm360(trop - sid)
            else (jd ?: date?.let { ChartMath.julianDay(it.year, it.monthValue, it.dayOfMonth + .5) })
                ?.let { ChartMath.lahiriAyanamsaDeg(it) }
        }

        fun placement(point: RevealPoint, tropical: Double?, sidereal: Double?): RevealPlacement? {
            val shown = when (frame) {
                ZodiacFrame.Western -> tropical
                ZodiacFrame.Vedic -> sidereal
            } ?: return null
            return RevealPlacement(point, shown, tropical?.let(ChartMath::signOf), sidereal?.let(ChartMath::signOf))
        }

        val chartAscTropical = real(western, "Ascendant")
        val ascTropical = if (knownTime) chartAscTropical ?: ascComputed?.takeIf { chart != null } else null
        val ascSidereal = if (knownTime) real(chart, "Ascendant")
            ?: ascTropical?.let { t -> ayanamsa?.let { ChartMath.norm360(t - it) } } else null
        val agrees = chartAscTropical == null || ascComputed == null ||
            ChartMath.separation(chartAscTropical, ascComputed) <= 1.0

        return ChartRevealFacts(
            frame = frame,
            knownTime = knownTime,
            birthDate = date,
            dateLabel = date?.let { dateLabel(it, locale) }.orEmpty(),
            timeLabel = if (knownTime) parseBirthTimeTo24Hour(profile.birthTime)?.let { timeLabel(it, locale, use24Hour) } else null,
            placeLabel = profile.birthPlace.trim(),
            placeShort = profile.birthPlace.substringBefore(',').trim(),
            latitude = lat,
            longitude = lon,
            utcOffset = offset,
            utc = utc,
            julian = julian,
            gmst = gmst,
            lst = lst,
            obliquity = obliquity,
            ascendantComputed = ascComputed,
            ascendantTropical = ascTropical,
            ascendantFormulaAgrees = agrees,
            ayanamsa = ayanamsa,
            rising = placement(RevealPoint.Rising, ascTropical, ascSidereal),
            moon = placement(RevealPoint.Moon, real(western, "Moon"), real(chart, "Moon")),
            sun = placement(RevealPoint.Sun, real(western, "Sun"), real(chart, "Sun")),
        )
    }

    /**
     * Older saved charts predate the stored birth inputs. Resolve the same historical inputs the
     * cast uses (place, wall-clock time and the offset in force on that date) without touching
     * a single planetary position or the chart's recorded origin.
     */
    suspend fun withBirthInputs(profile: UserProfile, chart: NatalChartData): NatalChartData {
        val previous = chart.calculation
        if (previous?.birthJulianDay != null && previous.birthUtcOffset != null &&
            previous.birthLatitude != null && previous.birthLongitude != null) return chart
        val local = birthLocal(profile) ?: return chart
        val geo = try {
            GeoLocationProvider.getCoordinates(profile.birthPlace.trim(), local)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) { null } ?: return chart
        val instant = runCatching { local.toInstant(ZoneOffset.of(geo.timezoneOffset)) }.getOrNull() ?: return chart
        return chart.copy(calculation = (previous ?: ChartCalculation()).copy(
            birthJulianDay = PlanetaryTransitEngine.julianDay(instant.toEpochMilli()),
            birthUtcOffset = geo.timezoneOffset,
            birthLatitude = geo.latitude,
            birthLongitude = geo.longitude,
            usedNoonReference = profile.hasUnknownBirthTime(),
        ))
    }
}
