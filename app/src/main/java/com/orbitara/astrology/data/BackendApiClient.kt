package com.orbitara.astrology.data

import com.orbitara.astrology.data.reports.ReportWriting
import com.orbitara.astrology.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.json.JSONArray
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.UUID

class PremiumRequiredException(val deepReading: Boolean = false) : Exception("Premium entitlement required")

/** The request needs a Firebase-authenticated session and none was attached. */
class SignInRequiredException : java.io.IOException("A signed-in session is required")
open class AskBackendException(
    message: String,
    val statusCode: Int? = null,
    cause: Throwable? = null,
) : IOException(message, cause)
class AskAuthConfigurationException(statusCode: Int, detail: String?) : AskBackendException(
    message = "Authentication failed for /ask (${detail ?: "unauthorized"})",
    statusCode = statusCode,
)
class AskUpstreamException(
    statusCode: Int,
    detail: String?,
    val retryAfterSeconds: Int? = null,
) : AskBackendException(
    message = "Upstream failure from /ask (${detail ?: "http $statusCode"})",
    statusCode = statusCode,
)
class AskClientRequestException(statusCode: Int, detail: String?) : AskBackendException(
    message = "Request rejected by /ask (${detail ?: "http $statusCode"})",
    statusCode = statusCode,
)
class AskReleasedException(val retryAfterSeconds: Int? = null) : AskBackendException("The question was returned")
/** A Pro reader has used today's questions and holds no purchased ones. */
class ProDailyCapException(message: String?) : AskBackendException(
    message = message ?: "You've used today's Pro questions. They come back at midnight, or you can keep going with a question pack.",
    statusCode = 429,
)

class AskNetworkException(cause: Throwable) : AskBackendException(
    message = "Network failure while calling /ask",
    cause = cause,
)

/**
 * There is no signed-in user, so no Firebase ID token can be attached.
 *
 * Distinct from [AskAuthConfigurationException] because the two need opposite words. A 401 that
 * arrives *with* a token is a project misconfiguration and the user can do nothing but wait; a
 * request with no token at all is simply a signed-out user, and the only useful thing to say is
 * "sign in". Collapsing them told every new user that authentication was "misconfigured" and to
 * "contact support", behind a Try again button that could never succeed.
 *
 * This project has Anonymous sign-in switched off deliberately, which makes signed-out the
 * default state of a fresh install rather than an edge case — so this is the first thing most
 * users would have hit.
 */
class AskSignInRequiredException : AskBackendException(
    message = "No signed-in user; /ask requires a Firebase ID token",
    statusCode = 401,
)

/**
 * A snapshot of the server's view of this account.
 *
 * [compatibilityReportsGranted] and [compatibilityReportsUsed] are both carried because
 * the server stores both and the difference is the only correct source of "how many
 * reports can this person open". The field the endpoint spells
 * `compatibilityReportsRemaining` is in fact the *granted* running total — it is only
 * ever incremented, by a purchase or by the 30-day streak milestone — and
 * `compatibilityUsed` is the matching consumed total.
 *
 * The used count used to be dropped on the floor here and re-derived on the client by
 * comparing the granted total against the number of reports a subscription included.
 * That inference happened to work only while subscriptions included a fixed two; with
 * the Pro grant removed it collapses to "used is always zero", which would hand every
 * spent report back on the next sync. Carry the server's number instead of guessing it.
 */
data class AccountState(
    val questions: Int,
    val isPremium: Boolean,
    val natalChartUnlocked: Boolean,
    /** Reports ever granted to this account, by purchase or streak. Monotonic. */
    val compatibilityReportsGranted: Int,
    /** Reports this account has already opened. Monotonic. */
    val compatibilityReportsUsed: Int,
    val adsRemainingToday: Int = 0,
    /** Pro: questions left in today's allowance; null when the server did not say. */
    val dailyQuestionsRemaining: Int? = null,
    /** The one number to show: today's Pro questions left plus the wallet. */
    val questionsAvailable: Int = questions,
    val questionPurchaseConfirmed: Boolean? = null,
) {
    /** Reports the user may still open. The only figure a gate should read. */
    val compatibilityReportsRemaining: Int
        get() = (compatibilityReportsGranted - compatibilityReportsUsed).coerceAtLeast(0)
}

data class CompatibilityConsumeResult(
    val consumed: Boolean,
    val account: AccountState?,
)

/** Outcome of a `/partner` call ("your person"). */
sealed interface PartnerCallResult {
    /** 2xx, with the server's `{ partner, changesLeft, nextFreeChangeAt, credits }`. */
    data class Ok(val json: JSONObject) : PartnerCallResult

    /** 402 `change_limit`: both free changes are used and no bought change is left. */
    data class LimitReached(val json: JSONObject?) : PartnerCallResult

    /** Refused for another reason: 400 invalid input, 401/403 not signed in. */
    data class Rejected(val code: Int) : PartnerCallResult

    /** No backend, no network, or a server error. */
    data object Unavailable : PartnerCallResult
}

/**
 * Backend API client for secure server-side API calls.
 * Falls back to direct API calls if backend is unavailable.
 */
private val askClosingQuestion = Regex("""[^.!?।。！？؟\n]+[?？؟]["'”’）)\]]*$""")

internal fun boundedAskHistoryAnswer(answer: String): String {
    val body = answer.substringBefore("[[ORBITARA_META]]").trim()
    if (body.length <= 500) return body
    val closing = askClosingQuestion.find(body)?.value?.trim()?.takeIf { it.length <= 200 }
        ?: return body.take(500)
    return body.take(497 - closing.length).trimEnd() + " …\n" + closing
}

object BackendApiClient {
    
    private const val BACKEND_URL = BuildConfig.BACKEND_URL
    private const val API_KEY = BuildConfig.BACKEND_API_KEY
    
    /**
     * Blocked-account handling for every backend call in one place.
     *
     * A `403` whose body is `{ "blocked": true }` marks the account suspended (the app then
     * shows the suspended screen); after that, backend calls fail fast with an IOException —
     * which every caller already treats as "unavailable" — except `/app-config`, which the
     * suspended screen still needs for the support address. Requests to other hosts (the
     * debug-only direct model fallbacks share this client) pass through untouched.
     */
    private val blockedAccountInterceptor = okhttp3.Interceptor { chain ->
        val request = chain.request()
        val isBackend = isBackendAvailable() && request.url.toString().startsWith(BACKEND_URL)
        if (isBackend && AccountStatus.isBlocked && request.url.encodedPath.endsWith("/app-config").not()) {
            throw IOException("Account suspended")
        }
        val response = chain.proceed(request)
        if (isBackend && response.code == 403) {
            val peek = runCatching { response.peekBody(4096).string() }.getOrNull()
            if (AccountStatus.isBlockedBody(peek)) AccountStatus.markBlocked()
        }
        response
    }

    private val client = OkHttpClient.Builder()
        .addInterceptor(blockedAccountInterceptor)
        .callTimeout(30, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()
    
    private fun isBackendAvailable(): Boolean {
        return BACKEND_URL.isNotBlank() && BACKEND_URL != "NO_BACKEND_URL"
    }

    /**
     * Largest response body this client will hold in memory.
     *
     * The backend is trusted, but "trusted" is not "incapable of returning something
     * enormous" — a misrouted response or a compromised upstream would otherwise be read
     * to completion on a phone. 1 MiB is far above any real payload here: the biggest is
     * a full planet-position chart at a few KB.
     */
    private const val MAX_RESPONSE_BYTES = 1 * 1024 * 1024
    private const val MAX_SYSTEM_OVERRIDE_CHARS = 24_000

    /**
     * Read at most [MAX_RESPONSE_BYTES] from a response body.
     *
     * Returns null when the body exceeds the cap rather than a truncated string —
     * half a JSON document is not data, and silently parsing a prefix is how partial
     * content turns into wrong content.
     */
    private fun readBounded(body: okhttp3.ResponseBody): String? {
        val buffer = ByteArray(8 * 1024)
        val out = java.io.ByteArrayOutputStream()
        body.byteStream().use { stream ->
            while (true) {
                val read = stream.read(buffer)
                if (read == -1) break
                if (out.size() + read > MAX_RESPONSE_BYTES) return null
                out.write(buffer, 0, read)
            }
        }
        return out.toString("UTF-8").takeIf { it.isNotEmpty() }
    }

    /**
     * Adds the headers every backend call needs.
     *
     * `X-Firebase-AppCheck` is the actual authenticator: a short-lived, device-bound,
     * Google-signed attestation that this is a genuine install of this app. It is what
     * makes `x-backend-api-key` obsolete — that key is compiled into the APK and is
     * therefore public the moment the app is downloadable, so it never distinguished a
     * real client from an extracted one. The key is still sent so a backend that has not
     * yet had App Check enforcement switched on keeps working; once
     * `APPCHECK_REQUIRED=true` is set server-side, the key alone stops being sufficient.
     *
     * `x-client-id` is what the backend rate limiter keys on. Without it the limiter
     * falls back to the source IP, and on mobile carriers that means thousands of
     * users sharing one NAT address burn each other's request budget. Omitted rather
     * than faked when unavailable — an absent header is handled server-side, a
     * fabricated one would pool unrelated users under a single key.
     */
    private suspend fun Request.Builder.withStandardHeaders(
        limitedUse: Boolean = false,
        sessionToken: String? = null,
    ): Request.Builder {
        if (API_KEY.isNotBlank() && API_KEY != "NO_API_KEY") {
            addHeader("x-backend-api-key", API_KEY)
        }
        AppCheckProvider.token()?.let { addHeader("X-Firebase-AppCheck", it) }
        // Calls that spend money also carry a single-use App Check token, which the backend
        // consumes, so a captured request cannot be replayed (replay protection).
        if (limitedUse) AppCheckProvider.limitedUseToken()?.let { addHeader("X-Firebase-AppCheck-Limited", it) }
        (sessionToken ?: FirebaseAuthTokenProvider.token())?.let { addHeader("Authorization", "Bearer $it") }
        ClientIdProvider.current()?.let { addHeader("x-client-id", it) }
        val offsetMinutes = java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()) / (60 * 1000)
        addHeader("x-timezone-offset", offsetMinutes.toString())
        return this
    }
    
    /**
     * Generate an astrological reading through the backend Cloud Function proxy (/ask).
     *
     * The server chooses the model (see backend pricing.js and budgetService) and reaches it
     * through one OpenRouter key; the app sends no model choice and holds no model keys.
     *
     * [deepAnalysis] is the single cost dial. It is not "does this user pay" — it is
     * "has this user asked for the expensive answer", which a subscriber controls from
     * the Ask header. See SubscriptionManager.isDeepAnalysisActive.
     */
    suspend fun askCosmos(
        prompt: String,
        systemOverride: String? = null,
        userName: String? = null,
        requestedModel: String? = null,
        category: String = "",
        deepAnalysis: Boolean = false,
        metered: Boolean = false,
        requestId: String = UUID.randomUUID().toString(),
        surfaceErrors: Boolean = false,
        /** Recent (question, answer) turns, oldest first, so follow-ups keep their context. */
        history: List<Pair<String, String>> = emptyList(),
        /** The reader's Ask language from Profile; the answer is written in it, whatever the question's language. */
        answerLanguage: String? = null,
        expectedAccountEpoch: Int? = null,
        expectedAccountUid: String? = null,
        shouldSend: (() -> Boolean)? = null,
    ): String? = withContext(Dispatchers.IO) {
        fun checkAccount() {
            if (expectedAccountEpoch != null && (AccountScopedData.epoch.intValue != expectedAccountEpoch ||
                    FirebaseAuthTokenProvider.currentUid() != expectedAccountUid)) {
                throw CancellationException("Ask account changed")
            }
        }
        checkAccount()
        // /ask rejects systemOverride > 12_000 characters with a 400, and this used to collapse
        // into the same generic REQUEST_FAILED card as a timeout. Clamping at the transport
        // boundary keeps large chart contexts diagnosable instead of masquerading as "chat broke".
        val boundedSystemOverride = systemOverride
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { raw ->
                if (raw.length <= MAX_SYSTEM_OVERRIDE_CHARS) raw
                else {
                    AnalyticsManager.logBreadcrumb(
                        "ask /ask systemOverride clipped ${raw.length}->$MAX_SYSTEM_OVERRIDE_CHARS chars"
                    )
                    raw.take(MAX_SYSTEM_OVERRIDE_CHARS)
                }
            }

        if (!isBackendAvailable()) {
            // Every answer comes from the server: the app holds no model keys and never calls a
            // model provider itself.
            if (surfaceErrors) {
                throw AskNetworkException(IllegalStateException("BACKEND_URL is not configured"))
            }
            return@withContext null
        }

        val jsonBody = JSONObject().apply {
            put("prompt", prompt)
            if (!userName.isNullOrBlank()) put("userName", userName)
            if (category.isNotBlank()) put("category", category)
            put("depth", if (deepAnalysis) "deep" else "brief")
            put("metered", metered)
            put("requestId", requestId)
            // The reader's chart context. It was built on every question and never sent, so
            // the server answered without the chart it tells the model to cite.
            boundedSystemOverride?.let { put("systemOverride", it) }
            answerLanguage?.trim()?.takeIf { it.isNotEmpty() }?.let { put("language", it) }
            if (history.isNotEmpty()) {
                put("history", JSONArray().apply {
                    history.takeLast(4).forEach { (q, a) ->
                        put(JSONObject().apply {
                            put("q", q.take(300))
                            put("a", boundedAskHistoryAnswer(a))
                        })
                    }
                })
            }
        }

        // Checked before the request is sent, not after the 401 comes back, so the reason is
        // known rather than inferred. With Anonymous sign-in disabled for this project there is
        // no token for a signed-out user, and the round trip can only ever return 401 — spending
        // it also spends the daily rate-limit budget and shows the user a network error for what
        // is really a missing account.
        if (surfaceErrors && FirebaseAuthTokenProvider.token() == null) {
            // A user who is signed in but whose token could not be refreshed has a connection
            // problem, not a missing account: show the retry card, never "Sign in".
            if (FirebaseAuthTokenProvider.hasSignedInUser()) {
                throw AskNetworkException(java.io.IOException("ID token refresh failed"))
            }
            throw AskSignInRequiredException()
        }

        suspend fun buildRequest(body: JSONObject) = Request.Builder()
            .url("$BACKEND_URL/ask")
            .withStandardHeaders(limitedUse = true)
            .addHeader("content-type", "application/json")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        suspend fun executeAsk(): okhttp3.Response {
            val request = buildRequest(jsonBody)
            checkAccount()
            if (shouldSend?.invoke() == false) throw IOException("Ask recovery changed")
            return askClient.newCall(request).execute()
        }

        try {
            var call = executeAsk()
            // A server deployed before the context limit was raised answers 400 "Context too
            // long" above 12,000 characters. Retry once at that size: the answer rules and the
            // reader's details sit first in the context, so only persona text is trimmed.
            if (call.code == 400 && (boundedSystemOverride?.length ?: 0) > 12_000) {
                val peek = runCatching { call.peekBody(2048).string() }.getOrDefault("")
                if (peek.contains("Context too long", ignoreCase = true)) {
                    call.close()
                    AnalyticsManager.logBreadcrumb("ask /ask 400 context too long; retrying at 12000")
                    jsonBody.put("systemOverride", boundedSystemOverride!!.take(12_000))
                    call = executeAsk()
                }
            }
            // The app believed this account was Pro (a debug entitlement, or a subscription
            // that lapsed mid-session) but the server does not. A standard question can
            // still use the allowance. Deep Reading must keep the requested depth.
            if (call.code == 403 && !metered && !deepAnalysis && surfaceErrors &&
                category !in setOf("compat_insight", "transit_notification", "streak_reveal")
            ) {
                val peek = runCatching { call.peekBody(2048).string() }.getOrDefault("")
                if (peek.contains("Premium entitlement required", ignoreCase = true)) {
                    call.close()
                    AnalyticsManager.logBreadcrumb("ask /ask 403 for a client-side Pro; retrying metered")
                    jsonBody.put("metered", true)
                    jsonBody.put("depth", "brief")
                    call = executeAsk()
                }
            }
            // An ID token can expire between the check above and the server reading it (or the
            // device clock can be off). Refresh it once and resend the same requestId, which the
            // server de-duplicates, before treating a signed-in reader as signed out.
            if (call.code == 401 && FirebaseAuthTokenProvider.hasSignedInUser()) {
                call.close()
                if (FirebaseAuthTokenProvider.forceRefresh()) call = executeAsk()
                else throw AskNetworkException(java.io.IOException("ID token refresh failed after 401"))
            }
            call.use { response ->
                val responseBody = response.body?.let(::readBounded)
                val json = responseBody?.let { runCatching { JSONObject(it) }.getOrNull() }
                checkAccount()
                json?.optJSONObject("account")?.let(::applyAccountState)
                val backendError = json?.optString("error")?.takeIf { it.isNotBlank() }

                when (response.code) {
                    403 -> throw PremiumRequiredException(deepReading = json?.optString("code") == "deep_pro_required")
                    401 -> {
                        AnalyticsManager.logBreadcrumb("ask /ask http=401 ${backendError ?: ""}")
                        if (surfaceErrors) throw AskAuthConfigurationException(401, backendError)
                        return@withContext null
                    }
                }
                if (!response.isSuccessful) {
                    AnalyticsManager.logBreadcrumb("ask /ask http=${response.code}")
                    if (surfaceErrors) {
                        val wait = if (response.code == 429 || response.code == 503) {
                            response.header("Retry-After")?.trim()?.toIntOrNull()?.takeIf { it > 0 }
                                ?: json?.optLong("retryAfterMs")?.takeIf { it > 0 }
                                    ?.let { ((it - 1) / 1_000 + 1).coerceAtMost(Int.MAX_VALUE.toLong()).toInt() }
                        } else null
                        if ((response.code == 409 || response.code == 503) && json?.optString("code") == "ask_released" &&
                            json.optString("requestId") == requestId) throw AskReleasedException(wait)
                        if (response.code == 429 && json?.optString("code") == "pro_daily_cap") {
                            throw ProDailyCapException(backendError)
                        }
                        if (response.code == 429 || response.code >= 500) {
                            throw AskUpstreamException(response.code, backendError, wait)
                        }
                        throw AskClientRequestException(response.code, backendError)
                    }
                    return@withContext null
                }
                val answer = json?.optString("responseText", "")?.takeIf { it.isNotBlank() }
                if (answer != null) {
                    json.optString("model")?.takeIf { it.isNotBlank() }?.let {
                        AnalyticsManager.logBreadcrumb("ask answered by $it (deep=$deepAnalysis)")
                    }
                    return@withContext answer
                }
                if (surfaceErrors) throw AskUpstreamException(502, "Empty response from /ask")
                return@withContext null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: PremiumRequiredException) {
            throw e
        } catch (e: AskBackendException) {
            throw e
        } catch (e: Exception) {
            if (surfaceErrors) throw AskNetworkException(e)
            return@withContext null
        }
    }

    suspend fun refreshAccountState(reconcilePurchases: Boolean = false): AccountState? =
        refreshAccountState(reconcilePurchases, expectedAccount = null)

    internal suspend fun refreshAccountState(
        reconcilePurchases: Boolean,
        expectedAccount: BillingAccount?,
        questionPurchase: JSONObject? = null,
    ): AccountState? =
        withContext(Dispatchers.IO) {
            if (!isBackendAvailable()) return@withContext null
            val token = if (expectedAccount != null) {
                if (!expectedAccount.isCurrent()) return@withContext null
                FirebaseAuthTokenProvider.tokenForAccount(expectedAccount.owner) ?: return@withContext null
            } else null
            val builder = Request.Builder()
                .url("$BACKEND_URL/${if (reconcilePurchases) "sync-purchases" else "account-state"}")
                .withStandardHeaders(sessionToken = token)
            if (expectedAccount?.isCurrent() == false) return@withContext null
            val request = if (reconcilePurchases) {
                val body = JSONObject().put("questionPurchase", questionPurchase)
                builder.post(body.toString().toRequestBody("application/json".toMediaType())).build()
            } else {
                builder.get().build()
            }

            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val json = response.body?.let(::readBounded)?.let(::JSONObject)
                        ?: return@withContext null
                    if (expectedAccount == null) applyAccountState(json)
                    else withContext(Dispatchers.Main.immediate) {
                        if (expectedAccount.isCurrent()) applyAccountState(json) else null
                    }
                }
            } catch (_: Exception) {
                null
            }
        }

    suspend fun consumeCompatibilityReport(): CompatibilityConsumeResult? =
        withContext(Dispatchers.IO) {
            if (!isBackendAvailable()) return@withContext null
            val request = Request.Builder()
                .url("$BACKEND_URL/consume-compatibility-report")
                .withStandardHeaders()
                .post("{}".toRequestBody("application/json".toMediaType()))
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    val json = response.body?.let(::readBounded)?.let { body ->
                        runCatching { JSONObject(body) }.getOrNull()
                    }
                    val account = json?.optJSONObject("account")?.let(::applyAccountState)

                    if (response.code == 402) {
                        return@withContext CompatibilityConsumeResult(
                            consumed = false,
                            account = account,
                        )
                    }
                    if (!response.isSuccessful) return@withContext null

                    val consumed = json?.optBoolean("consumed", false) ?: false
                    return@withContext CompatibilityConsumeResult(
                        consumed = consumed,
                        account = account,
                    )
                }
            } catch (_: Exception) {
                null
            }
        }

    /** Outcome of redeeming a referral code, so the caller knows whether to retry. */
    sealed interface ReferralClaimOutcome {
        /** Redeemed; the account state in the response has already been applied. */
        data object Redeemed : ReferralClaimOutcome
        /** The server gave a final answer (unknown code, own code, already redeemed). Do not retry. */
        data object Rejected : ReferralClaimOutcome
        /** Network or server trouble. Keep the code and retry on a later launch. */
        data object RetryLater : ReferralClaimOutcome
    }

    suspend fun claimReferral(code: String): ReferralClaimOutcome = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) return@withContext ReferralClaimOutcome.RetryLater
        try {
            val json = JSONObject().apply { put("code", code) }
            val body = json.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url("$BACKEND_URL/referral/claim")
                .withStandardHeaders()
                .post(body)
                .build()
            client.newCall(request).execute().use { response ->
                val obj = response.body?.let { readBounded(it) }
                    ?.let { runCatching { JSONObject(it) }.getOrNull() }
                obj?.optJSONObject("account")?.let { applyAccountState(it) }
                when {
                    response.isSuccessful -> ReferralClaimOutcome.Redeemed
                    response.code in 400..499 && response.code != 401 && response.code != 429 ->
                        ReferralClaimOutcome.Rejected
                    else -> ReferralClaimOutcome.RetryLater
                }
            }
        } catch (_: Exception) {
            ReferralClaimOutcome.RetryLater
        }
    }

    /**
     * A bought report's PDF, emailed to the account's own address (backend POST /report-email).
     * Returns the address it went to ("" when the server did not say), or null on failure.
     */
    suspend fun sendReportEmail(title: String, filename: String, pdfBase64: String): String? = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) return@withContext null
        try {
            val json = JSONObject().apply {
                put("title", title)
                put("filename", filename)
                put("pdf", pdfBase64)
            }
            val request = Request.Builder()
                .url("$BACKEND_URL/report-email")
                .withStandardHeaders()
                .post(json.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                response.body?.let { readBounded(it) }?.let { runCatching { JSONObject(it).optString("email", "") }.getOrNull() } ?: ""
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * The Sunday "Your week" email (backend weeklyEmailService.js): the reader's choice when
     * [enabled] is set, the sidereal rising sign it is written for (null clears it), and the
     * offset and region its weekdays and consent rules use. Best effort; false on any failure.
     */
    suspend fun saveEmailPrefs(enabled: Boolean?, risingSign: Int?, sendRising: Boolean, country: String?, birthDate: String? = null, firstName: String? = null): Boolean = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) return@withContext false
        try {
            val json = JSONObject().apply {
                enabled?.let { put("enabled", it) }
                if (sendRising) put("risingSign", risingSign ?: JSONObject.NULL)
                put("tzOffsetMinutes", java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000)
                if (country != null && country.length == 2) put("country", country)
                birthDate?.let { put("birthDate", it) }
                firstName?.let { put("firstName", it) }
            }
            val request = Request.Builder()
                .url("$BACKEND_URL/email-prefs")
                .withStandardHeaders()
                .post(json.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }

    private fun applyAccountState(json: JSONObject): AccountState {
        val state = AccountState(
            questions = if (json.has("questions")) json.optInt("questions", 0).coerceAtLeast(0) else json.optInt("credits", 0).coerceAtLeast(0),
            isPremium = json.optBoolean("isPremium", false),
            natalChartUnlocked = json.optBoolean("natalChartUnlocked", false),
            // The wire name is historical: the server only ever increments this field, so
            // it is the granted running total rather than a remaining balance. Renaming it
            // server-side would break older installs mid-rollout, so the correction lives
            // in the local field name and in AccountState's doc comment.
            compatibilityReportsGranted = json.optInt("compatibilityReportsRemaining", 0).coerceAtLeast(0),
            compatibilityReportsUsed = json.optInt("compatibilityUsed", 0).coerceAtLeast(0),
            adsRemainingToday = json.optInt("adsRemainingToday", 0).coerceAtLeast(0),
            questionPurchaseConfirmed = json.opt("questionPurchaseConfirmed") as? Boolean,
            dailyQuestionsRemaining = if (json.has("dailyQuestionsRemaining") && !json.isNull("dailyQuestionsRemaining")) {
                json.optInt("dailyQuestionsRemaining", 0).coerceAtLeast(0)
            } else null,
        ).let { it.copy(questionsAvailable = if (json.has("questionsAvailable")) json.optInt("questionsAvailable", it.questions).coerceAtLeast(0) else it.questions) }
        SubscriptionManager.applyAuthoritativeState(state)
        // Invites the server has paid this account for; a rise means a friend joined.
        runCatching { ReferralManager.onBonusesPaid(json.optInt("referralBonusesPaid", 0).coerceAtLeast(0)) }
        return state
    }

    /**
     * POST to an /astrology/ proxy route and return the raw Prokerala body.
     *
     * The proxy relays Prokerala's payload verbatim, so callers keep parsing the exact
     * same response shapes they used when the device called Prokerala directly. Returns
     * null on any failure — never a synthesized body, because a fabricated chart is
     * indistinguishable from a real one once it reaches the UI.
     */
    suspend fun astrologyRequest(path: String, body: JSONObject): String? = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) {
            return@withContext null
        }
        try {
            val request = Request.Builder()
                .url("$BACKEND_URL/astrology/$path")
                .withStandardHeaders()
                .addHeader("content-type", "application/json")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                // Bounded read: an unexpectedly large body would otherwise be pulled
                // fully into memory on a device before parsing rejects it.
                response.body?.let { readBounded(it) }
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Today's reading for a zodiac sign — the same one every user of that sign receives.
     *
     * A sun-sign horoscope has twelve possible values a day, so it is generated twelve times
     * a day server-side and cached, not once per user. This call is a Firestore read behind
     * the proxy in the overwhelming majority of cases: no AI completion, no ephemeris call,
     * no credit spend. See backend/functions/dailyHoroscope.js.
     *
     * [date] is the caller's local date, not the server's. The server's "today" is wrong for
     * roughly half the planet at any given moment, and a reader in Auckland asking after
     * midnight must not be handed the previous day's reading.
     *
     * Returns null on 503, which is what the backend answers while a sign is still being
     * generated. Null must not be cached by the caller — it means "not yet", not "nothing
     * today".
     */
    suspend fun fetchSharedHoroscope(sign: String, date: String): JSONObject? =
        withContext(Dispatchers.IO) {
            if (!isBackendAvailable()) return@withContext null
            try {
                val url = "$BACKEND_URL/horoscope/daily".toHttpUrl().newBuilder()
                    .addQueryParameter("sign", sign.lowercase())
                    .addQueryParameter("date", date)
                    .build()

                val request = Request.Builder()
                    .url(url)
                    .withStandardHeaders()
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    response.body?.let(::readBounded)?.let(::JSONObject)
                }
            } catch (e: Exception) {
                null
            }
        }


    
    /**
     * Timeline reads never generate a missing day, even yesterday. A missing route stays missing.
     */
    suspend fun fetchPublishedHoroscope(sign: String, date: String): JSONObject? = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) return@withContext null
        try {
            val url = "$BACKEND_URL/horoscope/published".toHttpUrl().newBuilder()
                .addQueryParameter("sign", sign.lowercase())
                .addQueryParameter("date", date)
                .build()
            client.newCall(Request.Builder().url(url).withStandardHeaders().get().build()).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                response.body?.let(::readBounded)?.let(::JSONObject)
            }
        } catch (e: Exception) { null }
    }

    /**
     * Analyze Palm photo using backend OpenRouter Vision API (/palmistry)
     */
    suspend fun analyzePalm(
        bitmap: android.graphics.Bitmap,
        userName: String,
        age: Int? = null,
        gender: String = "",
        goal: String = "",
    ): PalmReadingResult? = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) {
            return@withContext null
        }

        try {
            // The server rejects a base64 payload over 3,000,000 chars (~2.2 MB of JPEG) and
            // the JSON body over 4 MB. A full-resolution CameraX frame at quality 85 is often
            // 3-5 MB, which used to come back as a 400 that surfaced as "check your connection".
            val jpeg = encodePalmJpeg(bitmap)
            val base64Image = android.util.Base64.encodeToString(jpeg, android.util.Base64.NO_WRAP)

            val jsonBody = JSONObject().apply {
                put("base64Image", base64Image)
                put("userName", userName)
                put("requestId", java.util.UUID.randomUUID().toString())
                // Optional reader details the server uses lightly to choose which life areas
                // the meanings speak to. Only fields the user actually gave are sent.
                val reader = JSONObject()
                if (age != null && age in 13..110) reader.put("age", age)
                gender.trim().take(20).takeIf { it.isNotEmpty() }?.let { reader.put("gender", it) }
                goal.trim().take(60).takeIf { it.isNotEmpty() }?.let { reader.put("goal", it) }
                if (reader.length() > 0) put("reader", reader)
            }

            val request = Request.Builder()
                .url("$BACKEND_URL/palmistry")
                .withStandardHeaders(limitedUse = true)
                .addHeader("content-type", "application/json")
                .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                .build()

            askClient.newCall(request).execute().use { response ->
                // A gate is not an outage, and the two need opposite copy.
                //
                // Every failure here used to collapse to null, which the scanner reports as
                // "check your connection and try again" — advice that cannot work. /palmistry
                // answers 403 for an account without Pro and 401 when no Firebase ID token was
                // attached, and a user told to check their connection will retry on a perfect
                // connection forever. Surfaced as the same exception the /ask path already uses
                // for this case, so the caller can open the paywall instead of lying.
                if (response.code == 403) throw PremiumRequiredException()
                if (response.code == 401) throw SignInRequiredException()
                if (response.isSuccessful) {
                    val responseBody = response.body?.let(::readBounded)
                    if (responseBody != null) {
                        val json = JSONObject(responseBody)
                        val isValidPalm = json.optBoolean("isValidPalm", false)
                        if (!isValidPalm) {
                            // A rejected image is a real, meaningful answer — the user
                            // photographed something that is not a palm and needs to be
                            // told so, not handed a reading.
                            return@withContext PalmReadingResult(
                                isValidPalm = false,
                                healthScore = 0, loveScore = 0, wealthScore = 0, wisdomScore = 0,
                                lifeLine = "", heartLine = "", headLine = "", mounts = ""
                            )
                        }

                        // No defaults. These used to fall back to fixed flattering copy
                        // and 88-95 scores, so a malformed or truncated response produced
                        // a confident reading that no vision model ever generated. An
                        // incomplete payload is now a failed reading.
                        val lifeLine = json.optString("lifeLine", "")
                        val heartLine = json.optString("heartLine", "")
                        val headLine = json.optString("headLine", "")
                        val mounts = json.optString("mounts", "")
                        if (lifeLine.isBlank() || heartLine.isBlank() ||
                            headLine.isBlank() || mounts.isBlank()
                        ) {
                            return@withContext null
                        }

                        return@withContext PalmReadingResult(
                            isValidPalm = true,
                            healthScore = json.optInt("healthScore", 0).coerceIn(0, 99),
                            loveScore = json.optInt("loveScore", 0).coerceIn(0, 99),
                            wealthScore = json.optInt("wealthScore", 0).coerceIn(0, 99),
                            wisdomScore = json.optInt("wisdomScore", 0).coerceIn(0, 99),
                            lifeLine = lifeLine,
                            heartLine = heartLine,
                            headLine = headLine,
                            mounts = mounts,
                            traces = parsePalmTraces(json.optJSONArray("traces")),
                            metrics = parsePalmMetrics(json.optJSONObject("metrics")),
                        )
                    }
                }
            }
            null
        } catch (e: PremiumRequiredException) {
            // Previously swallowed by the catch below, so the paywall never opened.
            throw e
        } catch (e: SignInRequiredException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    /** Mirrors the server's normaliser: out-of-range numbers are dropped, never clamped. */
    internal fun parsePalmMetrics(json: JSONObject?): Map<String, PalmMetric> = buildMap {
        if (json == null) return@buildMap
        fun pct(value: Any?): Int? = (value as? Number)?.toDouble()
            ?.takeIf { it.isFinite() && it in 0.0..100.0 }?.let { Math.round(it).toInt() }
        for (id in listOf("life", "heart", "head", "mounts")) {
            val metric = json.optJSONObject(id) ?: continue
            val clarity = pct(metric.opt("clarity")) ?: continue
            val strength = if (clarity >= 25) pct(metric.opt("strength")) else null
            val length = metric.optString("length").takeIf { it in setOf("short", "medium", "long") }
            put(id, PalmMetric(clarity, strength, length))
        }
    }

    private fun parsePalmTraces(array: org.json.JSONArray?): List<PalmLineTrace> = buildList {
        if (array == null) return@buildList
        for (i in 0 until minOf(array.length(), 3)) {
            val trace = array.optJSONObject(i) ?: continue
            val id = trace.optString("id")
            if (id !in listOf("life", "heart", "head") || any { it.id == id }) continue
            val points = trace.optJSONArray("points") ?: continue
            if (points.length() !in 3..24) continue
            val decoded = (0 until points.length()).mapNotNull { index ->
                val pair = points.optJSONArray(index) ?: return@mapNotNull null
                if (pair.length() != 2) return@mapNotNull null
                val x = pair.optDouble(0).toFloat()
                val y = pair.optDouble(1).toFloat()
                if (!x.isFinite() || !y.isFinite() || x !in 0f..1f || y !in 0f..1f) null
                else listOf(x, y)
            }
            if (decoded.size == points.length()) add(PalmLineTrace(id, decoded))
        }
    }

    /** Public USD reference catalogue; checkout always uses Google Play's actual local price. */
    suspend fun fetchProUsdReferences(): Map<String, String> = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) return@withContext emptyMap()
        try {
            val request = Request.Builder().url("$BACKEND_URL/question-packs").get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyMap()
                val body = response.body?.let(::readBounded) ?: return@withContext emptyMap()
                val plans = JSONObject(body).optJSONArray("plans") ?: return@withContext emptyMap()
                buildMap {
                    for (i in 0 until minOf(plans.length(), 10)) {
                        val plan = plans.optJSONObject(i) ?: continue
                        val price = plan.optDouble("priceUsd")
                        val id = plan.optString("productId")
                        if (id.isNotBlank() && price.isFinite() && price > 0 && price < 10000) {
                            put(id, "US$" + java.math.BigDecimal.valueOf(price).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString())
                        }
                    }
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { emptyMap() }
    }

    /** Longest edge sent for a palm photo; ample for line detail, small on the wire. */
    private const val PALM_MAX_EDGE = 1280
    /** Raw JPEG budget that keeps base64 well under the server's 3,000,000-char cap. */
    private const val PALM_MAX_JPEG_BYTES = 1_500_000

    /** Scales [bitmap] down to [PALM_MAX_EDGE] and steps JPEG quality until it fits. */
    private fun encodePalmJpeg(bitmap: android.graphics.Bitmap): ByteArray {
        val longest = maxOf(bitmap.width, bitmap.height)
        val scaled = if (longest > PALM_MAX_EDGE) {
            val ratio = PALM_MAX_EDGE.toFloat() / longest
            android.graphics.Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).toInt().coerceAtLeast(1),
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            bitmap
        }
        var quality = 85
        var bytes: ByteArray
        do {
            val out = java.io.ByteArrayOutputStream()
            scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, out)
            bytes = out.toByteArray()
            quality -= 10
        } while (bytes.size > PALM_MAX_JPEG_BYTES && quality >= 45)
        if (scaled !== bitmap) scaled.recycle()
        return bytes
    }

    /** Outcome of claiming a streak milestone. */
    enum class StreakClaimOutcome {
        /** Paid; the account state in the response has already been applied. */
        GRANTED,
        /** Paid to this account before (another run, another phone); nothing added now. */
        ALREADY_CLAIMED,
        /** The server has not seen enough days of use for this milestone yet. */
        NOT_REACHED,
        /** Network or server trouble; the claim can be tried again. */
        FAILED,
    }

    /**
     * Claim a streak milestone reward server-side.
     *
     * The server pays only when it has recorded at least [day] distinct days of use, so the
     * reward is whatever the server confirms — never credited locally in advance.
     * Idempotent per milestone day.
     */
    suspend fun claimStreakMilestone(day: Int, currentStreak: Int): StreakClaimOutcome = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) return@withContext StreakClaimOutcome.FAILED
        try {
            val jsonBody = JSONObject().apply {
                put("day", day)
                put("currentStreak", currentStreak)
            }
            val request = Request.Builder()
                .url("$BACKEND_URL/streak/claim")
                .withStandardHeaders()
                .addHeader("content-type", "application/json")
                .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val json = response.body?.let { readBounded(it) }
                    ?.let { runCatching { JSONObject(it) }.getOrNull() }
                json?.optJSONObject("account")?.let { applyAccountState(it) }
                when {
                    response.isSuccessful && json?.optBoolean("alreadyClaimed", false) == true ->
                        StreakClaimOutcome.ALREADY_CLAIMED
                    response.isSuccessful -> StreakClaimOutcome.GRANTED
                    response.code == 403 && json?.optString("code") == "milestone_not_reached" ->
                        StreakClaimOutcome.NOT_REACHED
                    else -> StreakClaimOutcome.FAILED
                }
            }
        } catch (e: Exception) {
            StreakClaimOutcome.FAILED
        }
    }

    /**
     * Records today's app open on the server's clock. The server counts distinct days of use
     * and pays streak milestones against that count. Returns the count, or null on failure.
     */
    suspend fun streakCheckIn(currentStreak: Int): Int? = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) return@withContext null
        try {
            val jsonBody = JSONObject().apply { put("currentStreak", currentStreak) }
            val request = Request.Builder()
                .url("$BACKEND_URL/streak/checkin")
                .withStandardHeaders()
                .addHeader("content-type", "application/json")
                .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                response.body?.let { readBounded(it) }
                    ?.let { runCatching { JSONObject(it).optInt("activeDays", -1) }.getOrNull() }
                    ?.takeIf { it >= 0 }
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Restore a broken streak server-side.
     *
     * For Pro users, this is free. For free users, it might use other logic now.
     */
    suspend fun restoreStreak(streakDays: Int): AccountState? = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) return@withContext null
        try {
            val jsonBody = JSONObject().apply {
                put("streakDays", streakDays)
            }
            val request = Request.Builder()
                .url("$BACKEND_URL/streak/restore")
                .withStandardHeaders()
                .addHeader("content-type", "application/json")
                .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string()
                    if (body != null) {
                        val json = JSONObject(body)
                        json.optJSONObject("account")?.let { applyAccountState(it) }
                    } else null
                } else null
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * The outcome of a report request, distinguished so the caller can react correctly.
     *
     * A blank string cannot carry this: the three failures need three different screens.
     * [NoAllowance] must open the paywall, [Unavailable] must offer a retry and keep the
     * user's place, and only [Success] may be persisted to the library.
     */
    sealed interface ReportResult {
        data class Success(val reportId: String, val text: String, val cached: Boolean) : ReportResult
        /** Paid path attempted with nothing to spend. The paywall, not an error toast. */
        data object NoAllowance : ReportResult
        data object Unavailable : ReportResult
    }

    /**
     * Generate or re-open a compatibility report.
     *
     * `full = false` asks for the free opening chapter used as the sample; `full = true`
     * spends one report entitlement. Re-requesting a report already paid for returns the
     * stored text and spends nothing, so this is safe to call every time the document is
     * opened — the server keys on the couple, not on the request.
     *
     * Deliberately NOT routed through the ordinary question path. `/ask` refuses an
     * unsubscribed caller outright, which is the buyer this product is for, and caps output
     * at the asker's tier — so a purchased six-page reading came back either empty or two
     * pages long. See `compatibilityReportService.js` for the full account.
     */
    suspend fun generateCompatibilityReport(
        userName: String,
        partnerName: String,
        userSign: String,
        partnerSign: String,
        userElement: String,
        partnerElement: String,
        partnerBirthDate: String,
        reading: CompatibilityReading,
        houseOverlay: String,
        full: Boolean,
    ): ReportResult = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) return@withContext ReportResult.Unavailable
        try {
            val jsonBody = JSONObject().apply {
                put("mode", if (full) "full" else "preview")
                put("userName", userName)
                put("partnerName", partnerName)
                put("userSign", userSign)
                put("partnerSign", partnerSign)
                put("userElement", userElement)
                put("partnerElement", partnerElement)
                put("partnerBirthDate", partnerBirthDate)
                put("aspect", reading.aspect)
                put("verdict", reading.verdict)
                put("overall", reading.overall)
                put("houseOverlay", houseOverlay)
                put("facets", JSONArray().apply {
                    reading.facets.forEach { facet ->
                        put(JSONObject().apply {
                            put("label", facet.label)
                            put("score", facet.score)
                            // `note`, not `tone`. The tone is a one-word label derived from
                            // the facet's own name, so sending it tells the model nothing;
                            // the note is the engine's actual sentence about these two.
                            put("note", facet.note)
                        })
                    }
                })
            }

            val request = Request.Builder()
                .url("$BACKEND_URL/compatibility-report")
                .withStandardHeaders(limitedUse = true)
                .addHeader("content-type", "application/json")
                .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                // 402 is the paid path with an empty balance. It is a normal outcome, not a
                // fault, and the account state that rides along with it is authoritative —
                // applying it is what corrects a client that thought it held an allowance.
                if (response.code == 402) {
                    response.body?.let(::readBounded)
                        ?.let { runCatching { JSONObject(it) }.getOrNull() }
                        ?.optJSONObject("account")
                        ?.let { applyAccountState(it) }
                    return@use ReportResult.NoAllowance
                }
                if (!response.isSuccessful) return@use ReportResult.Unavailable

                val json = response.body?.let(::readBounded)
                    ?.let { runCatching { JSONObject(it) }.getOrNull() }
                    ?: return@use ReportResult.Unavailable
                val text = json.optString("text").trim()
                if (text.isEmpty()) return@use ReportResult.Unavailable

                json.optJSONObject("account")?.let { applyAccountState(it) }
                ReportResult.Success(
                    reportId = json.optString("reportId"),
                    text = text,
                    cached = json.optBoolean("cached", false),
                )
            }
        } catch (e: Exception) {
            ReportResult.Unavailable
        }
    }

    // ── Paid report writing (POST /report-writing) ─────────────────────────────

    /**
     * Its own client: /report-writing runs up to three GPT-4o calls in parallel on the server
     * (about 100 s each, one retry, a 140 s budget), far past the 25 s every other route gets.
     * Derived from [client] so it shares the connection pool and dispatcher.
     */
    /**
     * Ask waits longer than ordinary calls: the server gives an answer up to 40 seconds across
     * every model attempt, and the app must still be listening when it lands, or the reader is
     * charged for an answer they never see.
     */
    private val askClient: OkHttpClient by lazy {
        client.newBuilder()
            .readTimeout(45, TimeUnit.SECONDS)
            .callTimeout(50, TimeUnit.SECONDS)
            .build()
    }

    private val reportWritingClient: OkHttpClient by lazy {
        client.newBuilder()
            .readTimeout(150, TimeUnit.SECONDS)
            .callTimeout(150, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val reportCacheClient: OkHttpClient by lazy {
        client.newBuilder().callTimeout(3, TimeUnit.SECONDS).build()
    }

    /** A short, read-only refresh. Never generates a report or spends an allowance. */
    internal suspend fun cachedReport(kind: String, facts: JSONObject, revision: String?,
                                      session: ReportWriting.Session):
        ReportWriting.Result.Written? =
        kotlinx.coroutines.withTimeoutOrNull(3500L) {
            withContext(Dispatchers.IO) {
                if (!isBackendAvailable()) return@withContext null
                try {
                    val request = reportRequest(kind, facts, "cached", session, revision) ?: return@withContext null
                    reportCacheClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful || !session.isCurrent()) return@use null
                        val json = response.body?.let(::readBounded)?.let { JSONObject(it) } ?: return@use null
                        val prose = json.optJSONObject("prose") ?: return@use null
                        if (prose.length() == 0) return@use null
                        ReportWriting.Result.Written(
                            prose, cached = true, revision = json.optString("revision").takeIf { it.isNotBlank() })
                    }
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { null }
            }
        }

    private suspend fun reportRequest(
        kind: String, facts: JSONObject, mode: String,
        session: ReportWriting.Session, revision: String? = null,
    ): Request? {
        if (!session.isCurrent()) return null
        val token = FirebaseAuthTokenProvider.tokenForAccount(session.owner) ?: return null
        val body = JSONObject().put("kind", kind).put("version", 1).put("mode", mode)
            .put("facts", facts).put("knownRevision", revision)
        val request = Request.Builder().url("$BACKEND_URL/report-writing")
            .withStandardHeaders(limitedUse = true, sessionToken = token)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        return request.takeIf { session.isCurrent() }
    }

    /** A server-confirmed existing report reopens without another purchase. */
    internal suspend fun writeReport(
        kind: String, facts: JSONObject, session: ReportWriting.Session,
    ): ReportWriting.Result = withContext(Dispatchers.IO) {
        val unavailable = ReportWriting.Result.Unavailable
        if (!isBackendAvailable()) return@withContext unavailable
        try {
            val request = reportRequest(kind, facts, "write", session) ?: return@withContext unavailable
            reportWritingClient.newCall(request).execute().use { response ->
                if (!session.isCurrent()) return@use unavailable
                val json = response.body?.let(::readBounded)
                    ?.let { runCatching { JSONObject(it) }.getOrNull() }
                json?.optJSONObject("account")?.let { account ->
                    withContext(Dispatchers.Main.immediate) {
                        if (session.isCurrent()) applyAccountState(account)
                    }
                }
                if (!session.isCurrent()) return@use unavailable
                when {
                    response.code == 402 -> ReportWriting.Result.NotEntitled
                    !response.isSuccessful || json == null -> unavailable
                    else -> {
                        val prose = json.optJSONObject("prose")
                        if (prose == null || prose.length() == 0) unavailable
                        else ReportWriting.Result.Written(
                            prose = prose,
                            cached = json.optBoolean("cached", false),
                            revision = json.optString("revision").takeIf { it.isNotBlank() },
                        )
                    }
                }
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { unavailable }
    }

    /** Reads entitlement without generating a report or spending an allowance. */
    internal suspend fun reportStatus(
        kind: String, facts: JSONObject, session: ReportWriting.Session,
    ): Boolean? = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) return@withContext null
        try {
            val request = reportRequest(kind, facts, "status", session) ?: return@withContext null
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful || !session.isCurrent()) return@use null
                val json = response.body?.let(::readBounded)
                    ?.let { runCatching { JSONObject(it) }.getOrNull() }
                    ?: return@use null
                if (!json.has("unlocked") || !session.isCurrent()) null else json.optBoolean("unlocked", false)
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { null }
    }

    /**
     * POST /notification-copy: today's notification lines, written from the facts the daily
     * loop sends (see DailyLoop.enrich). Null on any failure; the loop keeps its own lines.
     */
    suspend fun notificationCopy(body: JSONObject): JSONObject? = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) return@withContext null
        try {
            val request = Request.Builder()
                .url("$BACKEND_URL/notification-copy")
                .withStandardHeaders()
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                response.body?.let(::readBounded)?.let { runCatching { JSONObject(it) }.getOrNull() }
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Asks our server to send the reset email. The HTTP status, or null when it could not be reached. */
    internal suspend fun requestPasswordReset(email: String): Int? = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) return@withContext null
        try {
            val request = Request.Builder()
                .url("$BACKEND_URL/password-reset")
                .withStandardHeaders()
                .post(JSONObject().put("email", email).toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { it.code }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /** A partner request uses the captured account's token, even if auth changes during header construction. */
    internal suspend fun requestPartner(
        owner: String,
        stillCurrent: () -> Boolean,
        details: JSONObject? = null,
        restoreOnly: Boolean = false,
    ): PartnerCallResult = withContext(Dispatchers.IO) {
        if (!isBackendAvailable() || !stillCurrent()) return@withContext PartnerCallResult.Unavailable
        try {
            val token = FirebaseAuthTokenProvider.tokenForAccount(owner)
                ?: return@withContext PartnerCallResult.Unavailable
            val builder = Request.Builder()
                .url("$BACKEND_URL/partner")
                .withStandardHeaders(sessionToken = token)
            if (!stillCurrent()) return@withContext PartnerCallResult.Unavailable
            val request = if (details == null) {
                builder.get().build()
            } else {
                val body = details.toString().toRequestBody("application/json".toMediaType())
                builder.method(if (restoreOnly) "PUT" else "POST", body).build()
            }
            client.newCall(request).execute().use(::partnerResult)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            PartnerCallResult.Unavailable
        }
    }

    private fun partnerResult(response: okhttp3.Response): PartnerCallResult {
        val json = response.body?.let(::readBounded)?.let { runCatching { JSONObject(it) }.getOrNull() }
        return when {
            response.isSuccessful && json != null -> PartnerCallResult.Ok(json)
            response.code == 402 -> PartnerCallResult.LimitReached(json)
            response.code == 400 || response.code == 401 || response.code == 403 ->
                PartnerCallResult.Rejected(response.code)
            else -> PartnerCallResult.Unavailable
        }
    }

    suspend fun deleteAccountData(): Boolean = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) return@withContext false
        try {
            val request = Request.Builder()
                .url("$BACKEND_URL/account-data")
                .withStandardHeaders()
                .delete()
                .build()
            client.newCall(request).execute().use { it.isSuccessful }
        } catch (e: Exception) {
            false
        }
    }

    /**
     * GET /app-config — the public Control Center configuration, as raw JSON.
     *
     * Authenticated only when a Firebase user already exists (the server uses it for rollout
     * bucketing). Unlike [withStandardHeaders] this never signs anyone in: reading the config
     * must not create an anonymous account as a side effect.
     */
    suspend fun fetchAppConfig(): String? = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) return@withContext null
        try {
            val builder = Request.Builder().url("$BACKEND_URL/app-config")
            if (com.google.firebase.auth.FirebaseAuth.getInstance().currentUser != null) {
                builder.withStandardHeaders()
            } else {
                AppCheckProvider.token()?.let { builder.addHeader("X-Firebase-AppCheck", it) }
                ClientIdProvider.current()?.let { builder.addHeader("x-client-id", it) }
            }
            val request = builder.get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                response.body?.let(::readBounded)
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Public article feed. Reading the library never creates an account or spends credits. */
    suspend fun fetchPublishedLibrary(): String? = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) return@withContext null
        try {
            val builder = Request.Builder().url("$BACKEND_URL/content/published?type=article&locale=en")
            AppCheckProvider.token()?.let { builder.addHeader("X-Firebase-AppCheck", it) }
            ClientIdProvider.current()?.let { builder.addHeader("x-client-id", it) }
            client.newCall(builder.get().build()).execute().use { response ->
                if (!response.isSuccessful) return@use null
                response.body?.let(::readBounded)
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    /**
     * POST /events — one batch of ops telemetry (see OpsTelemetry). [jsonBody] is the full
     * `{ events, context }` document. Returns the HTTP status, or -1 when the backend is not
     * configured or unreachable. Never throws.
     */
    suspend fun postOpsEvents(jsonBody: String, owner: String): Int = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) return@withContext -1
        try {
            val token = FirebaseAuthTokenProvider.tokenForAccount(owner, allowAnonymous = true) ?: return@withContext -1
            val request = Request.Builder()
                .url("$BACKEND_URL/events")
                .withStandardHeaders(sessionToken = token)
                .addHeader("content-type", "application/json")
                .post(jsonBody.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { it.code }
        } catch (_: Exception) {
            -1
        }
    }
}
