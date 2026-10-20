package com.orbitara.astrology.data

import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.floor

/**
 * Keeps daily headlines concrete.
 *
 * Mirror of backend/functions/src/services/headlineGuard.js — keep the word list and the
 * situations in step. A headline names a concrete life situation and a timing in about eight
 * words ("Say the hard thing before Thursday"), never mood poetry ("Serene Alignment & Luminous
 * Inner Peace"). Vague titles are replaced by a deterministic one built from the day's Moon:
 * its Western house from the reader's sign picks the situation, its sign exit picks the timing.
 */
object HeadlineGuard {

    /** "About 8": one word of slack so "after 3 PM" timings fit. */
    const val MAX_WORDS = 9

    private val VAGUE_WORDS = listOf(
        "serene", "serenity", "luminous", "cosmic", "cosmos", "alignment", "aligned", "harmony",
        "harmonious", "harmonic", "radiant", "radiance", "ethereal", "celestial", "energy",
        "energies", "abundance", "journey", "equilibrium", "tranquil", "tranquility", "divine",
        "mystical", "mystic", "sacred", "soulful", "transcendent", "awakening", "vibration",
        "vibrations", "manifest", "manifestation", "universe", "sovereign", "resonance", "elevated",
        "elevation", "tapestry", "realm", "inner\\s+peace",
    )
    private val VAGUE_RE = Regex("\\b(?:${VAGUE_WORDS.joinToString("|")})\\b", RegexOption.IGNORE_CASE)
    private val ABSTRACT_RE = Regex("^[a-z-]{4,}(?:ity|ness|ence|ance|ment|tion|sion|ism|hood|dom)$", RegexOption.IGNORE_CASE)
    private val CONNECTOR_RE = Regex("^(?:and|of|in|&|the|a|to)$", RegexOption.IGNORE_CASE)

    fun isVague(title: String?): Boolean {
        val t = title?.trim().orEmpty()
        if (t.isEmpty()) return true
        val words = t.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size > MAX_WORDS) return true
        if (t.contains('&') || t.contains('+')) return true
        if (VAGUE_RE.containsMatchIn(t)) return true
        if (words.count { ABSTRACT_RE.matches(it.replace(Regex("[^A-Za-z-]"), "")) } >= 2) return true
        val labelStack = words.size >= 3 &&
            words.all { it.first().isUpperCase() || CONNECTOR_RE.matches(it) } &&
            Regex("\\band\\b", RegexOption.IGNORE_CASE).containsMatchIn(t)
        return labelStack
    }

    private val SIGNS = listOf(
        "aries", "taurus", "gemini", "cancer", "leo", "virgo",
        "libra", "scorpio", "sagittarius", "capricorn", "aquarius", "pisces",
    )

    /** What to do, by the Moon's house from the sign. Each at most 5 words. */
    private val HOUSE_SITUATION = mapOf(
        1 to "Put your own plan first",
        2 to "Check where your money goes",
        3 to "Send the message you delayed",
        4 to "Make home feel easy again",
        5 to "Make room for some fun",
        6 to "Clear one small nagging task",
        7 to "Speak plainly with someone close",
        8 to "Say the true thing gently",
        9 to "Learn one new thing",
        10 to "Let your effort be seen",
        11 to "Call back a waiting friend",
        12 to "Rest more than you think",
    )

    private const val MOON_DEG_PER_DAY = 13.18

    private fun weekdayAfter(date: LocalDate, days: Long): String =
        date.plusDays(days).dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }

    /** Deterministic concrete headline from the Moon at noon UTC on [date]. */
    fun concreteFallback(sign: String?, date: LocalDate = LocalDate.now()): String {
        val signIndex = SIGNS.indexOf(sign?.trim()?.lowercase().orEmpty())
        val noonMs = date.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val moonLon = PlanetaryTransitEngine.norm360(
            PlanetaryTransitEngine.moonLongitude(PlanetaryTransitEngine.julianDay(noonMs))
        )
        val moonSign = floor(moonLon / 30.0).toInt().coerceIn(0, 11)
        val house = if (signIndex >= 0) {
            ((moonSign - signIndex) % 12 + 12) % 12 + 1
        } else {
            (date.dayOfYear % 12) + 1
        }
        if (house == 12) return "${HOUSE_SITUATION.getValue(12)} tonight"
        val daysLeft = (30.0 - moonLon % 30.0) / MOON_DEG_PER_DAY
        val timing = when {
            daysLeft < 0.45 -> "before this evening"
            daysLeft < 1.45 -> "before tomorrow night"
            else -> "before ${weekdayAfter(date, floor(daysLeft + 0.5).toLong())}"
        }
        return "${HOUSE_SITUATION.getValue(house)} $timing"
    }

    /** [title] if concrete, otherwise [concreteFallback]. */
    fun ensureConcrete(title: String?, sign: String?, date: LocalDate = LocalDate.now()): String {
        val t = title?.trim()?.trimEnd('.', '!').orEmpty()
        return if (isVague(t)) concreteFallback(sign, date) else t
    }
}
