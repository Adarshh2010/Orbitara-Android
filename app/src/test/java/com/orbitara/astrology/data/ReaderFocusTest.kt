package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderFocusTest {

    @Test fun topicsAreFoundInTheStoredAnswerEvenWhenALabelHoldsAComma() {
        val stored = "Love & that one person, Money, wealth & security, Work, ambition & next steps"
        assertEquals(listOf(ReaderFocus.Topic.Love, ReaderFocus.Topic.Money, ReaderFocus.Topic.Work), ReaderFocus.topics(stored))
        assertEquals(ReaderFocus.Topic.Love, ReaderFocus.primary(stored))
    }

    @Test fun noAnswerMeansNoTopic() {
        assertNull(ReaderFocus.primary(""))
        assertNull(ReaderFocus.line("", NatalChartData(), null))
    }

    @Test fun theFirstOptionShownLeadsWhateverOrderItWasPickedIn() {
        assertEquals(ReaderFocus.Topic.Path, ReaderFocus.primary("Calming my overactive mind, Figuring out my life path"))
    }

    @Test fun loveReadsTheReadersVenus() {
        val line = ReaderFocus.line(ReaderFocus.Topic.Love, "Scorpio")
        assertEquals("Venus in Scorpio", line.placement)
        assertEquals(PlacementInterpretations.venus("Scorpio").essence, line.lead)
    }

    @Test fun aTopicWithoutACastPlanetHasNoLine() {
        assertNull(ReaderFocus.line("Love & that one person", NatalChartData(), null))
    }

    @Test fun everyHeadlineIsTwoLinesInPlainWords() {
        val banned = listOf("cosmic", "celestial", "universe", "journey", "energy", "sacred", "aura", "unlock")
        for (topic in ReaderFocus.Topic.entries) {
            val headline = ReaderFocus.paywallHeadline(topic)
            assertEquals(2, headline.split('\n').size)
            assertTrue(banned.none { headline.contains(it, ignoreCase = true) })
        }
    }
}
