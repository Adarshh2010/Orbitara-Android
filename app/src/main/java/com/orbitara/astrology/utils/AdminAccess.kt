package com.orbitara.astrology.utils

import com.orbitara.astrology.BuildConfig

/**
 * Who may open the hidden admin panel.
 *
 * Debug builds: anyone (QA). Release builds: only signed-in accounts listed in
 * ADMIN_EMAILS (local.properties, never committed). The panel is reached by tapping the
 * Profile avatar five times; nothing about it is visible in the interface.
 *
 * This gates a screen, not entitlements: Pro, credits and report access remain decided by
 * the server, so a device that somehow opened the panel still could not grant itself Pro.
 */
object AdminAccess {
    fun allowed(): Boolean {
        if (BuildConfig.DEBUG) return true
        val email = runCatching {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.email
        }.getOrNull()?.trim()?.lowercase() ?: return false
        return BuildConfig.ADMIN_EMAILS.split(',')
            .map { it.trim().lowercase() }
            .any { it.isNotEmpty() && it == email }
    }
}
