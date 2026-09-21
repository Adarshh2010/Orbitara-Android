package com.orbitara.astrology.data

import kotlin.math.floor

/**
 * The geometry and labelling rules of a North Indian (diamond) kundali.
 *
 * This is deliberately free of Android and Compose types. The chart is drawn twice — once
 * as a Compose `Canvas` on the profile screen and once onto an `android.graphics.Canvas`
 * for the share card and the printed poster — and the two used to disagree with each
 * other about almost everything that matters: the on-screen chart rotated sign numbers
 * with the ascendant while the printed one wrote *house* numbers into the same slots, so
 * the poster a user paid for described a different chart from the one they were looking at
 * when they tapped print. One set of rules, expressed once, is the only way that stops
 * happening again.
 *
 * ## What a real North Indian chart is
 *
 * A square with both diagonals and an inner diamond joining the four side midpoints,
 * cutting the square into twelve compartments. Unlike the South Indian chart, the *houses*
 * are fixed in place and the *signs* move: house 1 is always the top-centre diamond, and
 * the remaining houses run counter-clockwise from it. The number written in each
 * compartment is therefore the rashi (1 = Aries … 12 = Pisces), not the house — writing
 * the house number would convey nothing, since its position already says it.
 *
 * Planets are written as two-letter Vedic abbreviations, ordered by degree within the
 * sign, with retrogression marked. Coordinates below are in a unit square with y running
 * downward, matching both canvas conventions.
 */
object KundaliChartLayout {

    data class Pt(val x: Float, val y: Float)

    // Square corners, side midpoints, centre, and the four inner diamond corners.
    private val TL = Pt(0f, 0f)
    private val TR = Pt(1f, 0f)
    private val BR = Pt(1f, 1f)
    private val BL = Pt(0f, 1f)
    private val T = Pt(0.5f, 0f)
    private val R = Pt(1f, 0.5f)
    private val B = Pt(0.5f, 1f)
    private val L = Pt(0f, 0.5f)
    private val C = Pt(0.5f, 0.5f)
    private val P1 = Pt(0.25f, 0.25f)
    private val P2 = Pt(0.75f, 0.25f)
    private val P3 = Pt(0.75f, 0.75f)
    private val P4 = Pt(0.25f, 0.75f)

    /**
     * The twelve compartments, indexed 0-based by house - 1.
     *
     * House 1 is the top-centre diamond (the lagna) and the sequence runs
     * counter-clockwise. Houses 1, 4, 7 and 10 — the kendras — are the four diamonds at
     * the side midpoints; the other eight are the corner triangles.
     */
    val housePolygons: List<List<Pt>> = listOf(
        listOf(T, P2, C, P1),   // 1  top diamond (lagna)
        listOf(TL, T, P1),      // 2  top-left triangle
        listOf(TL, P1, L),      // 3  left-upper triangle
        listOf(L, P1, C, P4),   // 4  left diamond
        listOf(L, P4, BL),      // 5  left-lower triangle
        listOf(BL, P4, B),      // 6  bottom-left triangle
        listOf(B, P4, C, P3),   // 7  bottom diamond
        listOf(B, P3, BR),      // 8  bottom-right triangle
        listOf(BR, P3, R),      // 9  right-lower triangle
        listOf(R, P3, C, P2),   // 10 right diamond
        listOf(R, P2, TR),      // 11 right-upper triangle
        listOf(TR, P2, T),      // 12 top-right triangle
    )

    /**
     * Where the rashi number sits in each compartment: hard against the outer boundary,
     * so the interior is left clear for planets. Every anchor here has been checked to
     * fall inside its own polygon with room for two digits.
     */
    val signAnchors: List<Pt> = listOf(
        Pt(0.500f, 0.115f), // 1
        Pt(0.250f, 0.045f), // 2
        Pt(0.048f, 0.250f), // 3
        Pt(0.115f, 0.500f), // 4
        Pt(0.048f, 0.750f), // 5
        Pt(0.250f, 0.955f), // 6
        Pt(0.500f, 0.885f), // 7
        Pt(0.750f, 0.955f), // 8
        Pt(0.952f, 0.750f), // 9
        Pt(0.885f, 0.500f), // 10
        Pt(0.952f, 0.250f), // 11
        Pt(0.750f, 0.045f), // 12
    )

    /**
     * Where the block of planet glyphs is centred.
     *
     * Each sits at or near its compartment's widest horizontal line — y = 0.25 for the top
     * diamond, the base-side third of each corner triangle — and clear of the rashi
     * number. In the two side diamonds (4 and 10) the number shares the compartment's
     * vertical middle, so the planets are displaced horizontally instead of vertically.
     */
    val planetAnchors: List<Pt> = listOf(
        Pt(0.500f, 0.255f), // 1  widest line of the top diamond, below the number
        Pt(0.250f, 0.125f), // 2  toward the wide base of the triangle
        Pt(0.150f, 0.250f), // 3  inward of the number, toward the apex
        Pt(0.305f, 0.500f), // 4  right of the number
        Pt(0.150f, 0.750f), // 5
        Pt(0.250f, 0.875f), // 6
        Pt(0.500f, 0.745f), // 7  widest line of the bottom diamond, above the number
        Pt(0.750f, 0.875f), // 8
        Pt(0.850f, 0.750f), // 9
        Pt(0.695f, 0.500f), // 10 left of the number
        Pt(0.850f, 0.250f), // 11
        Pt(0.750f, 0.125f), // 12
    )

    // Half-extents of the slot a two-digit rashi number occupies, at the sign type size
    // used by both renderers, plus a hair of margin. Kept as constants rather than
    // measured because the number is drawn at a fixed fraction of the chart in both.
    private const val SIGN_SLOT_HALF_WIDTH = 0.032f
    private const val SIGN_SLOT_HALF_HEIGHT = 0.028f

    /**
     * Horizontal extent of a compartment at height [y], or null when the scanline misses
     * it entirely.
     *
     * This is what lets a single set of anchors serve twelve differently-shaped
     * compartments: a row of glyphs asks how much room it actually has where it is about
     * to land, instead of trusting a hand-tuned box. Four planets in a corner triangle
     * shrink to fit; two in a kendra diamond do not.
     */
    fun xSpanAt(polygon: List<Pt>, y: Float): ClosedFloatingPointRange<Float>? {
        var lo = Float.MAX_VALUE
        var hi = -Float.MAX_VALUE
        var hit = false
        for (i in polygon.indices) {
            val a = polygon[i]
            val b = polygon[(i + 1) % polygon.size]
            if (a.y == b.y) {
                // A horizontal edge only contributes when the scanline lies on it.
                if (a.y == y) {
                    lo = minOf(lo, a.x, b.x)
                    hi = maxOf(hi, a.x, b.x)
                    hit = true
                }
                continue
            }
            if (y < minOf(a.y, b.y) || y > maxOf(a.y, b.y)) continue
            val x = a.x + (y - a.y) / (b.y - a.y) * (b.x - a.x)
            lo = minOf(lo, x)
            hi = maxOf(hi, x)
            hit = true
        }
        return if (hit && hi > lo) lo..hi else null
    }

    /**
     * The width available to a row of glyphs in [house] between heights [yTop] and
     * [yBottom], as a range in unit-x, or null when nothing usable is left.
     *
     * Two things narrow it. The compartment itself, sampled at both edges of the band and
     * intersected — the compartments are convex, so a band that fits at its top and bottom
     * fits throughout. And, when [reserveSignSlot] is set, the rashi number: rows that
     * cross its line are pushed to whichever side of it the planets are anchored on. In the
     * four side triangles the number and the planets share the same heights, so without
     * that subtraction a three-planet house would print straight over its own sign number.
     */
    fun availableRow(
        house: Int,
        yTop: Float,
        yBottom: Float,
        reserveSignSlot: Boolean,
    ): ClosedFloatingPointRange<Float>? {
        val index = house - 1
        val polygon = housePolygons[index]
        val top = xSpanAt(polygon, yTop) ?: return null
        val bottom = xSpanAt(polygon, yBottom) ?: return null
        var low = maxOf(top.start, bottom.start)
        var high = minOf(top.endInclusive, bottom.endInclusive)
        if (high <= low) return null

        if (reserveSignSlot) {
            val sign = signAnchors[index]
            val crossesSignLine =
                yTop < sign.y + SIGN_SLOT_HALF_HEIGHT && yBottom > sign.y - SIGN_SLOT_HALF_HEIGHT
            if (crossesSignLine) {
                val slotLow = sign.x - SIGN_SLOT_HALF_WIDTH
                val slotHigh = sign.x + SIGN_SLOT_HALF_WIDTH
                if (slotHigh > low && slotLow < high) {
                    val anchorX = planetAnchors[index].x
                    val leftWidth = slotLow - low
                    val rightWidth = high - slotHigh
                    val takeRight = when {
                        anchorX >= slotHigh -> true
                        anchorX <= slotLow -> false
                        else -> rightWidth >= leftWidth
                    }
                    if (takeRight) low = maxOf(low, slotHigh) else high = minOf(high, slotLow)
                }
            }
        }
        return if (high > low) low..high else null
    }

    /**
     * How to break [count] planets into rows, in order of preference.
     *
     * Fewest rows first, balanced across them, capped at three glyphs per row — which is
     * what a hand-drawn kundali does with a stellium. Then the narrower fallbacks, for the
     * corner triangles where three abbreviations will not fit side by side at any useful
     * size.
     */
    fun rowSplitCandidates(count: Int): List<Int> {
        if (count <= 1) return listOf(1)
        val rows = (count + 2) / 3
        val balanced = (count + rows - 1) / rows
        return listOf(balanced, 3, 2, 1).distinct().filter { it in 1..count }
    }

    /**
     * True for compartments with noticeably more room below their planet anchor than above.
     *
     * Rows are laid out top to bottom, so in the two bottom corner triangles — whose wide
     * base is the bottom edge of the square and whose apex points up — the full row would
     * land on the narrow side and the short row on the wide one. Houses 6 and 8 fitted a
     * whole glyph size worse than their mirror images at houses 2 and 12 for exactly that
     * reason. The 1.15 threshold keeps the near-symmetric compartments, including the two
     * kendra diamonds at 1.05, on the same footing as each other.
     */
    private val WIDENS_DOWNWARD: List<Boolean> = (1..12).map { house ->
        val anchor = planetAnchors[house - 1]
        val polygon = housePolygons[house - 1]
        fun width(y: Float) =
            xSpanAt(polygon, y)?.let { it.endInclusive - it.start } ?: 0f
        width(anchor.y + 0.06f) > width(anchor.y - 0.06f) * 1.15f
    }

    /**
     * Splits planets into rows for [house], keeping degree order left-to-right and
     * top-to-bottom while putting the short row on the compartment's narrow side.
     */
    fun <T> splitIntoRows(house: Int, items: List<T>, perRow: Int): List<List<T>> {
        if (perRow >= items.size) return listOf(items)
        val remainder = items.size % perRow
        if (remainder == 0 || !WIDENS_DOWNWARD[house - 1]) return items.chunked(perRow)
        return listOf(items.take(remainder)) + items.drop(remainder).chunked(perRow)
    }

    // ── Labelling ──

    /**
     * Two-letter abbreviations as they are actually written on a kundali.
     *
     * Su/Sa (Sun/Saturn) and Ma/Me (Mars/Mercury) are near-collisions, and they are the
     * convention regardless — every Vedic chart in print uses them, so inventing clearer
     * ones would make this chart the odd one out for anyone who can already read a
     * kundali. The Western glyphs this used to draw (☉ ☽ ♂) belong on the tropical wheel,
     * not here.
     */
    private val ABBREVIATIONS = mapOf(
        "sun" to "Su",
        "moon" to "Mo",
        "mars" to "Ma",
        "mercury" to "Me",
        "jupiter" to "Ju",
        "venus" to "Ve",
        "saturn" to "Sa",
        "rahu" to "Ra",
        "ketu" to "Ke",
        "uranus" to "Ur",
        "neptune" to "Ne",
        "pluto" to "Pl",
    )

    fun vedicAbbreviation(name: String): String {
        val key = name.trim().lowercase()
        ABBREVIATIONS[key]?.let { return it }
        // Unknown body: two letters is still readable and still fits the compartment.
        val cleaned = name.trim()
        return when {
            cleaned.isEmpty() -> "?"
            cleaned.length == 1 -> cleaned.uppercase()
            else -> cleaned.take(1).uppercase() + cleaned[1].lowercaseChar()
        }
    }

    /**
     * The bodies to plot, ordered by degree within their sign as a real chart lists them.
     *
     * The ascendant used to be plotted as a planet, because the ephemeris returns it in
     * the same array, so house 1 carried a spurious "↑" body *and* a separate ascendant
     * label. It is the reference the whole chart is built from, not something sitting in
     * a house.
     */
    fun chartBodies(chart: NatalChartData): List<PlanetPosition> =
        chart.plottableBodies()
            .filter { it.house in 1..12 }
            .sortedBy { it.longitude.mod(30.0) }

    // ── Signs ──

    private val SIGN_NAMES: Map<String, Int> = buildMap {
        // English, then the Sanskrit names and the common transliterations of each. The
        // ephemeris can be asked for either, and a chart that silently fell back to Aries
        // when it did not recognise the string is worse than one that omits the numbers:
        // every compartment would be labelled, confidently, with the wrong sign.
        listOf(
            1 to listOf("aries", "mesha", "mesa", "mesh"),
            2 to listOf("taurus", "vrishabha", "vrishab", "vrisha", "vrsabha", "vrushabha"),
            3 to listOf("gemini", "mithuna", "mithun"),
            4 to listOf("cancer", "karka", "karkata", "kataka", "kark"),
            5 to listOf("leo", "simha", "sinha", "singha"),
            6 to listOf("virgo", "kanya"),
            7 to listOf("libra", "tula", "thula", "thulam"),
            8 to listOf("scorpio", "vrischika", "vrishchika", "vruschika", "vrischik", "vrishchik"),
            9 to listOf("sagittarius", "dhanu", "dhanus", "dhanusha", "dhanushu"),
            10 to listOf("capricorn", "makara", "makar"),
            11 to listOf("aquarius", "kumbha", "kumbh"),
            12 to listOf("pisces", "meena", "mina", "meen"),
        ).forEach { (index, names) -> names.forEach { put(it, index) } }
    }

    /** 1 = Aries … 12 = Pisces, or null when the name is not one this recognises. */
    fun rashiNumber(signName: String): Int? = SIGN_NAMES[signName.trim().lowercase()]

    /**
     * The rashi occupying house 1, or null when it cannot be established.
     *
     * Null is a real answer here. Without the ascendant there is no way to know which
     * sign any compartment holds, and labelling them from Aries — which is what the
     * previous `else -> 1` branch did — produces a chart that looks complete and is wrong
     * for eleven users out of twelve.
     */
    fun ascendantRashi(chart: NatalChartData): Int? {
        rashiNumber(chart.ascendant)?.let { return it }
        val angle = chart.planets.firstOrNull { it.name.equals("Ascendant", ignoreCase = true) }
            ?: return null
        rashiNumber(angle.rasiName)?.let { return it }
        // Sidereal longitude is the last resort: it is numeric, so no spelling can defeat
        // it, but it is only meaningful when the ephemeris actually supplied one.
        if (angle.longitude.isNaN() || angle.longitude < 0.0) return null
        val normalised = angle.longitude.mod(360.0)
        return floor(normalised / 30.0).toInt().coerceIn(0, 11) + 1
    }

    /** The rashi in a given house, counting on from the ascendant. */
    fun signInHouse(ascendantRashi: Int, house: Int): Int =
        ((ascendantRashi - 1 + house - 1) % 12) + 1

    private val SIGN_LABELS = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
    )

    fun signLabel(rashi: Int): String = SIGN_LABELS[(rashi - 1).coerceIn(0, 11)]

    /**
     * A spoken description of the chart for screen readers.
     *
     * A canvas is opaque to TalkBack. Without this the whole kundali — the centrepiece of
     * the paid chart unlock — announces as nothing at all.
     */
    fun describe(chart: NatalChartData): String {
        val bodies = chartBodies(chart)
        val ascendant = ascendantRashi(chart)
        val parts = mutableListOf<String>()
        parts += if (ascendant != null) {
            "North Indian kundali. Ascendant ${signLabel(ascendant)}."
        } else {
            "North Indian kundali. Ascendant unknown, so signs are not shown."
        }
        val byHouse = bodies.groupBy { it.house }
        for (house in 1..12) {
            val occupants = byHouse[house].orEmpty()
            if (occupants.isEmpty()) continue
            val sign = ascendant?.let { " ${signLabel(signInHouse(it, house))}" } ?: ""
            val names = occupants.joinToString(", ") { planet ->
                planet.name + if (planet.isRetrograde) " retrograde" else ""
            }
            parts += "House $house$sign: $names."
        }
        return parts.joinToString(" ")
    }

    data class VedicHouseInfo(
        val houseNumber: Int,
        val sanskritName: String,
        val englishTitle: String,
        val significance: String,
        val primaryDomains: List<String>,
        val naturalKaraka: String,
    )

    private val HOUSE_METADATA = listOf(
        VedicHouseInfo(
            houseNumber = 1,
            sanskritName = "Tanu Bhava",
            englishTitle = "House of Self & Vitality",
            significance = "Your physical vitality, core temperament, outer personality, and life path orientation.",
            primaryDomains = listOf("Physical Constitution", "Personal Outlook", "Life Direction", "Self-Expression"),
            naturalKaraka = "Sun"
        ),
        VedicHouseInfo(
            houseNumber = 2,
            sanskritName = "Dhana Bhava",
            englishTitle = "House of Wealth & Family",
            significance = "Accumulated assets, speech, lineage, early childhood nourishment, and core personal values.",
            primaryDomains = listOf("Earned Wealth", "Vocal Expression", "Family Legacy", "Tangible Assets"),
            naturalKaraka = "Jupiter"
        ),
        VedicHouseInfo(
            houseNumber = 3,
            sanskritName = "Sahaja Bhava",
            englishTitle = "House of Courage & Drive",
            significance = "Willpower, communication skills, siblings, short journeys, and self-made initiative.",
            primaryDomains = listOf("Initiative & Courage", "Writing & Media", "Siblings & Peers", "Hands-on Skills"),
            naturalKaraka = "Mars"
        ),
        VedicHouseInfo(
            houseNumber = 4,
            sanskritName = "Sukha Bhava",
            englishTitle = "House of Home & Inner Peace",
            significance = "Emotional contentment, mother, home sanctuary, landed property, and ancestral roots.",
            primaryDomains = listOf("Emotional Security", "Home & Sanctuary", "Maternal Bond", "Real Estate & Vehicles"),
            naturalKaraka = "Moon"
        ),
        VedicHouseInfo(
            houseNumber = 5,
            sanskritName = "Putra Bhava",
            englishTitle = "House of Intellect & Past Karma",
            significance = "Purva punya (accumulated past merit), creative genius, romance, intellect, and progeny.",
            primaryDomains = listOf("Creative Intellect", "Speculative Gains", "Romance & Joy", "Higher Learning"),
            naturalKaraka = "Jupiter"
        ),
        VedicHouseInfo(
            houseNumber = 6,
            sanskritName = "Shatru Bhava",
            englishTitle = "House of Health & Overcoming Obstacles",
            significance = "Daily discipline, resolving conflicts, physical immunity, overcoming debts, and service.",
            primaryDomains = listOf("Vital Health & Routine", "Overcoming Competition", "Problem Solving", "Daily Work"),
            naturalKaraka = "Mars & Saturn"
        ),
        VedicHouseInfo(
            houseNumber = 7,
            sanskritName = "Kalatra Bhava",
            englishTitle = "House of Partnership & Marriage",
            significance = "Spousal connection, significant one-on-one relationships, business alliances, and public dealings.",
            primaryDomains = listOf("Marriage & Soulmate", "Business Partnerships", "Public Interactions", "Long-term Contracts"),
            naturalKaraka = "Venus"
        ),
        VedicHouseInfo(
            houseNumber = 8,
            sanskritName = "Ayur Bhava",
            englishTitle = "House of Transformation & Longevity",
            significance = "Deep psychological regeneration, unearned wealth, research, occult wisdom, and profound life shifts.",
            primaryDomains = listOf("Karmic Transformation", "Hidden Knowledge", "Shared Assets", "Regeneration"),
            naturalKaraka = "Saturn"
        ),
        VedicHouseInfo(
            houseNumber = 9,
            sanskritName = "Dharma Bhava",
            englishTitle = "House of Fortune & Higher Wisdom",
            significance = "Spiritual purpose, father and mentors, fortune (bhagya), higher philosophy, and long-distance travel.",
            primaryDomains = listOf("Divine Fortune", "Higher Philosophy", "Spiritual Mentors", "Expansive Journeys"),
            naturalKaraka = "Jupiter"
        ),
        VedicHouseInfo(
            houseNumber = 10,
            sanskritName = "Karma Bhava",
            englishTitle = "House of Career & Public Status",
            significance = "Professional achievement, public reputation, leadership role, and societal contribution.",
            primaryDomains = listOf("Career & Ambition", "Public Authority", "Life Legacy", "Social Recognition"),
            naturalKaraka = "Mercury, Sun & Saturn"
        ),
        VedicHouseInfo(
            houseNumber = 11,
            sanskritName = "Labha Bhava",
            englishTitle = "House of Gains & Realized Hopes",
            significance = "Financial gains, realization of long-term desires, influential social circles, and older siblings.",
            primaryDomains = listOf("Major Gains & Income", "Social Networks", "Fulfilled Ambitions", "Community Influence"),
            naturalKaraka = "Jupiter"
        ),
        VedicHouseInfo(
            houseNumber = 12,
            sanskritName = "Vyaya Bhava",
            englishTitle = "House of Solitude & Liberation",
            significance = "Moksha (spiritual liberation), subconscious dreams, foreign residency, meditation, and letting go.",
            primaryDomains = listOf("Spiritual Liberation", "Subconscious & Sleep", "Foreign Travels", "Solitude & Renewal"),
            naturalKaraka = "Saturn & Ketu"
        )
    )

    fun getHouseInfo(houseNumber: Int): VedicHouseInfo =
        HOUSE_METADATA.getOrElse((houseNumber - 1).coerceIn(0, 11)) { HOUSE_METADATA[0] }

    fun houseAtPoint(x: Float, y: Float): Int? {
        val pt = Pt(x, y)
        housePolygons.forEachIndexed { index, poly ->
            if (isPointInPolygon(pt, poly)) return index + 1
        }
        return null
    }

    private fun isPointInPolygon(point: Pt, polygon: List<Pt>): Boolean {
        var inside = false
        var j = polygon.size - 1
        for (i in polygon.indices) {
            val xi = polygon[i].x
            val yi = polygon[i].y
            val xj = polygon[j].x
            val yj = polygon[j].y
            val intersect = ((yi > point.y) != (yj > point.y)) &&
                    (point.x < (xj - xi) * (point.y - yi) / (yj - yi) + xi)
            if (intersect) inside = !inside
            j = i
        }
        return inside
    }
}
