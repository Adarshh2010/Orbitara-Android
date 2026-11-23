package com.orbitara.astrology.data

import android.content.Context

/** Records which accounts created on this device can resume unfinished profile setup. */
internal class PendingProfileSetup(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun mark(uid: String) {
        preferences.edit().putBoolean(uid, true).apply()
    }

    fun contains(uid: String): Boolean = preferences.getBoolean(uid, false)

    fun complete(uid: String) {
        preferences.edit().remove(uid).apply()
    }

    companion object {
        internal const val PREFS = "orbitara_pending_profile_setup"
    }
}
