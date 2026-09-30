package com.orbitara.astrology.utils

import android.content.Context
import android.graphics.Bitmap
import com.orbitara.astrology.data.reports.NatalReportBuilder
import com.orbitara.astrology.utils.report.ReportDocument
import com.orbitara.astrology.utils.report.ReportPage
import com.orbitara.astrology.utils.report.ReportPdfRenderer

/** Renders the multi-page natal chart reading ([NatalReportBuilder]) on A4. */
object NatalReportRenderer {

    private val PAGE = ReportPage.A4

    fun renderPreview(doc: ReportDocument, stock: PosterStock, widthPx: Int, pageNumber: Int): Bitmap =
        ReportPdfRenderer.renderPreview(doc, stock, PAGE, widthPx.coerceIn(240, 1400), pageNumber.coerceAtLeast(1))

    fun pageCount(doc: ReportDocument, stock: PosterStock = PosterStock.Ivory): Int =
        ReportPdfRenderer.pageCount(doc, stock, PAGE)

    fun downloadPdf(context: Context, doc: ReportDocument, stock: PosterStock): SaveResult {
        val file = when (val r = ReportPdfRenderer.render(
            context = context,
            doc = doc,
            stock = stock,
            page = PAGE,
            minSections = NatalReportBuilder.MIN_SECTIONS,
            availableData = emptySet(),
        )) {
            is ReportPdfRenderer.Result.Success -> r.output.file
            is ReportPdfRenderer.Result.Failure -> return SaveResult.Failed(r.reason)
        }
        return DownloadSaver.saveToDownloads(context = context, source = file, displayName = doc.fileTitle)
    }
}
