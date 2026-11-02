package com.orbitara.astrology.data

import android.content.Context
import java.time.LocalDate

/**
 * One small real-life practice a day, under the reading's own "One thing to do".
 *
 * A hundred everyday things (gratitude, family, a walk, five minutes of quiet), chosen per reader
 * per day from their account and the date, so two readers rarely see the same line on the same
 * morning and nobody sees a line again within fourteen days. "Mark done" writes it to the
 * journal, so a week of small things becomes something the reader can look back on.
 */
object DailyPractice {

    val LINES = listOf(
        "Write down three things you're grateful for today.",
        "Thank one person for something small they did for you.",
        "Walk at least 2,000 steps, phone in your pocket.",
        "Sit quietly for five minutes and follow your breath.",
        "Call your mother, your father or a grandparent, just to talk.",
        "Eat one meal today without your phone.",
        "Drink a glass of water before your first tea or coffee.",
        "Spend twenty minutes with family, fully there.",
        "Write down one thing you want to manifest, as if it's already yours.",
        "Tidy one small space: a drawer, a desk, a shelf.",
        "Send a kind message to a friend you haven't spoken to in a while.",
        "Step outside for ten minutes of daylight.",
        "Read ten pages of a book.",
        "Go to bed thirty minutes earlier tonight.",
        "Stretch for five minutes when you wake up.",
        "Say no to one thing that drains you.",
        "Forgive one small thing, on paper or out loud.",
        "Cook something simple for someone you love.",
        "Pick the one task that would make today good, and do it first.",
        "Put your phone in another room for one hour.",
        "Listen to a song you loved at sixteen.",
        "Give one sincere compliment, to a stranger or a colleague.",
        "Light a candle or a diya and sit with it for two minutes.",
        "Water a plant, or bring one home.",
        "Write down one worry, then one small step you can take about it.",
        "Spend ten minutes in silence before you sleep.",
        "Take the stairs every time you can today.",
        "Delete five old photos or files you never look at.",
        "Do one thing today only because it makes you happy.",
        "Ask someone at home how their day really was, and listen.",
        "Walk somewhere you would normally drive or ride.",
        "Write a short note to yourself one year from now.",
        "Pray, chant or sit in quiet thanks for five minutes.",
        "Eat one more fruit or vegetable than usual.",
        "Hug someone you love for a full ten seconds.",
        "Notice three beautiful things on your way today.",
        "Finish one task you've been putting off for a week.",
        "Give away one thing you no longer need.",
        "Breathe in for four, hold for four, out for six, five times over.",
        "Before you sleep, name one thing that went right today.",
        "Write the next action for one unfinished task, then stop planning it.",
        "Ask one person what would make their week easier before offering advice.",
        "Move a useful item to the place where you keep looking for it.",
        "Leave ten unplanned minutes between two commitments today.",
        "Read one message twice before replying to its tone.",
        "Find a photograph that reminds you of someone and send them a short note.",
        "Notice one thing you did well without adding a qualification.",
        "Put one appointment you keep postponing on the calendar.",
        "Write down a question you want answered before saying yes.",
        "Spend ten minutes on the hobby you keep saving for a free weekend.",
        "Ask someone to explain a view you usually assume you understand.",
        "Close three browser tabs you are keeping out of obligation.",
        "Return one borrowed item or make a plan to return it.",
        "Make tomorrow's first task visible before you finish today.",
        "Choose one small thing to do slowly, without keeping score.",
        "Give a specific thank-you for work that usually goes unnoticed.",
        "Take one useful note from something you read and try it today.",
        "Ask for the spelling or pronunciation of a name you are unsure about.",
        "Leave one optional task off the list and notice what happens.",
        "Write one sentence about a place where you feel welcome.",
        "Check the time and address of an upcoming appointment.",
        "Put something you often need within easy reach.",
        "Describe a recent good moment with enough detail to remember it.",
        "Ask one clear question instead of guessing what someone meant.",
        "Set a stopping time for a task that tends to fill the evening.",
        "Choose an album or a few songs and listen without scrolling.",
        "Finish a small repair, or write down exactly what help it needs.",
        "Tell someone a quality you appreciate through an example of what they did.",
        "Before agreeing to a plan, check what else is already on that day.",
        "Write down something you have changed your mind about recently.",
        "Make one part of your morning easier with a small preparation tonight.",
        "Read a paragraph aloud from a book you enjoy.",
        "Keep one promise to yourself small enough to finish today.",
        "Ask an older friend or relative about a place they remember.",
        "Notice the difference between needing company and needing a distraction.",
        "Name one thing that can wait until tomorrow, and let it wait.",
        "Spend a few minutes with a familiar object and remember how it came to you.",
        "Offer someone a choice instead of deciding what they would prefer.",
        "Write the kind version of the sentence you keep saying to yourself.",
        "Check whether an old plan still serves the reason you made it.",
        "Take a useful break before the task becomes harder to think about.",
        "Give one person your full attention for the length of their answer.",
        "Choose a realistic time to respond to a message you cannot answer now.",
        "Write down one skill you have learned through repetition.",
        "Make a small sketch of something ordinary in front of you.",
        "Look at tomorrow's schedule and leave room for travel or setup.",
        "Notice what made a recent conversation easy, and remember it.",
        "Label one folder or place so the next search takes less effort.",
        "Ask someone whether they want listening, ideas or practical help.",
        "Choose one unfinished draft to keep, revise or close.",
        "Write one thing you want to understand better, without needing an answer yet.",
        "Put a little space between hearing a request and giving your answer.",
        "Remember a person who taught you something and note what stayed with you.",
        "Try one ordinary route or routine in a slightly different way.",
        "Describe what enough would look like for one task today.",
        "Give a quiet achievement the same attention you would give a mistake.",
        "Ask a friend about something they were looking forward to.",
        "Look at something you made a while ago and notice what you have learned since.",
        "Choose one useful thing to prepare before your next busy day.",
        "Before ending the day, put one thing back where tomorrow's you can find it.",

    )

    /** Lines for what the reader told us they care about (onboarding focus). */
    private val FOCUS_LINES = mapOf(
        "love" to listOf(
            "Ask the person you care about what makes them feel listened to.",
            "Replace one silent expectation with a small, clear request.",
            "Plan a conversation when neither of you is rushing elsewhere.",
            "Remember a detail a friend mentioned and ask how it went.",
            "Say what you appreciated about a shared moment, using a specific detail.",
            "If you need time alone, say when you will be available again.",
            "Ask before offering a solution to someone's difficult day.",
            "Notice one limit that would make a relationship more sustainable.",
            "Write down what you know about a situation separately from what you fear.",
            "Offer a practical kindness that the other person actually wants.",
            "Tell someone you love one thing you admire about them, and be specific.",
            "Put your phone away for your next conversation with the person who matters most.",
            "Write, in one sentence, what you need most in love right now.",
            "If you're single, say yes to one invitation this week.",
            "Plan one small surprise for someone you love.",
        ),
        "money" to listOf(
            "Check the date of one upcoming payment.",
            "Read the renewal terms of a service you already use.",
            "Write down what security means to you in practical terms.",
            "Find out the full cost of a purchase you are considering.",
            "Note one expense that was worth it and what made it useful.",
            "Discuss one shared expense before either person has to guess.",
            "File one receipt or document you may need later.",
            "Separate a necessary expense from a purchase meant to improve a difficult mood.",
            "Check whether a small recurring charge still serves you.",
            "Choose a time to look at your accounts instead of repeatedly worrying about them.",
            "Read through yesterday's spending, every line of it.",
            "Move a small amount into savings today, even a little counts.",
            "Cancel one subscription you don't use.",
            "Write down one money goal for this month and the first step to it.",
            "Before buying anything today, wait one hour and decide again.",
        ),
        "path" to listOf(
            "Give one curiosity fifteen minutes without deciding whether it is useful.",
            "Name a value you want your next choice to reflect.",
            "Try the smallest reversible version of an idea you are considering.",
            "Ask someone about the ordinary day behind a role you admire.",
            "Write one question that would help you compare two options.",
            "Notice a goal you inherited and ask whether you still choose it.",
            "Choose one thing to stop doing so a current priority has room.",
            "Look back at a recent decision and remember the information you had then.",
            "Make a short list of what would make your next week feel worthwhile.",
            "Take one action that helps across several possible outcomes.",
            "Write down what you'd do this year if nothing could go wrong.",
            "Ask someone you admire one question about how they got there.",
            "Spend twenty minutes on something you're curious about, just because.",
            "List three moments this month when you felt most like yourself.",
        ),
        "mind" to listOf(
            "Write the fact of a situation separately from the story you are adding.",
            "Choose one quiet activity before checking your phone again.",
            "Let an ordinary pleasant moment last without photographing it.",
            "Name two feelings that are present at the same time.",
            "Write tomorrow's first action down so you do not have to rehearse it tonight.",
            "Choose a small pause that does not need to become productive.",
            "Ask whether a repeated thought needs action, information or time.",
            "Notice one demand you can reasonably make smaller today.",
            "Spend five minutes looking out of a window without adding another task.",
            "End a review of your day with one useful observation instead of a grade.",
            "No screens for the first thirty minutes after you wake up.",
            "When a thought loops, write it down and close the notebook.",
            "Take a slow ten-minute walk with no music.",
            "Breathe out longer than you breathe in, ten times, whenever you feel tight today.",
        ),
        "work" to listOf(
            "Ask which deadline takes priority when two tasks compete.",
            "Write the outcome a meeting needs before adding it to the calendar.",
            "Make one piece of invisible coordination work visible to your team.",
            "Ask for the missing detail before starting a vague task.",
            "Keep one useful example of work you are proud of.",
            "Give a colleague specific credit for a contribution.",
            "Choose a stopping point for today's work before you reach it.",
            "Define what finished means for one task that keeps expanding.",
            "Write a short handover note for a task someone else needs to continue.",
            "Ask for help with one clearly defined piece of work.",
            "Write the one result you want from work this week.",
            "Send the follow-up email you've been holding back.",
            "Spend twenty minutes learning a skill your next role needs.",
            "Ask one colleague how you can make their week easier.",
            "Update one line on your CV or work profile.",
        ),
    )

    private val YOUNG_LINES = listOf(
        "Study or work for twenty-five minutes with your phone in another room.",
        "Revise the one chapter or topic you've been avoiding.",
        "Thank a teacher or mentor who helped you.",
    )

    private val OLDER_LINES = listOf(
        "Walk for twenty minutes after a meal.",
        "Call an old friend from school or college.",
        "Write down one thing you know now that you wish you'd known at twenty.",
    )

    private val INDIA_LINES = listOf(
        "Light a diya at sunset and sit with it for two minutes.",
        "Call an elder in the family and ask for their blessing.",
        "Share a meal or sweets with someone in your building or lane.",
        "Read one page from a book of wisdom you grew up with.",
    )

    private val ELSEWHERE_LINES = listOf(
        "Light a candle at dusk and sit with it for two minutes.",
        "Say hello to a neighbour by name.",
    )

    /** The lines that fit this reader: their focus, age group and country, then the general pool. */
    internal fun poolFor(focus: String, age: Int?, inIndia: Boolean): List<String> {
        val f = focus.lowercase()
        val personal = buildList {
            if ("love" in f) addAll(FOCUS_LINES.getValue("love"))
            if ("money" in f) addAll(FOCUS_LINES.getValue("money"))
            if ("path" in f) addAll(FOCUS_LINES.getValue("path"))
            if ("mind" in f || "calm" in f) addAll(FOCUS_LINES.getValue("mind"))
            if ("work" in f) addAll(FOCUS_LINES.getValue("work"))
            if (age != null && age < 24) addAll(YOUNG_LINES)
            if (age != null && age >= 45) addAll(OLDER_LINES)
            addAll(if (inIndia) INDIA_LINES else ELSEWHERE_LINES)
        }
        // The reader's own lines come up about twice as often as the general ones.
        return personal + personal + LINES.filter { it !in personal }
    }

    private const val PREFS = "orbitara_daily_practice"
    private const val REST_DAYS = 14

    /** Today's practice for this reader, the same all day. */
    fun forToday(context: Context, date: LocalDate = LocalDate.now()): String {
        val prefs = prefs(context)
        val dayKey = "text_$date"
        prefs.getString(dayKey, null)?.let { return it }
        val profile = runCatching { UserManager.loadProfile(context) }.getOrNull()
        val age = profile?.birthYear?.toIntOrNull()?.let { date.year - it }?.takeIf { it in 10..110 }
        val inIndia = runCatching { UserManager.isInIndia(context) }.getOrDefault(false)
        val pool = poolFor(profile?.coreFocus.orEmpty(), age, inIndia)
        val who = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
            ?: installId(context)
        val recent = (1..REST_DAYS).mapNotNull { back -> prefs.getString("text_${date.minusDays(back.toLong())}", null) }.toSet()
        val start = Math.floorMod("$who|$date".hashCode(), pool.size)
        val step = generateSequence(7) { it + 2 }.first { gcd(it, pool.size) == 1 }
        val line = (0 until pool.size).map { pool[(start + it * step) % pool.size] }.firstOrNull { it !in recent }
            ?: pool[start]
        prefs.edit().putString(dayKey, line).apply()
        return line
    }

    private tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

    fun isDone(context: Context, key: String, date: LocalDate = LocalDate.now()): Boolean =
        prefs(context).getBoolean("done_${date}_$key", false)

    /** Marks [text] done for today and writes it to the journal. */
    fun markDone(context: Context, key: String, text: String, date: LocalDate = LocalDate.now()) {
        val prefs = prefs(context)
        if (prefs.getBoolean("done_${date}_$key", false)) return
        prefs.edit().putBoolean("done_${date}_$key", true).apply()
        runCatching {
            JournalManager.saveEntry(
                context,
                com.orbitara.astrology.ui.journal.JournalEntry(
                    content = "Done today: $text",
                    mood = com.orbitara.astrology.ui.journal.CosmicMood.CALM,
                    astrologicalContext = "One thing to do",
                ),
            )
        }
    }

    private fun installId(context: Context): String {
        val prefs = prefs(context)
        return prefs.getString("install", null) ?: java.util.UUID.randomUUID().toString().also {
            prefs.edit().putString("install", it).apply()
        }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
