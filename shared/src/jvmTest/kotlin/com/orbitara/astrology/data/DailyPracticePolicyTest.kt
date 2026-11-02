package com.orbitara.astrology.data

import com.orbitara.astrology.reference.practice.AndroidPractice
import java.io.File
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.*

@Serializable private data class PracticeCase(val request: PracticeRequest, val selection: PracticeSelection)
class DailyPracticePolicyTest {
    private val json = Json { encodeDefaults = true }
    @Test fun entirePoolWeightingAndSelectionMatchActualAndroid() {
        assertEquals(AndroidPractice.LINES, DailyPracticePolicy.LINES)
        assertEquals(DailyPracticePolicy.LINES.size, DailyPracticePolicy.LINES.distinct().size)
        for (focus in listOf("", "love", "money", "path", "mind", "calm", "work", "love work money path calm"))
            for (age in listOf(null, 10, 23, 24, 44, 45, 110)) for (india in listOf(false, true)) {
                assertEquals(AndroidPractice.poolFor(focus, age, india), DailyPracticePolicy.poolFor(focus, age, india))
            }
        for (uid in listOf("reader-A", "reader-B", "एक पाठक 😀", "negative-hash-abc"))
            for (focus in listOf("", "love", "work money path calm")) for (india in listOf(false, true)) {
                var history = emptyMap<String, String>()
                var date = LocalDate.of(2026, 1, 1)
                repeat(90) {
                    val request = PracticeRequest(uid, date.toString(), "1999", focus, india, history)
                    val result = DailyPracticePolicy.choose(request)!!
                    val recent = (1..14).mapNotNull { history[date.minusDays(it.toLong()).toString()] }.toSet()
                    assertEquals(AndroidPractice.select(focus, date.year - 1999, india, uid, date, recent), result.text)
                    assertTrue(result.text !in recent)
                    assertEquals(result.text, DailyPracticePolicy.choose(request.copy(history = result.history, focus = "different work"))!!.text)
                    history = result.history; date = date.plusDays(1)
                }
            }
    }
    @Test fun datesAgesUnknownDetailsAndHistoryAreValidatedWithoutGuessing() {
        val base = PracticeRequest("reader-A", "2026-10-26", null, "", false)
        assertNotNull(DailyPracticePolicy.chooseJson("""{"identity":"reader-A","day":"2026-10-26","focus":"","inIndia":false}"""))
        for (bad in listOf("bad", "2026-02-30", "2026-13-01")) assertNull(DailyPracticePolicy.choose(base.copy(day = bad)))
        assertNull(DailyPracticePolicy.choose(base.copy(identity = "")))
        val clean = DailyPracticePolicy.choose(base)!!
        val dirty = DailyPracticePolicy.choose(base.copy(history = mapOf("2026-10-26" to "Not an authored practice", "bad" to clean.text)))!!
        assertEquals(clean, dirty)
        for (year in listOf("not-known", "2020", "1800")) assertEquals(clean.text, DailyPracticePolicy.choose(base.copy(birthYear = year))!!.text)
        val next = DailyPracticePolicy.choose(base.copy(day = "2026-10-27", history = clean.history))!!
        val clockBack = DailyPracticePolicy.choose(base.copy(history = next.history))!!
        assertEquals(clean.text, clockBack.text)
        assertEquals(next.text, DailyPracticePolicy.choose(base.copy(day = "2026-10-27", history = clockBack.history))!!.text)
        val muchLater = DailyPracticePolicy.choose(base.copy(day = "2030-10-26", history = clean.history))!!
        assertEquals(clean.text, DailyPracticePolicy.choose(base.copy(history = muchLater.history))!!.text)
        assertTrue("2030-10-26" in DailyPracticePolicy.choose(base.copy(history = muchLater.history))!!.history)
    }
    @Test fun nativeFixturesUseTheProductionJsonBoundary() {
        val cases = mutableListOf<PracticeCase>()
        var history = emptyMap<String, String>()
        for (day in listOf("2026-10-26", "2026-10-27", "2026-10-28")) {
            val request = PracticeRequest("reader-A", day, "1999", "work", true, history)
            val result = json.decodeFromString<PracticeSelection>(DailyPracticePolicy.chooseJson(json.encodeToString(request))!!)
            cases += PracticeCase(request, result); history = result.history
            val changed = request.copy(history = history, focus = "love money", birthYear = null)
            val kept = json.decodeFromString<PracticeSelection>(DailyPracticePolicy.chooseJson(json.encodeToString(changed))!!)
            assertEquals(result.text, kept.text); cases += PracticeCase(changed, kept)
        }
        File("build/practice-fixtures").mkdirs()
        File("build/practice-fixtures/cases.json").writeText(json.encodeToString(cases))
    }
}
