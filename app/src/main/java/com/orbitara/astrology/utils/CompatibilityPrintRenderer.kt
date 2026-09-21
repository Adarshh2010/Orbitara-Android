package com.orbitara.astrology.utils

import android.content.Context
import android.graphics.Bitmap
import com.orbitara.astrology.data.CompatibilityDocumentBuilder
import com.orbitara.astrology.data.CompatibilityReportData
import com.orbitara.astrology.data.CompatibilitySynastryEngine
import com.orbitara.astrology.utils.report.ReportDocument
import com.orbitara.astrology.utils.report.ReportPage
import com.orbitara.astrology.utils.report.ReportPdfRenderer
import java.io.File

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

    // ── Public API ───────────────────────────────────────────────────────────

    fun renderPreview(
        data: CompatibilityReportData,
        stock: PosterStock,
        widthPx: Int,
        pageNumber: Int = 1,
    ): Bitmap {
        val doc = document(data)
        val page = pageFor(PosterSize.Small)
        if (doc == null) {
            // No usable birth dates: render the cover of a document that says so, rather than
            // a plausible-looking preview of a report that cannot honestly be built.
            return ReportPdfRenderer.renderPreview(
                unavailableDocument(data), stock, page, widthPx.coerceIn(240, 1400), 1,
            )
        }
        return ReportPdfRenderer.renderPreview(
            doc, stock, page, widthPx.coerceIn(240, 1400), pageNumber.coerceAtLeast(1),
        )
    }

    /** Real page count for a given report, cover and colophon included. */
    fun pageCount(data: CompatibilityReportData, stock: PosterStock = PosterStock.Ivory): Int {
        val doc = document(data) ?: return 0
        return ReportPdfRenderer.pageCount(doc, stock, pageFor(PosterSize.Small))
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
     *
     * Entitlement is spent before generation runs, so a failure here must never be surfaced as
     * "buy it again" (§80). [ReportPdfRenderer.Result.Failure.retryable] is what the UI should
     * branch on.
     */
    fun renderResult(
        context: Context,
        data: CompatibilityReportData,
        stock: PosterStock,
        size: PosterSize = PosterSize.Small,
    ): ReportPdfRenderer.Result {
        val doc = document(data)
            ?: return ReportPdfRenderer.Result.Failure(
                "We could not read one of the birth dates for this report, so it was not " +
                    "generated. Your purchase is unaffected — correct the date and try again.",
                retryable = true,
            )
        val profile = profile(data)
            ?: return ReportPdfRenderer.Result.Failure(
                "The chart for this pairing could not be calculated. Your purchase is " +
                    "unaffected — please try again.",
                retryable = true,
            )
        return ReportPdfRenderer.render(
            context = context,
            doc = doc,
            stock = stock,
            page = pageFor(size),
            minSections = CompatibilityDocumentBuilder.MIN_SECTIONS,
            availableData = CompatibilityDocumentBuilder.availableData(profile),
        )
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
        val result = renderResult(context, data, stock, size)
        val file = when (result) {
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

    /**
     * Builds the synastry profile from the report's *real* birth dates.
     *
     * Returns null when either date cannot be parsed. That is the whole point: a null here
     * becomes a clear, retryable error for the buyer, where the previous code path silently
     * produced a chart for two people who do not exist.
     */
    private fun profile(data: CompatibilityReportData): CompatibilitySynastryEngine.SynastryProfile? {
        val u = parseBirthDate(data.userBirthDate) ?: return null
        val p = parseBirthDate(data.partnerBirthDate) ?: return null
        return try {
            CompatibilitySynastryEngine.buildProfile(
                userName = data.userName.ifBlank { "You" },
                partnerName = data.partnerName.ifBlank { "Them" },
                userYear = u.third, userMonth = u.second, userDay = u.first,
                partnerYear = p.third, partnerMonth = p.second, partnerDay = p.first,
                fallbackUserSign = data.userSign,
                fallbackPartnerSign = data.partnerSign,
            )
        } catch (e: IllegalArgumentException) {
            android.util.Log.e("CompatPrintRenderer", "Chart rejected the birth dates", e)
            null
        }
    }

    private fun document(data: CompatibilityReportData): ReportDocument? {
        val profile = profile(data) ?: return null
        return CompatibilityDocumentBuilder.build(
            profile = profile,
            userBirthLabel = data.userBirthDate.ifBlank { "date on file" },
            partnerBirthLabel = data.partnerBirthDate.ifBlank { "date on file" },
        )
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
            frameNote = "Sidereal positions, Lahiri ayanamsa.",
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
