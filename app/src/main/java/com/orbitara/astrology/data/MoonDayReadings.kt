package com.orbitara.astrology.data

/**
 * A real reading with no network: the Moon's house from the reader's sign, worked out on the
 * phone by [SkyToday], with a day written by hand for each of the twelve houses. The Moon moves
 * house every two to three days, so these turn over with the real sky. The server's reading
 * replaces it as soon as it arrives.
 */
object MoonDayReadings {

    data class Day(
        val headline: String,
        val opening: String,
        val closing: String,
        val embrace: List<String>,
        val release: List<String>,
        val todo: String,
    )

    fun forHouse(house: Int): Day? = DAYS[house]

    /** Today's reading for [sign], from where the Moon is at [nowMs]; null without a sign. */
    fun reading(sign: String, nowMs: Long = System.currentTimeMillis()): CosmicOracleManager.DailyHoroscopeResult? {
        val moon = SkyToday.moon(nowMs = nowMs, readerSign = sign) ?: return null
        val house = moon.house ?: return null
        val day = DAYS[house] ?: return null
        return CosmicOracleManager.DailyHoroscopeResult(
            headline = day.headline,
            text = day.opening + "\n\n" + day.closing,
            why = "The Moon is in ${moon.sign}, your ${ordinal(house)} house: ${moon.houseWords ?: "today's focus"}.",
            todo = day.todo,
            mood = "",
            loveScore = 0f, mindScore = 0f, careerScore = 0f,
            categoryScores = emptyMap(), luckyColor = "", luckyNumber = 0,
            embrace = day.embrace,
            release = day.release,
            isGeneralGuidance = true,
        )
    }

    private fun ordinal(n: Int): String = when {
        n % 100 in 11..13 -> "${n}th"
        n % 10 == 1 -> "${n}st"
        n % 10 == 2 -> "${n}nd"
        n % 10 == 3 -> "${n}rd"
        else -> "${n}th"
    }

    private val DAYS: Map<Int, Day> = mapOf(
        1 to Day(
            headline = "People read your face before your words",
            opening = "You walk into a room today and people notice how you are before you say a word. The Moon is " +
                "in your sign, your 1st house, so your feelings sit right on the surface. Use that: say what you " +
                "want plainly, in the morning, while it is easy.",
            closing = "Someone close can mistake a tired look for a cold one. Tell them it is the day, not them. By " +
                "evening you will want quiet and good food more than company. Give yourself both.",
            embrace = listOf("Saying what you want", "An early night", "Comfortable clothes"),
            release = listOf("Hiding a bad mood", "Saying yes to everything", "Comparing yourself"),
            todo = "Write one sentence about what you want this week.",
        ),
        2 to Day(
            headline = "Check the price before the treat",
            opening = "The thing sitting in your basket can wait until tomorrow. The Moon is in your 2nd house, money " +
                "and what you value, so spending and mood are tied together today. A small treat is fine; a big one " +
                "bought to feel better is not.",
            closing = "Someone may ask you for help with money or time. Say what you can actually give. After lunch, " +
                "a practical job like a bill or a refund goes faster than you expect. Comfort is allowed. So is a budget.",
            embrace = listOf("Paying one bill", "Cooking at home", "A clear no"),
            release = listOf("Mood spending", "Lending without asking", "Guilt about treats"),
            todo = "Cancel one subscription you have not used this month.",
        ),
        3 to Day(
            headline = "Reply to the message you keep opening",
            opening = "You have opened the same message four times without answering it. Answer it this morning. The " +
                "Moon is in your 3rd house, messages, calls and short trips, so words travel fast today, and so do " +
                "misunderstandings.",
            closing = "A sibling, a neighbour or an old friend may get in touch out of nowhere. Pick up. In the " +
                "afternoon, read things twice before you send them; tone is easy to misread. Say it simply and it lands.",
            embrace = listOf("Short, clear messages", "A walk somewhere new", "Calling, not texting"),
            release = listOf("Overexplaining", "Replying while annoyed", "Doomscrolling"),
            todo = "Call someone you usually only text.",
        ),
        4 to Day(
            headline = "Home wants you more than the plan does",
            opening = "Tonight's plan already sounds tiring. Trust that feeling. The Moon is in your 4th house, home and " +
                "family, so you need somewhere soft to land today. Work can have your morning; give your evening to " +
                "your own four walls.",
            closing = "A family member may bring up something old. Listen first, and answer tomorrow if you need to. " +
                "Tidy one corner of your space and notice how much lighter you feel. Rest is not falling behind.",
            embrace = listOf("A night in", "Calling family", "One tidy corner"),
            release = listOf("Plans you dread", "Old family arguments", "Guilt about resting"),
            todo = "Clear one surface at home before bed.",
        ),
        5 to Day(
            headline = "Say yes to the fun plan",
            opening = "Someone suggests something unplanned and your first thought is no. Say yes instead. The Moon is " +
                "in your 5th house, romance, play and making things, so joy is the most useful thing on your list today.",
            closing = "Flirting comes easily, and so does a little drama. Keep it light. If you make things, start the " +
                "project you keep sketching; done badly is still done. Go to bed happy rather than late.",
            embrace = listOf("Flirting", "Making something", "Saying yes"),
            release = listOf("Being too serious", "Waiting for perfect", "Jealousy"),
            todo = "Spend twenty minutes on something you do just for fun.",
        ),
        6 to Day(
            headline = "Fix the small thing that bugs you daily",
            opening = "The squeaky door, the overflowing inbox, the drawer that never quite closes. Fix one of them " +
                "today. The Moon is in your 6th house, work and routines, so small repairs feel like big wins and your " +
                "body wants a proper rhythm.",
            closing = "A colleague may lean on you more than usual. Help, and say when you are done. Water before " +
                "coffee, lunch away from a screen. By evening, a finished short list feels better than a long one.",
            embrace = listOf("A list of three", "A proper lunch", "A short walk"),
            release = listOf("Skipping meals", "Taking on extra work", "Perfectionism"),
            todo = "Fix one small thing that bothers you every day.",
        ),
        7 to Day(
            headline = "Ask them instead of guessing",
            opening = "You are guessing what someone is thinking, and you are probably wrong. Ask. The Moon is in " +
                "your 7th house, partners and the people closest to you, so today is about the space between you and " +
                "one other person.",
            closing = "A partner or close friend needs a straight answer more than a clever one. Give it before " +
                "evening, when tiredness makes small things sound big. Meet halfway on one thing you have both been " +
                "stubborn about. Kind and clear beats right.",
            embrace = listOf("Asking directly", "Meeting halfway", "Time together"),
            release = listOf("Mind-reading", "Keeping score", "The silent treatment"),
            todo = "Ask someone close one question you have been avoiding.",
        ),
        8 to Day(
            headline = "Say the true thing, quietly",
            opening = "There is something you have not said, and it is getting heavier. Say it to one person today. " +
                "The Moon is in your 8th house, intimacy, trust and shared money, so feelings run deep and small talk " +
                "will not satisfy you.",
            closing = "A money conversation with a partner or family goes better in private, and before evening. " +
                "Possessiveness flares easily today; check the facts before you react. Closeness is built in honest " +
                "moments like this one.",
            embrace = listOf("Honest talk", "Privacy", "Letting one grudge go"),
            release = listOf("Snooping", "Holding grudges", "Secret spending"),
            todo = "Write down one thing you are ready to let go of.",
        ),
        9 to Day(
            headline = "Book the thing you keep talking about",
            opening = "You have mentioned that trip, course or idea for months. Look at the dates today. The Moon is " +
                "in your 9th house, travel, learning and the bigger picture, so you want more than your usual routine " +
                "can give you.",
            closing = "A conversation with someone from a different world changes your mind about something. Let it. " +
                "In the afternoon, read something long instead of scrolling. Your world gets bigger the moment you stop " +
                "defending the small version.",
            embrace = listOf("Learning something", "Planning a trip", "Big conversations"),
            release = listOf("Preaching", "Restlessness", "Dismissing new ideas"),
            todo = "Spend ten minutes reading about a place you want to visit.",
        ),
        10 to Day(
            headline = "Let the right person see your work",
            opening = "You did something well this week and nobody important knows. Change that, politely. The Moon " +
                "is in your 10th house, career and how the world sees you, so effort shows today, and so does a bad mood.",
            closing = "Someone senior may ask for your view. Give it in one clear sentence. Keep family worries and " +
                "work worries in separate rooms. By evening, step away from the screen; your reputation will still be " +
                "there in the morning.",
            embrace = listOf("Showing your work", "One clear goal", "Calm at work"),
            release = listOf("Working late for show", "Hiding your wins", "Comparing careers"),
            todo = "Send a short update about your work to someone who should know.",
        ),
        11 to Day(
            headline = "Answer the group chat",
            opening = "The group chat has been going without you. Jump in. The Moon is in your 11th house, friends, " +
                "groups and hopes, so the people around you lift your mood more than anything you could do alone.",
            closing = "A friend needs you to show up rather than give advice. Do that. Think about one hope you have " +
                "quietly given up on and ask whether it still matters. Evening plans with friends are worth the effort.",
            embrace = listOf("Seeing friends", "Joining in", "A long-term hope"),
            release = listOf("Isolating", "Feeling left out", "Spending to keep up"),
            todo = "Message a friend you miss and suggest a day to meet.",
        ),
        12 to Day(
            headline = "Cancel one plan and rest",
            opening = "You are more tired than you are admitting. Cancel one thing. The Moon is in your 12th house, " +
                "rest and what you keep to yourself, so today is for recharging, not performing.",
            closing = "Old memories or vivid dreams may stay with you. Write them down instead of chewing on them. " +
                "People can wait an extra hour for your reply. Sleep early tonight; tomorrow you will feel the difference.",
            embrace = listOf("Rest", "Time alone", "Writing it down"),
            release = listOf("Overcommitting", "Late-night scrolling", "Explaining yourself"),
            todo = "Go to bed thirty minutes earlier than usual.",
        ),
    )
}
