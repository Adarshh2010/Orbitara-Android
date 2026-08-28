package com.orbitara.astrology.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainDestinationTest {
    @Test
    fun `bottom navigation contains five stable destinations`() {
        assertEquals(
            listOf("Home", "Ask", "Journal", "Explore", "Profile"),
            MainDestination.entries.map { it.name },
        )
    }

    @Test
    fun `orba is an ask action and not a persistent destination`() {
        assertFalse(MainDestination.entries.any { it.name == "Orba" })
        assertTrue(MainDestination.Ask.analyticsName.endsWith("Ask"))
    }
}
