package com.orbitara.astrology.utils.report

/** Content only. Each platform measures and draws its own pages; no prose is rebuilt there. */
data class ReportDocument(
    val kind: Kind,
    val fileTitle: String,
    val cover: Cover,
    val sections: List<Section>,
    val frameNote: String,
    val provenance: List<String> = emptyList(),
) {
    enum class Kind { COMPATIBILITY, YEAR_AHEAD, NATAL }
    data class Cover(val title: String, val subtitle: String, val subjectLine: String, val dateLine: String,
        val eyebrow: String, val plates: List<String> = emptyList(), val stats: List<Pair<String, String>> = emptyList())
    data class Section(val id: String, val title: String, val eyebrow: String? = null, val subtitle: String? = null,
        val blocks: List<Block>, val importance: Importance = Importance.STANDARD, val startsOnNewPage: Boolean = false,
        val requiredData: List<String> = emptyList(), val plate: String? = null) {
        enum class Importance { CORE, STANDARD, SUPPORTING }
    }
}

sealed class Block {
    data class Paragraph(val text: String, val lead: Boolean = false, val italic: Boolean = false, val spaceAfter: Boolean = true) : Block()
    data class Checklist(val items: List<String>, val title: String? = null) : Block()
    data class DataTable(val rows: List<Pair<String, String>>, val header: Pair<String, String>? = null) : Block()
    data class DefinitionList(val items: List<Pair<String, String>>, val marker: Boolean = true) : Block()
    data class Callout(val title: String, val body: String, val eyebrow: String? = null, val warn: Boolean = false) : Block()
    data class TwoUp(val leftTitle: String, val leftItems: List<String>, val rightTitle: String, val rightItems: List<String>) : Block()
    data class SubHeading(val text: String) : Block()
    data class PullQuote(val text: String, val attribution: String? = null) : Block()
    data class Space(val points: Float) : Block()
}
