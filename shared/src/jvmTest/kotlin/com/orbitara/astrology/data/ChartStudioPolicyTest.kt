package com.orbitara.astrology.data

import kotlin.test.*

class ChartStudioPolicyTest {
    init { java.io.File("build/natal-fixtures").mkdirs() }
    @Test fun pageAndStockChoicesMatchAndroidSource() {
        val source = java.io.File("../app/src/main/java/com/orbitara/astrology/utils/ChartPrintRenderer.kt").readText()
        for (s in ChartStudioPolicy.sizes) {
            assertTrue(source.contains("${s.id}(\"${s.label}\", \"${s.inches.replace("\"", "\\\"")}\", ${s.width}, ${s.height})"), s.id)
        }
        for (s in ChartStudioPolicy.stocks) {
            assertTrue(source.contains("label = \"${s.label}\"")); assertTrue(source.contains("blurb = \"${s.blurb}\""))
        }
        val palette = java.io.File("../app/src/main/java/com/orbitara/astrology/utils/ShareUtils.kt").readText()
        for (hex in listOf("#0B0C10", "#C6A76A", "#C5C6C7")) assertTrue(palette.contains(hex))
        java.io.File("build/natal-fixtures/catalog.json").writeText(ChartStudioPolicy.catalogJson())
    }
    @Test fun recordsHaveRealBirthDetailsAndDiscloseFallbacks() {
        val snapshot = NatalExplorer.chart("Priya Shah", 1988, 6, 18, "14:30", "Asia/Kolkata", -18.52, 73.86)!!
        val record = ChartStudioPolicy.record("Priya Shah", 1988, 6, 18, "14:30", "Asia/Kolkata", "Pune", -18.52, 73.86, snapshot)
        assertEquals("18 June 1988  ·  2:30 PM", record.born)
        assertEquals("18.52° S  ·  73.86° E", record.coordinates)
        assertEquals("SUN", record.sunLabel); assertNull(record.note)
        for (time in listOf("00:00", "12:00", "23:59")) {
            val raw = ChartStudioPolicy.birthRecordJson("Priya", 2000, 2, 29, time, "UTC", "", 0.0, 0.0)!!
            assertTrue(raw.contains(if (time == "23:59") "11:59 PM" else "12:00"))
        }
        assertNull(ChartStudioPolicy.birthRecordJson("Priya", 2023, 2, 29, "08:00", "UTC", "", null, null))
        val unknown = NatalExplorer.chart("", 1988, 6, 18, "unknown", null, null, null)!!
        val reference = ChartStudioPolicy.record("", 1988, 6, 18, "unknown", null, "", null, null, unknown)
        assertEquals("Explorer", reference.name); assertEquals("SUN AT NOON", reference.sunLabel)
        assertEquals("Unconfirmed", reference.moon); assertEquals("Unknown", reference.rising)
        assertNull(reference.coordinates); assertNotNull(reference.note)
        java.io.File("build/natal-fixtures/record.json").writeText(ChartStudioPolicy.birthRecordJson("Priya Shah", 1988, 6, 18, "08:45", "Asia/Kolkata", "New Delhi", 28.6, 77.2)!!)
        val report = com.orbitara.astrology.data.reports.ReportFacts.natal("Priya Shah", "1988-06-18", "08:45", "Asia/Kolkata", 28.6, 77.2)!!
        java.io.File("build/natal-fixtures/studio-report.json").writeText(com.orbitara.astrology.data.reports.ReportContent.natalDocument(report, null, "1988-06-18 · New Delhi"))
        java.io.File("build/natal-fixtures/reference-chart.json").writeText(ChartStudioPolicy.posterChartJson("Priya Shah", 1988, 6, 18, "unknown", null, null, null)!!)
        java.io.File("build/natal-fixtures/reference-record.json").writeText(ChartStudioPolicy.birthRecordJson("Priya Shah", 1988, 6, 18, "unknown", null, "", null, null, strictPoster = true)!!)
        val referenceReport = com.orbitara.astrology.data.reports.ReportFacts.natal("Priya Shah", "1988-06-18", "unknown", null, null, null)!!
        java.io.File("build/natal-fixtures/reference-report.json").writeText(com.orbitara.astrology.data.reports.ReportContent.natalDocument(referenceReport, null, "1988-06-18"))
    }
    @Test fun proCannotSubstituteForNatalPurchase() {
        for (signedIn in listOf(false, true)) for (same in listOf(false, true)) for (natal in listOf(false, true)) for (pro in listOf(false, true)) {
            assertEquals(signedIn && same && natal, ChartStudioPolicy.canExportNatal(signedIn, same, natal, pro))
        }
    }
    @Test fun legacyClockMatchesAndroidAndKeepsAllChartReadersConsistent() {
        val samples = mutableListOf("unknown", "", "25:00", "12:60", "0:30 AM", "13:30 PM", "bad", "08:45:30")
        for (hour in 0..23) for (minute in listOf(0, 1, 30, 59)) samples += "$hour:${minute.toString().padStart(2, '0')}"
        for (hour in 1..12) for (suffix in listOf("AM", "pm", "a.m.", "P.M.")) samples += " $hour:30 $suffix "
        for (sample in samples) assertEquals(com.orbitara.astrology.reference.clock.parseBirthTimeTo24Hour(sample), BirthClock.normalize(sample), sample)
        fun cast(time: String): NatalExplorerSnapshot {
            val chart = assertNotNull(NatalExplorer.chart("Priya", 1988, 6, 18, time, "Asia/Kolkata", 28.6, 77.2))
            // Two equivalent casts can finish at different times. Positions and source still match.
            return chart.copy(calculation = assertNotNull(chart.calculation).copy(calculatedAtMs = 0))
        }
        assertEquals(cast("14:30"), cast("2:30 p.m."))
        assertEquals(ChartStudioPolicy.birthRecordJson("Priya", 1988, 6, 18, "14:30", "Asia/Kolkata", "Delhi", 28.6, 77.2),
            ChartStudioPolicy.birthRecordJson("Priya", 1988, 6, 18, "2:30 PM", "Asia/Kolkata", "Delhi", 28.6, 77.2))
        val report = com.orbitara.astrology.data.reports.ReportFacts.natal("Priya", "1988-06-18", "2:30 PM", "Asia/Kolkata", 28.6, 77.2)!!
        assertTrue(report.birthTimeKnown)
    }
    @Test fun posterAndWrittenReadingUseTheSameReferenceWhenAnyBirthDetailIsMissing() {
        data class Input(val time: String?, val zone: String?, val lat: Double?, val lon: Double?)
        for (input in listOf(Input("08:45", "Asia/Kolkata", 28.6, 77.2), Input("unknown", "Asia/Kolkata", 28.6, 77.2),
            Input("08:45", null, 28.6, 77.2), Input("08:45", "Asia/Kolkata", null, null), Input("08:45", "Asia/Kolkata", 91.0, 77.2))) {
            val chart = NatalExplorer.chart("Priya", 1988, 6, 18, input.time, input.zone, input.lat, input.lon, referenceForReport = true)!!
            val report = com.orbitara.astrology.data.reports.ReportFacts.natal("Priya", "1988-06-18", input.time, input.zone, input.lat, input.lon)!!
            assertEquals(report.birthTimeKnown, chart.hasHouses)
            assertEquals(report.rising, chart.rising)
            assertEquals(report.placements.map { it.body }.toSet(), chart.planets.map { it.name }.toSet())
            for (placement in report.placements) {
                val planet = chart.planets.first { it.name == placement.body }
                assertEquals(placement.sign, planet.sign)
                assertEquals(placement.house, planet.house)
                placement.degree?.let { assertEquals(it, planet.longitude % 30.0, 0.000001) }
            }
            if (!chart.hasHouses) assertTrue(chart.note!!.contains("Noon UTC reference"))
        }
    }
}
