package com.orbitara.astrology.data

import kotlin.math.abs
import kotlin.math.min

/** A qualitative emphasis, not a probability or relationship outcome score. */
enum class CompatibilityTone(val label: String) {
    NATURAL("Natural ease"),
    SUPPORTIVE("Supportive potential"),
    DYNAMIC("Active tension"),
    INTENTIONAL("Needs intention"),
}

/** One dimension of a traditional Sun-sign comparison. */
data class CompatibilityFacet(
    val label: String,
    val tone: CompatibilityTone,
    val note: String,
)

/** A finished sign-level comparison with no fabricated numerical precision. */
data class CompatibilityReading(
    val verdict: String,
    val aspect: String,
    val aspectNote: String,
    val facets: List<CompatibilityFacet>,
)

/**
 * Deterministic, qualitative Sun-sign comparison.
 *
 * Only the two Sun signs are available. The engine therefore interprets their classical
 * sign-to-sign angle, elements and modalities and stops there. It does not manufacture a
 * percentage, partner planets, houses, or a synastry claim from calendar arithmetic.
 */
object CompatibilityEngine {

    private val SIGN_ORDER = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
    )

    private fun separation(a: String, b: String): Int {
        val i = SIGN_ORDER.indexOf(a).takeIf { it >= 0 } ?: 0
        val j = SIGN_ORDER.indexOf(b).takeIf { it >= 0 } ?: 0
        val raw = abs(i - j)
        return min(raw, 12 - raw)
    }

    private fun modality(sign: String): String =
        when ((SIGN_ORDER.indexOf(sign).takeIf { it >= 0 } ?: 0) % 3) {
            0 -> "Cardinal"
            1 -> "Fixed"
            else -> "Mutable"
        }

    private fun elementOf(sign: String): String =
        zodiacSigns.firstOrNull { it.name == sign }?.element ?: "Unknown"

    private data class Aspect(val name: String, val note: String)

    private fun aspectFor(distance: Int): Aspect = when (distance) {
        0 -> Aspect(
            "Conjunction",
            "The same sign can create quick recognition and equally quick blind spots. Similarity is the theme, not a guarantee of agreement.",
        )
        1 -> Aspect(
            "Semi-sextile",
            "Neighbouring signs often approach similar situations from different instincts. Curiosity helps more than assumption.",
        )
        2 -> Aspect(
            "Sextile",
            "This traditional angle is associated with cooperative potential. It still becomes meaningful through what two people actually do.",
        )
        3 -> Aspect(
            "Square",
            "A square is traditionally read as active tension: differences can create momentum or repeated friction depending on how they are handled.",
        )
        4 -> Aspect(
            "Trine",
            "A trine is traditionally associated with ease and familiarity. Ease can support a bond, but it does not replace communication.",
        )
        5 -> Aspect(
            "Quincunx",
            "A quincunx points to different operating styles. Translation and adjustment matter more than instant understanding.",
        )
        else -> Aspect(
            "Opposition",
            "Opposite signs emphasise complement and contrast. The same polarity can feel balancing in one moment and demanding in another.",
        )
    }

    private fun elementsSupport(a: String, b: String): Boolean =
        a == b ||
            (a == "Fire" && b == "Air") || (a == "Air" && b == "Fire") ||
            (a == "Earth" && b == "Water") || (a == "Water" && b == "Earth")

    const val METHODOLOGY: String =
        "Interpreted from the angle between your two Sun signs, their elements and their " +
            "modalities. This is a traditional sign-level reading, not full synastry, a " +
            "probability, or a prediction of relationship success."

    fun read(userSign: String, partnerSign: String): CompatibilityReading {
        val distance = separation(userSign, partnerSign)
        val aspect = aspectFor(distance)
        val firstElement = elementOf(userSign)
        val secondElement = elementOf(partnerSign)
        val sameModality = modality(userSign) == modality(partnerSign)
        val supportiveElements = elementsSupport(firstElement, secondElement)

        val verdict = when {
            distance == 4 && supportiveElements -> "Naturally flowing sign pattern"
            distance == 2 || supportiveElements -> "Supportive sign pattern"
            distance == 3 || distance == 6 -> "Dynamic sign pattern"
            else -> "Growth-oriented sign pattern"
        }

        val passionTone = when {
            distance == 3 || distance == 6 -> CompatibilityTone.DYNAMIC
            firstElement == "Fire" || secondElement == "Fire" -> CompatibilityTone.SUPPORTIVE
            distance == 4 -> CompatibilityTone.NATURAL
            else -> CompatibilityTone.INTENTIONAL
        }
        val trustTone = when {
            supportiveElements && !sameModality -> CompatibilityTone.SUPPORTIVE
            distance == 0 || distance == 4 -> CompatibilityTone.NATURAL
            sameModality -> CompatibilityTone.DYNAMIC
            else -> CompatibilityTone.INTENTIONAL
        }
        val communicationTone = when {
            firstElement == "Air" || secondElement == "Air" || distance == 2 -> CompatibilityTone.SUPPORTIVE
            modality(userSign) == "Mutable" || modality(partnerSign) == "Mutable" -> CompatibilityTone.NATURAL
            distance == 3 -> CompatibilityTone.DYNAMIC
            else -> CompatibilityTone.INTENTIONAL
        }
        val continuityTone = when {
            modality(userSign) == "Fixed" || modality(partnerSign) == "Fixed" -> CompatibilityTone.SUPPORTIVE
            firstElement == "Earth" || secondElement == "Earth" -> CompatibilityTone.NATURAL
            sameModality && modality(userSign) == "Cardinal" -> CompatibilityTone.DYNAMIC
            else -> CompatibilityTone.INTENTIONAL
        }

        return CompatibilityReading(
            verdict = verdict,
            aspect = aspect.name,
            aspectNote = aspect.note,
            facets = listOf(
                CompatibilityFacet(
                    "Attraction",
                    passionTone,
                    "This describes the style of energy traditionally associated with the sign pair; it cannot establish real-world chemistry.",
                ),
                CompatibilityFacet(
                    "Trust",
                    trustTone,
                    "The signs suggest how reassurance may be approached. Trust itself comes from behaviour, history and consent.",
                ),
                CompatibilityFacet(
                    "Communication",
                    communicationTone,
                    "Element and modality describe conversational tendencies, not what either person will say or feel.",
                ),
                CompatibilityFacet(
                    "Continuity",
                    continuityTone,
                    "This is a sign-level view of pace and consistency, not a forecast of whether a relationship will last.",
                ),
            ),
        )
    }

    fun teaser(partnerName: String, reading: CompatibilityReading): String {
        val who = partnerName.ifBlank { "this person" }
        return "Your signs form a ${reading.aspect.lowercase()} — a traditional pattern worth exploring with $who, not a verdict on the relationship."
    }
}
