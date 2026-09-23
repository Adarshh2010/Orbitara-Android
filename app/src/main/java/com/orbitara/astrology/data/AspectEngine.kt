package com.orbitara.astrology.data

import com.orbitara.astrology.R
import kotlin.math.abs

/**
 * Astrological aspects define the geometric angles between planets in the natal chart.
 */
enum class AspectType(
    val angle: Double,
    val maxOrb: Double,
    val label: String,
    val symbol: String,
    val colorHex: Long,
    val nature: String
) {
    CONJUNCTION(0.0, 8.0, "Conjunction", "☌", 0xFFD4AF37, "Direct Fusion & Core Intensity"),
    SEXTILE(60.0, 6.0, "Sextile", "⚹", 0xFF6888B0, "Harmonious Opportunity & Flow"),
    SQUARE(90.0, 7.0, "Square", "□", 0xFFC87A3E, "Dynamic Tension & Catalytic Growth"),
    TRINE(120.0, 8.0, "Trine", "△", 0xFF5A8466, "Effortless Grace, Gifts & Flow"),
    OPPOSITION(180.0, 8.0, "Opposition", "☍", 0xFFC06868, "Polarity, Awareness & Integration")
}

data class PlanetAspect(
    val planet1: PlanetPosition,
    val planet2: PlanetPosition,
    val type: AspectType,
    val exactAngle: Double,
    val orb: Double,
    val interpretation: String
)

object AspectEngine {

    /**
     * Calculates all valid geometric aspects between plotted planets.
     */
    fun calculateAspects(planets: List<PlanetPosition>): List<PlanetAspect> {
        val validPlanets = planets.filter { it.name.isNotBlank() && !it.name.equals("Ascendant", ignoreCase = true) }
        val aspects = mutableListOf<PlanetAspect>()

        for (i in validPlanets.indices) {
            for (j in (i + 1) until validPlanets.size) {
                val p1 = validPlanets[i]
                val p2 = validPlanets[j]

                val diff = abs(p1.longitude - p2.longitude).let {
                    if (it > 180.0) 360.0 - it else it
                }

                for (aspectType in AspectType.entries) {
                    val orb = abs(diff - aspectType.angle)
                    if (orb <= aspectType.maxOrb) {
                        aspects.add(
                            PlanetAspect(
                                planet1 = p1,
                                planet2 = p2,
                                type = aspectType,
                                exactAngle = diff,
                                orb = orb,
                                interpretation = generateAspectInterpretation(p1, p2, aspectType)
                            )
                        )
                        break
                    }
                }
            }
        }
        return aspects.sortedBy { it.orb }
    }

    /**
     * Filters aspects connected to a specific planet.
     */
    fun getAspectsForPlanet(planet: PlanetPosition, allAspects: List<PlanetAspect>): List<PlanetAspect> {
        return allAspects.filter {
            it.planet1.name.equals(planet.name, ignoreCase = true) ||
            it.planet2.name.equals(planet.name, ignoreCase = true)
        }
    }

    /**
     * Resolves the authentic planet image texture from drawables.
     */
    fun getPlanetTextureRes(planetName: String): Int {
        return when (planetName.lowercase()) {
            "sun" -> R.drawable.planet_sun
            "moon" -> R.drawable.planet_moon
            "mercury" -> R.drawable.planet_mercury
            "venus" -> R.drawable.planet_venus
            "mars" -> R.drawable.planet_mars
            "jupiter" -> R.drawable.planet_jupiter
            "saturn" -> R.drawable.planet_saturn
            "uranus" -> R.drawable.planet_uranus
            "neptune" -> R.drawable.planet_neptune
            "pluto" -> R.drawable.planet_pluto
            "rahu" -> R.drawable.transit_rahu
            "ketu" -> R.drawable.transit_ketu
            else -> R.drawable.planet_sun
        }
    }

    /**
     * The traditional (Jyotish) sign dignity of a planet: "Exalted", "Own sign", "Debilitated",
     * or "Exalted, own sign" for Mercury in Virgo. Returns an empty string when the planet has
     * no classical dignity in that sign, and for Uranus, Neptune, Pluto and chart points, so
     * callers should show nothing rather than a label.
     *
     * Rahu and Ketu use the most widely followed rule (Rahu exalted in Taurus, debilitated in
     * Scorpio; Ketu the reverse).
     */
    fun getPlanetDignity(planet: PlanetPosition): String {
        val name = planet.name.trim().lowercase()
        val rasi = planet.rasiName.trim().lowercase()
        fun inSign(vararg signs: String): Boolean = signs.any { rasi.contains(it) }
        val exalted = "Exalted"
        val own = "Own sign"
        val debilitated = "Debilitated"
        return when (name) {
            "sun" -> when {
                inSign("aries") -> exalted
                inSign("leo") -> own
                inSign("libra") -> debilitated
                else -> ""
            }
            "moon" -> when {
                inSign("taurus") -> exalted
                inSign("cancer") -> own
                inSign("scorpio") -> debilitated
                else -> ""
            }
            "mars" -> when {
                inSign("capricorn") -> exalted
                inSign("aries", "scorpio") -> own
                inSign("cancer") -> debilitated
                else -> ""
            }
            "mercury" -> when {
                inSign("virgo") -> "Exalted, own sign"
                inSign("gemini") -> own
                inSign("pisces") -> debilitated
                else -> ""
            }
            "jupiter" -> when {
                inSign("cancer") -> exalted
                inSign("sagittarius", "pisces") -> own
                inSign("capricorn") -> debilitated
                else -> ""
            }
            "venus" -> when {
                inSign("pisces") -> exalted
                inSign("taurus", "libra") -> own
                inSign("virgo") -> debilitated
                else -> ""
            }
            "saturn" -> when {
                inSign("libra") -> exalted
                inSign("capricorn", "aquarius") -> own
                inSign("aries") -> debilitated
                else -> ""
            }
            "rahu" -> when {
                inSign("taurus") -> exalted
                inSign("scorpio") -> debilitated
                else -> ""
            }
            "ketu" -> when {
                inSign("scorpio") -> exalted
                inSign("taurus") -> debilitated
                else -> ""
            }
            else -> ""
        }
    }

    /**
     * Life domain title for a given house (1–12).
     */
    fun getHouseDomainTitle(house: Int): String = when (house) {
        1 -> "Self, Identity & Vitality"
        2 -> "Wealth, Values & Voice"
        3 -> "Courage, Intellect & Siblings"
        4 -> "Home, Roots & Emotional Peace"
        5 -> "Creativity, Romance & Legacy"
        6 -> "Daily Mastery, Health & Overcoming Obstacles"
        7 -> "Partnerships, Marriage & Contracts"
        8 -> "Transformation, Rebirth & Deep Mysteries"
        9 -> "Higher Wisdom, Philosophy & Dharma"
        10 -> "Career, Fame & Public Legacy"
        11 -> "Aspirations, Networks & Great Gains"
        12 -> "Subconscious, Transcendence & Liberation"
        else -> "Cosmic Alignment"
    }

    /**
     * Detailed life domain explanation.
     */
    fun getHouseDomainDescription(house: Int): String = when (house) {
        1 -> "The First House defines your physical presence, aura, and the foundational lens through which you experience the universe."
        2 -> "The Second House governs material resources, personal finances, inner self-worth, and what you hold sacred."
        3 -> "The Third House fuels your curiosity, communication skills, mental agility, and everyday initiative."
        4 -> "The Fourth House represents your inner sanctuary, ancestral roots, motherly energy, and heart-centered foundation."
        5 -> "The Fifth House sparks your creative fire, romantic magnetism, joyful self-expression, and soul intelligence."
        6 -> "The Sixth House channels discipline into daily routines, physical health, problem-solving, and service."
        7 -> "The Seventh House mirrors your soul in one-on-one relationships, business alliances, and lifelong commitments."
        8 -> "The Eighth House initiates profound psychic transformations, shared finances, vulnerability, and spiritual rebirth."
        9 -> "The Ninth House elevates your worldview through higher learning, distant journeys, spiritual philosophy, and destiny."
        10 -> "The Tenth House elevates your highest social standing, professional achievement, and the legacy you leave to the world."
        11 -> "The Eleventh House connects you to collective movements, supportive friendships, visionary goals, and sudden windfalls."
        12 -> "The Twelfth House connects you to cosmic intuition, dreams, solitude, meditation, and ultimate karmic release."
        else -> "Influences your personal planetary alignment."
    }

    private fun generateAspectInterpretation(p1: PlanetPosition, p2: PlanetPosition, type: AspectType): String {
        val snippet = AspectSnippetCatalog.getInterpretation(p1.name, p2.name, type)
        return "${snippet.dynamic} ${snippet.inDailyLife} ${snippet.growthEdge}"
    }
}
