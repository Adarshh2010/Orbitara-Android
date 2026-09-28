package com.orbitara.astrology.utils

import android.content.Context
import android.graphics.Bitmap
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.YearForecast2027Data
import com.orbitara.astrology.data.reports.WesternChart
import com.orbitara.astrology.data.reports.WesternCharts
import com.orbitara.astrology.data.reports.Year2027Facts
import com.orbitara.astrology.data.reports.YearFacts
import com.orbitara.astrology.data.reports.YearProse
import com.orbitara.astrology.data.reports.YearReportBuilder
import com.orbitara.astrology.utils.report.Block
import com.orbitara.astrology.utils.report.ReportDocument
import com.orbitara.astrology.utils.report.ReportPage
import com.orbitara.astrology.utils.report.ReportPdfRenderer
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * "Your 2027" PDF: a thin facade over the shared report pipeline.
 *
 * Facts come from [Year2027Facts] (the Western sky of 2027 against the reader's chart), the
 * document from [YearReportBuilder] (GPT-4o's writing when it is available, the on-device
 * template otherwise), and the pages from [ReportPdfRenderer].
 *
 * The paywall builds a [ReportDocument] itself and uses the document overloads. The older
 * [YearForecast2027Data] signatures are kept for other callers (the admin panel): they cast a
 * chart from the data's birth date (plus time and place when both are usable) and render the
 * template document.
 *
 * [facts] is CPU heavy the first time for a chart; it is cached per chart in memory. Never call
 * it, or anything that renders, on the main thread.
 */
object YearForecastPrintRenderer {

    /** Length of the old preview carousel. Kept for callers; the real length is [pageCount]. */
    const val TOTAL_PAGES = 28

    private val factsCache = ConcurrentHashMap<String, YearFacts>()

    private val BIRTH_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH)

    // ── Facts and documents ──────────────────────────────────────────────────

    /** The reader's locale as a BCP-47 tag the server accepts, e.g. "en-GB". */
    fun reportLocale(): String {
        val l = Locale.getDefault()
        val lang = l.language.takeIf { it.length in 2..3 } ?: "en"
        val country = l.country.takeIf { it.length == 2 }
        return if (country != null) "$lang-$country" else lang
    }

    private fun chartKey(chart: WesternChart, locale: String): String =
        listOf(
            chart.name,
            chart.birthDate.toString(),
            chart.hasBirthTime.toString(),
            chart.moonCertain.toString(),
            chart.rising?.longitude?.let { "%.3f".format(Locale.US, it) } ?: "-",
            WesternCharts.BODIES.joinToString(",") { b ->
                chart.placements[b]?.longitude?.let { "%.3f".format(Locale.US, it) } ?: "-"
            },
            locale,
        ).joinToString("|")

    /** "Your 2027" facts for [chart], cached per chart. CPU heavy on a miss: call off main. */
    fun facts(chart: WesternChart, locale: String = reportLocale()): YearFacts {
        val key = chartKey(chart, locale)
        factsCache[key]?.let { return it }
        val built = Year2027Facts.build(chart, locale)
        factsCache[key] = built
        return built
    }

    /** "Born 15 August 1996" material for the cover. */
    fun birthLabel(chart: WesternChart, birthPlace: String? = null): String {
        val date = chart.birthDate.format(BIRTH_FMT)
        val place = birthPlace?.trim().orEmpty()
        return if (chart.hasBirthTime && place.isNotEmpty()) "$date in $place" else date
    }

    fun document(facts: YearFacts, prose: YearProse?, birthLabel: String): ReportDocument =
        YearReportBuilder.build(facts, prose, birthLabel)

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
        minSections = YearReportBuilder.MIN_SECTIONS,
        availableData = YearReportBuilder.availableData(),
    )

    fun exportPdf(
        context: Context,
        doc: ReportDocument,
        stock: PosterStock,
        size: PosterSize = PosterSize.Small,
    ): File? = when (val r = renderResult(context, doc, stock, size)) {
        is ReportPdfRenderer.Result.Success -> r.output.file
        is ReportPdfRenderer.Result.Failure -> {
            android.util.Log.e("YearForecastRenderer", "PDF export failed: ${r.reason}")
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
        data: YearForecast2027Data,
        stock: PosterStock,
        widthPx: Int,
        pageNumber: Int = 1,
    ): Bitmap {
        val doc = legacyDocument(data)
            ?: return renderPreview(unavailableDocument(data), stock, widthPx, 1)
        return renderPreview(doc, stock, widthPx, pageNumber)
    }

    /** Real page count for a given report, cover and colophon included. */
    fun pageCount(data: YearForecast2027Data, stock: PosterStock = PosterStock.Ivory): Int {
        val doc = legacyDocument(data) ?: return 0
        return pageCount(doc, stock)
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
     * A failure here must never be surfaced as "buy it again".
     */
    fun renderResult(
        context: Context,
        data: YearForecast2027Data,
        stock: PosterStock,
        size: PosterSize = PosterSize.Small,
    ): ReportPdfRenderer.Result {
        val doc = legacyDocument(data)
            ?: return ReportPdfRenderer.Result.Failure(
                "We could not read your birth date, so this year-reading was not generated. " +
                    "Your purchase is unaffected. Correct the date and try again.",
                retryable = true,
            )
        return renderResult(context, doc, stock, size)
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

    /**
     * The chart behind a [YearForecast2027Data]: its real birth date, and its birth time and
     * place when both are usable (a blocking place lookup, so never on the main thread).
     * Null when the date cannot be read; nothing is ever substituted for it.
     */
    private fun legacyChart(data: YearForecast2027Data): WesternChart? {
        val (d, m, y) = CompatibilityPrintRenderer.parseBirthDate(data.birthDate) ?: return null
        val date = runCatching { LocalDate.of(y, m, d) }.getOrNull() ?: return null
        val name = data.userName.trim()
        if (data.birthTime.isNotBlank() && data.birthPlace.isNotBlank()) {
            val profile = UserProfile(
                name = name,
                birthDay = d,
                birthMonth = m,
                birthYear = y.toString(),
                birthTime = data.birthTime,
                birthPlace = data.birthPlace,
            )
            runCatching { kotlinx.coroutines.runBlocking { WesternCharts.castProfile(profile) } }
                .getOrNull()
                ?.let { return it }
        }
        return runCatching { WesternCharts.castDate(name, date) }.getOrNull()
    }

    private fun legacyDocument(data: YearForecast2027Data): ReportDocument? {
        val chart = legacyChart(data) ?: return null
        val f = runCatching { facts(chart) }.getOrNull() ?: return null
        return document(f, null, birthLabel(chart, data.birthPlace))
    }

    /** A one-section document explaining why no report could be produced (preview only). */
    private fun unavailableDocument(data: YearForecast2027Data): ReportDocument =
        ReportDocument(
            kind = ReportDocument.Kind.YEAR_AHEAD,
            fileTitle = "Orbitara_Your_2027_Unavailable.pdf",
            cover = ReportDocument.Cover(
                title = "Not yet ready",
                subtitle = "We need a readable birth date before this year-reading can be calculated.",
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
            frameNote = "Calculated by Orbitara from your birth details.",
        )

    /** Letter for the standard size, A4 for anything larger. */
    private fun pageFor(size: PosterSize): ReportPage = when (size) {
        PosterSize.Small -> ReportPage.Letter
        else -> ReportPage.A4
    }
}
