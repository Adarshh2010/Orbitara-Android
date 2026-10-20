package com.orbitara.astrology.data

import android.content.Context

/**
 * Now and then, one quiet suggestion after an answer, only when another part of the app would
 * genuinely help with what was just asked: a question about a particular relationship points to
 * Compatibility (with their name when the reader has added them), stress and overthinking to
 * Orba, a choice between two paths to Tarot, numbers to Numerology, next year to Your 2027,
 * intimacy to its reading, hands and palm lines to Palm reading. Anything else gets nothing.
 *
 * Rare on purpose, because a reader who feels sold to stops asking:
 *  - never in a reader's first few answers: those are only answers;
 *  - at most one a day, and only after several answers without one;
 *  - a feature rests for days once suggested, and for three weeks once the reader closes it;
 *  - three closes and the suggestions stop for a month;
 *  - never for something the reader already owns.
 */
object FeatureNudges {

    enum class Feature(val link: String) {
        COMPATIBILITY("orbitara://match"),
        ORBA("orba"),
        TAROT("orbitara://tarot"),
        NUMEROLOGY("orbitara://numerology"),
        YEAR_2027("orbitara://year-2027"),
        INTIMACY("intimacy"),
        PALM("orbitara://palm"),
    }

    data class Nudge(val feature: Feature, val line: String, val action: String)

    private const val PREFS = "orbitara_feature_nudges"
    /** Answers a reader gets before any suggestion at all. */
    private const val FIRST_ANSWERS_FREE = 4
    /** Answers between two suggestions, at the least. */
    private const val ANSWERS_BETWEEN = 6
    private const val FEATURE_REST_DAYS = 5L
    private const val CLOSED_REST_DAYS = 21L
    private const val CLOSES_BEFORE_PAUSE = 3
    private const val PAUSE_DAYS = 30L

    private fun lines(feature: Feature, person: String?): List<Pair<String, String>> = when (feature) {
        Feature.COMPATIBILITY -> if (person != null) listOf(
            "See how you and $person fit, chart to chart." to "Check your match",
            "Where you and $person click, and where you clash." to "Compare your charts",
            "The two of you, read together, takes a minute." to "See you and $person",
        ) else listOf(
            "Curious how the two of you really fit? Compare your charts." to "Check a match",
            "Their birthday is enough to read the two of you together." to "Compare your charts",
        )
        Feature.ORBA -> listOf(
            "When the mind won't settle, three quiet minutes in Orba help." to "Open Orba",
            "Write what is bothering you in Orba, and let it go." to "Put it down in Orba",
            "Overthinking it? Orba is a quiet place to set it down." to "Open Orba",
        )
        Feature.TAROT -> listOf(
            "Torn between two paths? Pull three cards on it." to "Draw three cards",
            "Sometimes the cards say what you already know." to "Pull a card",
        )
        Feature.NUMEROLOGY -> listOf(
            "Your birth date carries a number of its own. See what yours says." to "Find your number",
            "Your life path number, worked out from your birth date." to "See your numbers",
        )
        Feature.YEAR_2027 -> listOf(
            "Your 2027, month by month, from your own chart." to "See your 2027",
            "What next year is carrying for you, month by month." to "Read your 2027",
        )
        Feature.INTIMACY -> listOf(
            "How you love up close, read from your chart." to "Read your intimacy",
            "What you need and rarely say, read gently." to "See how you love",
        )
        Feature.PALM -> listOf(
            "Your hands carry their own story. A photo is all it takes." to "Read my palm",
            "Your palm lines, read from one photo of your hand." to "Read your palm",
        )
    }

    /** The feature a question points to, or null for small talk. */
    internal fun featureFor(question: String): Feature? {
        val q = " ${question.lowercase()} "
        if (q.trim().length < 12) return null
        fun has(vararg words: String) = words.any { q.contains(it) }
        // Only a clear match: a vague question gets no suggestion, ever.
        return when {
            has("intimacy", "intimate", " sex", "sexual", "bedroom", "physical chemistry") -> Feature.INTIMACY
            has("stress", "anxious", "anxiety", "overthink", "worried", "worrying", "tension", "bothering me",
                "self doubt", "self-doubt", "can't sleep", "cant sleep", "panic", "pareshan", "dar lag") -> Feature.ORBA
            has("crush", "boyfriend", "girlfriend", "my partner", " my ex", "marry him", "marry her", "marriage with",
                "relationship with", "husband", "wife", "does he", "does she", "will he", "will she", "propose") -> Feature.COMPATIBILITY
            has("should i", "which one should", " or not", "choose between", "kya karu", "kya karoon") -> Feature.TAROT
            has("numerolog", "lucky number", "life path number", "name number") -> Feature.NUMEROLOGY
            has("next year", "2027", "coming year", "agle saal") -> Feature.YEAR_2027
            has("palm", "hand lines", "lines on my hand", "life line", "fate line", "heart line") -> Feature.PALM
            else -> null
        }
    }

    /** The suggestion for this answer, or usually null. Counts the answer either way. */
    fun after(
        context: Context,
        question: String,
        person: String?,
        ownsYear2027: Boolean,
        today: java.time.LocalDate = java.time.LocalDate.now(),
    ): Nudge? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val answers = prefs.getInt("answers", 0) + 1
        val since = prefs.getInt("since", ANSWERS_BETWEEN) + 1
        prefs.edit().putInt("answers", answers).putInt("since", since).apply()

        val feature = featureFor(question) ?: return null
        val day = today.toEpochDay()
        fun daysSince(key: String): Long = prefs.getLong(key, Long.MIN_VALUE).let { if (it == Long.MIN_VALUE) Long.MAX_VALUE else day - it }
        if (answers <= FIRST_ANSWERS_FREE) return null
        if (since < ANSWERS_BETWEEN) return null
        if (daysSince("shown_day") < 1) return null
        if (daysSince("paused_day") < PAUSE_DAYS) return null
        if (feature == Feature.YEAR_2027 && ownsYear2027) return null
        if (daysSince("shown_${feature.name}") < FEATURE_REST_DAYS) return null
        if (daysSince("closed_${feature.name}") < CLOSED_REST_DAYS) return null

        val options = lines(feature, person)
        val turn = prefs.getInt("turn_${feature.name}", 0)
        val (line, action) = options[turn % options.size]
        prefs.edit()
            .putInt("since", 0)
            .putLong("shown_day", day)
            .putLong("shown_${feature.name}", day)
            .putInt("turn_${feature.name}", turn + 1)
            .apply()
        return Nudge(feature, line, action)
    }

    /** The reader closed a suggestion: that feature rests three weeks; three closes pause them all. */
    fun closed(context: Context, feature: Feature, today: java.time.LocalDate = java.time.LocalDate.now()) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val closes = prefs.getInt("closes", 0) + 1
        prefs.edit().apply {
            putLong("closed_${feature.name}", today.toEpochDay())
            if (closes >= CLOSES_BEFORE_PAUSE) {
                putLong("paused_day", today.toEpochDay())
                putInt("closes", 0)
            } else {
                putInt("closes", closes)
            }
        }.apply()
    }
}
