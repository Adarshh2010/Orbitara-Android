package com.orbitara.astrology.data

import com.orbitara.astrology.reference.tarotsession.AndroidTarotDraw
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.test.*

@Serializable private data class RestoreCase(val savedDay: String?, val savedId: String?, val today: String, val expected: String?)
@Serializable private data class TarotFixtures(val ids: List<String>, val restores: List<RestoreCase>)
class TarotSessionPolicyTest {
    @Test fun sameDayRestoreNeverRerollsAndInvalidRecordsDoNotBlockTheDeck() {
        val cases = mutableListOf<RestoreCase>()
        for (card in FULL_TAROT_DECK) for (today in listOf("2026-10-26", "2026-10-27")) {
            for (savedDay in listOf(today, "2026-10-25", null)) {
                val expected = if (savedDay == today) card.id else null
                assertEquals(expected, TarotSessionPolicy.restoredCard(savedDay, card.id, today))
                cases += RestoreCase(savedDay, card.id, today, expected)
            }
        }
        for (bad in listOf("", "missing-card", "not a card")) assertNull(TarotSessionPolicy.restoredCard("2026-10-26", bad, "2026-10-26"))
        assertNull(TarotSessionPolicy.restoredCard("invalid", FULL_TAROT_DECK[0].id, "invalid"))
        File("build/tarot-session-fixtures").mkdirs()
        File("build/tarot-session-fixtures/cases.json").writeText(Json { encodeDefaults = true }.encodeToString(TarotFixtures(FULL_TAROT_DECK.map { it.id }, cases)))
    }
    @Test fun actualAndroidShuffleMatchesForEverySupportedDrawSize() {
        for (seed in 0..99) for (count in listOf(1, 3, 78)) {
            val actual = TarotSessionPolicy.draw(count, Random(seed))
            assertEquals(AndroidTarotDraw.drawRandomCards(count, Random(seed)).map { it.id }, actual)
            assertEquals(count, actual.size); assertEquals(count, actual.toSet().size)
            assertTrue(actual.all { id -> FULL_TAROT_DECK.any { it.id == id } })
        }
        assertNull(TarotSessionPolicy.drawIdsJson(0)); assertNull(TarotSessionPolicy.drawIdsJson(79))
        assertEquals(3, Json.decodeFromString<List<String>>(TarotSessionPolicy.drawIdsJson(3)!!).distinct().size)
    }
}
