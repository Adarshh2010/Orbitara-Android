package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TarotSynthesisTest {

    private fun card(id: String) = FULL_TAROT_DECK.first { it.id == id }

    @Test
    fun theThreeCardsAreReadTogetherForTheQuestion() {
        val cards = listOf(card("major_16"), card("cups_2"), card("cups_10"))
        val text = TarotSynthesis.synthesize("Where is this relationship going?", cards, "Scorpio")
        assertTrue(text, text.startsWith("Your spread moves from The Tower"))
        assertTrue(text, text.contains("The Tower is the only Major Arcana card here, so the bigger lesson sits in the past."))
        assertTrue(text, text.contains("Two Cups say the answer lives in your feelings"))
        assertTrue(text, text.contains("For your question about love, sit with 10 of Cups"))
        assertTrue(text, text.endsWith("With the Moon in Scorpio today, trust what you feel before what you're told."))

        val majors = TarotSynthesis.synthesize(null, listOf(card("major_0"), card("major_17"), card("major_21")), null)
        assertTrue(majors, majors.contains("All three are Major Arcana"))
        assertTrue(majors, !majors.contains("With the Moon"))
        assertEquals("", TarotSynthesis.synthesize("x", listOf(card("major_0")), null))
    }

    @Test
    fun questionsAreSortedByWhatTheyAreAbout() {
        assertEquals(TarotSynthesis.Topic.LOVE, TarotSynthesis.topicOf("Does he love me?"))
        assertEquals(TarotSynthesis.Topic.WORK, TarotSynthesis.topicOf("What do I need to know about my work right now?"))
        assertEquals(TarotSynthesis.Topic.DECISION, TarotSynthesis.topicOf("Should I stay, or move on?"))
        assertEquals(TarotSynthesis.Topic.MONEY, TarotSynthesis.topicOf("Will my money situation improve?"))
        assertEquals(TarotSynthesis.Topic.SELF, TarotSynthesis.topicOf("What is holding me back?"))
        // "whether" must not read as a question about her.
        assertEquals(TarotSynthesis.Topic.SELF, TarotSynthesis.topicOf("I wonder whether things get easier"))
        val prompt = TarotSynthesis.askPrompt("Should I move abroad?", listOf(card("major_0"), card("wands_3"), card("major_21")))
        assertTrue(prompt, prompt.startsWith("My question was: \"Should I move abroad?\". I drew three tarot cards: The Fool in the past, 3 of Wands in the present, The World in the future."))
    }
}
