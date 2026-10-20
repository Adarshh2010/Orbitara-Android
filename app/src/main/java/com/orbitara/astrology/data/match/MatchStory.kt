package com.orbitara.astrology.data.match

import com.orbitara.astrology.data.CompatibilityPoetry
import com.orbitara.astrology.data.CompatibilityReading

/**
 * "Read more about your match": a free long read about two people, assembled from writing done
 * in advance for each sign, each pair of elements and rhythms, and each angle between signs. No
 * model writes any of it, so it opens instantly and reads the same every time for the same two.
 *
 * It leads to the existing full report: attraction, feelings, communication, repair and the long run.
 */
object MatchStory {

    sealed interface Block {
        data class Lead(val text: String) : Block
        data class Para(val text: String) : Block
        data class Heading(val text: String) : Block
        data class Facts(val rows: List<Pair<String, String>>) : Block
        data class Pull(val text: String) : Block
        data class Score(val label: String, val score: Int, val text: String) : Block
        /** "You'll recognise this": short moments, one per line. */
        data class Recognise(val title: String, val items: List<String>) : Block
        /** One true thing about the stars behind a sign. */
        data class Sky(val title: String, val text: String) : Block
    }

    /** [next] is the line that ends a chapter by opening the next one. */
    data class Chapter(val title: String, val blocks: List<Block>, val next: String? = null)

    data class Story(
        val you: String,
        val them: String,
        val userSign: String,
        val partnerSign: String,
        val title: String,
        val eyebrow: String,
        val lead: String,
        val chapters: List<Chapter>,
        val closing: String,
    ) {
        val minutes: Int
            get() {
                val words = (listOf(lead, closing) + chapters.flatMap { ch ->
                    ch.blocks.map {
                        when (it) {
                            is Block.Lead -> it.text
                            is Block.Para -> it.text
                            is Block.Heading -> it.text
                            is Block.Facts -> it.rows.joinToString(" ") { r -> r.first + " " + r.second }
                            is Block.Pull -> it.text
                            is Block.Score -> it.text
                            is Block.Recognise -> it.items.joinToString(" ")
                            is Block.Sky -> it.text
                        }
                    }
                }).sumOf { it.split(' ').size }
                return kotlin.math.ceil(words / 200.0).toInt().coerceAtLeast(1)
            }
    }

    /** A first name for the page, or null when there is none worth using. */
    fun firstName(raw: String): String? = raw.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
        .takeIf { it.isNotBlank() && !it.equals("Me", true) && !it.equals("You", true) && !it.equals("Them", true) }
        ?.replaceFirstChar { it.uppercase() }

    fun build(
        userName: String,
        partnerName: String,
        userSign: String,
        partnerSign: String,
        reading: CompatibilityReading,
    ): Story? {
        val mine = LoveSigns.of(userSign) ?: return null
        val theirs = LoveSigns.of(partnerSign) ?: return null
        val userSign = mine.sign
        val partnerSign = theirs.sign
        val you = firstName(userName)
        val them = firstName(partnerName) ?: "Your person"
        fun me(text: String) = LoveSigns.render(text, self = true, beloved = them)
        fun they(text: String) = LoveSigns.render(text, self = false, beloved = "you")

        val uEl = MatchDynamics.elementOf(userSign)
        val pEl = MatchDynamics.elementOf(partnerSign)
        val aspect = reading.aspect
        val hold = CompatibilityPoetry.holdAndWatch(aspect, reading.overall)
        val (landTitle, landBody) = MatchDynamics.landing(userSign, partnerSign, them)

        val chapters = listOf(
            Chapter(
                "Why you notice each other",
                listOf(
                    Block.Lead(angleLead(userSign, partnerSign, them)),
                    Block.Para(CompatibilityPoetry.aspectNarrative(aspect)),
                    Block.Heading("What to hold on to"),
                    Block.Para(hold.holdOnto),
                ),
                next = "Next: how you love, and the small tell that gives you away every time.",
            ),
            Chapter(
                "You, in love",
                listOf(
                    Block.Lead("Before we talk about the two of you, let’s start with what happens when you care about someone."),
                    Block.Facts(listOf("You fall" to mine.falls, "You show it" to mine.shows, "You crave" to mine.craves)),
                    Block.Para(me(mine.opening)),
                    Block.Heading("When you fall"),
                    Block.Para(me(mine.falling)),
                    Block.Heading("What you need"),
                    Block.Para(me(mine.needs)),
                    Block.Recognise("You'll recognise this", SignLore.recognise(userSign).map(::me)),
                    Block.Pull(mine.tagline),
                ) + listOfNotNull(SignLore.sky(userSign)?.let { Block.Sky("The sky behind $userSign", it) }),
                next = "Next: $them's side of it, and what $them is quietly hoping you'll notice.",
            ),
            Chapter(
                "$them, in love",
                listOf(
                    Block.Lead("Now the same story from the other side. $them is showing you more than you think."),
                    Block.Facts(listOf("$them falls" to theirs.falls, "Shows it" to theirs.shows, "Craves" to theirs.craves)),
                    Block.Para(they(theirs.opening)),
                    Block.Heading("When $them falls"),
                    Block.Para(they(theirs.falling)),
                    Block.Heading("What $them needs"),
                    Block.Para(they(theirs.needs)),
                    Block.Recognise("Things you'll notice in $them", SignLore.recognise(partnerSign).map(::they)),
                    Block.Pull(theirs.tagline),
                ) + listOfNotNull(
                    SignLore.sky(partnerSign)?.takeIf { partnerSign != userSign }?.let { Block.Sky("The sky behind $partnerSign", it) },
                ),
                next = "Next: the chemistry, and what an ordinary Tuesday looks like for you two.",
            ),
            Chapter(
                "The chemistry",
                listOf(
                    Block.Lead(if (uEl == pEl) "You are both $uEl signs." else "Your $uEl meets $them's $pEl."),
                    Block.Para(CompatibilityPoetry.elementStory(uEl, pEl)),
                    Block.Para(MatchDynamics.tuesday(uEl, pEl)),
                ),
                next = "Next: who leads, who holds, and who bends when life changes the plan.",
            ),
            Chapter(
                "Who leads, who holds, who bends",
                listOf(Block.Lead(MatchDynamics.rhythmLine(userSign, partnerSign, them))) +
                    MatchDynamics.rhythm(userSign, partnerSign, them).map { Block.Para(it) },
                next = "Next: where $them lands in your life, and why it feels the way it does.",
            ),
            Chapter(
                "What you bring out in each other",
                listOf(Block.Heading(landTitle), Block.Para(landBody)),
                next = "Next: what happens when one of you gets hurt, and the way back.",
            ),
            Chapter(
                "When it gets hard",
                listOf(
                    Block.Heading("When you're hurt"),
                    Block.Para(me(mine.hurt)),
                    Block.Heading("When $them is hurt"),
                    Block.Para(they(theirs.hurt)),
                    Block.Heading("How to reach $them again"),
                    Block.Para(they(theirs.wayBack)),
                    Block.Heading("Watch for"),
                    Block.Para(hold.watchFor),
                ),
                next = "Last: your four numbers, read one by one.",
            ),
            Chapter(
                "Your four numbers",
                reading.facets.filter { it.label.isNotBlank() }.mapIndexed { i, f ->
                    val prose = CompatibilityPoetry.allFacets.firstOrNull { it.heading.startsWith(f.label) }
                        ?: CompatibilityPoetry.allFacets.getOrNull(i)
                    Block.Score(f.label, f.score, prose?.forScore(f.score) ?: f.note)
                },
                next = "And then, the part of your story this page keeps folded.",
            ),
        )

        return Story(
            you = you ?: "You",
            them = them,
            userSign = userSign,
            partnerSign = partnerSign,
            title = "${you ?: "You"} & $them",
            eyebrow = "$userSign × $partnerSign · $aspect",
            lead = "Sometimes it starts with a message you read twice. Sometimes it’s how easy the silence feels. " +
                "Then you catch yourself wondering: do they feel this too?\n\n" +
                "${you?.let { "$it, this" } ?: "This"} is a closer look at you and $them. " +
                "How you reach for each other, where you miss, and what might bring you closer.",
            chapters = chapters,
            closing = CompatibilityPoetry.closingBlessing(reading.overall),
        )
    }

    private fun angleLead(you: String, them: String, name: String): String {
        val steps = MatchDynamics.stepsBetween(you, them).let { minOf(it, 12 - it) }
        return when (steps) {
            0 -> "Why does $name feel so familiar? Because you share a sign. On the zodiac wheel there is no distance between you at all, and that is both the gift and the trap."
            1 -> "You and $name are neighbours on the wheel, one sign apart: close enough to feel at home, different enough that $name's habits still surprise you."
            2 -> "Two signs apart on the wheel: a sextile, the angle astrologers have always called friendly. With $name, the friendship comes first, and the attraction grows out of it."
            3 -> "Three signs apart: a square, the angle of friction. If $name drives you a little mad and you keep coming back anyway, this is why."
            4 -> "Four signs apart: a trine, the easiest angle in astrology. If being with $name feels oddly effortless, you are not imagining it."
            5 -> "Five signs apart: a quincunx, the angle that fits no pattern. You and $name share neither an element nor a rhythm, which is exactly why this one keeps you curious."
            else -> "Six signs apart, directly across the wheel. You and $name are opposites, and in astrology opposites are the strongest pull there is."
        }
    }

}
