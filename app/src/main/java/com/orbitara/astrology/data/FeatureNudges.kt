package com.orbitara.astrology.data

import android.content.Context

/**
 * One quiet suggestion after an answer, for the part of the app that fits what was just asked:
 * a love question points to Compatibility (with their name when the reader has added them),
 * stress and overthinking to Orba, a choice between two paths to Tarot, numbers to Numerology,
 * next year to Your 2027, intimacy to its reading, anything else to Palm reading.
 *
 * Kept rare on purpose: at most every third answer, never the same feature twice in a row,
 * never after small talk, never for something the reader already owns. It reads as the
 * astrologer remembering the rest of the house, not as an advert.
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
    private const val EVERY = 3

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
        return when {
            has("intima", " sex", "desire", "chemistry", "physical", "bedroom") -> Feature.INTIMACY
            has("stress", "anxious", "anxiety", "overthink", "worried", "worry", "tension", "bother", "self doubt",
                "self-doubt", "sad", "lonely", "can't sleep", "cant sleep", "panic", "pareshan", "dar lag") -> Feature.ORBA
            has("love", "crush", "boyfriend", "girlfriend", "partner", " ex ", " ex?", "marri", "shaadi", "shadi",
                "pyaar", "pyar", "relationship", "husband", "wife", "dating", "propose") -> Feature.COMPATIBILITY
            has("should i", "which one", " or not", "choose", "decide", "decision", "kya karu", "kya karoon") -> Feature.TAROT
            has("numerolog", "lucky number", "life path", "my number", "name number") -> Feature.NUMEROLOGY
            has("next year", "2027", "coming year", "future", "aane wala", "agle saal") -> Feature.YEAR_2027
            else -> Feature.PALM
        }
    }

    /** The suggestion for this answer, or null. Counts the answer either way. */
    fun after(context: Context, question: String, person: String?, ownsYear2027: Boolean): Nudge? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val since = prefs.getInt("since", EVERY - 1) + 1
        prefs.edit().putInt("since", since).apply()
        if (since < EVERY) return null
        val feature = featureFor(question) ?: return null
        if (feature == Feature.YEAR_2027 && ownsYear2027) return null
        if (feature.name == prefs.getString("last", null)) return null
        val options = lines(feature, person)
        val turn = prefs.getInt("turn_${feature.name}", 0)
        val (line, action) = options[turn % options.size]
        prefs.edit()
            .putInt("since", 0)
            .putString("last", feature.name)
            .putInt("turn_${feature.name}", turn + 1)
            .apply()
        return Nudge(feature, line, action)
    }
}
