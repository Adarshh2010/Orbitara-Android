package com.orbitara.astrology.data

import kotlin.native.ObjCName

/**
 * The questions on Home's "Ask the astrologer" card.
 *
 * Each Home topic has a hand-written set of short, personal questions, plus a few lines
 * written separately for men and women where the wording people actually use differs.
 * All questions route to the same Ask categories as the main question library.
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
        MONEY("Money", "\u25CB", "Career"),
        FUTURE("Future", "\u25B3", "Growth"),
        @ObjCName("you")
        SELF("You", "\u2022", "Growth"),
        FAMILY("Family", "\u25CE", "Family"),
        MIND("Mind", "\u27E1", "Growth"),
        INTIMACY("Intimacy", "\u25C6", "Intimacy", isPremiumOnly = true),
    }

    data class QuestionCard(
        val category: InsightCategory,
        val question: String,
    )

    // Home's finer topics each have their own questions: Money should not read like Career,
    // and Mind should not repeat the You list. Keep each line short enough to scan as a row.
    private val homeQuestionsByCategory = mapOf(
        InsightCategory.LOVE to listOf(
            "Am I missing them, or missing being wanted?",
            "Why do I fall for people who pull away?",
            "Is love closer than I think?",
            "What makes someone fall hard for me?",
            "Why does the spark fade when things get real?",
            "Am I ready to let someone choose me?",
            "Will my next relationship feel different?",
            "Where am I most likely to find love?",
        ),
        InsightCategory.WORK to listOf(
            "Am I staying because I'm scared to start over?",
            "What am I good at but overlooking?",
            "Is my next big break already taking shape?",
            "Will changing jobs change how I feel?",
            "When will my work finally get noticed?",
            "Should I build something with my name on it?",
            "Is this ambition mine, or someone else's?",
            "What would make me excited to work again?",
        ),
        InsightCategory.MONEY to listOf(
            "When will money stop deciding everything for me?",
            "What's keeping me stuck at the same income?",
            "Am I closer to financial freedom than I think?",
            "Could my side project become my main income?",
            "Why is asking for more so hard for me?",
            "What kind of work could pay me better?",
            "When could owning a home feel possible?",
            "How can I feel more secure with money?",
        ),
        InsightCategory.FUTURE to listOf(
            "What if I'm closer than I think?",
            "What's changing before I can see it?",
            "Is this delay sending me somewhere better?",
            "Which part of my life changes next?",
            "Could moving cities change things for me?",
            "What am I outgrowing without realising it?",
            "What would starting over look like for me?",
            "What's worth saying yes to this year?",
        ),
        InsightCategory.SELF to listOf(
            "Who am I when nobody needs me?",
            "What am I pretending not to want?",
            "Am I changing, or finally becoming myself?",
            "Why do I feel behind when I'm trying?",
            "Which part of me deserves more room?",
            "What happens if I stop needing everyone's approval?",
            "What do people notice in me first?",
            "What am I ready to stop apologising for?",
        ),
        InsightCategory.FAMILY to listOf(
            "Can I choose myself without disappointing my family?",
            "Why do I become someone else at home?",
            "Will my family understand the life I want?",
            "How can I stop carrying everyone's expectations?",
            "What could bring me closer to my parents?",
            "Am I keeping the peace or keeping quiet?",
            "When will home feel like my safe place?",
            "What family pattern ends with me?",
        ),
        InsightCategory.MIND to listOf(
            "Why can't I switch off when everything is quiet?",
            "Am I overthinking, or ignoring what I feel?",
            "Why does resting make me feel guilty?",
            "What am I still replaying that needs an ending?",
            "How can I stop expecting things to go wrong?",
            "What would help me trust myself again?",
            "Am I tired, or carrying too much?",
            "What deserves less space in my head?",
        ),
        InsightCategory.INTIMACY to listOf(
            "Why do I pull away when someone gets close?",
            "What makes me feel wanted beyond words?",
            "Am I craving closeness, or just reassurance?",
            "Why is asking for what I want so awkward?",
            "What makes me hard to resist?",
            "How can I feel more comfortable being seen?",
            "What helps me let my guard down?",
            "Why does being vulnerable feel harder than flirting?",
        ),
    )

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
        goal: String = "",
        age: Int? = null,
    ): List<QuestionCard> {
        val visible = visibleCategories(isPremium)
        val recentSet = recentCategories.map { it.lowercase() }.toSet()
        // What they came for leads; then the topics they haven't asked about lately.
        val primary = goal.takeIf { it.isNotBlank() }?.let { categoryForGoal(it) }?.takeIf { it in visible }
        val sorted = listOfNotNull(primary) +
            visible.filter { it != primary }.sortedBy { if (it.displayName.lowercase() in recentSet) 1 else 0 }

        val result = mutableListOf<QuestionCard>()
        sorted.forEach { category ->
            // The age questions for a topic come up first, so they are the ones shown most days.
            val agePool = ageQuestions(category, age)
            val questions = if (agePool.isEmpty()) questionsForCategory(category, dayOfYear, gender)
            else (agePool.shuffledLikeJava(dayOfYear * 13L + category.ordinal).take(1) + questionsForCategory(category, dayOfYear, gender)).distinct()
            if (questions.isEmpty()) return@forEach
            val offset = if (agePool.isNotEmpty() && dayOfYear % 2 == 0) 0
            else (dayOfYear * 7 + category.ordinal * 13).mod(questions.size)
            // Two Home topics can share an Ask door (Money and Work), so never show a question twice.
            val question = (questions.drop(offset) + questions.take(offset))
                .firstOrNull { q -> result.none { it.question == q } } ?: questions[offset]
            result.add(QuestionCard(category = category, question = question))
        }
        return result.take(count)
    }

    /**
     * Questions people of the reader's age actually bring: exams and first jobs before 24,
     * marriage, switching jobs and a first home through the thirties and early forties,
     * children, health and the next chapter after 45.
     */
    internal fun ageQuestions(category: InsightCategory, age: Int?): List<String> {
        if (age == null) return emptyList()
        return when {
            age < 24 -> when (category) {
                InsightCategory.WORK -> listOf("Which career suits my chart best?", "Will I clear my exams this year?", "Should I study abroad?")
                InsightCategory.LOVE -> listOf("When will I meet someone serious?", "Is my crush right for me?")
                InsightCategory.MONEY -> listOf("When will I start earning well?")
                InsightCategory.FAMILY -> listOf("How can I get my parents to understand me?")
                else -> emptyList()
            }
            age < 45 -> when (category) {
                InsightCategory.LOVE -> listOf("When will I get married?", "Is this the right person to marry?")
                InsightCategory.WORK -> listOf("Is this the right time to switch jobs?", "When will I get a promotion?")
                InsightCategory.MONEY -> listOf("When can I buy my own home?", "Is this a good year to invest?")
                InsightCategory.FAMILY -> listOf("When will we have a child?")
                else -> emptyList()
            }
            else -> when (category) {
                InsightCategory.FAMILY -> listOf("How will my children's lives go?", "How can I bring more peace at home?")
                InsightCategory.WORK -> listOf("Is it time to slow down, or start something new?")
                InsightCategory.MONEY -> listOf("Are my savings safe this year?")
                InsightCategory.MIND -> listOf("What should I watch for in my health this year?")
                InsightCategory.SELF -> listOf("What does the next chapter of my life hold?")
                InsightCategory.LOVE -> listOf("How can my marriage feel close again?")
                else -> emptyList()
            }
        }
    }

    /**
     * Returns all questions for a specific category, personalized by gender and shuffled deterministically per day.
     */
    fun questionsForCategory(
        category: InsightCategory,
        dayOfYear: Int,
        gender: String = "",
    ): List<String> {
        val pool = homeQuestionsByCategory.getValue(category)
        val genderPool = when (gender.trim().lowercase()) {
            "male" -> maleQuestionsByCategory[category].orEmpty()
            "female" -> femaleQuestionsByCategory[category].orEmpty()
            else -> emptyList()
        }
        val random = JavaRandom(dayOfYear * 31L + category.ordinal * 17)
        return if (genderPool.isNotEmpty()) {
            (genderPool + pool).distinct().shuffledWith(random)
        } else {
            pool.shuffledWith(random)
        }
    }
}
