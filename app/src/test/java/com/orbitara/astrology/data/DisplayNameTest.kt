package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Tests for display-name handling.
 *
 * These cover a bug found by looking at the running app rather than at the build: the profile
 * name was persisted exactly as typed, so "Adarsh  upadhyay" — with two spaces — was rendered
 * verbatim in the Ask greeting and the Profile header, and it also cost the avatar an initial,
 * because splitting on a single space yields an empty second part whose `firstOrNull()` is null.
 */
class DisplayNameTest {

    @Test
    fun collapsesTheDoubleSpaceThatShippedToEveryGreeting() {
        assertEquals("Adarsh upadhyay", normalizeDisplayName("Adarsh  upadhyay"))
    }

    @Test
    fun trimsEnds() {
        assertEquals("Adarsh", normalizeDisplayName("  Adarsh "))
    }

    @Test
    fun collapsesTabsAndNewlinesTooNotJustSpaces() {
        // Paste from a contact card or a notes app brings these in, and they break the same
        // split the double space broke.
        assertEquals("Adarsh upadhyay", normalizeDisplayName("Adarsh\t\nupadhyay"))
    }

    @Test
    fun leavesAlreadyCleanNamesUntouched() {
        assertEquals("Adarsh upadhyay", normalizeDisplayName("Adarsh upadhyay"))
    }

    @Test
    fun preservesInternalPunctuationAndCase() {
        // Normalising whitespace must not turn into "tidying" a name. How someone capitalises
        // or hyphenates their own name is not ours to correct.
        assertEquals("Jean-Luc d'Arc", normalizeDisplayName("Jean-Luc   d'Arc"))
    }

    @Test
    fun initials_takeTwoLettersDespiteMessySpacing() {
        // The regression the avatar actually showed: "A" instead of "AU".
        assertEquals("AU", initialsFor("Adarsh  upadhyay"))
    }

    @Test
    fun initials_uppercaseEvenWhenTypedLowercase() {
        assertEquals("AU", initialsFor("adarsh upadhyay"))
    }

    @Test
    fun initials_useOnlyTheFirstTwoParts() {
        assertEquals("RK", initialsFor("Ram Kumar Sharma"))
    }

    @Test
    fun initials_singleWordNameGivesOneLetter() {
        assertEquals("A", initialsFor("Adarsh"))
    }

    @Test
    fun initials_fallBackRatherThanRenderingAnEmptyAvatar() {
        assertEquals("?", initialsFor(""))
        assertEquals("?", initialsFor("   "))
    }
}
