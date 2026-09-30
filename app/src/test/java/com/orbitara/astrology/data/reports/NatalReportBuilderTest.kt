package com.orbitara.astrology.data.reports

import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.utils.report.Block
import com.orbitara.astrology.utils.report.ReportDocument
import com.orbitara.astrology.utils.report.ReportValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NatalReportBuilderTest {

    private fun planet(name: String, sign: String, house: Int, retro: Boolean = false) =
        PlanetPosition(name = name, rasiName = sign, house = house, isRetrograde = retro)

    private val chart = NatalChartData(
        planets = listOf(
            planet("Sun", "Simha", 10),
            planet("Moon", "Karka", 9),
            planet("Mercury", "Kanya", 11, retro = true),
            planet("Venus", "Mithuna", 9),
            planet("Mars", "Mesha", 7),
            planet("Jupiter", "Meena", 5),
            planet("Saturn", "Kumbha", 4),
            planet("Rahu", "Makara", 3),
            planet("Ketu", "Karka", 9),
            planet("Ascendant", "Vrischika", 1),
        ),
        moonSign = "Karka",
        ascendant = "Vrischika",
        sunSign = "Simha",
    )

    private val profile = UserProfile(
        name = "Aria Shah",
        birthDay = 15,
        birthMonth = 8,
        birthYear = "1996",
        birthTime = "07:45",
        birthPlace = "Pune",
    )

    private fun text(doc: ReportDocument): String = doc.sections.flatMap { s ->
        listOf(s.title, s.eyebrow.orEmpty()) + s.blocks.map { b ->
            when (b) {
                is Block.Paragraph -> b.text
                is Block.Callout -> b.title + " " + b.body
                is Block.DefinitionList -> b.items.joinToString(" ") { it.first + " " + it.second }
                is Block.DataTable -> b.rows.joinToString(" ") { it.first + " " + it.second }
                is Block.SubHeading -> b.text
                else -> ""
            }
        }
    }.joinToString("\n")

    @Test
    fun `a full chart builds a document that passes the report integrity checks`() {
        val doc = NatalReportBuilder.build(profile, chart)
        assertNotNull(doc)
        doc!!
        val validation = ReportValidator.validate(doc, NatalReportBuilder.MIN_SECTIONS, emptySet())
        assertTrue("Validation blockers:\n${validation.summary()}", validation.ok)
        assertEquals(ReportDocument.Kind.NATAL_CHART, doc.kind)
        assertEquals("Orbitara_Birth_Chart_Aria_Shah.pdf", doc.fileTitle)
    }

    @Test
    fun `every readable planet gets its own page and both halves of the houses are covered`() {
        val doc = NatalReportBuilder.build(profile, chart)!!
        val ids = doc.sections.map { it.id }
        listOf("sun", "moon", "mercury", "venus", "mars", "jupiter", "saturn", "rahu", "ketu").forEach {
            assertTrue("missing page for $it", "planet-$it" in ids)
        }
        assertTrue("houses-1" in ids && "houses-2" in ids)
        assertTrue(doc.sections.filter { it.id.startsWith("planet-") }.all { it.startsOnNewPage })
    }

    @Test
    fun `Vedic sign names are read as their English signs`() {
        val all = text(NatalReportBuilder.build(profile, chart)!!)
        assertTrue(all.contains("Sun in Leo"))
        assertTrue(all.contains("Moon in Cancer"))
        assertFalse(all.contains("Simha"))
    }

    @Test
    fun `nothing is invented for planets without a real sign or house`() {
        val partial = chart.copy(planets = chart.planets + listOf(
            planet("Uranus", "", 4),
            planet("Neptune", "Makara", 0),
        ))
        val doc = NatalReportBuilder.build(profile, partial)!!
        val ids = doc.sections.map { it.id }
        assertFalse("planet-uranus" in ids)
        assertFalse("planet-neptune" in ids)
    }

    @Test
    fun `an unknown birth time says the houses are approximate and hides the rising sign`() {
        val doc = NatalReportBuilder.build(profile.copy(birthTime = ""), chart)!!
        val all = text(doc)
        assertTrue(all.contains("cast for noon"))
        assertFalse(doc.cover.stats.any { it.first == "Rising" })
    }

    @Test
    fun `a chart with almost no data is not turned into a report`() {
        val thin = chart.copy(planets = chart.planets.take(2))
        assertNull(NatalReportBuilder.build(profile, thin))
    }

    @Test
    fun `without a name the cover uses the Sun sign, never a placeholder`() {
        val doc = NatalReportBuilder.build(profile.copy(name = ""), chart)!!
        assertEquals("Leo Sun", doc.cover.subjectLine)
    }
}
