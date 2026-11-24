package com.orbitara.astrology.data

import android.content.Context
import java.util.Locale

/**
 * The Sunday "Your week" email (iOS: WeeklyEmailPrefs.swift; backend: weeklyEmailService.js).
 *
 * Agreeing to the Terms and Privacy Policy at sign-up includes the weekly email, so it is on for
 * everyone until they turn it off, here or by the link in every email. The backend writes it for the
 * reader's sidereal rising sign, so [sync] sends that sign whenever the profile is in reach.
 */
object WeeklyEmailPrefs {
    private fun region(): String = Locale.getDefault().country.uppercase(Locale.ROOT)

    private fun prefs(context: Context) = context.getSharedPreferences("weekly_email", Context.MODE_PRIVATE)

    private fun key(owner: String) = "enabled.$owner"

    fun isOn(context: Context, owner: String): Boolean {
        val p = prefs(context)
        return if (p.contains(key(owner))) p.getBoolean(key(owner), true) else true
    }

    suspend fun set(context: Context, owner: String, on: Boolean, profile: UserProfile?) {
        prefs(context).edit().putBoolean(key(owner), on).apply()
        sync(profile, enabled = on)
    }

    suspend fun sync(profile: UserProfile?, enabled: Boolean? = null) {
        val rising = profile?.let { runCatching { com.orbitara.astrology.ui.explore.risingSignOf(it) }.getOrNull() }
        val birthDate = profile?.let { p ->
            p.birthYear.toIntOrNull()?.takeIf { p.birthMonth in 1..12 && p.birthDay in 1..31 }
                ?.let { String.format(Locale.ROOT, "%04d-%02d-%02d", it, p.birthMonth, p.birthDay) }
        }
        val firstName = profile?.name?.trim()?.split(" ")?.firstOrNull()?.takeIf { it.isNotBlank() }
        BackendApiClient.saveEmailPrefs(enabled, rising, sendRising = profile != null, country = region().takeIf { it.length == 2 },
            birthDate = birthDate, firstName = firstName)
    }
}
