package com.orbitara.astrology.data

import android.content.Context

/**
 * The questions Ask offers when someone does not know where to start, and the questions the
 * Home card offers every morning ([RecommendedQuestions] reads from here too).
 *
 * Four doors (Oct 2026): Self, Love, Work, Social. Each question is the one people actually
 * carry around and rarely say out loud: short, first person, specific, a little daring, and
 * emotionally true. "Am I the one holding myself back?" beats "What does growth mean to me?".
 * Each is still a question a chart can answer with a verdict (a house, a period, a dated
 * transit window), which is what makes the answer worth reading and the next question worth
 * asking.
 *
 * House rules for adding a question:
 *  - Nine words at most, first person, no chart vocabulary in the question itself.
 *  - Curiosity, never fear: no fear-bait, and never ask the answer to predict illness, death or
 *    a baby's sex.
 *  - Love questions without a person never name one (no "partner", "my ex", "crush"), so a
 *    single reader can ask them without being sent to add someone first.
 *  - Original wording. Never copy another app's question list.
 *
 * Every question belongs to a [Topic], and every topic maps to exactly one existing Ask
 * category id ([Topic.askCategory]): Self is "Growth", Work is "Career", Social is "Family".
 * The category string is what reaches `/ask` as `category`, so the ids stay as they were; only
 * the label on the tab changes ([tabLabel]).
 */
object AskQuestionBank {

    enum class Topic(val label: String, val askCategory: String, val isPro: Boolean = false) {
        SELF("Self", "Growth"),
        LOVE("Love", "Love"),
        WORK("Work", "Career"),
        SOCIAL("Social", "Family"),
    }

    /** Topics in the order the popup and the library show them. */
    val topics: List<Topic> = Topic.entries.toList()

    /** The Ask screen's category tabs, left to right, as category ids. Shown as [tabLabel]. */
    val askTabs: List<String> = topics.map { it.askCategory }

    /** The word on the tab for a category id: "Career" reads "Work". Unknown ids show as they are. */
    fun tabLabel(tab: String): String = topicForTab(tab)?.label ?: tab

    /** Placeholder replaced with the first name of "your person". */
    private const val NAME = "{name}"

    private val self = listOf(
        "Am I the one holding myself back?",
        "What am I pretending not to know?",
        "Why do I keep starting over?",
        "When do I finally feel like myself again?",
        "What part of me am I still hiding?",
        "Is this restlessness trying to tell me something?",
        "Why do I sabotage things right before they work?",
        "What do I actually want right now?",
        "Am I braver than I think?",
        "When does my heavy stretch end?",
        "What am I meant to let go of?",
        "Why am I so hard on myself?",
        "Is the version of me I want close?",
        "What changes if I stop overthinking?",
        "Am I on the right path?",
        "Am I falling behind everyone my age?",
        "Do I come across as boring?",
        "Am I as confident as I look?",
        "Why do I never feel good enough?",
    )

    /** Love questions about the reader's own love life. Safe to ask with nobody added. */
    private val loveGeneral = listOf(
        "Why do I keep falling for the same type?",
        "Is someone thinking about me right now?",
        "When does real love finally show up for me?",
        "Am I ready for something real?",
        "Will the next one actually stay with me?",
        "Am I the reason it keeps ending?",
        "Is the one I lost coming back?",
        "Should I text first tonight?",
        "Do I want love, or just attention?",
        "Why do I go cold when it gets serious?",
        "What kind of person really fits me?",
        "Am I going to marry someone I already know?",
        "Is it time I stopped waiting?",
        "What do people fall for in me?",
        "Where will I meet them?",
        "Will I find love this year?",
        "Am I hard to love?",
        "Do I seem too desperate when I like someone?",
        "Am I attractive enough for who I want?",
        "Why do they lose interest in me?",
    )

    /** Love questions about "your person". [NAME] becomes their first name. */
    private val loveWithPerson = listOf(
        "Is $NAME thinking about me right now?",
        "Does $NAME feel what I feel?",
        "Is $NAME coming back to me?",
        "Why did $NAME pull away from me?",
        "Will $NAME and I make it?",
        "Is $NAME my one, or my lesson?",
        "Should I tell $NAME how I feel?",
        "What does $NAME actually want from me?",
        "When will $NAME commit to me?",
        "Am I waiting on $NAME for nothing?",
        "Will $NAME text me first?",
        "Why do $NAME and I keep fighting?",
        "Is it time for me to let $NAME go?",
        "Will $NAME's family accept me?",
        "Is $NAME losing interest in me?",
        "Am I good enough for $NAME?",
        "Does $NAME compare me to someone else?",
        "Is $NAME embarrassed to be seen with me?",
    )

    private val work = listOf(
        "Is it time to quit?",
        "Am I in the wrong career?",
        "When does my big break come?",
        "Will I get the job?",
        "Should I take the offer?",
        "Am I underpaid, or just undervalued?",
        "When do I finally get promoted?",
        "Should I start my own thing?",
        "Is my boss actually on my side?",
        "Which career actually fits me?",
        "What work am I secretly great at?",
        "When will I earn what I'm worth?",
        "Is this job draining me for nothing?",
        "Will my side project ever pay off?",
        "When does my money finally stop being tight?",
        "Will I ever be rich?",
        "Am I actually good at my job?",
        "Do my colleagues respect me?",
        "Am I too old to start again?",
        "Is everyone else earning more than me?",
    )

    private val social = listOf(
        "What do people really think of me?",
        "Who is quietly on my side?",
        "Why do I feel left out lately?",
        "Is this friendship worth my effort?",
        "Why do I give more than I get back?",
        "Will my family accept my choices?",
        "Am I outgrowing my friends?",
        "Who should I let closer?",
        "Why do I keep people at a distance?",
        "When will my home feel peaceful again?",
        "Should I be the one to apologise?",
        "Am I too much for people?",
        "Will I find my people this year?",
        "Who in my life is draining me?",
        "Do my friends actually like me?",
        "Am I the boring one in my group?",
        "Do people talk about me behind my back?",
        "Am I a disappointment to my family?",
    )

    /**
     * Intimacy (Pro, adults only): the things people feel unsure about up close and rarely say.
     * Not one of the four doors: it has its own tab and its own page in Explore. The wording stays
     * plain and never graphic, so the list is fit for both app stores; the answers follow the
     * same rule on the server.
     */
    const val INTIMACY_TAB = "Intimacy"

    val intimacy: List<String> = listOf(
        "Am I a good kisser?",
        "Do my hugs feel safe to people?",
        "Am I good in bed?",
        "Do people find me attractive up close?",
        "Why do I feel shy about my body?",
        "Am I boring when things get physical?",
        "Why can't I ask for what I want?",
        "Do I give more than I get?",
        "What kind of lover am I?",
        "Why does closeness make me nervous?",
        "Is my lack of experience obvious?",
        "Why do I compare myself to their exes?",
        "Am I wanted, or just convenient?",
        "What makes me hard to resist?",
        "Why do I overthink in intimate moments?",
        "Will my desire come back?",
        "Do I come across as cold?",
        "Am I too needy when I like someone?",
        "Does my touch say what I feel?",
        "What do I need to feel desired?",
        "Am I holding back when it matters?",
        "Why do I lose interest once it's easy?",
        "Why do I pull away after getting close?",
        "Do people remember being close to me?",
        "Am I more attractive than I believe?",
        "Why do I feel awkward being wanted?",
        "Is my confidence real, or an act?",
        "What do I secretly want and never say?",
    )

    /** A fresh shuffle of the intimacy questions, at most [count]. */
    fun intimacyShuffled(count: Int = Int.MAX_VALUE): List<String> = intimacy.shuffled().take(count)

    /** The Ask tabs for this reader: the four doors, and Intimacy for adults only. */
    fun askTabsFor(adult: Boolean): List<String> = if (adult) askTabs + INTIMACY_TAB else askTabs

    /** Intimacy is offered from 18. An unknown age is treated as under 18. */
    fun isAdult(age: Int?): Boolean = (age ?: 0) >= 18

    /**
     * Every question in the bank, for the suggestions shown while typing. Pro-only topics only
     * for Pro; person questions only when "your person" is set.
     */
    fun allForSuggest(personName: String?, includePro: Boolean): List<String> =
        topics.filter { includePro || !it.isPro }.flatMap { questions(it, personName) }.distinct()

    /**
     * Questions matching what has been typed so far: every typed word (two letters or more) must
     * start a word in the question. Best matches first.
     */
    fun suggest(typed: String, pool: List<String>, limit: Int = 4): List<String> {
        val words = typed.lowercase().split(Regex("[^\\p{L}\\p{N}']+")).filter { it.length >= 2 }
        if (words.isEmpty()) return emptyList()
        return pool.mapNotNull { q ->
            val qWords = q.lowercase().split(Regex("[^\\p{L}\\p{N}']+")).filter { it.isNotEmpty() }
            if (words.all { w -> qWords.any { it.startsWith(w) } }) {
                val exact = words.count { w -> qWords.contains(w) }
                q to (exact * 10 - q.length / 20)
            } else null
        }.sortedByDescending { it.second }.map { it.first }.take(limit)
    }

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
        Topic.SELF -> self
        Topic.WORK -> work
        Topic.SOCIAL -> social
    }

    /** Love questions that never name a person, for a reader with nobody added. */
    fun soloLove(count: Int = Int.MAX_VALUE): List<String> = loveGeneral.shuffled().take(count)

    /**
     * Whether [question] is about one specific other person, which is the only case where Ask
     * needs "your person" before it can answer. "When will I get married?" is about the reader;
     * "Is my boyfriend serious?" is about someone else.
     */
    fun isAboutSpecificPerson(question: String): Boolean {
        val q = " ${question.lowercase()} "
        return listOf(
            "partner", "my relationship", "compatib", "synastry", "my ex", "crush",
            "boyfriend", "girlfriend", "husband", "wife", "fiance", "tied to",
        ).any { it in q }
    }

    /** A fresh shuffle of [topic]'s questions, at most [count] of them. */
    fun shuffled(topic: Topic, personName: String?, count: Int = Int.MAX_VALUE): List<String> =
        questions(topic, personName).shuffled().take(count)

    /** The bank topic behind an Ask tab (its category id or its label), or null for other categories. */
    fun topicForTab(tab: String): Topic? =
        Topic.entries.firstOrNull { it.askCategory.equals(tab, ignoreCase = true) || it.label.equals(tab, ignoreCase = true) }

    /**
     * Normalises a category coming from elsewhere in the app to an Ask tab, when there is a
     * clear match. The four tabs absorb the old ones (Money is Work, Health and Future are Self).
     * Unknown categories ("Astrology", "Vastu", "Palmistry", "Intimacy") pass through as they
     * are: they are real backend categories, just not tabs.
     */
    fun tabFor(category: String): String {
        val c = category.trim()
        askTabs.firstOrNull { it.equals(c, ignoreCase = true) }?.let { return it }
        return when (c.lowercase()) {
            "relationship", "relationships", "partner", "romance" -> Topic.LOVE.askCategory
            "work", "job", "purpose", "money", "wealth", "finance", "finances" -> Topic.WORK.askCategory
            "self", "you", "growth", "health", "wellness", "wellbeing", "body", "mind", "spirituality",
            "future", "destiny", "timing", "travel" -> Topic.SELF.askCategory
            "social", "friends", "friendship", "family", "home", "parents" -> Topic.SOCIAL.askCategory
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
