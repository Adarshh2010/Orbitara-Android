package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatibilityReportServiceTest {

    private val allSigns = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces"
    )

    private val allElements = listOf("Fire", "Earth", "Air", "Water")

    @Test
    fun `all element pairs have rich poetic descriptions`() {
        allElements.forEach { e1 ->
            allElements.forEach { e2 ->
                val story = CompatibilityPoetry.elementStory(e1, e2)
                assertNotNull("Missing element story for $e1 + $e2", story)
                assertTrue("Story should not be blank for $e1 + $e2", story.isNotBlank())
            }
        }
    }

    @Test
    fun `all core aspects have poetic commentary`() {
        val aspects = listOf("Conjunction", "Sextile", "Square", "Trine", "Quincunx", "Opposition")
        aspects.forEach { aspect ->
            val narrative = CompatibilityPoetry.aspectNarrative(aspect)
            assertNotNull("Missing aspect commentary for $aspect", narrative)
            assertTrue("Narrative should be non-empty for $aspect", narrative.isNotBlank())
        }
    }

    @Test
    fun `title lines and blessings generate for all score bands`() {
        val scores = listOf(95, 88, 80, 72, 60)
        scores.forEach { score ->
            val title = CompatibilityPoetry.titleLine(score)
            assertTrue("Title should not be blank for score $score", title.isNotBlank())
            val blessing = CompatibilityPoetry.closingBlessing(score)
            assertTrue("Blessing should not be blank for score $score", blessing.isNotBlank())
        }
    }

    @Test
    fun `all 4 facets have score-graded prose`() {
        val facets = CompatibilityPoetry.allFacets
        assertEquals(4, facets.size)
        facets.forEach { facet ->
            assertTrue(facet.heading.isNotBlank())
            assertTrue(facet.high.isNotBlank())
            assertTrue(facet.mid.isNotBlank())
            assertTrue(facet.low.isNotBlank())
            assertEquals(facet.high, facet.forScore(92))
            assertEquals(facet.mid, facet.forScore(80))
            assertEquals(facet.low, facet.forScore(65))
        }
    }

    @Test
    fun `report assembly builds complete 4-page data model`() {
        val reading = CompatibilityEngine.read(
            userSign = "Scorpio",
            partnerSign = "Cancer",
            userDay = 4,
            userMonth = 11,
            partnerDay = 15,
            partnerMonth = 7,
        )

        val report = CompatibilityReportService.assemble(
            userName = "Aria",
            partnerName = "Julian",
            userSign = "Scorpio",
            partnerSign = "Cancer",
            userBirthDate = "4 Nov 1996",
            partnerBirthDate = "15 Jul 1994",
            reading = reading,
            aiInsight = "Your bond is deeply intuitive and emotionally resonant.",
        )

        assertEquals("Aria", report.userName)
        assertEquals("Julian", report.partnerName)
        assertEquals("Scorpio", report.userSign)
        assertEquals("Cancer", report.partnerSign)

        // Verifying element and aspect poetry
        assertTrue("Element story should be present", report.elementStory.isNotBlank())
        assertTrue("Aspect narrative should be present", report.aspectNarrative.isNotBlank())

        // Verifying facet prose
        assertEquals(4, report.facetProse.size)
        assertTrue(report.facetProse.all { it.isNotBlank() })

        // Verifying advice & methodology
        assertTrue("Hold onto guidance should be present", report.holdOnto.isNotBlank())
        assertTrue("Watch for guidance should be present", report.watchFor.isNotBlank())
        assertTrue("Methodology disclosure must be present", report.methodology.contains("not use your birth times"))
    }

    @Test
    fun `sample report generates valid demonstration data`() {
        val sample = CompatibilityReportService.sampleReport()
        assertNotNull(sample)
        assertTrue(sample.userName.isNotBlank())
        assertTrue(sample.partnerName.isNotBlank())
        assertEquals(4, sample.facetProse.size)
        assertTrue(sample.aspectNarrative.isNotBlank())
        assertTrue(sample.elementStory.isNotBlank())
    }
}
