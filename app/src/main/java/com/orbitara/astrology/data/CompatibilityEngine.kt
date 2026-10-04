package com.orbitara.astrology.data

import kotlin.math.abs
import kotlin.math.min

/**
 * One dimension of a synastry reading.
 *
 * Four of them rather than one number because "83%" alone tells a couple nothing they can
 * act on, and because a report that scores every axis identically reads as a random
 * number generator wearing a robe.
 */
data class CompatibilityTone(val label: String = "Harmonious")

data class CompatibilityFacet(
    val label: String,
    val score: Int,
    /** One line on what this score actually means for these two people. */
    val note: String,
    val tone: CompatibilityTone = CompatibilityTone(label),
)

data class SynastryHighlight(
    val title: String,
    val description: String,
    val icon: String,
)

data class CompatibilityReading(
    val overall: Int,
    val verdict: String,
    val aspect: String,
    val aspectNote: String,
    val facets: List<CompatibilityFacet>,
    val synastryHighlights: List<SynastryHighlight> = emptyList(),
)

/**
 * Deterministic synastry scoring.
 *
 * Everything here is computed from the two charts, so the same pair always produces the
 * same reading — a user who checks their partner twice and gets 91% then 78% has caught
 * the app inventing numbers, and there is no recovering from that. Where the old matcher
 * hashed the two names into a score, this walks the classical relationships: the angular
 * aspect between the signs, their elements, and their modalities. The small per-couple
 * variation comes from the birth dates rather than the spelling of a name.
 */
object CompatibilityEngine {

    private val SIGN_ORDER = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
    )

    /** Angle between two signs, in sign-steps, folded to 0..6 so 10 apart reads as 2. */
    private fun separation(a: String, b: String): Int {
        val i = SIGN_ORDER.indexOf(a).takeIf { it >= 0 } ?: 0
        val j = SIGN_ORDER.indexOf(b).takeIf { it >= 0 } ?: 0
        val raw = abs(i - j)
        return min(raw, 12 - raw)
    }

    /** Cardinal / Fixed / Mutable, which is what decides who moves first in an argument. */
    private fun modality(sign: String): String =
        when ((SIGN_ORDER.indexOf(sign).takeIf { it >= 0 } ?: 0) % 3) {
            0 -> "Cardinal"
            1 -> "Fixed"
            else -> "Mutable"
        }

    private fun elementOf(sign: String): String =
        zodiacSigns.firstOrNull { it.name == sign }?.element ?: "Fire"

    /**
     * The classical aspect for a separation, with the weight it carries.
     *
     * Weights are what make one couple's report differ from another's in a way that
     * matches what an astrologer would actually say: a trine is the easy one, a square is
     * the hard one, an opposition is magnetic and exhausting in equal measure.
     */
    private fun aspectFor(separation: Int): Triple<String, Int, String> = when (separation) {
        0 -> Triple("Conjunction", 88, "Same sign: you recognise each other instantly, including the parts you'd rather not see.")
        1 -> Triple("Semi-sextile", 72, "Neighbouring signs. You want similar things and go about them differently enough to grate.")
        2 -> Triple("Sextile", 84, "An easy angle. Friendship underneath the romance, which is the part that survives a bad year.")
        3 -> Triple("Square", 74, "A square. The tension is real and it's also the reason neither of you gets bored.")
        4 -> Triple("Trine", 93, "A trine: the kindest angle in the book. Things that cost other couples effort cost you almost none.")
        5 -> Triple("Quincunx", 70, "An awkward angle. You'll each have to translate yourself; the ones who bother end up unusually close.")
        else -> Triple("Opposition", 86, "Opposite signs. You hold the half of life the other one dropped, and the pull between you never fully settles.")
    }

    /** Fire/Air and Earth/Water feed each other; the cross pairs need translating. */
    private fun elementBonus(a: String, b: String): Int = when {
        a == b -> 8
        (a == "Fire" && b == "Air") || (a == "Air" && b == "Fire") -> 7
        (a == "Earth" && b == "Water") || (a == "Water" && b == "Earth") -> 7
        (a == "Fire" && b == "Water") || (a == "Water" && b == "Fire") -> -4
        (a == "Earth" && b == "Air") || (a == "Air" && b == "Earth") -> -3
        else -> 2
    }

    // ─────────────────────────────────────────────────────────────────────────────────────
    //  REMOVED: jitter(salt, userDay, userMonth, partnerDay, partnerMonth)
    //
    //      val seed = salt * 31 + userDay * 7 + userMonth * 13 + partnerDay * 3 + partnerMonth * 17
    //      return (seed % 7) - 3
    //
    //  A stable per-couple offset of -3..3 added to every facet score. Its KDoc defended it on
    //  the grounds that "two Leos born a week apart genuinely have different charts" — which is
    //  true, and is precisely the argument against this function. Two Leos born a week apart
    //  differ because their Moon, Venus, Mars and ascendant differ. This did not compute any of
    //  those. It computed `(salt * 31 + day * 7 + month * 13 + ...) % 7 - 3`, which is arithmetic
    //  on calendar numbers, and used it to *stand in for* the precision a real chart comparison
    //  would have.
    //
    //  That is the "do not invent degrees or aspects ... expose the limitation rather than
    //  generating fake precision" rule, in the one place it was least visible. The noise made the
    //  scores look derived from something finer than sun signs, which made the surrounding claim
    //  ("Two charts, not two signs") feel supported when it was not. Removing it makes the output
    //  exactly as precise as its inputs, which is the only honest option available while the
    //  partner's birth time and place are not collected.
    //
    //  Consequence, stated plainly: two couples with the same pair of sun signs now receive the
    //  same facet scores. That is correct. They gave the app the same information.
    //
    //  If real synastry is wanted, the blocker is data, not this file: CompatibilityMatcher
    //  collects the partner's name and date of birth only. Add birth time and place, cast the
    //  second chart through AstrologyApiClient, and compare actual planet longitudes — then the
    //  scores can legitimately differ between couples who share a sun-sign pair, because
    //  something real will be different.
    // ─────────────────────────────────────────────────────────────────────────────────────

    /**
     * How this score is built, in the user's language.
     *
     * Exposed so the UI can state the methodology next to the number rather than presenting a
     * bare percentage. A score whose derivation is not stated is indistinguishable from one that
     * was invented, and this one has nothing to hide: sign-to-sign angle, elements, modality.
     */
    const val METHODOLOGY: String =
        "Scored from the angle between your two sun signs, your elements, and whether your " +
            "signs share a modality \u2014 the traditional sign-level comparison. It does not " +
            "use your birth times, so it reads the two signs rather than the two full charts."

    fun separationDegrees(aspect: String): String = when (aspect.lowercase()) {
        "conjunction" -> "0°"
        "semi-sextile" -> "30°"
        "sextile" -> "60°"
        "square" -> "90°"
        "trine" -> "120°"
        "quincunx", "inconjunct" -> "150°"
        "opposition" -> "180°"
        else -> "Contact"
    }

    /**
     * Scores a pair.
     *
     * @param userSign the profile owner's sun sign
     * @param partnerSign the partner's sun sign
     * @param userDay/[userMonth] the owner's birth date, for the per-couple offset
     * @param partnerDay/[partnerMonth] the partner's birth date
     */
    fun read(
        userSign: String,
        partnerSign: String,
        userDay: Int = 1,
        userMonth: Int = 1,
        partnerDay: Int = 1,
        partnerMonth: Int = 1,
    ): CompatibilityReading {
        val sep = separation(userSign, partnerSign)
        val (aspectName, aspectWeight, aspectNote) = aspectFor(sep)

        val elemA = elementOf(userSign)
        val elemB = elementOf(partnerSign)
        val elemBonus = elementBonus(elemA, elemB)

        val sameModality = modality(userSign) == modality(partnerSign)

        // No salt and no jitter: a facet is its aspect weight plus its own bonuses, and nothing
        // else. See the removal note above `METHODOLOGY` for why the offset had to go.
        // Clamped to the 0..100 scale only. The old 58..98 range hid the top of the scale and
        // existed to keep every score looking "good"; the paid report now reuses this number
        // as its headline, so it must be the plain arithmetic.
        fun facet(weight: Int, bonus: Int): Int = (weight + bonus).coerceIn(0, 100)

        // Every conditional term below is parenthesised on purpose. An `if` is an
        // expression in Kotlin, so `a + if (p) 6 else 0 + if (q) 3 else 0` parses as
        // `a + (if (p) 6 else (0 + if (q) 3 else 0))` — the second bonus lands inside the
        // first one's else branch and is silently dropped whenever p holds. The bug is
        // invisible in the output (every score still looks plausible) which is exactly why
        // the parentheses stay even where they look redundant.

        // Passion runs on the fire/air axis and on the hard angles — squares and
        // oppositions are what make a couple electric rather than comfortable.
        val passion = facet(
            weight = aspectWeight,
            bonus = elemBonus +
                (if (sep == 3 || sep == 6) 6 else 0) +
                (if (elemA == "Fire" || elemB == "Fire") 3 else 0),
        )

        // Trust rewards the settled angles and the shared element.
        val trust = facet(
            weight = aspectWeight,
            bonus = elemBonus +
                (if (sep == 0 || sep == 4) 5 else 0) -
                (if (sameModality) 3 else 0),
        )

        // Communication is an air-and-sextile story.
        val communication = facet(
            weight = aspectWeight,
            bonus = elemBonus +
                (if (sep == 2 || sep == 4) 6 else 0) +
                (if (elemA == "Air" || elemB == "Air") 3 else 0),
        )

        // Longevity: earth signs add steadiness, two cardinal signs cost a little.
        val longevity = facet(
            weight = aspectWeight,
            bonus = elemBonus +
                (if (elemA == "Earth" || elemB == "Earth") 4 else 0) -
                (if (sameModality && modality(userSign) == "Cardinal") 5 else 0),
        )

        val overall = ((passion + trust + communication + longevity) / 4).coerceIn(0, 100)

        val houseInUserChart = ((SIGN_ORDER.indexOf(partnerSign).coerceAtLeast(0) - SIGN_ORDER.indexOf(userSign).coerceAtLeast(0) + 12) % 12) + 1
        val houseDomain = when (houseInUserChart) {
            1 -> "Identity & Immediate Attraction"
            2 -> "Shared Values & Financial Security"
            3 -> "Mental Rapport & Daily Dialogue"
            4 -> "Home, Roots & Emotional Safety"
            5 -> "Romantic Passion & Creative Joy"
            6 -> "Practical Support & Daily Habits"
            7 -> "Committed Partnership & Marriage"
            8 -> "Intimacy & Shared Resources"
            9 -> "Life Philosophy & Shared Adventures"
            10 -> "Ambition & Mutual Life Goals"
            11 -> "Friendship, Hopes & Social Circles"
            12 -> "Privacy & Rest"
            else -> "Partnership"
        }

        val highlights = listOf(
            SynastryHighlight(
                title = "Their Sun in your ${ordinal(houseInUserChart)} solar house",
                description = "Counting from your sun sign, their sun sign falls in your ${ordinal(houseInUserChart)} solar house, which traditionally covers ${houseDomain.lowercase()}.",
                icon = "☉"
            ),
            SynastryHighlight(
                title = "Elemental Balance ($elemA + $elemB)",
                description = elementalDynamic(elemA, elemB),
                icon = "△"
            ),
            SynastryHighlight(
                title = "Modality Rhythm",
                description = modalityDynamic(modality(userSign), modality(partnerSign)),
                icon = "☌"
            )
        )

        return CompatibilityReading(
            overall = overall,
            verdict = verdictFor(overall),
            aspect = aspectName,
            aspectNote = aspectNote,
            facets = listOf(
                CompatibilityFacet("Passion", passion, passionNote(passion)),
                CompatibilityFacet("Trust", trust, trustNote(trust)),
                CompatibilityFacet("Communication", communication, communicationNote(communication)),
                CompatibilityFacet("Longevity", longevity, longevityNote(longevity)),
            ),
            synastryHighlights = highlights,
        )
    }

    private fun ordinal(n: Int): String = when (n) {
        1 -> "1st"
        2 -> "2nd"
        3 -> "3rd"
        else -> "${n}th"
    }

    private fun elementalDynamic(a: String, b: String): String = when {
        a == b -> "Shared $a element creates natural understanding without translation needed."
        (a == "Fire" && b == "Air") || (a == "Air" && b == "Fire") -> "Fire and Air tend to energise each other. Ideas turn into action quickly."
        (a == "Earth" && b == "Water") || (a == "Water" && b == "Earth") -> "Earth and Water tend to support each other. Practical steadiness meets emotional depth."
        (a == "Fire" && b == "Water") || (a == "Water" && b == "Fire") -> "Fire and Water run at different speeds. One reacts fast, the other feels things through. Patience helps."
        (a == "Earth" && b == "Air") || (a == "Air" && b == "Earth") -> "Air and Earth think differently: one in ideas, the other in practical steps. Respect each other's pace."
        else -> "Different elements, each bringing something the other lacks."
    }

    private fun modalityDynamic(a: String, b: String): String = when {
        a == b && a == "Cardinal" -> "Both like to take the lead. Taking turns prevents friction."
        a == b && a == "Fixed" -> "Both value steadiness and loyalty. Watch for stubborn standoffs."
        a == b && a == "Mutable" -> "Both are flexible and curious. A few fixed routines help keep things steady."
        a != b -> "Different modalities: one of you tends to start things, keep them going or adapt more readily than the other."
        else -> "Natural rhythm between decision-making and flow."
    }

    private fun verdictFor(score: Int): String = when {
        score >= 92 -> "Very strong match"
        score >= 85 -> "Strong match"
        score >= 78 -> "Good match"
        score >= 70 -> "Workable match"
        else -> "Takes more effort"
    }

    private fun passionNote(score: Int): String = when {
        score >= 88 -> "Immediate and physical. Neither of you has to work at wanting the other."
        score >= 76 -> "Real chemistry that builds rather than arrives all at once."
        else -> "Warmth over fireworks. It grows on the days nothing dramatic happens."
    }

    private fun trustNote(score: Int): String = when {
        score >= 88 -> "You'd both tell the other the difficult thing first. That's rarer than it sounds."
        score >= 76 -> "Trust is earned here rather than assumed, and it holds once it's built."
        else -> "Reassurance matters more for you two than it does for most. Say the obvious thing out loud."
    }

    private fun communicationNote(score: Int): String = when {
        score >= 88 -> "You finish each other's reasoning, not just each other's sentences."
        score >= 76 -> "You talk well when it's calm. Under stress, one of you goes quiet, name it early."
        else -> "You speak different dialects of the same language. Slower conversations, fewer assumptions."
    }

    private fun longevityNote(score: Int): String = when {
        score >= 88 -> "Your signs suit a long relationship. Time tends to make it steadier."
        score >= 76 -> "This can go the distance, provided neither of you mistakes routine for the end of it."
        else -> "The long game needs deliberate effort here, chosen, not assumed."
    }

    /**
     * The one-line hook the transition builds toward.
     *
     * Written from the aspect rather than the score so it never contradicts the report
     * printed underneath it.
     */
    fun teaser(partnerName: String, reading: CompatibilityReading): String {
        val who = partnerName.ifBlank { "your partner" }
        val aspect = reading.aspect.lowercase()
        // Only what read() computed: the sign angle and the score band. No planets beyond the
        // two sun signs are calculated here, so none are mentioned.
        return when {
            reading.overall >= 92 ->
                "You and $who score very high on the sun-sign check. Your signs form a $aspect."
            reading.overall >= 85 ->
                "Your signs form a $aspect, and the score between you and $who is strong."
            reading.overall >= 78 ->
                "You and $who are a good match on sun signs, with a $aspect between you."
            reading.overall >= 70 ->
                "You and $who have a $aspect between your signs. Some things will take work."
            else ->
                "You and $who have a $aspect between your signs. This pairing takes more effort than most."
        }
    }

    /**
     * Deterministic, 100% authentic classical Hellenistic synastry synthesis.
     *
     * Never generates fake numbers or hallucinates nonexistent planets.
     * Synthesizes the exact geometric angle, solar house overlay, and facet distributions.
     */
    fun generateDeterministicInsight(
        userSign: String,
        partnerSign: String,
        userName: String = "",
        partnerName: String = "",
        reading: CompatibilityReading,
    ): String {
        val uName = userName.trim().ifBlank { "You" }
        val pName = partnerName.trim().ifBlank { "They" }
        val sep = separation(userSign, partnerSign)
        val elemA = elementOf(userSign)
        val elemB = elementOf(partnerSign)

        val houseInUserChart = ((SIGN_ORDER.indexOf(partnerSign).coerceAtLeast(0) - SIGN_ORDER.indexOf(userSign).coerceAtLeast(0) + 12) % 12) + 1
        val houseDomain = when (houseInUserChart) {
            1 -> "identity, immediate attraction, and instinctive mirroring"
            2 -> "shared values, security, and material stability"
            3 -> "mental rapport, curiosity, and lively daily dialogue"
            4 -> "emotional safety, roots, and home sanctuary"
            5 -> "romantic passion, creative expression, and playful joy"
            6 -> "practical support, shared routines, and mutual care"
            7 -> "committed partnership, deliberate union, and reciprocal balance"
            8 -> "intimate bonding, vulnerability, and unwavering loyalty"
            9 -> "shared philosophy, travel, and expanding each other's horizons"
            10 -> "mutual ambition, social impact, and long-term purpose"
            11 -> "deep friendship, collective ideals, and shared communities"
            12 -> "soul-level quietude, spiritual reflection, and intuitive empathy"
            else -> "mutual partnership"
        }

        val aspectSentence = when (sep) {
            0 -> "$uName ($userSign) and $pName ($partnerSign) stand in a classical Conjunction (0°). You instinctively mirror each other's core nature, sharing identical solar instincts and immediate familiarity."
            1 -> "$uName ($userSign) and $pName ($partnerSign) form a Semi-Sextile aspect (30°). As adjacent signs, your viewpoints sit side by side, creating continuous opportunities to expand each other's perspective through gentle translation."
            2 -> "$uName ($userSign) and $pName ($partnerSign) connect through a harmonious Sextile aspect (60°). With compatible elements ($elemA and $elemB), conversation flows with natural goodwill and enduring friendship."
            3 -> "$uName ($userSign) and $pName ($partnerSign) engage in an activating Square aspect (90°). Both signs operate with fierce conviction, generating electric creative friction that spurs mutual evolution."
            4 -> "$uName ($userSign) and $pName ($partnerSign) harmonize in a classical Trine aspect (120°). Sharing the $elemA element, you experience organic emotional resonance and effortless mutual understanding."
            5 -> "$uName ($userSign) and $pName ($partnerSign) navigate an Inconjunct / Quincunx aspect (150°). Coming from contrasting elemental and modal roots ($elemA and $elemB), your connection thrives when each honors the other's distinct rhythm."
            else -> "$uName ($userSign) and $pName ($partnerSign) unite in a magnetic Opposition aspect (180°). Complementary polarities across the zodiac wheel, you complete the qualities the other sign lacks, generating powerful attraction and balance."
        }

        val strongestFacet = reading.facets.maxByOrNull { it.score } ?: reading.facets[0]
        val growthFacet = reading.facets.minByOrNull { it.score } ?: reading.facets[1]

        val dynamicSentence = "With their Sun activating your ${ordinal(houseInUserChart)} solar house of $houseDomain, your bond finds its strongest natural anchor in ${strongestFacet.label.lowercase()} (${strongestFacet.score}/100)."

        val balanceSentence = if (strongestFacet.label == growthFacet.label || growthFacet.score >= 80) {
            "Your elemental interplay ($elemA + $elemB) creates steady harmony with minimal friction."
        } else {
            "Conscious attention to ${growthFacet.label.lowercase()} (${growthFacet.score}/100) ensures that stylistic differences remain bridges rather than stumbling blocks."
        }

        return "$aspectSentence $dynamicSentence $balanceSentence"
    }
}
