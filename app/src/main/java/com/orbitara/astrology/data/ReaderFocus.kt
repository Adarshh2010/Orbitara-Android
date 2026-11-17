package com.orbitara.astrology.data

import java.time.LocalDate

/**
 * What the reader said is on their mind during onboarding, read as topics.
 *
 * The answer is stored as the chosen labels joined with ", " ("Love & that one person, Money,
 * wealth & security"), and one label holds a comma of its own, so topics are found by their own
 * words rather than by splitting. The first one, in the order the options are shown, leads.
 */
object ReaderFocus {

    /** Each topic, the words that find it in the stored answer, and the planet that speaks to it. */
    enum class Topic(internal val match: String, val planet: String, val label: String) {
        Love("Love", "Venus", "Love"),
        Money("Money", "Jupiter", "Money"),
        Path("life path", "Saturn", "Your path"),
        Mind("overactive mind", "Mercury", "Your mind"),
        Work("Work", "Mars", "Work"),
    }

    fun topics(coreFocus: String): List<Topic> = Topic.entries.filter { coreFocus.contains(it.match, ignoreCase = true) }

    fun primary(coreFocus: String): Topic? = topics(coreFocus).firstOrNull()

    /** The first paywall's headline, about what the reader came for rather than about features. */
    fun paywallHeadline(topic: Topic): String = when (topic) {
        Topic.Love -> "What happens next\nfor you in love."
        Topic.Money -> "When the money\nturns your way."
        Topic.Path -> "Where your path\nis pointing."
        Topic.Mind -> "Why your mind\nwon't rest."
        Topic.Work -> "Your next move\nat work."
    }

    /** One true line from the reader's own chart about their topic: "Venus in Scorpio", and what it means. */
    data class Line(val topic: Topic, val placement: String, val lead: String, val body: String)

    fun line(topic: Topic, sign: String): Line {
        val reading = when (topic) {
            Topic.Love -> PlacementInterpretations.venus(sign)
            Topic.Money -> PlacementInterpretations.jupiter(sign)
            Topic.Path -> PlacementInterpretations.saturn(sign)
            Topic.Mind -> PlacementInterpretations.mercury(sign)
            Topic.Work -> PlacementInterpretations.mars(sign)
        }
        return Line(topic, "${topic.planet} in $sign", reading.essence, reading.inDailyLife)
    }

    /** The line for the reader's first topic, in the Western zodiac the reveal speaks; null without a cast planet. */
    fun line(coreFocus: String, chart: NatalChartData?, birthDate: LocalDate?): Line? {
        val topic = primary(coreFocus) ?: return null
        val longitude = chart?.westernView(birthDate)?.getPlanet(topic.planet)?.longitude
            ?.takeIf { it != 0.0 && it.isFinite() } ?: return null
        return line(topic, ChartMath.signOf(ChartMath.norm360(longitude)))
    }
}
