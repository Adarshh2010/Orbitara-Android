package com.orbitara.astrology.data

import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.floor

/**
 * Keeps daily headlines concrete.
 *
 * Mirror of backend/functions/src/services/headlineGuard.js — keep the word list and the
 * situations in step. New headlines give a concrete instruction, without an invented deadline.
 * Vague titles are replaced using the Moon house; published concrete titles remain unchanged.
 */
object HeadlineGuard {

    /** "About 8": one word of slack so "after 3 PM" timings fit. */
    const val MAX_WORDS = 9

    private val VAGUE_WORDS = listOf(
        "serene", "serenity", "luminous", "cosmic", "cosmos", "alignment", "aligned", "harmony",
        "harmonious", "harmonic", "radiant", "radiance", "ethereal", "celestial", "energy",
        "energies", "abundance", "journey", "equilibrium", "tranquil", "tranquility", "divine",
        "mystical", "mystic", "sacred", "soulful", "transcendent", "awakening", "vibration",
        "vibrations", "universe", "sovereign", "resonance", "elevated",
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
        2 to "Check one bill or payment",
        3 to "Send the message you delayed",
        4 to "Fix one thing at home",
        5 to "Make a plan for fun",
        6 to "Clear one nagging work task",
        7 to "Speak plainly with your partner",
        8 to "Settle a shared money question",
        9 to "Ask a mentor one question",
        10 to "Pitch your boss one idea",
        11 to "Call back a waiting friend",
        12 to "Go to bed early",
    )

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
        return HOUSE_SITUATION.getValue(house)
    }

    /** [title] if concrete, otherwise [concreteFallback]. */
    fun ensureConcrete(title: String?, sign: String?, date: LocalDate = LocalDate.now()): String {
        val t = title?.trim()?.trimEnd('.', '!').orEmpty()
        return if (isVague(t)) concreteFallback(sign, date) else t
    }
}
