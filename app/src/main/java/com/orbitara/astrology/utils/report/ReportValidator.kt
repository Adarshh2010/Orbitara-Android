package com.orbitara.astrology.utils.report

/**
 * Pre-flight checks on a [ReportDocument], run before anything is rendered.
 *
 * ## What this is for
 *
 * The failure this guards against is not a crash. It is a *plausible* document: 26 pages that
 * open correctly, print correctly, and quietly lack the three sections the buyer most wanted,
 * because a builder hit a null and wrote around it. That failure is invisible in a PDF viewer
 * and obvious to the person who paid, which is the worst possible order.
 *
 * So the document is checked structurally while it is still data. A [Severity.BLOCKER] means
 * the file must not be delivered or charged for; a [Severity.WARNING] is recorded for the
 * developer and does not stop delivery.
 */
object ReportValidator {

    enum class Severity { BLOCKER, WARNING }

    data class Finding(val severity: Severity, val sectionId: String?, val message: String)

    data class Result(val findings: List<Finding>) {
        val blockers: List<Finding> get() = findings.filter { it.severity == Severity.BLOCKER }
        val warnings: List<Finding> get() = findings.filter { it.severity == Severity.WARNING }
        val ok: Boolean get() = blockers.isEmpty()

        fun summary(): String = when {
            findings.isEmpty() -> "OK - no findings"
            else -> findings.joinToString("\n") { "[${it.severity}] ${it.sectionId ?: "document"}: ${it.message}" }
        }
    }

    /** Minimum words before a section counts as written rather than stubbed. */
    private const val THIN_SECTION_WORDS = 45

    /**
     * @param minSections the page plan's floor. Both products are sold on their depth, so a
     *   document that came out short is a generation fault, not a short document.
     * @param availableData keys the builder was able to supply; a section requiring anything
     *   absent from this set is a blocker, because it means the builder interpreted data it
     *   did not have.
     */
    fun validate(
        doc: ReportDocument,
        minSections: Int,
        availableData: Set<String>,
    ): Result {
        val findings = mutableListOf<Finding>()

        if (doc.sections.size < minSections) {
            findings.add(Finding(
                Severity.BLOCKER, null,
                "Document has ${doc.sections.size} sections, plan requires at least $minSections.",
            ))
        }

        val ids = mutableSetOf<String>()
        for (s in doc.sections) {
            if (!ids.add(s.id)) {
                findings.add(Finding(Severity.WARNING, s.id, "Duplicate section id."))
            }
            if (s.blocks.isEmpty()) {
                findings.add(Finding(Severity.BLOCKER, s.id, "Section has no content blocks."))
            }
            if (s.title.isBlank()) {
                findings.add(Finding(Severity.BLOCKER, s.id, "Section has no title."))
            }
            val words = s.wordCount
            if (words < THIN_SECTION_WORDS && s.importance != ReportDocument.Section.Importance.SUPPORTING) {
                findings.add(Finding(
                    Severity.WARNING, s.id,
                    "Thin section: $words words (expected at least $THIN_SECTION_WORDS).",
                ))
            }
            val missing = s.requiredData.filterNot { availableData.contains(it) }
            if (missing.isNotEmpty()) {
                findings.add(Finding(
                    Severity.BLOCKER, s.id,
                    "Section interprets data that was never computed: ${missing.joinToString(", ")}.",
                ))
            }
        }

        if (doc.frameNote.isBlank()) {
            findings.add(Finding(
                Severity.BLOCKER, null,
                "Document does not declare its zodiac frame (tropical vs sidereal).",
            ))
        }
        if (doc.cover.title.isBlank() || doc.cover.subjectLine.isBlank()) {
            findings.add(Finding(Severity.BLOCKER, null, "Cover is incomplete."))
        }

        // Placeholder text that escaped a builder. Cheap to check, embarrassing to ship.
        // TODO/TBD are matched in capitals only ("todo" is ordinary Spanish and Portuguese), and
        // null/undefined only as a whole leftover token, not inside a sentence a writer chose.
        val placeholderPattern = Regex("(?i:lorem ipsum)|\\bTODO\\b|\\bTBD\\b|\\$\\{|^\\s*(?i:null|undefined)\\s*$|\\b(?i:null|undefined)[,.]?\\s*$")
        for (s in doc.sections) {
            for (b in s.blocks) {
                val text = when (b) {
                    is Block.Paragraph -> b.text
                    is Block.Callout -> b.title + " " + b.body
                    is Block.PullQuote -> b.text
                    else -> ""
                }
                if (text.isNotEmpty() && placeholderPattern.containsMatchIn(text)) {
                    findings.add(Finding(Severity.BLOCKER, s.id, "Section contains placeholder or unresolved text."))
                    break
                }
            }
        }

        return Result(findings)
    }

    /**
     * Post-layout check: the laid-out pages must account for every section that went in.
     *
     * Catches the specific regression this rewrite exists to end — content entering the
     * renderer and not arriving on a page. Compares block counts rather than text, because a
     * split paragraph legitimately becomes two blocks and must still be counted as present.
     */
    fun verifyLayout(doc: ReportDocument, pages: List<LaidOutPage>): Result {
        val findings = mutableListOf<Finding>()
        val placed = pages.sumOf { it.placements.size }
        val submitted = doc.toBlocks().count { it !is Block.PageBreak && it !is Block.SoftPageBreak && it !is Block.Space }
        if (placed < submitted) {
            findings.add(Finding(
                Severity.BLOCKER, null,
                "Layout dropped content: $submitted blocks submitted, $placed placed.",
            ))
        }
        if (pages.isEmpty()) {
            findings.add(Finding(Severity.BLOCKER, null, "Layout produced no pages."))
        }
        for (p in pages) {
            if (p.placements.isEmpty()) {
                findings.add(Finding(Severity.WARNING, null, "Page ${p.index} is empty."))
            }
        }
        return Result(findings)
    }
}
