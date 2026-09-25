package com.orbitara.astrology

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.reports.CompatReportBuilder
import com.orbitara.astrology.data.reports.CompatibilityFactsBuilder
import com.orbitara.astrology.data.reports.WesternCharts
import com.orbitara.astrology.data.reports.Year2027Facts
import com.orbitara.astrology.data.reports.YearReportBuilder
import com.orbitara.astrology.utils.CompatibilityPrintRenderer
import com.orbitara.astrology.utils.PosterStock
import com.orbitara.astrology.utils.YearForecastPrintRenderer
import com.orbitara.astrology.utils.report.ReportDocument
import com.orbitara.astrology.utils.report.ReportPage
import com.orbitara.astrology.utils.report.ReportPdfRenderer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class PdfFinalGeneratorTest {

    @Test
    fun generateAllSamplePdfsAndPreviews() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val outDir = File(context.getExternalFilesDir(null), "pdf_final").apply { mkdirs() }

        fun savePreviews(doc: ReportDocument, stock: PosterStock, prefix: String) {
            for (p in 1..5) {
                val pngFile = File(outDir, "${prefix}_page_$p.png")
                if (pngFile.exists() && pngFile.length() > 0) continue
                val bmp = ReportPdfRenderer.renderPreview(
                    doc = doc,
                    stock = stock,
                    page = ReportPage.A4,
                    widthPx = 1080,
                    pageNumber = p,
                )
                FileOutputStream(pngFile).use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
                bmp.recycle()
                assertTrue(pngFile.exists() && pngFile.length() > 0)
            }
        }

        // 1. Your 2027: born 12 Sep 1995, 06:30, Prague (Ivory & Midnight)
        val profilePrague = UserProfile(
            name = "Adarsh",
            birthDay = 12,
            birthMonth = 9,
            birthYear = "1995",
            birthTime = "06:30",
            birthPlace = "Prague, Czechia",
        )
        val chartPrague = WesternCharts.castProfile(profilePrague)
            ?: WesternCharts.castDate("Adarsh", LocalDate.of(1995, 9, 12))
        val factsPrague = Year2027Facts.build(chartPrague, "en-US")
        val birthLabelPrague = YearForecastPrintRenderer.birthLabel(chartPrague, "Prague, Czechia")
        val docPrague = YearReportBuilder.build(factsPrague, null, birthLabelPrague)

        // 1a. Ivory
        val targetPragueIvory = File(outDir, "your_2027_prague_ivory.pdf")
        if (!targetPragueIvory.exists()) {
            val pdfPragueIvory = YearForecastPrintRenderer.exportPdf(context, docPrague, PosterStock.Ivory)
            assertNotNull("PDF Prague Ivory must not be null", pdfPragueIvory)
            assertTrue(pdfPragueIvory!!.exists())
            pdfPragueIvory.copyTo(targetPragueIvory, overwrite = true)
        }
        savePreviews(docPrague, PosterStock.Ivory, "your_2027_prague_ivory")

        // 1b. Midnight
        val targetPragueMidnight = File(outDir, "your_2027_prague_midnight.pdf")
        if (!targetPragueMidnight.exists()) {
            val pdfPragueMidnight = YearForecastPrintRenderer.exportPdf(context, docPrague, PosterStock.Midnight)
            assertNotNull("PDF Prague Midnight must not be null", pdfPragueMidnight)
            assertTrue(pdfPragueMidnight!!.exists())
            pdfPragueMidnight.copyTo(targetPragueMidnight, overwrite = true)
        }
        savePreviews(docPrague, PosterStock.Midnight, "your_2027_prague_midnight")

        // 2. Your 2027: born 12 Sep 1995, no birth time (Ivory)
        val chartNoTime = WesternCharts.castDate("Adarsh", LocalDate.of(1995, 9, 12))
        val factsNoTime = Year2027Facts.build(chartNoTime, "en-US")
        val birthLabelNoTime = YearForecastPrintRenderer.birthLabel(chartNoTime, null)
        val docNoTime = YearReportBuilder.build(factsNoTime, null, birthLabelNoTime)

        val targetNoTimeIvory = File(outDir, "your_2027_notime_ivory.pdf")
        if (!targetNoTimeIvory.exists()) {
            val pdfNoTimeIvory = YearForecastPrintRenderer.exportPdf(context, docNoTime, PosterStock.Ivory)
            assertNotNull("PDF No Time Ivory must not be null", pdfNoTimeIvory)
            assertTrue(pdfNoTimeIvory!!.exists())
            pdfNoTimeIvory.copyTo(targetNoTimeIvory, overwrite = true)
        }
        savePreviews(docNoTime, PosterStock.Ivory, "your_2027_notime_ivory")

        // 3. Compatibility: user born 4 Nov 1996, partner born 15 Jul 1994 (Ivory & Midnight)
        val userCompatChart = WesternCharts.castDate("Seeker", LocalDate.of(1996, 11, 4))
        val partnerCompatChart = WesternCharts.castDate("Partner", LocalDate.of(1994, 7, 15))
        val compatFacts = CompatibilityFactsBuilder.build(userCompatChart, partnerCompatChart, "en-US")
        val compatDoc = CompatReportBuilder.build(compatFacts, null)

        // 3a. Ivory
        val targetCompatIvory = File(outDir, "compatibility_ivory.pdf")
        if (!targetCompatIvory.exists()) {
            val pdfCompatIvory = CompatibilityPrintRenderer.exportPdf(context, compatDoc, PosterStock.Ivory)
            assertNotNull("Compat Ivory PDF must not be null", pdfCompatIvory)
            assertTrue(pdfCompatIvory!!.exists())
            pdfCompatIvory.copyTo(targetCompatIvory, overwrite = true)
        }
        savePreviews(compatDoc, PosterStock.Ivory, "compatibility_ivory")

        // 3b. Midnight
        val targetCompatMidnight = File(outDir, "compatibility_midnight.pdf")
        if (!targetCompatMidnight.exists()) {
            val pdfCompatMidnight = CompatibilityPrintRenderer.exportPdf(context, compatDoc, PosterStock.Midnight)
            assertNotNull("Compat Midnight PDF must not be null", pdfCompatMidnight)
            assertTrue(pdfCompatMidnight!!.exists())
            pdfCompatMidnight.copyTo(targetCompatMidnight, overwrite = true)
        }
        savePreviews(compatDoc, PosterStock.Midnight, "compatibility_midnight")
    }
}
