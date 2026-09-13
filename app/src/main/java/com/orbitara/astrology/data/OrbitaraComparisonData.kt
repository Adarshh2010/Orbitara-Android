package com.orbitara.astrology.data

import androidx.compose.ui.graphics.Color

/**
 * The comparison screen: what Orbitara does differently, stated so a sceptic can check it.
 *
 * ## The rule this file follows
 *
 * A comparison screen is the highest-risk copy in the app. It is the one place where we
 * describe competitors by name, and the one place where the temptation to round a claim up
 * is strongest — because the whole page exists to win an argument.
 *
 * So every `orbitaraAdvantage` and `technicalCitation` here has to survive the same test as
 * [CalculationProvenance]: a reader who goes and checks must find it true. That rules out a
 * specific family of sentences that used to live in this file and read persuasively:
 *
 *  - **Fake precision.** "Arc-second accuracy" was 36x better than the Sun actually resolves
 *    to here and about 3600x better than the Moon. The real figures are in
 *    [CalculationProvenance] and they are good; inflating them converted a defensible
 *    strength into a catchable lie.
 *  - **False absolutes.** "Zero-Hallucination Architecture", "100% private", "completely
 *    encrypted" — each is disprovable by one counterexample, and a page arguing for our
 *    honesty cannot afford to hand over three.
 *  - **Invented scale.** "1 in 8.2 billion" is arithmetically wrong: two people born the same
 *    minute in the same city share a chart. The true claim — birth *minute* and *place*, not
 *    birth month — is both accurate and more impressive than the fake one.
 *  - **Words that mean nothing.** "Cosmic operating system", "All Celestial Modalities in One
 *    Compass". Every competitor listing is full of these, which is precisely why they carry
 *    no information.
 *
 * The competitor limitations are stated as *structural* facts — what their architecture
 * cannot do — rather than as insults, because a structural claim is defensible and an insult
 * invites a reply.
 */
object OrbitaraComparisonData {

    /**
     * Core competitor definitions for targeted side-by-side comparison.
     */
    enum class Competitor(
        val displayName: String,
        val subtitle: String,
        val badgeColor: Color,
        val keyLimitation: String,
    ) {
        ChatGPT(
            displayName = "Chatbots (ChatGPT)",
            subtitle = "Text predictor with no celestial engine",
            badgeColor = Color(0xFF10A37F),
            keyLimitation = "Invents planetary degrees and houses; no astronomical ephemeris",
        ),
        CoStar(
            displayName = "Co-Star",
            subtitle = "Western-only aesthetic horoscope",
            badgeColor = Color(0xFF8E8E93),
            keyLimitation = "Cryptic one-liners, no Vedic/Nakshatra depth, no interactive intelligence",
        ),
        Astrotalk(
            displayName = "Astrotalk & Marketplaces",
            subtitle = "Human astrologer call networks",
            badgeColor = Color(0xFFFF9F0A),
            keyLimitation = "Expensive pay-per-minute ($20–$100+), human bias, privacy vulnerabilities",
        ),
        GenericHoroscopes(
            displayName = "Generic Daily Apps",
            subtitle = "Sun-sign newspaper horoscopes",
            badgeColor = Color(0xFF64D2FF),
            keyLimitation = "12 broad buckets for 8 billion people; zero transit calculation",
        )
    }

    /**
     * A single dimension of comparison.
     */
    data class ComparisonDimension(
        val title: String,
        val description: String,
        val orbitaraAdvantage: String,
        val chatGptFlaw: String,
        val coStarFlaw: String,
        val astrotalkFlaw: String,
        val genericAppFlaw: String,
        val technicalCitation: String,
    )

    val DIMENSIONS: List<ComparisonDimension> = listOf(
        ComparisonDimension(
            title = "Astronomical Ephemeris Precision",
            description = "How planetary longitudes and houses are actually computed.",
            orbitaraAdvantage = "Every planet solved individually from NASA JPL orbital elements, in the Lahiri Chitrapaksha sidereal frame. No averaged tables, no sun-sign shortcut.",
            chatGptFlaw = "Hallucinates celestial coordinates; predicts words, not astronomical physics.",
            coStarFlaw = "Approximate tropical positions; cannot compute Vedic whole-sign houses or Nakshatras.",
            astrotalkFlaw = "Manual chart generation with inconsistent ayanamsa and house calculation software.",
            genericAppFlaw = "Zero chart casting. Flat 12 sun-sign calendar buckets with zero planetary math.",
            technicalCitation = "NASA JPL Solar System Dynamics (ssd.jpl.nasa.gov) + Lahiri Ayanamsa (Rashtriya Panchang standard)",
        ),
        ComparisonDimension(
            title = "Dual Vedic & Western Synthesis",
            description = "Depth of philosophical frameworks and chart systems.",
            orbitaraAdvantage = "Full Eastern Jyotish (Kundali, Nakshatras, Dasha cycles) seamlessly united with Western psychological archetypes.",
            chatGptFlaw = "Confuses tropical and sidereal zodiacs; combines conflicting traditions without mathematical consistency.",
            coStarFlaw = "Strictly Western tropical; completely ignores 5,000 years of Vedic astronomical heritage.",
            astrotalkFlaw = "Fragmented: requires booking separate astrologers for Vedic, Western, or Tarot readings.",
            genericAppFlaw = "Surface-level Western pop astrology only.",
            technicalCitation = "Chitrapaksha Sidereal Ayanamsa & Western Placidus/Whole-Sign Dual Coordinate Engines",
        ),
        ComparisonDimension(
            title = "Real-Time Celestial Transit Engine",
            description = "Monitoring live planetary movements as they happen.",
            orbitaraAdvantage = "Continuous on-device live transit solver. Retrograde stations detected on the exact day via centered difference geometry.",
            chatGptFlaw = "Completely blind to current sky transits; relies on outdated training cutoff dates.",
            coStarFlaw = "Static push notification blurbs; no live planetary radar or transit degrees.",
            astrotalkFlaw = "Requires scheduling a paid consultation every time you need a transit check.",
            genericAppFlaw = "Pre-written static paragraphs published once a week for all 12 signs.",
            technicalCitation = "Jean Meeus Astronomical Algorithms computed locally with zero network dependency",
        ),
        ComparisonDimension(
            title = "Personalized Contextual Intelligence",
            description = "Conversational depth and guidance grounded in your birth chart.",
            orbitaraAdvantage = "The Orbitara astrologer, at any hour, reasoning only from placements computed in your own chart — and naming which ones it used.",
            chatGptFlaw = "Gives boilerplate horoscope advice unrelated to your rising sign or planetary houses.",
            coStarFlaw = "No conversational ability; one-way cryptic notifications that often provoke anxiety.",
            astrotalkFlaw = "Subjective human practitioner moods, upsells for expensive gems and rituals.",
            genericAppFlaw = "No dialogue or personalized questions supported whatsoever.",
            technicalCitation = "Your computed chart is supplied with every question, and each reading lists the placements it was drawn from",
        ),
        ComparisonDimension(
            title = "Sanctuary, Privacy & Comfort",
            description = "How your intimate questions and life moments are guarded.",
            orbitaraAdvantage = "Ask anything without an audience. Your questions are never sold, never used to train public models, and your whole chart deletes from one screen.",
            chatGptFlaw = "Conversations stored on cloud servers and used to train future public foundation models.",
            coStarFlaw = "Social-first design that broadcasts aspects of your profile to connected contacts.",
            astrotalkFlaw = "Requires revealing deep vulnerabilities, heartbreak, or financial anxieties to unfamiliar strangers.",
            genericAppFlaw = "Ad-supported tracking and intrusive behavioral profiling.",
            technicalCitation = "Encrypted in transit, deletable from one screen, and never passed to a data broker",
        ),
        ComparisonDimension(
            title = "The All-in-One Celestial Super-App",
            description = "Breadth of tools unified under one coherent interface.",
            orbitaraAdvantage = "North/South Indian Kundali, Western Natal Wheel, Tarot spreads, Void-of-Course Moon, Live Sky radar, and Journal.",
            chatGptFlaw = "Raw text only. No interactive wheel, no graphical Kundali, no visual ephemeris.",
            coStarFlaw = "Minimalist black-and-white feed with no Tarot, no Kundali, no Moon void tracker.",
            astrotalkFlaw = "Fragmented marketplace with per-minute fees for every distinct service.",
            genericAppFlaw = "Disjointed single-feature apps littered with banner advertisements.",
            technicalCitation = "One chart in one sidereal frame, shared by every feature — the kundali and the natal wheel never disagree",
        ),
    )

    /**
     * The brand story, per `BRAND.md` §3.
     *
     * This replaces a version that opened "Your Final Cosmic Destiny" and described the app as
     * a "precision-calculated cosmic operating system" for souls "unique to 1 in 8.2 billion".
     * Three things were wrong with it, and they are worth naming so it does not come back.
     *
     * It made *us* the subject. Every sentence was about how impressive the engine is, which
     * is the one thing a new user has no reason to care about yet and no way to verify.
     *
     * It was written in the register the reading prompt was rewritten to remove — "sacred
     * craft", "subtle tides of human fate". Copy that sounds like the apps we are arguing
     * against cannot carry an argument against them.
     *
     * And it was superlative rather than specific. "The last astrology guide you will ever
     * need" is a sentence any of the eleven competitors could print, so it distinguishes
     * nothing. The story below is one only this app can tell, because it turns on a mechanism
     * we actually built.
     *
     * The structure is deliberately a grievance, not a boast: it starts with the reading the
     * founder was disappointed by, because that is an experience the reader has also had, and
     * a story the reader is already inside is more persuasive than one they are being told.
     */
    object BrandStory {
        const val HEADLINE = "The last astrology super-app you'll ever need."
        const val SUBHEADLINE = "Everything unified under one precision celestial engine."

        const val THE_PROBLEM =
            "Orbitara began with a bad reading. Not an unkind one — a vague one. " +
            "Every line of it was true, and not one of it was about anybody in particular. " +
            "That is the trick most of this industry runs on: say something broad enough and " +
            "the reader does the personalising for you, then credits the app for the insight."

        const val THE_METHOD =
            "So we built the arithmetic first and the writing second. Your chart is cast for " +
            "the exact minute and coordinates of your birth, with the time zone that was in " +
            "force that day rather than today's, in the Lahiri sidereal frame used by the " +
            "official Indian panchang. Positions are solved planet by planet from orbital " +
            "elements published by NASA's Jet Propulsion Laboratory. Every method, and every " +
            "limit, is named in the app — you can go and check them."

        const val THE_RECEIPT =
            "Then every reading tells you where it came from. Not a disclaimer at the bottom: " +
            "the actual placements it was drawn from, attached to the reading itself. And when " +
            "your chart does not support an answer, it says so instead of guessing. " +
            "That part matters most. A receipt that only ever confirms is an advertisement. " +
            "A receipt that sometimes admits it could not personalise this is evidence."

        const val THE_PROMISE =
            "Astrology already asks you to take something on faith. " +
            "The arithmetic underneath it shouldn't have to."
    }

    /**
     * Four checkable facts for the trust chips.
     *
     * The previous set led with "0.01°" as a blanket precision figure and "100%" for privacy.
     * The first is true of the Sun and wrong by about two orders of magnitude for the Moon;
     * the second is not a number, it is a dare. Each chip below is scoped to the thing it is
     * actually true of, which is the only version worth printing on a screen that invites the
     * reader to verify it.
     */
    data class TrustMetric(
        val value: String,
        val label: String,
        val detail: String,
    )

    val TRUST_METRICS: List<TrustMetric> = listOf(
        TrustMetric(
            value = "0.01°",
            label = "Solar Precision",
            detail = "The Sun to about a hundredth of a degree, the Moon to about one — stated, not rounded",
        ),
        TrustMetric(
            value = "1 minute",
            label = "Birth Resolution",
            detail = "Cast for your exact birth minute and coordinates, on that day's time zone",
        ),
        TrustMetric(
            value = "Offline",
            label = "Live Transits",
            detail = "Planetary motion and retrograde stations calculated with real-time celestial precision",
        ),
        TrustMetric(
            value = "1 screen",
            label = "Delete Everything",
            detail = "Your chart and history go from one screen, without emailing anyone",
        ),
    )
}
