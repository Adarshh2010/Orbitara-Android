package com.orbitara.astrology.data

import com.orbitara.astrology.utils.CompatibilityPrintRenderer
import com.orbitara.astrology.utils.YearForecastPrintRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DossierProductsTest {

    @Test
    fun `compatibility report dossier generates exactly 30 substantial pages`() {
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
        val pages = report.dossierPages
        assertEquals("Dossier must contain exactly 30 pages", 30, pages.size)
        assertEquals("Total pages in renderer must be 12", 12, CompatibilityPrintRenderer.TOTAL_PAGES)

        // Verify each page has valid metadata and content
        pages.forEachIndexed { index, page ->
            val pageNum = index + 1
            assertEquals(pageNum, page.pageNumber)
            assertTrue("Page $pageNum title should not be blank", page.title.isNotBlank())
            assertTrue("Page $pageNum leadParagraph should not be blank", page.leadParagraph.isNotBlank())
        }

        // Verify Page 30 closing reflection quote matches product philosophy
        val page30 = pages[29]
        assertEquals(30, page30.pageNumber)
        val expectedQuote = "This relationship doesn't need to fit a perfect pattern to be meaningful. The useful part is knowing where you naturally understand each other — and where a little more intention can change everything."
        assertEquals(expectedQuote, page30.footerQuote)
        assertEquals(5, page30.discoveries.size)
        assertEquals(3, page30.thingsToDo.size)
        assertEquals(3, page30.thingsToAvoid.size)
        assertEquals("ONE CONVERSATION WORTH HAVING", page30.calloutTitle)
        assertNotNull(page30.calloutBody)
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
