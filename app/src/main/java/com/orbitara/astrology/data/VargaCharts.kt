package com.orbitara.astrology.data

import kotlin.math.floor

/**
 * The Vedic charts read alongside the birth chart, made from the same sidereal positions.
 *
 *  - Moon chart (Chandra lagna): the same placements, with the houses counted from the Moon's sign.
 *  - Navamsa (D9): each sign in nine parts of 3°20'; fire signs count from Aries, earth from
 *    Capricorn, air from Libra, water from Cancer. That is the same as longitude × 9.
 *  - Dashamsa (D10): each sign in ten parts of 3°; odd signs count from the sign itself, even
 *    signs from the ninth sign from it.
 *
 * The rising degree moves through a Navamsa part in about 13 minutes and a Dashamsa part in about
 * 12, so both need a real birth time; without one they are not made.
 */
object VargaCharts {
    enum class Kind(val label: String, val short: String) {
        BIRTH("Birth chart", "Birth"),
        MOON("Moon chart", "Moon"),
        NAVAMSA("Navamsa (D9)", "D9"),
        DASHAMSA("Dashamsa (D10)", "D10"),
    }

    private val SIGNS = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
    )

    private fun norm(deg: Double) = ((deg % 360.0) + 360.0) % 360.0

    /** The Navamsa longitude: its sign is the D9 sign, its degree the position within that part. */
    fun navamsa(longitude: Double): Double = norm(norm(longitude) * 9.0)

    fun dashamsa(longitude: Double): Double {
        val lon = norm(longitude)
        val sign = floor(lon / 30.0).toInt()
        val within = lon - sign * 30.0
        val part = floor(within / 3.0).toInt().coerceIn(0, 9)
        // Aries is the first, odd, sign: index 0.
        val start = if (sign % 2 == 0) sign else sign + 8
        return ((start + part) % 12) * 30.0 + (within - part * 3.0) * 10.0
    }

    /** The chart of [kind], or null when it cannot be made honestly from [chart]. */
    fun of(chart: NatalChartData, kind: Kind): NatalChartData? {
        if (kind == Kind.BIRTH) return chart
        if (!chart.hasReaderHouses()) return null
        val moon = chart.getPlanet("Moon")?.longitude?.takeIf { it.isFinite() && it != 0.0 } ?: return null
        val map: (Double) -> Double = when (kind) {
            Kind.MOON -> { lon -> lon }
            Kind.NAVAMSA -> ::navamsa
            Kind.DASHAMSA -> ::dashamsa
            Kind.BIRTH -> { lon -> lon }
        }
        val lagna = if (kind == Kind.MOON) moon
            else chart.getPlanet("Ascendant")?.longitude?.takeIf { it.isFinite() }?.let(map) ?: return null
        val lagnaSign = floor(norm(lagna) / 30.0).toInt()
        val planets = chart.planets.mapNotNull { p ->
            if (!p.longitude.isFinite() || p.longitude == 0.0) return@mapNotNull null
            val lon = map(p.longitude)
            val sign = floor(norm(lon) / 30.0).toInt()
            p.copy(
                longitude = lon,
                rasiName = SIGNS[sign],
                rasiLord = LocalNatalChart.signRuler(sign + 1),
                house = Math.floorMod(sign - lagnaSign, 12) + 1,
                // The star belongs to the birth position, not to a divided chart.
                nakshatraName = if (kind == Kind.MOON) p.nakshatraName else "",
                nakshatraLord = if (kind == Kind.MOON) p.nakshatraLord else "",
                degree = "",
            )
        }
        return chart.copy(planets = planets, ascendant = SIGNS[lagnaSign])
    }

    /** Planets in the same sign in the birth chart and the Navamsa: counted as strong. */
    fun vargottama(birth: PlanetPosition): Boolean =
        floor(norm(birth.longitude) / 30.0) == floor(navamsa(birth.longitude) / 30.0)

    /** What each chart is for, in plain words, with how to read it. */
    fun about(kind: Kind): Pair<String, String> = when (kind) {
        Kind.BIRTH -> "Your birth chart" to
            "The sky at the moment you were born, with the houses counted from your rising sign. Everything else is read from it."
        Kind.MOON -> "Your Moon chart" to
            "The same planets, with the houses counted from your Moon. Indian astrologers read it next to the birth chart for your feelings, your mind and how life feels from the inside. A planet that sits well in both charts is strong for you."
        Kind.NAVAMSA -> "Your Navamsa" to
            "The most used chart after the birth chart. Each sign is split into nine parts, and it shows the real strength of each planet and the shape of your marriage and close partnership. A planet in the same sign here as in your birth chart is called vargottama, and counts as strong."
        Kind.DASHAMSA -> "Your Dashamsa" to
            "Each sign is split into ten parts, and astrologers read it for your work: the kind of career that suits you, how you rise and how others see your work. Look at its 10th house and the planets there."
    }

    /** One plain question to ask about a house of a divided chart. */
    fun question(kind: Kind, house: Int, planets: List<String>): String {
        val ord = SkyAhead.ordinal(house)
        val inIt = if (planets.isEmpty()) "it is empty" else "it holds ${planets.joinToString(" and ")}"
        return when (kind) {
            Kind.MOON -> "In my Moon chart (Chandra lagna) the $ord house from my Moon $inIt. What does that mean for me?"
            Kind.NAVAMSA -> "In my Navamsa (D9) chart the $ord house $inIt. What does that say about my marriage and my strengths?"
            Kind.DASHAMSA -> "In my Dashamsa (D10) chart the $ord house $inIt. What does that say about my career?"
            Kind.BIRTH -> "In my birth chart the $ord house $inIt. What does that mean for me?"
        }
    }
}
