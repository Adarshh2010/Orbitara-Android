package com.orbitara.astrology.data

import org.junit.Assert.*
import org.junit.Test

class PalmReadingContextTest {
    private val result = PalmReadingResult(isValidPalm = true, heartLine = "Visible heart reading",
        headLine = "Visible head reading", lifeLine = "Purchased life reading", mounts = "Purchased mounts reading")

    @Test fun freeFollowUpAndSharingCannotRevealPaidChapters() {
        val context = palmFollowUpQuestion(result, false)
        assertTrue(context.contains(result.heartLine))
        assertTrue(context.contains(result.headLine))
        assertFalse(context.contains(result.lifeLine))
        assertFalse(context.contains(result.mounts))
        assertEquals(listOf("heart", "head"), visiblePalmSections(result, false).map { it.first })
    }

    @Test fun purchasedFollowUpKeepsEveryOwnedChapterAndBlankSectionsAreOmitted() {
        val context = palmFollowUpQuestion(result, true)
        assertTrue(context.contains(result.lifeLine))
        assertTrue(context.contains(result.mounts))
        assertEquals(4, visiblePalmSections(result, true).size)
        assertTrue(visiblePalmSections(result.copy(heartLine = "", headLine = ""), false).isEmpty())
    }
}
