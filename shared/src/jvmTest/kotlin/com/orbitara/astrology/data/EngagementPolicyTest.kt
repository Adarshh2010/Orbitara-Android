package com.orbitara.astrology.data

import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.*

@Serializable private data class ReviewCase(val state: ReviewBudget, val now: Long, val trigger: String, val version: String, val setbackAt: Long, val decision: ReviewDecision)
@Serializable private data class ReadingCase(val state: CompletedReadings, val day: String, val requestID: String, val moment: ReadingMoment?)

class EngagementPolicyTest {
    private val day = 86_400_000L
    private val installed = 1_790_000_000_000L
    private val old = ReviewBudget(installed)
    private val fixtureJson = Json { encodeDefaults = true }
    private val minute = 60_000L
    @Test fun reviewLimitsMatchAndroidAndOnlyUseEngagementFacts() {
        val source = File("../app/src/main/java/com/orbitara/astrology/utils/ReviewPrompter.kt").readText()
        for ((constant, expected) in listOf("FIRST_OPEN_GRACE_MS" to EngagementPolicy.FIRST_OPEN_GRACE_MS, "MIN_DAYS_BETWEEN" to EngagementPolicy.MIN_DAYS_BETWEEN.toLong(), "SETBACK_QUIET_MS" to EngagementPolicy.SETBACK_QUIET_MS)) {
            assertTrue(Regex("const val $constant = ${expected}L?\\b").containsMatchIn(source), constant)
        }
        val cases = mutableListOf<ReviewCase>()
        fun check(state: ReviewBudget, now: Long, trigger: String = "practice_done", allowed: Boolean, version: String = "2.4.0", setbackAt: Long = 0L) {
            val result = EngagementPolicy.review(state, now, trigger, version, setbackAt)
            assertEquals(allowed, result.request, "$state $now $trigger $version $setbackAt")
            assertEquals(result, fixtureJson.decodeFromString<ReviewDecision>(EngagementPolicy.reviewJson(fixtureJson.encodeToString(state), now, trigger, version, setbackAt)!!))
            if (allowed) { assertEquals(state.asks + 1, result.state.asks); assertEquals(now, result.state.lastAsked); assertEquals(version, result.state.version) }
            cases += ReviewCase(state, now, trigger, version, setbackAt, result)
        }
        // Never as the app first opens; the onboarding reveal, minutes in, may ask.
        for (age in listOf(0L, minute, 2 * minute - 1, 2 * minute, 10 * minute, 90 * day)) check(old, installed + age, "chart_reveal", allowed = age >= 2 * minute)
        // Once per version, and a month apart even across quick releases.
        val asked = ReviewBudget(installed, installed + 3 * day, 1, "2.4.0")
        check(asked, installed + 200 * day, allowed = false)
        for (gap in listOf(0L, 29 * day, 30 * day - 1, 30 * day, 90 * day)) check(asked, asked.lastAsked + gap, allowed = gap >= 30 * day, version = "2.4.1")
        check(asked.copy(asks = -1), installed + 200 * day, allowed = false, version = "2.5.0")
        // Never soon after an error or a closed paywall.
        val now = installed + 3 * day
        for ((setback, allowed) in listOf(now to false, now - 29 * minute to false, now - 30 * minute to true, now + minute to true, 0L to true)) check(old, now, "ask_answer_saved", allowed, setbackAt = setback)
        for (trigger in listOf("big_three_finished", "chart_reveal", "ask_answer_saved", "practice_done", "streak_milestone_7", "streak_milestone_14", "streak_milestone_50")) check(old, now, trigger, true)
        for (trigger in listOf("open", "launch", "purchase", "paywall_closed", "good_rating", "streak_milestone_3", "streak_milestone_30", "streak_milestone_bad")) check(old, now, trigger, false)
        File("build/engagement-fixtures").mkdirs()
        File("build/engagement-fixtures/review.json").writeText(fixtureJson.encodeToString(cases))
    }
    @Test fun backwardsClockRebasesWithoutSpendingOrResettingBudget() {
        val state = ReviewBudget(installed, installed + 100 * day, 2, "2.3.0")
        val result = EngagementPolicy.review(state, installed + 90 * day, "practice_done", "2.4.0")
        assertFalse(result.request); assertEquals(2, result.state.asks); assertEquals(installed + 90 * day, result.state.lastAsked)
        val moved = EngagementPolicy.review(old, installed - day, "practice_done", "2.4.0")
        assertFalse(moved.request); assertEquals(installed - day, moved.state.firstSeen)
        assertFalse(EngagementPolicy.review(moved.state, installed - day + minute, "practice_done", "2.4.0").request)
        assertTrue(EngagementPolicy.review(moved.state, installed, "practice_done", "2.4.0").request)
        assertNull(EngagementPolicy.reviewJson("invalid", installed, "practice_done", "2.4.0", 0L))
        // A budget saved before versions were recorded still reads.
        assertEquals(ReviewBudget(installed, 0, 1, ""), fixtureJson.decodeFromString<ReviewBudget>("""{"firstSeen":$installed,"lastAsked":0,"asks":1}"""))
    }
    @Test fun countsOnlyCompletedUniqueReadingsAndMatchesAndroidMilestoneWords() {
        val source = File("../app/src/main/java/com/orbitara/astrology/ui/ask/AskVisuals.kt").readText().substringAfter("internal object AskSessionStats")
        var state = CompletedReadings()
        val cases = mutableListOf<ReadingCase>()
        for (date in listOf("2026-10-25", "2026-10-26")) for (n in 1..11) {
            val id = "$date-$n"
            val result = EngagementPolicy.completed(state, date, id)!!
            assertEquals(result, fixtureJson.decodeFromString<ReadingMoment>(EngagementPolicy.completedJson(fixtureJson.encodeToString(state), date, id)!!))
            assertEquals(n, result.state.count); assertEquals(n == 2, result.invite)
            if (result.line != null) assertTrue(source.contains("$n -> \"${result.line}\""))
            else assertTrue(n !in listOf(3, 5, 10))
            cases += ReadingCase(state, date, id, result)
            state = result.state
            assertNull(EngagementPolicy.completed(state, date, id))
            cases += ReadingCase(state, date, id, null)
        }
        assertNull(EngagementPolicy.completed(state, "invalid", "fresh"))
        assertNull(EngagementPolicy.completed(state, "2026-10-26", ""))
        for (n in 12..90) state = EngagementPolicy.completed(state, "2026-10-26", "id-$n")!!.state
        assertEquals(64, state.recent.size)
        File("build/engagement-fixtures").mkdirs()
        File("build/engagement-fixtures/readings.json").writeText(fixtureJson.encodeToString(cases))
    }
}
