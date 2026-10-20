package com.orbitara.astrology.data

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * The real sky under today's horoscope, worked out on the phone: which sign the Moon is in,
 * which of the reader's houses that is (counted from their sign), the minute it moves on, and
 * which of the personal planets is retrograde. Western, tropical, like the horoscope itself.
 */
object SkyToday {

    private val SIGNS = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
    )

    /** What each house from the reader's sign covers, in a few everyday words. */
    private val HOUSE_WORDS = mapOf(
        1 to "you, your body and how you come across",
        2 to "money, spending and what you value",
        3 to "messages, calls and short trips",
        4 to "home, family and rest",
        5 to "romance, fun and making things",
        6 to "work, routines and small fixes",
        7 to "partners and the people closest to you",
        8 to "intimacy, trust and shared money",
        9 to "travel, learning and the bigger picture",
        10 to "career and how the world sees you",
        11 to "friends, groups and hopes",
        12 to "rest, privacy and what you keep to yourself",
    )

    data class MoonStay(
        val sign: String,
        /** House from the reader's sign, or null without one. */
        val house: Int?,
        val houseWords: String?,
        val leaves: ZonedDateTime,
        val nextSign: String,
    )

    fun moon(nowMs: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault(), readerSign: String? = null): MoonStay? =
        runCatching<MoonStay?> {
            val jd0 = PlanetaryTransitEngine.julianDay(nowMs)
            val s0 = signIndex(PlanetaryTransitEngine.moonLongitude(jd0))
            // Step two hours at a time (the Moon crosses a sign in about 2.5 days), then halve the gap.
            var lo = jd0
            var hi = jd0
            var found = false
            for (i in 1..40) {
                hi = jd0 + i * (2.0 / 24.0)
                if (signIndex(PlanetaryTransitEngine.moonLongitude(hi)) != s0) { found = true; break }
                lo = hi
            }
            if (!found) return@runCatching null
            repeat(24) {
                val mid = (lo + hi) / 2
                if (signIndex(PlanetaryTransitEngine.moonLongitude(mid)) == s0) lo = mid else hi = mid
            }
            val leavesMs = ((hi - 2_440_587.5) * 86_400_000.0).toLong()
            val house = readerSign?.let { SIGNS.indexOf(it.trim().replaceFirstChar(Char::uppercase)) }
                ?.takeIf { it >= 0 }?.let { ((s0 - it + 12) % 12) + 1 }
            MoonStay(
                sign = SIGNS[s0],
                house = house,
                houseWords = house?.let { HOUSE_WORDS[it] },
                leaves = Instant.ofEpochMilli(leavesMs).atZone(zone),
                nextSign = SIGNS[(s0 + 1) % 12],
            )
        }.getOrNull()

    /** Mercury, Venus and Mars, when they are moving backwards today, with the sign they are in. */
    fun retrogrades(nowMs: Long = System.currentTimeMillis()): List<Pair<String, String>> = runCatching {
        val jd = PlanetaryTransitEngine.julianDay(nowMs)
        listOf("Mercury", "Venus", "Mars").mapNotNull { name ->
            val lon = PlanetaryTransitEngine.tropicalLongitudeOf(name, jd) ?: return@mapNotNull null
            if (PlanetaryTransitEngine.tropicalSpeed(name, jd) < 0) name to SIGNS[signIndex(lon)] else null
        }
    }.getOrDefault(emptyList())

    /** "until 4:12 PM tomorrow", "until 9:40 tonight", "until Thursday, 6:05 AM". */
    fun untilPhrase(leaves: ZonedDateTime, now: ZonedDateTime = ZonedDateTime.now(leaves.zone)): String {
        val time = leaves.format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))
        val days = ChronoUnit.DAYS.between(now.toLocalDate(), leaves.toLocalDate())
        return when {
            days == 0L && leaves.hour >= 18 -> "until $time tonight"
            days == 0L -> "until $time today"
            days == 1L -> "until $time tomorrow"
            else -> "until ${leaves.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH)}, $time"
        }
    }

    private fun signIndex(lon: Double): Int = (((lon % 360.0) + 360.0) % 360.0 / 30.0).toInt().coerceIn(0, 11)
}
