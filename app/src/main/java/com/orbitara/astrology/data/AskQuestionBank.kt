package com.orbitara.astrology.data

import android.content.Context

/**
 * The questions Ask offers when someone does not know where to start, and the questions the
 * Home card offers every morning ([RecommendedQuestions] reads from here too).
 *
 * Written the way people actually lie awake wondering about their lives: concrete, a little
 * impatient, about real things. When do I get the car, the house, the job, the ring. Will they
 * come back. When does this phase end. Each one is a question a good astrologer can genuinely
 * answer from a chart (a house, a period, a dated transit window), which is what makes the
 * answer worth reading and the next question worth asking.
 *
 * House rules for adding a question:
 *  - Real life, not therapy. "When will I buy my own house?" beats "What does home mean to me?"
 *  - One question, under about 60 characters, no chart vocabulary in the question itself.
 *  - Never fear-bait and never ask the answer to predict illness, death or a baby's sex.
 *  - Love questions without a person never name one (no "partner", "my ex", "boyfriend"), so a
 *    single reader can ask them without being sent to add someone first.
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
        FUTURE("Future", "Future"),
        FAMILY("Family", "Family"),
        HEALTH("Health", "Health"),
        GROWTH("Growth", "Growth"),
        INTIMACY("Intimacy", "Intimacy", isPro = true),
    }

    /** Topics in the order the popup and the library show them. */
    val topics: List<Topic> = Topic.entries.toList()

    /** The Ask screen's category tabs, left to right. */
    val askTabs: List<String> = listOf("Love", "Career", "Money", "Future", "Health", "Growth", "Family", "Intimacy")

    /** Placeholder replaced with the first name of "your person". */
    private const val NAME = "{name}"

    /** Love questions about the reader's own love life. Safe to ask with nobody added. */
    private val loveGeneral = listOf(
        "When will I meet the love of my life?",
        "Will I ever have the love I dream about?",
        "What kind of person am I meant to be with?",
        "Why should someone fall for me?",
        "Am I going to marry someone I already know?",
        "Will I be married by 2028?",
        "Where will I meet them: work, friends, an app or a trip?",
        "What will my future partner be like?",
        "Will the person I'm talking to now turn serious?",
        "Is someone secretly into me right now?",
        "Will I meet someone new in the next three months?",
        "Why do people lose interest after the first few weeks?",
        "Why do I keep falling for people who aren't ready?",
        "Why do I attract people who end up hurting me?",
        "Will I find love again after this, and when?",
        "Will my next relationship be the last one?",
        "Is the one who got away coming back?",
        "Should I text them first, or wait?",
        "Will my marriage be happy, or hard work?",
        "What's really keeping my love life stuck?",
    )

    /** Love questions about "your person". [NAME] becomes their first name. */
    private val loveWithPerson = listOf(
        "Does $NAME actually see a future with me?",
        "Will $NAME and I get married, and when?",
        "Is $NAME coming back, and when?",
        "Why did $NAME suddenly go quiet on me?",
        "What does $NAME really feel for me right now?",
        "Is $NAME as serious about this as I am?",
        "Will $NAME text me first?",
        "Should I tell $NAME how I feel this week?",
        "When will $NAME and I make it official?",
        "Will $NAME propose, and when?",
        "Is $NAME ready to commit, or am I waiting for nothing?",
        "Why does $NAME pull away right after we get close?",
        "Why do $NAME and I keep having the same fight?",
        "Will $NAME's family accept me?",
        "When will $NAME and I move in together?",
        "Will $NAME and I last through this year?",
        "Will distance break $NAME and me?",
        "Does $NAME miss me when we're apart?",
        "What does $NAME need from me that I'm missing?",
        "What would make $NAME fall harder for me?",
        "Is $NAME the one, or a lesson?",
        "Is it time to let $NAME go?",
    )

    private val career = listOf(
        "Which career paths suit me?",
        "Is teaching a good profession for me?",
        "When will my career finally take off?",
        "What job would I be naturally brilliant at?",
        "Am I meant to be my own boss?",
        "Should I switch careers, and when?",
        "Will I make it in a creative career?",
        "Which month will I land a better job?",
        "Will I get the job I just interviewed for?",
        "Will I get a raise or promotion this year?",
        "Should I quit now, or wait a few months?",
        "Should I take this offer, or is a better one coming?",
        "Is my job safe for the next six months?",
        "Will my business make real money, and when?",
        "Will my side hustle ever replace my salary?",
        "Will I be leading a team in the next two years?",
        "Should I go back to school for this?",
        "When will I stop feeling stuck at work?",
    )

    private val money = listOf(
        "Will I ever be rich?",
        "When will my income finally jump?",
        "When will I buy my own home?",
        "When will I be completely debt-free?",
        "Which months this year are best for money?",
        "Is any unexpected money coming my way?",
        "Should I invest now, or wait a few months?",
        "Will my loan or mortgage get approved?",
        "Why does my money disappear every month?",
        "Will I earn more than my parents did?",
        "Will a business partnership make me money?",
        "Am I better at saving or at making money?",
        "When will I stop stressing about bills?",
        "When will I buy the car I want?",
    )

    private val future = listOf(
        "Will I ever have my dream life?",
        "When does my life finally take off?",
        "Which year will be the best of my life?",
        "What will my life look like a year from now?",
        "What's the biggest change in my next six months?",
        "When does this hard phase finally end?",
        "When does my luck finally turn?",
        "Is 2027 going to be my year?",
        "What good news is coming my way next?",
        "Will I move to a new city or country?",
        "Will I live abroad one day?",
        "Where will I be living five years from now?",
        "Will the plan I'm working on actually work?",
        "What should I not miss in the next three months?",
    )

    private val family = listOf(
        "Will things with my parents get better this year?",
        "Will my family accept the person I choose?",
        "When will the tension at home finally end?",
        "Will I have children, and when?",
        "What kind of parent am I meant to be?",
        "Will my sibling and I make peace?",
        "Will I live near my family or far away?",
        "Why do I always end up carrying my family's problems?",
        "Will my partner's family accept me?",
        "When will I move into my own place?",
        "Why do I act differently around my family?",
    )

    // Wellbeing, not medicine: nothing here asks the answer to diagnose or treat anything.
    private val health = listOf(
        "Why am I so tired all the time lately?",
        "When will I finally feel like myself again?",
        "When will this stressful phase end?",
        "Am I heading for burnout?",
        "What's draining me most: work, love or home?",
        "Is this the right month to start a new routine?",
        "Why can't I switch off at night?",
        "Will I finally stick to a fitness routine this year?",
        "When should I take a proper break?",
        "Why do I get anxious before big decisions?",
        "What daily rhythm actually suits me?",
        "When will I feel calm again?",
    )

    private val growth = listOf(
        "Why do I feel different from everyone else?",
        "What makes me special?",
        "Why should people love me?",
        "Why do I feel things others don't seem to feel?",
        "What am I actually meant to do with my life?",
        "What's my hidden talent?",
        "Why do I keep repeating the same mistakes?",
        "Why do I feel behind everyone my age?",
        "When will I finally feel confident?",
        "Why do I overthink everything?",
        "What do people notice about me first?",
        "Why do people take my kindness for granted?",
        "Will I ever be known for what I do?",
        "What is my chart's biggest strength?",
    )

    // Kept free of the words Ask treats as about a specific person ("partner", "my ex" and so
    // on), so an intimacy question never asks for "your person" first.
    private val intimacy = listOf(
        "What really attracts me, emotionally and physically?",
        "What makes someone impossible for me to resist?",
        "What do people find most attractive about me?",
        "Am I more attractive than I think I am?",
        "Why do I go cold right after I get close to someone?",
        "Why do I attract people who only want me physically?",
        "What do I want in intimacy that I never ask for?",
        "Why is it so hard for me to fully let go?",
        "What kind of chemistry actually lasts for me?",
        "When will I feel truly desired again?",
        "Do I confuse attention with real desire?",
        "What makes me feel safe enough to open up?",
    )

    /**
     * Every question in the bank, for the suggestions shown while typing. Intimacy only for Pro;
     * person questions only when "your person" is set.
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
        Topic.CAREER -> career
        Topic.MONEY -> money
        Topic.FUTURE -> future
        Topic.HEALTH -> health
        Topic.GROWTH -> growth
        Topic.INTIMACY -> intimacy
        Topic.FAMILY -> family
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

    /** The bank topic behind an Ask tab, or null for categories that are not tabs. */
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
            "destiny", "timing", "travel" -> "Future"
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
