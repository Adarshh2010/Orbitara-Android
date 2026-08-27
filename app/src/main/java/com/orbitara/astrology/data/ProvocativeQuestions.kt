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
        ProvocativeQuestion("What part of myself is asking for more space?", QuestionTheme.Self),
        ProvocativeQuestion("What am I ready to leave behind this season?", QuestionTheme.Self, fire),
        ProvocativeQuestion("Where am I being asked to trust myself more?", QuestionTheme.Self, water),
        ProvocativeQuestion("How can I stay grounded under heavy pressure?", QuestionTheme.Self, earth),
        ProvocativeQuestion("What belief about myself is no longer true?", QuestionTheme.Self, air),

        ProvocativeQuestion("Will I find true love or marry soon?", QuestionTheme.Love),
        ProvocativeQuestion("Is my current partner truly loyal and the one?", QuestionTheme.Love, water),
        ProvocativeQuestion("Will someone from my past return to my life?", QuestionTheme.Love, air),
        ProvocativeQuestion("What is secretly blocking my love life?", QuestionTheme.Love, earth),
        ProvocativeQuestion("When will I meet my real soulmate?", QuestionTheme.Love, fire),
        ProvocativeQuestion("What do I actually need in a relationship right now?", QuestionTheme.Love),
        ProvocativeQuestion("How do I communicate what I need without fear?", QuestionTheme.Love, air),
        ProvocativeQuestion("What pattern keeps repeating in my connections?", QuestionTheme.Love, earth),
        ProvocativeQuestion("Where is emotional intimacy asking for courage?", QuestionTheme.Love, fire),
        ProvocativeQuestion("What is my heart preparing for next?", QuestionTheme.Love, water),

        ProvocativeQuestion("Will I get the career success & status I deserve?", QuestionTheme.Career),
        ProvocativeQuestion("Is it the right time to change jobs or start a business?", QuestionTheme.Career, earth),
        ProvocativeQuestion("When will my hard work finally get recognized?", QuestionTheme.Career, fire),
        ProvocativeQuestion("Which career path will bring me the highest income?", QuestionTheme.Career, air),
        ProvocativeQuestion("Who is secretly competing against me at work?", QuestionTheme.Career, water),
        ProvocativeQuestion("What underutilized talent could shift my trajectory?", QuestionTheme.Career),
        ProvocativeQuestion("What is the single most useful move for me right now?", QuestionTheme.Career, fire),
        ProvocativeQuestion("When is professional pivot supported by the sky?", QuestionTheme.Career, earth),
        ProvocativeQuestion("What does sustainable ambition look like for me?", QuestionTheme.Career, air),
        ProvocativeQuestion("Where could my natural curiosity take me next?", QuestionTheme.Career, water),

        ProvocativeQuestion("When will my biggest financial breakthrough happen?", QuestionTheme.Future),
        ProvocativeQuestion("Is a major life or location change coming in 6 months?", QuestionTheme.Future, earth),
        ProvocativeQuestion("Which year will be the golden period of my life?", QuestionTheme.Future, fire),
        ProvocativeQuestion("What sudden opportunity should I prepare for?", QuestionTheme.Future, air),
        ProvocativeQuestion("What destiny shift is unfolding for me right now?", QuestionTheme.Future, water),
        ProvocativeQuestion("What major theme is shaping this season of life?", QuestionTheme.Future),
        ProvocativeQuestion("Where is real momentum beginning to build for me?", QuestionTheme.Future, fire),
        ProvocativeQuestion("Which upcoming month brings the most auspicious timing?", QuestionTheme.Future, earth),
        ProvocativeQuestion("What possibility am I overlooking entirely?", QuestionTheme.Future, air),
        ProvocativeQuestion("What new chapter is asking me to begin?", QuestionTheme.Future, water),

        ProvocativeQuestion("What is blocking my wealth and money flow?", QuestionTheme.Money, earth),
        ProvocativeQuestion("Will I ever achieve true financial freedom?", QuestionTheme.Money, fire),
        ProvocativeQuestion("Is this an auspicious time for big investments?", QuestionTheme.Money, air),
        ProvocativeQuestion("How can I attract unexpected financial luck?", QuestionTheme.Money, water),
        ProvocativeQuestion("Will I buy a house or acquire property soon?", QuestionTheme.Money, earth),
        ProvocativeQuestion("What earning strength should I double down on?", QuestionTheme.Money, fire),
        ProvocativeQuestion("How do I make cleaner financial decisions?", QuestionTheme.Money, air),
        ProvocativeQuestion("What daily habit would create lasting financial peace?", QuestionTheme.Money, earth),
        ProvocativeQuestion("Where can I value my work and time higher?", QuestionTheme.Money),
        ProvocativeQuestion("How do I separate my self-worth from my income?", QuestionTheme.Money, water),

        ProvocativeQuestion("Are we truly destined to be together long-term?", QuestionTheme.Compatibility),
        ProvocativeQuestion("Why do we keep having the same recurring conflicts?", QuestionTheme.Compatibility, fire),
        ProvocativeQuestion("What is my partner hiding or not saying?", QuestionTheme.Compatibility, water),
        ProvocativeQuestion("How compatible are our communication and life goals?", QuestionTheme.Compatibility, air),
        ProvocativeQuestion("Will our families support our relationship/marriage?", QuestionTheme.Compatibility, earth),
        ProvocativeQuestion("What dynamic do we create when we are together?", QuestionTheme.Compatibility),
        ProvocativeQuestion("What helps this connection feel deeply secure?", QuestionTheme.Compatibility, water),
        ProvocativeQuestion("Where do our core values and future plans align?", QuestionTheme.Compatibility, earth),
        ProvocativeQuestion("What lesson are we here to teach each other?", QuestionTheme.Compatibility, fire),
        ProvocativeQuestion("How can we stay close while allowing individual freedom?", QuestionTheme.Compatibility, air),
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
                list.add(QuickQuestionItem("Love & Soulmate", "Heart", pick(lovePool)))
                list.add(QuickQuestionItem("Wealth & Status", "Gem", pick(wealthPool)))
                list.add(QuickQuestionItem("Career Growth", "Pulse", pick(careerPool)))
                list.add(QuickQuestionItem("Destiny Timing", "Star", pick(destinyPool)))
            }
            coreFocus.contains("career") || coreFocus.contains("work") || profStatus.contains("employed") || profStatus.contains("business") -> {
                list.add(QuickQuestionItem("Career & Status", "Pulse", pick(careerPool)))
                list.add(QuickQuestionItem("Wealth Breakthrough", "Gem", pick(wealthPool)))
                list.add(QuickQuestionItem("Love & Marriage", "Heart", pick(lovePool)))
                list.add(QuickQuestionItem("Cosmic Destiny", "Star", pick(destinyPool)))
            }
            coreFocus.contains("money") || coreFocus.contains("wealth") || coreFocus.contains("finance") -> {
                list.add(QuickQuestionItem("Financial Breakthrough", "Gem", pick(wealthPool)))
                list.add(QuickQuestionItem("Career Trajectory", "Pulse", pick(careerPool)))
                list.add(QuickQuestionItem("Destiny & Timing", "Star", pick(destinyPool)))
                list.add(QuickQuestionItem("Love & Partner", "Heart", pick(lovePool)))
            }
            else -> {
                list.add(QuickQuestionItem("Destiny Timing", "Star", pick(destinyPool)))
                list.add(QuickQuestionItem("Love & Partner", "Heart", pick(lovePool)))
                list.add(QuickQuestionItem("Career & Status", "Pulse", pick(careerPool)))
                list.add(QuickQuestionItem("Wealth Flow", "Gem", pick(wealthPool)))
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
