package com.orbitara.astrology.data.reports

import android.content.Context
import com.orbitara.astrology.utils.report.Block
import com.orbitara.astrology.utils.report.ReportDocument
import com.orbitara.astrology.utils.report.ReportValidator
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

internal object ReportArchive {
    private const val FOLDER = "report_editions"
    private const val MAX_BYTES = 2_097_152L
    private val idPattern = Regex("[a-f0-9]{32}")
    private val lock = Any()
    private val json = Json { ignoreUnknownKeys = true }
    private val reportQuestion = Regex("\\b(?:reports?|forecasts?)\\b", RegexOption.IGNORE_CASE)
    private val yearQuestion = Regex("\\b(?:2027|year ahead|annual|forecasts?)\\b", RegexOption.IGNORE_CASE)
    private val compatibilityQuestion = Regex("\\b(?:compatibility|synastry)\\b", RegexOption.IGNORE_CASE)
    private val reportAreas = listOf(
        "work" to Regex("\\b(?:career|job|work|promotion|interview|role|business)\\b", RegexOption.IGNORE_CASE),
        "money" to Regex("\\b(?:money|income|salary|finances?|savings|wealth)\\b", RegexOption.IGNORE_CASE),
        "love" to Regex("\\b(?:love|relationships?|marriage|partner|dating)\\b", RegexOption.IGNORE_CASE),
    )

    @Serializable
    internal data class Entry(
        val id: String,
        val owner: String,
        val savedAt: Long,
        val document: ReportDocument,
        val availableData: Set<String>,
    )

    fun list(context: Context, session: ReportWriting.Session): List<Entry> = synchronized(lock) {
        if (!session.isCurrent()) return@synchronized emptyList()
        val entries = folder(context, session).listFiles().orEmpty()
            .filter { it.extension == "json" && idPattern.matches(it.nameWithoutExtension) }
            .mapNotNull { read(it, session.owner) }
            .sortedByDescending { it.savedAt }
        if (session.isCurrent()) entries else emptyList()
    }

    /** The closest prior interpretation, loaded locally for relevant Ask requests only. */
    fun askContext(context: Context, session: ReportWriting.Session, question: String): String = synchronized(lock) {
        if (!session.isCurrent()) return@synchronized ""
        val reports = sequence {
            yieldAll(folder(context, session).listFiles().orEmpty()
                .asSequence()
                .filter { it.extension == "json" && idPattern.matches(it.nameWithoutExtension) }
                .sortedByDescending { it.lastModified() }
                .mapNotNull { read(it, session.owner)?.document })
        }
        askExcerpt(question, reports).takeIf { session.isCurrent() }.orEmpty()
    }

    internal fun askExcerpt(question: String, reports: Sequence<ReportDocument>): String {
        val area = reportAreas.firstOrNull { (_, pattern) -> pattern.containsMatchIn(question) }?.first
        val asksAboutReport = reportQuestion.containsMatchIn(question)
        if (!asksAboutReport && area == null) return ""

        val kind = when {
            asksAboutReport && compatibilityQuestion.containsMatchIn(question) -> ReportDocument.Kind.COMPATIBILITY
            asksAboutReport && yearQuestion.containsMatchIn(question) -> ReportDocument.Kind.YEAR_AHEAD
            else -> ReportDocument.Kind.NATAL
        }
        val sectionId = when (kind) {
            ReportDocument.Kind.NATAL -> area?.let { "area_$it" }
            ReportDocument.Kind.YEAR_AHEAD -> area?.let { "area-$it" }
            ReportDocument.Kind.COMPATIBILITY -> "opening"
        }
        val report = reports.firstOrNull { it.kind == kind } ?: return ""
        val sections = listOfNotNull(sectionId, "opening", "glance").distinct()
        val (section, excerpt) = sections.firstNotNullOfOrNull { id ->
            val section = report.sections.firstOrNull { it.id == id } ?: return@firstNotNullOfOrNull null
            val paragraph = section.blocks.filterIsInstance<Block.Paragraph>()
                .firstOrNull { it.text.isNotBlank() } ?: return@firstNotNullOfOrNull null
            section to paragraph.text.trim().take(500).trimEnd()
        } ?: return ""
        val subject = if (kind == ReportDocument.Kind.COMPATIBILITY) {
            report.cover.subjectLine.trim().take(100).let { if (it.isEmpty()) "" else " ($it)" }
        } else ""
        return "Saved report context (prior interpretation): ${report.cover.title.take(80)}$subject / ${section.title.take(80)}\n$excerpt"
    }

    /** Call after the server returns writing and the document is complete. */
    fun save(
        context: Context,
        session: ReportWriting.Session,
        id: String,
        document: ReportDocument,
        availableData: Set<String>,
    ): Boolean {
        if (!session.isCurrent() || !idPattern.matches(id) || !validFileName(document.fileTitle) ||
            !isComplete(document, availableData)
        ) return false
        return synchronized(lock) {
            if (!session.isCurrent()) return@synchronized false
            runCatching {
                val dir = folder(context, session)
                val file = File(dir, "$id.json")
                val previous = read(file, session.owner)
                if (previous?.document == document && previous.availableData == availableData) {
                    return@runCatching true
                }
                val firstSave = previous == null
                val entry = Entry(id, session.owner, System.currentTimeMillis(), document, availableData)
                val bytes = json.encodeToString(entry).toByteArray(Charsets.UTF_8)
                if (bytes.size > MAX_BYTES) return@runCatching false
                check(dir.isDirectory || dir.mkdirs())
                val pending = File.createTempFile("edition-", ".tmp", dir)
                try {
                    pending.writeBytes(bytes)
                    val saved = session.isCurrent() && pending.renameTo(file)
                    // A new purchase: its PDF goes to the reader's email too, once.
                    if (saved && firstSave) ReportMailer.sendInBackground(context, document, availableData)
                    saved
                } finally {
                    pending.delete()
                }
            }.getOrDefault(false)
        }
    }

    fun clear(context: Context) {
        synchronized(lock) { File(context.filesDir, FOLDER).deleteRecursively() }
    }

    fun minimumSections(kind: ReportDocument.Kind): Int = when (kind) {
        ReportDocument.Kind.COMPATIBILITY -> CompatReportBuilder.MIN_SECTIONS
        ReportDocument.Kind.YEAR_AHEAD -> YearReportBuilder.MIN_SECTIONS
        ReportDocument.Kind.NATAL -> NatalReportBuilder.MIN_SECTIONS
    }

    private fun isComplete(document: ReportDocument, availableData: Set<String>): Boolean {
        val required = when (document.kind) {
            ReportDocument.Kind.COMPATIBILITY -> setOf(
                "glance", "flows", "opening", "attraction", "feelings", "talking",
                "love", "friction", "long-run", "together", "questions", "letter",
            )
            ReportDocument.Kind.YEAR_AHEAD -> setOf(
                "glance", "key-dates", "opening", "threads", "area-love", "area-work",
                "area-money", "area-growth", "priorities", "letter",
            ) + (1..12).map { "month-${it.toString().padStart(2, '0')}" }
            ReportDocument.Kind.NATAL -> setOf(
                "glance", "big_three", "balance", "gifts", "planet_sun", "area_love",
                "area_work", "area_money", "letter",
            )
        }
        val ids = document.sections.map { it.id }.toSet()
        return ids.size == document.sections.size && ids.containsAll(required) &&
            ReportValidator.validate(document, minimumSections(document.kind), availableData).ok
    }

    private fun folder(context: Context, session: ReportWriting.Session): File {
        val ownerKey = MessageDigest.getInstance("SHA-256")
            .digest(session.owner.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(context.filesDir, "$FOLDER/$ownerKey")
    }

    private fun validFileName(name: String): Boolean =
        name.endsWith(".pdf", ignoreCase = true) && '/' !in name && '\\' !in name

    private fun read(file: File, owner: String): Entry? = runCatching {
        if (file.length() !in 1..MAX_BYTES) return@runCatching null
        json.decodeFromString<Entry>(file.readText()).takeIf {
            it.owner == owner && it.id == file.nameWithoutExtension && validFileName(it.document.fileTitle)
        }
    }.getOrNull()
}
