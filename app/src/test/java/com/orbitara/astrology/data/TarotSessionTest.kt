package com.orbitara.astrology.data

import android.content.SharedPreferences
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito

class TarotSessionTest {
    private val deck = FULL_TAROT_DECK.associateBy(TarotCard::id)
    private val day = LocalDate.of(2026, 11, 21)
    private val reader = TarotManager.Session("reader", 2, day)
    private val values = mutableMapOf<String, String>()
    private var failCommit = false
    private val prefs = Mockito.mock(SharedPreferences::class.java) { args ->
        when (args.method.name) {
            "getString" -> values[args.arguments[0]] ?: args.arguments[1]
            "edit" -> {
                val changes = mutableMapOf<String, String?>()
                Mockito.mock(SharedPreferences.Editor::class.java) { edit ->
                    when (edit.method.name) {
                        "putString", "remove" -> {
                            changes[edit.arguments[0] as String] = edit.arguments.getOrNull(1) as? String
                            edit.mock
                        }
                        "commit", "apply" -> {
                            changes.forEach { (key, value) ->
                                if (value == null) values.remove(key) else values[key] = value
                            }
                            if (edit.method.name == "commit") !failCommit else null
                        }
                        else -> Mockito.RETURNS_DEFAULTS.answer(edit)
                    }
                }
            }
            else -> Mockito.RETURNS_DEFAULTS.answer(args)
        }
    }

    @Test fun dailyCardIsReusedAndBoundToItsReaderAndDay() {
        val store = DailyTarotCards(prefs, deck)
        val card = FULL_TAROT_DECK[0]
        assertFalse(requireNotNull(store.resolve(reader, { true }) { card }).restored)
        val repeat = requireNotNull(DailyTarotCards(prefs, deck).resolve(reader, { true }) { error("second draw") })
        assertEquals(card, repeat.card)
        assertTrue(repeat.restored)
        assertNull(store.saved(reader.copy(owner = "other")))
        assertNull(store.saved(reader.copy(day = day.plusDays(1))))
        val tomorrow = reader.copy(day = day.plusDays(1))
        assertEquals(FULL_TAROT_DECK[1], store.resolve(tomorrow, { true }) { FULL_TAROT_DECK[1] }?.card)
        assertEquals(card, store.saved(reader))
    }

    @Test fun staleAndFailedDrawsAreNotShownAsKept() {
        val store = DailyTarotCards(prefs, deck)
        var active = true
        assertNull(store.resolve(reader, { active }) { active = false; FULL_TAROT_DECK[0] })
        assertNull(store.saved(reader))
        failCommit = true
        assertNull(store.resolve(reader, { true }) { FULL_TAROT_DECK[0] })
        assertNull(store.saved(reader))
        failCommit = false
        assertEquals(FULL_TAROT_DECK[1], store.resolve(reader, { true }) { FULL_TAROT_DECK[1] }?.card)
    }

    @Test fun ownerlessLegacyCardIsNotShownToTheNewSession() {
        values["last_daily_pull_date"] = day.toString()
        values["last_daily_pull_id"] = FULL_TAROT_DECK[0].id
        val store = DailyTarotCards(prefs, deck)
        assertNull(store.saved(reader))
        assertEquals(FULL_TAROT_DECK[1], store.resolve(reader, { true }) { FULL_TAROT_DECK[1] }?.card)
        assertNull(values["last_daily_pull_id"])
    }

    @Test fun spreadRestoresTheQuestionCardsMoonAndRevealsTogether() {
        val reading = TarotSpreadDraft("Should I move?", deck.keys.take(3), "Taurus", revealMask = 5)
        val saved = reading.save(reader.spreadKey)
        assertEquals(reading, TarotSpreadDraft.restore(saved, reader.spreadKey, deck.keys))
        assertNull(TarotSpreadDraft.restore(saved, reader.copy(epoch = 3).spreadKey, deck.keys))
        assertNull(TarotSpreadDraft.restore(reading.copy(cardIDs = List(3) { reading.cardIDs.first() }).save(reader.spreadKey), reader.spreadKey, deck.keys))
    }
}
