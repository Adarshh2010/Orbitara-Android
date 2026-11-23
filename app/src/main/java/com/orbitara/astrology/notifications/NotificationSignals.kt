package com.orbitara.astrology.notifications

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * What the daily loop knows about one reader, learned on the device.
 *
 * Everything here is behaviour the reader produced inside the app: when they open it, what
 * they asked, which notifications they opened. Nothing is inferred from outside, nothing
 * Ask history in this store stays on the phone. Switching Ask reminders off clears it.
 *
 * It answers four questions the loop needs:
 *  - **When** does this person reach for their phone? (open-hour histogram)
 *  - **How engaged** are they right now? (active days, days away)
 *  - **What is on their mind?** (recent questions, and the follow-up they never tapped)
 *  - **Which hooks work on them?** (sends and opens per [LoopBeat])
 */
object NotificationSignals {

    private const val PREFS = "orbitara_notif_signals"
    private const val KEY_HOURS = "open_hours"           // 24 comma-separated counts
    private const val KEY_LAST_OPEN = "last_open_ms"
    private const val KEY_ACTIVE_DAYS = "active_days"     // JSON array of ISO dates, last 21
    private const val KEY_QUESTIONS = "recent_questions"  // JSON array, newest first, max 6
    private const val KEY_OPEN_LOOP = "open_loop"         // a follow-up offered and not tapped
    private const val KEY_OPEN_LOOP_AT = "open_loop_at"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ── Opens ────────────────────────────────────────────────────────────────

    /** Called on every foreground. Cheap: a few integer writes. */
    fun recordAppOpen(context: Context, now: LocalDateTime = LocalDateTime.now()) {
        if (NotificationPreferenceManager.getFrequencyMode(context) == NotificationFrequencyMode.OFF) return
        val p = prefs(context)
        val hours = hourCounts(p)
        // Decay old habits slowly so a new routine wins within a couple of weeks.
        if (hours.sum() > 400) for (i in hours.indices) hours[i] = hours[i] / 2
        hours[now.hour] += 1

        val days = activeDays(p).toMutableSet().apply { add(now.toLocalDate().toString()) }
        val keep = days.sortedDescending().take(21)

        p.edit()
            .putString(KEY_HOURS, hours.joinToString(","))
            .putLong(KEY_LAST_OPEN, System.currentTimeMillis())
            .putString(KEY_ACTIVE_DAYS, JSONArray(keep).toString())
            .apply()
    }

    fun lastOpenMs(context: Context): Long = prefs(context).getLong(KEY_LAST_OPEN, 0L)

    /** Opened at any point since 4am today (a 1am open still belongs to "last night"). */
    fun openedToday(context: Context): Boolean {
        val last = lastOpenMs(context)
        if (last == 0L) return false
        val zone = ZoneId.systemDefault()
        val dayStart = LocalDate.now(zone).atTime(4, 0).atZone(zone).toInstant().toEpochMilli()
        return last >= dayStart
    }

    fun minutesSinceLastOpen(context: Context): Long {
        val last = lastOpenMs(context)
        if (last == 0L) return Long.MAX_VALUE
        return (System.currentTimeMillis() - last) / 60_000L
    }

    fun daysSinceLastOpen(context: Context): Int {
        val last = lastOpenMs(context)
        if (last == 0L) return 0
        return ((System.currentTimeMillis() - last) / 86_400_000L).toInt()
    }

    fun activeDaysLast7(context: Context): Int {
        val cutoff = LocalDate.now().minusDays(6)
        return activeDays(prefs(context)).count { runCatching { !LocalDate.parse(it).isBefore(cutoff) }.getOrDefault(false) }
    }

    /**
     * The hour this person most often opens the app inside [range], when there is enough
     * history to say (at least four opens in the range). Null means "use the default".
     */
    fun typicalOpenHour(context: Context, range: IntRange): Int? {
        val hours = hourCounts(prefs(context))
        val inRange = range.filter { it in 0..23 }
        if (inRange.sumOf { hours[it] } < 4) return null
        return inRange.maxByOrNull { hours[it] }
    }

    private fun hourCounts(p: SharedPreferences): IntArray {
        val raw = p.getString(KEY_HOURS, null)?.split(",")?.mapNotNull { it.toIntOrNull() }
        return if (raw != null && raw.size == 24) raw.toIntArray() else IntArray(24)
    }

    private fun activeDays(p: SharedPreferences): List<String> = runCatching {
        val arr = JSONArray(p.getString(KEY_ACTIVE_DAYS, "[]"))
        List(arr.length()) { arr.getString(it) }
    }.getOrDefault(emptyList())

    // ── Questions ────────────────────────────────────────────────────────────

    data class AskedQuestion(val text: String, val category: String, val atMs: Long)

    /** Topics never echoed onto a lock screen, whatever the privacy setting. */
    private val SENSITIVE = setOf("intimacy", "health", "sex", "pregnan", "divorce", "cheat", "affair", "death", "suicide", "depress")

    fun isSensitive(text: String, category: String): Boolean {
        val t = (text + " " + category).lowercase()
        return SENSITIVE.any { it in t }
    }

    fun recordQuestion(context: Context, text: String, category: String, followUp: String?, consent: Long?) {
        if (consent == null || NotificationPreferenceManager.askConsent(context) != consent) return
        val clean = text.trim().replace(Regex("\\s+"), " ")
        if (clean.length < 6 || isSensitive(clean, category)) return
        val p = prefs(context)
        val existing = recentQuestionsRaw(p)
        val next = JSONArray()
        val now = System.currentTimeMillis()
        next.put(JSONObject().put("t", clean.take(240)).put("c", category).put("at", now))
        existing.filter { it.text != clean }.take(5).forEach {
            next.put(JSONObject().put("t", it.text).put("c", it.category).put("at", it.atMs))
        }
        val edit = p.edit().putString(KEY_QUESTIONS, next.toString())
            .remove(KEY_OPEN_LOOP).remove(KEY_OPEN_LOOP_AT)
        followUp?.trim()?.takeIf { it.isNotBlank() && !isSensitive(it, category) }?.let {
            edit.putString(KEY_OPEN_LOOP, it.take(160)).putLong(KEY_OPEN_LOOP_AT, now)
        }
        edit.apply()
    }

    fun recentQuestions(context: Context, maxAgeDays: Int = 4): List<AskedQuestion> {
        if (NotificationPreferenceManager.askConsent(context) == null) return emptyList()
        val cutoff = System.currentTimeMillis() - maxAgeDays * 86_400_000L
        return recentQuestionsRaw(prefs(context)).filter { it.atMs >= cutoff && !isSensitive(it.text, it.category) }
    }

    private fun recentQuestionsRaw(p: SharedPreferences): List<AskedQuestion> = runCatching {
        val arr = JSONArray(p.getString(KEY_QUESTIONS, "[]"))
        List(arr.length()) {
            val o = arr.getJSONObject(it)
            AskedQuestion(o.optString("t"), o.optString("c"), o.optLong("at"))
        }.filter { it.text.isNotBlank() }
    }.getOrDefault(emptyList())

    fun openLoop(context: Context, maxAgeHours: Int = 48): String? {
        if (NotificationPreferenceManager.askConsent(context) == null) return null
        val p = prefs(context)
        val at = p.getLong(KEY_OPEN_LOOP_AT, 0L)
        if (at == 0L || System.currentTimeMillis() - at > maxAgeHours * 3_600_000L) return null
        return p.getString(KEY_OPEN_LOOP, null)?.takeIf { it.isNotBlank() && !isSensitive(it, "") }
    }

    fun clearAskHistory(context: Context) {
        prefs(context).edit().remove(KEY_QUESTIONS).remove(KEY_OPEN_LOOP).remove(KEY_OPEN_LOOP_AT).apply()
    }

    fun clearHistory(context: Context) {
        prefs(context).edit().clear().apply()
    }

    // ── Which hooks work ─────────────────────────────────────────────────────

    fun recordBeatSent(context: Context, beat: LoopBeat) {
        val p = prefs(context)
        p.edit().putInt("sent_${beat.name}", p.getInt("sent_${beat.name}", 0) + 1).apply()
    }

    fun recordBeatOpened(context: Context, beat: LoopBeat) {
        val p = prefs(context)
        p.edit().putInt("open_${beat.name}", p.getInt("open_${beat.name}", 0) + 1).apply()
    }

    /** Opens / sends across every beat, for the budget. Null below ten sends. */
    fun overallOpenRate(context: Context): Double? {
        val p = prefs(context)
        val sent = LoopBeat.entries.sumOf { p.getInt("sent_${it.name}", 0) }
        if (sent < 10) return null
        val opened = LoopBeat.entries.sumOf { p.getInt("open_${it.name}", 0) }
        return opened.toDouble() / sent
    }

    /**
     * A Thompson sample of this beat's open rate: Beta(opens + 1, misses + 1). Sampling
     * rather than taking the mean is what keeps the loop exploring — a hook that lost twice
     * early still gets the occasional chance to prove itself, and the reader keeps seeing
     * variety instead of the one thing that won in week one.
     */
    fun sampleBeat(context: Context, beat: LoopBeat, rng: java.util.Random): Double {
        val p = prefs(context)
        val sent = p.getInt("sent_${beat.name}", 0)
        val opened = p.getInt("open_${beat.name}", 0).coerceAtMost(sent)
        return betaSample(opened + 1.0, (sent - opened) + 1.0, rng)
    }

    private fun betaSample(a: Double, b: Double, rng: java.util.Random): Double {
        val x = gammaSample(a, rng)
        val y = gammaSample(b, rng)
        return if (x + y == 0.0) 0.5 else x / (x + y)
    }

    /** Marsaglia–Tsang, valid for shape >= 1 (always true here). */
    private fun gammaSample(shape: Double, rng: java.util.Random): Double {
        val d = shape - 1.0 / 3.0
        val c = 1.0 / Math.sqrt(9.0 * d)
        while (true) {
            var x: Double
            var v: Double
            do {
                x = rng.nextGaussian()
                v = 1.0 + c * x
            } while (v <= 0)
            v = v * v * v
            val u = rng.nextDouble()
            if (u < 1 - 0.0331 * x * x * x * x) return d * v
            if (Math.log(u) < 0.5 * x * x + d * (1 - v + Math.log(v))) return d * v
        }
    }
}
