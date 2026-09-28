package com.orbitara.astrology.data

/**
 * The six life-area scores, computed on the device with no network call.
 *
 * WHY THIS EXISTS
 *
 * The server computes ten of these per sign per day and the app shows six of them. That works
 * whenever the shared reading was fetched. It does not work for a reader who is offline, or
 * whose sign is still being generated, or who is looking at a reading cached by an older build
 * — and in all three cases the bars silently dropped from six to three.
 *
 * The obvious fix was to add three more numbers to [PreGeneratedContent], which derives its
 * scores from a hash of the reader's name. That would have made the row always six long and
 * three-quarters invented, and an invented bar is indistinguishable on screen from a measured
 * one. Nothing in the UI says which is which.
 *
 * So the numbers are computed properly instead. [PlanetaryTransitEngine] already solves real
 * geocentric planetary positions from the JPL/Standish elements and converts them to sidereal
 * Lahiri — the same reference frame the server uses — in pure Kotlin with no I/O. The scoring
 * model below is a direct port of the server's, so a bar means the same thing whichever path
 * produced it.
 *
 * WHERE IT DIFFERS FROM THE SERVER, AND WHY THAT IS ACCEPTABLE
 *
 * [PlanetaryTransitEngine.currentPositions] returns seven bodies: Sun through Saturn. It does
 * not compute Rahu and Ketu, which the Prokerala-backed server snapshot does include. The
 * nodes carry a small negative weight, so an on-device score can land a few points above the
 * server's for the same day and sign.
 *
 * That is a real discrepancy and it is worth being clear about rather than papering over. It is
 * acceptable because both numbers are honest readings of the same sky by slightly different
 * instruments, and because the alternative on this path is not "the exact server number" — it
 * is no number, or a fabricated one. A bar that is 4% out is not the same class of problem as a
 * bar derived from a name hash.
 *
 * The server value always wins when it is present: see [DailyHoroscopeRepository].
 */
object LocalEnergyScores {

    private val ZODIAC = listOf(
        "aries", "taurus", "gemini", "cancer", "leo", "virgo",
        "libra", "scorpio", "sagittarius", "capricorn", "aquarius", "pisces",
    )

    /**
     * Contribution of each transiting body, before house weighting.
     *
     * Must stay in step with PLANET_WEIGHT in backend/functions/dailyHoroscope.js. Rahu and
     * Ketu are listed even though the local engine never supplies them, so that the two tables
     * can be compared line by line — a silent omission here would look like a deliberate
     * modelling choice to the next reader.
     */
    private val PLANET_WEIGHT = mapOf(
        "jupiter" to 0.22f,
        "venus" to 0.18f,
        "mercury" to 0.12f,
        "moon" to 0.10f,
        "sun" to 0.06f,
        "mars" to -0.10f,
        "ketu" to -0.08f,
        "rahu" to -0.10f,
        "saturn" to -0.14f,
    )

    /**
     * Which houses feed which life area, counted from the sign — gochara, not the natal chart.
     *
     * Must stay in step with CATEGORY_HOUSES in backend/functions/dailyHoroscope.js. Only the
     * six categories the UI shows are computed here; the server's other four are not needed on
     * this path and adding them would be four more tables to keep in step for no visible gain.
     */
    private val CATEGORY_HOUSES: Map<String, Map<Int, Float>> = mapOf(
        "relationship" to mapOf(7 to 1.0f, 5 to 0.6f, 2 to 0.3f),
        "mind" to mapOf(5 to 0.6f, 3 to 0.5f, 9 to 0.4f, 1 to 0.4f, 12 to -0.4f),
        "career" to mapOf(10 to 1.0f, 6 to 0.5f, 2 to 0.3f),
        "finances" to mapOf(2 to 1.0f, 11 to 0.8f, 9 to 0.3f),
        "family" to mapOf(4 to 1.0f, 2 to 0.6f, 7 to 0.3f),
        "health" to mapOf(1 to 0.8f, 6 to -1.0f, 8 to -0.6f),
    )

    /** House occupied by a body in [planetSignIndex], counted from [signIndex]. */
    private fun houseFrom(signIndex: Int, planetSignIndex: Int): Int =
        (((planetSignIndex - signIndex) % 12) + 12) % 12 + 1

    /**
     * Today's six scores for [signName], or an empty map if the sign is not recognised.
     *
     * Deterministic for a given day and sign: the same inputs always produce the same bars, so
     * they do not drift while the reader is looking at them, and two users of the same sign see
     * the same numbers — which is required, since the reading they sit under is shared.
     */
    fun forSign(
        signName: String,
        planets: List<PlanetaryTransitEngine.LivePlanet> =
            PlanetaryTransitEngine.currentPositions(),
    ): Map<String, Float> {
        val signIndex = ZODIAC.indexOf(signName.lowercase())
        if (signIndex < 0 || planets.isEmpty()) return emptyMap()

        return CATEGORY_HOUSES.mapValues { (_, houses) ->
            var value = 0.5f
            for (planet in planets) {
                val weight = PLANET_WEIGHT[planet.name.lowercase()] ?: continue
                val multiplier = houses[houseFrom(signIndex, planet.rashiIndex)] ?: continue
                // Retrogression is a muted, delayed expression rather than a reversal. Halving
                // would erase it; flipping the sign would claim a doctrine this does not hold.
                value += weight * multiplier * (if (planet.isRetrograde) 0.7f else 1.0f)
            }
            // Rounded to whole percent so the bar label and the bar width cannot disagree.
            Math.round(value.coerceIn(0.12f, 0.96f) * 100) / 100f
        }
    }

    data class AreaDriver(
        val categoryKey: String,
        val areaLabel: String,
        val scorePercent: Int,
        val transitPlanet: String,
        val house: Int,
        val explanation: String,
        val action: String,
    )

    private fun ordinal(n: Int): String = when (n) {
        1 -> "1st"; 2 -> "2nd"; 3 -> "3rd"
        else -> "${n}th"
    }

    /**
     * Identifies the primary planetary transit driving the score for [categoryKey] in [signName],
     * with an everyday explanation and one concrete action to take today.
     */
    fun driverForCategory(
        categoryKey: String,
        signName: String,
        fallbackWhy: String = "",
        fallbackTodo: String = "",
        planets: List<PlanetaryTransitEngine.LivePlanet> = PlanetaryTransitEngine.currentPositions(),
    ): AreaDriver {
        val areaLabel = when (categoryKey.lowercase()) {
            "relationship" -> "Love"
            "career" -> "Work"
            "finances" -> "Money"
            "health" -> "Health"
            "mind" -> "Mind"
            "family" -> "Family"
            else -> categoryKey.replaceFirstChar { it.uppercase() }
        }

        val scores = forSign(signName, planets)
        val scoreFloat = scores[categoryKey.lowercase()] ?: 0.5f
        val scorePercent = (scoreFloat * 100).toInt()

        val signIndex = ZODIAC.indexOf(signName.lowercase())
        val houses = CATEGORY_HOUSES[categoryKey.lowercase()]

        var topPlanet = ""
        var topHouse = 1
        var maxImpact = -1f
        var isPositive = true

        if (signIndex >= 0 && houses != null && planets.isNotEmpty()) {
            for (p in planets) {
                val weight = PLANET_WEIGHT[p.name.lowercase()] ?: continue
                val h = houseFrom(signIndex, p.rashiIndex)
                val multiplier = houses[h] ?: continue
                val effect = weight * multiplier * (if (p.isRetrograde) 0.7f else 1.0f)
                if (kotlin.math.abs(effect) > maxImpact) {
                    maxImpact = kotlin.math.abs(effect)
                    topPlanet = p.name
                    topHouse = h
                    isPositive = effect >= 0
                }
            }
        }

        // No transit found: say so plainly rather than naming a planet that is not the cause.
        val explanation = when {
            topPlanet.isBlank() ->
                fallbackWhy.ifBlank { "No single planet dominates this part of your day; it rests on your own choices today." }
            fallbackWhy.isNotBlank() && fallbackWhy.contains(topPlanet, ignoreCase = true) -> fallbackWhy
            isPositive -> when (categoryKey.lowercase()) {
                "relationship" -> "$topPlanet in your ${ordinal(topHouse)} house brings natural warmth and ease in one-to-one connections."
                "career" -> "$topPlanet in your ${ordinal(topHouse)} house supports steady momentum and visible progress."
                "finances" -> "$topPlanet in your ${ordinal(topHouse)} house highlights practical clarity and resource stability."
                "health" -> "$topPlanet in your ${ordinal(topHouse)} house grounds physical vitality and steady stamina."
                "mind" -> "$topPlanet in your ${ordinal(topHouse)} house encourages focused calm and creative clarity."
                else -> "$topPlanet in your ${ordinal(topHouse)} house supports stability here today."
            }
            else -> when (categoryKey.lowercase()) {
                "relationship" -> "$topPlanet in your ${ordinal(topHouse)} house asks for extra patience and calm listening."
                "career" -> "$topPlanet in your ${ordinal(topHouse)} house can make routines feel demanding; pace your commitments."
                "finances" -> "$topPlanet in your ${ordinal(topHouse)} house cautions against impulse choices; prioritize essentials."
                "health" -> "$topPlanet in your ${ordinal(topHouse)} house asks you to listen to your body and protect rest."
                "mind" -> "$topPlanet in your ${ordinal(topHouse)} house can stir restless energy; pause before reacting."
                else -> "$topPlanet in your ${ordinal(topHouse)} house asks for mindful pacing today."
            }
        }

        // One action per area: the reading's single to-do would repeat on every bar.
        val action = when {
            isPositive -> when (categoryKey.lowercase()) {
                "relationship" -> "Reach out to someone you value; sincere words go further today."
                "career" -> "Tackle your highest-leverage task early while focus is high."
                "finances" -> "Review your upcoming expenses and set aside what you don't need."
                "health" -> "Take a 15-minute walk outside in natural light."
                "mind" -> "Write down your three clear priorities before checking incoming messages."
                else -> "Take one purposeful step today and leave the rest for tomorrow."
            }
            else -> when (categoryKey.lowercase()) {
                "relationship" -> "Pause before responding if a conversation feels charged."
                "career" -> "Keep commitments simple today and avoid taking on extra favors."
                "finances" -> "Delay any non-essential purchase until tomorrow."
                "health" -> "Protect your evening sleep window and avoid late screens."
                "mind" -> "Take three slow breaths whenever you feel rushed."
                else -> "Simplify your list to what truly matters today."
            }
        }

        return AreaDriver(
            categoryKey = categoryKey,
            areaLabel = areaLabel,
            scorePercent = scorePercent,
            transitPlanet = topPlanet,
            house = topHouse,
            explanation = explanation,
            action = action,
        )
    }
}
