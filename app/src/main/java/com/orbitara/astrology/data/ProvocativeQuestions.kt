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
        ProvocativeQuestion("What am I ready to outgrow?", QuestionTheme.Self),
        ProvocativeQuestion("Which part of me needs more room?", QuestionTheme.Self, air),
        ProvocativeQuestion("What truth have I been avoiding?", QuestionTheme.Self, water),
        ProvocativeQuestion("Why do I doubt what I already know?", QuestionTheme.Self, air),
        ProvocativeQuestion("Where am I stronger than I realize?", QuestionTheme.Self, fire),
        ProvocativeQuestion("What helps me feel grounded?", QuestionTheme.Self, earth),
        ProvocativeQuestion("What do I need to forgive myself for?", QuestionTheme.Self, water),
        ProvocativeQuestion("What pattern am I repeating?", QuestionTheme.Self),
        ProvocativeQuestion("What deserves my courage now?", QuestionTheme.Self, fire),
        ProvocativeQuestion("Where would patience change things?", QuestionTheme.Self, earth),

        ProvocativeQuestion("What do I actually need in love?", QuestionTheme.Love),
        ProvocativeQuestion("Where do I abandon my own needs?", QuestionTheme.Love, water),
        ProvocativeQuestion("What makes closeness feel difficult?", QuestionTheme.Love, air),
        ProvocativeQuestion("What kind of love supports me?", QuestionTheme.Love, earth),
        ProvocativeQuestion("How do I ask for what I need?", QuestionTheme.Love, air),
        ProvocativeQuestion("What am I learning through relationships?", QuestionTheme.Love),
        ProvocativeQuestion("Where could I soften without shrinking?", QuestionTheme.Love, fire),
        ProvocativeQuestion("What does healthy commitment look like for me?", QuestionTheme.Love, earth),
        ProvocativeQuestion("How can I love without losing myself?", QuestionTheme.Love, water),
        ProvocativeQuestion("What makes me feel truly chosen?", QuestionTheme.Love, fire),

        ProvocativeQuestion("What strength am I underusing?", QuestionTheme.Career),
        ProvocativeQuestion("What work would feel meaningful now?", QuestionTheme.Career, earth),
        ProvocativeQuestion("Where am I playing smaller than I need to?", QuestionTheme.Career, fire),
        ProvocativeQuestion("What is my next useful step?", QuestionTheme.Career, earth),
        ProvocativeQuestion("Which idea deserves my attention?", QuestionTheme.Career, air),
        ProvocativeQuestion("Why does success feel complicated?", QuestionTheme.Career, water),
        ProvocativeQuestion("What kind of leadership suits me?", QuestionTheme.Career, fire),
        ProvocativeQuestion("When is change more supported?", QuestionTheme.Career),
        ProvocativeQuestion("What would sustainable ambition look like?", QuestionTheme.Career, earth),
        ProvocativeQuestion("Where could curiosity take me next?", QuestionTheme.Career, air),

        ProvocativeQuestion("What theme is shaping this season?", QuestionTheme.Future),
        ProvocativeQuestion("What should I prepare for, not fear?", QuestionTheme.Future, earth),
        ProvocativeQuestion("Where is momentum beginning to build?", QuestionTheme.Future, fire),
        ProvocativeQuestion("What deserves my attention this month?", QuestionTheme.Future),
        ProvocativeQuestion("Which choice creates more freedom?", QuestionTheme.Future, air),
        ProvocativeQuestion("What can help me through this period?", QuestionTheme.Future, water),
        ProvocativeQuestion("When should I pause before acting?", QuestionTheme.Future, earth),
        ProvocativeQuestion("What possibility am I not seeing yet?", QuestionTheme.Future, air),
        ProvocativeQuestion("Where can I trust my timing?", QuestionTheme.Future, water),
        ProvocativeQuestion("What is asking me to begin?", QuestionTheme.Future, fire),

        ProvocativeQuestion("What is my relationship with security?", QuestionTheme.Money, earth),
        ProvocativeQuestion("Where does money anxiety come from?", QuestionTheme.Money, water),
        ProvocativeQuestion("What helps me make clearer money choices?", QuestionTheme.Money, air),
        ProvocativeQuestion("Which earning strength should I develop?", QuestionTheme.Money, fire),
        ProvocativeQuestion("How can I plan without feeling restricted?", QuestionTheme.Money),
        ProvocativeQuestion("What does enough look like for me?", QuestionTheme.Money, earth),
        ProvocativeQuestion("Where could I value my work more?", QuestionTheme.Money, fire),
        ProvocativeQuestion("When is planning more supported?", QuestionTheme.Money),
        ProvocativeQuestion("What habit would create more stability?", QuestionTheme.Money, earth),
        ProvocativeQuestion("How can I separate worth from income?", QuestionTheme.Money, water),

        ProvocativeQuestion("What dynamic do we create together?", QuestionTheme.Compatibility),
        ProvocativeQuestion("Where do we misunderstand each other?", QuestionTheme.Compatibility, air),
        ProvocativeQuestion("What helps this bond feel safe?", QuestionTheme.Compatibility, water),
        ProvocativeQuestion("How do we handle conflict differently?", QuestionTheme.Compatibility, fire),
        ProvocativeQuestion("What makes this connection sustainable?", QuestionTheme.Compatibility, earth),
        ProvocativeQuestion("Where do our needs align?", QuestionTheme.Compatibility),
        ProvocativeQuestion("What should we communicate more clearly?", QuestionTheme.Compatibility, air),
        ProvocativeQuestion("What can we learn from each other?", QuestionTheme.Compatibility),
        ProvocativeQuestion("Where does this bond need patience?", QuestionTheme.Compatibility, earth),
        ProvocativeQuestion("How can we stay close and still grow?", QuestionTheme.Compatibility, water),
    )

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
