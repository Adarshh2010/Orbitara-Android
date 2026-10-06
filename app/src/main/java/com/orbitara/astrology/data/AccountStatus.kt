package com.orbitara.astrology.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * Whether the backend has told this install that the account is suspended.
 *
 * Set by [BackendApiClient] when any backend call answers `403` with `{ "blocked": true }`.
 * While set, the app shows the suspended screen and [BackendApiClient] refuses further calls
 * (other than `/app-config`). Kept in memory only: a cold start probes once more, so an account
 * that has been unblocked in the Control Center recovers without reinstalling.
 */
object AccountStatus {
    private val _blocked = MutableStateFlow(false)
    val blocked: StateFlow<Boolean> = _blocked.asStateFlow()

    val isBlocked: Boolean get() = _blocked.value

    fun markBlocked() {
        _blocked.value = true
    }

    /** Lets the suspended screen probe again (e.g. after the user contacted support). */
    fun clear() {
        _blocked.value = false
    }

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** True when an error body is the backend's blocked-account answer. Pure, for tests. */
    fun isBlockedBody(body: String?): Boolean {
        if (body.isNullOrBlank()) return false
        val obj = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject ?: return false
        return (obj["blocked"] as? JsonPrimitive)?.booleanOrNull == true
    }
}
