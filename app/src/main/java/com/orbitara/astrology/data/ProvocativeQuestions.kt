package com.orbitara.astrology.data

/**
 * A prompt shown before a reader starts an Ask conversation.
 *
 * These are deliberately written as reflective questions, not predictions or diagnoses. The
 * theme is kept out of the UI and is used only to route the eventual question through the most
 * relevant prompt context.
 */
data class ProvocativeQuestion(
    val text: String,
    val theme: QuestionTheme,
    val elementAffinity: Set<String> = emptySet(),
)

enum class QuestionTheme(val category: String) {
    Self("Self"),
    Love("Love"),
    Career("Career"),
    Future("Future"),
    Money("Money"),
    Compatibility("Compatibility"),
}

/** Handwritten, deterministic prompts for Ask's empty state. */
object ProvocativeQuestions {
    private val water = setOf("Water")
    private val fire = setOf("Fire")
    private val earth = setOf("Earth")
    private val air = setOf("Air")

    val all: List<ProvocativeQuestion> = listOf(
        ProvocativeQuestion("When will this difficult phase finally end?", QuestionTheme.Self),
        ProvocativeQuestion("What is secretly holding me back from greatness?", QuestionTheme.Self, air),
        ProvocativeQuestion("What hidden strength have I not unlocked yet?", QuestionTheme.Self, fire),
        ProvocativeQuestion("How do I protect my energy from negative people?", QuestionTheme.Self, water),
        ProvocativeQuestion("What major karmic lesson am I completing right now?", QuestionTheme.Self, earth),

        ProvocativeQuestion("Will I find true love or marry soon?", QuestionTheme.Love),
        ProvocativeQuestion("Is my current partner truly loyal and the one?", QuestionTheme.Love, water),
        ProvocativeQuestion("Will someone from my past return to my life?", QuestionTheme.Love, air),
        ProvocativeQuestion("What is secretly blocking my love life?", QuestionTheme.Love, earth),
        ProvocativeQuestion("When will I meet my real soulmate?", QuestionTheme.Love, fire),

        ProvocativeQuestion("Will I get the career success & status I deserve?", QuestionTheme.Career),
        ProvocativeQuestion("Is it the right time to change jobs or start a business?", QuestionTheme.Career, earth),
        ProvocativeQuestion("When will my hard work finally get recognized?", QuestionTheme.Career, fire),
        ProvocativeQuestion("Which career path will bring me the highest income?", QuestionTheme.Career, air),
        ProvocativeQuestion("Who is secretly competing against me at work?", QuestionTheme.Career, water),

        ProvocativeQuestion("When will my biggest financial breakthrough happen?", QuestionTheme.Future),
        ProvocativeQuestion("Is a major life or location change coming in 6 months?", QuestionTheme.Future, earth),
        ProvocativeQuestion("Which year will be the golden period of my life?", QuestionTheme.Future, fire),
        ProvocativeQuestion("What sudden opportunity should I prepare for?", QuestionTheme.Future, air),
        ProvocativeQuestion("What destiny shift is unfolding for me right now?", QuestionTheme.Future, water),

        ProvocativeQuestion("What is blocking my wealth and money flow?", QuestionTheme.Money, earth),
        ProvocativeQuestion("Will I ever achieve true financial freedom?", QuestionTheme.Money, fire),
        ProvocativeQuestion("Is this an auspicious time for big investments?", QuestionTheme.Money, air),
        ProvocativeQuestion("How can I attract unexpected financial luck?", QuestionTheme.Money, water),
        ProvocativeQuestion("Will I buy a house or acquire property soon?", QuestionTheme.Money, earth),

        ProvocativeQuestion("Are we truly destined to be together long-term?", QuestionTheme.Compatibility),
        ProvocativeQuestion("Why do we keep having the same recurring conflicts?", QuestionTheme.Compatibility, fire),
        ProvocativeQuestion("What is my partner hiding or not saying?", QuestionTheme.Compatibility, water),
        ProvocativeQuestion("How compatible are our communication and life goals?", QuestionTheme.Compatibility, air),
        ProvocativeQuestion("Will our families support our relationship/marriage?", QuestionTheme.Compatibility, earth),
    )

    data class QuickQuestionItem(
        val category: String,
        val icon: String,
        val question: String,
    )

    /**
     * Highly clickable quick questions refreshed every 4 hours, personalized to user profile & focus.
     */
    fun get4HourQuickQuestions(
        userProfile: UserProfile,
        timeBlock: Long = System.currentTimeMillis() / (4 * 3600 * 1000L),
    ): List<QuickQuestionItem> {
        val signName = userProfile.zodiacSign?.name ?: "Seeker"
        val coreFocus = userProfile.coreFocus.lowercase()
        val profStatus = userProfile.professionalStatus.lowercase()

        val seed = (timeBlock * 31 + userProfile.name.hashCode() + userProfile.birthDay).toInt()
        val random = java.util.Random(seed.toLong())

        val lovePool = listOf(
            "Will I find true love or marry soon?",
            "Is my current partner truly the one?",
            "When will my relationship reach the next level?",
            "What is secretly blocking love from finding me?",
            "Will someone special enter my life this season?"
        )

        val careerPool = listOf(
            "Will I get the career status & raise I deserve?",
            "Should I switch jobs or start a new venture now?",
            "When will my professional breakthrough happen?",
            "What hidden career advantage do my placements give me?",
            "Is a major promotion or leadership role coming?"
        )

        val wealthPool = listOf(
            "When will my biggest financial breakthrough happen?",
            "What is secretly blocking my money flow?",
            "Is a sudden wealth opportunity approaching?",
            "How can I maximize my financial luck this month?",
            "Will my investments and income multiply soon?"
        )

        val destinyPool = listOf(
            "When will this difficult struggle finally end?",
            "What major destiny shift is approaching for me?",
            "Which upcoming month is my most auspicious?",
            "What karmic cycle am I closing right now?",
            "What does the universe urgently want me to know?"
        )

        fun pick(list: List<String>): String = list[Math.abs(random.nextInt()) % list.size]

        val list = mutableListOf<QuickQuestionItem>()

        // Prioritize user's core focus as first card
        when {
            coreFocus.contains("love") || coreFocus.contains("relation") -> {
                list.add(QuickQuestionItem("Love & Soulmate", "❤️", pick(lovePool)))
                list.add(QuickQuestionItem("Wealth & Status", "💎", pick(wealthPool)))
                list.add(QuickQuestionItem("Career Growth", "⚡", pick(careerPool)))
                list.add(QuickQuestionItem("Destiny Timing", "✨", pick(destinyPool)))
            }
            coreFocus.contains("career") || coreFocus.contains("work") || profStatus.contains("employed") || profStatus.contains("business") -> {
                list.add(QuickQuestionItem("Career & Status", "⚡", pick(careerPool)))
                list.add(QuickQuestionItem("Wealth Breakthrough", "💎", pick(wealthPool)))
                list.add(QuickQuestionItem("Love & Marriage", "❤️", pick(lovePool)))
                list.add(QuickQuestionItem("Cosmic Destiny", "✨", pick(destinyPool)))
            }
            coreFocus.contains("money") || coreFocus.contains("wealth") || coreFocus.contains("finance") -> {
                list.add(QuickQuestionItem("Financial Breakthrough", "💎", pick(wealthPool)))
                list.add(QuickQuestionItem("Career Trajectory", "⚡", pick(careerPool)))
                list.add(QuickQuestionItem("Destiny & Timing", "✨", pick(destinyPool)))
                list.add(QuickQuestionItem("Love & Partner", "❤️", pick(lovePool)))
            }
            else -> {
                list.add(QuickQuestionItem("Destiny Timing", "✨", pick(destinyPool)))
                list.add(QuickQuestionItem("Love & Partner", "❤️", pick(lovePool)))
                list.add(QuickQuestionItem("Career & Status", "⚡", pick(careerPool)))
                list.add(QuickQuestionItem("Wealth Flow", "💎", pick(wealthPool)))
            }
        }

        return list
    }

    private val spanish = listOf(
        ProvocativeQuestion("¿Qué estoy listo para dejar atrás?", QuestionTheme.Self),
        ProvocativeQuestion("¿Qué parte de mí necesita más espacio?", QuestionTheme.Self),
        ProvocativeQuestion("¿Qué necesito realmente en el amor?", QuestionTheme.Love),
        ProvocativeQuestion("¿Cómo puedo pedir lo que necesito?", QuestionTheme.Love),
        ProvocativeQuestion("¿Qué fortaleza estoy usando poco?", QuestionTheme.Career),
        ProvocativeQuestion("¿Cuál es mi siguiente paso útil?", QuestionTheme.Career),
        ProvocativeQuestion("¿Qué tema está marcando esta etapa?", QuestionTheme.Future),
        ProvocativeQuestion("¿Qué merece mi atención este mes?", QuestionTheme.Future),
        ProvocativeQuestion("¿Cómo me relaciono con la seguridad?", QuestionTheme.Money),
        ProvocativeQuestion("¿Qué hábito me daría más estabilidad?", QuestionTheme.Money),
        ProvocativeQuestion("¿Qué dinámica creamos juntos?", QuestionTheme.Compatibility),
        ProvocativeQuestion("¿Dónde nos entendemos mal?", QuestionTheme.Compatibility),
    )

    private val hindi = listOf(
        ProvocativeQuestion("मैं किस बात से आगे बढ़ने के लिए तैयार हूँ?", QuestionTheme.Self),
        ProvocativeQuestion("मेरे किस हिस्से को अधिक जगह चाहिए?", QuestionTheme.Self),
        ProvocativeQuestion("मुझे प्रेम में सच में क्या चाहिए?", QuestionTheme.Love),
        ProvocativeQuestion("मैं अपनी ज़रूरत साफ़ कैसे कहूँ?", QuestionTheme.Love),
        ProvocativeQuestion("मैं अपनी किस ताकत का कम उपयोग कर रहा हूँ?", QuestionTheme.Career),
        ProvocativeQuestion("मेरा अगला उपयोगी कदम क्या है?", QuestionTheme.Career),
        ProvocativeQuestion("इस समय कौन-सा विषय मेरे जीवन को दिशा दे रहा है?", QuestionTheme.Future),
        ProvocativeQuestion("इस महीने किस बात पर ध्यान देना चाहिए?", QuestionTheme.Future),
        ProvocativeQuestion("सुरक्षा के साथ मेरा रिश्ता कैसा है?", QuestionTheme.Money),
        ProvocativeQuestion("कौन-सी आदत मुझे अधिक स्थिरता देगी?", QuestionTheme.Money),
        ProvocativeQuestion("हम दोनों मिलकर कैसा संबंध बनाते हैं?", QuestionTheme.Compatibility),
        ProvocativeQuestion("हम एक-दूसरे को कहाँ गलत समझते हैं?", QuestionTheme.Compatibility),
    )

    /**
     * A stable daily selection with a light elemental bias.
     *
     * Element changes ordering only. It never changes the meaning of a question or pretends a
     * Sun sign reveals the reader's current emotional state. The same inputs produce the same
     * list, so recomposition and process recreation cannot make the prompts jump around.
     */
    fun forDay(
        element: String?,
        dayOfYear: Int,
        count: Int = 6,
        language: String = "English",
    ): List<ProvocativeQuestion> {
        if (count <= 0) return emptyList()
        val source = when (language.trim().lowercase()) {
            "spanish", "español", "espanol" -> spanish
            "hindi", "हिन्दी", "हिंदी" -> hindi
            else -> all
        }
        val normalizedElement = element?.trim()?.replaceFirstChar { it.uppercase() }
        val preferred = source.filter { normalizedElement != null && normalizedElement in it.elementAffinity }
        val universal = source.filter { it.elementAffinity.isEmpty() }
        val remaining = source.filterNot { it in preferred || it in universal }
        val pool = (preferred + universal + remaining).distinctBy { it.text }
        if (pool.isEmpty()) return emptyList()

        val offset = Math.floorMod(dayOfYear * 7 + (normalizedElement?.hashCode() ?: 0), pool.size)
        val rotated = pool.drop(offset) + pool.take(offset)

        // Prefer different conversational doors over six variations of one topic.
        val selected = mutableListOf<ProvocativeQuestion>()
        QuestionTheme.entries.forEach { theme ->
            rotated.firstOrNull { it.theme == theme }?.let(selected::add)
        }
        if (selected.size < count) {
            selected += rotated.filterNot { it in selected }.take(count - selected.size)
        }
        return selected.take(count)
    }
}
