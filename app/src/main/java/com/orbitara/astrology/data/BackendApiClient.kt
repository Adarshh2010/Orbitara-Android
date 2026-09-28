package com.orbitara.astrology.data

import com.orbitara.astrology.BuildConfig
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

class PremiumRequiredException : Exception("Premium entitlement required")
open class AskBackendException(
    message: String,
    val statusCode: Int? = null,
    cause: Throwable? = null,
) : IOException(message, cause)
class AskAuthConfigurationException(statusCode: Int, detail: String?) : AskBackendException(
    message = "Authentication failed for /ask (${detail ?: "unauthorized"})",
    statusCode = statusCode,
)
class AskUpstreamException(statusCode: Int, detail: String?) : AskBackendException(
    message = "Upstream failure from /ask (${detail ?: "http $statusCode"})",
    statusCode = statusCode,
)
class AskClientRequestException(statusCode: Int, detail: String?) : AskBackendException(
    message = "Request rejected by /ask (${detail ?: "http $statusCode"})",
    statusCode = statusCode,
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
    val adsRemainingToday: Int = 0
) {
    /** Reports the user may still open. The only figure a gate should read. */
    val compatibilityReportsRemaining: Int
        get() = (compatibilityReportsGranted - compatibilityReportsUsed).coerceAtLeast(0)
}

data class CompatibilityConsumeResult(
    val consumed: Boolean,
    val account: AccountState?,
)

/**
 * Backend API client for secure server-side API calls.
 * Falls back to direct API calls if backend is unavailable.
 */
object BackendApiClient {
    
    private const val BACKEND_URL = BuildConfig.BACKEND_URL
    private const val API_KEY = BuildConfig.BACKEND_API_KEY
    
    private val client = OkHttpClient.Builder()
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
    private const val MAX_SYSTEM_OVERRIDE_CHARS = 12_000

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
    private suspend fun Request.Builder.withStandardHeaders(): Request.Builder {
        if (API_KEY.isNotBlank() && API_KEY != "NO_API_KEY") {
            addHeader("x-backend-api-key", API_KEY)
        }
        AppCheckProvider.token()?.let { addHeader("X-Firebase-AppCheck", it) }
        FirebaseAuthTokenProvider.token()?.let { addHeader("Authorization", "Bearer $it") }
        ClientIdProvider.current()?.let { addHeader("x-client-id", it) }
        val offsetMinutes = java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()) / (60 * 1000)
        addHeader("x-timezone-offset", offsetMinutes.toString())
        return this
    }
    
    /**
     * Generate an astrological reading through the backend Cloud Function proxy (/ask).
     *
     * The tier is chosen by [ModelClassifier]: everyday questions go to Haiku 4.5, deep
     * chart work to Sonnet 4.6. Each tier walks its own fallback chain, ending at Gemini
     * Flash purely as outage insurance. The backend re-checks the model against its own
     * allowlist, so this value is a request, not a guarantee.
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
    ): String? = withContext(Dispatchers.IO) {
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
            val direct = fallbackToDirectGemini(prompt, boundedSystemOverride)
            if (direct != null) return@withContext direct
            if (surfaceErrors) {
                throw AskNetworkException(IllegalStateException("BACKEND_URL is not configured"))
            }
            return@withContext null
        }

        val (keywordTier, _) = ModelClassifier.classifyRequest(prompt, category)
        val tier = if (deepAnalysis) ModelTier.DEEP_REASONING else keywordTier
        val selectedModel = requestedModel
            ?.takeIf { it.isNotBlank() }
            ?: ModelClassifier.getFallbackChain(tier).firstOrNull()

        val jsonBody = JSONObject().apply {
            put("prompt", prompt)
            if (!userName.isNullOrBlank()) put("userName", userName)
            if (category.isNotBlank()) put("category", category)
            put("depth", if (deepAnalysis) "deep" else "brief")
            put("metered", metered)
            put("requestId", requestId)
        }

        // Checked before the request is sent, not after the 401 comes back, so the reason is
        // known rather than inferred. With Anonymous sign-in disabled for this project there is
        // no token for a signed-out user, and the round trip can only ever return 401 — spending
        // it also spends the daily rate-limit budget and shows the user a network error for what
        // is really a missing account.
        if (surfaceErrors && FirebaseAuthTokenProvider.token() == null) {
            val direct = fallbackToDirectGemini(prompt, boundedSystemOverride)
            if (direct != null) return@withContext direct
            throw AskSignInRequiredException()
        }

        val request = Request.Builder()
            .url("$BACKEND_URL/ask")
            .withStandardHeaders()
            .addHeader("content-type", "application/json")
            .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val responseBody = response.body?.let(::readBounded)
                val json = responseBody?.let { runCatching { JSONObject(it) }.getOrNull() }
                json?.optJSONObject("account")?.let(::applyAccountState)
                val backendError = json?.optString("error")?.takeIf { it.isNotBlank() }

                when (response.code) {
                    403 -> throw PremiumRequiredException()
                    401 -> {
                        AnalyticsManager.logBreadcrumb("ask /ask http=401")
                        val direct = fallbackToDirectGemini(prompt, boundedSystemOverride)
                        if (direct != null) return@withContext direct
                        if (surfaceErrors) throw AskAuthConfigurationException(401, backendError)
                        return@withContext null
                    }
                }
                if (!response.isSuccessful) {
                    AnalyticsManager.logBreadcrumb("ask /ask http=${response.code}")
                    if (surfaceErrors) {
                        if (response.code == 429 || response.code >= 500) {
                            throw AskUpstreamException(response.code, backendError)
                        }
                        throw AskClientRequestException(response.code, backendError)
                    }
                    return@withContext fallbackToDirectGemini(prompt, boundedSystemOverride)
                }
                val answer = json?.optString("responseText", "")?.takeIf { it.isNotBlank() }
                if (answer != null) return@withContext answer
                val direct = fallbackToDirectGemini(prompt, boundedSystemOverride)
                if (direct != null) return@withContext direct
                if (surfaceErrors) throw AskUpstreamException(502, "Empty response from /ask")
                return@withContext null
            }
        } catch (e: PremiumRequiredException) {
            throw e
        } catch (e: AskBackendException) {
            val direct = fallbackToDirectGemini(prompt, boundedSystemOverride)
            if (direct != null) return@withContext direct
            throw e
        } catch (e: Exception) {
            val direct = fallbackToDirectGemini(prompt, boundedSystemOverride)
            if (direct != null) return@withContext direct
            if (surfaceErrors) throw AskNetworkException(e)
            return@withContext null
        }
    }

    internal fun fallbackToOpenAI(prompt: String, systemOverride: String?, apiKey: String, model: String = "gpt-4o"): String? {
        if (apiKey.isBlank() || apiKey == "NO_API_KEY") return null

        try {
            val jsonBody = JSONObject().apply {
                put("model", model)
                val messages = JSONArray()
                if (!systemOverride.isNullOrBlank()) {
                    messages.put(JSONObject().apply {
                        put("role", "system")
                        put("content", systemOverride)
                    })
                }
                messages.put(JSONObject().apply {
                    put("role", "user")
                    put("content", prompt)
                })
                put("messages", messages)
                put("temperature", 0.7)
            }

            val request = Request.Builder()
                .url("https://api.openai.com/v1/chat/completions")
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val responseBody = response.body?.let(::readBounded)
                val json = responseBody?.let { runCatching { JSONObject(it) }.getOrNull() }
                val choices = json?.optJSONArray("choices")
                if (choices != null && choices.length() > 0) {
                    return choices.optJSONObject(0)
                        ?.optJSONObject("message")
                        ?.optString("content")
                }
                return null
            }
        } catch (e: Exception) {
            return null
        }
    }

    internal fun fallbackToDirectGemini(prompt: String, systemOverride: String?): String? {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isBlank() || apiKey == "NO_API_KEY") return null

        try {
            val jsonBody = JSONObject().apply {
                val contentsArray = JSONArray()
                val userContent = JSONObject().apply {
                    put("role", "user")
                    val partsArray = JSONArray()
                    partsArray.put(JSONObject().apply { put("text", prompt) })
                    put("parts", partsArray)
                }
                contentsArray.put(userContent)
                put("contents", contentsArray)

                if (!systemOverride.isNullOrBlank()) {
                    val sysContent = JSONObject().apply {
                        val partsArray = JSONArray()
                        partsArray.put(JSONObject().apply { put("text", systemOverride) })
                        put("parts", partsArray)
                    }
                    put("systemInstruction", sysContent)
                }

                val genConfig = JSONObject().apply {
                    put("temperature", 0.7)
                    put("maxOutputTokens", 2048)
                }
                put("generationConfig", genConfig)
            }

            val candidateModels = listOf("gemini-3.6-flash", "gemini-2.5-flash", "gemini-2.0-flash", "gemini-1.5-flash")
            for (modelName in candidateModels) {
                val request = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent?key=$apiKey")
                    .addHeader("content-type", "application/json")
                    .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                val text = client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val responseBody = response.body?.let(::readBounded)
                    val json = responseBody?.let { runCatching { JSONObject(it) }.getOrNull() }
                    val candidates = json?.optJSONArray("candidates")
                    if (candidates != null && candidates.length() > 0) {
                        val content = candidates.optJSONObject(0)?.optJSONObject("content")
                        val parts = content?.optJSONArray("parts")
                        if (parts != null && parts.length() > 0) {
                            return@use parts.optJSONObject(0)?.optString("text")
                        }
                    }
                    null
                }
                if (!text.isNullOrBlank()) return text
            }
            return null
        } catch (e: Exception) {
            return null
        }
    }

    suspend fun refreshAccountState(reconcilePurchases: Boolean = false): AccountState? =
        withContext(Dispatchers.IO) {
            if (!isBackendAvailable()) return@withContext null
            val builder = Request.Builder()
                .url("$BACKEND_URL/${if (reconcilePurchases) "sync-purchases" else "account-state"}")
                .withStandardHeaders()
            val request = if (reconcilePurchases) {
                builder.post("{}".toRequestBody("application/json".toMediaType())).build()
            } else {
                builder.get().build()
            }

            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val json = response.body?.let(::readBounded)?.let(::JSONObject)
                        ?: return@withContext null
                    applyAccountState(json)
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
            adsRemainingToday = json.optInt("adsRemainingToday", 0).coerceAtLeast(0)
        )
        SubscriptionManager.applyAuthoritativeState(state)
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
     * Analyze Palm photo using backend OpenRouter Vision API (/palmistry)
     */
    suspend fun analyzePalm(bitmap: android.graphics.Bitmap, userName: String): PalmReadingResult? = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) {
            return@withContext null
        }

        try {
            val outputStream = java.io.ByteArrayOutputStream()
            bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, outputStream)
            val base64Image = android.util.Base64.encodeToString(outputStream.toByteArray(), android.util.Base64.NO_WRAP)

            val jsonBody = JSONObject().apply {
                put("base64Image", base64Image)
                put("userName", userName)
                put("requestId", java.util.UUID.randomUUID().toString())
            }

            val request = Request.Builder()
                .url("$BACKEND_URL/palmistry")
                .withStandardHeaders()
                .addHeader("content-type", "application/json")
                .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                // A gate is not an outage, and the two need opposite copy.
                //
                // Every failure here used to collapse to null, which the scanner reports as
                // "check your connection and try again" — advice that cannot work. /palmistry
                // answers 403 for an account without Pro and 401 when no Firebase ID token was
                // attached, and a user told to check their connection will retry on a perfect
                // connection forever. Surfaced as the same exception the /ask path already uses
                // for this case, so the caller can open the paywall instead of lying.
                if (response.code == 403) throw PremiumRequiredException()
                if (response.code == 401) {
                    throw java.io.IOException("Palm reading needs a signed-in session")
                }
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
                            mounts = mounts
                        )
                    }
                }
            }
            null
        } catch (e: Exception) {
            null
        }
    }

    /** Outcome of claiming a streak milestone. */
    enum class StreakClaimOutcome {
        /** Paid; the account state in the response has already been applied. */
        GRANTED,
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
                .withStandardHeaders()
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

    /**
     * Year Forecast result. Carries the raw JSON forecast text that the client
     * parses into [YearForecast2027Data] sections.
     */
    data class YearForecastResult(
        val reportId: String,
        val forecastJson: String,
        val cached: Boolean,
    )

    /**
     * Generate or re-open a personalised 2027 year forecast.
     *
     * Sends the user's full natal chart to the server, which generates a deeply
     * personalised forecast via LLM and caches it permanently. Re-opens return
     * the cached text at zero cost.
     *
     * Returns null on any failure — the caller falls back to the on-device
     * template engine ([YearForecast2027Engine.generate]).
     */
    suspend fun generateYearForecast2027(
        userProfile: UserProfile,
        chart: NatalChartData,
    ): YearForecastResult? = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) return@withContext null
        try {
            val sunPlanet = chart.getPlanet("Sun")
            val moonPlanet = chart.getPlanet("Moon")
            val ascPlanet = chart.planets.firstOrNull { it.name.equals("Ascendant", ignoreCase = true) }

            val housesArray = JSONArray().apply {
                chart.planets
                    .filter { !it.name.equals("Ascendant", ignoreCase = true) }
                    .take(12)
                    .forEach { p ->
                        put(JSONObject().apply {
                            put("planet", p.name)
                            put("sign", p.rasiName)
                            put("house", p.house)
                            put("degree", String.format("%.1f", p.longitude % 30.0))
                        })
                    }
            }

            val bDay = if (userProfile.birthDay in 1..31) userProfile.birthDay else 0
            val bMonth = if (userProfile.birthMonth in 1..12) userProfile.birthMonth else 0

            val jsonBody = JSONObject().apply {
                put("name", userProfile.name.ifBlank { "Seeker" })
                put("sunSign", chart.sunSign.ifBlank { sunPlanet?.rasiName ?: "" })
                put("sunDegree", String.format("%.1f", sunPlanet?.longitude ?: 0.0))
                put("moonSign", chart.moonSign.ifBlank { moonPlanet?.rasiName ?: "" })
                put("moonDegree", String.format("%.1f", moonPlanet?.longitude ?: 0.0))
                put("ascSign", chart.ascendant.ifBlank { ascPlanet?.rasiName ?: "" })
                put("ascDegree", String.format("%.1f", ascPlanet?.longitude ?: 0.0))
                put("nakshatra", moonPlanet?.nakshatraName ?: "")
                put("personalYearNumber", NumerologyEngine.personalYear(bDay, bMonth, 2027) ?: 1)
                put("birthDate", "${bDay}/${bMonth}/${userProfile.birthYear}")
                put("birthDay", bDay)
                put("birthMonth", bMonth)
                put("birthYear", userProfile.birthYear)
                put("houses", housesArray)
            }

            val request = Request.Builder()
                .url("$BACKEND_URL/year-forecast-2027")
                .withStandardHeaders()
                .addHeader("content-type", "application/json")
                .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null

                val json = response.body?.let(::readBounded)
                    ?.let { runCatching { JSONObject(it) }.getOrNull() }
                    ?: return@use null

                val forecastText = json.optString("forecast").trim()
                if (forecastText.isEmpty()) return@use null

                YearForecastResult(
                    reportId = json.optString("reportId"),
                    forecastJson = forecastText,
                    cached = json.optBoolean("cached", false),
                )
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Dossier result carrying the LLM-generated prose sections as raw JSON.
     */
    data class DossierResult(
        val dossierId: String,
        val dossierJson: String,
        val cached: Boolean,
    )

    /**
     * Generate or re-open a personalised compatibility dossier.
     *
     * Sends the couple's synastry data to the server, which generates unique
     * prose sections via LLM and caches them permanently. The client overlays
     * these onto the template dossier pages.
     *
     * Returns null on failure — the caller falls back to template prose.
     */
    suspend fun generateCompatibilityDossier(
        profile: CompatibilitySynastryEngine.SynastryProfile,
        baseReport: CompatibilityReportData,
    ): DossierResult? = withContext(Dispatchers.IO) {
        if (!isBackendAvailable()) return@withContext null
        try {
            val facetsArray = JSONArray().apply {
                baseReport.reading.facets.forEach { facet ->
                    put(JSONObject().apply {
                        put("label", facet.label)
                        put("score", facet.score)
                        put("note", facet.note)
                    })
                }
            }

            val jsonBody = JSONObject().apply {
                put("userName", profile.userName)
                put("partnerName", profile.partnerName)
                val uSign = profile.userPlacements["Sun"]?.sign ?: baseReport.userSign
                val pSign = profile.partnerPlacements["Sun"]?.sign ?: baseReport.partnerSign
                put("userSign", uSign)
                put("partnerSign", pSign)
                // Derive elements from sign names
                val signElements = mapOf(
                    "Aries" to "Fire", "Leo" to "Fire", "Sagittarius" to "Fire",
                    "Taurus" to "Earth", "Virgo" to "Earth", "Capricorn" to "Earth",
                    "Gemini" to "Air", "Libra" to "Air", "Aquarius" to "Air",
                    "Cancer" to "Water", "Scorpio" to "Water", "Pisces" to "Water",
                )
                put("userElement", signElements[uSign] ?: "Fire")
                put("partnerElement", signElements[pSign] ?: "Fire")
                put("userMoon", profile.userPlacements["Moon"]?.sign ?: "")
                put("partnerMoon", profile.partnerPlacements["Moon"]?.sign ?: "")
                put("userVenus", profile.userPlacements["Venus"]?.sign ?: "")
                put("partnerVenus", profile.partnerPlacements["Venus"]?.sign ?: "")
                put("aspect", baseReport.reading.aspect)
                put("overall", baseReport.reading.overall)
                put("verdict", baseReport.reading.verdict)
                put("facets", facetsArray)
            }

            val request = Request.Builder()
                .url("$BACKEND_URL/compatibility-dossier")
                .withStandardHeaders()
                .addHeader("content-type", "application/json")
                .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null

                val json = response.body?.let(::readBounded)
                    ?.let { runCatching { JSONObject(it) }.getOrNull() }
                    ?: return@use null

                val dossierText = json.optString("dossier").trim()
                if (dossierText.isEmpty()) return@use null

                DossierResult(
                    dossierId = json.optString("dossierId"),
                    dossierJson = dossierText,
                    cached = json.optBoolean("cached", false),
                )
            }
        } catch (e: Exception) {
            null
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
}
