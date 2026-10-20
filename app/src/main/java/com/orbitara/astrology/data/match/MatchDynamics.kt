package com.orbitara.astrology.data.match

/**
 * What two signs do to each other, written by hand for each combination: who leads and who
 * holds (the modalities), where one person's Sun lands in the other's life (the solar houses),
 * and what the elements look like on an ordinary Tuesday. [name] is always the other person's
 * first name, so the verbs beside it are singular.
 */
object MatchDynamics {

    val SIGNS = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
    )

    fun modalityOf(sign: String): String = when (SIGNS.indexOf(sign).coerceAtLeast(0) % 3) {
        0 -> "Cardinal"
        1 -> "Fixed"
        else -> "Mutable"
    }

    fun elementOf(sign: String): String = when (SIGNS.indexOf(sign).coerceAtLeast(0) % 4) {
        0 -> "Fire"
        1 -> "Earth"
        2 -> "Air"
        else -> "Water"
    }

    /** Signs counted from [from] to [to], 0..11. */
    fun stepsBetween(from: String, to: String): Int =
        ((SIGNS.indexOf(to).coerceAtLeast(0) - SIGNS.indexOf(from).coerceAtLeast(0)) + 12) % 12

    private val MODALITY_WORD = mapOf(
        "Cardinal" to "the one who starts things",
        "Fixed" to "the one who keeps things",
        "Mutable" to "the one who bends and adapts",
    )

    /** "You start things; Priya keeps them." for the first line of the rhythm chapter. */
    fun rhythmLine(you: String, them: String, name: String): String {
        val a = modalityOf(you)
        val b = modalityOf(them)
        return if (a == b) "You and $name are both $a signs: ${SAME.getValue(a)}."
        else "You are $a, ${MODALITY_WORD.getValue(a)}. $name is $b, ${MODALITY_WORD.getValue(b)}."
    }

    private val SAME = mapOf(
        "Cardinal" to "two people who start things",
        "Fixed" to "two people who keep things",
        "Mutable" to "two people who bend and adapt",
    )

    fun rhythm(you: String, them: String, name: String): List<String> {
        val pair = setOf(modalityOf(you), modalityOf(them))
        return when {
            pair == setOf("Cardinal") -> listOf(
                "Two starters in one relationship. Neither of you waits for life to happen, and together you " +
                    "can move astonishingly fast: the new flat, the new plan, the trip booked on a Tuesday night " +
                    "for a Friday morning. Other couples watch you and feel slightly tired.",
                "The catch is the steering wheel. Two people who both like to lead will, sooner or later, both " +
                    "reach for it at once. The couples who thrive here take turns on purpose: you lead this, " +
                    "$name leads that, and nobody keeps a tally of who drove last.",
            )
            pair == setOf("Fixed") -> listOf(
                "Two keepers. Once you two decide something, it stays decided, and once you love, you stay. " +
                    "There is a loyalty here that does not need saying out loud, a sense that this is built to " +
                    "last because neither of you knows how to do it any other way.",
                "The catch is the standoff. When two fixed signs disagree, nobody moves first, and a small " +
                    "argument can harden into a cold week. Agree now, while things are warm, on who blinks " +
                    "first, and treat blinking as the strongest move in the game.",
            )
            pair == setOf("Mutable") -> listOf(
                "Two shape-shifters. You adapt to each other beautifully: plans change and nobody sulks, moods " +
                    "shift and the other one shifts with them. Life with you two is light, curious and full of " +
                    "second ideas that turn out better than the first.",
                "The catch is the rudder. When both of you go with the flow, the flow can carry you somewhere " +
                    "neither of you chose. A few fixed things help enormously: one standing date, one shared " +
                    "goal, one decision made and left alone.",
            )
            pair == setOf("Cardinal", "Fixed") -> listOf(
                "A starter and a keeper. The Cardinal one has the idea and the nerve; the Fixed one has the " +
                    "patience to see it through. Between you, things actually get finished, which is rarer " +
                    "than it sounds.",
                "The friction is pace. The starter wants to move now; the keeper wants to be sure. Neither is " +
                    "wrong. The best version of you two lets the Cardinal one open the door and the Fixed one " +
                    "decide how long to stay in the room.",
            )
            pair == setOf("Cardinal", "Mutable") -> listOf(
                "A leader and a navigator. The Cardinal one points at the horizon; the Mutable one finds the " +
                    "ten ways to get there and makes the trip fun. It is a spontaneous, lively pairing that " +
                    "rarely gets stuck.",
                "The friction is follow-through. With one of you always starting and the other always " +
                    "adapting, somebody has to remember to pay the bills. Decide early who holds the boring " +
                    "things, and thank them for it often.",
            )
            else -> listOf(
                "A keeper and a shape-shifter. The Fixed one is the anchor; the Mutable one is the breeze. " +
                    "One gives the relationship its shape, the other gives it air, and each quietly needs " +
                    "exactly what the other has too much of.",
                "The friction is change. The Fixed one can feel the Mutable one's restlessness as a threat; " +
                    "the Mutable one can feel the Fixed one's steadiness as a cage. Name the need underneath " +
                    "both: one of you wants to feel safe, the other wants to feel free, and you can give each " +
                    "other both.",
            )
        }
    }

    /** Symbolic solar-house themes counted from signs, never a computed natal house placement. */
    fun landing(you: String, them: String, name: String): Pair<String, String> {
        val house = stepsBetween(you, them) + 1
        val title = listOf("A familiar face", "What feels worth keeping", "The conversation that keeps going",
            "A place to settle", "Room to play", "Care in the ordinary hours", "Meeting each other halfway",
            "Learning to be open", "A wider world", "The life you want to build", "Friendship underneath it all",
            "What you do not need to explain")[house - 1]
        val body = when (house) {
            1 -> "The theme between your signs is recognition. Being with " +
                "$name can feel like looking in a flattering mirror: you recognise yourself, and you become " +
                "more of yourself around them. A familiar reaction can make the first conversations easier."
            2 -> "The theme here is what you value and choose to keep. $name tends to " +
                "make life feel more solid and more comfortable, and you may notice your sense of what is " +
                "worth having quietly changing because of them."
            3 -> "The theme here is conversation and everyday contact. This is a talking " +
                "bond. The texts never really stop, and the best moments are often the small ones, the " +
                "walk to the shop, the commentary on a film."
            4 -> "The theme here is belonging. Being with $name feels like coming " +
                "home, sometimes in a way that is hard to explain. This is a nesting connection: the meal " +
                "cooked together, the lazy Sunday, the feeling of being safe."
            5 -> "The theme here is play and affection. There is room here to fall in love " +
                "for the fun of it. $name brings out your playful, flirtatious, creative side, and life " +
                "feels more like a celebration with them in it."
            6 -> "The theme here is everyday care. This is a bond of small " +
                "kindnesses: the routine shared, the tea made without asking, the way $name helps your days " +
                "simply run better."
            7 -> "The theme here is partnership. It asks how two people can keep their own point of view and still make room for each other. $name tends to feel like a true counterpart, the other half of a balance " +
                "you did not know you were missing."
            8 -> "The theme here is learning what you can share. This is an " +
                "intense, private bond. Trust grows when you each get to choose what to share, and when."
            9 -> "The theme here is discovery. $name widens your world. " +
                "You learn from each other, travel well together, and talk about the meaning of things long " +
                "after everyone else has gone to bed."
            10 -> "The theme here is the life you want to build. $name " +
                "tends to inspire your goals and make you want to rise. It helps to ask what a good life looks like to each of you, before assuming you want the same things."
            11 -> "The theme here is friendship and shared hopes. At heart this is a bond of " +
                "best friends. $name believes in your dreams, fits easily with your people, and makes the " +
                "years ahead feel bright."
            else -> "The theme here is the part of you that needs quiet. This is a quiet " +
                "and soulful bond. With $name you can rest, drop the act, and feel understood without having " +
                "to explain a thing."
        }
        return title to body
    }

    /** An ordinary Tuesday with these two elements, the scene that makes the theory land. */
    fun tuesday(a: String, b: String): String {
        val pair = setOf(a, b)
        return when {
            pair == setOf("Fire") -> "On an ordinary Tuesday: two people talking over each other with " +
                "enormous enthusiasm, a plan made at 9pm and half done by midnight, a small argument about " +
                "who is right that ends in laughing because you are both being ridiculous."
            pair == setOf("Earth") -> "On an ordinary Tuesday: the shopping done, the bills paid, dinner " +
                "made properly, both of you on the sofa by nine with something good to watch. It sounds " +
                "simple. For you two, it is exactly the point."
            pair == setOf("Air") -> "On an ordinary Tuesday: three conversations going at once, a podcast " +
                "paused to argue about it, a link sent from the next room, and somehow it is one in the " +
                "morning and neither of you has stopped talking."
            pair == setOf("Water") -> "On an ordinary Tuesday: knowing how the other one's day went from " +
                "the way the door closed, a long talk that starts with nothing and ends somewhere deep, " +
                "and a quiet so comfortable it feels like a conversation."
            pair == setOf("Fire", "Air") -> "On an ordinary Tuesday: one of you has an idea, the other " +
                "makes it bigger, and by the end of dinner you have planned a trip, a project and a party. " +
                "Half of it happens. That is still a lot."
            pair == setOf("Earth", "Water") -> "On an ordinary Tuesday: one of you notices the feeling, the " +
                "other makes the tea. Quiet care moves back and forth all evening, and nobody needs to make " +
                "a speech about it."
            pair == setOf("Fire", "Water") -> "On an ordinary Tuesday: one of you wants to do something about " +
                "the problem right now, the other wants to feel it through first. When you get the timing " +
                "right, the evening ends close and warm. When you don't, it ends in a very honest talk."
            pair == setOf("Fire", "Earth") -> "On an ordinary Tuesday: one of you wants to go out, the other " +
                "has already planned a nice night in. The best version: the Fire one gets the adventure at " +
                "the weekend, the Earth one gets the cosy evening tonight, and both secretly enjoy the other's."
            pair == setOf("Air", "Water") -> "On an ordinary Tuesday: one of you explains, the other feels. " +
                "The Air one talks the day through; the Water one hears what was underneath the words. When " +
                "you meet in the middle, the conversation goes somewhere neither of you expected."
            else -> "On an ordinary Tuesday: one of you is sketching a new idea, the other is asking how it " +
                "would actually work. Annoying at times, wonderful when it clicks: dreams that get built, " +
                "and plans that get a little magic."
        }
    }

    fun ordinal(n: Int): String = when {
        n % 100 in 11..13 -> "${n}th"
        n % 10 == 1 -> "${n}st"
        n % 10 == 2 -> "${n}nd"
        n % 10 == 3 -> "${n}rd"
        else -> "${n}th"
    }
}
