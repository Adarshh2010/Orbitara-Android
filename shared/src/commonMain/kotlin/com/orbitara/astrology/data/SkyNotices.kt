package com.orbitara.astrology.data

/**
 * One thing a reader may recognise in themselves today, read from a planet's real house in their
 * chart. The life area comes from the house and the manner from the planet: soft (Venus, Jupiter),
 * busy (Sun, Mercury) or hard (Mars, Saturn). The scenes are ones most people know.
 *
 * About the reader only. Never a claim about what someone else did, said or feels, and never
 * illness, money gained or lost, or an event.
 */
object SkyNotices {
    data class Notice(val planet: String, val house: Int, val line: String, val ask: String)

    /** Planets in turn, so neighbouring days never speak about the same one. */
    private val turn = listOf("Venus", "Mercury", "Saturn", "Sun", "Mars", "Jupiter")

    fun planetFor(epochDay: Long): String = turn[epochDay.mod(turn.size)]

    /** [house] is 1 to 12, counted from the Rising sign. */
    fun of(planet: String, house: Int, epochDay: Long): Notice? {
        if (house !in 1..12) return null
        val manner = when (planet) { "Venus", "Jupiter" -> 0; "Sun", "Mercury" -> 1; "Mars", "Saturn" -> 2; else -> return null }
        // The second planet of each manner stays one line behind the first, so two of them in the
        // same house never say the same thing within a week.
        val behind = if (planet in setOf("Jupiter", "Sun", "Mars")) 2L else 0L
        val choice = (epochDay.floorDiv(turn.size.toLong()) + behind).mod(3)
        return Notice(planet, house, lines[house - 1][manner][choice], questions[house - 1])
    }

    private val questions = listOf(
        "Why do I hide how I really feel?",
        "Why do I worry about money even when things are okay?",
        "Why do I overthink what I say to people?",
        "Why does home affect my mood so much?",
        "Why do I hold back when I like someone?",
        "Why do I find it hard to stop and rest?",
        "Why do I give more in relationships than I get?",
        "Why is it hard for me to trust people fully?",
        "Why do I keep wanting a different life?",
        "Why do I never feel I have done enough at work?",
        "Why do I feel alone even among friends?",
        "Why do I keep thinking about the past at night?",
    )

    private val lines: List<List<List<String>>> = listOf(
        // 1: you
        listOf(
            listOf("You care how you look today, even if you say you don’t.", "You want someone to notice you without you having to ask.", "You are kinder to others than you are to yourself."),
            listOf("You say “I’m fine” quickly, then think about it for an hour.", "You want to be understood without explaining everything.", "You have changed more this year than people around you know."),
            listOf("You look calm outside, and inside you are holding a lot.", "You are tired of being the strong one.", "You get angry quickly now, then feel bad about it."),
        ),
        // 2: money and worth
        listOf(
            listOf("You want to buy something nice, and you are already finding a reason for it.", "You would spend on someone you love before you spend on yourself.", "You feel better when there is good food and something to look forward to."),
            listOf("You count money in your head more often than you admit.", "You compare your life with someone your age, then pretend you didn’t.", "You know you are worth more, and you still wait for someone to say it."),
            listOf("You worry about money even on days when nothing is wrong.", "You find it hard to spend on yourself without feeling guilty.", "You remember every time you were not paid or thanked fairly."),
        ),
        // 3: messages and thinking
        listOf(
            listOf("You type a long message, delete it, and send “ok”.", "One kind text can change your whole day.", "You hear tone more than words, and you notice a missing “good night”."),
            listOf("You replay a conversation and think of the perfect answer too late.", "You have a reply you have been putting off.", "Your mind is busiest when you are trying to sleep."),
            listOf("You say things sharply when you are actually hurt.", "You have stopped explaining yourself to someone.", "You keep quiet because the last time you spoke, it was not taken well."),
        ),
        // 4: home
        listOf(
            listOf("You miss a time when home felt easier.", "You want a place where nobody needs anything from you.", "A smell or a song can take you straight back to childhood."),
            listOf("You act differently at home from how you act outside.", "You think about your parents getting older more than you say.", "You want to talk to family about something, and you keep choosing another day."),
            listOf("You still carry something said to you at home years ago.", "You keep the peace at home, and it costs you.", "You learned early not to ask for too much."),
        ),
        // 5: love and joy
        listOf(
            listOf("You like someone’s attention more than you show.", "You fall for how people treat you, long before how they look.", "You want romance, and you act like you don’t care."),
            listOf("You check if someone has seen what you posted.", "You have an idea you love and have hardly told anyone about.", "You laugh first so nobody sees you are nervous."),
            listOf("You hold back first so you cannot be turned down.", "You forgot what you used to do just for fun.", "You love fully, so you take time to open up again after a hurt."),
        ),
        // 6: work and habits
        listOf(
            listOf("You help others finish, then do your own work late.", "You want a simple day with nothing left to answer.", "You say yes at work because saying no feels rude."),
            listOf("You make lists, do the easy things first, and leave the big one.", "You notice a small mistake all day, even after others forget it.", "You plan to start fresh on Monday."),
            listOf("You feel guilty when you rest.", "You do more than your share and wait for someone to see it.", "You are stricter with yourself than anyone else would be."),
        ),
        // 7: partners
        listOf(
            listOf("You give a lot of love, and you notice when it does not come back the same way.", "You want someone to ask twice when you say you are okay.", "You remember small things about people and hope they remember yours."),
            listOf("You read between the lines, and sometimes there is nothing there.", "You want the talk, and you also want to avoid it.", "You think about what someone meant, when you could ask them."),
            listOf("You pull away a little to see if someone will come closer.", "You forgive, and you do not fully forget.", "You have outgrown a way of being treated."),
        ),
        // 8: trust
        listOf(
            listOf("Very few people know the real you, and you keep it that way.", "You can tell when something has changed, even if you cannot say what.", "You want closeness and also a locked door."),
            listOf("You look for the real reason behind what people say.", "You know more about people than they think.", "There is one thing you have told almost nobody."),
            listOf("You trust slowly because you once trusted too fast.", "You want to let go of something, and part of you still holds on.", "You test people without telling them."),
        ),
        // 9: bigger life
        listOf(
            listOf("You imagine a different life somewhere else, in detail.", "You believe things will work out, even when you cannot explain why.", "You save places you want to see one day."),
            listOf("You feel you were meant for something bigger than this routine.", "You ask questions about life that others your age avoid.", "You start learning something new, then another thing calls you."),
            listOf("You stopped believing something you were taught.", "You are afraid it is too late for something. You think about it anyway.", "You want advice, and you already know what you will do."),
        ),
        // 10: career
        listOf(
            listOf("You want to be praised, and you get shy when it happens.", "You want work that feels good to talk about.", "People think you have it more together than you feel."),
            listOf("You think about your career at odd times, like in the shower.", "You want to prove something to one certain person.", "You are ready for more than the work you are given."),
            listOf("You feel behind, though you have come a long way.", "You carry responsibility that nobody thanks you for.", "You are afraid of failing in front of people, so you overprepare."),
        ),
        // 11: friends
        listOf(
            listOf("You are there for friends, and sometimes wonder who would be there for you.", "You miss a friend you no longer talk to.", "You feel best with one or two real people."),
            listOf("You watch the group chat more than you write in it.", "You want to be invited, even when you may not go.", "You are a different person with each group of friends."),
            listOf("Your circle has become smaller, and more honest.", "You stopped chasing someone who never called first.", "You feel alone in a crowd more often than you say."),
        ),
        // 12: inner life
        listOf(
            listOf("You need time alone after being with people you love.", "You forgive in your heart before you say it out loud.", "You feel what others feel, and it tires you."),
            listOf("Your best thoughts come late at night.", "You smile through a day and fall quiet once you are home.", "You have a dream you have not said out loud."),
            listOf("You think about the past at night, and how it could have gone.", "You carry a guilt that is older than it should be.", "You want to disappear for a few days and come back new."),
        ),
    )
}
