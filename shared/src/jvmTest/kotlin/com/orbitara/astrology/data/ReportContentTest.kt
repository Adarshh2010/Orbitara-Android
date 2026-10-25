package com.orbitara.astrology.data

import com.orbitara.astrology.data.reports.*
import com.orbitara.astrology.reference.reports.CompatReportBuilder as AndroidBuilder
import com.orbitara.astrology.reference.reports.CompatibilityFactsBuilder as AndroidFacts
import com.orbitara.astrology.reference.reports.WesternCharts as AndroidCharts
import kotlinx.serialization.json.*
import java.io.File
import java.time.LocalDate
import kotlin.test.*

class ReportContentTest {
    private fun facts() = ReportFacts.compatibility(
        ReportFacts.chart("Asha", "1998-04-19", null, null, null, null)!!,
        ReportFacts.chart("Dev", "1997-07-23", null, null, null, null)!!, "en-US")

    @Test fun templateDocumentMatchesAndroidWordForWord() {
        for (month in 1..12) {
            val user = ReportFacts.chart("Asha", "1998-${month.toString().padStart(2, '0')}-19", null, null, null, null)!!
            val partner = ReportFacts.chart("Dev", "1997-07-23", null, null, null, null)!!
            val actual = CompatReportBuilder.build(ReportFacts.compatibility(user, partner, "en-US"), null)
            val expected = AndroidBuilder.build(AndroidFacts.build(
                AndroidCharts.castDate("Asha", LocalDate.of(1998, month, 19)),
                AndroidCharts.castDate("Dev", LocalDate.of(1997, 7, 23)), "en-US"), null)
            assertEquals(expected, actual)
        }
    }

    @Test fun exportedContentRetainsEverySectionAndHandlesMissingWriting() {
        val facts = facts()
        val expected = CompatReportBuilder.build(facts, null)
        for (input in listOf(null, "bad JSON", "{}", "{\"openingTitle\":\"null\",\"letter\":\"undefined\"}")) {
            val document = Json.parseToJsonElement(ReportContent.document(facts, input)).jsonObject
            val sections = document.getValue("sections").jsonArray
            assertEquals(expected.sections.map { it.id }, sections.map { it.jsonObject.getValue("id").jsonPrimitive.content })
            assertEquals(12, sections.size)
            sections.forEach { assertTrue(it.jsonObject.getValue("blocks").jsonArray.isNotEmpty()) }
            assertEquals("The story of you two", sections[2].jsonObject.getValue("title").jsonPrimitive.content)
        }
        File("build/report-fixtures").mkdirs()
        File("build/report-fixtures/compatibility.json").writeText(ReportContent.document(facts, null))
        File("build/report-fixtures/facts.json").writeText(ReportFacts.json(facts))
    }

    @Test fun personalWritingAndExtrasSurviveThePlatformBoundary() {
        val prose = """{"openingTitle":"A personal title","opening":["First paragraph","Second paragraph"],
            "attraction":{"title":"Personal attraction","body":"A long personal chapter.","extras":["An extra"]},
            "questions":["A personal question?","Another question?","A third question?"],"letter":"Your personal closing letter."}"""
        val result = ReportContent.document(facts(), prose)
        listOf("A personal title", "First paragraph", "Second paragraph", "Personal attraction", "A long personal chapter.", "An extra", "A personal question?", "Your personal closing letter.")
            .forEach { assertTrue(result.contains(it), it) }
    }
}
