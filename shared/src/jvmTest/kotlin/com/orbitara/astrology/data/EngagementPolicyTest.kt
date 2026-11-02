package com.orbitara.astrology.data

import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.*

@Serializable private data class ReviewCase(val state: ReviewBudget, val now: Long, val trigger: String, val decision: ReviewDecision)
@Serializable private data class ReadingCase(val state: CompletedReadings, val day: String, val requestID: String, val moment: ReadingMoment?)

class EngagementPolicyTest {
    private val day = 86_400_000L
    private val installed = 1_790_000_000_000L
    private val old = ReviewBudget(installed)
    private val fixtureJson = Json { encodeDefaults = true }
    @Test fun reviewLimitsMatchAndroidAndOnlyUseEngagementFacts() {
        val source = File("../app/src/main/java/com/orbitara/astrology/utils/ReviewPrompter.kt").readText()
        for ((constant, expected) in listOf("MIN_DAYS_INSTALLED" to 1, "MIN_DAYS_BETWEEN" to 60, "MAX_ASKS" to 3)) {
            assertTrue(Regex("const val $constant = ${expected}L?\\b").containsMatchIn(source))
        }
        val cases = mutableListOf<ReviewCase>()
        fun check(state: ReviewBudget, now: Long, trigger: String = "practice_done", allowed: Boolean) {
            val result = EngagementPolicy.review(state, now, trigger)
            assertEquals(allowed, result.request)
            assertEquals(result, fixtureJson.decodeFromString<ReviewDecision>(EngagementPolicy.reviewJson(fixtureJson.encodeToString(state), now, trigger)!!))
            if (allowed) { assertEquals(state.asks + 1, result.state.asks); assertEquals(now, result.state.lastAsked) }
            cases += ReviewCase(state, now, trigger, result)
        }
        for (age in listOf(0L, day - 1, day, 2 * day, 90 * day)) check(old, installed + age, allowed = age >= day)
        val asked = ReviewBudget(installed, installed + 3 * day, 1)
        for (gap in listOf(0L, 59 * day, 60 * day - 1, 60 * day, 90 * day)) check(asked, asked.lastAsked + gap, allowed = gap >= 60 * day)
        check(asked.copy(asks = 3), installed + 200 * day, allowed = false)
        check(asked.copy(asks = -1), installed + 200 * day, allowed = false)
        for (trigger in listOf("big_three_finished", "practice_done", "streak_milestone_7", "streak_milestone_14", "streak_milestone_50")) check(old, installed + 3 * day, trigger, true)
        for (trigger in listOf("open", "purchase", "good_rating", "streak_milestone_3", "streak_milestone_30", "streak_milestone_bad")) check(old, installed + 3 * day, trigger, false)
        File("build/engagement-fixtures").mkdirs()
        File("build/engagement-fixtures/review.json").writeText(fixtureJson.encodeToString(cases))
    }
    @Test fun backwardsClockRebasesWithoutSpendingOrResettingBudget() {
        val state = ReviewBudget(installed, installed + 100 * day, 2)
        val result = EngagementPolicy.review(state, installed + 90 * day, "practice_done")
        assertFalse(result.request); assertEquals(2, result.state.asks); assertEquals(installed + 90 * day, result.state.lastAsked)
        val moved = EngagementPolicy.review(old, installed - day, "practice_done")
        assertFalse(moved.request); assertEquals(installed - day, moved.state.firstSeen)
        assertFalse(EngagementPolicy.review(moved.state, installed - day / 2, "practice_done").request)
        assertTrue(EngagementPolicy.review(moved.state, installed, "practice_done").request)
        assertNull(EngagementPolicy.reviewJson("invalid", installed, "practice_done"))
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
