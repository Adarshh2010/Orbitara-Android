package com.orbitara.astrology.data

import com.orbitara.astrology.data.reports.WesternChart
import java.time.LocalDate
import java.util.Locale

/**
 * "That's so me" lines for Mercury, Venus and Mars in every sign: how a reader talks, loves and
 * fights. The Big Three already have their portraits; these are the smaller placements people
 * rarely see written about, which is exactly why a precise line about them lands.
 *
 * Written to the rule "build for the feeling, pay for it with evidence":
 *  - every line names a concrete situation (a shower rehearsal, a coffee order, eleven tabs),
 *    so it is specific enough that not everyone would nod;
 *  - every line is shown with the placement it comes from, so it is never a cold read;
 *  - tendencies, not verdicts, and nothing unkind played for shock.
 */
object RelatableTraits {

    data class Trait(val planet: String, val sign: String, val line: String, val question: String) {
        val receipt: String get() = "${planet.uppercase(Locale.ROOT)} IN ${sign.uppercase(Locale.ROOT)}"
    }

    private val QUESTIONS = mapOf(
        "Mercury" to "How do I come across when I talk, and how can I be heard better?",
        "Venus" to "What do I really need in love, according to my chart?",
        "Mars" to "What drives me, and what sets me off?",
    )

    fun lines(planet: String, sign: String): List<String> = LINES[planet]?.get(sign).orEmpty()

    val size: Int get() = LINES.values.sumOf { m -> m.values.sumOf { it.size } }

    /** Today's line for this chart, rotating through the three planets and their lines by date. */
    fun forDay(chart: WesternChart, date: LocalDate = LocalDate.now()): Trait? {
        val options = listOf("Venus", "Mercury", "Mars").flatMap { planet ->
            val sign = chart.placements[planet]?.sign ?: return@flatMap emptyList()
            lines(planet, sign).map { Trait(planet, sign, it, QUESTIONS.getValue(planet)) }
        }
        if (options.isEmpty()) return null
        // Interleave planets so consecutive days never repeat a planet.
        val ordered = options.groupBy { it.planet }.values.let { groups ->
            val max = groups.maxOf { it.size }
            (0 until max).flatMap { i -> groups.mapNotNull { it.getOrNull(i) } }
        }
        return ordered[(date.toEpochDay() % ordered.size).toInt()]
    }

    private val LINES: Map<String, Map<String, List<String>>> = mapOf(
        "Mercury" to mapOf(
            "Aries" to listOf("You finish other people's sentences, apologise, then do it again.", "You decide in the first minute of a meeting and spend the rest waiting."),
            "Taurus" to listOf("You won't be rushed into an answer, and you rarely change it once it's out.", "You can quote what someone said three years ago, word for word."),
            "Gemini" to listOf("You have eleven tabs open and can explain why each one matters.", "You text in bursts: nothing for a day, then six messages in a minute."),
            "Cancer" to listOf("You remember how a conversation felt long after you forget what was said.", "You rehearse hard conversations in the shower and win every one."),
            "Leo" to listOf("You tell a story better the second time, and you know it.", "You would rather be misunderstood than be boring."),
            "Virgo" to listOf("You notice the typo before you read the sentence.", "Your \"quick question\" arrives with a numbered list."),
            "Libra" to listOf("You argue both sides so well you forget which one you believe.", "You soften bad news so carefully that people sometimes miss it."),
            "Scorpio" to listOf("You hear what people don't say louder than what they do.", "You ask one question, and it's the one they hoped you wouldn't."),
            "Sagittarius" to listOf("You say the honest thing, then realise it was also the blunt thing.", "You start a sentence with a fact and end it in another country."),
            "Capricorn" to listOf("You don't send a message until you've cut it in half.", "Your jokes are so dry that half the room checks whether you're serious."),
            "Aquarius" to listOf("You would rather talk about an idea than about yourself.", "You're often right early, and quietly annoyed it takes everyone a year."),
            "Pisces" to listOf("You think in pictures, then struggle to put them in order.", "You agree in the moment and work out what you really think on the way home."),
        ),
        "Venus" to mapOf(
            "Aries" to listOf("You know within minutes whether you're interested, and you don't pretend.", "The chase wakes you up; being chased mostly doesn't."),
            "Taurus" to listOf("You show love with food, time and showing up, not speeches.", "You'll pay more for the thing that lasts, and remember the price."),
            "Gemini" to listOf("A good conversation does more for you than flowers ever could.", "You fall for people who can surprise you twice in one evening."),
            "Cancer" to listOf("You remember everyone's coffee order and quietly hope someone remembers yours.", "Attraction does nothing for you until you feel safe."),
            "Leo" to listOf("You want to be someone's favourite, not one of their options.", "You love loudly and generously, and you notice when it isn't returned."),
            "Virgo" to listOf("You show love by fixing things nobody asked you to fix.", "Small promises kept win you over faster than one big gesture."),
            "Libra" to listOf("You're charming without trying, and a little tired of being called charming.", "An ugly room drains you faster than you'd admit."),
            "Scorpio" to listOf("You'd rather have one deep connection than ten easy ones.", "Trust takes you months to give and one moment to take back."),
            "Sagittarius" to listOf("You need a partner who is also a co-conspirator, or you get restless.", "You fall for a mind, a laugh, and a passport with stamps in it."),
            "Capricorn" to listOf("You take love seriously, which is exactly why you take your time.", "You show care through plans: the booking, the budget, the next five years."),
            "Aquarius" to listOf("Friendship comes first for you; romance without it doesn't stick.", "You give people a lot of freedom and expect the same back."),
            "Pisces" to listOf("You see the best version of people, sometimes before they've earned it.", "A song can change your whole evening, and you let it."),
        ),
        "Mars" to mapOf(
            "Aries" to listOf("You start before you've finished reading the instructions.", "Your anger arrives fast and leaves fast, often before the other person catches up."),
            "Taurus" to listOf("You're slow to anger and very hard to move once you get there.", "You'd rather outlast a problem than fight it head on."),
            "Gemini" to listOf("You win arguments with words and can't resist one last point.", "One task bores you; two at once is where you hum."),
            "Cancer" to listOf("You fight hardest for the people you love, not for yourself.", "You go quiet when you're angry, and people mistake it for fine."),
            "Leo" to listOf("You do your best work with an audience, even an audience of one.", "Pride can keep you in a fight long after you've stopped caring about it."),
            "Virgo" to listOf("Stress turns you into a tidier, a planner or a fixer.", "You'd rather do it yourself than explain how it should be done."),
            "Libra" to listOf("You avoid conflict until it's unavoidable, then you're surprisingly firm.", "You fight for fairness more easily than for what you want."),
            "Scorpio" to listOf("You don't forget a slight, though you may never mention it.", "Your quiet determination outlasts other people's loud enthusiasm."),
            "Sagittarius" to listOf("Boxed in, you get reckless; given room, you get brilliant.", "You burn bright at the start of a goal and need a reason to finish."),
            "Capricorn" to listOf("You keep going long after others stop, and rarely mention it.", "You'd rather be respected than liked, though you'd take both."),
            "Aquarius" to listOf("You'll fight harder for a cause than for yourself.", "You push back on rules you had no part in making."),
            "Pisces" to listOf("You move on instinct and often can't explain why it worked.", "You avoid open fights and win by simply not giving up."),
        ),
    )
}
