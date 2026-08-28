package com.orbitara.astrology.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyHoroscopeWidgetTest {
    @Test
    fun `missing profile never defaults to Aries`() {
        assertEquals(DailyWidgetState.Setup, dailyWidgetState(null, null))
    }

    @Test
    fun `known sign without cache is explicitly unavailable`() {
        assertEquals(
            DailyWidgetState.Unavailable("Virgo"),
            dailyWidgetState("Virgo", null),
        )
    }

    @Test
    fun `widget displays only the cached reading`() {
        val state = dailyWidgetState("Cancer", "Use a quieter pace today.")
        assertTrue(state is DailyWidgetState.Cached)
        assertEquals("Use a quieter pace today.", (state as DailyWidgetState.Cached).text)
    }
}
