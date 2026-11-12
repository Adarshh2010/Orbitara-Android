package com.orbitara.astrology.data

/**
 * A real reading with no network: the Moon's house from the reader's sign, worked out on the
 * phone by the shared engine, with a day written by hand for each of the twelve houses. The Moon moves
 * house every two to three days, so these turn over with the real sky. The server's reading
 * replaces it as soon as it arrives.
 */
object MoonDayReadings {

    /** The feel of the day, what might happen, and the advice: the shape of every reading. */
    data class Day(
        val headline: String,
        val opening: String,
        val closing: String,
        val advice: String,
        val embrace: List<String>,
        val release: List<String>,
        val todo: String,
    )

    fun forHouse(house: Int): Day? = DAYS[house]

    data class Reading(
        val headline: String,
        val text: String,
        val why: String,
        val todo: String,
        val embrace: List<String>,
        val release: List<String>,
    )

    /** Offline content, anchored to the tropical Moon and the sign selected on Today. */
    fun fallback(sign: String, atMs: Long, dayOfYear: Int): Reading {
        val signs = zodiacSigns.map { it.name }
        val reader = signs.indexOfFirst { it.equals(sign.trim(), ignoreCase = true) }
        val longitude = PlanetaryTransitEngine.moonLongitude(PlanetaryTransitEngine.julianDay(atMs))
        if (reader >= 0 && longitude.isFinite()) {
            val moon = (PlanetaryTransitEngine.norm360(longitude) / 30).toInt().coerceIn(0, 11)
            val house = (moon - reader + 12) % 12 + 1
            val day = DAYS.getValue(house)
            return Reading(day.headline, listOf(day.opening, day.closing, day.advice).joinToString("\n\n"),
                "The Moon is in ${signs[moon]}, your ${ordinal(house)} house: ${HOUSE_WORDS.getValue(house)}.",
                day.todo, day.embrace, day.release)
        }
        return Reading("A question for today", prompts[(dayOfYear.coerceIn(1, 366) - 1) % prompts.size], "",
            "Take a moment to write down your answer.", listOf("A little reflection"), listOf("The need to rush"))
    }

    private val prompts = listOf(
        "Who would you like to make time for today?",
        "What deserves your attention, and what can wait?",
        "What is one thing you would like to understand better?",
        "Where could you make a little more room for yourself?",
        "What would make today feel well spent?",
        "Which conversation have you been putting off?",
        "What helped you feel grounded this week?",
    )

    /** What each house from the reader's sign covers, in a few everyday words. */
    private val HOUSE_WORDS = mapOf(
        1 to "you, your body and how you come across",
        2 to "money, spending and what you value",
        3 to "messages, calls and short trips",
        4 to "home, family and rest",
        5 to "romance, fun and making things",
        6 to "work, routines and small fixes",
        7 to "partners and the people closest to you",
        8 to "intimacy, trust and shared money",
        9 to "travel, learning and the bigger picture",
        10 to "career and how the world sees you",
        11 to "friends, groups and hopes",
        12 to "rest, privacy and what you keep to yourself",
    )

    fun houseWords(house: Int): String? = HOUSE_WORDS[house]

    private fun ordinal(n: Int): String = when {
        n % 100 in 11..13 -> "${n}th"
        n % 10 == 1 -> "${n}st"
        n % 10 == 2 -> "${n}nd"
        n % 10 == 3 -> "${n}rd"
        else -> "${n}th"
    }

    private val DAYS: Map<Int, Day> = mapOf(
        1 to Day(
            headline = "People read your mood before your words",
            opening = "Today feels personal, in a good way. The Moon is in your sign, your 1st house, so your feelings sit close to the surface and people notice your mood before you say a word.",
            closing = "Someone may ask what you want, and for once the answer comes easily. In the evening, tiredness can make you sharper than you mean to be.",
            advice = "Say what you want plainly, early in the day, and give yourself an easy night.",
            embrace = listOf("Saying what you want", "An early night", "Comfortable clothes"),
            release = listOf("Hiding a bad mood", "Saying yes to everything", "Comparing yourself"),
            todo = "Write one sentence about what you want this week.",
        ),
        2 to Day(
            headline = "Enjoy a small treat, not a big one",
            opening = "Today feels practical. The Moon is in your 2nd house, money and what you value, so comfort and spending are tied to your mood.",
            closing = "A small treat may tempt you, or a question about money comes up at home. After lunch, a simple practical job goes faster than you expect.",
            advice = "Enjoy one small pleasure, and let the bigger buy wait until tomorrow.",
            embrace = listOf("One small treat", "Cooking at home", "A clear no"),
            release = listOf("Mood spending", "Lending without asking", "Guilt about treats"),
            todo = "Look at what you spent this week, in one quick glance.",
        ),
        3 to Day(
            headline = "Reply to the message you keep opening",
            opening = "Today feels chatty and quick. The Moon is in your 3rd house, messages, calls and short trips, so words travel fast, and so do misunderstandings.",
            closing = "Someone you haven't heard from in a while may get in touch. In the afternoon, a message can read colder than it was meant.",
            advice = "Reply to the message you keep opening, and read anything important twice before you send it.",
            embrace = listOf("Short, clear messages", "A walk somewhere new", "Calling, not texting"),
            release = listOf("Overexplaining", "Replying while annoyed", "Endless scrolling"),
            todo = "Call someone you usually only text.",
        ),
        4 to Day(
            headline = "Home wants you more than the plan does",
            opening = "Today feels like a day for home. The Moon is in your 4th house, home, family and rest, so you want somewhere soft to land.",
            closing = "Someone at home may bring up something old, or simply want your company. By evening, a busy plan can feel heavier than it sounded.",
            advice = "Keep the evening simple, tidy one small corner, and let rest count as something you did.",
            embrace = listOf("A night in", "Time with family", "One tidy corner"),
            release = listOf("Plans you dread", "Old arguments", "Guilt about resting"),
            todo = "Clear one surface at home before bed.",
        ),
        5 to Day(
            headline = "Say yes to the fun plan",
            opening = "Today feels lighter and more playful. The Moon is in your 5th house, fun, romance and making things, so joy is the most useful thing on your list.",
            closing = "An unplanned invitation may come your way, or an idea you want to try. In the evening, a little drama can creep in if a joke lands badly.",
            advice = "Say yes to one fun thing, and start the idea you keep putting off, even badly.",
            embrace = listOf("Warm conversation", "Making something", "Saying yes"),
            release = listOf("Being too serious", "Waiting for perfect", "Jealousy"),
            todo = "Spend twenty minutes on something you do just for fun.",
        ),
        6 to Day(
            headline = "Small fixes, big relief",
            opening = "Today feels busy in a useful way. The Moon is in your 6th house, routines, work or study and small fixes, so short lists and small repairs feel good.",
            closing = "Someone may lean on you more than usual. Around the afternoon, you may need a pause between tasks.",
            advice = "Finish three small things, eat properly, and say when you have done enough.",
            embrace = listOf("A list of three", "A proper meal", "A short walk"),
            release = listOf("Skipping meals", "Taking on extra", "Perfectionism"),
            todo = "Fix one small thing that bothers you every day.",
        ),
        7 to Day(
            headline = "Ask them instead of guessing",
            opening = "Today feels like a day about one other person. The Moon is in your 7th house, the people closest to you, so how you get on with someone matters most.",
            closing = "You might be guessing what someone else is thinking, and guessing wrong. In the evening, a small comment can sound bigger than it is.",
            advice = "Ask instead of guessing, and meet halfway on one thing you have both been stubborn about.",
            embrace = listOf("Asking directly", "Meeting halfway", "Time together"),
            release = listOf("Mind-reading", "Keeping score", "The silent treatment"),
            todo = "Ask someone close one question you have been avoiding.",
        ),
        8 to Day(
            headline = "Say the true thing, quietly",
            opening = "Today feels deep and private. The Moon is in your 8th house, trust, shared money and private matters, so small talk will not satisfy you.",
            closing = "Something you have kept to yourself may start to feel heavy. Later in the day, a little jealousy or suspicion can flare without a real reason.",
            advice = "Tell one trusted person the true thing, quietly, and check the facts before you react.",
            embrace = listOf("Honest talk", "Privacy", "Letting one grudge go"),
            release = listOf("Snooping", "Holding grudges", "Secret spending"),
            todo = "Write down one thing you are ready to let go of.",
        ),
        9 to Day(
            headline = "Learn one new thing today",
            opening = "Today feels curious and restless. The Moon is in your 9th house, learning, travel and the bigger picture, so your usual routine may feel too small.",
            closing = "A conversation with someone who sees life differently may change your mind. In the evening, it is easy to lecture instead of listen.",
            advice = "Learn one new thing today, and look up the trip or idea you keep talking about.",
            embrace = listOf("Learning something", "Planning a trip", "Big conversations"),
            release = listOf("Preaching", "Restlessness", "Dismissing new ideas"),
            todo = "Spend ten minutes reading about a place you want to visit.",
        ),
        10 to Day(
            headline = "Let the right person see your effort",
            opening = "Today feels like a day to be seen. The Moon is in your 10th house, work or study and how others see you, so effort shows, and so does a bad mood.",
            closing = "Someone may notice the care you put into something. If expectations feel heavy, give yourself time before replying.",
            advice = "Let one good piece of your effort be seen, and leave the rest until tomorrow.",
            embrace = listOf("Showing your effort", "One clear goal", "Staying calm"),
            release = listOf("Overworking for show", "Hiding your wins", "Comparing yourself"),
            todo = "Show one finished piece of your work to someone who matters.",
        ),
        11 to Day(
            headline = "Say yes to company tonight",
            opening = "Today feels social. The Moon is in your 11th house, friends, groups and hopes, so the people around you lift your mood more than anything you do alone.",
            closing = "A group chat or a friend may pull you into a plan. In the evening, feeling left out can sting more than it should.",
            advice = "Reach out to one friend you miss, and say yes to company tonight.",
            embrace = listOf("Seeing friends", "Joining in", "A long-term hope"),
            release = listOf("Isolating", "Feeling left out", "Spending to keep up"),
            todo = "Message a friend you miss and suggest a day to meet.",
        ),
        12 to Day(
            headline = "Leave room to rest",
            opening = "Today feels quiet and inward. The Moon is in your 12th house, rest and what you keep to yourself, so you are recharging, not performing.",
            closing = "Old memories or vivid dreams may stay with you. By evening, scrolling late will leave you more tired, not less.",
            advice = "Set aside one optional task, and go to bed a little earlier than usual.",
            embrace = listOf("Rest", "Time alone", "Writing it down"),
            release = listOf("Overcommitting", "Late-night scrolling", "Explaining yourself"),
            todo = "Go to bed thirty minutes earlier than usual.",
        ),
    )
}
