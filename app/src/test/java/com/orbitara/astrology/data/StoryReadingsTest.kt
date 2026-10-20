package com.orbitara.astrology.data

import com.orbitara.astrology.data.match.LoveSigns
import com.orbitara.astrology.data.match.MatchDynamics
import com.orbitara.astrology.data.match.MatchStory
import com.orbitara.astrology.data.readings.NumberStories
import org.junit.Assert.*
import org.junit.Test

class StoryReadingsTest {
    @Test fun allSignPairsKeepTheirScoresAndResolveTheirPronouns() {
        val stories = mutableSetOf<MatchStory.Story>()
        for (a in MatchDynamics.SIGNS) for (b in MatchDynamics.SIGNS) {
            val reading = CompatibilityEngine.read(a, b)
            val story = requireNotNull(MatchStory.build("Alex Morgan", "Sam Rivera", a, b, reading))
            assertEquals(story, MatchStory.build("Alex Morgan", "Sam Rivera", a, b, reading))
            assertEquals("Alex & Sam", story.title)
            assertEquals(8, story.chapters.size)
            assertTrue(story.minutes in 3..20)
            val scores = story.chapters.flatMap { it.blocks }.filterIsInstance<MatchStory.Block.Score>()
            assertEquals(reading.facets.map { it.label to it.score }, scores.map { it.label to it.score })
            val text = story.toString()
            assertFalse("Unresolved token in $a/$b", Regex("\\{(?:they|They|their|Their|them|you|your)\\}").containsMatchIn(text))
            assertFalse(text.contains("null"))
            stories += story
        }
        assertEquals(144, stories.size)
    }

    @Test fun namesAndSignsHaveSafeReadableFallbacks() {
        val reading = CompatibilityEngine.read("Aries", "Libra")
        val story = requireNotNull(MatchStory.build("  Alex\tMorgan ", "  ", " aries ", "LIBRA", reading))
        assertEquals("Alex & Your person", story.title)
        assertEquals("Aries", story.userSign)
        assertNull(MatchStory.build("A", "B", "unknown", "Libra", reading))
        assertNull(MatchStory.firstName("Me"))
        assertNull(MatchStory.firstName("Them"))
        assertEquals("Priya’s", LoveSigns.render("{your}", true, "Priya").replace("'", "’"))
        assertEquals("You love yourself", LoveSigns.render("{They} love {themselves}", true, "Sam"))
        assertEquals("They love themselves", LoveSigns.render("{They} love {themselves}", false, "you"))
    }

    @Test fun everyNumberHasThreeDistinctChaptersIncludingTheDeeperText() {
        for (number in NumberStories.supportedNumbers) {
            val chapters = NumberStories.Kind.entries.map { requireNotNull(NumberStories.chapter(number, it)) }
            assertEquals(3, chapters.map { it.opening }.toSet().size)
            assertEquals(3, chapters.map { it.turningPoint }.toSet().size)
            assertEquals(3, chapters.map { it.practice }.toSet().size)
            assertTrue(chapters.all { it.opening.length > 200 && it.turningPoint.length > 100 })
        }
        assertNull(NumberStories.chapter(0, NumberStories.Kind.LIFE_PATH))
        assertNull(NumberStories.together("Alex", null, 3, 7))
        for (a in NumberStories.supportedNumbers) for (b in NumberStories.supportedNumbers) for (c in NumberStories.supportedNumbers) {
            val text = requireNotNull(NumberStories.together("Alex Morgan", a, b, c))
            assertTrue(text.startsWith("Alex, look"))
            assertFalse(text.contains("null"))
        }
    }

    @Test fun palmAccessIsTheSameRegardlessOfHowAnAreaWasSelected() {
        val areas = listOf("heart", "head", "life", "mounts")
        assertEquals(listOf("heart", "head"), areas.filter { PalmReadingAccess.canRead(it, false) })
        assertTrue(areas.all { PalmReadingAccess.canRead(it, true) })
        assertFalse(PalmReadingAccess.canRead("unknown", true))
    }
}
