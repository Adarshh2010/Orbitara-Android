package com.orbitara.astrology.utils

import android.content.Context
import android.util.Log
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.birthDateOrNull
import com.orbitara.astrology.data.forBirthChart
import com.orbitara.astrology.data.hasUnknownBirthTime
import com.orbitara.astrology.data.reports.NatalFacts
import com.orbitara.astrology.data.reports.NatalFactsBuilder
import com.orbitara.astrology.data.reports.NatalProseParser
import com.orbitara.astrology.data.reports.NatalReportBuilder
import com.orbitara.astrology.data.reports.ReportArchive
import com.orbitara.astrology.data.reports.ReportWriting
import com.orbitara.astrology.data.westernView
import com.orbitara.astrology.utils.report.ReportDocument
import com.orbitara.astrology.utils.report.ReportPage
import com.orbitara.astrology.utils.report.ReportTheme
import com.orbitara.astrology.utils.report.ReportValidator
import com.orbitara.astrology.utils.report.flowBlocks
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    private val birthDateFormat = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH)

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

    private fun usable(
        doc: ReportDocument,
        availableData: Set<String>,
        printStock: PosterStock?,
    ): Boolean = runCatching {
        val check = ReportValidator.validate(doc, NatalReportBuilder.MIN_SECTIONS, availableData)
        if (!check.ok) {
            Log.w(TAG, "Reading refused:\n${check.summary()}")
            return@runCatching false
        }
        val stock = printStock ?: return@runCatching true
        val theme = ReportTheme(stock, ReportPage.A4, romance = false)
        val pages = flowBlocks(theme, doc.toBlocks())
        ReportValidator.verifyLayout(doc, pages).ok
    }.getOrElse { Log.w(TAG, "Reading layout failed", it); false }

    internal data class PreparedReading(
        val facts: NatalFacts,
        val birthLine: String,
        val library: ReportDocument?,
        val availableData: Set<String>,
    )

    internal fun prepareReading(
        profile: UserProfile,
        chart: NatalChartData,
        printStock: PosterStock? = null,
    ): PreparedReading? {
        val birthDate = profile.birthDateOrNull()
        val usableChart = chart.forBirthChart(birthDate, profile.hasUnknownBirthTime()).westernView(birthDate)
        val facts = NatalFactsBuilder.build(profile, usableChart) ?: return null
        val birthLine = birthDate?.format(birthDateFormat).orEmpty()
        val available = NatalReportBuilder.availableData(facts)
        val library = runCatching { NatalReportBuilder.build(facts, null, birthLine) }
            .onFailure { Log.e(TAG, "Library reading failed", it) }
            .getOrNull()
            ?.takeIf { usable(it, available, printStock) }
        return PreparedReading(facts, birthLine, library, available)
    }

    internal suspend fun personalReading(
        context: Context,
        profile: UserProfile,
        prepared: PreparedReading,
        session: ReportWriting.Session,
        printStock: PosterStock? = null,
    ): ReportDocument? {
        val factsJson = prepared.facts.toJson(profile)
        val written = ReportWriting.fetch(context, ReportWriting.Kind.NATAL, factsJson, session)
            as? ReportWriting.Result.Written ?: return null
        if (!session.isCurrent()) return null
        val document = runCatching {
            val prose = NatalProseParser.parse(written.prose)
            NatalReportBuilder.build(prepared.facts, prose, prepared.birthLine)
        }.getOrNull()?.takeIf { usable(it, prepared.availableData, printStock) } ?: return null
        withContext(Dispatchers.IO) {
            val id = ReportWriting.keyFor(ReportWriting.Kind.NATAL, factsJson)
            ReportArchive.save(context, session, id, document, prepared.availableData)
        }
        return document.takeIf { session.isCurrent() }
    }

    /** Builds the PDF reading from personal writing when available and the placement library otherwise. */
    suspend fun buildReading(
        context: Context,
        profile: UserProfile,
        chart: NatalChartData,
        stock: PosterStock = PosterStock.Ivory,
    ): ChartPrintRenderer.NatalReading? {
        val session = ReportWriting.session()
        val prepared = runCatching { prepareReading(profile, chart, stock) }.getOrNull() ?: return null
        val personal = session?.let { personalReading(context, profile, prepared, it, stock) }
        if (session?.isCurrent?.invoke() == false) return null
        val primary = personal ?: prepared.library ?: return null
        return ChartPrintRenderer.NatalReading(
            document = primary,
            availableData = prepared.availableData,
            libraryDocument = prepared.library?.takeIf { primary !== it },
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
