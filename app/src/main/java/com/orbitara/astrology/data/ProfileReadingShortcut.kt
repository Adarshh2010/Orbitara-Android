package com.orbitara.astrology.data

import android.content.Context

/** A reader's choice survives navigation and restarts, and is cleared on sign-out. */
internal object ProfileReadingShortcut {
    const val PREFS = "orbitara_profile_reading_shortcut"
    fun isHidden(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("hidden", false)
    fun setHidden(context: Context, hidden: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("hidden", hidden).apply()
    }
}
