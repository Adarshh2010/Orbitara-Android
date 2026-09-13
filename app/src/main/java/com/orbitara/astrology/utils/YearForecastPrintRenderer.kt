package com.orbitara.astrology.utils

import android.content.Context
import android.graphics.Bitmap
import com.orbitara.astrology.data.YearForecast2027Data
import com.orbitara.astrology.data.YearForecast2027DocumentBuilder
import com.orbitara.astrology.utils.report.Block
import com.orbitara.astrology.utils.report.ReportDocument
import com.orbitara.astrology.utils.report.ReportPage
import com.orbitara.astrology.utils.report.ReportPdfRenderer
import java.io.File

object YearForecastPrintRenderer {

    const val TOTAL_PAGES = 28

    private fun document(data: YearForecast2027Data): ReportDocument? {
        // Return unavailableDocument since we don't have natal and sky data here
        return unavailableDocument(data)
    }

    private fun unavailableDocument(data: YearForecast2027Data): ReportDocument {
        return ReportDocument(
            kind = ReportDocument.Kind.YEAR_AHEAD,
            fileTitle = "YearForecast2027_${data.userName}.pdf",
            cover = ReportDocument.Cover(
                title = "2027",
                subtitle = "A month-by-month reading of the year ahead.",
                subjectLine = data.userName.ifBlank { "Seeker" },
                dateLine = data.birthDate.ifBlank { "Birth Date Unknown" },
                eyebrow = "Orbitara Year Ahead",
            ),
            frameNote = "",
            sections = listOf(
                ReportDocument.Section(
                    id = "error",
                    title = "Cannot Generate Report",
                    blocks = listOf(
                        Block.Paragraph("This report is being upgraded to our new archival format.")
                    )
                )
            )
        )
    }

    private fun renderResult(
        context: Context,
        data: YearForecast2027Data,
        stock: PosterStock,
        size: PosterSize
    ): ReportPdfRenderer.Result {
        val doc = document(data) ?: unavailableDocument(data)
        return ReportPdfRenderer.render(
            context = context, 
            doc = doc, 
            stock = stock, 
            page = ReportPage.Letter,
            minSections = 1,
            availableData = emptySet()
        )
    }

    fun renderPreview(
        data: YearForecast2027Data,
        stock: PosterStock,
        widthPx: Int,
        pageNumber: Int = 1,
    ): Bitmap {
        val doc = document(data) ?: unavailableDocument(data)
        return ReportPdfRenderer.renderPreview(
            doc, stock, ReportPage.Letter, widthPx.coerceIn(240, 1400), pageNumber.coerceAtLeast(1)
        )
    }

    fun pageCount(data: YearForecast2027Data, stock: PosterStock = PosterStock.Ivory): Int {
        val doc = document(data) ?: return 0
        return ReportPdfRenderer.pageCount(doc, stock, ReportPage.Letter)
    }

    fun exportPdf(
        context: Context,
        data: YearForecast2027Data,
        stock: PosterStock,
        size: PosterSize = PosterSize.Small,
    ): File? {
        val res = renderResult(context, data, stock, size)
        return if (res is ReportPdfRenderer.Result.Success) {
            res.output.file
        } else {
            null
        }
    }

    fun downloadPdf(
        context: Context,
        data: YearForecast2027Data,
        stock: PosterStock,
        size: PosterSize = PosterSize.Small
    ): SaveResult {
        val file = exportPdf(context, data, stock, size)
            ?: return SaveResult.Failed("The 2027 dossier couldn't be rendered.")
        return DownloadSaver.saveToDownloads(
            context = context,
            source = file,
            displayName = "orbitara-2027-forecast-${data.userName.lowercase().replace(" ", "-")}.pdf"
        )
    }
}
