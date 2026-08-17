package com.orbitara.astrology.ui.explore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExploreInformationArchitectureTest {

    @Test
    fun `explore has three user-intent areas in the intended order`() {
        assertEquals(
            listOf("Know yourself", "Understand today", "Explore"),
            ExploreInformationArchitecture.features.keys.toList(),
        )
    }

    @Test
    fun `core destinations have one conceptual home`() {
        val allFeatures = ExploreInformationArchitecture.features.values.flatten()

        assertEquals(allFeatures.size, allFeatures.distinct().size)
        assertTrue(allFeatures.containsAll(listOf(
            "Birth chart", "Numerology", "Palmistry",
            "Daily reading", "Transits", "Weekly forecast",
            "Ask Orbitara", "Tarot", "Compatibility", "Vastu", "Gemstones",
        )))
    }
}
