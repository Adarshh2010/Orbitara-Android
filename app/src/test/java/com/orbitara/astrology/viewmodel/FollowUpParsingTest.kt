package com.orbitara.astrology.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The questions under an answer must survive whatever shape the reading notes ("basis") come
 * back in. They used to be read in one step with the notes, so a note in an unexpected shape
 * (a plain string where an object was expected) threw the follow-ups away with it.
 */
class FollowUpParsingTest {

    private val four = listOf(
        "Will we meet in person after my ex reaches out?",
        "Should I reply if my ex messages me first?",
        "What happens between us in March 2027?",
        "Does this return lead to a final goodbye?",
    )
    private val fu = four.joinToString(",") { "\"$it\"" }

    private fun followUps(meta: String) =
        parseAskResponse("Yes, your ex comes back, but briefly.\n[[ORBITARA_META]]\n$meta").followUps

    @Test fun `well formed metadata`() =
        assertEquals(four, followUps("""{"followUps":[$fu],"basis":{"label":"Rahu in the 7th","personalised":true,"evidence":[{"title":"Rahu","detail":"20° Leo, 7th house"}]}}"""))

    @Test fun `evidence written as plain strings`() =
        assertEquals(four, followUps("""{"followUps":[$fu],"basis":{"label":"Rahu","personalised":true,"evidence":["Rahu in the 7th"]}}"""))

    @Test fun `basis written as a sentence`() =
        assertEquals(four, followUps("""{"followUps":[$fu],"basis":"Rahu in the 7th house"}"""))

    @Test fun `no marker, trailing json`() =
        assertEquals(four, parseAskResponse("Yes, your ex comes back.\n{\"followUps\":[$fu]}").followUps)
}
