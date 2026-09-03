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

    const val LOADING_CHART = "Putting your sky back together"
    const val LOADING_CHART_PHASE_1 = "Finding your sky"
    const val LOADING_CHART_PHASE_2 = "Placing the planets"
    const val LOADING_CHART_PHASE_3 = "Mapping the houses"
    const val LOADING_CHART_PHASE_4 = "Connecting the patterns"
    const val LOADING_CHART_DONE = "Your chart is ready"

    const val LOADING_AI = "Reading your chart"
    const val LOADING_AI_PHASE_1 = "Looking for the pattern"
    const val LOADING_AI_PHASE_2 = "There's something here"

    const val LOADING_COMPATIBILITY = "Comparing two skies"
    const val LOADING_TRANSITS = "Checking what's moving"
    const val LOADING_GENERIC = "One moment"

    // ═══════════════════════════════════════════════════════════
    //  Empty States
    // ═══════════════════════════════════════════════════════════

    const val EMPTY_JOURNAL_TITLE = "Nothing written yet."
    const val EMPTY_JOURNAL_SUBTITLE = "Maybe tonight."

    const val EMPTY_COMPATIBILITY_TITLE = "You + someone?"
    const val EMPTY_COMPATIBILITY_SUBTITLE = "There are two skies waiting to meet."

    const val EMPTY_SAVED_TITLE = "Nothing saved yet."
    const val EMPTY_SAVED_SUBTITLE = "When something feels worth keeping, leave it here."

    const val EMPTY_HISTORY_TITLE = "Nothing to look back on yet."
    const val EMPTY_HISTORY_SUBTITLE = ""

    const val EMPTY_ASK_TITLE = "What's keeping you up tonight?"

    // ═══════════════════════════════════════════════════════════
    //  Error States
    // ═══════════════════════════════════════════════════════════

    const val ERROR_NETWORK = "The sky went quiet for a second."
    const val ERROR_NETWORK_SUBTITLE = "Check your connection and try again."

    const val ERROR_SERVER = "Something shifted unexpectedly."
    const val ERROR_SERVER_SUBTITLE = "We're looking into it. Try again shortly."

    const val ERROR_AUTH = "We couldn't verify who you are."
    const val ERROR_AUTH_SUBTITLE = "Try signing in again."

    const val ERROR_RATE_LIMIT = "Too many questions at once."
    const val ERROR_RATE_LIMIT_SUBTITLE = "Give it a moment, then try again."

    const val ERROR_TOKENS = "You've used your questions for now."
    const val ERROR_TOKENS_SUBTITLE = "Upgrade to Pro or earn more credits."

    const val ERROR_GENERIC = "That didn't land."
    const val ERROR_GENERIC_SUBTITLE = "Try again — it usually works."

    // ═══════════════════════════════════════════════════════════
    //  Success / Feedback States
    // ═══════════════════════════════════════════════════════════

    const val SUCCESS_JOURNAL_SAVED = "We'll keep this one."
    const val SUCCESS_FIRST_CHART = "Now we know where you begin."
    const val SUCCESS_FIRST_QUESTION = "There it is."
    const val SUCCESS_FIRST_COMPATIBILITY = "Now there are two skies to compare."
    const val SUCCESS_FIRST_JOURNAL = "You left something here."
    const val SUCCESS_REPORT_COMPLETE = "There's more to this story."
    const val SUCCESS_PURCHASE = "You're in."
    const val SUCCESS_INSIGHT_SAVED = "Kept."

    // ═══════════════════════════════════════════════════════════
    //  Premium / Paywall Copy
    // ═══════════════════════════════════════════════════════════

    const val PREMIUM_HEADLINE = "The part you've been avoiding"
    const val PREMIUM_FREE_LABEL = "A glimpse"
    const val PREMIUM_PRO_LABEL = "The full story"

    const val PREMIUM_BENEFIT_AI = "Ask the questions you usually keep to yourself"
    const val PREMIUM_BENEFIT_REPORTS = "See the patterns behind what keeps happening"
    const val PREMIUM_BENEFIT_COMPATIBILITY = "Understand how two people actually meet"
    const val PREMIUM_BENEFIT_TRANSITS = "Know what's changing before you feel it"
    const val PREMIUM_BENEFIT_JOURNAL = "A journal that remembers your sky"
    const val PREMIUM_BENEFIT_YEAR = "See the shape of your year ahead"

    const val PREMIUM_REVEAL_TEASE = "There's more here."

    // ═══════════════════════════════════════════════════════════
    //  Contextual Greetings
    // ═══════════════════════════════════════════════════════════

    /** Returns a time-appropriate greeting. No name — the name lives elsewhere. */
    fun greeting(hour: Int): String = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..20 -> "Good evening"
        else -> "Good evening"
    }

    // ═══════════════════════════════════════════════════════════
    //  Do / Don't Daily Format
    // ═══════════════════════════════════════════════════════════

    const val EMBRACE_LABEL = "Do"
    const val RELEASE_LABEL = "Don't"
    const val DO_LABEL = "Do"
    const val DONT_LABEL = "Don't"

    // ═══════════════════════════════════════════════════════════
    //  Recommended Questions
    // ═══════════════════════════════════════════════════════════

    const val QUESTIONS_HEADLINE = "WHAT TO ASK TODAY"
    const val QUESTIONS_ASK_BAR_PLACEHOLDER = "What's on your mind..."

    // ═══════════════════════════════════════════════════════════
    //  Daily Reading
    // ═══════════════════════════════════════════════════════════

    const val DAILY_READING_EYEBROW = "YOUR DAY AT A GLANCE"
    const val DAILY_READING_CTA = "Dive deeper"
}
