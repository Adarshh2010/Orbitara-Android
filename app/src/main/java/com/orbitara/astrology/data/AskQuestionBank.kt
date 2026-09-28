package com.orbitara.astrology.data

import android.content.Context

/**
 * The questions Ask offers when someone does not know where to start.
 *
 * Written the way people actually wonder about their lives: plain, curious, a little tender.
 * No chart vocabulary in the question itself; the answer does the astrology.
 *
 * Every question belongs to a [Topic], and every topic maps to exactly one Ask category tab
 * ([Topic.askCategory]). That mapping is what routes a tapped question to the right tab before
 * it is sent, and the category string is what reaches `/ask` as `category`.
 */
object AskQuestionBank {

    enum class Topic(val label: String, val askCategory: String, val isPro: Boolean = false) {
        LOVE("Love", "Love"),
        CAREER("Career", "Career"),
        MONEY("Money", "Money"),
        HEALTH("Health", "Health"),
        GROWTH("Growth", "Growth"),
        INTIMACY("Intimacy", "Intimacy", isPro = true),
        FAMILY("Family", "Family"),
    }

    /** Topics in the order the popup and the library show them. */
    val topics: List<Topic> = Topic.entries.toList()

    /** The Ask screen's category tabs, left to right. */
    val askTabs: List<String> = listOf("Love", "Career", "Money", "Future", "Health", "Growth", "Family", "Intimacy")

    /** Placeholder replaced with the first name of "your person". */
    private const val NAME = "{name}"

    /** Love questions for someone who has not added their person yet. */
    private val loveGeneral = listOf(
        "When will I meet someone who stays?",
        "Why do I keep attracting the wrong people?",
        "Am I ready for love right now?",
        "What do I actually need in a partner?",
        "Why do I fall for people who can't love me back?",
        "Will I ever feel truly chosen?",
        "What kind of love is meant for me?",
        "Why do my relationships end the same way?",
        "Am I the one pushing love away?",
        "Will I find my person this year?",
        "Should I give my ex another chance?",
        "How will I know when someone is right for me?",
        "Will I get married one day?",
        "What does my heart want that I'm not admitting?",
    )

    /** Love questions about "your person". [NAME] becomes their first name. */
    private val loveWithPerson = listOf(
        "Does $NAME actually love me?",
        "Is $NAME thinking about me right now?",
        "Will $NAME and I last?",
        "What does $NAME need from me?",
        "Is $NAME the one?",
        "Why does $NAME pull away sometimes?",
        "What does $NAME really feel when we're together?",
        "Will $NAME come back to me?",
        "Is $NAME being honest with me?",
        "Where are $NAME and I headed?",
        "Why do $NAME and I keep having the same fight?",
        "Should I tell $NAME how I really feel?",
        "Is $NAME ready for something serious?",
        "Will $NAME and I get married?",
        "What does $NAME love most about me?",
        "What is $NAME afraid of in love?",
        "How can I make $NAME feel closer to me?",
        "Are $NAME and I better off as friends?",
        "Does $NAME see a future with me?",
        "What will this year bring for $NAME and me?",
        "Why can't I stop thinking about $NAME?",
        "Is it time to let $NAME go?",
        "What makes $NAME and me work?",
        "Does $NAME miss me when we're apart?",
        "Am I giving $NAME too much of myself?",
    )

    private val career = listOf(
        "What am I meant to do with my life?",
        "Am I in the right job?",
        "Will my hard work finally pay off?",
        "Should I quit my job?",
        "When will things start moving at work?",
        "Is it time to start something of my own?",
        "What am I really good at?",
        "Will I get the promotion I want?",
        "Why do I feel stuck at work?",
        "Should I take the risk or play it safe?",
        "What kind of work would make me happy?",
        "Is this the year my career changes?",
        "How do I stop doubting myself at work?",
        "Will I ever love what I do?",
    )

    private val money = listOf(
        "Will I be rich one day?",
        "When will money stop being a worry?",
        "Am I good with money, or just lucky?",
        "Why does money slip through my fingers?",
        "Is this a good time for a big purchase?",
        "Is now the time to take a money risk?",
        "Will I ever own my own home?",
        "What's holding me back from earning more?",
        "Will I earn more this year?",
        "How can I feel safe about money?",
        "Am I spending to fill a gap?",
        "Will my side project ever make money?",
        "What does my chart say about wealth?",
    )

    // Wellbeing, not medicine: nothing here asks the answer to diagnose or treat anything.
    private val health = listOf(
        "Why am I so tired lately?",
        "How can I take better care of myself?",
        "What drains my energy the most?",
        "When will I feel like myself again?",
        "How do I quiet my mind at night?",
        "Which one habit would change the most for me?",
        "Am I giving myself enough rest?",
        "Why do I carry so much stress?",
        "What helps me feel grounded?",
        "How can I be kinder to my body?",
        "Where do I hold my stress?",
        "Is this a good season to start a new routine?",
    )

    private val growth = listOf(
        "Who am I becoming?",
        "What am I meant to learn right now?",
        "Why do I keep repeating the same mistakes?",
        "What am I really afraid of?",
        "How do I stop overthinking?",
        "What makes me different from everyone else?",
        "When will this hard chapter end?",
        "How can I trust myself more?",
        "What should I let go of this year?",
        "Am I living the life I actually want?",
        "What is my biggest strength?",
        "Why do I care so much what people think?",
        "How do I find my confidence again?",
        "Is a big change coming for me?",
    )

    // Kept free of the words Ask treats as love questions ("partner", "relationship" and so on),
    // so an intimacy question never asks for "your person" first.
    private val intimacy = listOf(
        "What makes me feel truly desired?",
        "Why do I hold back when someone gets close?",
        "What do I need to feel safe with someone?",
        "Am I afraid of being really seen?",
        "What draws me to someone physically?",
        "Why is it hard for me to ask for what I want?",
        "How can I feel more confident in my body?",
        "What does passion look like for me?",
        "Do I confuse attention with closeness?",
        "How do I open up without losing myself?",
        "What kind of touch makes me feel loved?",
        "Why do I go cold after I get close to someone?",
    )

    private val family = listOf(
        "Will my family ever understand me?",
        "How can I make peace with my parents?",
        "Why do I feel like the outsider in my family?",
        "Will I have children one day?",
        "How can I be closer to my brothers and sisters?",
        "What did my family teach me without saying it?",
        "Should I set boundaries with my family?",
        "Will things get easier at home?",
        "How do I stop feeling responsible for everyone?",
        "What kind of parent will I be?",
        "Why do family visits drain me so much?",
        "How can I help someone I love who is struggling?",
    )

    /** First name only, so the question reads like something a person would say. */
    fun firstName(personName: String?): String? =
        personName?.trim()?.split(Regex("\\s+"))?.firstOrNull()?.takeIf { it.isNotBlank() }

    /**
     * Every question for [topic], unshuffled. Love uses the person templates when a person
     * exists and the general set when not.
     */
    fun questions(topic: Topic, personName: String?): List<String> = when (topic) {
        Topic.LOVE -> {
            val first = firstName(personName)
            if (first != null) loveWithPerson.map { it.replace(NAME, first) } else loveGeneral
        }
        Topic.CAREER -> career
        Topic.MONEY -> money
        Topic.HEALTH -> health
        Topic.GROWTH -> growth
        Topic.INTIMACY -> intimacy
        Topic.FAMILY -> family
    }

    /** A fresh shuffle of [topic]'s questions, at most [count] of them. */
    fun shuffled(topic: Topic, personName: String?, count: Int = Int.MAX_VALUE): List<String> =
        questions(topic, personName).shuffled().take(count)

    /** The bank topic behind an Ask tab, or null for tabs the bank does not cover (Future). */
    fun topicForTab(tab: String): Topic? =
        Topic.entries.firstOrNull { it.askCategory.equals(tab, ignoreCase = true) }

    /**
     * Normalises a category coming from elsewhere in the app to an Ask tab, when there is a
     * clear match. Unknown categories ("Astrology", "Vastu", "Palmistry") pass through as they
     * are: they are real backend categories, just not tabs.
     */
    fun tabFor(category: String): String {
        val c = category.trim()
        askTabs.firstOrNull { it.equals(c, ignoreCase = true) }?.let { return it }
        return when (c.lowercase()) {
            "relationship", "relationships", "partner", "romance" -> "Love"
            "work", "job", "purpose" -> "Career"
            "wealth", "finance", "finances" -> "Money"
            "wellness", "wellbeing", "body" -> "Health"
            "spirituality", "self", "growth" -> "Growth"
            "home", "parents" -> "Family"
            else -> c
        }
    }
}

/**
 * When the "Not sure what to ask?" popup may appear on its own.
 *
 * The first Ask visit ever, then at most once per three hours, on the first visit in that
 * window. Stored locally: it is a courtesy, not an entitlement.
 */
object AskPromptSchedule {
    private const val PREFS = "orbitara_ask_prompts"
    private const val KEY_LAST_SHOWN = "not_sure_last_shown_ms"
    const val WINDOW_MS: Long = 3L * 60L * 60L * 1000L

    fun shouldShow(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val last = runCatching {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_LAST_SHOWN, 0L)
        }.getOrDefault(0L)
        // A clock moved backwards counts as a new window rather than silencing the popup forever.
        return last <= 0L || nowMs - last >= WINDOW_MS || nowMs < last
    }

    fun markShown(context: Context, nowMs: Long = System.currentTimeMillis()) {
        runCatching {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putLong(KEY_LAST_SHOWN, nowMs).apply()
        }
    }
}
