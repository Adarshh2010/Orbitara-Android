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
    /**
     * Debug builds: always. Release builds: only a signed-in account listed in ADMIN_EMAILS.
     *
     * This briefly returned `true` for every build so admins could test on release builds,
     * which also let any user tap the avatar five times and force Pro locally. The
     * allow-list gives admins the same access on release builds without that.
     */
    fun allowed(): Boolean {
        if (BuildConfig.DEBUG) return true
        val email = runCatching {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.email
        }.getOrNull()?.trim()?.lowercase() ?: return false
        // ADMIN_EMAILS holds salted SHA-256 hashes (see build.gradle.kts), never addresses.
        val hash = java.security.MessageDigest.getInstance("SHA-256")
            .digest("orbitara-admin:$email".toByteArray())
            .joinToString("") { "%02x".format(it) }
        return BuildConfig.ADMIN_EMAILS.split(',')
            .map { it.trim().lowercase() }
            .any { it.isNotEmpty() && it == hash }
    }
}
