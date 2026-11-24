package com.orbitara.astrology.utils.report

import kotlinx.serialization.Serializable

/**
 * The structured content model for a long-form report.
 *
 * ## Why a model, and not a string
 *
 * Section 59 of the product brief is explicit: the report must not be built as one giant
 * string. The reason is not tidiness. A report assembled as text can only be rendered — it
 * cannot be *checked*. There is no way to ask a string "did every section survive?", "is any
 * section empty?", "does the placement this paragraph interprets actually exist in the source
 * data?". A [ReportDocument] can be asked all three before a single page is drawn, which is
 * what the QA stage ([ReportValidator]) does.
 *
 * Each [Section] also declares the [requiredData] it depends on. A builder that cannot supply
 * a datum — a missing birth time, an uncomputed aspect — omits the section rather than
 * writing around the gap, and the validator can see the omission was deliberate. This is the
 * structural half of the data-integrity rule: the prose half (never interpret past the data)
 * lives in the builders, but the model is what makes the prose half auditable.
 */
@Serializable
data class ReportDocument(
    val kind: Kind,
    val fileTitle: String,
    val cover: Cover,
    val sections: List<Section>,
    /** The astrological frame, stated so a reader can see it (§44). */
    val frameNote: String,
    /** Provenance: what was computed vs. assumed, surfaced in a closing colophon. */
    val provenance: List<String> = emptyList(),
) {
    enum class Kind { COMPATIBILITY, YEAR_AHEAD, NATAL }

    @Serializable
    data class Cover(
        val title: String,
        val subtitle: String,
        val subjectLine: String,
        val dateLine: String,
        val eyebrow: String,
        /**
         * Engraving keys for the cover's hero plate (see [ReportArt.KEYS]): one for the year
         * report (the reader's Sun sign), two for compatibility (both Sun signs, drawn facing).
         * Unknown keys draw nothing.
         */
        val plates: List<String> = emptyList(),
        /** Small label/value facts set in a row on the cover, e.g. "Sun" to "Leo". */
        val stats: List<Pair<String, String>> = emptyList(),
    )

    /**
     * One section of the report.
     *
     * @param importance ranks a section for the validator's "core sections present" check and
     *   for any future length budgeting. It never causes a section to be dropped — every
     *   declared section is rendered — it only distinguishes the spine of the document from
     *   its supporting material.
     */
    @Serializable
    data class Section(
        val id: String,
        val title: String,
        val eyebrow: String? = null,
        val subtitle: String? = null,
        val blocks: List<Block>,
        val importance: Importance = Importance.STANDARD,
        val startsOnNewPage: Boolean = false,
        val requiredData: List<String> = emptyList(),
        /** Engraving key drawn faintly behind the top of this section's opening page. */
        val plate: String? = null,
    ) {
        enum class Importance { CORE, STANDARD, SUPPORTING }

        /** Approximate word count, for the QA "no thin section" check. */
        val wordCount: Int
            get() = blocks.sumOf { b ->
                when (b) {
                    is Block.Paragraph -> b.text.split(Regex("\\s+")).count { it.isNotBlank() }
                    is Block.Callout -> (b.title + " " + b.body).split(Regex("\\s+")).count { it.isNotBlank() }
                    is Block.DefinitionList -> b.items.sumOf { (l, v) -> (l + " " + v).split(Regex("\\s+")).count { w -> w.isNotBlank() } }
                    is Block.PullQuote -> b.text.split(Regex("\\s+")).count { it.isNotBlank() }
                    is Block.Checklist -> b.items.sumOf { it.split(Regex("\\s+")).count { w -> w.isNotBlank() } }
                    is Block.TwoUp -> (b.leftItems + b.rightItems).sumOf { it.split(Regex("\\s+")).count { w -> w.isNotBlank() } }
                    else -> 0
                }
            }
    }

    /** Flatten sections into a single block stream for the layout engine. */
    fun toBlocks(): List<Block> {
        val out = mutableListOf<Block>()
        for ((i, s) in sections.withIndex()) {
            // A chapter opens a fresh page only when the current one is more than half used;
            // otherwise it follows on with generous air. Hard breaks left most pages two thirds
            // empty, because many chapters are a single paragraph and a short list.
            if (s.startsOnNewPage && i != 0) out.add(Block.SoftPageBreak(0.5f))
            // Zero-height; flowBlocks pins it to whichever page the heading lands on.
            if (ReportArt.hasPlate(s.plate)) out.add(Block.Plate(s.plate!!))
            // No line under the title. A standfirst under every heading is the tell of generated
            // copy. The score is on the cover and in the opening paragraph; each month's New Moon
            // is the first row of its list.
            out.add(Block.Heading(s.title, eyebrow = s.eyebrow, subtitle = null))
            out.addAll(s.blocks)
            if (i != sections.lastIndex) out.add(Block.Space(28f))
        }
        return out
    }
}
