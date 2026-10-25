package com.orbitara.astrology.data

/**
 * [PlanetHouseInterpretations.getInsight] falls back to filler ("Natural talent with Venus in
 * House 4") when it has no written reading for a pair. That filler is not worth presenting as a
 * reading, so the sheets show the house summary instead. The fallback's title has a fixed shape.
 */
fun isGenericInsight(insight: PlanetHouseInsight, house: Int): Boolean =
    insight.title.contains(" in House $house • ")

private fun isNode(planet: PlanetPosition): Boolean =
    planet.name.equals("Rahu", ignoreCase = true) || planet.name.equals("Ketu", ignoreCase = true)

private val SIGN_NAMES = listOf(
    listOf("aries", "mesha"),
    listOf("taurus", "vrishabha", "vrishabh", "vrushabha"),
    listOf("gemini", "mithuna", "mithun"),
    listOf("cancer", "karka", "karkata", "karkataka"),
    listOf("leo", "simha"),
    listOf("virgo", "kanya"),
    listOf("libra", "tula", "thula"),
    listOf("scorpio", "vrishchika", "vrischika", "vrishchik"),
    listOf("sagittarius", "dhanu", "dhanus"),
    listOf("capricorn", "makara", "makar"),
    listOf("aquarius", "kumbha", "kumbh"),
    listOf("pisces", "meena", "mina", "meen"),
)

/** 0 = Aries … 11 = Pisces, from the real longitude when there is one, else from the sign name. */
private fun signIndex(planet: PlanetPosition): Int? {
    if (planet.withinSignDegreeLabel != null) {
        val normalized = ((planet.longitude % 360.0) + 360.0) % 360.0
        return (normalized / 30.0).toInt().coerceIn(0, 11)
    }
    val name = planet.rasiName.trim().lowercase()
    if (name.isEmpty()) return null
    val index = SIGN_NAMES.indexOfFirst { names -> names.any { it == name } }
    return index.takeIf { it >= 0 }
}

/**
 * Classical dignity (exaltation, own sign, debilitation) from the standard Parashari table.
 * Null when none applies, and for Rahu, Ketu and the angles, where schools disagree.
 */
fun classicalDignity(planet: PlanetPosition): String? {
    val sign = signIndex(planet) ?: return null
    data class Rule(val exalted: Int, val own: Set<Int>, val debilitated: Int)
    val rule = when (planet.name.trim().lowercase()) {
        "sun" -> Rule(0, setOf(4), 6)
        "moon" -> Rule(1, setOf(3), 7)
        "mars" -> Rule(9, setOf(0, 7), 3)
        "mercury" -> Rule(5, setOf(2, 5), 11)
        "jupiter" -> Rule(3, setOf(8, 11), 9)
        "venus" -> Rule(11, setOf(1, 6), 5)
        "saturn" -> Rule(6, setOf(9, 10), 0)
        else -> return null
    }
    return when (sign) {
        rule.exalted -> "Exalted: the sign where tradition holds ${planet.name} is strongest."
        in rule.own -> "In its own sign, where ${planet.name} works comfortably."
        rule.debilitated -> "Debilitated: the sign where tradition holds ${planet.name} is weakest."
        else -> null
    }
}
