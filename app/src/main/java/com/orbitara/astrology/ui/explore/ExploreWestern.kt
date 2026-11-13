package com.orbitara.astrology.ui.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.GeoLocationProvider
import com.orbitara.astrology.data.LocalNatalChart
import com.orbitara.astrology.data.PlanetaryTransitEngine
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.parseBirthTimeTo24Hour
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.floor

/*
 * The two things a reader in the US, UK, Canada or Australia expects an astrology app to
 * know, and Orbitara did not show:
 *
 *  - Their big three: Sun, Moon and Rising. It is how Western astrology readers describe
 *    themselves (dating profiles, bios, first conversations), so it belongs on the page,
 *    not three taps deep in a chart.
 *  - Whether Mercury is retrograde, and until when. The single most asked astrology
 *    question in these countries.
 *
 * Both computed on the phone, in the Western (tropical) zodiac, with no API cost.
 */

// ─────────────────────────────────────────────────────────────────────────────
// Big three
// ─────────────────────────────────────────────────────────────────────────────

internal data class BigThree(
    val sun: String,
    val moon: String,
    /** Null when the birth time is unknown: a noon ascendant would be a guess. */
    val rising: String?,
)

private val SIGNS = listOf(
    "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
    "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
)

private fun ayanamsaAt(date: LocalDate): Double {
    val years = (date.toEpochDay() - 10_957.5) / 365.25 // days since 2000-01-01T12:00
    return 23.85306 + 0.0139552 * years
}

private fun westernSign(siderealDeg: Double, date: LocalDate): String {
    val t = ((siderealDeg + ayanamsaAt(date)) % 360.0 + 360.0) % 360.0
    return SIGNS[floor(t / 30.0).toInt().coerceIn(0, 11)]
}

/**
 * The reader's Sun, Moon and Rising, or null when their birth details are not complete
 * enough to say. Never a default place or date: an invented chart is worse than none.
 */
internal suspend fun computeBigThree(profile: UserProfile): BigThree? = withContext(Dispatchers.Default) {
    val year = profile.birthYear.toIntOrNull() ?: return@withContext null
    if (profile.birthPlace.isBlank()) return@withContext null
    val date = runCatching { LocalDate.of(year, profile.birthMonth, profile.birthDay) }.getOrNull()
        ?: return@withContext null
    val time = parseBirthTimeTo24Hour(profile.birthTime)
    val at = LocalDateTime.of(date, time?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: LocalTime.NOON)
    // The offset in force on the birth day, not today's: summer time moves the rising sign.
    // The ephemeris chart first: it is exact, and it is the same chart (cached) that the
    // Profile and chart screens already fetch, so this usually costs no extra request. The
    // on-phone cast is the fallback; its Moon is good to about a degree, which is right for
    // all but people born within a couple of hours of the Moon changing sign.
    val chart = runCatching { com.orbitara.astrology.data.getNatalChartData(profile) }.getOrNull()
        ?.takeIf { c -> c.planets.any { it.name.equals("Moon", ignoreCase = true) && it.longitude != 0.0 } }
        ?: run {
            val geo = runCatching { GeoLocationProvider.getCoordinates(profile.birthPlace, at) }.getOrNull()
                ?: return@withContext null
            val offset = runCatching { ZoneOffset.of(geo.timezoneOffset) }.getOrNull() ?: return@withContext null
            LocalNatalChart.cast(date, time ?: "12:00", offset, geo.latitude, geo.longitude)
        }
        ?: return@withContext null
    fun body(name: String) = chart.planets.firstOrNull { it.name.equals(name, ignoreCase = true) }
    val sun = profile.zodiacSign?.name ?: body("Sun")?.let { westernSign(it.longitude, date) } ?: return@withContext null
    val moon = body("Moon")?.let { westernSign(it.longitude, date) } ?: return@withContext null
    val rising = if (time == null) null else {
        body("Ascendant")?.takeIf { it.longitude != 0.0 }?.let { westernSign(it.longitude, date) }
            ?: run {
                // Some ephemeris responses omit the Ascendant; it is spherical trigonometry
                // over the birth moment and place, so work it out here instead.
                val geo = runCatching { GeoLocationProvider.getCoordinates(profile.birthPlace, at) }.getOrNull()
                val offset = geo?.let { g -> runCatching { ZoneOffset.of(g.timezoneOffset) }.getOrNull() }
                if (geo == null || offset == null) null
                else LocalNatalChart.cast(date, time, offset, geo.latitude, geo.longitude)
                    ?.planets?.firstOrNull { it.name.equals("Ascendant", ignoreCase = true) }
                    ?.let { westernSign(it.longitude, date) }
            }
    }
    BigThree(sun = sun, moon = moon, rising = rising)
}

/**
 * Sun, Moon, Rising as three columns of type divided by hairlines, labelled as Western so
 * it is never confused with the Vedic chart. A missing rising sign says why, instead of
 * guessing.
 */
@Composable
internal fun BigThreeRow(
    bigThree: BigThree,
    modifier: Modifier = Modifier,
    onOpenChart: (() -> Unit)? = null,
    onOpenPoint: ((com.orbitara.astrology.data.SignReadings.Point) -> Unit)? = null,
) {
    val c = rememberTodayColors()
    // The birth chart wheel reads the same zodiac (see westernView), so these three always
    // match the wheel and can link to it.
    val baseModifier = modifier.padding(horizontal = 20.dp)
    val clickModifier = if (onOpenChart != null) baseModifier.pressable(scaleTo = 0.99f, role = Role.Button, onClick = onOpenChart) else baseModifier
    Column(clickModifier) {
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Mark("Your big three") }
            // Named, because the Vedic kundali places most people about one sign earlier.
            Text(
                text = com.orbitara.astrology.data.reports.NatalSigns.SYSTEM_WESTERN,
                style = TodayCaption.copy(fontSize = 12.sp),
                color = c.inkMuted,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .semantics {
                    contentDescription = "Your big three: Sun in ${bigThree.sun}, Moon in ${bigThree.moon}" +
                        (bigThree.rising?.let { ", $it rising" } ?: ", rising sign needs your birth time")
                }
                .padding(vertical = 18.dp),
        ) {
            // Each placement opens its own page in plain words.
            fun open(point: com.orbitara.astrology.data.SignReadings.Point) =
                if (onOpenPoint == null) Modifier else Modifier.pressable(scaleTo = 0.98f, role = Role.Button) { onOpenPoint(point) }
            Placement("Sun", bigThree.sun, Modifier.weight(1f).then(open(com.orbitara.astrology.data.SignReadings.Point.SUN)))
            Divider()
            Placement("Moon", bigThree.moon, Modifier.weight(1f).then(open(com.orbitara.astrology.data.SignReadings.Point.MOON)))
            Divider()
            Placement(
                "Rising", bigThree.rising ?: "Add birth time",
                Modifier.weight(1f).then(if (bigThree.rising != null) open(com.orbitara.astrology.data.SignReadings.Point.RISING) else Modifier),
                muted = bigThree.rising == null,
            )
        }
        TodayHairline()
    }
}

@Composable
private fun Placement(label: String, value: String, modifier: Modifier, muted: Boolean = false) {
    val c = rememberTodayColors()
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label.uppercase(),
            style = TodayCaption.copy(fontSize = 12.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Medium),
            color = c.inkMuted,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = if (muted) TodayCaption.copy(fontSize = 13.sp) else com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 21.sp, lineHeight = 25.sp),
            color = if (muted) c.inkMuted else c.ink,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Divider() {
    val c = rememberTodayColors()
    Box(Modifier.padding(vertical = 4.dp).width(0.8.dp).fillMaxHeight().background(c.hairline))
}

// ─────────────────────────────────────────────────────────────────────────────
// Mercury
// ─────────────────────────────────────────────────────────────────────────────

internal data class MercuryStatus(
    val retrograde: Boolean,
    /** The day it changes direction next, if within the search window. */
    val changesOn: LocalDate?,
)

/** Direction now, and the next station, found by stepping a day at a time (max 150 days). */
internal suspend fun mercuryStatus(): MercuryStatus = withContext(Dispatchers.Default) {
    val zone = java.time.ZoneId.systemDefault()
    fun retroAt(date: LocalDate): Boolean {
        val ms = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        return PlanetaryTransitEngine.currentPositions(PlanetaryTransitEngine.julianDay(ms))
            .first { it.name == "Mercury" }.isRetrograde
    }
    val today = LocalDate.now()
    val now = PlanetaryTransitEngine.currentPositions(PlanetaryTransitEngine.julianDay(Instant.now().toEpochMilli()))
        .first { it.name == "Mercury" }.isRetrograde
    var change: LocalDate? = null
    for (d in 1..150) {
        val day = today.plusDays(d.toLong())
        if (retroAt(day) != now) { change = day; break }
    }
    MercuryStatus(retrograde = now, changesOn = change)
}

/** Month and day in the reader's own order: "Oct 13" in the US, "13 Oct" in the UK. */
internal fun shortDate(date: LocalDate, locale: Locale = Locale.getDefault()): String {
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "MMMd")
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

/** "Wednesday 23 September" / "Wednesday, September 23", as the reader's locale writes it. */
internal fun longDate(date: LocalDate, locale: Locale = Locale.getDefault()): String {
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEEMMMMd")
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

/** The sentence people actually search for. */
internal fun mercuryLine(m: MercuryStatus): String = when {
    m.retrograde && m.changesOn != null -> "Mercury is retrograde until ${shortDate(m.changesOn)}"
    m.retrograde -> "Mercury is retrograde"
    m.changesOn != null && m.changesOn.isBefore(LocalDate.now().plusDays(45)) ->
        "Mercury is direct. Next retrograde starts ${shortDate(m.changesOn)}"
    else -> "Mercury is direct"
}

// ─────────────────────────────────────────────────────────────────────────────
// For you: whole-sign houses from the reader's Sun sign
// ─────────────────────────────────────────────────────────────────────────────

/** Plain-English meaning of each house, as the daily horoscope uses them. */
private val HOUSE_MEANING = listOf(
    "you: how you come across and how you start things",
    "money, what you own and what you value",
    "messages, neighbours, siblings and short trips",
    "home, family and rest",
    "love, fun and creativity",
    "work routines, health and daily habits",
    "partners and one-to-one relationships",
    "shared money, intimacy and deep change",
    "travel, study and big ideas",
    "career, reputation and public life",
    "friends, groups and hopes for the future",
    "rest, solitude and what you keep to yourself",
)

private fun ordinal(n: Int) = when (n) {
    1 -> "1st"; 2 -> "2nd"; 3 -> "3rd"; else -> "${n}th"
}

/** House number (1–12) a sign falls in, counted from the reader's own sign. */
internal fun houseFrom(userSign: String, sign: String): Int? {
    val u = SIGNS.indexOfFirst { it.equals(userSign, ignoreCase = true) }
    val s = SIGNS.indexOfFirst { it.equals(sign, ignoreCase = true) }
    if (u < 0 || s < 0) return null
    return ((s - u + 12) % 12) + 1
}

/** "the Moon is in your 4th house today: home, family and rest." */
internal fun forYouLine(bodyName: String, sign: String, userSign: String?): String? {
    val house = userSign?.let { houseFrom(it, sign) } ?: return null
    val body = if (bodyName.equals("Sun", true) || bodyName.equals("Moon", true)) "The $bodyName" else bodyName
    return "$body is in your ${ordinal(house)} house: ${HOUSE_MEANING[house - 1]}."
}
