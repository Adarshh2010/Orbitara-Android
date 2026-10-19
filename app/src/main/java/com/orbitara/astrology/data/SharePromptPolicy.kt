package com.orbitara.astrology.data

import android.content.Context

/**
 * When to invite the reader to share Orbitara with a friend.
 *
 * Asked only at a high point (an answer just landed, a streak milestone just opened), because
 * that is when a recommendation feels natural rather than like an ad. Bounded hard so it never
 * becomes a nag: at most once a week, at most [MAX_SHOWS] times ever, and never again after the
 * reader has dismissed it [MAX_DISMISSALS] times.
 */
object SharePromptPolicy {

    private const val PREFS = "share_prompt_policy"
    private const val KEY_LAST_SHOWN = "last_shown_ms"
    private const val KEY_SHOWS = "shows"
    private const val KEY_DISMISSALS = "dismissals"
    private const val KEY_SHARED = "shared"

    private const val MIN_GAP_MS = 7L * 24 * 60 * 60 * 1000
    const val MAX_SHOWS = 6
    const val MAX_DISMISSALS = 3

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** True when an invitation may be shown now. Records the showing when it returns true. */
    fun claimShowing(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val p = prefs(context)
        if (p.getBoolean(KEY_SHARED, false)) return false
        if (p.getInt(KEY_DISMISSALS, 0) >= MAX_DISMISSALS) return false
        if (p.getInt(KEY_SHOWS, 0) >= MAX_SHOWS) return false
        if (nowMs - p.getLong(KEY_LAST_SHOWN, 0L) < MIN_GAP_MS) return false
        p.edit()
            .putLong(KEY_LAST_SHOWN, nowMs)
            .putInt(KEY_SHOWS, p.getInt(KEY_SHOWS, 0) + 1)
            .apply()
        return true
    }

    fun recordDismissed(context: Context) {
        val p = prefs(context)
        p.edit().putInt(KEY_DISMISSALS, p.getInt(KEY_DISMISSALS, 0) + 1).apply()
    }

    /** Opening a share composer suppresses further prompts; it does not prove a post was sent. */
    fun recordShared(context: Context) {
        prefs(context).edit().putBoolean(KEY_SHARED, true).apply()
    }
}
