package com.orbitara.astrology.data

import android.content.Context
import java.util.UUID

/**
 * A stable identifier for this caller, sent to the backend as `x-client-id`.
 *
 * The backend rate limiter keys on this instead of the source IP. Keying on IP alone
 * is wrong for a mobile audience: carriers put very large numbers of subscribers
 * behind carrier-grade NAT, so one egress IP can represent thousands of real users
 * who would then consume each other's request budget and get 429s for traffic that
 * was never theirs.
 *
 * This is deliberately *not* a security token — it is self-asserted and a hostile
 * client can change it. Access is gated by the backend API key, and spend is bounded
 * by the question balance. This value exists to make throttling fair, nothing more, so
 * it carries no secret and needs no protection.
 *
 * Prefers the Firebase uid so the same person is recognised across a reinstall, and
 * falls back to a per-install UUID for signed-out users.
 */
object ClientIdProvider {
    private const val PREFS_NAME = "cosmic_sync_prefs"
    private const val KEY_INSTALL_ID = "install_id"

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var cachedInstallId: String? = null

    /** Called once from [com.orbitara.astrology.CosmicApplication]. */
    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    /**
     * The current client id, or null if the provider was never initialized.
     *
     * Null is a valid outcome, not an error: the backend falls back to IP-based
     * limiting when the header is absent, so a request is never blocked by this.
     */
    fun current(): String? {
        AuthManager.getCurrentUser()?.uid?.takeIf { it.isNotBlank() }?.let { return it }
        return installId()
    }

    private fun installId(): String? {
        cachedInstallId?.let { return it }
        val context = appContext ?: return null
        return synchronized(this) {
            cachedInstallId ?: run {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val existing = prefs.getString(KEY_INSTALL_ID, null)
                val id = if (!existing.isNullOrBlank()) {
                    existing
                } else {
                    UUID.randomUUID().toString().also {
                        prefs.edit().putString(KEY_INSTALL_ID, it).apply()
                    }
                }
                cachedInstallId = id
                id
            }
        }
    }
}
