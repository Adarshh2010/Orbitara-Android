package com.orbitara.astrology.data.reports

import android.content.Context
import com.orbitara.astrology.utils.report.Block
import com.orbitara.astrology.utils.report.ReportDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class ReportArchiveTest {
    @get:Rule val files = TemporaryFolder()

    private val context: Context by lazy {
        mock(Context::class.java).also { `when`(it.filesDir).thenReturn(files.root) }
    }
    private val reader = ReportWriting.Session("reader") { true }
    private val data = setOf("placements")

    @Test fun `every report type preserves the original chapters for offline reopening`() {
        val editions = ReportDocument.Kind.entries.mapIndexed { index, kind ->
            val document = report(kind, "Asha, edition ${index + 1}")
            assertTrue(ReportArchive.save(context, reader, key(index), document, data))
            document
        }
        val saved = ReportArchive.list(context, reader)
        assertEquals(editions.toSet(), saved.map { it.document }.toSet())
        assertTrue(saved.all { it.availableData == data })
        assertTrue(ReportArchive.list(context, ReportWriting.Session("another reader") { true }).isEmpty())
    }

    @Test fun `a refreshed edition replaces only its own saved report`() {
        val original = report(ReportDocument.Kind.NATAL, "Asha")
        assertTrue(ReportArchive.save(context, reader, key(1), original, data))
        val updated = original.copy(cover = original.cover.copy(subtitle = "Updated opening"))
        assertTrue(ReportArchive.save(context, reader, key(1), updated, data))
        assertEquals(listOf(updated), ReportArchive.list(context, reader).map { it.document })
    }

    @Test fun `Ask selects a relevant chapter and limits the report excerpt`() {
        val natal = report(ReportDocument.Kind.NATAL, "Asha")
        val work = natal.sections.first { it.id == "area_work" }
            .copy(title = "Career", blocks = listOf(Block.Paragraph("Work detail ".repeat(80))))
        val revised = natal.copy(sections = natal.sections.map { if (it.id == work.id) work else it })
        val compat = report(ReportDocument.Kind.COMPATIBILITY, "Asha and Sam")
        val year = report(ReportDocument.Kind.YEAR_AHEAD, "Asha").let {
            it.copy(cover = it.cover.copy(title = "2027 Forecast"))
        }
        val reports = sequenceOf(compat, year, revised)

        val excerpt = ReportArchive.askExcerpt("Will I get a promotion?", reports)
        assertTrue(excerpt.startsWith("Saved report context (prior interpretation): Your report / Career\nWork detail"))
        assertTrue(excerpt.substringAfter('\n').length <= 500)
        assertFalse(excerpt.contains("Sam"))
        assertTrue(ReportArchive.askExcerpt("What does my compatibility report say?", reports).contains("Asha and Sam"))
        assertTrue(ReportArchive.askExcerpt("What does my 2027 forecast say about love?", reports).contains("2027 Forecast"))
        assertEquals("", ReportArchive.askExcerpt("What is my moon sign?", reports))
    }

    @Test fun `previews and data for an ended session cannot be archived`() {
        val document = report(ReportDocument.Kind.YEAR_AHEAD, "Asha")
        val preview = document.copy(sections = document.sections.take(2))
        val ended = ReportWriting.Session(reader.owner) { false }
        assertFalse(ReportArchive.save(context, reader, key(1), preview, data))
        val missingMonth = document.copy(sections = document.sections.filterNot { it.id == "month-12" })
        assertFalse(ReportArchive.save(context, reader, key(1), missingMonth, data))
        assertFalse(ReportArchive.save(context, reader, key(2), document, emptySet()))
        assertFalse(ReportArchive.save(context, ended, key(3), document, data))
        assertTrue(ReportArchive.list(context, reader).isEmpty())
        assertTrue(ReportArchive.save(context, reader, key(4), document, data))
        assertTrue(ReportArchive.list(context, ended).isEmpty())
        ReportArchive.clear(context)
        assertTrue(ReportArchive.list(context, reader).isEmpty())
    }

    private fun key(index: Int) = index.toString(16).padStart(32, '0')

    private fun report(kind: ReportDocument.Kind, subject: String): ReportDocument {
        val rows = listOf("Sun" to "Leo", "Date" to "July 18")
        val blocks = listOf(
            Block.Paragraph("Your Sun describes where you want to take the lead.", lead = true),
            Block.Paragraph("Notice what gives you a sense of momentum.", italic = true),
            Block.SubHeading("The coming month"),
            Block.Callout("One small step", "Follow up on the conversation you have been putting off."),
            Block.PullQuote("You get to set the pace.", "Closing letter"),
            Block.Checklist(listOf("Take a pause", "Write down what you want"), "Try this"),
            Block.DefinitionList(rows),
            Block.DataTable("Placement" to "Detail", rows, monoValue = true),
            Block.TwoUp("Strengths", listOf("Courage"), "Growth", listOf("Patience")),
            Block.Space(14f),
        )
        val chapters = when (kind) {
            ReportDocument.Kind.COMPATIBILITY -> "glance flows opening attraction feelings talking love friction long-run together questions letter"
                .split(' ')
            ReportDocument.Kind.YEAR_AHEAD -> "glance key-dates opening threads area-love area-work area-money area-growth priorities letter"
                .split(' ') + (1..12).map { "month-${it.toString().padStart(2, '0')}" }
            ReportDocument.Kind.NATAL -> "glance big_three balance gifts planet_sun area_love area_work area_money letter"
                .split(' ')
        }
        return ReportDocument(
            kind = kind,
            fileTitle = "orbitara.pdf",
            cover = ReportDocument.Cover("Your report", "A complete edition", subject, "July 18", "Chart", stats = rows),
            sections = chapters.mapIndexed { index, chapter ->
                ReportDocument.Section(
                    id = chapter,
                    title = "Chapter ${index + 1}",
                    blocks = blocks,
                    requiredData = listOf("placements"),
                )
            },
            frameNote = "Western tropical zodiac.",
            provenance = listOf("Drawn from your confirmed birth details."),
        )
    }
}
