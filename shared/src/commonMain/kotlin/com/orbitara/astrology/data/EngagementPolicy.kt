package com.orbitara.astrology.data

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** [version] is the app version the last ask was spent on: one ask per version at most. */
@Serializable data class ReviewBudget(val firstSeen: Long, val lastAsked: Long = 0, val asks: Int = 0, val version: String = "")
@Serializable data class ReviewDecision(val state: ReviewBudget, val request: Boolean)
@Serializable data class CompletedReadings(val day: String = "", val count: Int = 0, val recent: List<String> = emptyList())
@Serializable data class ReadingMoment(val state: CompletedReadings, val invite: Boolean, val line: String?)

/** Android's engagement limits and real completed-reading milestones; platforms own IO. */
object EngagementPolicy {
    private const val DAY = 86_400_000L
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    /**
     * When to ask for a store rating (Nov 2026): only right after a satisfying moment, at most
     * once per app version, never as the app first opens, and never soon after an error or a
     * paywall the reader closed. Android's ReviewPrompter mirrors these numbers; a test checks.
     */
    const val FIRST_OPEN_GRACE_MS = 120_000L
    const val MIN_DAYS_BETWEEN = 30
    const val SETBACK_QUIET_MS = 30 * 60_000L
    /** The moments that earn an ask: a finished reveal, a kept answer, a done practice, a streak. */
    val REVIEW_TRIGGERS = setOf("practice_done", "big_three_finished", "chart_reveal", "ask_answer_saved")

    internal fun review(state: ReviewBudget, now: Long, trigger: String, version: String = "", setbackAt: Long = 0L): ReviewDecision {
        val milestone = trigger.removePrefix("streak_milestone_").toIntOrNull()
        val supported = trigger in REVIEW_TRIGGERS ||
            (trigger.startsWith("streak_milestone_") && milestone != null && milestone >= 7 && milestone != 30)
        if (!supported || state.asks < 0 || now <= 0) return ReviewDecision(state, false)
        // iOS has no public first-install timestamp; the first launch is the floor.
        if (state.firstSeen <= 0 || state.firstSeen > now) return ReviewDecision(state.copy(firstSeen = now), false)
        // Never as the app first opens: the onboarding reveal comes minutes in, after real answers.
        if (now - state.firstSeen < FIRST_OPEN_GRACE_MS) return ReviewDecision(state, false)
        // Never right after an error or a closed paywall.
        if (setbackAt > 0 && setbackAt <= now && now - setbackAt < SETBACK_QUIET_MS) return ReviewDecision(state, false)
        if (version.isNotBlank() && state.version == version) return ReviewDecision(state, false)
        if (state.lastAsked > now) return ReviewDecision(state.copy(lastAsked = now), false)
        if (state.lastAsked != 0L && now - state.lastAsked < MIN_DAYS_BETWEEN * DAY) return ReviewDecision(state, false)
        return ReviewDecision(state.copy(lastAsked = now, asks = state.asks + 1, version = version), true)
    }
    fun reviewJson(state: String, now: Long, trigger: String, version: String, setbackAt: Long): String? = runCatching {
        json.encodeToString(review(json.decodeFromString(state), now, trigger, version, setbackAt))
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
