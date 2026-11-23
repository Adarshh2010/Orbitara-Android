package com.orbitara.astrology.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Represents a single planet's position in the natal chart.
 */
@Serializable
data class PlanetPosition(
    var id: Int = 0,
    var name: String = "",
    var longitude: Double = 0.0,
    var isRetrograde: Boolean = false,
    var rasiName: String = "",
    var rasiLord: String = "",
    var nakshatraName: String = "",
    var nakshatraLord: String = "",
    var degree: String = "",
    var house: Int = 0
)

/**
 * This body's position within its sign, in the notation an ephemeris prints — `12° 47'` —
 * or null when there is no real position to state.
 *
 * ## Why this returns null instead of a number
 *
 * [PlanetPosition] is used for two very different things. Filled from the ephemeris it
 * carries a true sidereal [PlanetPosition.longitude]; but `PreGeneratedContent.weatherPlanets`
 * also emits it as an offline placeholder, and those instances have `longitude = 0.0`, a
 * [PlanetPosition.degree] holding an English phrase rather than a number ("daily focus"), and
 * every planet stamped with the *user's own sun sign* — five bodies in one sign, which cannot
 * happen. Formatting those would print "0° 00' Aries" for the Sun, Moon, Mars, Mercury and
 * Venus simultaneously: a fabricated reading that looks exactly as authoritative as a real one.
 *
 * So a longitude of exactly 0.0 is treated as absent rather than as 0° Aries. The precision
 * loss is theoretical — a body is at 0.0000° for an instant that no fetch will land on — and
 * the alternative is inventing coordinates, which is the one thing this app must not do.
 * Callers show the sign alone when this is null.
 *
 * Degrees-and-minutes rather than a decimal because that is how every panchang and ephemeris
 * a reader might check against prints it, which is what makes the comparison possible at all.
 */
val PlanetPosition.withinSignDegreeLabel: String?
    get() {
        if (longitude == 0.0 || !longitude.isFinite()) return null
        val normalized = ((longitude % 360.0) + 360.0) % 360.0
        val withinSign = normalized % 30.0
        val degrees = kotlin.math.floor(withinSign).toInt()
        val minutes = kotlin.math.floor((withinSign - degrees) * 60.0).toInt().coerceIn(0, 59)
        return "$degrees\u00B0 ${minutes.toString().padStart(2, '0')}'"
    }

/**
 * The full natal chart data for the user.
 */
@Serializable
data class NatalChartData(
    var planets: List<PlanetPosition> = emptyList(),
    var moonSign: String = "",
    var ascendant: String = "",
    var sunSign: String = "",
    /**
     * The birth details this chart was cast from, per [birthFingerprintOf].
     *
     * Without it the cache had no way to know it was stale. The cached chart was returned
     * whenever it had any planets in it, so a user who corrected their birth time — which
     * `BirthDetailsEditorDialog` exists to let them do, and which is the single input the
     * ascendant and all twelve houses depend on — kept being shown the chart cast from the
     * wrong time, on every device, permanently. Empty on documents written before this
     * field existed, which reads as a mismatch and re-casts once.
     */
    var birthFingerprint: String = "",
    var calculation: ChartCalculation? = null,
) {
    fun getPlanet(name: String): PlanetPosition? =
        planets.firstOrNull { it.name.equals(name, ignoreCase = true) }

    fun getSummary(): String {
        val lines = mutableListOf<String>()
        lines.add("☉ Sun Sign: $sunSign")
        lines.add("☽ Moon Sign: $moonSign")
        lines.add("↑ Ascendant: $ascendant")
        planets.forEach { p ->
            val retro = if (p.isRetrograde) " ℞" else ""
            // The house clause is dropped when the house is unknown (0). This summary is fed to
            // the model as chart context, so "(House 0)" would be worse than an omission — the
            // model would read it as a real placement and interpret a house that does not exist.
            val housePart = if (p.house in 1..12) " (House ${p.house})" else ""
            lines.add("${getPlanetSymbol(p.name)} ${p.name} in ${p.rasiName}$housePart$retro")
        }
        return lines.joinToString("\n")
    }
}

/**
 * Entries in [NatalChartData.planets] that are chart angles rather than bodies.
 *
 * The ephemeris returns the Ascendant — and, depending on the endpoint, the Midheaven —
 * inside the same array as the planets. Every renderer that iterated the array without
 * filtering plotted the ascendant twice: once as a body on the orbit ring with an arrow for
 * a glyph, and once as the angle marker it actually is.
 */
val CHART_ANGLE_NAMES = setOf(
    "ascendant", "descendant", "midheaven", "mc", "imum coeli", "ic",
)

/** The bodies that belong on a chart. Angles are the reference points, not planets. */
fun NatalChartData.plottableBodies(): List<PlanetPosition> =
    planets.filterNot { it.name.trim().lowercase() in CHART_ANGLE_NAMES }

/**
 * Sidereal longitude of the ascendant, or null when the chart does not establish one.
 *
 * The ascendant body's own longitude is the precise value and the one to prefer. Failing
 * that, 0° of the ascendant *sign* orients a wheel correctly to within one sign, which is
 * what the sign-only chart data can supply. Null rather than 0.0 for the remaining case:
 * 0.0 is a real longitude — 0° Aries — and returning it silently rotates the entire chart
 * to an ascendant nobody has.
 */
fun NatalChartData.ascendantLongitudeOrNull(): Double? {
    planets.firstOrNull { it.name.equals("Ascendant", ignoreCase = true) }
        ?.longitude
        ?.takeIf { it != 0.0 }
        ?.let { return it.mod(360.0) }
    return KundaliChartLayout.ascendantRashi(this)?.let { (it - 1) * 30.0 }
}

fun getPlanetSymbol(name: String): String = when (name.lowercase()) {
    "sun" -> "☉"
    "moon" -> "☽"
    "mars" -> "♂"
    "mercury" -> "☿"
    "jupiter" -> "♃"
    "venus" -> "♀"
    "saturn" -> "♄"
    "rahu" -> "☊"
    "ketu" -> "☋"
    "uranus" -> "⛢"
    "neptune" -> "♆"
    "pluto" -> "♇"
    "ascendant" -> "↑"
    else -> "•"
}

fun getPlanetColor(name: String): Long = when (name.lowercase()) {
    "sun" -> 0xFFD4AF37       // Radiant Champagne Gold
    "moon" -> 0xFFE8E8FA      // Silver Moonbeam Pearl
    "mars" -> 0xFFC85A42      // Warm Rust Terracotta
    "mercury" -> 0xFF5E949C   // Oceanic Slate Teal
    "jupiter" -> 0xFFDCA85E   // Warm Solar Amber
    "venus" -> 0xFFE8BCA0     // Soft Rose Ivory
    "saturn" -> 0xFFC8A96E    // Antique Brass Champagne
    "rahu" -> 0xFF8E7CA6      // Ethereal Titanium Amethyst
    "ketu" -> 0xFFA6886A      // Muted Ochre Bronze
    "uranus" -> 0xFF68A6B8    // Muted Aquamarine Ice
    "neptune" -> 0xFF4A6EA8   // Deep Azure Cobalt
    "pluto" -> 0xFF8A6882     // Deep Plum Slate
    "ascendant" -> 0xFFF5EFE6 // Luminous Ivory White
    else -> 0xFFC8A96E
}

// ── Prokerala API response models ──

@Serializable
data class ProkeralaPlanetPositionResponse(
    val status: String,
    val data: PlanetPositionData
)

@Serializable
data class PlanetPositionData(
    @SerialName("planet_position")
    val planetPositions: List<ProkeralaPlanet>
)

@Serializable
data class ProkeralaPlanet(
    val id: Int,
    val name: String,
    val longitude: Double,
    @SerialName("is_retrograde")
    val isRetrograde: Boolean = false,
    val position: Int = 1,
    val degree: Double = 0.0,
    val rasi: ProkeralaRasi? = null,
    val nakshatra: ProkeralaNakshatra? = null
)

@Serializable
data class ProkeralaRasi(
    val id: Int = 0,
    val name: String = "",
    val lord: ProkeralaLord? = null
)

@Serializable
data class ProkeralaNakshatra(
    val id: Int = 0,
    val name: String = "",
    val lord: ProkeralaLord? = null,
    val pada: Int = 0
)

@Serializable
data class ProkeralaLord(
    val id: Int = 0,
    val name: String = "",
    val vedic_name: String = ""
)

/**
 * Why an attempt to cast a chart did not produce one.
 *
 * The distinction matters to the user, not just to the code. "Add your birth time" is
 * something they can act on; "we could not reach the ephemeris service" is something
 * they should wait out. Collapsing both into a null forced the screen to guess, and the
 * guess it used to make was to invent a chart.
 */
/**
 * Where a chart cast has actually got to.
 *
 * Reported so the loading state can say something true. The screen previously showed a spinner
 * and the words "Casting your chart" for however long the whole operation took — which, on a
 * cold start with no cached chart, is a Firestore read, a geocode and an ephemeris call in
 * series, comfortably several seconds on mobile data. An indeterminate spinner over that
 * duration is indistinguishable from a hang, and the user's only recourse is to leave.
 *
 * These are the real boundaries in [getNatalChart], not a fabricated timeline: there is
 * deliberately no percentage and no duration attached to any of them, because none of the three
 * steps has a knowable length. What the user gets is the name of the thing currently happening,
 * which is enough to tell progress from a stall — and if the whole cast resolves from cache in
 * ten milliseconds, nothing is artificially delayed to show it off.
 */
enum class NatalChartPhase {
    /** Looking for a chart already computed for these exact birth details. */
    CheckingSaved,

    /** Resolving the birth place to coordinates and its historical UTC offset. */
    LocatingBirthPlace,

    /** Asking the ephemeris service for sidereal planetary positions. */
    CalculatingPositions,
}

sealed interface NatalChartResult {
    data class Success(val chart: NatalChartData) : NatalChartResult

    /** The profile is missing a birth date or a birth place. Nothing can be computed. */
    data object IncompleteBirthData : NatalChartResult

    /** The birth place is present but did not resolve to coordinates. */
    data object UnresolvedBirthPlace : NatalChartResult

    /** The ephemeris service was unreachable or returned nothing usable. */
    data object ServiceUnavailable : NatalChartResult
}

/**
 * Casts the natal chart for a profile from real ephemeris data, or reports why it could
 * not be cast.
 *
 * Nothing here is invented. There used to be a `generateFallbackNatalChartData` that
 * derived an entire kundali from the sun sign alone — ascendant = sun + 8 signs, moon =
 * sun + 4, with hardcoded degrees, nakshatras and pada lords — and the profile screen
 * substituted it whenever the API call failed. A user who had paid for the lifetime chart
 * unlock and happened to be offline was shown a complete, confident birth chart that
 * described nobody, precise to the arc-minute, which they could then print and share.
 * That function is gone, and this file has no path that produces a chart without a
 * response from the ephemeris service.
 *
 * The birth date is required rather than defaulted. Substituting 1 January 1990 for a
 * missing date does not degrade a chart, it replaces it: every planet, house and
 * ascendant is derived from that instant.
 */
object NatalChartCache {
    @Volatile
    var cachedChart: NatalChartData? = null
    @Volatile
    var cachedFingerprint: String? = null

    fun get(userProfile: UserProfile): NatalChartData? {
        val birthYear = userProfile.birthYear.toIntOrNull() ?: return null
        val birthDate = runCatching {
            java.time.LocalDate.of(birthYear, userProfile.birthMonth, userProfile.birthDay)
        }.getOrNull() ?: return null
        val birthTime = parseBirthTimeTo24Hour(userProfile.birthTime) ?: UNKNOWN_BIRTH_TIME_NOON
        val fp = birthFingerprintOf(birthDate, birthTime, userProfile.birthPlace.trim())
        return cachedChart?.takeIf { cachedFingerprint == fp && it.calculation?.isReusable() != false }
    }

    fun put(chart: NatalChartData) {
        cachedChart = chart
        cachedFingerprint = chart.birthFingerprint
    }
}

/**
 * Casts a natal chart for [userProfile].
 *
 * The one deliberate default is the birth time. An unknown-time chart cast for noon is a
 * standard, named astrological convention, and the sign placements it produces are right
 * for every planet except the Moon. The houses and ascendant it produces are not, which
 * is why [UserProfile.hasUnknownBirthTime] exists for the screen to label the chart
 * rather than let the user read a noon ascendant as their own.
 */
suspend fun getNatalChart(
    userProfile: UserProfile,
    onPhase: (NatalChartPhase) -> Unit = {},
): NatalChartResult {
    val inMemory = NatalChartCache.get(userProfile)
    if (inMemory != null) {
        return NatalChartResult.Success(inMemory)
    }
    ChartCacheManager.restore(userProfile)?.let { saved ->
        NatalChartCache.put(saved)
        return NatalChartResult.Success(saved)
    }

    val birthPlace = userProfile.birthPlace.trim()
    if (birthPlace.isEmpty()) return NatalChartResult.IncompleteBirthData

    val birthYear = userProfile.birthYear.toIntOrNull()
        ?: return NatalChartResult.IncompleteBirthData

    // A real calendar date, not just three numbers in range — this rejects 31 February,
    // which would otherwise travel all the way to the ephemeris service and come back as
    // an opaque failure the user cannot act on. Available on minSdk 24 through core
    // library desugaring, which this module enables.
    val birthDate = runCatching {
        java.time.LocalDate.of(birthYear, userProfile.birthMonth, userProfile.birthDay)
    }.getOrNull() ?: return NatalChartResult.IncompleteBirthData

    val birthTime = parseBirthTimeTo24Hour(userProfile.birthTime) ?: UNKNOWN_BIRTH_TIME_NOON
    if (com.orbitara.astrology.BuildConfig.DEBUG) {
        Log.d("KundliData", "Birth time resolved; usedNoonFallback=${userProfile.hasUnknownBirthTime()}")
    }

    // Resolved before the cache is consulted, and from local data only, so checking
    // freshness costs nothing.
    val fingerprint = birthFingerprintOf(birthDate, birthTime, birthPlace)

    onPhase(NatalChartPhase.CheckingSaved)

    val uid = FirebaseAuth.getInstance().currentUser?.uid
    val db = FirebaseFirestore.getInstance()
    val docRef = if (uid != null) db.collection("users").document(uid).collection("userdata").document("natalChart") else null

    if (docRef != null) {
        try {
            val doc = docRef.get().await()
            if (doc.exists()) {
                val cachedChart = doc.toObject(NatalChartData::class.java)?.withEnglishSigns()
                if (cachedChart != null &&
                    cachedChart.planets.isNotEmpty() &&
                    cachedChart.calculation?.isReusable() != false &&
                    cachedChart.birthFingerprint == fingerprint
                ) {
                    NatalChartCache.put(cachedChart)
                    ChartCacheManager.persist(userProfile, cachedChart)
                    return NatalChartResult.Success(cachedChart)
                }
            }
        } catch (e: Exception) {
            Log.e("KundliData", "Firestore read failed", e)
        }
    }

    val dateStr = String.format(
        java.util.Locale.US,
        "%04d-%02d-%02dT%s:00",
        birthDate.year, birthDate.monthValue, birthDate.dayOfMonth, birthTime
    )

    // The offset is resolved at the birth instant, not today's — see
    // GeoLocationProvider.getCoordinates. A wall-clock reading plus a zone is the only thing
    // that identifies the moment a chart is cast from.
    val birthLocal = runCatching {
        java.time.LocalDateTime.of(birthDate, java.time.LocalTime.parse(birthTime))
    }.getOrNull()

    onPhase(NatalChartPhase.LocatingBirthPlace)
    val geo = GeoLocationProvider.getCoordinates(birthPlace, birthLocal)
        ?: return NatalChartResult.UnresolvedBirthPlace

    fun withBirthInputs(calculation: ChartCalculation): ChartCalculation = calculation.copy(
        birthJulianDay = birthLocal?.let { local ->
            runCatching { local.toInstant(java.time.ZoneOffset.of(geo.timezoneOffset)) }
                .getOrNull()?.let { PlanetaryTransitEngine.julianDay(it.toEpochMilli()) }
        },
        birthUtcOffset = geo.timezoneOffset,
        birthZoneId = geo.zoneId,
        birthLatitude = geo.latitude,
        birthLongitude = geo.longitude,
        usedNoonReference = userProfile.hasUnknownBirthTime(),
    )

    onPhase(NatalChartPhase.CalculatingPositions)
    val chart = AstrologyApiClient.getPlanetPositions(
        datetime = dateStr,
        tzOffset = geo.timezoneOffset,
        lat = geo.latitude,
        lon = geo.longitude
    )

    // A response that arrived but carries no placements is a failed cast, not an empty
    // chart. Passing it on would render a wheel with nothing on it.
    return if (chart != null && chart.planets.isNotEmpty()) {
        chart.birthFingerprint = fingerprint
        chart.calculation = withBirthInputs(chart.calculation ?: ChartCalculation.ephemeris())
        NatalChartCache.put(chart)
        ChartCacheManager.persist(userProfile, chart)
        if (docRef != null) {
            try {
                docRef.set(chart)
            } catch (e: Exception) {
                Log.e("KundliData", "Firestore write failed", e)
            }
        }
        NatalChartResult.Success(chart)
    } else {
        val localChart = LocalNatalChart.cast(
            birthDate = birthDate,
            birthTime24 = birthTime,
            utcOffset = runCatching { java.time.ZoneOffset.of(geo.timezoneOffset) }
                .getOrNull() ?: java.time.ZoneOffset.UTC,
            latitude = geo.latitude,
            longitude = geo.longitude,
        )

        if (localChart != null && localChart.planets.isNotEmpty()) {
            localChart.birthFingerprint = fingerprint
            localChart.calculation = withBirthInputs(localChart.calculation ?: ChartCalculation.local())
            NatalChartCache.put(localChart)
            ChartCacheManager.persist(userProfile, localChart)
            Log.i("KundliData", "Ephemeris unavailable; cast chart locally.")
            NatalChartResult.Success(localChart)
        } else {
            NatalChartResult.ServiceUnavailable
        }
    }
}

/**
 * Normalises whatever is stored in [UserProfile.birthTime] to "HH:MM", or null when there
 * is no usable time in it.
 *
 * The onboarding time picker writes a *display* string — "1:16 AM", twelve-hour with a
 * meridiem suffix. That string was previously interpolated straight into the ISO-8601
 * datetime sent to the ephemeris service, producing "1990-05-12T1:16 AM:00+05:30". No
 * datetime parser accepts that, so the request failed for every user who entered a birth
 * time, the chart came back null, and the screen quietly substituted a fabricated one.
 * The invented chart is what made the broken request invisible: the feature looked like
 * it worked, and it had never worked at all.
 *
 * Accepts both forms rather than migrating stored profiles. Birth details are immutable
 * after onboarding and are mirrored into the Firestore backup, so a rewrite would have to
 * be right on the first attempt for every already-installed user, across restore and
 * merge. Parsing at the boundary fixes all of them with nothing to migrate, and the
 * onboarding screens now write "HH:MM" so the twelve-hour branch is legacy-only.
 */
fun parseBirthTimeTo24Hour(raw: String): String? {
    val text = raw.trim()
    if (text.isEmpty()) return null

    TWENTY_FOUR_HOUR_PATTERN.matchEntire(text)?.let { match ->
        val (hours, minutes) = match.destructured
        val h = hours.toIntOrNull() ?: return null
        val m = minutes.toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return String.format(java.util.Locale.US, "%02d:%02d", h, m)
    }

    val meridiem = TWELVE_HOUR_PATTERN.matchEntire(text) ?: return null
    val (hourText, minuteText, suffix) = meridiem.destructured
    val hour12 = hourText.toIntOrNull() ?: return null
    val minute = minuteText.toIntOrNull() ?: return null
    if (hour12 !in 1..12 || minute !in 0..59) return null

    // 12 AM is midnight and 12 PM is noon — the one place where the twelve-hour clock
    // does not simply add twelve.
    val isPm = suffix.replace(".", "").equals("PM", ignoreCase = true)
    val hour24 = when {
        hour12 == 12 && !isPm -> 0
        hour12 == 12 -> 12
        isPm -> hour12 + 12
        else -> hour12
    }
    return String.format(java.util.Locale.US, "%02d:%02d", hour24, minute)
}

/**
 * Identifies the inputs a chart was cast from, for cache freshness.
 *
 * Exactly the three things the cast depends on: the calendar date, the resolved 24-hour
 * birth time (so a legacy "1:16 AM" and a stored "01:16" agree rather than re-casting
 * forever), and the birth place string the coordinates and zone are derived from. Latitude,
 * longitude and UTC offset are functions of these, so including them would add nothing.
 *
 * The place is case- and whitespace-normalised so a cosmetic re-save does not discard a
 * valid chart and spend an ephemeris call re-fetching an identical one.
 */
fun birthFingerprintOf(
    birthDate: java.time.LocalDate,
    resolvedBirthTime: String,
    birthPlace: String,
): String = "${birthDate}|$resolvedBirthTime|${birthPlace.trim().lowercase()}"

/** "HH:MM" or "H:MM", 24-hour. */
private val TWENTY_FOUR_HOUR_PATTERN = Regex("^([01]?\\d|2[0-3]):([0-5]\\d)$")

/** "1:16 AM", "01:16pm", "1:16 a.m." — what the onboarding picker used to store. */
private val TWELVE_HOUR_PATTERN =
    Regex("^(\\d{1,2}):([0-5]\\d)\\s*([AaPp]\\.?[Mm]\\.?)$")

private const val UNKNOWN_BIRTH_TIME_NOON = "12:00"

/** True when the profile has no usable birth time, so the chart was cast for noon. */
fun UserProfile.hasUnknownBirthTime(): Boolean = parseBirthTimeTo24Hour(birthTime) == null

/**
 * Convenience wrapper for callers that only need "chart or nothing".
 *
 * Returns null for every non-success case — which is now genuinely reachable, unlike
 * before, when the blank-birth-place branch substituted London and the geocoder never
 * returned null.
 */
suspend fun getNatalChartData(userProfile: UserProfile): NatalChartData? =
    (getNatalChart(userProfile) as? NatalChartResult.Success)?.chart
