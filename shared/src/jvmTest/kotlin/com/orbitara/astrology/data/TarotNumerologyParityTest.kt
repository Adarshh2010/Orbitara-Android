package com.orbitara.astrology.data

import kotlin.test.Test
import kotlin.test.assertEquals
import com.orbitara.astrology.reference.FULL_TAROT_DECK as ANDROID_DECK
import com.orbitara.astrology.reference.NumerologyEngine as AndroidNumerology
import com.orbitara.astrology.reference.TarotReadingsDatabase as AndroidReadings
import com.orbitara.astrology.reference.TarotSynthesis as AndroidSynthesis

/**
 * Tarot and numerology on iOS against the Android app's own copies: all 78 cards, every card's
 * reading in every spread position, the spread synthesis for many three-card draws, and the
 * personal year and day for every birthday across several years.
 */
class TarotNumerologyParityTest {

    @Test
    fun theDeckMatches() {
        assertEquals(78, FULL_TAROT_DECK.size)
        assertEquals(ANDROID_DECK.map { it.toString() }, FULL_TAROT_DECK.map { it.toString() })
    }

    @Test
    fun everyReadingMatches() {
        for (card in FULL_TAROT_DECK) {
            assertEquals(AndroidReadings.getReading(card.id), TarotReadingsDatabase.getReading(card.id), card.id)
            for (position in listOf("past", "present", "future", "Past", "other")) {
                assertEquals(AndroidReadings.getSpreadReading(card.id, position), TarotReadingsDatabase.getSpreadReading(card.id, position), "${card.id} $position")
            }
        }
        assertEquals(AndroidReadings.getReading("nope"), TarotReadingsDatabase.getReading("nope"))
    }

    @Test
    fun spreadsMatch() {
        val questions = listOf(null, "", "Will he text me back?", "Should I take the new job?", "Money this month", "Who am I becoming?", "Which way do I go?")
        val moons = listOf(null, "Libra", "Pisces")
        for (start in 0 until 78 step 5) {
            val shared = listOf(FULL_TAROT_DECK[start], FULL_TAROT_DECK[(start + 23) % 78], FULL_TAROT_DECK[(start + 51) % 78])
            val android = shared.map { card -> ANDROID_DECK.first { it.id == card.id } }
            for (question in questions) for (moon in moons) {
                assertEquals(AndroidSynthesis.synthesize(question, android, moon), TarotSynthesis.synthesize(question, shared, moon), "$start $question $moon")
                assertEquals(AndroidSynthesis.askPrompt(question, android), TarotSynthesis.askPrompt(question, shared), "$start $question")
            }
        }
        assertEquals(AndroidSynthesis.SUGGESTIONS.toString(), TarotSynthesis.SUGGESTIONS.toString())
    }

    @Test
    fun numerologyMatchesForEveryBirthday() {
        for (month in 0..13) for (day in 0..32) {
            for (year in listOf(1999, 2026, 2027, 2040)) {
                assertEquals(AndroidNumerology.personalYear(day, month, year), NumerologyEngine.personalYear(day, month, year), "$day/$month $year")
            }
            for (date in listOf(java.time.LocalDate.of(2026, 10, 21), java.time.LocalDate.of(2027, 2, 28), java.time.LocalDate.of(2028, 12, 31))) {
                assertEquals(
                    AndroidNumerology.personalDay(day, month, date),
                    NumerologyEngine.personalDay(day, month, date.year, date.monthValue, date.dayOfMonth),
                    "$day/$month on $date",
                )
            }
        }
        for (n in -1..12) {
            assertEquals(AndroidNumerology.personalYearMeaning(n), NumerologyEngine.personalYearMeaning(n))
            assertEquals(AndroidNumerology.personalDayMeaning(n), NumerologyEngine.personalDayMeaning(n))
        }
    }
}
