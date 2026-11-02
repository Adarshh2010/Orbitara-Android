package com.orbitara.astrology.data

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import java.time.LocalDate

/**
 * The quiet "something new here" dots in Explore and on its tab. Tarot has a fresh card every
 * day, so its dot returns each morning until the reader opens it; palm reading and compatibility
 * are new until they are first opened. Opening a feature clears its dot. Kept per account.
 */
object ExploreNews {

    enum class Item(val key: String, val daily: Boolean) {
        TAROT("tarot", daily = true),
        PALM("palm", daily = false),
        COMPATIBILITY("compatibility", daily = false),
    }

    const val PREFS = "orbitara_explore_news"

    /** Bumped on every change so the tab and the tiles redraw together. */
    val version = mutableIntStateOf(0)

    fun isNew(context: Context, item: Item, today: LocalDate = LocalDate.now()): Boolean {
        val seen = prefs(context).getString(item.key, null)
        return if (item.daily) seen != today.toString() else seen == null
    }

    fun anyNew(context: Context, today: LocalDate = LocalDate.now()): Boolean =
        Item.entries.any { isNew(context, it, today) }

    fun markSeen(context: Context, item: Item, today: LocalDate = LocalDate.now()) {
        if (!isNew(context, item, today)) return
        prefs(context).edit().putString(item.key, today.toString()).apply()
        version.intValue++
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
