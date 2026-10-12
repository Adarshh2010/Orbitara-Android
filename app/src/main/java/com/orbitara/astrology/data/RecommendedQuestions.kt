package com.orbitara.astrology.data

/**
 * The questions on Home's "Ask the astrologer" card.
 *
 * They come from the same hand-written bank as Ask ([AskQuestionBank]), so a question a reader
 * meets on Home is one the astrologer is built to answer well, and the two surfaces never drift
 * into different voices. On top of that bank sit a few lines written separately for men and
 * women, where the wording people actually use differs.
 *
 * The old set was reflective journalling prompts ("When was the last time you danced alone in
 * your kitchen?") sent to an astrologer as if they were questions. People do not open an
 * astrology app to be asked about their creativity; they open it to find out when the job, the
 * house, the ring or the apology is coming. That is what these ask.
 */
object RecommendedQuestions {

    enum class InsightCategory(
        val displayName: String,
        val symbol: String,
        /** The Ask tab a question from this topic is sent to. */
        val askTab: String,
        val isPremiumOnly: Boolean = false,
    ) {
        LOVE("Love", "\u25C7", "Love"),
        WORK("Career", "\u25C8", "Career"),
        MONEY("Money", "\u25CB", "Money"),
        FUTURE("Future", "\u25B3", "Future"),
        SELF("You", "\u2022", "Growth"),
        FAMILY("Family", "\u25CE", "Family"),
        MIND("Mind", "\u27E1", "Health"),
        INTIMACY("Intimacy", "\u25C6", "Intimacy", isPremiumOnly = true),
    }

    data class QuestionCard(
        val category: InsightCategory,
        val question: String,
    )

    private fun bankTopic(category: InsightCategory): AskQuestionBank.Topic = when (category) {
        InsightCategory.LOVE -> AskQuestionBank.Topic.LOVE
        InsightCategory.WORK -> AskQuestionBank.Topic.CAREER
        InsightCategory.MONEY -> AskQuestionBank.Topic.MONEY
        InsightCategory.FUTURE -> AskQuestionBank.Topic.FUTURE
        InsightCategory.SELF -> AskQuestionBank.Topic.GROWTH
        InsightCategory.FAMILY -> AskQuestionBank.Topic.FAMILY
        InsightCategory.MIND -> AskQuestionBank.Topic.HEALTH
        InsightCategory.INTIMACY -> AskQuestionBank.Topic.INTIMACY
    }

    // ════════════════════════════════════════════════════════════════
    //  WRITTEN FOR MEN
    // ════════════════════════════════════════════════════════════════
    private val maleQuestionsByCategory: Map<InsightCategory, List<String>> = mapOf(
        InsightCategory.SELF to listOf(
            "Why do I feel like I'm falling behind everyone?",
            "When will I finally feel settled in life?",
            "Am I wasting my best years?",
            "When will people finally take me seriously?",
        ),
        InsightCategory.LOVE to listOf(
            "Will she come back, or should I move on?",
            "Is she losing interest in me?",
            "When will I meet a woman who actually stays?",
            "Will I marry the girl I'm with now?",
        ),
        InsightCategory.WORK to listOf(
            "When will I start earning what I'm worth?",
            "Should I start my own business this year?",
            "Will I land a better job before this year ends?",
        ),
        InsightCategory.MONEY to listOf(
            "When will I buy my own car?",
            "When will I be able to support my family fully?",
            "When will I buy a house of my own?",
        ),
        InsightCategory.INTIMACY to listOf(
            "Does she still find me attractive?",
            "Why do I feel insecure about my body?",
            "What makes me hard to resist?",
        ),
    )

    // ════════════════════════════════════════════════════════════════
    //  WRITTEN FOR WOMEN
    // ════════════════════════════════════════════════════════════════
    private val femaleQuestionsByCategory: Map<InsightCategory, List<String>> = mapOf(
        InsightCategory.SELF to listOf(
            "When will it finally be my turn?",
            "Why do I always give more than I get back?",
            "Am I too much, or just with the wrong people?",
            "Why do I feel guilty every time I say no?",
        ),
        InsightCategory.LOVE to listOf(
            "Will he come back, or is it really over?",
            "Does he actually love me, or am I convenient?",
            "When will I meet a man who truly shows up?",
            "Will he propose, and when?",
        ),
        InsightCategory.WORK to listOf(
            "Will I get the promotion I've earned?",
            "Should I leave this job this year?",
            "Will my own business work out?",
        ),
        InsightCategory.MONEY to listOf(
            "When will I be financially independent?",
            "When will I buy my own home?",
            "Will money stop being a fight at home?",
        ),
        InsightCategory.INTIMACY to listOf(
            "Does he still desire me like before?",
            "Why do I feel distant when we're close?",
            "How do I ask for what I want without feeling awkward?",
        ),
    )

    /**
     * The topic that best matches the goal chosen in onboarding (a comma-joined list of the
     * options on the focus screen), or [InsightCategory.LOVE] when nothing matches, since love is
     * the question most people open the app with. The first
     * matching option wins, because it is the one the user picked first.
     */
    fun categoryForGoal(goal: String): InsightCategory {
        goal.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }.forEach { g ->
            when {
                "love" in g || "relationship" in g || "partner" in g -> return InsightCategory.LOVE
                "work" in g || "career" in g || "ambition" in g || "job" in g -> return InsightCategory.WORK
                "money" in g || "wealth" in g || "finance" in g -> return InsightCategory.MONEY
                "mind" in g || "calm" in g || "stress" in g || "anxi" in g -> return InsightCategory.MIND
                "family" in g || "home" in g -> return InsightCategory.FAMILY
                "future" in g || "timing" in g -> return InsightCategory.FUTURE
                "life path" in g || "purpose" in g -> return InsightCategory.SELF
            }
        }
        return InsightCategory.LOVE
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
        val pool = AskQuestionBank.questions(bankTopic(category), personName = null)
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
