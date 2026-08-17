package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TraditionalGuidanceSourceTest {

    @Test
    fun `generated guidance retains generated provenance`() {
        val result = ClaudeApiClient.guidanceResult(
            generated = "North|Fresh response|Keep the area clear",
            fallback = "East|Offline response|Use natural light",
        )

        assertEquals(ClaudeApiClient.GuidanceSource.GENERATED, result.source)
        assertEquals("North|Fresh response|Keep the area clear", result.content)
    }

    @Test
    fun `missing generated guidance is explicitly marked offline fallback`() {
        val result = ClaudeApiClient.guidanceResult(
            generated = null,
            fallback = "East|Offline response|Use natural light",
        )

        assertEquals(ClaudeApiClient.GuidanceSource.OFFLINE_FALLBACK, result.source)
        assertEquals("East|Offline response|Use natural light", result.content)
    }
}
