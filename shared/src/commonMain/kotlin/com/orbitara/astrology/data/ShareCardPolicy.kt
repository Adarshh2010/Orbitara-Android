package com.orbitara.astrology.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable enum class ShareCardKind { READING, DAY, STREAK, SYNASTRY, TAROT, JOURNAL }
@Serializable data class ShareCardInput(
    val kind: ShareCardKind, val name: String = "", val partner: String = "", val sign: String = "", val partnerSign: String = "",
    val title: String = "", val body: String = "", val date: String = "", val provenance: List<String> = emptyList(),
    val embrace: List<String> = emptyList(), val release: List<String> = emptyList(), val current: Int = 0, val longest: Int = 0,
    val userDay: Int = 0, val userMonth: Int = 0, val partnerDay: Int = 0, val partnerMonth: Int = 0, val cardId: String = "",
    val colour: String = "", val focus: String = "", val dayKey: String = "",
)
@Serializable data class ShareCardMetric(val label: String, val value: Int)
@Serializable data class ShareCardSpec(
    val kind: ShareCardKind, val label: String, val eyebrow: String = "", val headline: String = "", val body: String = "",
    val footer: String, val plate: String, val accent: String = "gold", val provenance: List<String> = emptyList(),
    val embrace: List<String> = emptyList(), val release: List<String> = emptyList(), val metrics: List<ShareCardMetric> = emptyList(),
    val score: Int? = null, val current: Int = 0, val longest: Int = 0, val numeral: String = "", val arcana: String = "", val secondaryPlate: String = "",
    val picks: List<DailyPick> = emptyList(), val dayFocus: String = "",
)

/** Authored Android card content and privacy boundaries; no renderer/platform/share IO. */
object ShareCardPolicy {
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
    fun plain(text: String): String = text.replace(Regex("\\*\\*|__|`"), "")
        .replace(Regex("(?m)^\\s*(#{1,6}|[-*•]|\\d+[.)])\\s+"), "").replace("*", "").replace(Regex("\\s+"), " ").trim()
    fun splitLead(text: String, maxLead: Int = 150): Pair<String, String> {
        val clean = plain(text)
        val end = Regex("[.!?](\\s|$)").find(clean)?.range?.first
        if (end != null && end + 1 <= maxLead && end >= 12) return clean.substring(0, end + 1).trim() to clean.substring(end + 1).trim()
        if (clean.length <= maxLead) return clean to ""
        val cut = clean.lastIndexOf(' ', maxLead).takeIf { it > 40 } ?: maxLead
        // Keep Android's word choice but never cut a supplementary Unicode character in half.
        val safe = if (cut > 0 && clean[cut - 1].isHighSurrogate() && clean[cut].isLowSurrogate()) cut - 1 else cut
        return clean.substring(0, safe).trim() + "…" to clean.substring(safe).trim()
    }
    fun highlight(text: String): String = splitLead(text, 180).first.removeSuffix("…")
    fun limitPoints(text: String, limit: Int): String {
        var index = 0; var count = 0
        while (index < text.length && count < limit) {
            index += if (text[index].isHighSurrogate() && index + 1 < text.length && text[index + 1].isLowSurrogate()) 2 else 1
            count++
        }
        return text.substring(0, index)
    }
    fun journalExcerpt(text: String): String {
        val clean = text.trim().replace(Regex("\\s+"), " ")
        val prefix = limitPoints(clean, 280)
        if (prefix.length == clean.length) return clean
        val space = clean.lastIndexOf(' ', prefix.length)
        return clean.substring(0, if (space > prefix.length / 2) space else prefix.length).trimEnd()
    }
    fun prepareJson(input: String, includeNames: Boolean, showDate: Boolean): String? = runCatching {
        prepare(json.decodeFromString(input), includeNames, showDate)?.let { json.encodeToString(it) }
    }.getOrNull()
    internal fun prepare(input: ShareCardInput, includeNames: Boolean, showDate: Boolean): ShareCardSpec? {
        val name = if (includeNames) limitPoints(plain(input.name), 100) else ""
        val sign = zodiacSigns.firstOrNull { it.name.equals(input.sign, true) }?.name.orEmpty()
        fun plate(fallback: String) = sign.lowercase().ifBlank { fallback }
        return when (input.kind) {
            ShareCardKind.READING -> {
                val clean = plain(limitPoints(input.body, 4000)); if (clean.isBlank()) return null
                val (lead, rest) = if (clean.length <= 200) clean to "" else splitLead(clean)
                ShareCardSpec(input.kind, "Reading", listOf(input.title.trim(), name.takeIf { it.isNotBlank() }?.let { "for $it" }).filterNotNull().filter { it.isNotBlank() }.joinToString("  ·  "),
                    lead, rest, "Read yours free", plate("cassiopeia"), provenance = input.provenance.map(::plain).filter { it.isNotBlank() }.take(3))
            }
            ShareCardKind.DAY -> {
                val date = runCatching { kotlinx.datetime.LocalDate.parse(input.dayKey) }.getOrNull()
                val picks = DailyReadingPresentation.picks(input.colour, input.embrace, input.release, date)
                    .map { DailyPick(it.label, plain(it.value).replaceFirstChar { ch -> ch.uppercase() }) }
                ShareCardSpec(input.kind, input.date.ifBlank { "Today" }, "${sign.ifBlank { "Your sign" }} today", plain(input.title),
                    footer = "Your day, in a few words", plate = plate("cygnus"), picks = picks,
                    dayFocus = plain(input.focus), provenance = input.provenance.map(::plain).filter { it.isNotBlank() }.take(1))
            }
            ShareCardKind.STREAK -> {
                if (input.current !in 1..100000 || input.longest < input.current) return null
                ShareCardSpec(input.kind, "Daily ritual", headline = if (input.current == 1) "day in a row" else "days in a row",
                    body = "${if (name.isBlank()) "My" else "${name}'s"} chart, read every day", footer = "Start your streak", plate = "orion", accent = "ember", current = input.current, longest = input.longest)
            }
            ShareCardKind.SYNASTRY -> {
                val other = zodiacSigns.firstOrNull { it.name.equals(input.partnerSign, true) }?.name ?: return null
                if (sign.isEmpty()) return null
                val reading = CompatibilityEngine.read(sign, other, input.userDay, input.userMonth, input.partnerDay, input.partnerMonth)
                val partner = if (includeNames) limitPoints(plain(input.partner), 100).ifBlank { "You" } else "You"
                val you = name.ifBlank { "Me" }
                ShareCardSpec(input.kind, "Synastry", "$sign   ×   $other", "$you  &  $partner", splitLead(reading.aspectNote, 160).first,
                    "Check your match", sign.lowercase(), "love", provenance = listOf("${reading.aspect}  ·  ${CompatibilityEngine.separationDegrees(reading.aspect)}  ·  ${reading.verdict}"),
                    metrics = reading.facets.take(4).map { ShareCardMetric(it.label, it.score.coerceIn(0, 100)) }, score = reading.overall.coerceIn(0, 100), secondaryPlate = other.lowercase())
            }
            ShareCardKind.TAROT -> {
                val card = FULL_TAROT_DECK.firstOrNull { it.id == input.cardId } ?: return null
                val numeral = if (card.type == TarotType.MAJOR) roman(card.number) else ""
                ShareCardSpec(input.kind, if (name.isBlank()) "Today's card" else "Drawn for $name", headline = card.name, body = plain(TarotReadingsDatabase.getReading(card.id).ifBlank { card.howToUseToday.ifBlank { card.detailedMeaning } }),
                    footer = "Pull your card free", plate = "draco", provenance = listOf(card.shortMeaning), numeral = numeral,
                    arcana = if (card.type == TarotType.MAJOR) "Major Arcana" else card.suit?.name?.lowercase()?.replaceFirstChar { it.uppercase() }?.let { "Suit of $it" }.orEmpty())
            }
            ShareCardKind.JOURNAL -> {
                val words = limitPoints(input.body, 280).trim().replace(Regex("\\s+"), " "); if (words.isBlank()) return null
                ShareCardSpec(input.kind, "From my journal", if (showDate) input.date else "A moment, kept", words, footer = "A little closer to myself", plate = "cygnus", accent = "journal")
            }
        }
    }
    private fun roman(number: Int): String {
        if (number == 0) return "0"
        var rest = number
        return buildString { for ((value, glyph) in listOf(10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")) while (rest >= value) { append(glyph); rest -= value } }
    }
}
