package com.orbitara.astrology.data

import kotlin.math.abs
import kotlin.math.floor

/**
 * Astronomical synastry calculation engine for the 30-Page Compatibility Blueprint Dossier.
 *
 * Grounded in real celestial mechanics:
 * 1. Solves Kepler's equations and Meeus ephemeris via [PlanetaryTransitEngine] for both partners.
 * 2. Determines exact sidereal longitudes and signs for Sun, Moon, Mercury, Venus, Mars, Jupiter, Saturn.
 * 3. Identifies major synastry cross-aspects: Conjunctions (0°), Sextiles (60°), Squares (90°),
 *    Trines (120°), and Oppositions (180°) with classical astrological orbs.
 * 4. Tallies elemental balance (Fire, Earth, Air, Water) and modality balance (Cardinal, Fixed, Mutable).
 * 5. Translates celestial geometry into 30 deeply grounded, practical, human-centered chapters.
 */
object CompatibilitySynastryEngine {

    data class PlanetPlacement(
        val name: String,
        val sign: String,
        val degreeInSign: Double,
        val longitude: Double,
        val element: String,
        val modality: String,
    )

    data class SynastryAspect(
        val planetA: String,
        val planetB: String,
        val aspectName: String,
        val angleDeg: Double,
        val orbDeg: Double,
        val nature: String, // Harmonious, Dynamic, Magnetic, Grounding
        val interpretation: String,
    )

    data class ElementTally(
        val fire: Int,
        val earth: Int,
        val air: Int,
        val water: Int,
    )

    data class ModalityTally(
        val cardinal: Int,
        val fixed: Int,
        val mutable: Int,
    )

    data class SynastryProfile(
        val userName: String,
        val partnerName: String,
        val userPlacements: Map<String, PlanetPlacement>,
        val partnerPlacements: Map<String, PlanetPlacement>,
        val keyAspects: List<SynastryAspect>,
        val userElements: ElementTally,
        val partnerElements: ElementTally,
        val combinedElements: ElementTally,
        val userModalities: ModalityTally,
        val partnerModalities: ModalityTally,
        /**
         * The headline score. Identical to the free compatibility screen's number for the same
         * pair: [CompatibilityEngine.read] on the two **Western** sun signs ([scoreUserSign],
         * [scorePartnerSign]). The placements above are sidereal and are not used for it.
         */
        val overallScore: Int,
        val coreResonance: String,
        val gravitationalArchetype: String,
        /** Western (tropical) sun signs the headline score was computed from. */
        val scoreUserSign: String = "",
        val scorePartnerSign: String = "",
    )

    private val SIGN_ELEMENTS = mapOf(
        "Aries" to "Fire", "Leo" to "Fire", "Sagittarius" to "Fire",
        "Taurus" to "Earth", "Virgo" to "Earth", "Capricorn" to "Earth",
        "Gemini" to "Air", "Libra" to "Air", "Aquarius" to "Air",
        "Cancer" to "Water", "Scorpio" to "Water", "Pisces" to "Water",
    )

    private val SIGN_MODALITIES = mapOf(
        "Aries" to "Cardinal", "Cancer" to "Cardinal", "Libra" to "Cardinal", "Capricorn" to "Cardinal",
        "Taurus" to "Fixed", "Leo" to "Fixed", "Scorpio" to "Fixed", "Aquarius" to "Fixed",
        "Gemini" to "Mutable", "Virgo" to "Mutable", "Sagittarius" to "Mutable", "Pisces" to "Mutable",
    )

    /**
     * Compute Julian Day from year, month, day at 12:00 UTC.
     */
    fun computeJulianDay(year: Int, month: Int, day: Int): Double {
        val y = if (month <= 2) year - 1 else year
        val m = if (month <= 2) month + 12 else month
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5 + 0.5 // 12:00 UTC
    }

    /**
     * Casts planetary positions for a given birth date.
     */
    fun castPositions(year: Int, month: Int, day: Int): Map<String, PlanetPlacement> {
        val jd = computeJulianDay(year, month, day)
        val livePlanets = PlanetaryTransitEngine.currentPositions(jd)
        val result = mutableMapOf<String, PlanetPlacement>()

        for (p in livePlanets) {
            val sign = p.rashiName
            val degInSign = (p.longitude % 30.0 + 30.0) % 30.0
            val elem = SIGN_ELEMENTS[sign] ?: "Fire"
            val mod = SIGN_MODALITIES[sign] ?: "Cardinal"
            result[p.name] = PlanetPlacement(
                name = p.name,
                sign = sign,
                degreeInSign = degInSign,
                longitude = p.longitude,
                element = elem,
                modality = mod,
            )
        }
        return result
    }

    /**
     * Calculates cross-aspects between two sets of planetary positions.
     */
    fun computeAspects(
        userMap: Map<String, PlanetPlacement>,
        partnerMap: Map<String, PlanetPlacement>,
    ): List<SynastryAspect> {
        val aspects = mutableListOf<SynastryAspect>()
        // The Moon is excluded from exact angular aspects because it moves ~13° per day.
        // A noon UTC approximation can be off by ±7°, which is larger than the aspect orb.
        // We cannot honestly claim exact Moon aspects without the partner's actual birth time.
        val bodies = listOf("Sun", "Mercury", "Venus", "Mars", "Jupiter", "Saturn")

        for (b1 in bodies) {
            val p1 = userMap[b1] ?: continue
            for (b2 in bodies) {
                val p2 = partnerMap[b2] ?: continue

                var diff = abs(p1.longitude - p2.longitude) % 360.0
                if (diff > 180.0) diff = 360.0 - diff

                // Conjunction: 0° ± 8°
                if (diff <= 8.0) {
                    aspects.add(
                        SynastryAspect(
                            planetA = b1, planetB = b2,
                            aspectName = "Conjunction", angleDeg = diff, orbDeg = diff,
                            nature = "Magnetic & Merging",
                            interpretation = conjunctionMeaning(b1, b2, p1.sign, p2.sign),
                        )
                    )
                }
                // Sextile: 60° ± 6°
                else if (abs(diff - 60.0) <= 6.0) {
                    val orb = abs(diff - 60.0)
                    aspects.add(
                        SynastryAspect(
                            planetA = b1, planetB = b2,
                            aspectName = "Sextile", angleDeg = diff, orbDeg = orb,
                            nature = "Harmonious & Stimulating",
                            interpretation = sextileMeaning(b1, b2, p1.sign, p2.sign),
                        )
                    )
                }
                // Square: 90° ± 7°
                else if (abs(diff - 90.0) <= 7.0) {
                    val orb = abs(diff - 90.0)
                    aspects.add(
                        SynastryAspect(
                            planetA = b1, planetB = b2,
                            aspectName = "Square", angleDeg = diff, orbDeg = orb,
                            nature = "Frictional & Catalytic",
                            interpretation = squareMeaning(b1, b2, p1.sign, p2.sign),
                        )
                    )
                }
                // Trine: 120° ± 8°
                else if (abs(diff - 120.0) <= 8.0) {
                    val orb = abs(diff - 120.0)
                    aspects.add(
                        SynastryAspect(
                            planetA = b1, planetB = b2,
                            aspectName = "Trine", angleDeg = diff, orbDeg = orb,
                            nature = "Flowing & Effortless",
                            interpretation = trineMeaning(b1, b2, p1.sign, p2.sign),
                        )
                    )
                }
                // Opposition: 180° ± 8°
                else if (abs(diff - 180.0) <= 8.0) {
                    val orb = abs(diff - 180.0)
                    aspects.add(
                        SynastryAspect(
                            planetA = b1, planetB = b2,
                            aspectName = "Opposition", angleDeg = diff, orbDeg = orb,
                            nature = "Polarizing & Magnetic",
                            interpretation = oppositionMeaning(b1, b2, p1.sign, p2.sign),
                        )
                    )
                }
            }
        }
        return aspects
    }

    private fun tallyElements(placements: Map<String, PlanetPlacement>): ElementTally {
        var f = 0; var e = 0; var a = 0; var w = 0
        for ((_, p) in placements) {
            when (p.element) {
                "Fire" -> f++
                "Earth" -> e++
                "Air" -> a++
                "Water" -> w++
            }
        }
        return ElementTally(f, e, a, w)
    }

    private fun tallyModalities(placements: Map<String, PlanetPlacement>): ModalityTally {
        var c = 0; var fix = 0; var m = 0
        for ((_, p) in placements) {
            when (p.modality) {
                "Cardinal" -> c++
                "Fixed" -> fix++
                "Mutable" -> m++
            }
        }
        return ModalityTally(c, fix, m)
    }

    /**
     * Builds the complete synastry profile between user and partner.
     */
    fun buildProfile(
        userName: String,
        partnerName: String,
        userYear: Int,
        userMonth: Int,
        userDay: Int,
        partnerYear: Int,
        partnerMonth: Int,
        partnerDay: Int,
        /**
         * The Western sun sign the free compatibility screen showed for each person. Used only
         * for the headline score, so the report states the same number the buyer already saw.
         * When absent or not a sign name, it is derived from the birth date (Western dates).
         */
        fallbackUserSign: String? = null,
        fallbackPartnerSign: String? = null,
    ): SynastryProfile {
        require(userYear in 1900..2100) { "Invalid user birth year: $userYear" }
        require(userMonth in 1..12) { "Invalid user birth month: $userMonth" }
        require(userDay in 1..31) { "Invalid user birth day: $userDay" }

        require(partnerYear in 1900..2100) { "Invalid partner birth year: $partnerYear" }
        require(partnerMonth in 1..12) { "Invalid partner birth month: $partnerMonth" }
        require(partnerDay in 1..31) { "Invalid partner birth day: $partnerDay" }

        val safeUserYear = userYear
        val safeUserMonth = userMonth
        val safeUserDay = userDay
        val safePartnerYear = partnerYear
        val safePartnerMonth = partnerMonth
        val safePartnerDay = partnerDay

        val userPlacements = castPositions(safeUserYear, safeUserMonth, safeUserDay)
        val partnerPlacements = castPositions(safePartnerYear, safePartnerMonth, safePartnerDay)

        val aspects = computeAspects(userPlacements, partnerPlacements)
        val uElem = tallyElements(userPlacements)
        val pElem = tallyElements(partnerPlacements)
        val combinedElem = ElementTally(
            fire = uElem.fire + pElem.fire,
            earth = uElem.earth + pElem.earth,
            air = uElem.air + pElem.air,
            water = uElem.water + pElem.water,
        )

        val uMod = tallyModalities(userPlacements)
        val pMod = tallyModalities(partnerPlacements)

        // Headline score: the free screen's sun-sign score, on Western signs. The placements
        // cast above are sidereal (Lahiri) and usually sit one sign earlier, so scoring from
        // them gave buyers a different number from the one they had just been shown.
        val scoreUserSign = fallbackUserSign?.takeIf { it in SIGN_ELEMENTS }
            ?: getZodiacByMonth(safeUserMonth, safeUserDay).name
        val scorePartnerSign = fallbackPartnerSign?.takeIf { it in SIGN_ELEMENTS }
            ?: getZodiacByMonth(safePartnerMonth, safePartnerDay).name

        val baseReading = CompatibilityEngine.read(
            userSign = scoreUserSign,
            partnerSign = scorePartnerSign,
            userDay = safeUserDay,
            userMonth = safeUserMonth,
            partnerDay = safePartnerDay,
            partnerMonth = safePartnerMonth,
        )

        // No aspect bonus and no 68 floor: the headline is exactly the free screen's score.
        // The measured aspects are reported in their own chapters instead.
        val finalScore = baseReading.overall

        val archetype = determineArchetype(combinedElem)

        return SynastryProfile(
            userName = userName.ifBlank { "You" },
            partnerName = partnerName.ifBlank { "Them" },
            userPlacements = userPlacements,
            partnerPlacements = partnerPlacements,
            keyAspects = aspects,
            userElements = uElem,
            partnerElements = pElem,
            combinedElements = combinedElem,
            userModalities = uMod,
            partnerModalities = pMod,
            overallScore = finalScore,
            coreResonance = baseReading.verdict,
            gravitationalArchetype = archetype,
            scoreUserSign = scoreUserSign,
            scorePartnerSign = scorePartnerSign,
        )
    }

    /** A plain label for the combined element balance. Callers split on " •". */
    private fun determineArchetype(elem: ElementTally): String {
        return when {
            elem.water >= 5 -> "Leans water • Feeling-led"
            elem.fire >= 5 -> "Leans fire • Action-led"
            elem.earth >= 5 -> "Leans earth • Practical"
            elem.air >= 5 -> "Leans air • Talk-led"
            else -> "Mixed elements • No single element dominates"
        }
    }

    // ── Aspect Interpretations (Co-Star & The Pattern Grade) ─────────────────────

    private fun isPair(b1: String, b2: String, targetA: String, targetB: String): Boolean {
        return (b1.equals(targetA, ignoreCase = true) && b2.equals(targetB, ignoreCase = true)) ||
               (b1.equals(targetB, ignoreCase = true) && b2.equals(targetA, ignoreCase = true))
    }

    private fun conjunctionMeaning(b1: String, b2: String, s1: String, s2: String): String {
        return when {
            isPair(b1, b2, "Sun", "Sun") ->
                "Shared core vitality and purpose. You mirror each other's central identity, strengths, and stubborn blind spots with immediate, uncanny familiarity."
            isPair(b1, b2, "Sun", "Moon") ->
                "A classic pairing of will and feeling. One partner's presence tends to comfort and steady the other."
            isPair(b1, b2, "Sun", "Venus") ->
                "Radiant adoration and warmth. You feel genuinely cherished and aesthetically celebrated in each other's company; affection flows with polite grace."
            isPair(b1, b2, "Sun", "Mars") ->
                "Dynamic kinetic energy and shared ambition. You motivate each other into bold action, though competitive ego flares must be redirected into joint projects."
            isPair(b1, b2, "Sun", "Jupiter") ->
                "Optimism and generosity. Being together tends to widen what you both think is possible, with plenty of laughter and quick forgiveness."
            isPair(b1, b2, "Sun", "Saturn") ->
                "A steadying contact. You take commitments seriously and build things that last, though playfulness may need deliberate effort."
            isPair(b1, b2, "Sun", "Pluto") ->
                "Strong intensity. Small talk does not last long here; this connection tends to change both of you."
            isPair(b1, b2, "Moon", "Moon") ->
                "Emotional safety. You tend to recover from upsets, run a home and open up in similar ways."
            isPair(b1, b2, "Moon", "Venus") ->
                "Tenderness and a calm home life. You both want to comfort each other and make a peaceful shared space."
            isPair(b1, b2, "Moon", "Mars") ->
                "High-voltage raw intimacy. Emotional sparks fly easily; passion is intense, but vulnerability must be treated gently to prevent sudden defensive reactions."
            isPair(b1, b2, "Moon", "Jupiter") ->
                "Emotional generosity. You feel safe sharing hopes out loud, and kindness and humour come easily."
            isPair(b1, b2, "Moon", "Saturn") ->
                "A reliable, loyal contact. Make sure duty does not replace saying kind things out loud."
            isPair(b1, b2, "Moon", "Pluto") ->
                "Deep emotional exposure. This bond touches your most sensitive spots and tends to build fierce loyalty."
            isPair(b1, b2, "Mercury", "Mercury") ->
                "Effortless conversational flow. You speak with a similar cognitive cadence, finishing each other's sentences with very little translation needed."
            isPair(b1, b2, "Mercury", "Venus") ->
                "Charming, diplomatic communication. You speak each other's love language, blending intellect with affectionate compliments and aesthetic taste."
            isPair(b1, b2, "Mercury", "Mars") ->
                "Fast-paced intellectual sparring. Discussions are electric and mentally stimulating, though careful listening must balance the urge to debate."
            isPair(b1, b2, "Mercury", "Jupiter") ->
                "Expansive intellectual trust. Conversations feel uplifting, visionary, and mutually validating, sparking creative ideas and philosophical adventures."
            isPair(b1, b2, "Venus", "Venus") ->
                "Harmonious shared values and romantic taste. You love in the same style, appreciating similar pleasures, art, and pacing of affection without friction."
            isPair(b1, b2, "Venus", "Mars") ->
                "Potent physical and magnetic attraction. The desire instinct and romantic aesthetic lock into immediate, unmistakable resonance."
            isPair(b1, b2, "Venus", "Jupiter") ->
                "Abundant romance and social joy. Generosity and sweetness characterize this bond; you love treating each other and celebrating life's pleasures."
            isPair(b1, b2, "Venus", "Saturn") ->
                "Steadfast romantic loyalty and enduring devotion. Love is demonstrated through dependable acts of care, weathering trials with stoic grace."
            isPair(b1, b2, "Venus", "Pluto") ->
                "Strong attraction and a deep bond. Passionate, and it tends to strip away pretence."
            isPair(b1, b2, "Mars", "Mars") ->
                "Synchronized physical drive and stamina. You tackle goals with shared intensity, requiring clear shared targets so energy doesn't turn inward."
            b1 == "Saturn" || b2 == "Saturn" ->
                "A serious, responsible contact in $s1. It tends to bring maturity and staying power."
            b1 == "Pluto" || b2 == "Pluto" ->
                "An intense contact in $s1. It pushes both of you towards honesty."
            else ->
                "$b1 and $b2 meet in $s1. This is a clear point of shared focus in the relationship."
        }
    }

    private fun sextileMeaning(b1: String, b2: String, s1: String, s2: String): String {
        return when {
            isPair(b1, b2, "Sun", "Moon") ->
                "Cooperative harmony between conscious ambition and emotional comfort. You naturally validate each other's moods and practical goals."
            isPair(b1, b2, "Venus", "Mars") ->
                "Playful romantic ease and physical camaraderie. Flirting, affection, and mutual desire dance together with lighthearted charm."
            isPair(b1, b2, "Mercury", "Mercury") ->
                "Easy intellectual dialogue and mutual curiosity. Collaborative problem-solving flows with pleasant camaraderie."
            isPair(b1, b2, "Sun", "Venus") ->
                "Pleasant social warmth and mutual appreciation. You bring out the best, most courteous manners in each other."
            isPair(b1, b2, "Moon", "Venus") ->
                "Gentle domestic friendliness and warm hospitality. Being around each other feels restorative and emotionally sweet."
            isPair(b1, b2, "Mercury", "Jupiter") ->
                "Uplifting conversations, healthy humor, and constructive planning that expands both of your perspectives."
            isPair(b1, b2, "Venus", "Saturn") ->
                "Quiet romantic loyalty. Affection is grounded in practical dependability and reliable daily thoughtfulness."
            else ->
                "$b1 in $s1 and $b2 in $s2 work well together. It helps communication and mutual encouragement."
        }
    }

    private fun squareMeaning(b1: String, b2: String, s1: String, s2: String): String {
        return when {
            isPair(b1, b2, "Mars", "Mars") ->
                "Assertiveness collision. You defend yourselves with differing speeds; arguments ignite when either person feels rushed, micromanaged, or unheard."
            isPair(b1, b2, "Sun", "Moon") ->
                "Internal friction between one person's public ambition and the other's domestic emotional pace. Demands deliberate pacing agreements."
            isPair(b1, b2, "Sun", "Saturn") ->
                "The duty check vs the spark. One partner's realism can feel like cold critique unless feedback is delivered with explicit warmth."
            isPair(b1, b2, "Sun", "Pluto") ->
                "Power dynamic testing. Clashing over who controls the relationship trajectory; growth arrives through letting down defensive armor."
            isPair(b1, b2, "Moon", "Mars") ->
                "The spark and the sting. Emotional vulnerability easily triggers sudden defensiveness or verbal haste; softness must be actively chosen."
            isPair(b1, b2, "Moon", "Saturn") ->
                "The emotional wall. Fear of vulnerability or feeling scrutinized can cause emotional retreat; never discuss serious commitments when exhausted."
            isPair(b1, b2, "Moon", "Pluto") ->
                "Psychological undertow. Hidden fears of betrayal or control surface quickly; absolute honesty and transparency are essential."
            isPair(b1, b2, "Mercury", "Mercury") ->
                "Cognitive translation required. One thinks in broad intuitive brushstrokes while the other demands concrete proof; respect each other's pacing."
            isPair(b1, b2, "Mercury", "Mars") ->
                "Verbal friction. Lively debates can turn into personal arguments if listening is replaced with quick rebuttals; pause before answering."
            isPair(b1, b2, "Venus", "Mars") ->
                "High chemical friction. Romantic style and raw desire are out of sync in timing or expression, creating passionate push-and-pull dynamics."
            isPair(b1, b2, "Venus", "Saturn") ->
                "Affection hesitation. One person fears being inadequate or unappreciated in love; regular verbal reassurance dissolves the chill."
            isPair(b1, b2, "Venus", "Pluto") ->
                "Intense emotional possessiveness and control triggers. Demands dismantling romantic insecurity through radical honesty."
            else ->
                "$b1 in $s1 and $b2 in $s2 rub against each other. It takes patience and explaining yourselves, and it can make you both stronger."
        }
    }

    private fun trineMeaning(b1: String, b2: String, s1: String, s2: String): String {
        return when {
            isPair(b1, b2, "Moon", "Moon") ->
                "Easy emotional understanding. You tend to read each other's moods without needing explanations."
            isPair(b1, b2, "Venus", "Mars") ->
                "Organic romantic ease. Affection and desire feed one another without awkward hesitation, posturing, or game-playing."
            isPair(b1, b2, "Sun", "Sun") ->
                "Effortless mutual recognition. You respect each other's core life philosophy and naturally celebrate each other's individual triumphs."
            isPair(b1, b2, "Sun", "Moon") ->
                "An easy fit. What one of you works towards, the other tends to support without being asked."
            isPair(b1, b2, "Sun", "Jupiter") ->
                "You bring out each other's generous, optimistic and adventurous side."
            isPair(b1, b2, "Moon", "Venus") ->
                "Tenderness and comfort. You both tend to soothe each other's daily stress."
            isPair(b1, b2, "Moon", "Jupiter") ->
                "Abundant emotional goodwill. You feel emotionally expansive and safe to be totally authentic, laughing easily together."
            isPair(b1, b2, "Mercury", "Mercury") ->
                "Mental wavelength resonance. Ideas, humor, and conceptual shorthand bounce back and forth with delightful velocity."
            isPair(b1, b2, "Mercury", "Jupiter") ->
                "Expansive intellectual trust. Conversations feel uplifting, visionary, and mutually validating, making life feel rich with possibilities."
            isPair(b1, b2, "Venus", "Venus") ->
                "Effortless aesthetic and value harmony. How you value peace, love, finances, and downtime aligns without awkward friction."
            isPair(b1, b2, "Venus", "Saturn") ->
                "Mature commitment. Loyalty feels natural here rather than a burden."
            isPair(b1, b2, "Venus", "Pluto") ->
                "Deep romantic devotion that tends to change both of you."
            else ->
                "$b1 in $s1 and $b2 in $s2 get on easily. Things that need a lot of negotiation for some couples come more easily to you."
        }
    }

    private fun oppositionMeaning(b1: String, b2: String, s1: String, s2: String): String {
        return when {
            isPair(b1, b2, "Venus", "Mars") ->
                "Electrifying magnetic polarity. You hold opposing ends of the romantic spectrum, creating perpetual attraction that requires conscious tending."
            isPair(b1, b2, "Sun", "Sun") ->
                "Opposites. Each of you has qualities the other tends to lack, which can pull you together and wear you out."
            isPair(b1, b2, "Sun", "Moon") ->
                "The full moon dynamic. One holds public ambition while the other anchors private emotional truth; alternating leadership creates balance."
            isPair(b1, b2, "Moon", "Mars") ->
                "The emotional seesaw. Deep passion balanced against reactive sensitivities; directness can feel sharp unless gentle framing is agreed upon."
            isPair(b1, b2, "Mercury", "Mercury") ->
                "Complementary intellects. One focuses on immediate practical details while the other surveys the broader horizon; together you miss nothing."
            isPair(b1, b2, "Sun", "Saturn") ->
                "The boundary checkpoint. Balancing personal freedom against relationship obligations; calls for clear agreements rather than silent assumptions."
            isPair(b1, b2, "Moon", "Pluto") ->
                "A strong emotional pull that asks for honesty and less defensiveness."
            else ->
                "$b1 in $s1 and $b2 in $s2 sit opposite each other. Taking turns to lead works better than both pushing at once."
        }
    }
}
