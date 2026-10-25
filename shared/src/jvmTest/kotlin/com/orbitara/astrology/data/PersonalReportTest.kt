package com.orbitara.astrology.data

import com.orbitara.astrology.data.reports.*
import com.orbitara.astrology.reference.reports.Year2027Facts as AndroidYear
import com.orbitara.astrology.reference.reports.YearReportBuilder as AndroidYearBuilder
import com.orbitara.astrology.reference.reports.WesternCharts as AndroidCharts
import com.orbitara.astrology.reference.reports.NatalFactsBuilder as AndroidNatal
import com.orbitara.astrology.reference.reports.NatalReportBuilder as AndroidNatalBuilder
import kotlinx.datetime.LocalDate
import kotlinx.datetime.UtcOffset
import kotlinx.serialization.json.*
import java.io.File
import kotlin.test.*

class PersonalReportTest {
    @Test fun yearUsesRisingOnlyWithAnExactTimeAndPlace() {
        val chart = ReportFacts.chart("Asha", "1998-04-19", "06:40", "Asia/Kolkata", 19.076, 72.8777)!!
        val facts = ReportFacts.year(chart, "en-US")
        assertEquals("rising", facts.houseBasis)
        assertNotNull(chart.rising)
        val expectedChart = com.orbitara.astrology.reference.reports.WesternChart(
            chart.name, java.time.LocalDate.parse(chart.birthDate.toString()),
            chart.placements.mapValues { (_, p) -> com.orbitara.astrology.reference.reports.WesternPlacement(p.body, p.sign, p.degreeInSign, p.longitude) },
            chart.rising!!.let { com.orbitara.astrology.reference.reports.WesternPlacement(it.body, it.sign, it.degreeInSign, it.longitude) },
            chart.moonCertain, chart.hasBirthTime)
        val reference = AndroidYear.build(expectedChart, "en-US")
        assertEquals(reference.toString(), facts.toString())
        assertEquals(AndroidYearBuilder.build(reference, null, "1998-04-19"), YearReportBuilder.build(facts, null, "1998-04-19"))
        val wire = Json.parseToJsonElement(ReportFacts.yearJson(facts)).jsonObject
        assertEquals(chart.rising!!.sign, wire.getValue("natal").jsonObject.getValue("rising").jsonPrimitive.content)
        File("build/report-fixtures").mkdirs()
        File("build/report-fixtures/year2027-exact.json").writeText(ReportContent.yearDocument(facts, null, "1998-04-19"))
        File("build/report-fixtures/year2027-exact-facts.json").writeText(ReportFacts.yearJson(facts))
    }

    @Test fun yearDatesAndFullTextMatchAndroid() {
        for (month in listOf(1, 4, 7, 10)) {
            val date = "1998-${month.toString().padStart(2, '0')}-19"
            val chart = ReportFacts.chart("Asha", date, null, null, null, null)!!
            val facts = ReportFacts.year(chart, "en-US")
            val reference = AndroidYear.build(AndroidCharts.castDate("Asha", java.time.LocalDate.parse(date)), "en-US")
            assertEquals(reference.toString(), facts.toString())
            assertEquals(AndroidYearBuilder.build(reference, null, date), YearReportBuilder.build(facts, null, date))
            assertEquals("sun", facts.houseBasis)
            assertEquals((1..12).toList(), facts.months.map { it.month })
            val document = Json.parseToJsonElement(ReportContent.yearDocument(facts, null, date)).jsonObject
            assertEquals(22, document.getValue("sections").jsonArray.size)
            File("build/report-fixtures").mkdirs()
            File("build/report-fixtures/year2027.json").writeText(document.toString())
            File("build/report-fixtures/year2027-facts.json").writeText(ReportFacts.yearJson(facts))
        }
    }

    @Test fun natalTemplatesMatchAndroidWithAndWithoutHouses() {
        for (month in 1..12) for (known in listOf(false, true)) {
            val date = LocalDate(1998, month, 19)
            val cast = LocalNatalChart.cast(date, "12:00", UtcOffset.ZERO, 19.076, 72.8777)!!.westernView(date)
            val facts = NatalFactsBuilder.build("Asha", known, cast)!!
            val reference = AndroidNatal.build("Asha", known, cast)!!
            assertEquals(reference.toString(), facts.toString())
            assertEquals(AndroidNatalBuilder.build(reference, null, date.toString()), NatalReportBuilder.build(facts, null, date.toString()))
        }
    }

    @Test fun unknownTimeAndPlaceNeverInventHousesOrAnUncertainMoon() {
        val date = "1998-04-19"
        assertFalse(ReportFacts.chart("Asha", date, null, null, null, null)!!.moonCertain)
        val facts = ReportFacts.natal("Asha", date, null, null, null, null)!!
        assertFalse(facts.birthTimeKnown)
        assertNull(facts.rising)
        assertNull(facts.placement("Moon"))
        assertTrue(facts.placements.all { it.house == null })
        assertTrue(facts.aspects.none { it.a == "Moon" || it.b == "Moon" })
        val exact = ReportFacts.natal("Asha", date, "06:40", "Asia/Kolkata", 19.076, 72.8777)!!
        assertTrue(exact.birthTimeKnown)
        assertNotNull(exact.rising)
        assertNotNull(exact.placement("Moon"))
        assertTrue(exact.placements.all { it.house in 1..12 })
        assertFalse(ReportFacts.natal("Asha", date, "06:40", null, null, null)!!.birthTimeKnown)
        assertNull(ReportFacts.natal("Asha", "2001-02-29", null, null, null, null))
        File("build/report-fixtures").mkdirs()
        for ((key, f) in listOf("natal" to facts, "natal-exact" to exact)) {
            File("build/report-fixtures/$key.json").writeText(ReportContent.natalDocument(f, null, date))
            File("build/report-fixtures/$key-facts.json").writeText(ReportFacts.natalJson(f, "en-US"))
        }
    }

    @Test fun personalWritingUsesTheSameSectionsAndKeepsRichBlocks() {
        val date = "1998-04-19"
        val f = ReportFacts.natal("Asha", date, null, null, null, null)!!
        val custom = ReportContent.natalDocument(f, """{"openingTitle":"My own title","opening":["My opening"],"planets":{"Sun":{"essence":"My own Sun","gift":"A gift","watch":"A growing edge"}},"letter":"My own letter"}""", date)
        listOf("My own title", "My opening", "My own Sun", "A gift", "A growing edge", "My own letter").forEach { assertTrue(custom.contains(it)) }
        val y = ReportFacts.year(ReportFacts.chart("Asha", date, null, null, null, null)!!, "en-US")
        val year = ReportContent.yearDocument(y, """{"months":[{"month":4,"title":"My April","feel":"A personal April","doThis":"One specific move"}],"letter":"A personal closing"}""", date)
        listOf("My April", "A personal April", "One specific move", "A personal closing").forEach { assertTrue(year.contains(it), it) }
        for (raw in listOf(null, "bad JSON", "{}")) {
            val document = Json.parseToJsonElement(ReportContent.natalDocument(f, raw, date)).jsonObject
            assertTrue(document.getValue("sections").jsonArray.size >= 12)
        }
    }
}
