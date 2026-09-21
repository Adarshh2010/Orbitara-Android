package com.orbitara.astrology.utils

import android.content.Context
import android.graphics.Bitmap
import com.orbitara.astrology.data.CompatibilitySynastryEngine
import com.orbitara.astrology.data.Transit2027Engine
import com.orbitara.astrology.data.YearForecast2027Data
import com.orbitara.astrology.data.YearForecast2027DocumentBuilder
import com.orbitara.astrology.utils.report.Block
import com.orbitara.astrology.utils.report.ReportDocument
import com.orbitara.astrology.utils.report.ReportPage
import com.orbitara.astrology.utils.report.ReportPdfRenderer
import java.io.File

/**
 * "Your 2027" PDF — a thin facade over the shared report pipeline.
 *
 * ## What this used to be
 *
 * ~1,900 lines of hand-positioned Canvas drawing, rendering astronomy that
 * [YearForecast2027Data] carried as literal strings. Its own KDoc called those strings
 * "verified 2027 astronomical transits"; two of the three named were wrong, and the one a
 * reader was most likely to look up — a "Total Lunar Eclipse (Blood Moon)" on 20 February
 * 2027 — describes an event that does not occur. 2027 contains no total lunar eclipse in any
 * frame. That is the one class of error a buyer can catch unaided, and catching it
 * retroactively discredits every other page.
 *
 * So nothing here reads a date off the data model. [document] casts the reader's placements
 * from their real birth date and computes the 2027 sky at generation time
 * ([Transit2027Engine]), and [YearForecast2027DocumentBuilder] writes only from what those
 * two returned.
 *
 * The public signatures are unchanged so existing call sites keep working.
 */
object YearForecastPrintRenderer {

    /**
     * Length of the paywall's preview carousel.
     *
     * A *preview* count, not the document length. The finished report is as long as its
     * content requires — call [pageCount] for the real figure.
     */
    const val TOTAL_PAGES = 28

    /**
     * The 2027 sky, computed once per process.
     *
     * [Transit2027Engine.compute] scans three years of longitudes to bound every ingress and
     * station properly. It is a few thousand evaluations of pure arithmetic — cheap enough to
     * run off the main thread, wasteful to repeat for every preview frame the carousel draws.
     * The result is deterministic for a fixed year, so caching it changes nothing but cost.
     */
    private val sky: Transit2027Engine.Sky2027 by lazy { Transit2027Engine.compute() }

    // ── Public API ───────────────────────────────────────────────────────────

    fun renderPreview(
        data: YearForecast2027Data,
        stock: PosterStock,
        widthPx: Int,
        pageNumber: Int = 1,
    ): Bitmap {
        val doc = document(data)
        val page = pageFor(PosterSize.Small)
        if (doc == null) {
            // No usable birth date: show a cover that says so, rather than an attractive
            // preview implying a report exists behind it.
            return ReportPdfRenderer.renderPreview(
                unavailableDocument(data), stock, page, widthPx.coerceIn(240, 1400), 1,
            )
        }
        return ReportPdfRenderer.renderPreview(
            doc, stock, page, widthPx.coerceIn(240, 1400), pageNumber.coerceAtLeast(1),
        )
    }

    /** Real page count for a given report, cover and colophon included. */
    fun pageCount(data: YearForecast2027Data, stock: PosterStock = PosterStock.Ivory): Int {
        val doc = document(data) ?: return 0
        return ReportPdfRenderer.pageCount(doc, stock, pageFor(PosterSize.Small))
    }

    fun exportPdf(
        context: Context,
        data: YearForecast2027Data,
        stock: PosterStock,
        size: PosterSize = PosterSize.Small,
    ): File? = when (val r = renderResult(context, data, stock, size)) {
        is ReportPdfRenderer.Result.Success -> r.output.file
        is ReportPdfRenderer.Result.Failure -> {
            android.util.Log.e("YearForecastRenderer", "PDF export failed: ${r.reason}")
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
        data: YearForecast2027Data,
        stock: PosterStock,
        size: PosterSize = PosterSize.Small,
    ): ReportPdfRenderer.Result {
        val natal = natal(data)
            ?: return ReportPdfRenderer.Result.Failure(
                "We could not read your birth date, so this year-reading was not generated. " +
                    "Your purchase is unaffected — correct the date and try again.",
                retryable = true,
            )
        val doc = YearForecast2027DocumentBuilder.build(
            name = data.userName.ifBlank { "You" },
            birthLabel = data.birthDate.ifBlank { "date on file" },
            natal = natal,
            sky = sky,
        )
        return ReportPdfRenderer.render(
            context = context,
            doc = doc,
            stock = stock,
            page = pageFor(size),
            minSections = YearForecast2027DocumentBuilder.MIN_SECTIONS,
            availableData = YearForecast2027DocumentBuilder.availableData(sky, natal),
        )
    }

    fun downloadFileName(data: YearForecast2027Data, size: PosterSize = PosterSize.Small): String =
        ReportPdfRenderer.fileName(
            ReportDocument.Kind.YEAR_AHEAD,
            data.userName.ifBlank { "You" },
        )

    fun downloadPdf(
        context: Context,
        data: YearForecast2027Data,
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

    /**
     * Casts the reader's sign placements from their *real* birth date.
     *
     * Returns null when the date cannot be read. The engine's own fallback path substituted
     * the strings "Birth Date Recorded" and "Dawn Cast" for missing fields, which reads as
     * data but is not; a null here becomes a clear, retryable error instead.
     *
     * Positions are cast for noon on the birth date — the standard convention when no birth
     * time is available. That is exact for every body except the Moon, which moves about
     * thirteen degrees a day, and the report says so in its own limits section rather than
     * leaving the reader to discover it.
     */
    private fun natal(
        data: YearForecast2027Data,
    ): Map<String, CompatibilitySynastryEngine.PlanetPlacement>? {
        val (d, m, y) = CompatibilityPrintRenderer.parseBirthDate(data.birthDate) ?: return null
        return try {
            CompatibilitySynastryEngine.castPositions(year = y, month = m, day = d)
                .takeIf { it.isNotEmpty() }
        } catch (e: IllegalArgumentException) {
            android.util.Log.e("YearForecastRenderer", "Chart rejected the birth date", e)
            null
        }
    }

    private fun document(data: YearForecast2027Data): ReportDocument? {
        val natal = natal(data) ?: return null
        return YearForecast2027DocumentBuilder.build(
            name = data.userName.ifBlank { "You" },
            birthLabel = data.birthDate.ifBlank { "date on file" },
            natal = natal,
            sky = sky,
        )
    }

    /**
     * A one-section document explaining why no report could be produced.
     *
     * Used only for the preview surface, which must return a bitmap.
     */
    private fun unavailableDocument(data: YearForecast2027Data): ReportDocument =
        ReportDocument(
            kind = ReportDocument.Kind.YEAR_AHEAD,
            fileTitle = "Orbitara_Your_2027_Unavailable.pdf",
            cover = ReportDocument.Cover(
                title = "Not yet ready",
                subtitle = "We need a readable birth date before this year-reading can be " +
                    "calculated.",
                subjectLine = data.userName.ifBlank { "You" },
                dateLine = "Birth date missing or unreadable",
                eyebrow = "Orbitara · Your 2027",
            ),
            sections = listOf(
                ReportDocument.Section(
                    id = "unavailable",
                    title = "Why this is blank",
                    blocks = listOf(
                        Block.Paragraph(
                            "Every page of this report is built from where the planets stood on " +
                                "your birth date, and that date could not be read. Rather than " +
                                "substitute one and write a year for somebody else, nothing was " +
                                "generated. Correct the date and the report will build.",
                        ),
                    ),
                ),
            ),
            frameNote = "Sidereal positions, Lahiri ayanamsa.",
        )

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
