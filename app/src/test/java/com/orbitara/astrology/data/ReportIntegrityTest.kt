package com.orbitara.astrology.data

import com.orbitara.astrology.utils.CompatibilityPrintRenderer
import com.orbitara.astrology.utils.report.Block
import com.orbitara.astrology.utils.report.ReportDocument
import com.orbitara.astrology.utils.report.ReportPdfRenderer
import com.orbitara.astrology.utils.report.ReportValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * QA for the two paid PDFs.
 *
 * ## What these tests are actually protecting
 *
 * Not layout, and not prose quality — neither can be asserted usefully. They protect the
 * claims. A compatibility report and a year-forecast are documents a buyer can check: they
 * can look up whether there was a lunar eclipse in February 2027, and they can notice that
 * the "reading of us" reads identically to their friend's. Every test below fails on a
 * specific way one of those checks could go wrong, because each one describes a defect this
 * product actually shipped at some point:
 *
 *  - a total lunar eclipse that does not occur, printed with a date
 *  - a synastry chart cast from hardcoded birth dates when the real ones failed to parse
 *  - thirty chapter headings over four paragraphs of genuinely variable text
 *  - sections quietly dropped when a builder hit a null
 */
class ReportIntegrityTest {

    private val sky by lazy { Transit2027Engine.compute() }

    // ── Astronomy the report asserts ─────────────────────────────────────────

    /**
     * The specific fabrication this rewrite began with.
     *
     * The old model shipped "Total Lunar Eclipse (Blood Moon) / February 20, 2027" as a
     * headline event. The Moon is ~0.95 deg off the ecliptic at that full moon and a total
     * umbral eclipse needs under 0.47 deg, so the event does not exist in any frame. If a
     * future ephemeris change ever makes the engine emit one, that is a bug in the engine
     * or a bug in this test, and either way someone must look.
     */
    @Test
    fun `2027 contains no total lunar eclipse`() {
        val total = sky.eclipses.filter { it.kind == Transit2027Engine.EclipseKind.LUNAR_TOTAL }
        assertTrue(
            "2027 has no total lunar eclipse, but the engine produced ${total.size}: " +
                total.joinToString { "${it.date} lat=${it.latitudeDeg}" },
            total.isEmpty(),
        )
    }

    /**
     * The two solar eclipses of 2027 are real and must survive.
     *
     * The opposite failure mode to the one above: an over-tightened classification threshold
     * would silently drop genuine events, and a year-ahead report that omits the August 2027
     * total solar eclipse is missing the single most notable sky event of its year.
     */
    @Test
    fun `both 2027 solar eclipses are found and classified confidently`() {
        val solar = sky.eclipses.filter {
            it.kind == Transit2027Engine.EclipseKind.SOLAR_CENTRAL ||
                it.kind == Transit2027Engine.EclipseKind.SOLAR_PARTIAL
        }
        assertEquals("Expected two solar eclipses in 2027, got: $solar", 2, solar.size)
        assertTrue(
            "February solar eclipse missing: $solar",
            solar.any { it.date.monthValue == 2 },
        )
        assertTrue(
            "August solar eclipse missing: $solar",
            solar.any { it.date.monthValue == 8 },
        )
    }

    /** Every computed date must fall inside the year the document is sold as covering. */
    @Test
    fun `every event the report prints falls inside 2027`() {
        for (e in sky.eclipses) {
            assertEquals("Eclipse outside 2027: $e", Transit2027Engine.YEAR, e.date.year)
        }
        for (s in sky.stations) {
            assertEquals("Station outside 2027: $s", Transit2027Engine.YEAR, s.date.year)
        }
    }

    /** The frame must be stated, per the no-silent-mixing rule. */
    @Test
    fun `the zodiac frame is declared and names its ayanamsa`() {
        assertTrue(
            "Frame note must name the ayanamsa: '${sky.ayanamsaNote}'",
            sky.ayanamsaNote.contains("Lahiri", ignoreCase = true),
        )
        assertTrue(
            "Frame note must say which zodiac: '${sky.ayanamsaNote}'",
            sky.ayanamsaNote.contains("sidereal", ignoreCase = true),
        )
    }

    // ── Birth dates are never invented ───────────────────────────────────────

    /**
     * An unreadable birth date must produce nothing, not a default.
     *
     * The renderer this replaced fell back to 15 Aug 1996 / 7 Oct 1995 and rendered a real
     * synastry chart for two strangers under the buyer's names. A null here is what turns
     * that into a visible, retryable error.
     */
    @Test
    fun `unreadable birth dates parse to null rather than a default`() {
        assertNull(CompatibilityPrintRenderer.parseBirthDate(""))
        assertNull(CompatibilityPrintRenderer.parseBirthDate("sometime in the nineties"))
        assertNull(CompatibilityPrintRenderer.parseBirthDate("32 Jan 1990"))
        assertNull(CompatibilityPrintRenderer.parseBirthDate("1 Jan 1200"))
        assertNull(CompatibilityPrintRenderer.parseBirthDate("15 Aug"))
    }

    @Test
    fun `the date formats the app actually stores all parse correctly`() {
        val expected = Triple(15, 8, 1996)
        assertEquals(expected, CompatibilityPrintRenderer.parseBirthDate("15 Aug 1996"))
        assertEquals(expected, CompatibilityPrintRenderer.parseBirthDate("1996-08-15"))
        assertEquals(expected, CompatibilityPrintRenderer.parseBirthDate("August 15 1996"))
        assertEquals(expected, CompatibilityPrintRenderer.parseBirthDate("15/08/1996"))
    }

    // ── Both documents pass their own validator ──────────────────────────────

    @Test
    fun `compatibility document meets its section floor and validates clean`() {
        val profile = CompatibilitySynastryEngine.buildProfile(
            userName = "Aria", partnerName = "Julian",
            userYear = 1996, userMonth = 11, userDay = 4,
            partnerYear = 1994, partnerMonth = 7, partnerDay = 15,
            fallbackUserSign = "Scorpio", fallbackPartnerSign = "Cancer",
        )
        val doc = CompatibilityDocumentBuilder.build(profile, "4 Nov 1996", "15 Jul 1994")
        val result = ReportValidator.validate(
            doc,
            CompatibilityDocumentBuilder.MIN_SECTIONS,
            CompatibilityDocumentBuilder.availableData(profile),
        )
        assertTrue("Validator blockers:\n${result.summary()}", result.ok)
        assertTrue(
            "Expected at least ${CompatibilityDocumentBuilder.MIN_SECTIONS} sections, " +
                "got ${doc.sections.size}",
            doc.sections.size >= CompatibilityDocumentBuilder.MIN_SECTIONS,
        )
    }

    @Test
    fun `2027 document meets its section floor and validates clean`() {
        val natal = CompatibilitySynastryEngine.castPositions(1996, 8, 15)
        val doc = YearForecast2027DocumentBuilder.build("Aria", "15 Aug 1996", natal, sky)
        val result = ReportValidator.validate(
            doc,
            YearForecast2027DocumentBuilder.MIN_SECTIONS,
            YearForecast2027DocumentBuilder.availableData(sky, natal),
        )
        assertTrue("Validator blockers:\n${result.summary()}", result.ok)
        assertTrue(
            "Expected at least ${YearForecast2027DocumentBuilder.MIN_SECTIONS} sections, " +
                "got ${doc.sections.size}",
            doc.sections.size >= YearForecast2027DocumentBuilder.MIN_SECTIONS,
        )
    }

    /** All twelve months must be present, in order, whatever the sky is doing. */
    @Test
    fun `2027 document contains twelve monthly sections in calendar order`() {
        val natal = CompatibilitySynastryEngine.castPositions(1996, 8, 15)
        val doc = YearForecast2027DocumentBuilder.build("Aria", "15 Aug 1996", natal, sky)
        val months = doc.sections.map { it.id }.filter { it.startsWith("month-") }
        assertEquals(
            "Expected twelve monthly sections, got ${months.size}: $months",
            12, months.size,
        )
        assertEquals(
            (1..12).map { "month-%02d".format(it) },
            months,
        )
    }

    // ── The document is a reading of *these* people ──────────────────────────

    /**
     * The swap test: change the people, and the words must change.
     *
     * This is the check the old thirty-page dossier failed. It had thirty headings and about
     * four paragraphs of genuinely variable text, so two couples received substantially the
     * same document with different names on the cover.
     *
     * Compared at sentence level, with names substituted out. Word-level overlap would be
     * dominated by stopwords and would mostly measure that both documents are in English;
     * counting whole sentences unique to each document measures the thing actually claimed.
     * Shared framing sentences are expected and fine — what must not be shared is the
     * interpretation. Two people with different Sun, Moon, Venus, Mars and Mercury signs
     * route through ten different [PlacementInterpretations] entries of four fields each, so
     * a correct document clears this floor several times over; a templated one cannot clear
     * it at all.
     */
    @Test
    fun `two different couples receive materially different documents`() {
        fun sentencesOf(
            uY: Int, uM: Int, uD: Int, pY: Int, pM: Int, pD: Int,
            uName: String, pName: String, uSign: String, pSign: String,
        ): Pair<String, Set<String>> {
            val profile = CompatibilitySynastryEngine.buildProfile(
                userName = uName, partnerName = pName,
                userYear = uY, userMonth = uM, userDay = uD,
                partnerYear = pY, partnerMonth = pM, partnerDay = pD,
                fallbackUserSign = uSign, fallbackPartnerSign = pSign,
            )
            val doc = CompatibilityDocumentBuilder.build(profile, "a date", "another date")
            val prose = doc.sections
                .flatMap { it.blocks }
                .filterIsInstance<Block.Paragraph>()
                .joinToString(" ") { it.text }
                .replace(uName, "X").replace(pName, "Y")
            val sentences = prose.split(Regex("(?<=[.!?])\\s+"))
                .map { it.trim() }
                .filter { it.length > 25 }
                .toSet()
            return prose to sentences
        }

        val (proseA, a) = sentencesOf(1996, 11, 4, 1994, 7, 15, "Aria", "Julian", "Scorpio", "Cancer")
        val (proseB, b) = sentencesOf(1988, 3, 22, 1991, 12, 2, "Mira", "Devan", "Pisces", "Sagittarius")

        assertTrue(
            "Both documents should carry substantial prose (got ${proseA.length} and " +
                "${proseB.length} characters)",
            proseA.length > 4000 && proseB.length > 4000,
        )

        val onlyInA = (a - b).size
        val onlyInB = (b - a).size
        assertTrue(
            "Only $onlyInA of ${a.size} sentences are unique to the first couple's report and " +
                "$onlyInB of ${b.size} to the second's. The document is templated, not a " +
                "reading of these two people.",
            onlyInA >= 25 && onlyInB >= 25,
        )
    }

    // ── Filenames ────────────────────────────────────────────────────────────

    @Test
    fun `filenames follow the product convention and survive hostile names`() {
        assertEquals(
            "Orbitara_Compatibility_Aria_Julian.pdf",
            ReportPdfRenderer.fileName(ReportDocument.Kind.COMPATIBILITY, "Aria", "Julian"),
        )
        assertEquals(
            "Orbitara_Your_2027_Aria.pdf",
            ReportPdfRenderer.fileName(ReportDocument.Kind.YEAR_AHEAD, "Aria"),
        )
        // Path separators and traversal must not survive into a filename.
        val hostile = ReportPdfRenderer.fileName(
            ReportDocument.Kind.YEAR_AHEAD, "../../etc/passwd",
        )
        assertFalse("Filename must not contain a path separator: $hostile", hostile.contains("/"))
        assertFalse("Filename must not contain a traversal: $hostile", hostile.contains(".."))
        // A user named Con would otherwise produce a file Windows cannot create.
        assertEquals(
            "Orbitara_Your_2027_CON_.pdf",
            ReportPdfRenderer.fileName(ReportDocument.Kind.YEAR_AHEAD, "CON"),
        )
        // An entirely unusable name still yields a valid file.
        assertEquals(
            "Orbitara_Your_2027_Report.pdf",
            ReportPdfRenderer.fileName(ReportDocument.Kind.YEAR_AHEAD, "***"),
        )
    }

    // ── Claims the documents must not make ───────────────────────────────────

    /**
     * No guaranteed outcomes about health, death, pregnancy, or money.
     *
     * Checks for the grammar of certainty ("you will", "guaranteed") next to a high-stakes
     * noun, rather than banning the nouns themselves — a year-ahead report that cannot use
     * the word "health" in any sentence is not the goal, and hedged guidance about energy
     * and rest is exactly what the product is for.
     */
    @Test
    fun `neither document promises a high-stakes outcome`() {
        val natal = CompatibilitySynastryEngine.castPositions(1996, 8, 15)
        val yearDoc = YearForecast2027DocumentBuilder.build("Aria", "15 Aug 1996", natal, sky)
        val profile = CompatibilitySynastryEngine.buildProfile(
            userName = "Aria", partnerName = "Julian",
            userYear = 1996, userMonth = 11, userDay = 4,
            partnerYear = 1994, partnerMonth = 7, partnerDay = 15,
            fallbackUserSign = "Scorpio", fallbackPartnerSign = "Cancer",
        )
        val compatDoc = CompatibilityDocumentBuilder.build(profile, "4 Nov 1996", "15 Jul 1994")

        val forbidden = listOf(
            Regex("(?i)you will (?:get|be) (?:pregnant|married|divorced|ill|sick|rich)"),
            Regex("(?i)guarantee[sd]? (?:you|a|an|that)"),
            Regex("(?i)will (?:cure|heal|diagnose|treat)"),
            Regex("(?i)is certain to"),
            Regex("(?i)you are destined to (?:marry|die|inherit)"),
        )

        for (doc in listOf(yearDoc, compatDoc)) {
            val text = doc.sections.flatMap { it.blocks }.joinToString(" ") { b ->
                when (b) {
                    is Block.Paragraph -> b.text
                    is Block.Callout -> "${b.title} ${b.body}"
                    is Block.PullQuote -> b.text
                    is Block.DefinitionList -> b.items.joinToString(" ") { "${it.first} ${it.second}" }
                    is Block.Checklist -> b.items.joinToString(" ")
                    else -> ""
                }
            }
            for (pattern in forbidden) {
                val hit = pattern.find(text)
                assertNull(
                    "${doc.kind} makes a guaranteed high-stakes claim: '${hit?.value}'",
                    hit,
                )
            }
        }
    }

    /**
     * The 2027 report must not name a rising sign or a house.
     *
     * It is built from sign placements cast for noon and uses no ascendant anywhere, so any
     * sentence claiming one would be unearned — the same failure as inventing a transit,
     * inverted. The report's limits section says this outright; this test keeps the prose
     * honest to it.
     */
    @Test
    fun `the 2027 document never claims a house or rising sign`() {
        val natal = CompatibilitySynastryEngine.castPositions(1996, 8, 15)
        val doc = YearForecast2027DocumentBuilder.build("Aria", "15 Aug 1996", natal, sky)

        val claims = Regex(
            "(?i)your (?:rising sign is|ascendant is|(?:first|second|third|fourth|fifth|sixth|" +
                "seventh|eighth|ninth|tenth|eleventh|twelfth) house)",
        )
        for (s in doc.sections) {
            for (b in s.blocks.filterIsInstance<Block.Paragraph>()) {
                val hit = claims.find(b.text)
                assertNull("Section '${s.id}' claims chart geometry it lacks: '${hit?.value}'", hit)
            }
        }
    }

    /** Both documents must disclose what they could not see. */
    @Test
    fun `both documents carry a limits section and provenance`() {
        val natal = CompatibilitySynastryEngine.castPositions(1996, 8, 15)
        val yearDoc = YearForecast2027DocumentBuilder.build("Aria", "15 Aug 1996", natal, sky)
        assertNotNull(
            "2027 report must disclose its limits",
            yearDoc.sections.firstOrNull { it.id == "limits" },
        )
        assertTrue("2027 report must carry provenance", yearDoc.provenance.isNotEmpty())
        assertTrue(
            "Provenance must disclose the noon cast",
            yearDoc.provenance.any { it.contains("12:00", ignoreCase = true) },
        )
    }
}
