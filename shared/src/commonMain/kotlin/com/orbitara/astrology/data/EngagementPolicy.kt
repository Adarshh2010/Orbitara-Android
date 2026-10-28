package com.orbitara.astrology.data

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable data class ReviewBudget(val firstSeen: Long, val lastAsked: Long = 0, val asks: Int = 0)
@Serializable data class ReviewDecision(val state: ReviewBudget, val request: Boolean)
@Serializable data class CompletedReadings(val day: String = "", val count: Int = 0, val recent: List<String> = emptyList())
@Serializable data class ReadingMoment(val state: CompletedReadings, val invite: Boolean, val line: String?)

/** Android's engagement limits and real completed-reading milestones; platforms own IO. */
object EngagementPolicy {
    private const val DAY = 86_400_000L
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    internal fun review(state: ReviewBudget, now: Long, trigger: String): ReviewDecision {
        val milestone = trigger.removePrefix("streak_milestone_").toIntOrNull()
        val supported = trigger == "practice_done" || trigger == "big_three_finished" ||
            (trigger.startsWith("streak_milestone_") && milestone != null && milestone >= 7 && milestone != 30)
        if (!supported || state.asks >= 3 || state.asks < 0 || now <= 0) return ReviewDecision(state, false)
        // iOS has no public first-install timestamp. First app launch is a conservative floor.
        if (state.firstSeen <= 0 || state.firstSeen > now) return ReviewDecision(state.copy(firstSeen = now), false)
        if (now - state.firstSeen < 3 * DAY) return ReviewDecision(state, false)
        if (state.lastAsked > now) return ReviewDecision(state.copy(lastAsked = now), false)
        if (state.lastAsked != 0L && now - state.lastAsked < 60 * DAY) return ReviewDecision(state, false)
        return ReviewDecision(state.copy(lastAsked = now, asks = state.asks + 1), true)
    }
    fun reviewJson(state: String, now: Long, trigger: String): String? = runCatching {
        json.encodeToString(review(json.decodeFromString(state), now, trigger))
    }.getOrNull()

    internal fun completed(state: CompletedReadings, day: String, requestId: String): ReadingMoment? {
        if (requestId.isBlank() || requestId.length > 100 || requestId in state.recent || runCatching { LocalDate.parse(day) }.isFailure) return null
        val count = (if (state.day == day) state.count.coerceAtLeast(0) else 0).coerceAtMost(Int.MAX_VALUE - 1) + 1
        val next = CompletedReadings(day, count, (state.recent + requestId).takeLast(64))
        val line = when (count) {
            3 -> "Three readings today."
            5 -> "Five today. Good questions."
            10 -> "Ten today. A proper conversation."
            else -> null
        }
        return ReadingMoment(next, count == 2, line)
    }
    fun completedJson(state: String, day: String, requestId: String): String? = runCatching {
        completed(json.decodeFromString(state), day, requestId)?.let { json.encodeToString(it) }
    }.getOrNull()
}
