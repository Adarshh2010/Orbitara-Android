package com.orbitara.astrology.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BirthTimeIntegrityTest {

    @Test
    fun `blank unknown and invalid times cannot authorize houses`() {
        assertTrue(UserProfile(birthTime = "").hasUnknownBirthTime())
        assertTrue(UserProfile(birthTime = "Don't know").hasUnknownBirthTime())
        assertTrue(UserProfile(birthTime = "25:90").hasUnknownBirthTime())
    }

    @Test
    fun `canonical and legacy display times authorize time-dependent chart data`() {
        assertFalse(UserProfile(birthTime = "14:30").hasUnknownBirthTime())
        assertFalse(UserProfile(birthTime = "2:30 PM").hasUnknownBirthTime())
    }
}
