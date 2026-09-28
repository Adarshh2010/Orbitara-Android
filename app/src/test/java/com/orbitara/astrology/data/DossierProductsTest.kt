package com.orbitara.astrology.data

import com.orbitara.astrology.utils.CompatibilityPrintRenderer
import com.orbitara.astrology.utils.YearForecastPrintRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DossierProductsTest {

    @Test
    fun `compatibility report assembles from the two readers without template dossier pages`() {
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
            aiInsight = "Deep emotional resonance with natural intuitive understanding.",
        )

        assertNotNull(report)
        assertEquals("Aria", report.userName)
        assertEquals("Julian", report.partnerName)
        // The PDF is written by CompatibilityDocumentBuilder; no template pages are stored.
        assertTrue(report.dossierPages.isEmpty())
    }

    @Test
    fun `compatibility document builder builds 12-page report document passing all validations`() {
        val profile = CompatibilitySynastryEngine.buildProfile(
            userName = "Aria",
            partnerName = "Julian",
            userYear = 1996, userMonth = 11, userDay = 4,
            partnerYear = 1994, partnerMonth = 7, partnerDay = 15,
            fallbackUserSign = "Scorpio",
            fallbackPartnerSign = "Cancer"
        )
        val doc = CompatibilityDocumentBuilder.build(
            profile = profile,
            userBirthLabel = "4 Nov 1996",
            partnerBirthLabel = "15 Jul 1994"
        )
        assertEquals(10, doc.sections.size)
        val available = CompatibilityDocumentBuilder.availableData(profile)
        val validation = com.orbitara.astrology.utils.report.ReportValidator.validate(doc, CompatibilityDocumentBuilder.MIN_SECTIONS, available)
        assertTrue("Document must pass validation: ${validation.summary()}", validation.ok)
    }

    @Test
    fun `year forecast 2027 carries real profile details and coordinates without invented templates`() {
        val userProfile = UserProfile(
            name = "Elena Rostova",
            birthDay = 12,
            birthMonth = 9,
            birthYear = "1995",
            birthTime = "06:30",
            birthPlace = "Prague, Czech Republic"
        )
        val natalChart = NatalChartData(
            planets = listOf(
                PlanetPosition(id = 1, name = "Sun", longitude = 169.5, rasiName = "Virgo", house = 1),
                PlanetPosition(id = 2, name = "Moon", longitude = 42.2, rasiName = "Taurus", house = 9),
                PlanetPosition(id = 3, name = "Mercury", longitude = 174.1, rasiName = "Virgo", house = 1),
                PlanetPosition(id = 4, name = "Venus", longitude = 128.4, rasiName = "Leo", house = 12),
                PlanetPosition(id = 5, name = "Mars", longitude = 224.8, rasiName = "Scorpio", house = 3),
                PlanetPosition(id = 6, name = "Jupiter", longitude = 245.2, rasiName = "Sagittarius", house = 4),
                PlanetPosition(id = 7, name = "Saturn", longitude = 351.0, isRetrograde = true, rasiName = "Pisces", house = 7),
            ),
            sunSign = "Virgo",
            moonSign = "Taurus",
            ascendant = "Virgo"
        )

        val forecast = YearForecast2027Engine.generate(userProfile, natalChart)
        assertNotNull(forecast)
        assertEquals("Total pages in YearForecastPrintRenderer must be 28", 28, YearForecastPrintRenderer.TOTAL_PAGES)
        assertEquals("Elena Rostova", forecast.userName)
        assertEquals("12 September 1995", forecast.birthDate)
        assertEquals("06:30", forecast.birthTime)
        assertEquals("Prague, Czech Republic", forecast.birthPlace)
        assertEquals("Virgo", forecast.sunSign)
        assertEquals("Taurus", forecast.moonSign)
        assertEquals("Virgo", forecast.ascendantSign)
        assertEquals(7, forecast.coordinatesProvenance.size)
    }
}
