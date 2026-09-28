package com.orbitara.astrology.data

/**
 * Orbitara's recommended question system.
 *
 * Unlike the original QuickQuestionsPool (which sounds like fortune-telling), these
 * questions are written in Orbitara's voice — warm, direct, a little too close. They
 * sound like a friend who already knows you, not an AI pretending to be mystical.
 *
 * ## Voice Rules
 * - Second person, present tense ("What are you..." not "What is...")
 * - Specific, not abstract ("Who are you avoiding texting back?" not "Where is communication blocked?")
 * - Under 15 words — if it needs a second read, it's too long
 * - No jargon — no "transits", "houses", "aspects" in question text
 */
object RecommendedQuestions {

    enum class InsightCategory(
        val displayName: String,
        val symbol: String,
        val isPremiumOnly: Boolean = false,
    ) {
        SELF("Self", "•"),
        LOVE("Love", "◇"),
        WORK("Work", "◈"),
        PRESSURE("Pressure", "◎"),
        COMMUNICATION("Communication", "⟡"),
        CREATIVITY("Creativity", "○"),
        SPIRITUALITY("Spirituality", "△"),
        INTIMACY("Intimacy", "◆", isPremiumOnly = true),
    }

    data class QuestionCard(
        val category: InsightCategory,
        val question: String,
    )

    // ════════════════════════════════════════════════════════════════
    //  SELF
    // ════════════════════════════════════════════════════════════════
    private val selfQuestions = listOf(
        "What are you pretending doesn't bother you?",
        "When was the last time you did something just for you?",
        "What would your 15-year-old self think of you right now?",
        "Who do you become when nobody's watching?",
        "What part of yourself are you performing for other people?",
        "What would change if you stopped trying to be liked?",
        "What are you outgrowing that you're scared to admit?",
        "When did you stop trusting your gut?",
        "What's the lie you keep telling yourself?",
        "Who taught you that you weren't enough?",
        "What's the version of you that you're hiding?",
        "What are you ready to stop apologizing for?",
        "Where do you end and other people's expectations begin?",
        "What would you do differently if shame wasn't a thing?",
        "What compliment do you refuse to believe?",
    )

    // ════════════════════════════════════════════════════════════════
    //  LOVE
    // ════════════════════════════════════════════════════════════════
    private val loveQuestions = listOf(
        "How can I get over heartbreak?",
        "Do I secretly like romantic drama?",
        "Are they good for me?",
        "Will I ever get over my ex?",
        "Am I the little spoon?",
        "Am I capable of love?",
        "Why am I attracted to people who are bad for me?",
        "What do I take for granted from my partner?",
        "Is it love or just comfort?",
        "What's my pattern in relationships?",
        "Am I afraid of being loved properly?",
        "What am I tolerating that I shouldn't be?",
        "Do I love them or the idea of them?",
        "What's stopping me from being vulnerable?",
        "Am I ready for the love I say I want?",
    )

    // ════════════════════════════════════════════════════════════════
    //  WORK
    // ════════════════════════════════════════════════════════════════
    private val workQuestions = listOf(
        "Does the world need what I do?",
        "Am I too ambitious?",
        "Should I ask for a raise?",
        "In what area am I a genius?",
        "Should I start a podcast?",
        "Can I make money by doing what I love?",
        "Does my success depend on being a workaholic?",
        "Do I need a financial plan?",
        "Should I learn a trade?",
        "Am I in the right career?",
        "What's my biggest professional blind spot?",
        "Am I playing small?",
        "What would I do if I couldn't fail?",
        "Is my work aligned with who I actually am?",
        "What skill would change everything for me?",
    )

    // ════════════════════════════════════════════════════════════════
    //  PRESSURE
    // ════════════════════════════════════════════════════════════════
    private val pressureQuestions = listOf(
        "What deadline are you stressing about that honestly doesn't matter?",
        "Where are you creating urgency that doesn't exist?",
        "What would happen if you just... didn't do that thing today?",
        "Who are you trying to impress and do they even notice?",
        "What's the worst that actually happens if you rest?",
        "When did productivity become your entire personality?",
        "What are you dreading that'll probably be fine?",
        "Where are you saying yes when your body is screaming no?",
        "What's one thing you can take off your plate right now?",
        "Who made you believe you had to earn rest?",
        "What pressure are you putting on yourself that nobody asked for?",
        "Is the hustle working or are you just tired?",
        "What would your life look like if you stopped rushing?",
        "What are you proving and to whom?",
        "What would 'enough' actually feel like?",
    )

    // ════════════════════════════════════════════════════════════════
    //  COMMUNICATION
    // ════════════════════════════════════════════════════════════════
    private val communicationQuestions = listOf(
        "Who are you avoiding texting back and why?",
        "What conversation are you replaying in your head right now?",
        "What did you almost say last week but didn't?",
        "Who deserves an honest answer from you?",
        "What are you afraid will happen if you say what you actually think?",
        "When was the last time someone really listened to you?",
        "What do you need to hear that nobody's saying?",
        "Who are you performing 'fine' for?",
        "What apology are you owed that you'll never get?",
        "What would you say if you knew they wouldn't leave?",
        "Who do you talk to differently than everyone else?",
        "What's the text you've typed and deleted three times?",
        "What are you communicating by staying silent?",
        "When do you lie to keep the peace?",
        "Who would you call if it was your last day?",
    )

    // ════════════════════════════════════════════════════════════════
    //  CREATIVITY
    // ════════════════════════════════════════════════════════════════
    private val creativityQuestions = listOf(
        "What did you stop making when you got 'realistic'?",
        "When was the last time you made something terrible and loved it?",
        "What would you create if nobody would ever see it?",
        "Where did your playfulness go?",
        "What idea are you sitting on because it seems silly?",
        "When did creating start feeling like a performance?",
        "What would you build if money wasn't a thing?",
        "What's the thing you make that makes time disappear?",
        "Who told you that you weren't creative?",
        "What would your hands make if your brain stopped judging?",
        "What medium are you curious about but haven't tried?",
        "When was the last time you danced alone in your kitchen?",
        "What story are you waiting for permission to tell?",
        "What would it look like to create without an audience?",
        "What's the weird thing you make that nobody knows about?",
    )

    // ════════════════════════════════════════════════════════════════
    //  SPIRITUALITY
    // ════════════════════════════════════════════════════════════════
    private val spiritualityQuestions = listOf(
        "What keeps happening to you that can't be a coincidence?",
        "What do you believe in that you can't explain?",
        "When was the last time you felt connected to something bigger?",
        "What pattern keeps showing up no matter what you do?",
        "What are you being asked to trust without proof?",
        "Where do you feel most like yourself?",
        "What dream keeps coming back?",
        "What does your intuition keep whispering?",
        "What would you do if you fully trusted the timing?",
        "What are you being protected from that you don't see yet?",
        "What does sacred mean to you — honestly?",
        "What feels like it was meant to happen?",
        "Where does your skepticism end and your faith begin?",
        "What are you being pulled toward that scares you?",
        "What would surrender actually look like for you?",
    )

    // ════════════════════════════════════════════════════════════════
    //  INTIMACY (Pro-Only)
    // ════════════════════════════════════════════════════════════════
    private val intimacyQuestions = listOf(
        "What are you holding back from the person closest to you?",
        "Where does vulnerability feel unsafe, and why?",
        "What are you afraid to ask for in closeness?",
        "What do you need from a partner that you've never said out loud?",
        "When did physical touch start feeling complicated?",
        "What would it take for you to fully let your guard down?",
        "What does real closeness look like for you?",
        "Are you actually present when you're with someone, or somewhere else?",
        "What part of intimacy are you avoiding?",
        "What did your last relationship teach you about what you need?",
        "What are you performing in your closest relationship?",
        "Where does trust break down for you?",
        "What would happen if you stopped trying to be desirable and just... were?",
        "What do you take for granted from your partner?",
        "When was the last time you felt fully seen by someone?",
    )

    private val allQuestionsByCategory: Map<InsightCategory, List<String>> = mapOf(
        InsightCategory.SELF to selfQuestions,
        InsightCategory.LOVE to loveQuestions,
        InsightCategory.WORK to workQuestions,
        InsightCategory.PRESSURE to pressureQuestions,
        InsightCategory.COMMUNICATION to communicationQuestions,
        InsightCategory.CREATIVITY to creativityQuestions,
        InsightCategory.SPIRITUALITY to spiritualityQuestions,
        InsightCategory.INTIMACY to intimacyQuestions,
    )

    // ════════════════════════════════════════════════════════════════
    //  MALE-SPECIFIC PERSONALIZED QUESTIONS
    // ════════════════════════════════════════════════════════════════
    private val maleQuestionsByCategory: Map<InsightCategory, List<String>> = mapOf(
        InsightCategory.SELF to listOf(
            "Why do I feel so lonely even around people?",
            "Why do I feel like whatever I do is never enough?",
            "Why is it so hard for me to ask for help?",
            "Am I falling behind in life?",
            "Why do I push people away when they get close?",
            "Will I ever feel truly peaceful with myself?",
            "Am I wasting my potential?",
        ),
        InsightCategory.LOVE to listOf(
            "Is she losing interest in me?",
            "Does she actually care or am I just convenient?",
            "Why can't I open up without feeling weak?",
            "Will I mess up my relationship?",
            "Does she respect me for who I am?",
            "Why do I pull away when things get serious?",
        ),
        InsightCategory.WORK to listOf(
            "Will I ever make enough money to feel secure?",
            "Why does work feel like my only worth?",
            "Am I in the wrong career?",
            "Why am I constantly stressed about the future?",
            "Should I take that big risk right now?",
        ),
        InsightCategory.PRESSURE to listOf(
            "Why do I have to carry everything by myself?",
            "Why do I get angry when I'm actually just tired?",
            "When did I last genuinely relax?",
            "Who can I talk to without pretending I'm fine?",
        ),
        InsightCategory.INTIMACY to listOf(
            "Does she still find me attractive?",
            "Why do I feel insecure in bed sometimes?",
            "Can I truly be myself with my partner?",
            "When did we stop feeling close?",
        ),
    )

    // ════════════════════════════════════════════════════════════════
    //  FEMALE-SPECIFIC PERSONALIZED QUESTIONS
    // ════════════════════════════════════════════════════════════════
    private val femaleQuestionsByCategory: Map<InsightCategory, List<String>> = mapOf(
        InsightCategory.SELF to listOf(
            "Why do I feel so exhausted all the time?",
            "Am I too much, or am I just asking for the bare minimum?",
            "Why do I always blame myself when things go wrong?",
            "When will it be my turn to be taken care of?",
            "Why do I feel guilty whenever I say no?",
            "Why am I so scared of ending up alone?",
            "Am I losing myself trying to please everyone?",
        ),
        InsightCategory.LOVE to listOf(
            "Does he really love me or am I just convenient?",
            "Why do I always give more than I receive?",
            "Is he hiding something from me?",
            "Why can't I let go of what he did?",
            "Does he miss me when I'm not around?",
            "Will he ever change for me?",
        ),
        InsightCategory.WORK to listOf(
            "Am I burning myself out for nothing?",
            "Why do I doubt myself even when I do well?",
            "Is it time for me to walk away from this job?",
            "Why is everyone else moving ahead faster?",
        ),
        InsightCategory.PRESSURE to listOf(
            "Why do I always feel responsible for everyone's mood?",
            "What if I just stop trying so hard?",
            "Why do small things make me cry lately?",
            "Why does everything feel so overwhelming?",
        ),
        InsightCategory.INTIMACY to listOf(
            "Does he desire me the way he used to?",
            "Why do I feel disconnected during intimacy?",
            "Can I tell him what I really want without feeling awkward?",
            "Do I feel safe enough to completely let go?",
        ),
    )

    /**
     * The topic that best matches the goal chosen in onboarding (a comma-joined list of the
     * options on the focus screen), or [InsightCategory.SELF] when nothing matches. The first
     * matching option wins, because it is the one the user picked first.
     */
    fun categoryForGoal(goal: String): InsightCategory {
        goal.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }.forEach { g ->
            when {
                "love" in g || "relationship" in g || "partner" in g -> return InsightCategory.LOVE
                "work" in g || "career" in g || "ambition" in g || "job" in g -> return InsightCategory.WORK
                "mind" in g || "calm" in g || "stress" in g || "anxi" in g -> return InsightCategory.PRESSURE
                "life path" in g || "purpose" in g -> return InsightCategory.SELF
            }
        }
        return InsightCategory.SELF
    }

    /**
     * Visible categories for the given user. Intimacy is only shown to Pro subscribers.
     */
    fun visibleCategories(isPremium: Boolean): List<InsightCategory> =
        InsightCategory.entries.filter { !it.isPremiumOnly || isPremium }

    /**
     * Returns today's recommended questions — contextual, non-repeating across categories.
     *
     * [dayOfYear] rotates the selection daily. [recentCategories] deprioritises categories
     * the user has been asking about (so they discover new ones).
     */
    fun forToday(
        dayOfYear: Int,
        isPremium: Boolean,
        recentCategories: List<String> = emptyList(),
        count: Int = 6,
        gender: String = "",
    ): List<QuestionCard> {
        val visible = visibleCategories(isPremium)
        val recentSet = recentCategories.map { it.lowercase() }.toSet()
        val sorted = visible.sortedBy { if (it.displayName.lowercase() in recentSet) 1 else 0 }

        val result = mutableListOf<QuestionCard>()
        sorted.forEach { category ->
            val questions = questionsForCategory(category, dayOfYear, gender)
            if (questions.isEmpty()) return@forEach
            val offset = Math.floorMod(dayOfYear * 7 + category.ordinal * 13, questions.size)
            val question = questions[offset]
            result.add(QuestionCard(category = category, question = question))
        }
        return result.take(count)
    }

    /**
     * Returns all questions for a specific category, personalized by gender and shuffled deterministically per day.
     */
    fun questionsForCategory(
        category: InsightCategory,
        dayOfYear: Int,
        gender: String = "",
    ): List<String> {
        val pool = allQuestionsByCategory[category] ?: return emptyList()
        val genderPool = when (gender.trim().lowercase()) {
            "male" -> maleQuestionsByCategory[category].orEmpty()
            "female" -> femaleQuestionsByCategory[category].orEmpty()
            else -> emptyList()
        }
        val random = java.util.Random((dayOfYear * 31L + category.ordinal * 17))
        return if (genderPool.isNotEmpty()) {
            (genderPool.shuffled(random) + pool.shuffled(random)).distinct()
        } else {
            pool.shuffled(random)
        }
    }
}
