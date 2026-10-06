package com.orbitara.astrology.utils

import android.content.Context
import android.util.Log
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.birthDateOrNull
import com.orbitara.astrology.data.hasUnknownBirthTime
import com.orbitara.astrology.data.reports.NatalFactsBuilder
import com.orbitara.astrology.data.reports.NatalProseParser
import com.orbitara.astrology.data.reports.NatalReportBuilder
import com.orbitara.astrology.data.reports.ReportWriting
import com.orbitara.astrology.data.westernView
import com.orbitara.astrology.utils.report.ReportDocument
import com.orbitara.astrology.utils.report.ReportPage
import com.orbitara.astrology.utils.report.ReportTheme
import com.orbitara.astrology.utils.report.ReportValidator
import com.orbitara.astrology.utils.report.flowBlocks

/**
 * The natal report as one downloadable file: the chart cover (wheel + Big Three), then the
 * written report — a chapter per planet and the Ascendant, the twelve houses, aspects,
 * strengths and growth, and a closing letter.
 *
 * Shared by the Profile download icon and the print studio so both produce the same
 * multi-page file. The reading is pre-checked here (validation + a dry layout pass) so a
 * document that would be refused at render time is swapped for the library-written version
 * instead of silently leaving the buyer with the wheel page alone.
 */
object NatalReportExport {

    private const val TAG = "NatalReportExport"

    /** The one-tap spec: A-series proportions, so the cover matches the A4 pages after it. */
    fun spec(
        profile: UserProfile,
        chart: NatalChartData,
        chartStyle: String,
        latitude: Double?,
        longitude: Double?,
        size: PosterSize = PosterSize.A2,
        stock: PosterStock = PosterStock.Ivory,
    ): PosterSpec? {
        val birthDate = ChartPrintRenderer.formatBirthDate(profile) ?: return null
        return PosterSpec(
            name = profile.name,
            chart = chart,
            style = chartStyle,
            size = size,
            stock = stock,
            birthDate = birthDate,
            birthTime = ChartPrintRenderer.formatBirthTime(profile),
            birthPlace = profile.birthPlace,
            latitude = latitude,
            longitude = longitude,
            hasExactBirthTime = !profile.hasUnknownBirthTime(),
            birthLocalDate = profile.birthDateOrNull(),
        )
    }

    /** True when [doc] passes the same checks [com.orbitara.astrology.utils.report.ReportPdfRenderer.appendTo] runs. */
    private fun renderable(doc: ReportDocument, availableData: Set<String>, stock: PosterStock): Boolean = runCatching {
        val check = ReportValidator.validate(doc, NatalReportBuilder.MIN_SECTIONS, availableData)
        if (!check.ok) {
            Log.w(TAG, "Reading refused:\n${check.summary()}")
            return@runCatching false
        }
        val theme = ReportTheme(stock, ReportPage.A4, romance = false)
        val pages = flowBlocks(theme, doc.toBlocks())
        ReportValidator.verifyLayout(doc, pages).ok
    }.getOrElse { Log.w(TAG, "Reading layout failed", it); false }

    /**
     * Builds the written reading. Personal prose from /report-writing when it is available and
     * clean; Orbitara's own placement library otherwise. Returns null only when the chart has
     * no usable Sun placement. Suspends for the network; call from a background dispatcher.
     */
    suspend fun buildReading(
        context: Context,
        profile: UserProfile,
        chart: NatalChartData,
        stock: PosterStock = PosterStock.Ivory,
    ): ChartPrintRenderer.NatalReading? {
        val facts = runCatching {
            NatalFactsBuilder.build(profile, chart.westernView(profile.birthDateOrNull()))
        }.getOrNull() ?: return null
        val birthLine = ChartPrintRenderer.formatBirthDate(profile).orEmpty()
        val available = NatalReportBuilder.availableData(facts)

        val library = runCatching { NatalReportBuilder.build(facts, null, birthLine) }
            .onFailure { Log.e(TAG, "Library reading failed", it) }
            .getOrNull()
            ?.takeIf { renderable(it, available, stock) }

        val personal = runCatching {
            val written = ReportWriting.fetch(context, ReportWriting.Kind.NATAL, facts.toJson(profile))
            val prose = (written as? ReportWriting.Result.Written)?.let { NatalProseParser.parse(it.prose) }
                ?: return@runCatching null
            NatalReportBuilder.build(facts, prose, birthLine)
        }.getOrNull()?.takeIf { renderable(it, available, stock) }

        val primary = personal ?: library ?: return null
        return ChartPrintRenderer.NatalReading(
            document = primary,
            availableData = available,
            libraryDocument = library?.takeIf { primary !== it },
        )
    }

    /** Renders cover + report and saves it to Downloads. Blocking IO plus network. */
    suspend fun download(
        context: Context,
        profile: UserProfile,
        chart: NatalChartData,
        chartStyle: String,
        latitude: Double?,
        longitude: Double?,
    ): ChartPrintRenderer.DownloadOutcome {
        val spec = spec(profile, chart, chartStyle, latitude, longitude)
            ?: return ChartPrintRenderer.DownloadOutcome(
                result = SaveResult.Failed("Add your full birth date to download your report."),
                stagedFile = null,
            )
        val reading = buildReading(context, profile, chart, spec.stock)
        return ChartPrintRenderer.downloadPdfKeepingFile(context, spec, reading)
    }
}
