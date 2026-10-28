package com.orbitara.astrology.data

import kotlinx.datetime.LocalDate
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.random.Random

/** The active Android daily-pull contract: restore today, otherwise draw without replacement. */
object TarotSessionPolicy {
    private val ids = FULL_TAROT_DECK.map { it.id }.toSet()
    fun restoredCard(savedDay: String?, savedId: String?, today: String): String? {
        if (savedDay != today || runCatching { LocalDate.parse(today) }.isFailure) return null
        return savedId?.takeIf { it in ids }
    }
    internal fun draw(count: Int, random: Random): List<String> {
        require(count in 1..FULL_TAROT_DECK.size)
        return FULL_TAROT_DECK.shuffled(random).take(count).map { it.id }
    }
    fun drawIdsJson(count: Int): String? = runCatching { Json.encodeToString(draw(count, Random.Default)) }.getOrNull()
}
