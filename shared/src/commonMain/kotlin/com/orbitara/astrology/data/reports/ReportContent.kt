package com.orbitara.astrology.data.reports

import com.orbitara.astrology.utils.report.Block
import com.orbitara.astrology.utils.report.ReportDocument
import kotlinx.serialization.json.*

/** The same forgiving prose parser as Android ReportWriting, on a multiplatform JSON API. */
object ReportContent {
    private fun JsonObject.text(key: String): String = (get(key) as? JsonPrimitive)?.contentOrNull
        ?.trim()?.takeUnless { it.equals("null", true) || it.equals("undefined", true) } ?: ""
    private fun JsonObject.lines(key: String): List<String> {
        val value = get(key)
        return if (value is JsonArray) value.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
            .filter { it.isNotEmpty() && !it.equals("null", true) && !it.equals("undefined", true) }
        else text(key).split("\n\n").map(String::trim).filter(String::isNotEmpty)
    }
    private fun JsonObject.chapter(key: String): ChapterProse {
        val value = get(key) as? JsonObject ?: return ChapterProse("", "", emptyList())
        return ChapterProse(value.text("title"), value.text("body"), value.lines("extras"))
    }
    fun document(facts: CompatFacts, proseJson: String?): String {
        val prose = proseJson?.let { runCatching { Json.parseToJsonElement(it) as JsonObject }.getOrNull() }?.let { p ->
            CompatProse(p.text("openingTitle"), p.lines("opening"), p.chapter("attraction"), p.chapter("feelings"),
                p.chapter("talking"), p.chapter("love"), p.chapter("friction"), p.chapter("longRun"), p.chapter("together"),
                p.lines("questions"), p.text("letter"), intimacy = p.chapter("intimacy").takeIf { it.body.isNotBlank() })
        }
        val doc = CompatReportBuilder.build(facts, prose)
        return encode(doc)
    }

    private fun parse(raw: String?): JsonObject? = raw?.let { runCatching { Json.parseToJsonElement(it) as JsonObject }.getOrNull() }
    private fun JsonObject.titled(key: String): List<TitledText> = (get(key) as? JsonArray).orEmpty().mapNotNull {
        val o = it as? JsonObject ?: return@mapNotNull null
        val title = o.text("title"); val body = o.text("body").ifEmpty { o.text("why") }
        if (title.isEmpty() && body.isEmpty()) null else TitledText(title, body)
    }
    private fun JsonObject.area(key: String): AreaProse {
        val o = get(key) as? JsonObject ?: return AreaProse("", emptyList())
        return AreaProse(o.text("body"), o.lines("moves"))
    }
    fun yearDocument(facts: YearFacts, proseJson: String?, birthLabel: String): String {
        val prose = parse(proseJson)?.let { p ->
            val byMonth = (p["months"] as? JsonArray).orEmpty().mapIndexedNotNull { index, e ->
                val o = e as? JsonObject ?: return@mapIndexedNotNull null
                val m = (o["month"] as? JsonPrimitive)?.intOrNull ?: index + 1
                if (m !in 1..12) return@mapIndexedNotNull null
                m to YearMonthProse(m, o.text("title"), o.text("feel"), o.text("love"), o.text("work"), o.text("money"),
                    o.text("wellbeing"), o.text("bestDaysNote"), o.text("careDaysNote"), o.text("doThis"), o.text("line"))
            }.toMap()
            YearProse(p.text("openingTitle"), p.lines("opening"), p.titled("themes"),
                (1..12).map { byMonth[it] ?: YearMonthProse(it, "", "", "", "", "", "", "", "", "", "") },
                p.area("love"), p.area("work"), p.area("money"), p.area("growth"), p.titled("priorities"), p.text("letter"))
        }
        return encode(YearReportBuilder.build(facts, prose, birthLabel))
    }
    fun natalDocument(facts: NatalFacts, proseJson: String?, birthLabel: String): String {
        val prose = parse(proseJson)?.let { p ->
            val planets = (p["planets"] as? JsonObject).orEmpty().mapNotNull { (key, value) ->
                val o = value as? JsonObject ?: return@mapNotNull null
                key to NatalPlanetProse(o.text("title"), o.text("essence"), o.text("inLife"), o.text("gift"), o.text("watch"), o.text("move"))
            }.toMap()
            NatalProse(p.text("openingTitle"), p.lines("opening"), p.text("bigThree"), p.text("elements"),
                p.titled("strengths"), p.titled("growth"), p.text("love"), p.text("work"), p.text("money"), planets, p.text("letter"))
        }
        val doc = NatalReportBuilder.build(facts, prose, birthLabel)
        return encode(if (facts.birthTimeKnown) doc else doc.copy(
            frameNote = "Planet positions were calculated from your birth date. Houses and rising are omitted without an exact time and place.",
            provenance = doc.provenance + if (facts.placement("Moon") == null) listOf("The Moon changes sign on this birth date. Its placement and aspects are omitted without a birth time.") else emptyList()))
    }
    // Native platforms own their layout. Convert rich Android blocks to the same lossless
    // paragraphs, lists and tables already supported by the reader and PDF writer.
    private fun portableBlocks(b: Block): List<Block> = when(b) {
        is Block.Space -> emptyList()
        is Block.DefinitionList -> listOf(Block.DataTable(b.items))
        is Block.SubHeading -> listOf(Block.Paragraph(b.text, lead = true))
        is Block.PullQuote -> listOf(Block.Paragraph(listOfNotNull(b.text, b.attribution).joinToString("\n"), italic = true))
        is Block.Callout -> listOfNotNull(b.eyebrow?.let { Block.Paragraph(it, lead = true) }, Block.Paragraph(b.title, lead = true), Block.Paragraph(b.body))
        is Block.TwoUp -> listOf(Block.Checklist(b.leftItems, b.leftTitle), Block.Checklist(b.rightItems, b.rightTitle))
        else -> listOf(b)
    }

    private fun encode(doc: ReportDocument): String = buildJsonObject {
            put("kind", when(doc.kind) { ReportDocument.Kind.NATAL -> "natal"; ReportDocument.Kind.YEAR_AHEAD -> "year2027"; else -> "compatibility" })
            put("subject", doc.cover.subjectLine)
            put("title", doc.cover.title); put("subtitle", doc.cover.subtitle); put("eyebrow", doc.cover.eyebrow)
            put("dateLine", doc.cover.dateLine); put("frameNote", doc.frameNote)
            put("provenance", JsonArray(doc.provenance.map(::JsonPrimitive)))
            put("sections", buildJsonArray {
                doc.sections.forEach { s -> add(buildJsonObject {
                    put("id", s.id); put("title", s.title); put("eyebrow", s.eyebrow?.let(::JsonPrimitive) ?: JsonNull)
                    put("subtitle", s.subtitle?.let(::JsonPrimitive) ?: JsonNull)
                    put("blocks", buildJsonArray {
                        s.blocks.flatMap(::portableBlocks).forEach { b -> add(buildJsonObject {
                            when (b) {
                                is Block.Paragraph -> { put("kind", "paragraph"); put("text", b.text); put("lead", b.lead); put("italic", b.italic) }
                                is Block.Checklist -> { put("kind", "checklist"); put("title", b.title?.let(::JsonPrimitive) ?: JsonNull); put("items", JsonArray(b.items.map(::JsonPrimitive))) }
                                is Block.DataTable -> { put("kind", "table"); put("title", b.header?.second?.let(::JsonPrimitive) ?: JsonNull); put("rows", buildJsonArray { b.rows.forEach { (a, c) -> add(buildJsonObject { put("label", a); put("value", c) }) } }) }
                                else -> error("Unconverted report block")
                            }
                        }) }
                    })
                }) }
            })
        }.toString()
}
