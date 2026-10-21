package com.orbitara.astrology.data

/**
 * The three cards read together, for the reader's own question.
 *
 * Each card already has its meaning in its place; what a reader actually wants is the sentence
 * that ties them together: where the spread is heading, how heavy it is (Major Arcana carry the
 * big turns of a life, Minor ones the everyday), which suit dominates and so where the answer
 * lives, what that means for the kind of thing they asked about, and how today's Moon colours it.
 * Worked out on the phone from the cards themselves, so it is instant and never a template that
 * ignores what was drawn.
 */
object TarotSynthesis {

    enum class Topic { LOVE, WORK, MONEY, DECISION, SELF }

    /** Ideas for the question step, one per kind of question people bring to three cards. */
    val SUGGESTIONS = listOf(
        "Where is this relationship going?",
        "What do I need to know about my work right now?",
        "Should I stay, or move on?",
        "What is holding me back?",
    )

    internal fun topicOf(question: String?): Topic? {
        val q = " ${question.orEmpty().lowercase()} "
        if (q.isBlank()) return null
        fun has(vararg w: String) = w.any { q.contains(it) }
        return when {
            has("love", "relationship", "partner", "crush", "boyfriend", "girlfriend", "husband", "wife", " ex ", "marri", "shaadi", "pyaar", "pyar", "dating", " him ", " him?", " her ", " her?") -> Topic.LOVE
            has("money", "salary", "loan", "debt", "invest", "paisa", "finance", "rich") -> Topic.MONEY
            has("work", "job", "career", "boss", "office", "business", "interview", "promotion", "naukri", "study", "exam") -> Topic.WORK
            has("should i", " or ", "decide", "decision", "choose", "stay", "move on", "leave", "kya karu", "kya karoon") -> Topic.DECISION
            else -> Topic.SELF
        }
    }

    private fun lower(text: String) = text.trim().trimEnd('.').replaceFirstChar { it.lowercase() }

    private val SUIT_LINE = mapOf(
        TarotSuit.CUPS to "the answer lives in your feelings more than in your plans",
        TarotSuit.WANDS to "the answer lives in what you want and your drive to go after it",
        TarotSuit.SWORDS to "the answer lives in how you are thinking about it: a clear decision matters more than more information",
        TarotSuit.PENTACLES to "the answer lives in practical things: money, work, health and the next concrete step",
    )

    private val SUIT_NAME = mapOf(
        TarotSuit.CUPS to "Cups", TarotSuit.WANDS to "Wands", TarotSuit.SWORDS to "Swords", TarotSuit.PENTACLES to "Pentacles",
    )

    private fun elementOf(sign: String?): String? = when (sign?.trim()?.lowercase()) {
        "aries", "leo", "sagittarius" -> "fire"
        "taurus", "virgo", "capricorn" -> "earth"
        "gemini", "libra", "aquarius" -> "air"
        "cancer", "scorpio", "pisces" -> "water"
        else -> null
    }

    /**
     * The paragraph that closes a three-card spread. [cards] are past, present and future;
     * [moonSign] is where the Moon is today, if known.
     */
    fun synthesize(question: String?, cards: List<TarotCard>, moonSign: String?): String {
        if (cards.size < 3) return ""
        val (past, present, future) = cards
        val out = mutableListOf<String>()

        out += "Your spread moves from ${past.name}, ${lower(past.shortMeaning)}, through ${present.name}, " +
            "${lower(present.shortMeaning)}, towards ${future.name}, ${lower(future.shortMeaning)}."

        val majors = cards.filter { it.type == TarotType.MAJOR }
        out += when (majors.size) {
            0 -> "All three are Minor Arcana: this is about everyday choices, and it is well within your hands."
            1 -> {
                val place = when (majors.first()) { past -> "the past"; present -> "the present"; else -> "the future" }
                "${majors.first().name} is the only Major Arcana card here, so the bigger lesson sits in $place."
            }
            2 -> "Two Major Arcana cards: this is a real turning point, bigger than it may feel from the inside."
            else -> "All three are Major Arcana, which is rare: something important is moving in your life, and it won't be rushed."
        }

        cards.mapNotNull { it.suit }.groupingBy { it }.eachCount().entries
            .firstOrNull { it.value >= 2 }
            ?.let { (suit, count) ->
                val many = if (count == 3) "Three" else "Two"
                out += "$many ${SUIT_NAME.getValue(suit)} say ${SUIT_LINE.getValue(suit)}."
            }

        out += when (topicOf(question)) {
            Topic.LOVE -> "For your question about love, sit with ${future.name}: ${lower(future.howToUseToday.ifBlank { future.shortMeaning })}."
            Topic.WORK -> "For your work, ${present.name} is the card to act on now: ${lower(present.howToUseToday.ifBlank { present.shortMeaning })}."
            Topic.MONEY -> "For money, let ${present.name} guide the next step: ${lower(present.howToUseToday.ifBlank { present.shortMeaning })}."
            Topic.DECISION -> "For your choice, ${future.name} shows where the path you're on is heading; if that isn't where you want to go, the present is the place to change course."
            Topic.SELF, null -> "Take ${future.name} as direction, not fate: ${lower(future.howToUseToday.ifBlank { future.shortMeaning })}."
        }

        out += when (elementOf(moonSign)) {
            "fire" -> "With the Moon in $moonSign today, act while the feeling is fresh."
            "earth" -> "With the Moon in $moonSign today, make it practical: one concrete step."
            "air" -> "With the Moon in $moonSign today, talk it through with someone you trust."
            "water" -> "With the Moon in $moonSign today, trust what you feel before what you're told."
            else -> null
        }?.let { listOf(it) }.orEmpty()

        return out.joinToString(" ")
    }

    /** The question for Ask, so the reading can be taken further against the reader's chart. */
    fun askPrompt(question: String?, cards: List<TarotCard>): String {
        val spread = cards.zip(listOf("past", "present", "future")).joinToString(", ") { (card, place) -> "${card.name} in the $place" }
        val asked = question?.trim()?.takeIf { it.isNotEmpty() }?.let { "My question was: \"$it\". " }.orEmpty()
        return "${asked}I drew three tarot cards: $spread. Read them together for me, against my birth chart and what the planets are doing for me now."
    }
}
