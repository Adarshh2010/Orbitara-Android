package com.orbitara.astrology.data

import com.orbitara.astrology.data.reports.NatalSigns

/**
 * The Big Three as one short story in three chapters: Rising, Moon, Sun.
 *
 * Built from [ChartRevealFacts] so every sign and degree on the page is the cast chart's, and
 * every sentence of interpretation comes from Orbitara's own libraries ([SignReadings],
 * [PlacementInterpretations], [BigThreeDepth]). Pure, so the honesty rules below are unit-tested:
 * no Rising without a birth time, a plain warning near a sign edge, and, inside the longer read
 * only, one line on the Vedic (sidereal) sign. The headline is always the Western sign.
 */
data class BigThreeReading(
    val inputsLine: String,
    val chapters: List<Chapter>,
) {
    data class Section(val heading: String, val body: String = "", val bullets: List<String> = emptyList())

    data class Chapter(
        val point: RevealPoint,
        /** "How you come across in a room" */
        val role: String,
        /** English sign, or null when it cannot be stated as fact (Rising without a birth time). */
        val sign: String?,
        /** Sanskrit rashi name, only in the Vedic frame where it is accurate. */
        val secondaryName: String?,
        /** "25° 56′" within the sign, or null. */
        val degree: String?,
        /** How this placement is found, in one line. */
        val mechanism: String,
        val lead: String,
        val summary: String,
        val details: List<Section>,
        /** Honest confidence notes, shown beneath the summary. */
        val notes: List<String>,
    ) {
        val hasDetails: Boolean get() = details.isNotEmpty()
    }

    companion object {
        /** Degrees from a sign edge inside which a 10-minute birth-time change can move the Rising sign. */
        const val RISING_EDGE_DEG = 2.0

        /** Largest distance the Moon covers in half a day (its fastest is about 15.4° a day). */
        private const val MOON_HALF_DAY_DEG = 7.7

        fun from(facts: ChartRevealFacts): BigThreeReading = BigThreeReading(
            inputsLine = facts.inputsLine,
            chapters = RevealPoint.entries.map { chapter(facts, it) },
        )

        private fun role(point: RevealPoint) = when (point) {
            RevealPoint.Rising -> "How you come across in a room"
            RevealPoint.Moon -> "What feels private, inward"
            RevealPoint.Sun -> "Your core drive"
        }

        private fun signPoint(point: RevealPoint) = when (point) {
            RevealPoint.Rising -> SignReadings.Point.RISING
            RevealPoint.Moon -> SignReadings.Point.MOON
            RevealPoint.Sun -> SignReadings.Point.SUN
        }

        private fun mechanism(facts: ChartRevealFacts, point: RevealPoint): String {
            val time = facts.timeLabel
            val place = facts.placeShort.ifBlank { "your birthplace" }
            return when (point) {
                RevealPoint.Rising -> if (time != null) "The sign rising in the east at $time over $place."
                    else "The sign rising in the east at the minute you were born."
                RevealPoint.Moon -> if (time != null) "Where the Moon stood on the Sun’s path at $time."
                    else "Where the Moon stood on the Sun’s path at noon on ${facts.dateLabel}."
                RevealPoint.Sun -> "The Sun’s place on its yearly path on ${facts.dateLabel}."
            }
        }

        /**
         * Secondary detail, never the headline: the sidereal sign and why it can differ. Only in the
         * Western frame, where the main page names the tropical sign.
         */
        private fun siderealNote(facts: ChartRevealFacts, point: RevealPoint, placement: RevealPlacement): String? {
            if (facts.frame != ZodiacFrame.Western) return null
            val western = placement.westernSign ?: return null
            val vedic = placement.vedicSign ?: return null
            val gap = facts.ayanamsa?.let { "${ChartMath.fixed(it, 1)}°" } ?: "about 24°"
            val why = "Vedic astrology measures the zodiac from the stars rather than the seasons; for your birth date the two sit $gap apart."
            return if (western != vedic) "Western ${point.label}: $western · Vedic ${point.label}: $vedic. $why"
                else "$why Your ${point.label} is $western in both."
        }

        private fun chapter(facts: ChartRevealFacts, point: RevealPoint): Chapter {
            val placement = facts.placement(point)
            val withheld = point == RevealPoint.Rising && !facts.knownTime
            if (placement == null || withheld) {
                return Chapter(
                    point = point, role = role(point), sign = null, secondaryName = null, degree = null,
                    mechanism = mechanism(facts, point),
                    lead = if (point == RevealPoint.Rising) "Your Rising sign needs a birth time."
                        else "This placement isn’t available yet.",
                    summary = if (point == RevealPoint.Rising)
                        "The rising sign changes about every two hours, so a date alone can’t name it. Add your birth time in Profile and it will be calculated from your horizon."
                        else "You can come back to it from Profile once your chart is cast.",
                    details = emptyList(), notes = emptyList(),
                )
            }
            val sign = placement.sign
            val reading = SignReadings.of(signPoint(point), sign)
            val depth = BigThreeDepth.of(point, sign)
            val placementLibrary = when (point) {
                RevealPoint.Sun -> PlacementInterpretations.sun(sign)
                RevealPoint.Moon -> PlacementInterpretations.moon(sign)
                RevealPoint.Rising -> null
            }
            val details = buildList {
                reading?.inLife?.takeIf { it.isNotEmpty() }?.let { add(Section("Where you might notice it", bullets = it)) }
                depth?.let {
                    add(Section("Strengths", it.strengths))
                    add(Section("Blind spots", it.blindSpot))
                    add(Section("In love", it.inLove))
                    add(Section("At work", it.atWork))
                }
                placementLibrary?.let { add(Section("What it needs", it.need)) }
                (placementLibrary?.whatHelps ?: depth?.practice)?.let { add(Section("A practice", it)) }
                siderealNote(facts, point, placement)?.let { add(Section("The Vedic zodiac", it)) }
            }
            val notes = buildList {
                if (point == RevealPoint.Rising && ChartMath.distanceToSignEdge(placement.longitude) < RISING_EDGE_DEG) {
                    add("Close to a sign edge. A 10-minute birth-time difference would change this.")
                }
                if (point == RevealPoint.Moon && !facts.knownTime) {
                    val edge = ChartMath.distanceToSignEdge(placement.longitude)
                    if (edge < MOON_HALF_DAY_DEG) {
                        val neighbour = ChartMath.SIGNS[(placement.signIndex + if (ChartMath.degreeInSign(placement.longitude) < 15.0) 11 else 1) % 12]
                        add("Cast for noon. The Moon moves about 13° a day, so your birth time could make this $neighbour.")
                    } else {
                        add("Cast for noon. The Moon stays in $sign for any time on that day.")
                    }
                }
            }
            return Chapter(
                point = point,
                role = role(point),
                sign = sign,
                secondaryName = if (facts.frame == ZodiacFrame.Vedic) NatalSigns.sanskritOf(sign) else null,
                degree = placement.degreeLabel,
                mechanism = mechanism(facts, point),
                lead = reading?.line ?: placementLibrary?.essence.orEmpty(),
                summary = reading?.body ?: placementLibrary?.inDailyLife.orEmpty(),
                details = details,
                notes = notes,
            )
        }
    }
}
