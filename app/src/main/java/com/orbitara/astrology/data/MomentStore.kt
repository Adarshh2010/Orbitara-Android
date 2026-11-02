package com.orbitara.astrology.data

import android.content.Context
import com.orbitara.astrology.data.moments.MomentCatalog
import com.orbitara.astrology.data.moments.MomentEngine
import java.security.MessageDigest

/** Bounded, account-scoped plans and seen history. Daypart plans stay steady across openings. */
internal class MomentStore(context: Context, identity: String) {
    companion object { const val PREFS = "orbitara_personal_moments" }
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val prefix = MessageDigest.getInstance("SHA-256").digest(identity.toByteArray()).joinToString("") { "%02x".format(it) } + ":"
    fun plan(context: MomentEngine.Context): List<MomentEngine.Pick> {
        val key = prefix + "plan:" + context.slot
        val pinned = runCatching { prefs.getString(key, null)?.split(',') }.getOrNull().orEmpty()
        val picks = MomentEngine.choose(context, recent(context.dayNumber), pinned)
        val edit = prefs.edit().putString(key, picks.joinToString(",") { it.note.id }).putLong(prefix + "plan_day:" + context.slot, context.dayNumber)
        // There are only a few plans per local day. Remove plans older than 45 days.
        prefs.all.forEach { (oldKey, value) ->
            if (oldKey.startsWith(prefix + "plan_day:") && value is Long && value < context.dayNumber - 45) {
                edit.remove(oldKey).remove(prefix + "plan:" + oldKey.removePrefix(prefix + "plan_day:"))
            }
        }
        edit.apply()
        return picks
    }
    fun recent(day: Long): Set<String> = prefs.all.mapNotNull { (key, value) ->
        if (key.startsWith(prefix + "seen:") && value is Long && value in (day - 14)..day) key.removePrefix(prefix + "seen:") else null
    }.toSet()
    fun shown(id: String, day: Long) { if (MomentCatalog.get(id) != null) prefs.edit().putLong(prefix + "seen:" + id, day).apply() }
}
