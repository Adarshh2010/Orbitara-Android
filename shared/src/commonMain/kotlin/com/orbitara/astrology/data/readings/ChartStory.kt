package com.orbitara.astrology.data.readings

import com.orbitara.astrology.data.SignReadings
import com.orbitara.astrology.data.match.LoveSigns
import com.orbitara.astrology.data.match.MatchDynamics
import com.orbitara.astrology.data.match.MatchStory
import com.orbitara.astrology.data.match.SignLore

/**
 * "Read more about you": a free long read from the reader's Sun, Moon and rising, all written
 * by hand (the big three, how the Sun and Moon get along, the reader in love, the stars behind
 * their Sun). It ends where the birth chart report begins: Venus, Mars, the angles between the
 * planets, and a letter.
 */
object ChartStory {

    data class Story(
        val name: String?,
        val sun: String,
        val moon: String?,
        val rising: String?,
        val title: String,
        val eyebrow: String,
        val lead: String,
        val chapters: List<MatchStory.Chapter>,
        val closing: String,
    ) {
        val minutes: Int
            get() {
                val words = (listOf(lead, closing) + chapters.flatMap { ch ->
                    ch.blocks.map {
                        when (it) {
                            is MatchStory.Block.Lead -> it.text
                            is MatchStory.Block.Para -> it.text
                            is MatchStory.Block.Heading -> it.text
                            is MatchStory.Block.Facts -> it.rows.joinToString(" ") { r -> r.first + " " + r.second }
                            is MatchStory.Block.Pull -> it.text
                            is MatchStory.Block.Score -> it.text
                            is MatchStory.Block.Recognise -> it.items.joinToString(" ")
                            is MatchStory.Block.Sky -> it.text
                        }
                    }
                }).sumOf { it.split(' ').size }
                return kotlin.math.ceil(words / 200.0).toInt().coerceAtLeast(1)
            }
    }

    private fun normal(sign: String?): String? =
        sign?.trim()?.lowercase()?.replaceFirstChar { it.uppercase() }?.takeIf { it in MatchDynamics.SIGNS }

    fun build(userName: String, sunSign: String?, moonSign: String?, risingSign: String?): Story? {
        val sun = normal(sunSign) ?: return null
        val moon = normal(moonSign)
        val rising = normal(risingSign)
        val name = MatchStory.firstName(userName)
        val sunRead = SignReadings.of(SignReadings.Point.SUN, sun) ?: return null
        val moonRead = moon?.let { SignReadings.of(SignReadings.Point.MOON, it) }
        val risingRead = rising?.let { SignReadings.of(SignReadings.Point.RISING, it) }
        val love = LoveSigns.of(sun)
        fun me(text: String) = LoveSigns.render(text, self = true, beloved = "someone")

        val chapters = buildList {
            add(MatchStory.Chapter(
                "Your Sun in $sun",
                listOfNotNull(
                    MatchStory.Block.Lead(sunRead.line),
                    MatchStory.Block.Para(sunRead.body),
                    MatchStory.Block.Recognise("You'll recognise this", sunRead.inLife),
                    SignLore.sky(sun)?.let { MatchStory.Block.Sky("The sky behind $sun", it) },
                ),
                next = when {
                    moonRead != null -> "Next: your Moon, the part of you most people never see."
                    love != null -> "Next: you, in love."
                    else -> null
                },
            ))
            if (moon != null && moonRead != null) add(MatchStory.Chapter(
                "Your Moon in $moon",
                listOf(
                    MatchStory.Block.Lead(moonRead.line),
                    MatchStory.Block.Para(moonRead.body),
                    MatchStory.Block.Recognise("You'll recognise this", moonRead.inLife),
                ),
                next = if (risingRead != null) "Next: your rising sign, the first thing people meet." else "Next: how your Sun and Moon get along.",
            ))
            if (rising != null && risingRead != null) add(MatchStory.Chapter(
                "Your rising in $rising",
                listOf(
                    MatchStory.Block.Lead(risingRead.line),
                    MatchStory.Block.Para(risingRead.body),
                    MatchStory.Block.Recognise("You'll recognise this", risingRead.inLife),
                ),
                next = "Next: how your three get along.",
            ))
            if (moon != null) add(MatchStory.Chapter(
                if (rising != null) "How your three get along" else "How your Sun and Moon get along",
                listOfNotNull(
                    MatchStory.Block.Lead("Your Sun is what you want. Your Moon is what you need. Here is how they get on."),
                    MatchStory.Block.Para(innerChemistry(MatchDynamics.elementOf(sun), MatchDynamics.elementOf(moon))),
                    rising?.let { MatchStory.Block.Para(RISING_LINE.getValue(MatchDynamics.elementOf(it))) },
                ),
                next = if (love != null) "Next: you, in love." else null,
            ))
            if (love != null) add(MatchStory.Chapter(
                "You, in love",
                listOf(
                    MatchStory.Block.Lead("Your Sun sign also says a great deal about how you love."),
                    MatchStory.Block.Facts(listOf("You fall" to love.falls, "You show it" to love.shows, "You crave" to love.craves)),
                    MatchStory.Block.Para(me(love.opening)),
                    MatchStory.Block.Heading("When you're hurt"),
                    MatchStory.Block.Para(me(love.hurt)),
                    MatchStory.Block.Pull(love.tagline),
                ),
                next = "And then, the part of your chart this page keeps folded.",
            ))
        }

        val three = listOfNotNull("Sun $sun", moon?.let { "Moon $it" }, rising?.let { "Rising $it" }).joinToString(" · ")
        return Story(
            name = name,
            sun = sun,
            moon = moon,
            rising = rising,
            title = "${name ?: "You"}, as the sky sees you",
            eyebrow = three,
            lead = "${name?.let { "$it, your" } ?: "Your"} birth chart is the sky over your birthplace the moment you " +
                "arrived. Three points in it say the most about you: your Sun, your Moon and your rising sign.\n\n" +
                "This is what yours say.",
            chapters = chapters,
            closing = "Your Sun, Moon and rising are the first three lines of a longer story. The rest is written in " +
                "where Venus, Mars and every other planet stood the moment you arrived, and in the angles between them.",
        )
    }

    /** How a Sun element and a Moon element get on, written for each pairing. */
    private fun innerChemistry(sunEl: String, moonEl: String): String {
        val pair = setOf(sunEl, moonEl)
        return when {
            sunEl == moonEl -> when (sunEl) {
                "Fire" -> "Your Sun and Moon are both Fire, so what you want and what you feel point the same way: " +
                    "forward, fast, out loud. There is very little gap between your mood and your actions, which " +
                    "makes you honest and sometimes impulsive. Your best days have movement in them; your worst " +
                    "days are the still ones."
                "Earth" -> "Your Sun and Moon are both Earth: what you want and what you need are solid, practical " +
                    "and real. You trust what you can touch, and you feel safest when life is in order. People lean " +
                    "on you. You are allowed to lean back."
                "Air" -> "Your Sun and Moon are both Air: you think your feelings through before you feel them, and " +
                    "you need to talk to know what you think. Conversation is your oxygen. The risk is living in your " +
                    "head; the cure is a long walk without your phone."
                else -> "Your Sun and Moon are both Water: you feel everything, deeply, and you usually know what " +
                    "other people feel before they do. You need people you can be soft with. Protect your evenings; " +
                    "they are where you refill."
            }
            pair == setOf("Fire", "Air") -> "Your $sunEl Sun and $moonEl Moon feed each other: ideas become plans, " +
                "and plans become action. You are quick, curious and hard to keep down. The catch is follow-through: " +
                "you start more than you finish, which is fine as long as the right things get finished."
            pair == setOf("Earth", "Water") -> "Your $sunEl Sun and $moonEl Moon fit like a riverbed and its river: " +
                "one gives shape, the other gives depth. You care in practical ways and stay steady when others " +
                "panic. Let yourself say the feeling, not only do the kind thing."
            pair == setOf("Fire", "Water") -> "Your $sunEl Sun and $moonEl Moon pull in different directions: one " +
                "part of you wants to act right now, the other wants to feel it through first. That tension makes " +
                "you passionate and sometimes hard to read, even to yourself. Your best decisions come after both " +
                "have had their say."
            pair == setOf("Fire", "Earth") -> "Your $sunEl Sun and $moonEl Moon argue about speed: one part of you " +
                "wants to leap, the other wants to check the ground first. Together they make you brave and sensible " +
                "at once, which is rarer than it sounds. Let the careful side choose the moment and the bold side " +
                "take it."
            pair == setOf("Air", "Water") -> "Your $sunEl Sun and $moonEl Moon speak different languages: one thinks " +
                "in ideas, the other feels in currents. You can explain a feeling beautifully and still not know what " +
                "to do with it. Writing things down is how the two halves of you meet."
            else -> "Your $sunEl Sun and $moonEl Moon want different things from a day: one wants something real to " +
                "show for it, the other wants something interesting to think about. You are at your best when a " +
                "practical plan leaves room for curiosity, and a big idea gets a small first step."
        }
    }

    private val RISING_LINE = mapOf(
        "Fire" to "And your rising is Fire, so people meet the brave version of you first, sometimes before you feel brave.",
        "Earth" to "And your rising is Earth, so people meet the calm, capable version of you first, the one they ask for help.",
        "Air" to "And your rising is Air, so people meet the friendly, curious version of you first, the one who asks questions.",
        "Water" to "And your rising is Water, so people meet the gentle, perceptive version of you first, the one who notices.",
    )
}
