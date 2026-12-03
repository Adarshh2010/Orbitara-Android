package com.orbitara.astrology.data

import kotlin.native.ObjCName

/**
 * The questions on Home's "Ask the astrologer" card.
 *
 * Each Home topic has a hand-written set of short, personal questions, plus a few lines
 * written separately for men and women where the wording people actually use differs.
 * All questions route to the same Ask categories as the main question library.
 *
 * The old sets were reflective journalling prompts ("When was the last time you danced alone in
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
        FRIENDS("Friends", "\u25C9", "Family"),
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
            "Will I meet someone new this year?",
            "Should I text first, or wait?",
            "Why do I attract people who aren't ready?",
            "Is the person I'm talking to serious?",
            "Will dating apps actually work for me?",
            "When will I get married?",
            "Will I get over this heartbreak soon?",
            "Is my new connection a rebound or real?",
        ),
        InsightCategory.WORK to listOf(
            "Should I ask for a raise this month?",
            "Will I hear back from that interview?",
            "Should I quit before I have an offer?",
            "Will my boss notice my work this year?",
            "Is freelancing right for me?",
            "When will my career finally take off?",
            "Should I go back to studying?",
            "Is a job switch good for me now?",
        ),
        InsightCategory.MONEY to listOf(
            "When will I clear my debt?",
            "Is this a good month for a big purchase?",
            "Will my side hustle make real money?",
            "Should I invest now or wait?",
            "When can I afford my own place?",
            "Why does my money vanish every month?",
            "Will a bonus or raise come this year?",
            "Should I lend money to a friend?",
        ),
        InsightCategory.FUTURE to listOf(
            "Will I move to a new city?",
            "What's the biggest change coming this year?",
            "Will I live abroad one day?",
            "Will next year be better than this one?",
            "When will life finally feel settled?",
            "Is today a good day to start something?",
            "What good news is on its way?",
            "Which month this year is my best?",
        ),
        InsightCategory.SELF to listOf(
            "What do people notice first about me?",
            "Why do I put off what matters most?",
            "What's my hidden talent?",
            "Why do I get bored so quickly?",
            "What's my biggest strength right now?",
            "Why do I care so much what people think?",
            "Which habit should I drop this month?",
            "What's my lucky colour this week?",
        ),
        InsightCategory.FAMILY to listOf(
            "Will my parents agree to my choice?",
            "Should I move out this year?",
            "Why do my sibling and I clash?",
            "Will the tension in my home settle soon?",
            "How do I tell my family big news?",
            "Will I buy a home for my parents?",
            "When is a good year to start a family?",
            "Should I call the relative I've avoided?",
        ),
        InsightCategory.FRIENDS to emptyList(),
        InsightCategory.MIND to listOf(
            "Why is my mind so busy at night?",
            "Why do small things annoy me lately?",
            "When does this tired phase end?",
            "Why do I overthink every message?",
            "What calms me down fastest?",
            "Is it burnout, or am I just bored?",
            "Why do Mondays hit me so hard?",
            "What should I stop worrying about?",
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

    // Hinglish editions of the Home topics, for readers whose Ask language is Hinglish: the
    // questions Indian readers actually type, in the way they type them. Intimacy stays English.
    private val hinglishHomeQuestions = mapOf(
        InsightCategory.LOVE to listOf(
            "Kya is saal koi naya milega?",
            "Pehle message karun ya wait karun?",
            "Meri shaadi kab hogi?",
            "Love marriage hogi ya arranged?",
            "Yeh breakup ka dard kab jaayega?",
            "Jisse baat ho rahi hai, woh serious hai?",
            "Mujhe hamesha galat log hi kyun milte hain?",
            "Kya mera pyaar wapas aayega?",
        ),
        InsightCategory.WORK to listOf(
            "Nayi job kab milegi?",
            "Is saal promotion hoga ya nahi?",
            "Job chhodun ya abhi ruk jaun?",
            "Sarkari naukri lagegi kya?",
            "Interview ka result accha aayega?",
            "Apna business shuru karun kya?",
            "Boss mere kaam se khush hai?",
            "Salary kab badhegi?",
        ),
        InsightCategory.MONEY to listOf(
            "Paisa haath mein kyun nahi rukta?",
            "Loan kab tak chuk jaayega?",
            "Abhi invest karun ya ruk jaun?",
            "Apna ghar kab tak hoga?",
            "Is mahine bada kharcha karna theek hai?",
            "Side income se paisa banega?",
            "Dost ko udhaar dena sahi rahega?",
            "Is saal bonus milega?",
        ),
        InsightCategory.FUTURE to listOf(
            "Videsh jaane ka yog hai kya?",
            "Is saal sabse bada badlaav kya hoga?",
            "Agla saal isse accha hoga?",
            "Life kab settle hogi?",
            "Is saal ka mera best mahina kaunsa hai?",
            "Koi achhi khabar aane wali hai?",
            "Naye sheher mein shift hona sahi rahega?",
            "Aaj naya kaam shuru karna theek hai?",
        ),
        InsightCategory.SELF to listOf(
            "Log mujhme sabse pehle kya notice karte hain?",
            "Mera chhupa hua talent kya hai?",
            "Is hafte ka mera lucky colour kya hai?",
            "Mujhe itni overthinking kyun hoti hai?",
            "Mujhe jaldi bore kyun ho jaata hai?",
            "Meri sabse badi taakat kya hai?",
            "Log kya sochenge, yeh dar kyun hai?",
            "Kaunsi aadat is mahine chhodni chahiye?",
        ),
        InsightCategory.FAMILY to listOf(
            "Ghar wale meri pasand maanenge?",
            "Is saal ghar se alag rehna theek hai?",
            "Bhai behen se itni ladai kyun hoti hai?",
            "Ghar ka tension kab khatam hoga?",
            "Family ko badi baat kaise bataun?",
            "Parents ke liye apna ghar kab hoga?",
            "Baby plan karne ka sahi saal kaunsa hai?",
            "Rishtedaaron se rishta kab sudhrega?",
        ),
        InsightCategory.MIND to listOf(
            "Raat ko dimaag shant kyun nahi hota?",
            "Chhoti baaton pe gussa kyun aata hai?",
            "Yeh thakaan wala phase kab jaayega?",
            "Har message pe overthinking kyun hoti hai?",
            "Mann shant karne ka sabse accha tareeka?",
            "Yeh burnout hai ya bas boredom?",
            "Monday itna bhaari kyun lagta hai?",
            "Kis baat ki chinta chhod deni chahiye?",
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
        language: String = "English",
        lifeScore: Int = -1,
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
            val hinglish = language.equals("Hinglish", ignoreCase = true)
            val agePool = if (hinglish) emptyList() else ageQuestions(category, age).unasked()
            val everything = if (hinglish) hinglishHomeQuestions[category]?.let { questionsInOrder(it, category, dayOfYear) } ?: questionsForCategory(category, dayOfYear, gender)
            else if (agePool.isEmpty()) questionsForCategory(category, dayOfYear, gender)
            else (agePool.shuffledLikeJava(dayOfYear * 13L + category.ordinal).take(1) + questionsForCategory(category, dayOfYear, gender)).distinct()
            val questions = everything.unasked()
            if (questions.isEmpty()) return@forEach
            val offset = if (agePool.isNotEmpty() && dayOfYear % 2 == 0) 0
            else (dayOfYear * 7 + category.ordinal * 13).mod(questions.size)
            // Two Home topics can share an Ask door (Money and Work), so never show a question twice.
            val question = (questions.drop(offset) + questions.take(offset))
                .firstOrNull { q -> result.none { it.question == q } } ?: questions[offset]
            result.add(QuestionCard(category = category, question = question))
        }
        // Where their life is right now leads: one question for that, in the Mind topic when the
        // stretch is hard and in Future otherwise, replacing that topic's usual card.
        val life = lifeQuestions(lifeScore, language.equals("Hinglish", ignoreCase = true)).unasked()
        if (life.isNotEmpty()) {
            val lifeCategory = if (lifeScore <= 3) InsightCategory.MIND else InsightCategory.FUTURE
            val pick = life[dayOfYear.mod(life.size)]
            result.removeAll { it.category == lifeCategory }
            result.add(0, QuestionCard(category = lifeCategory, question = pick))
        }
        return result.take(count)
    }
    /** Drops what was asked, strictly: a Home topic with nothing new left simply steps aside. */
    private fun List<String>.unasked(): List<String> =
        AskedQuestions.keys.let { asked -> if (asked.isEmpty()) this else filter { AskedQuestions.keyOf(it) !in asked } }

    /**
     * Questions for where the reader said their life is (onboarding's 0 to 10 rating): a hard
     * stretch asks when it lifts and who to lean on, the middle asks about change and direction,
     * a good stretch asks how to keep it and what to aim for next. Empty when it was not given.
     */
    internal fun lifeQuestions(lifeScore: Int, hinglish: Boolean = false): List<String> = when (lifeScore) {
        in 0..3 -> if (hinglish) listOf("Yeh mushkil daur kab khatam hoga?", "Abhi sach mein kaun mere saath hai?", "Is hafte ko aasaan kya banayega?", "Cheezein kab mere favour mein aayengi?") else listOf("When does this heavy phase finally end?", "Who can I really count on right now?", "What would make this week easier?", "When will things start going my way?")
        in 4..6 -> if (hinglish) listOf("Kya ab bada badlaav karne ka waqt hai?", "Mera asli raasta kaunsa hai?", "Mujhe chupke se kya rok raha hai?", "Kaunsa mahina mera turning point hai?") else listOf("Is it time for a real change?", "Which direction is actually mine?", "What's quietly holding me back?", "Which month brings the turn I need?")
        in 7..10 -> if (hinglish) listOf("Yeh accha daur kaise bana rahe?", "Mera agla bada kadam kya hai?", "Is saal kya naya shuru karun?", "Kahan aur bada sochna chahiye?") else listOf("How do I keep this good run going?", "What's my next big move?", "What could I start this year?", "Where should I aim higher?")
        else -> emptyList()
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
        val pool = homeQuestionsByCategory.getValue(category) + libraryFor(category)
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

    /** The big library's questions for a Home topic, on top of its own list. */
    private fun libraryFor(category: InsightCategory): List<String> = with(QuestionLibrary) {
        when (category) {
            InsightCategory.LOVE -> listOf(meeting, dating, heart, marriage)
            InsightCategory.WORK -> listOf(job, business, study)
            InsightCategory.MONEY -> listOf(money)
            InsightCategory.FUTURE -> listOf(next)
            InsightCategory.SELF -> listOf(you)
            InsightCategory.FAMILY -> listOf(family, home)
            InsightCategory.FRIENDS -> listOf(friends)
            InsightCategory.MIND -> listOf(mind)
            InsightCategory.INTIMACY -> emptyList()
        }.flatMap { it.questions }
    }

    private fun questionsInOrder(pool: List<String>, category: InsightCategory, dayOfYear: Int): List<String> =
        pool.shuffledWith(JavaRandom(dayOfYear * 31L + category.ordinal * 17))
}
