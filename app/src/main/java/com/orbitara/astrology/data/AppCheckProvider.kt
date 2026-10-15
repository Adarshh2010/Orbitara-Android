package com.orbitara.astrology.data

import android.app.Application
import com.google.android.gms.tasks.Tasks
import com.google.firebase.appcheck.FirebaseAppCheck
import java.util.concurrent.TimeUnit

/**
 * Supplies the `X-Firebase-AppCheck` token that authenticates this app to the backend.
 *
 * This is the security boundary that `BACKEND_API_KEY` never was. That key is compiled
 * into the APK, so anyone who downloads the app and unzips it holds it too — it gated
 * nothing, it only added a step. An App Check token is minted per device, expires within
 * the hour, and is signed by Google after Play Integrity confirms the caller is a genuine
 * unmodified install of this app. It cannot be lifted out of the binary because it is not
 * in the binary.
 *
 * The provider itself is variant-scoped — see [AppCheckInstaller].
 */
object AppCheckProvider {

    /**
     * How long a backend call will wait for a token.
     *
     * Deliberately short. The first attestation after a cold start involves a round trip
     * to Play services and to Google's App Check service, but every later call is served
     * from the SDK's cache in microseconds. Blocking a user-visible request for longer
     * than this is worse than sending it without a token and letting the backend decide.
     */
    private const val TOKEN_TIMEOUT_SECONDS = 6L

    @Volatile
    private var installed = false

    /**
     * Install the App Check provider. Call once, early, from
     * [com.orbitara.astrology.CosmicApplication].
     *
     * Failure is swallowed on purpose: a device with a broken or outdated Play services
     * cannot attest, and throwing here would take down `Application.onCreate` — turning a
     * degraded backend path into a crash loop at launch. Such a device simply sends no
     * token, and the backend applies its own policy.
     */
    fun initialize(application: Application) {
        if (installed) return
        try {
            AppCheckInstaller.install(application)
            installed = true
        } catch (e: Throwable) {
            // Left uninstalled; token() will return null and the caller proceeds without.
        }
    }

    /**
     * A current App Check token, or null when one cannot be obtained.
     *
     * Blocking, and safe only because every caller is already inside
     * `withContext(Dispatchers.IO)`. Using [Tasks.await] rather than adding
     * kotlinx-coroutines-play-services keeps this to zero new dependencies for one call.
     *
     * Returns null rather than an empty string so the header is omitted entirely instead
     * of being sent blank — the backend distinguishes "no token offered" from "invalid
     * token offered", and a blank value would misreport the first as the second.
     */
    fun token(): String? {
        if (!installed) return null
        return try {
            val token = Tasks.await(
                FirebaseAppCheck.getInstance().getAppCheckToken(false),
                TOKEN_TIMEOUT_SECONDS,
                TimeUnit.SECONDS
            )
            token?.token?.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * A single-use App Check token for calls that spend money (Ask, palm, paid writing).
     * The backend consumes it, so the same request cannot be replayed. Null when one cannot
     * be obtained; the backend applies its own policy, as for [token].
     */
    fun limitedUseToken(): String? {
        if (!installed) return null
        return try {
            val token = Tasks.await(
                FirebaseAppCheck.getInstance().limitedUseAppCheckToken,
                TOKEN_TIMEOUT_SECONDS,
                TimeUnit.SECONDS
            )
            token?.token?.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            null
        }
    }
}
