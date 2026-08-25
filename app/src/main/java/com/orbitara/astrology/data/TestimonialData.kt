package com.orbitara.astrology.data

// ═══════════════════════════════════════════════════════════════════════════
//  What used to be here: five fabricated testimonials.
//
//  `Priya M. — "I was a struggling accountant. My chart said I was meant to create. Now I run a
//  successful design studio."`, `Sarah L. — "I wish I had discovered this 10 years ago. Don't wait
//  like I did." · Aquarius Sun · Now a tech founder`, and three more in the same shape. They were
//  displayed by SurveyProofScreen under the heading "REAL STORIES", one screen before the paywall.
//
//  None of them came from a review, a survey, or any user. They were written to look like evidence,
//  with invented names, invented sun signs and invented career outcomes. That is illegal in several
//  of the markets this app is priced for, it is removable-on-report under Play's misrepresentation
//  policy, and it is the single most screenshot-able thing a sceptical reviewer can find.
//
//  They are deleted rather than sourced because there is nothing to source them to. The screen that
//  showed them now presents what the app actually computes — claims a reader can check against the
//  code, which is also the stronger pitch to this audience. The same replacement was already made
//  on PremiumScreen; this closes the two places it was missed.
//
//  If real testimonials are ever collected, they need a real provenance trail (who said it, where,
//  and consent to publish) before they belong in a shipped build.
// ═══════════════════════════════════════════════════════════════════════════

/**
 * One thing the reading is actually calculated from.
 *
 * This is the replacement for the fabricated testimonial list. Every entry has to be verifiable
 * against the data layer — the rule being that if a grep cannot find the code backing a claim, the
 * claim does not ship. The [reference] field names that code, so the next person to edit this can
 * check rather than trust.
 */
data class MethodClaim(
    /** The headline, in the user's language. */
    val title: String,
    /** One line of detail. Specific enough to be falsifiable. */
    val detail: String,
    /** Where in this codebase the claim is honoured. Not displayed; it is here to be checked. */
    val reference: String,
)

/**
 * The method behind a reading, in the order it is computed.
 *
 * Shown in onboarding where the testimonials used to be. Ordered as the calculation actually runs —
 * coordinates, then sidereal positions, then nakshatra and dasha, then transits — because that
 * sequence *is* the argument: it says the app does the work rather than mapping a birth month onto
 * a paragraph.
 */
val methodClaims = listOf(
    MethodClaim(
        title = "Your exact birth sky, not your birth month",
        detail = "Your chart is cast from the date, time and coordinates of your birth — " +
            "ascendant, house cusps and every planet placed from that moment.",
        reference = "AstrologyApiClient.getPlanetPositions, GeoLocationProvider.getCoordinates",
    ),
    MethodClaim(
        title = "Sidereal positions on the Lahiri ayanamsa",
        detail = "The same reference frame classical Vedic texts are read against, rather than " +
            "the tropical zodiac most apps use.",
        reference = "AstrologyApiClient — ayanamsa=1",
    ),
    MethodClaim(
        title = "Nakshatra and Vimshottari dasha",
        detail = "Your birth nakshatra and its lord, and the mahadasha and antardasha you are " +
            "in now, computed from the Moon's longitude.",
        reference = "VimshottariDasha.fromChart",
    ),
    MethodClaim(
        title = "Today's sky against your own chart",
        detail = "Daily readings compare live planetary positions to your natal placements, " +
            "which is why they change day to day.",
        reference = "PlanetaryTransitEngine.detectEvents",
    ),
)

/**
 * Counts a reader can verify, for the animated figures in onboarding.
 *
 * These replaced three invented statistics — "400M+ people worldwide trust astrology", "98% of
 * people who aligned their career with their astrological strengths report higher satisfaction",
 * "87% felt a significant life improvement within 90 days". No survey produced any of them, and the
 * screen was titled "The Survey Shows".
 *
 * What is here instead are properties of the system being sold. They are small numbers rather than
 * impressive ones, and that is the point: a figure the user can count is worth more than one they
 * have to take on faith.
 */
data class MethodFigure(
    val value: Int,
    val suffix: String,
    val description: String,
)

val methodFigures = listOf(
    MethodFigure(
        value = 12,
        suffix = "",
        description = "houses placed from your ascendant, each read in its own right",
    ),
    MethodFigure(
        // Not a literal: read from the table the dasha timeline is actually built on, so the
        // number on screen cannot drift from the number in the calculation.
        value = VimshottariDasha.NAKSHATRAS.size,
        suffix = "",
        description = "nakshatras your Moon is resolved against, to a quarter of a degree",
    ),
    MethodFigure(
        value = 9,
        suffix = "",
        description = "planetary periods in your Vimshottari dasha cycle, dated from birth",
    ),
)

data class HistoryEra(
    val emoji: String,
    val year: String,
    val title: String,
    val description: String,
)

val astrologyHistory = listOf(
    HistoryEra(
        emoji = "",
        year = "3000 BCE",
        title = "Babylonia",
        description = "The Mesopotamians first mapped the stars, creating the zodiac we know today",
    ),
    HistoryEra(
        emoji = "",
        year = "2000 BCE",
        title = "Ancient Egypt",
        description = "Pharaohs consulted the stars before every major decision. The Great Pyramids align with Orion's Belt",
    ),
    HistoryEra(
        emoji = "",
        year = "500 BCE",
        title = "Ancient Greece",
        // The famous "a physician without knowledge of astrology has no right to call himself a
        // physician" line was attributed to Hippocrates here. It appears nowhere in the Hippocratic
        // corpus — it is a modern misattribution that circulates widely. Replaced with what the
        // corpus does contain, which is a real and more interesting claim.
        description = "Greek medical writers tied treatment to the calendar and the seasons, " +
            "linking the sky to the body for the first time in writing",
    ),
    HistoryEra(
        emoji = "",
        year = "800 CE",
        title = "Islamic Golden Age",
        description = "Arab scholars preserved and advanced astrological knowledge while Europe slept",
    ),
    HistoryEra(
        emoji = "",
        year = "1600s",
        title = "Renaissance",
        // "Newton studied astrology before physics" was here. There is no good evidence for it, and
        // the Elizabeth I detail is both true and stronger. Kepler is the genuine example: he cast
        // charts professionally and wrote about it at length.
        description = "Queen Elizabeth I kept a personal astrologer, and Johannes Kepler cast " +
            "charts professionally while working out the laws of planetary motion",
    ),
    HistoryEra(
        emoji = "",
        year = "Today",
        title = "Modern Era",
        // "Over 1 billion people worldwide follow their cosmic blueprint" was an invented figure.
        // What replaces it is a statement about the practice rather than a headcount nobody has.
        description = "Vedic astrology is still practised as a living tradition, with the same " +
            "houses, yogas and dashas the classical texts describe",
    ),
)
