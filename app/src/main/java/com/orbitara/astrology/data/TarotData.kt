package com.orbitara.astrology.data

import kotlinx.serialization.Serializable

@Serializable
data class TarotCard(
    val id: String,
    val name: String,
    val type: TarotType, // Major or Minor Arcana
    val suit: TarotSuit?, // Wands, Cups, Swords, Pentacles (null for Major)
    val number: Int, // 0-21 for Major, 1-14 for Minor
    val shortMeaning: String,
    val detailedMeaning: String,
    val reverseMeaning: String
)

enum class TarotType { MAJOR, MINOR }
enum class TarotSuit { WANDS, CUPS, SWORDS, PENTACLES }

/**
 * A beautiful, mystical full deck of 78 Tarot cards.
 */
val FULL_TAROT_DECK: List<TarotCard> = buildList {
    // 1. MAJOR ARCANA (22 Cards)
    val majorArcana = listOf(
        Triple("The Fool", "New beginnings, innocence, spontaneity, a free spirit.", "Holding back, recklessness, risk-taking."),
        Triple("The Magician", "Manifestation, resourcefulness, power, inspired action.", "Manipulation, poor planning, untapped talents."),
        Triple("The High Priestess", "Intuition, sacred knowledge, divine feminine, the subconscious mind.", "Secrets, disconnected from intuition, withdrawal and silence."),
        Triple("The Empress", "Femininity, beauty, nature, nurturing, abundance.", "Creative block, dependence on others."),
        Triple("The Emperor", "Authority, establishment, structure, a father figure.", "Domination, excessive control, lack of discipline, inflexibility."),
        Triple("The Hierophant", "Spiritual wisdom, religious beliefs, conformity, tradition, institutions.", "Personal beliefs, freedom, challenging the status quo."),
        Triple("The Lovers", "Love, harmony, relationships, values alignment, choices.", "Self-love, disharmony, imbalance, misalignment of values."),
        Triple("The Chariot", "Control, willpower, success, action, determination.", "Self-discipline, opposition, lack of direction."),
        Triple("Strength", "Strength, courage, persuasion, influence, compassion.", "Inner strength, self-doubt, low energy, raw emotion."),
        Triple("The Hermit", "Soul-searching, introspection, being alone, inner guidance.", "Isolation, loneliness, withdrawal."),
        Triple("Wheel of Fortune", "Good luck, karma, life cycles, destiny, a turning point.", "Bad luck, resistance to change, breaking cycles."),
        Triple("Justice", "Justice, fairness, truth, cause and effect, law.", "Unfairness, lack of accountability, dishonesty."),
        Triple("The Hanged Man", "Pause, surrender, letting go, new perspectives.", "Delays, resistance, stalling, indecision."),
        Triple("Death", "Endings, change, transformation, transition.", "Resistance to change, personal transformation, inner purging."),
        Triple("Temperance", "Balance, moderation, patience, purpose.", "Imbalance, excess, self-healing, re-alignment."),
        Triple("The Devil", "Shadow self, attachment, addiction, restriction, sexuality.", "Releasing limiting beliefs, exploring dark thoughts, detachment."),
        Triple("The Tower", "Sudden change, upheaval, chaos, revelation, awakening.", "Personal transformation, fear of change, averting disaster."),
        Triple("The Star", "Hope, faith, purpose, renewal, spirituality.", "Lack of faith, despair, self-trust, disconnection."),
        Triple("The Moon", "Illusion, fear, anxiety, subconscious, intuition.", "Release of fear, repressed emotion, inner confusion."),
        Triple("The Sun", "Positivity, fun, warmth, success, vitality.", "Inner child, feeling down, overly optimistic."),
        Triple("Judgement", "Judgement, rebirth, inner calling, absolution.", "Self-doubt, inner critic, ignoring the call."),
        Triple("The World", "Completion, integration, accomplishment, travel.", "Seeking personal closure, short-cuts, delays.")
    )

    majorArcana.forEachIndexed { index, data ->
        add(TarotCard(
            id = "major_$index",
            name = data.first,
            type = TarotType.MAJOR,
            suit = null,
            number = index,
            shortMeaning = data.second.split(",").first(),
            detailedMeaning = data.second,
            reverseMeaning = data.third
        ))
    }

    // 2. MINOR ARCANA (56 Cards)
    val suits = listOf(
        Pair(TarotSuit.WANDS, "Wands represent passion, energy, enthusiasm, and sexuality."),
        Pair(TarotSuit.CUPS, "Cups represent emotions, feelings, relationships, and connection."),
        Pair(TarotSuit.SWORDS, "Swords represent logic, communication, truth, and intellect."),
        Pair(TarotSuit.PENTACLES, "Pentacles represent material aspects of life like work, business, trade, and property.")
    )

    val courtNames = listOf("Page", "Knight", "Queen", "King")

    suits.forEach { (suit, suitMeaning) ->
        for (i in 1..14) {
            val name = when (i) {
                1 -> "Ace of ${suit.name.lowercase().replaceFirstChar { it.uppercase() }}"
                11 -> "${courtNames[0]} of ${suit.name.lowercase().replaceFirstChar { it.uppercase() }}"
                12 -> "${courtNames[1]} of ${suit.name.lowercase().replaceFirstChar { it.uppercase() }}"
                13 -> "${courtNames[2]} of ${suit.name.lowercase().replaceFirstChar { it.uppercase() }}"
                14 -> "${courtNames[3]} of ${suit.name.lowercase().replaceFirstChar { it.uppercase() }}"
                else -> "$i of ${suit.name.lowercase().replaceFirstChar { it.uppercase() }}"
            }
            
            add(TarotCard(
                id = "${suit.name.lowercase()}_$i",
                name = name,
                type = TarotType.MINOR,
                suit = suit,
                number = i,
                shortMeaning = "A facet of ${suit.name.lowercase()}",
                detailedMeaning = "$name. $suitMeaning The energy flows in this specific numerical expression.",
                reverseMeaning = "The blocked or internalized energy of $name."
            ))
        }
    }
}
