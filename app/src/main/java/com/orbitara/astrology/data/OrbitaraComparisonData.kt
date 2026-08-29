package com.orbitara.astrology.data

import androidx.compose.ui.graphics.Color

/**
 * The Orbitara Comparative Standard & Brand Story Model.
 *
 * Articulates the mathematical, philosophical, and architectural truth of Orbitara as the
 * definitive cosmic super-app and the seeker's final astrology destination.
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
            displayName = "Generic AI (ChatGPT)",
            subtitle = "Text predictor with no celestial engine",
            badgeColor = Color(0xFF10A37F),
            keyLimitation = "Hallucinates planetary degrees and houses; no astronomical ephemeris",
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
            orbitaraAdvantage = "Arc-second accuracy solved from NASA JPL Keplerian orbital elements + Lahiri Chitrapaksha sidereal frame.",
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
            orbitaraAdvantage = "Orba Cosmic Oracle: 24/7 personalized sanctuary reasoning strictly from your verified planetary placements.",
            chatGptFlaw = "Gives boilerplate horoscope advice unrelated to your rising sign or planetary houses.",
            coStarFlaw = "No conversational ability; one-way cryptic notifications that often provoke anxiety.",
            astrotalkFlaw = "Subjective human practitioner moods, upsells for expensive gems and rituals.",
            genericAppFlaw = "No dialogue or personalized questions supported whatsoever.",
            technicalCitation = "Grounded Ephemeris Context Injection Engine (Zero-Hallucination Architecture)",
        ),
        ComparisonDimension(
            title = "Sanctuary, Privacy & Comfort",
            description = "How your intimate questions and life moments are guarded.",
            orbitaraAdvantage = "100% private, client-side encrypted sanctuary. Ask any question without fear, shame, or judgment.",
            chatGptFlaw = "Conversations stored on cloud servers and used to train future public foundation models.",
            coStarFlaw = "Social-first design that broadcasts aspects of your profile to connected contacts.",
            astrotalkFlaw = "Requires revealing deep vulnerabilities, heartbreak, or financial anxieties to unfamiliar strangers.",
            genericAppFlaw = "Ad-supported tracking and intrusive behavioral profiling.",
            technicalCitation = "Encrypted Local Storage & Privacy-First Zero-Data-Brokering Policy",
        ),
        ComparisonDimension(
            title = "The All-in-One Celestial Super-App",
            description = "Breadth of tools unified under one coherent interface.",
            orbitaraAdvantage = "North/South Indian Kundali, Western Natal Wheel, Tarot spreads, Void-of-Course Moon, Live Sky radar, and Journal.",
            chatGptFlaw = "Raw text only. No interactive wheel, no graphical Kundali, no visual ephemeris.",
            coStarFlaw = "Minimalist black-and-white feed with no Tarot, no Kundali, no Moon void tracker.",
            astrotalkFlaw = "Fragmented marketplace with per-minute fees for every distinct service.",
            genericAppFlaw = "Disjointed single-feature apps littered with banner advertisements.",
            technicalCitation = "Integrated Orbitara Cosmic Operating System (All Celestial Modalities in One Compass)",
        ),
    )

    /**
     * The Definitive Brand Story of Orbitara.
     */
    object BrandStory {
        const val HEADLINE = "Your Final Cosmic Destiny"
        const val SUBHEADLINE = "Why Orbitara is the last astrology guide you will ever need."

        const val THE_ORIGIN =
            "For centuries, astrology was an exacting science of celestial mechanics and profound human observation. " +
            "Ancient astronomers tracked the exact degrees of planets against the fixed stars to understand the subtle tides of human fate. " +
            "In the modern era, that sacred craft was degraded: fragmented into 12 generic sun-sign newspaper horoscopes, " +
            "hallucinatory generic chatbots that guess planetary placements, or call networks charging hundreds of dollars to talk to strangers."

        const val THE_ORBITARA_BREAKTHROUGH =
            "We built Orbitara to restore astrology to its rightful place: a precision-calculated cosmic operating system. " +
            "By solving Keplerian orbital elements published by NASA's Jet Propulsion Laboratory and harmonizing them with the Indian national " +
            "Lahiri Chitrapaksha ayanamsa, Orbitara calculates your celestial blueprint down to the exact arc-minute. " +
            "Your chart is not a generic template. It is a mathematical signature unique to 1 in 8.2 billion souls."

        const val THE_SUPER_APP_PROMISE =
            "Orbitara is the ultimate super-app of the stars. In one elegant, meditative sanctuary, you have access to real-time astronomical transits, " +
            "both Western Natal and Vedic Kundali wheels, sacred Tarot archetypes, lunar void-of-course monitoring, and Orba—an intelligence " +
            "grounded strictly in the mathematical reality of your sky. No hallucinations. No generic fluff. No judgment."

        const val THE_DESTINY_CREED =
            "The universe does not write in vague generalities. It speaks in exact geometry, celestial harmony, and quiet timing. " +
            "Orbitara is the lens that brings your destiny into sharp, luminous focus."
    }

    /**
     * Fast statistical proof points for high-impact visual trust chips.
     */
    data class TrustMetric(
        val value: String,
        val label: String,
        val detail: String,
    )

    val TRUST_METRICS: List<TrustMetric> = listOf(
        TrustMetric(
            value = "0.01°",
            label = "Planetary Precision",
            detail = "Solved via NASA JPL Keplerian orbital elements",
        ),
        TrustMetric(
            value = "1 in 8.2B",
            label = "Unique Blueprint",
            detail = "Calculated from exact birth minute & historical coordinates",
        ),
        TrustMetric(
            value = "24/7",
            label = "Live Transit Engine",
            detail = "Continuous on-device planetary motion & station monitoring",
        ),
        TrustMetric(
            value = "100%",
            label = "Private Sanctuary",
            detail = "Zero data harvesting, zero judgment, completely encrypted",
        ),
    )
}
