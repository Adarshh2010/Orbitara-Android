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
        "When will I meet the person I marry?",
        "Will I be married by the end of 2027?",
        "Which month this year is best for meeting someone?",
        "Love marriage or arranged: which way does my chart lean?",
        "Where will I meet them: work, friends, an app or a trip?",
        "Am I going to marry someone I already know?",
        "What will my future spouse do for a living?",
        "Will my future spouse be from another city or culture?",
        "Will the person I'm talking to now turn serious?",
        "Is someone secretly interested in me right now?",
        "Will I meet someone new in the next three months?",
        "Is the one who got away going to come back?",
        "Should I text them first, or wait?",
        "Why do people lose interest after the first few weeks?",
        "Why do I keep falling for people who aren't ready?",
        "Why do I attract people who end up hurting me?",
        "Will I find love again after this, and when?",
        "Will my next relationship be the last one?",
        "Will my family say yes to the person I choose?",
        "Will my marriage be happy, or hard work?",
        "Big wedding or small one: what does my chart say?",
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
        "Which month will I get a better job?",
        "Will I get the job I just interviewed for?",
        "Will I get a raise or promotion this year?",
        "Should I quit now, or wait three more months?",
        "Should I take this offer, or is a better one coming?",
        "Is my job safe for the next six months?",
        "Is this the right time to ask for a raise?",
        "When will I start earning what I'm worth?",
        "Will my boss finally notice my work?",
        "Should I start my own business this year?",
        "Will my business make real money, and when?",
        "Will my side hustle ever replace my salary?",
        "Will I get a government job?",
        "Will I clear my exam on this attempt?",
        "Will I get into the college I applied to?",
        "Will I get a job abroad, and when?",
        "Will I be leading a team in the next two years?",
        "Which field will pay me the most?",
        "Will freelancing work out for me?",
        "When will I stop feeling stuck at work?",
    )

    private val money = listOf(
        "When will I buy my own car?",
        "When will I buy my own house?",
        "When will I be completely debt-free?",
        "When will my income finally jump?",
        "Will I be rich one day, and roughly by when?",
        "Is any sudden money coming my way this year?",
        "Which months this year are best for money?",
        "Is this a good year to buy property?",
        "Should I invest now, or wait a few months?",
        "Will my loan get approved?",
        "Will the money someone owes me come back?",
        "Why does my money vanish every single month?",
        "Will I make more than my parents did?",
        "Will I get property or an inheritance?",
        "Will I earn money from abroad?",
        "Will a business partnership make me money?",
        "Will I be able to buy my parents a home?",
        "When will I stop stressing about bills?",
    )

    private val future = listOf(
        "What will my life look like a year from today?",
        "What's the biggest change in my next six months?",
        "When does this hard phase finally end?",
        "When does my luck finally turn?",
        "Is 2027 going to be my year?",
        "Which year will be the best of my life?",
        "What good news is coming my way next?",
        "Will I move to a new city or country?",
        "Will my visa get approved, and when?",
        "Will I travel abroad this year?",
        "Will I settle abroad for good?",
        "Will I get my own place this year?",
        "Where will I be living five years from now?",
        "Am I in Sade Sati, and when does it end?",
        "Will the plan I'm working on actually work?",
        "What should I not miss in the next three months?",
    )

    private val family = listOf(
        "Will things with my parents get better this year?",
        "Will my parents agree to the person I want to marry?",
        "Will my parents finally support my decision?",
        "When will the tension at home finally end?",
        "When will we have children?",
        "Will I move out of my parents' home soon?",
        "Will my sibling and I make peace this year?",
        "Will my in-laws accept me?",
        "Will I live near my family or far away?",
        "Will my family's money problems get better?",
        "Will I buy a home for my parents one day?",
        "Why do I always end up carrying my family's problems?",
        "Will my child do well in their exams?",
        "When will my son or daughter get married?",
    )

    // Wellbeing, not medicine: nothing here asks the answer to diagnose or treat anything.
    private val health = listOf(
        "Why am I so tired all the time lately?",
        "When will my energy finally come back?",
        "When will this stressful phase finally end?",
        "Is this the right month to start the gym?",
        "Why can't I sleep properly these days?",
        "Am I heading for burnout?",
        "What's draining me more: work, love or home?",
        "Will I finally stick to a fitness routine this year?",
        "When should I take a proper break or trip?",
        "Why do I get anxious before big decisions?",
        "Which daily routine actually suits me?",
        "When will I feel calm again?",
    )

    private val growth = listOf(
        "What am I actually meant to do with my life?",
        "What talent am I wasting right now?",
        "Why do I keep repeating the same mistakes?",
        "Why do I feel behind everyone my age?",
        "When will I finally feel confident?",
        "Why do I overthink every decision?",
        "Who in my life is quietly holding me back?",
        "What should I stop doing before 2027?",
        "What do people say about me when I'm not there?",
        "Why do people take my kindness for granted?",
        "Will I ever be well known for what I do?",
        "How lucky is my chart, honestly?",
        "What are my luckiest days and colours this year?",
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
