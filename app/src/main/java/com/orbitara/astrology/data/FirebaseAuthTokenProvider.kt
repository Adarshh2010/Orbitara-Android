package com.orbitara.astrology.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

object FirebaseAuthTokenProvider {
    private val sessionMutex = Mutex()

    suspend fun uid(): String? = ensureUser()?.uid

    /**
     * An ID token for the current user, or null.
     *
     * Null used to mean two different things — "nobody is signed in" and "the hourly token
     * refresh failed" — and callers could not tell them apart, so a signed-in reader on a
     * flaky connection was told to sign in. The refresh is retried once, forced, after a short
     * pause; use [hasSignedInUser] to tell a missing account from a failed refresh.
     */
    suspend fun token(): String? = ensureUser()?.let { tokenFor(it) }

    internal suspend fun tokenForAccount(uid: String, allowAnonymous: Boolean = false): String? {
        val user = FirebaseAuth.getInstance().currentUser
            ?.takeIf { it.uid == uid && (allowAnonymous || !it.isAnonymous) } ?: return null
        return tokenFor(user)
    }

    private suspend fun tokenFor(user: FirebaseUser): String? {
        suspend fun fetch(force: Boolean): String? = runCatching {
            user.getIdToken(force).await()?.token?.takeIf { it.isNotBlank() }
        }.getOrNull()
        return fetch(force = false) ?: run {
            kotlinx.coroutines.delay(700)
            fetch(force = true)
        }
    }

    /** Forces a new ID token, for a request the server refused as expired. */
    suspend fun forceRefresh(): Boolean = runCatching {
        FirebaseAuth.getInstance().currentUser?.getIdToken(true)?.await()?.token != null
    }.getOrDefault(false)

    /** True when Firebase holds a user for this device, whether or not a token is fresh. */
    fun hasSignedInUser(): Boolean = runCatching { FirebaseAuth.getInstance().currentUser != null }.getOrDefault(false)

    fun currentUid(): String? = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()

    /**
     * The signed-in user, signing in anonymously if there is not one yet — or null.
     *
     * ## Why this cannot be allowed to throw
     *
     * This crashed the app on launch. `signInAnonymously().await()` threw
     * `FirebaseAuthException: This operation is restricted to administrators only`, which is
     * what Firebase returns when **Anonymous sign-in is disabled** for the project. Every
     * caller reaches this from a bare `launch { }` on `Dispatchers.IO` — `CosmicApplication`
     * and `BillingManager.init` both do — and an uncaught exception in a coroutine with no
     * handler propagates to the thread's default handler and takes the process down. The
     * observed trace was `FATAL EXCEPTION: DefaultDispatcher-worker-1`, with a
     * `DiagnosticCoroutineContextException` naming the `StandaloneCoroutine` that leaked it.
     *
     * So a single console setting — one the app cannot see and the user cannot fix — was a
     * hard crash on every cold start. That is the wrong failure mode regardless of the
     * setting: authentication is a *network- and config-dependent* operation, and the whole
     * signature of this file is nullable precisely because it is expected to fail. Both
     * public functions already return `String?`, and every consumer treats null as "no
     * session" and degrades to local data. The contract was right; only the delivery was.
     *
     * Caught broadly on purpose. The interesting failures here are not a fixed set:
     * anonymous auth disabled, no network, an App Check rejection, a quota, a clock skew.
     * None of them is worth crashing for, and all of them mean the same thing to callers.
     *
     * The remaining fix is not in this file: enable Anonymous sign-in under
     * Firebase console › Authentication › Sign-in method. Until then the app runs, and
     * anything needing a backend session degrades instead of dying.
     */
    private suspend fun ensureUser(): FirebaseUser? = sessionMutex.withLock {
        val auth = FirebaseAuth.getInstance()
        auth.currentUser?.let { return@withLock it }

        try {
            auth.signInAnonymously().await().user
        } catch (e: Exception) {
            // Logged once per failure rather than silently swallowed: the cause is almost
            // always a project configuration the developer has to change, and a silent null
            // here presents as "the backend is down" for the rest of the session.
            if (com.orbitara.astrology.BuildConfig.DEBUG) {
                android.util.Log.w(
                    "FirebaseAuthToken",
                    "Anonymous sign-in failed (${e.javaClass.simpleName}: ${e.message}). " +
                        "If this says 'restricted to administrators', enable Anonymous " +
                        "sign-in in Firebase console > Authentication > Sign-in method.",
                    e,
                )
            }
            AnalyticsManager.logCustomAttribute(
                "anon_auth_failed",
                "${e.javaClass.simpleName}: ${e.message}".take(200),
            )
            null
        }
    }
}
