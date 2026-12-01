package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** The Ask language a reader starts with, by region (owner, Nov 2026). */
class AskLanguageDefaultTest {
    @Test fun eachRegionStartsInItsOwnLanguage() {
        assertEquals("English", AskLanguageDefault.forRegion("IN", "en"))
        assertEquals("English", AskLanguageDefault.forRegion("in", "hi"))
        assertEquals("English", AskLanguageDefault.forRegion("IN", "fr"))
        assertEquals("French", AskLanguageDefault.forRegion("FR", "en"))
        assertEquals("Spanish", AskLanguageDefault.forRegion("ES", "en"))
        assertEquals("Spanish", AskLanguageDefault.forRegion("mx", null))
        assertEquals("German", AskLanguageDefault.forRegion("DE", "en"))
        assertEquals("Portuguese", AskLanguageDefault.forRegion("BR", "en"))
        // Several languages in the country: the phone's language decides.
        assertEquals("French", AskLanguageDefault.forRegion("BE", "fr"))
        assertEquals("German", AskLanguageDefault.forRegion("CH", "de"))
        assertEquals("English", AskLanguageDefault.forRegion("CA", "en"))
        // Everyone else: English.
        assertEquals("English", AskLanguageDefault.forRegion("US", "en"))
        assertEquals("English", AskLanguageDefault.forRegion("GB", "en"))
        assertEquals("English", AskLanguageDefault.forRegion(null, null))
    }
}
