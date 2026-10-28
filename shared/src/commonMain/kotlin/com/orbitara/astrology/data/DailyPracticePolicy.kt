package com.orbitara.astrology.data

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable data class PracticeRequest(val identity: String, val day: String, val birthYear: String? = null, val focus: String, val inIndia: Boolean, val history: Map<String, String> = emptyMap())
@Serializable data class PracticeSelection(val day: String, val text: String, val history: Map<String, String>)

/** Android's authored pool, weighting and account/date walk. Native code persists generic lines. */
object DailyPracticePolicy {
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
    )

    /** Lines for what the reader told us they care about (onboarding focus). */
    private val FOCUS_LINES = mapOf(
        "love" to listOf(
            "Tell someone you love one thing you admire about them, and be specific.",
            "Put your phone away for your next conversation with the person who matters most.",
            "Write, in one sentence, what you need most in love right now.",
            "If you're single, say yes to one invitation this week.",
            "Plan one small surprise for someone you love.",
        ),
        "money" to listOf(
            "Read through yesterday's spending, every line of it.",
            "Move a small amount into savings today, even a little counts.",
            "Cancel one subscription you don't use.",
            "Write down one money goal for this month and the first step to it.",
            "Before buying anything today, wait one hour and decide again.",
        ),
        "path" to listOf(
            "Write down what you'd do this year if nothing could go wrong.",
            "Ask someone you admire one question about how they got there.",
            "Spend twenty minutes on something you're curious about, just because.",
            "List three moments this month when you felt most like yourself.",
        ),
        "mind" to listOf(
            "No screens for the first thirty minutes after you wake up.",
            "When a thought loops, write it down and close the notebook.",
            "Take a slow ten-minute walk with no music.",
            "Breathe out longer than you breathe in, ten times, whenever you feel tight today.",
        ),
        "work" to listOf(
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

    /** The lines that fit this reader: their focus, age group and country, then the forty. */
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

    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
    private val allLines by lazy { (LINES + FOCUS_LINES.values.flatten() + YOUNG_LINES + OLDER_LINES + INDIA_LINES + ELSEWHERE_LINES).toSet() }
    fun chooseJson(request: String): String? = runCatching {
        choose(json.decodeFromString(request))?.let { json.encodeToString(it) }
    }.getOrNull()
    internal fun choose(request: PracticeRequest): PracticeSelection? {
        if (request.identity.isBlank() || request.identity.length > 1000) return null
        val date = runCatching { LocalDate.parse(request.day) }.getOrNull() ?: return null
        val age = request.birthYear?.toIntOrNull()?.let { date.year - it }?.takeIf { it in 10..110 }
        val history = request.history.filter { (day, line) ->
            line in allLines && runCatching { LocalDate.parse(day) }.isSuccess
        }
        val pool = poolFor(request.focus, age, request.inIndia)
        val recent = (1..14).mapNotNull { history[date.minus(it, DateTimeUnit.DAY).toString()] }.toSet()
        val hash = "${request.identity}|$date".hashCode()
        val start = ((hash % pool.size) + pool.size) % pool.size
        val step = generateSequence(7) { it + 2 }.first { gcd(it, pool.size) == 1 }
        val text = history[request.day] ?: (0 until pool.size).map { pool[(start + it * step) % pool.size] }.firstOrNull { it !in recent } ?: pool[start]
        return PracticeSelection(request.day, text, history + (request.day to text))
    }
    private tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
}
