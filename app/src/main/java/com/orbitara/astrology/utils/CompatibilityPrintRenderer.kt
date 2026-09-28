package com.orbitara.astrology.utils

import android.content.Context
import android.graphics.Bitmap
import com.orbitara.astrology.data.CompatibilityReportData
import com.orbitara.astrology.data.reports.CompatFacts
import com.orbitara.astrology.data.reports.CompatProse
import com.orbitara.astrology.data.reports.CompatReportBuilder
import com.orbitara.astrology.data.reports.CompatibilityFactsBuilder
import com.orbitara.astrology.data.reports.WesternChart
import com.orbitara.astrology.data.reports.WesternCharts
import com.orbitara.astrology.utils.report.ReportDocument
import com.orbitara.astrology.utils.report.ReportPage
import com.orbitara.astrology.utils.report.ReportPdfRenderer
import java.io.File
import java.time.LocalDate

/**
 * Compatibility report PDF — now a thin facade over the shared report pipeline.
 *
 * ## What this used to be
 *
 * ~1,700 lines of hand-positioned Canvas drawing across thirty `drawPageN` functions. Each
 * page decided its own margins, its own truncation, and its own idea of when to stop drawing.
 * Two defects came directly from that design:
 *
 *  - **Content was silently dropped.** Pages ended with `if (cursorY > h * 0.82f) break`, so
 *    any section whose prose ran long simply lost its tail. The reader had no way to know.
 *  - **Birth dates were fabricated.** When `dossierPages` came back short, the renderer fell
 *    back to hardcoded dates — 15 August 1996 and 7 October 1995 — and cast a synastry chart
 *    from them. That is a chart of two strangers, printed under the buyer's names. The real
 *    dates were on [CompatibilityReportData] the entire time; nothing needed inventing.
 *
 * Both are now structurally impossible. Layout is measured and verified against a block count
 * before the file is written ([com.orbitara.astrology.utils.report.ReportValidator.verifyLayout]),
 * and this facade refuses to render at all when the birth dates cannot be parsed, rather than
 * substituting any.
 *
 * The public signatures are unchanged so existing call sites keep working.
 */
object CompatibilityPrintRenderer {

    /**
     * Length of the paywall's preview carousel.
     *
     * This is a *preview* count, not the document length. The finished report is as long as
     * its content requires — call [pageCount] for the real figure.
     */
    const val TOTAL_PAGES = 12

    // ── Facts and documents ──────────────────────────────────────────────────

    /** The facts of the report for two charts. Pure and quick; still best off the main thread. */
    fun facts(user: WesternChart, partner: WesternChart, locale: String = YearForecastPrintRenderer.reportLocale()): CompatFacts =
        CompatibilityFactsBuilder.build(user, partner, locale)

    fun document(facts: CompatFacts, prose: CompatProse?): ReportDocument =
        CompatReportBuilder.build(facts, prose)

    // ── Document overloads (the paywall) ─────────────────────────────────────

    fun renderPreview(doc: ReportDocument, stock: PosterStock, widthPx: Int, pageNumber: Int = 1): Bitmap =
        ReportPdfRenderer.renderPreview(
            doc, stock, pageFor(PosterSize.Small), widthPx.coerceIn(240, 1400), pageNumber.coerceAtLeast(1),
        )

    fun pageCount(doc: ReportDocument, stock: PosterStock = PosterStock.Ivory): Int =
        ReportPdfRenderer.pageCount(doc, stock, pageFor(PosterSize.Small))

    fun renderResult(
        context: Context,
        doc: ReportDocument,
        stock: PosterStock,
        size: PosterSize = PosterSize.Small,
    ): ReportPdfRenderer.Result = ReportPdfRenderer.render(
        context = context,
        doc = doc,
        stock = stock,
        page = pageFor(size),
        minSections = CompatReportBuilder.MIN_SECTIONS,
        availableData = CompatReportBuilder.availableData(),
    )

    fun exportPdf(
        context: Context,
        doc: ReportDocument,
        stock: PosterStock,
        size: PosterSize = PosterSize.Small,
    ): File? = when (val r = renderResult(context, doc, stock, size)) {
        is ReportPdfRenderer.Result.Success -> r.output.file
        is ReportPdfRenderer.Result.Failure -> {
            android.util.Log.e("CompatPrintRenderer", "PDF export failed: ${r.reason}")
            null
        }
    }

    fun downloadPdf(
        context: Context,
        doc: ReportDocument,
        stock: PosterStock,
        size: PosterSize = PosterSize.Small,
    ): SaveResult {
        val file = when (val result = renderResult(context, doc, stock, size)) {
            is ReportPdfRenderer.Result.Success -> result.output.file
            is ReportPdfRenderer.Result.Failure -> return SaveResult.Failed(result.reason)
        }
        return DownloadSaver.saveToDownloads(
            context = context,
            source = file,
            displayName = doc.fileTitle,
        )
    }

    // ── Legacy data overloads ────────────────────────────────────────────────

    fun renderPreview(
        data: CompatibilityReportData,
        stock: PosterStock,
        widthPx: Int,
        pageNumber: Int = 1,
    ): Bitmap {
        val doc = legacyDocument(data)
            ?: return renderPreview(unavailableDocument(data), stock, widthPx, 1)
        return renderPreview(doc, stock, widthPx, pageNumber)
    }

    /** Real page count for a given report, cover and colophon included. */
    fun pageCount(data: CompatibilityReportData, stock: PosterStock = PosterStock.Ivory): Int {
        val doc = legacyDocument(data) ?: return 0
        return pageCount(doc, stock)
    }

    fun exportPdf(
        context: Context,
        data: CompatibilityReportData,
        stock: PosterStock,
        size: PosterSize = PosterSize.Small,
    ): File? = when (val r = renderResult(context, data, stock, size)) {
        is ReportPdfRenderer.Result.Success -> r.output.file
        is ReportPdfRenderer.Result.Failure -> {
            android.util.Log.e("CompatPrintRenderer", "PDF export failed: ${r.reason}")
            null
        }
    }

    /**
     * Full result, for callers that need to distinguish a retryable failure from a permanent one.
     * A failure here must never be surfaced as "buy it again".
     */
    fun renderResult(
        context: Context,
        data: CompatibilityReportData,
        stock: PosterStock,
        size: PosterSize = PosterSize.Small,
    ): ReportPdfRenderer.Result {
        val doc = legacyDocument(data)
            ?: return ReportPdfRenderer.Result.Failure(
                "We could not read one of the birth dates for this report, so it was not " +
                    "generated. Your purchase is unaffected. Correct the date and try again.",
                retryable = true,
            )
        return renderResult(context, doc, stock, size)
    }

    fun downloadFileName(data: CompatibilityReportData, size: PosterSize = PosterSize.Small): String =
        ReportPdfRenderer.fileName(
            ReportDocument.Kind.COMPATIBILITY,
            data.userName.ifBlank { "You" },
            data.partnerName.ifBlank { "Partner" },
        )

    fun downloadPdf(
        context: Context,
        data: CompatibilityReportData,
        stock: PosterStock,
        size: PosterSize = PosterSize.Small,
    ): SaveResult {
        val file = when (val result = renderResult(context, data, stock, size)) {
            is ReportPdfRenderer.Result.Success -> result.output.file
            is ReportPdfRenderer.Result.Failure -> return SaveResult.Failed(result.reason)
        }
        return DownloadSaver.saveToDownloads(
            context = context,
            source = file,
            displayName = downloadFileName(data, size),
        )
    }

    // ── Assembly ──────────────────────────────────────────────────────────────

    private fun chartOf(name: String, rawDate: String): WesternChart? {
        val (d, m, y) = parseBirthDate(rawDate) ?: return null
        val date = runCatching { LocalDate.of(y, m, d) }.getOrNull() ?: return null
        return runCatching { WesternCharts.castDate(name.trim(), date) }.getOrNull()
    }

    /**
     * The template document for the report's *real* birth dates, or null when either cannot
     * be read. Nothing is ever substituted for a missing date.
     */
    private fun legacyDocument(data: CompatibilityReportData): ReportDocument? {
        val user = chartOf(data.userName, data.userBirthDate) ?: return null
        val partner = chartOf(data.partnerName.ifBlank { "Partner" }, data.partnerBirthDate) ?: return null
        val f = runCatching { facts(user, partner) }.getOrNull() ?: return null
        return document(f, null)
    }

    /**
     * A one-section document explaining why no report could be produced.
     *
     * Used only for the preview surface, which must return a bitmap. It states the problem
     * plainly instead of showing an attractive page implying a report exists.
     */
    private fun unavailableDocument(data: CompatibilityReportData): ReportDocument =
        ReportDocument(
            kind = ReportDocument.Kind.COMPATIBILITY,
            fileTitle = "Orbitara_Compatibility_Unavailable.pdf",
            cover = ReportDocument.Cover(
                title = "Not yet ready",
                subtitle = "We need a readable birth date for both people before this report " +
                    "can be calculated.",
                subjectLine = "${data.userName.ifBlank { "You" }} · ${data.partnerName.ifBlank { "Them" }}",
                dateLine = "Birth date missing or unreadable",
                eyebrow = "Orbitara Compatibility",
            ),
            sections = listOf(
                ReportDocument.Section(
                    id = "unavailable",
                    title = "Why this is blank",
                    blocks = listOf(
                        com.orbitara.astrology.utils.report.Block.Paragraph(
                            "This report is calculated from two birth dates. One of them could " +
                                "not be read, and rather than substitute a date and produce a " +
                                "chart of somebody else, nothing was generated. Correct the " +
                                "date and the report will build.",
                        ),
                    ),
                ),
            ),
            frameNote = "Calculated by Orbitara from both birth details.",
        )

    /**
     * Parses a birth date into (day, month, year), or null if it cannot be read.
     *
     * Deliberately returns null rather than a default. The service-layer parser this replaces
     * fell back to 1 January 2000, which silently produced a real-looking chart for the wrong
     * person — the failure mode that is worse than an error message, because nobody sees it.
     */
    internal fun parseBirthDate(raw: String): Triple<Int, Int, Int>? {
        if (raw.isBlank()) return null
        val parts = raw.trim().split(Regex("[^a-zA-Z0-9]+")).filter { it.isNotBlank() }
        if (parts.size < 3) return null

        fun monthNum(s: String): Int? = when (s.lowercase().take(3)) {
            "jan" -> 1; "feb" -> 2; "mar" -> 3; "apr" -> 4; "may" -> 5; "jun" -> 6
            "jul" -> 7; "aug" -> 8; "sep" -> 9; "oct" -> 10; "nov" -> 11; "dec" -> 12
            else -> s.toIntOrNull()?.takeIf { it in 1..12 }
        }

        val (d, m, y) = when {
            // yyyy-MM-dd
            parts[0].length == 4 && parts[0].all { it.isDigit() } -> Triple(
                parts[2].toIntOrNull(), monthNum(parts[1]), parts[0].toIntOrNull(),
            )
            // Month dd yyyy
            parts[0].all { it.isLetter() } -> Triple(
                parts[1].toIntOrNull(), monthNum(parts[0]), parts[2].toIntOrNull(),
            )
            // dd Month yyyy  /  dd MM yyyy
            else -> Triple(
                parts[0].toIntOrNull(), monthNum(parts[1]), parts[2].toIntOrNull(),
            )
        }

        if (d == null || m == null || y == null) return null
        if (d !in 1..31 || m !in 1..12 || y !in 1900..2100) return null
        return Triple(d, m, y)
    }

    /**
     * Maps the existing poster sizes onto report page sizes.
     *
     * The gallery sizes exist for the natal *print*, which is a wall object. A 24-inch reading
     * document is not a useful artefact, so anything larger than Letter is rendered at A4.
     */
    private fun pageFor(size: PosterSize): ReportPage = when (size) {
        PosterSize.Small -> ReportPage.Letter
        else -> ReportPage.A4
    }
}
