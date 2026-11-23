package com.orbitara.astrology.data

import android.content.Context
import java.util.Locale

/**
 * The Sunday "Your week" email (iOS: WeeklyEmailPrefs.swift; backend: weeklyEmailService.js).
 *
 * In the EU, EEA, UK and Switzerland it is off until the reader turns it on; elsewhere it is on
 * until they turn it off, here or by the link in every email. The backend writes it for the
 * reader's sidereal rising sign, so [sync] sends that sign whenever the profile is in reach.
 */
object WeeklyEmailPrefs {
    private val consentRegions = setOf(
        "AT", "BE", "BG", "HR", "CY", "CZ", "DK", "EE", "FI", "FR", "DE", "GR", "HU", "IE", "IT", "LV",
        "LT", "LU", "MT", "NL", "PL", "PT", "RO", "SK", "SI", "ES", "SE", "IS", "LI", "NO", "GB", "CH",
    )

    private fun region(): String = Locale.getDefault().country.uppercase(Locale.ROOT)

    private fun prefs(context: Context) = context.getSharedPreferences("weekly_email", Context.MODE_PRIVATE)

    private fun key(owner: String) = "enabled.$owner"

    fun isOn(context: Context, owner: String): Boolean {
        val p = prefs(context)
        return if (p.contains(key(owner))) p.getBoolean(key(owner), true) else region() !in consentRegions
    }

    suspend fun set(context: Context, owner: String, on: Boolean, profile: UserProfile?) {
        prefs(context).edit().putBoolean(key(owner), on).apply()
        sync(profile, enabled = on)
    }

    suspend fun sync(profile: UserProfile?, enabled: Boolean? = null) {
        val rising = profile?.let { runCatching { com.orbitara.astrology.ui.explore.risingSignOf(it) }.getOrNull() }
        BackendApiClient.saveEmailPrefs(enabled, rising, sendRising = profile != null, country = region().takeIf { it.length == 2 })
    }
}
