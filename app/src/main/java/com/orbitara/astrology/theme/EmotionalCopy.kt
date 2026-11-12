package com.orbitara.astrology.theme

/**
 * The product's voice, as constants.
 *
 * ## Why copy lives in a file rather than in each screen
 *
 * When forty screens each write their own empty-state string, the product speaks with forty
 * voices. One says "No data available", another says "Nothing here yet", a third says
 * "You haven't added anything." The inconsistency is invisible to any single screen's author
 * and obvious to the reader, because the reader sees all forty in the same session.
 *
 * Centralising is what makes the voice consistent, and consistency is what makes the voice
 * feel like a person rather than a committee.
 *
 * ## Tone rule
 *
 * 80% calm. 15% playful. 5% provocative.
 * The rare provocative moments become more powerful because they are rare.
 */
object EmotionalCopy {

    // ═══════════════════════════════════════════════════════════
    //  Loading States
    // ═══════════════════════════════════════════════════════════

    const val LOADING_CHART = "Calculating your birth chart..."
    const val LOADING_CHART_PHASE_1 = "Locating planetary positions..."
    const val LOADING_CHART_PHASE_2 = "Mapping house placements..."
    const val LOADING_CHART_PHASE_3 = "Analysing aspects..."
    const val LOADING_CHART_PHASE_4 = "Finalising your chart..."
    const val LOADING_CHART_DONE = "Your chart is ready"

    const val LOADING_AI = "Reading your chart..."
    const val LOADING_AI_PHASE_1 = "Analysing planetary patterns..."
    const val LOADING_AI_PHASE_2 = "Interpreting the aspects..."

    const val LOADING_COMPATIBILITY = "Comparing your charts..."
    const val LOADING_TRANSITS = "Checking current transits..."
    const val LOADING_GENERIC = "Loading..."

    // ═══════════════════════════════════════════════════════════
    //  Empty States
    // ═══════════════════════════════════════════════════════════

    const val EMPTY_JOURNAL_TITLE = "No entries yet"
    const val EMPTY_JOURNAL_SUBTITLE = "Start writing to track your reflections."

    const val EMPTY_COMPATIBILITY_TITLE = "No partner added"
    const val EMPTY_COMPATIBILITY_SUBTITLE = "Add someone to compare your birth charts."

    const val EMPTY_SAVED_TITLE = "Nothing saved yet"
    const val EMPTY_SAVED_SUBTITLE = "Save readings you want to revisit."

    const val EMPTY_HISTORY_TITLE = "No history yet"
    const val EMPTY_HISTORY_SUBTITLE = ""

    const val EMPTY_ASK_TITLE = "Ask about your chart"

    // ═══════════════════════════════════════════════════════════
    //  Error States
    // ═══════════════════════════════════════════════════════════

    const val ERROR_NETWORK = "Connection lost"
    const val ERROR_NETWORK_SUBTITLE = "Check your internet and try again."

    const val ERROR_SERVER = "Something went wrong"
    const val ERROR_SERVER_SUBTITLE = "Please try again in a moment."

    const val ERROR_AUTH = "Sign-in required"
    const val ERROR_AUTH_SUBTITLE = "Please sign in again to continue."

    const val ERROR_RATE_LIMIT = "Too many requests"
    const val ERROR_RATE_LIMIT_SUBTITLE = "Please wait a moment before trying again."

    const val ERROR_TOKENS = "Daily limit reached"
    const val ERROR_TOKENS_SUBTITLE = "Pro gives you up to ${com.orbitara.astrology.data.SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} personal questions a day."

    const val ERROR_GENERIC = "Something went wrong"
    const val ERROR_GENERIC_SUBTITLE = "Tap to try again."

    // ═══════════════════════════════════════════════════════════
    //  Success / Feedback States
    // ═══════════════════════════════════════════════════════════

    const val SUCCESS_JOURNAL_SAVED = "Entry saved"
    const val SUCCESS_FIRST_CHART = "Chart calculated"
    const val SUCCESS_FIRST_QUESTION = "Reading complete"
    const val SUCCESS_FIRST_COMPATIBILITY = "Synastry ready"
    const val SUCCESS_FIRST_JOURNAL = "Journal entry saved"
    const val SUCCESS_REPORT_COMPLETE = "Full report ready"
    const val SUCCESS_PURCHASE = "Pro unlocked"
    const val SUCCESS_INSIGHT_SAVED = "Saved"

    // ═══════════════════════════════════════════════════════════
    //  Premium / Paywall Copy
    // ═══════════════════════════════════════════════════════════

    const val PREMIUM_HEADLINE = "Your whole chart, read in full"
    const val PREMIUM_FREE_LABEL = "Free"
    const val PREMIUM_PRO_LABEL = "Pro"

    const val PREMIUM_BENEFIT_AI = "Up to ${com.orbitara.astrology.data.SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} personal questions a day"
    const val PREMIUM_BENEFIT_REPORTS = "Detailed planetary reports and analysis"
    const val PREMIUM_BENEFIT_COMPATIBILITY = "Full synastry and compatibility readings"
    const val PREMIUM_BENEFIT_TRANSITS = "Real-time transit alerts and forecasts"
    const val PREMIUM_BENEFIT_JOURNAL = "Astrological journal with chart snapshots"
    const val PREMIUM_BENEFIT_YEAR = "Yearly forecast with key dates"

    const val PREMIUM_REVEAL_TEASE = "There's more here."

    // ═══════════════════════════════════════════════════════════
    //  Contextual Greetings
    // ═══════════════════════════════════════════════════════════

    /** Returns a time-appropriate greeting. No name — the name lives elsewhere. */
    fun greeting(hour: Int): String = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Late night"
    }

    // ═══════════════════════════════════════════════════════════
    //  Daily Horoscope (DO / DON'T)
    // ═══════════════════════════════════════════════════════════

    const val EMBRACE_LABEL = "DO"
    const val RELEASE_LABEL = "DON'T"
    const val DO_LABEL = "DO"
    const val DONT_LABEL = "DON'T"

    // ═══════════════════════════════════════════════════════════
    //  Questions & Chat
    // ═══════════════════════════════════════════════════════════

    const val QUESTIONS_HEADLINE = "ASK YOUR CHART"
    const val QUESTIONS_ASK_BAR_PLACEHOLDER = "Ask anything about your horoscope..."

    // ═══════════════════════════════════════════════════════════
    //  Daily Reading
    // ═══════════════════════════════════════════════════════════

    const val DAILY_READING_EYEBROW = "DAILY HOROSCOPE"
    const val DAILY_READING_CTA = "Expand"

    // ═══════════════════════════════════════════════════════════
    //  Partner & Emotional Bond ("Your Person")
    // ═══════════════════════════════════════════════════════════

    const val PARTNER_SECTION_TITLE = "COMPATIBILITY"
    const val PARTNER_LOCK_IN_CTA = "Add Partner"
    const val PARTNER_PROFILE_TITLE = "Your Partner"
    const val PARTNER_BOND_SUBTITLE = "Synastry overview"
}
