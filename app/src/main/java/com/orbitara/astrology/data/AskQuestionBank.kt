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
        "When will I meet the person I end up marrying?",
        "Will I be married by the end of 2027?",
        "Which months this year are best for meeting someone?",
        "What will my future spouse actually be like?",
        "Love marriage or arranged: which way does my chart lean?",
        "Where will I meet them: work, friends, an app or travel?",
        "Will my next love be the one that finally lasts?",
        "Is the person I'm talking to right now worth my time?",
        "Why do I keep falling for people who aren't ready?",
        "Why does every love story of mine end the same way?",
        "When will I stop feeling lonely?",
        "Will I find love again after this heartbreak, and when?",
        "Should I reach out to the one who got away?",
        "Is someone from my past going to come back into my life?",
        "Why do I lose interest the moment someone likes me back?",
        "Will my family approve of the person I choose?",
        "Will my married life be happy, or will it take work?",
        "What type of person am I actually compatible with?",
        "Am I going to meet someone this year, honestly?",
        "What's quietly blocking my love life right now?",
    )

    /** Love questions about "your person". [NAME] becomes their first name. */
    private val loveWithPerson = listOf(
        "Does $NAME actually see a future with me?",
        "Will $NAME and I end up married?",
        "Is $NAME going to come back, and when?",
        "Why did $NAME suddenly go quiet on me?",
        "What does $NAME really feel when we're together?",
        "Is $NAME the one, or a lesson I needed?",
        "When will $NAME and I finally get serious?",
        "Is $NAME as invested in this as I am?",
        "Why do $NAME and I keep having the same fight?",
        "Should I tell $NAME how I feel, and when?",
        "Will our families accept $NAME and me?",
        "What does $NAME need from me that I'm missing?",
        "Will $NAME and I make it through the next six months?",
        "Is $NAME ready for commitment, or am I waiting for nothing?",
        "What's the real reason $NAME pulls away sometimes?",
        "Will $NAME and I live together, and when?",
        "What will 2027 bring for $NAME and me?",
        "Where do $NAME and I clash the most?",
        "Does $NAME miss me when we're apart?",
        "Is it time to let $NAME go?",
        "Are $NAME and I better off as friends?",
        "What would make $NAME fall harder for me?",
        "Is distance going to break $NAME and me?",
        "Why can't I stop thinking about $NAME?",
    )

    private val career = listOf(
        "When will I finally get a better job?",
        "Will I get a promotion or a raise this year?",
        "Should I quit now, or wait a few more months?",
        "Which month is best for switching jobs?",
        "Will I get the job I just interviewed for?",
        "Should I take this offer, or is a better one coming?",
        "Am I meant to run my own business?",
        "Will my business actually take off, and when?",
        "Will I get a government job?",
        "Will I settle abroad for work, and when?",
        "Will I clear the exam I'm preparing for?",
        "Is 2027 my breakthrough year at work?",
        "Which field will make me the most money?",
        "When will I stop feeling stuck at work?",
        "Is my job safe through the next year?",
        "Will my boss finally recognise what I do?",
        "Should I go back to study or keep working?",
        "When should I launch my side project?",
        "Is a career change a mistake for me right now?",
        "What work am I genuinely built for?",
        "Will I ever earn well from what I love?",
    )

    private val money = listOf(
        "When will I buy my own car?",
        "When will I buy my own house?",
        "Will I be rich one day, and roughly by when?",
        "When will my money worries finally ease?",
        "When will I be completely debt-free?",
        "When will my income actually jump?",
        "Which months this year are best for money?",
        "Is this a good year for a big purchase?",
        "Why does money leave as fast as it comes?",
        "Will I make more than my parents did?",
        "Will I get back the money someone owes me?",
        "Will my side income ever become my main income?",
        "Is there property or inheritance in my chart?",
        "Is money from abroad written in my chart?",
        "Is going into business with a friend a good idea?",
        "Will I be able to look after my parents comfortably?",
        "What one habit is blocking my wealth?",
        "Will I ever stop stressing about rent and bills?",
        "Is it a good time to invest, or should I wait?",
    )

    private val future = listOf(
        "What will my life look like a year from today?",
        "What's the biggest change coming in the next 6 months?",
        "When does this hard phase finally end?",
        "When will things finally start going my way?",
        "Is 2027 going to be a good year for me?",
        "Which year will be the best of my life?",
        "Will I move to a new city or country?",
        "Will I get my visa, and when?",
        "Will I travel abroad soon?",
        "Am I in Sade Sati, and when does it end?",
        "What chapter of life am I in, and when does it change?",
        "What's the next big good thing coming my way?",
        "Will the plan I'm working on actually work out?",
        "What should I not miss in the next three months?",
        "Where will I be living five years from now?",
        "Will I settle down this year or next?",
        "When does my luck turn?",
    )

    private val family = listOf(
        "Will things with my parents get better this year?",
        "Will my parents agree to the person I want to marry?",
        "When will we have children?",
        "Will I move out of my parents' home soon?",
        "Will my sibling and I ever make peace?",
        "Will my in-laws accept me?",
        "When will the tension at home finally ease?",
        "Will I live close to my family or far away?",
        "Will my family's money situation improve?",
        "Why do I always end up carrying my family's problems?",
        "How do I get my parents to understand my choices?",
        "Will I buy a home for my parents one day?",
        "Will my child do well in studies?",
        "When will my son or daughter get married?",
        "What kind of parent will I be?",
        "Should I set boundaries with my family, and how?",
    )

    // Wellbeing, not medicine: nothing here asks the answer to diagnose or treat anything.
    private val health = listOf(
        "Why do I feel drained all the time lately?",
        "When will my energy finally come back?",
        "When will this stressful phase ease?",
        "Is this a good month to start a fitness routine?",
        "Why can't I switch my mind off at night?",
        "Am I burning out, and how do I stop it?",
        "What drains me most, according to my chart?",
        "Is my stress really coming from work, love or home?",
        "When should I take a proper break?",
        "Will I finally stick to a healthy habit this year?",
        "What kind of exercise actually suits me?",
        "Which routine would make me feel like myself again?",
        "When will I feel calm again?",
    )

    private val growth = listOf(
        "What am I genuinely meant to do with my life?",
        "Why do I keep repeating the same mistakes?",
        "What's my biggest strength I'm not using?",
        "What is actually blocking me right now?",
        "When will I finally feel confident?",
        "Why do I feel behind everyone my age?",
        "Why do I overthink everything?",
        "Am I wasting my potential?",
        "What do people secretly admire about me?",
        "Why do people misread me?",
        "Are the people around me helping or holding me back?",
        "What should I let go of before 2027?",
        "Who am I when I stop trying to please everyone?",
        "What will make next year different from this one?",
    )

    // Kept free of the words Ask treats as about a specific person ("partner", "my ex" and so
    // on), so an intimacy question never asks for "your person" first.
    private val intimacy = listOf(
        "What really attracts me, emotionally and physically?",
        "Why do I go cold right after I get close to someone?",
        "What makes someone impossible for me to resist?",
        "Why do I attract people who only want me physically?",
        "What do I want in intimacy that I never ask for?",
        "Am I more attractive than I think I am?",
        "Why is it so hard for me to fully let go?",
        "What kind of chemistry actually lasts for me?",
        "Do I confuse attention with real desire?",
        "How do people see me when I walk into a room?",
        "When will I feel truly desired again?",
        "What makes me feel safe enough to open up?",
        "What does my chart say about my passion?",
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
