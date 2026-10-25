package com.orbitara.astrology.data

import com.orbitara.astrology.data.reports.ReportFacts
import com.orbitara.astrology.reference.reports.CompatibilityFactsBuilder as AndroidFacts
import com.orbitara.astrology.reference.reports.WesternCharts as AndroidCharts
import java.time.LocalDate
import kotlin.test.*
import kotlinx.serialization.json.*

class ReportFactsParityTest {
    @Test fun dateChartsAndContactsMatchAndroid() {
        for (year in 1900..2030 step 7) for (month in 1..12 step 3) {
            val date = LocalDate.of(year, month, 14)
            val partnerDate = date.plusMonths(5).plusDays(3)
            val user = ReportFacts.chart("A", date.toString(), null, null, null, null)!!
            val partner = ReportFacts.chart("B", partnerDate.toString(), null, null, null, null)!!
            val expectedUser = AndroidCharts.castDate("A", date)
            val expectedPartner = AndroidCharts.castDate("B", partnerDate)
            assertEquals(expectedUser.moonCertain, user.moonCertain, date.toString())
            assertNull(user.rising)
            assertFalse(user.hasBirthTime)
            for ((body, placement) in expectedUser.placements) {
                assertEquals(placement.sign, user.placements[body]?.sign)
                assertEquals(placement.longitude, user.placements.getValue(body).longitude, 1e-10)
            }
            val actual = ReportFacts.compatibility(user, partner, "en-US")
            val expected = AndroidFacts.build(expectedUser, expectedPartner, "en-US")
            assertEquals(expected.score, actual.score)
            assertEquals(expected.verdict, actual.verdict)
            assertEquals(expected.elements, actual.elements)
            assertEquals(expected.aspects.size, actual.aspects.size)
            expected.aspects.zip(actual.aspects).forEach { (e, a) ->
                assertEquals(listOf(e.userBody, e.partnerBody, e.aspect, e.theme, e.tone.name), listOf(a.userBody, a.partnerBody, a.aspect, a.theme, a.tone.name))
                assertEquals(e.orb, a.orb, 1e-10)
            }
            val wire = Json.parseToJsonElement(ReportFacts.json(actual)).jsonObject
            assertEquals(date.toString(), wire.getValue("user").jsonObject.getValue("birthDate").jsonPrimitive.content)
            if (!user.moonCertain) {
                assertEquals(JsonNull, wire.getValue("user").jsonObject.getValue("moon"))
                assertTrue(actual.aspects.none { it.userBody == "Moon" })
            }
        }
    }

    @Test fun missingOrInvalidInputsNeverInventAngles() {
        assertNull(ReportFacts.chart("A", "2001-02-29", null, null, null, null))
        assertNull(ReportFacts.chart("A", "", null, null, null, null))
        assertNull(ReportFacts.chart("A", "1800-01-01", null, null, null, null))
        val valid = ReportFacts.chart("A", "1999-01-14", "06:40", "Asia/Kolkata", 19.076, 72.8777)!!
        assertTrue(valid.hasBirthTime)
        assertNotNull(valid.rising)
        assertTrue(valid.moonCertain)
        assertNull(ReportFacts.chart("A", "1999-01-14", "06:40", "Bad/Zone", 19.076, 72.8777)!!.rising)
        assertNull(ReportFacts.chart("A", "1999-01-14", "06:40", "Asia/Kolkata", Double.NaN, 72.8777)!!.rising)
    }
}
