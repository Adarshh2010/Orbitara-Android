package com.orbitara.astrology.data.reports

import com.orbitara.astrology.data.LocalNatalChart
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.utils.NatalReportExport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class NatalReportReadingTest {
    private val profile = UserProfile(
        name = "Asha",
        birthDay = 18,
        birthMonth = 7,
        birthYear = "1992",
        birthPlace = "Delhi",
        birthTime = "14:35",
    )

    @Test
    fun `the report uses exact houses and placements when birth time is available`() {
        val prepared = requireNotNull(NatalReportExport.prepareReading(profile, chart()))
        val edition = requireNotNull(prepared.library)
        assertTrue(prepared.facts.birthTimeKnown)
        assertNotNull(prepared.facts.rising)
        assertTrue(edition.sections.any { it.id == "houses" })
        assertTrue(edition.sections.any { it.id == "planet_moon" })
    }

    @Test
    fun `a chart from a reference time cannot put an unconfirmed Moon or house in the report`() {
        val prepared = requireNotNull(NatalReportExport.prepareReading(profile.copy(birthTime = ""), chart()))
        val edition = requireNotNull(prepared.library)
        assertFalse(prepared.facts.birthTimeKnown)
        assertNull(prepared.facts.rising)
        assertTrue(prepared.facts.placements.none { it.house != null })
        assertTrue(edition.sections.none { it.id in setOf("ascendant", "houses", "planet_moon") })
        assertEquals(1, edition.sections.count { it.id == "planet_sun" })
    }

    private fun chart() = requireNotNull(
        LocalNatalChart.cast(
            birthDate = LocalDate.of(1992, 7, 18),
            birthTime24 = "14:35",
            utcOffset = ZoneOffset.ofHoursMinutes(5, 30),
            latitude = 28.6139,
            longitude = 77.2090,
        ),
    )
}
