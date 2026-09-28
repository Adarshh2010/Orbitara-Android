package com.orbitara.astrology.data.reports

import com.orbitara.astrology.utils.report.ReportValidator
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * The template "Your 2027" document (no writing from the server yet) must be complete on its
 * own: it is what a buyer reads when the writing is unavailable, and the free preview.
 */
class YearReportBuilderTest {

    companion object {
        private val chart: WesternChart by lazy { WesternCharts.castDate("Aria", LocalDate.of(1996, 8, 15)) }
        private val facts: YearFacts by lazy { Year2027Facts.build(chart, "en-US") }
    }

    @Test
    fun `template document meets its section floor and validates clean`() {
        val doc = YearReportBuilder.build(facts, prose = null, birthLabel = "15 August 1996")
        assertTrue(
            "Expected at least ${YearReportBuilder.MIN_SECTIONS} sections, got ${doc.sections.size}",
            doc.sections.size >= YearReportBuilder.MIN_SECTIONS,
        )
        val validation = ReportValidator.validate(doc, YearReportBuilder.MIN_SECTIONS, YearReportBuilder.availableData())
        assertTrue("Validation blockers:\n${validation.summary()}", validation.ok)
    }
}
