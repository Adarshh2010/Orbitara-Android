package com.orbitara.astrology.data

import com.orbitara.astrology.reference.AndroidCardText
import java.io.File
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.*

class ShareCardPolicyTest {
    private val json = Json { encodeDefaults = true }
    @Test fun textAndJournalChoicesMatchActualAndroidFunctions() {
        for (words in listOf("", "  # Hello **world**.\n- More to say. ", "Here is a sentence long enough. Another sentence.", "word ".repeat(200), "😀 ".repeat(400), "हिन्दी में मेरे अपने शब्द। ".repeat(40), "漢字".repeat(200), "A".repeat(290))) {
            assertEquals(AndroidCardText.plain(words), ShareCardPolicy.plain(words))
            assertEquals(AndroidCardText.splitLead(words), ShareCardPolicy.splitLead(words))
            assertEquals(AndroidCardText.journalShareExcerpt(words), ShareCardPolicy.journalExcerpt(words))
        }
        val splitEmoji = "A".repeat(149) + "😀" + " another phrase"
        val lead = ShareCardPolicy.splitLead(splitEmoji).first
        assertFalse(lead.dropLast(1).last().isHighSurrogate())
        assertEquals(280, ShareCardPolicy.limitPoints("😀".repeat(300), 280).codePointCount(0, 560))
    }
    @Test fun privacyAndAuthoritativeFactsStayInsideTheSelectedCard() {
        val base = ShareCardInput(ShareCardKind.SYNASTRY, name = "Priya Secret", partner = "Rohan Private", sign = "Gemini", partnerSign = "Leo", userDay = 18, userMonth = 6, partnerDay = 2, partnerMonth = 8)
        val anonymous = ShareCardPolicy.prepare(base, false, false)!!
        val raw = json.encodeToString(anonymous)
        assertFalse(raw.contains("Secret") || raw.contains("Private")); assertEquals("Me  &  You", anonymous.headline)
        assertEquals(CompatibilityEngine.read("Gemini", "Leo", 18, 6, 2, 8).overall, anonymous.score)
        assertTrue(ShareCardPolicy.prepare(base, true, false)!!.headline.contains("Priya Secret"))
        assertNull(ShareCardPolicy.prepare(base.copy(sign = "unknown"), false, false))
        assertNull(ShareCardPolicy.prepare(ShareCardInput(ShareCardKind.STREAK, current = -1), false, false))
        val journal = ShareCardInput(ShareCardKind.JOURNAL, name = "HIDDEN NAME", title = "HIDDEN PROMPT", date = "PRIVATE DATE", body = "The chosen words.")
        val hidden = json.encodeToString(ShareCardPolicy.prepare(journal, true, false)!!)
        for (secret in listOf("HIDDEN NAME", "HIDDEN PROMPT", "PRIVATE DATE")) assertFalse(hidden.contains(secret))
        assertTrue(ShareCardPolicy.prepare(journal, false, true)!!.eyebrow.contains("PRIVATE DATE"))
        assertNull(ShareCardPolicy.prepare(journal.copy(body = " "), false, false))
        assertNull(ShareCardPolicy.prepareJson("invalid", false, false))
    }
    @Test fun everyDailyTarotCardAndPairUsesExistingSharedContent() {
        for (card in FULL_TAROT_DECK) {
            val spec = ShareCardPolicy.prepare(ShareCardInput(ShareCardKind.TAROT, cardId = card.id), false, false)!!
            assertEquals(card.name, spec.headline); assertEquals(listOf(card.shortMeaning), spec.provenance)
            assertTrue(spec.body.isNotBlank()); assertEquals(card.type == TarotType.MAJOR, spec.numeral.isNotBlank())
        }
        for (a in zodiacSigns) for (b in zodiacSigns) {
            val spec = ShareCardPolicy.prepare(ShareCardInput(ShareCardKind.SYNASTRY, sign = a.name, partnerSign = b.name, userDay = 15, userMonth = 6, partnerDay = 22, partnerMonth = 8), false, false)!!
            val actual = CompatibilityEngine.read(a.name, b.name, 15, 6, 22, 8)
            assertEquals(actual.overall, spec.score); assertEquals(actual.facets.take(4).map { it.score }, spec.metrics.map { it.value })
        }
        assertNull(ShareCardPolicy.prepare(ShareCardInput(ShareCardKind.TAROT, cardId = "unknown"), false, false))
    }
    @Test fun nativeFixturesComeFromTheProductionJsonBoundary() {
        val samples = listOf(
            ShareCardInput(ShareCardKind.STREAK, name = "Priya Shah", current = 27, longest = 42),
            ShareCardInput(ShareCardKind.READING, title = "Growth", body = "You do not need to carry everything today.", provenance = listOf("Moon in Leo", "Mercury in Gemini"), sign = "Gemini"),
            ShareCardInput(ShareCardKind.READING, title = "Work", body = "Make room for the conversation you have been putting off. " + "Start with one honest question, then give the answer room to arrive. ".repeat(60), sign = "Capricorn"),
            ShareCardInput(ShareCardKind.DAY, sign = "Gemini", date = "26 October", title = "A little space can change your whole day.", embrace = listOf("Honest conversations", "One clear priority", "A quieter evening"), release = listOf("Rushing the answer", "Other people's deadlines"), colour = "Sage green", focus = "Make room for a different answer", dayKey = "2026-10-26", provenance = listOf("The Moon in Gemini makes room for a lighter conversation.")),
            ShareCardInput(ShareCardKind.JOURNAL, body = "Today I let myself take the slower path. I noticed the light through the kitchen window and called an old friend. Some days, that is enough.", date = "26 October 2026"),
            ShareCardInput(ShareCardKind.JOURNAL, body = ShareCardPolicy.journalExcerpt("हिन्दी में मेरे अपने शब्द। 😀 ".repeat(30))),
            ShareCardInput(ShareCardKind.SYNASTRY, name = "Priya Shah", partner = "Rohan Mehta", sign = "Gemini", partnerSign = "Leo", userDay = 18, userMonth = 6, partnerDay = 2, partnerMonth = 8),
            ShareCardInput(ShareCardKind.TAROT, cardId = FULL_TAROT_DECK.first { it.name == "The Star" }.id),
            ShareCardInput(ShareCardKind.STREAK, name = "Alexandria " + "Montgomery ".repeat(12), current = 1280, longest = 1500),
        )
        val folder = File("build/share-card-fixtures").apply { mkdirs() }
        for ((index, sample) in samples.withIndex()) {
            val raw = ShareCardPolicy.prepareJson(json.encodeToString(sample), index == 8, false)!!
            folder.resolve("card-$index.json").writeText(raw)
        }
        assertTrue(folder.resolve("card-4.json").readText().contains("A moment, kept"))
        val longDay = ShareCardInput(ShareCardKind.DAY, sign = "Sagittarius", date = "31 October",
            title = "Let the conversation take the time that it needs today.",
            colour = "Something between a soft sage and a warm green", dayKey = "2026-10-31",
            embrace = listOf("Make room for a thoughtful conversation with someone you have been missing"),
            release = listOf("Trying to carry everyone else's deadlines as well as your own"),
            focus = "One thing at a time is enough for today",
            provenance = listOf("The Moon in Cancer brings attention to the everyday ways you give and receive care."))
        folder.resolve("card-9.json").writeText(ShareCardPolicy.prepareJson(json.encodeToString(longDay), false, false)!!)
    }
    @Test fun dayExportUsesTheSamePicksAndExplanationFactsAsToday() {
        val source = ShareCardInput(ShareCardKind.DAY, sign = "Gemini", title = "A little room", dayKey = "2026-10-31",
            date = "31 October", colour = "blue", embrace = listOf("Ask once", "Second choice"), release = listOf("Guessing"),
            focus = "Close bonds", provenance = listOf("The Moon in Cancer", "This second receipt should be omitted"))
        val spec = ShareCardPolicy.prepare(source, false, false)!!
        val today = DailyReadingPresentation.picks(source.colour, source.embrace, source.release, kotlinx.datetime.LocalDate.parse(source.dayKey))
        assertEquals(today.map { it.label to it.value.replaceFirstChar { ch -> ch.uppercase() } }, spec.picks.map { it.label to it.value })
        assertEquals("Close bonds", spec.dayFocus)
        assertEquals(listOf("The Moon in Cancer"), spec.provenance)
        val noFacts = ShareCardPolicy.prepare(source.copy(colour = "", embrace = emptyList(), release = emptyList(), dayKey = "bad"), false, false)!!
        assertTrue(noFacts.picks.isEmpty())
    }
}
