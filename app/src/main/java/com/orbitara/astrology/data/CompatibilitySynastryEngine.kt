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
        val overallScore: Int,
        val coreResonance: String,
        val gravitationalArchetype: String,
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
        fallbackUserSign: String = "Aries",
        fallbackPartnerSign: String = "Libra",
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

        val userSun = userPlacements["Sun"]?.sign ?: fallbackUserSign
        val partnerSun = partnerPlacements["Sun"]?.sign ?: fallbackPartnerSign
        val userMoon = userPlacements["Moon"]?.sign ?: fallbackUserSign
        val partnerMoon = partnerPlacements["Moon"]?.sign ?: fallbackPartnerSign

        val baseReading = CompatibilityEngine.read(
            userSign = userSun,
            partnerSign = partnerSun,
            userDay = safeUserDay,
            userMonth = safeUserMonth,
            partnerDay = safePartnerDay,
            partnerMonth = safePartnerMonth,
        )

        var scoreBonus = 0
        for (asp in aspects) {
            when (asp.aspectName) {
                "Trine" -> scoreBonus += 2
                "Sextile" -> scoreBonus += 1
                "Conjunction" -> scoreBonus += if (asp.planetA == "Saturn" || asp.planetB == "Saturn") -1 else 2
                "Square" -> scoreBonus -= 1
                "Opposition" -> scoreBonus += 0
            }
        }
        val finalScore = (baseReading.overall + scoreBonus).coerceIn(68, 98)

        val archetype = determineArchetype(userSun, partnerSun, userMoon, partnerMoon, combinedElem)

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
        )
    }

    private fun determineArchetype(
        sunA: String,
        sunB: String,
        moonA: String,
        moonB: String,
        elem: ElementTally,
    ): String {
        return when {
            elem.water >= 5 -> "The Ocean Sanctuary • Deep Intuitive Resonance"
            elem.fire >= 5 -> "The Solar Forge • High Creative Catalyst"
            elem.earth >= 5 -> "The Stone Foundation • Generational Endurance"
            elem.air >= 5 -> "The Open Horizon • Intellectual & Conceptual Fellowship"
            else -> "The Sacred Polarity • Dynamic Elemental Harmony"
        }
    }

    // ── Aspect Interpretations ───────────────────────────────────────────────────

    private fun conjunctionMeaning(b1: String, b2: String, s1: String, s2: String): String {
        return when {
            b1 == "Sun" && b2 == "Sun" -> "Shared core vitality and identity. You mirror each other's central desires and blind spots with immediate familiarity."
            (b1 == "Sun" && b2 == "Moon") || (b1 == "Moon" && b2 == "Sun") -> "The classic marriage of conscious will and subconscious comfort. One person's presence naturally soothes the other."
            (b1 == "Venus" && b2 == "Mars") || (b1 == "Mars" && b2 == "Venus") -> "Potent physical and magnetic attraction. The desire instinct and aesthetic romantic style lock into immediate resonance."
            (b1 == "Mercury" && b2 == "Mercury") -> "Effortless conversational flow. You speak with a similar cognitive cadence, requiring very little translation."
            b1 == "Moon" && b2 == "Moon" -> "Profound emotional safety. Your emotional recovery rhythms and vulnerability thresholds operate in deep harmony."
            b1 == "Saturn" || b2 == "Saturn" -> "A solemn, stabilizing gravitational anchor. You treat commitments with weight, though fear of letdown must be spoken aloud."
            else -> "Direct fusion of energies in $s1. An unmistakable focal point of intensity in this partnership."
        }
    }

    private fun sextileMeaning(b1: String, b2: String, s1: String, s2: String): String {
        return "Cooperative flow between $b1 in $s1 and $b2 in $s2. Generates open doors of communication, mutual encouragement, and gentle camaraderie."
    }

    private fun squareMeaning(b1: String, b2: String, s1: String, s2: String): String {
        return when {
            (b1 == "Mars" && b2 == "Mars") -> "Assertiveness collision. You defend yourselves with differing speeds; arguments ignite when either person feels rushed or unheard."
            (b1 == "Sun" && b2 == "Moon") || (b1 == "Moon" && b2 == "Sun") -> "Internal friction between one person's public ambition and the other's domestic emotional pace. Requires explicit pacing agreements."
            else -> "Creative friction between $b1 and $b2. Demands deliberate maturity and translation, but builds profound long-term character."
        }
    }

    private fun trineMeaning(b1: String, b2: String, s1: String, s2: String): String {
        return when {
            b1 == "Moon" && b2 == "Moon" -> "Unspoken emotional telepathy. You naturally understand each other's silent moods without demanding explanations."
            (b1 == "Venus" && b2 == "Mars") || (b1 == "Mars" && b2 == "Venus") -> "Organic romantic ease. Affection and desire feed one another without awkward hesitation or game-playing."
            (b1 == "Mercury" && b2 == "Jupiter") || (b1 == "Jupiter" && b2 == "Mercury") -> "Expansive intellectual trust. Conversations feel uplifting, visionary, and mutually validating."
            else -> "Natural grace between $b1 in $s1 and $b2 in $s2. What costs other couples endless negotiation flows between you like water."
        }
    }

    private fun oppositionMeaning(b1: String, b2: String, s1: String, s2: String): String {
        return when {
            (b1 == "Venus" && b2 == "Mars") || (b1 == "Mars" && b2 == "Venus") -> "Electrifying polarity. You hold opposing ends of the desire spectrum, creating perpetual attraction that requires conscious tending."
            b1 == "Sun" && b2 == "Sun" -> "Opposite signs. You hold the exact qualities the other dropped in early life. A lifelong mirror of growth."
            else -> "Dynamic balancing axis between $b1 and $b2. Calls for alternating leadership rather than simultaneous dominance."
        }
    }
}
