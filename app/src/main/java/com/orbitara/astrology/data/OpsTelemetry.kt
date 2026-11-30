package com.orbitara.astrology.data

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import android.telephony.TelephonyManager
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener
import com.orbitara.astrology.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.time.LocalDate
import java.util.Locale

/** One queued telemetry event. [seq] identifies it across a flush; [attempts] counts failed sends. */
data class TelemetryEvent(
    val seq: Long,
    val name: String,
    val atMs: Long,
    val props: Map<String, String>,
    val attempts: Int = 0,
    val owner: String? = null,
)

/**
 * The in-memory event buffer behind [OpsTelemetry]. Pure Kotlin (no Android), so batching,
 * trimming and retry accounting are unit-testable.
 *
 * - Holds at most [maxSize] events; the oldest are dropped first when it overflows.
 * - [nextBatch] hands out the oldest events without removing them; the caller then reports the
 *   outcome with [acknowledge] (sent) or [recordFailure] (not sent). An event that has failed
 *   [maxAttempts] times is dropped silently.
 */
class TelemetryQueue(
    private val maxSize: Int = 200,
    private val maxAttempts: Int = 3,
) {
    private val items = ArrayList<TelemetryEvent>()
    private var nextSeq = 1L

    @get:Synchronized
    val size: Int get() = items.size

    /** Adds an event and returns the new queue size. */
    @Synchronized
    fun add(name: String, atMs: Long, props: Map<String, String> = emptyMap(), owner: String? = null): Int {
        items.add(TelemetryEvent(nextSeq++, name, atMs, props, owner = owner))
        trim()
        return items.size
    }

    /** Re-adds events restored from disk, in their original order, ahead of anything new. */
    @Synchronized
    fun restore(events: List<TelemetryEvent>) {
        val restored = events.map { it.copy(seq = nextSeq++) }
        items.addAll(0, restored)
        trim()
    }

    @Synchronized
    fun nextBatch(max: Int, owner: String? = null): List<TelemetryEvent> =
        items.asSequence().filter { it.owner == null || it.owner == owner }.take(max.coerceAtLeast(0)).toList()

    @Synchronized
    fun acknowledge(sent: Collection<TelemetryEvent>) {
        val seqs = sent.mapTo(HashSet()) { it.seq }
        items.removeAll { it.seq in seqs }
    }

    /** @return how many events were dropped because they reached [maxAttempts]. */
    @Synchronized
    fun recordFailure(failed: Collection<TelemetryEvent>): Int {
        val seqs = failed.mapTo(HashSet()) { it.seq }
        var dropped = 0
        val iterator = items.listIterator()
        while (iterator.hasNext()) {
            val event = iterator.next()
            if (event.seq !in seqs) continue
            val attempts = event.attempts + 1
            if (attempts >= maxAttempts) {
                iterator.remove()
                dropped++
            } else {
                iterator.set(event.copy(attempts = attempts))
            }
        }
        return dropped
    }

    @Synchronized
    fun snapshot(): List<TelemetryEvent> = items.toList()

    private fun trim() {
        val overflow = items.size - maxSize
        if (overflow > 0) items.subList(0, overflow).clear()
    }
}

/**
 * Serialisation and privacy rules for telemetry. Pure, for tests.
 */
object TelemetryFormat {
    /**
     * The only property keys that may leave the device. Anything else — names, birth details,
     * question text, emails — is dropped before it is queued, whatever a caller passes.
     */
    val ALLOWED_PROP_KEYS = setOf(
        "placement", "experimentId", "variantId", "productId", "campaignId", "slot", "feature",
    )
    private const val MAX_VALUE_CHARS = 80

    fun sanitizeProps(props: Map<String, Any?>): Map<String, String> =
        props.entries
            .filter { it.key in ALLOWED_PROP_KEYS }
            .mapNotNull { (k, v) ->
                val text = when (v) {
                    null -> null
                    is String -> v
                    is Number, is Boolean -> v.toString()
                    else -> null
                }?.trim()?.take(MAX_VALUE_CHARS)
                if (text.isNullOrEmpty()) null else k to text
            }
            .toMap()

    /** Paywall surface id (AnalyticsManager.PaywallSurface.id) → Control Center placement key. */
    fun placementForSurface(surfaceId: String): String = when (surfaceId) {
        "subscription" -> "pro"
        "natal_chart" -> "natal"
        "compatibility_report" -> "compatibility"
        "year_forecast_2027" -> "forecast2027"
        "credit_pack" -> "ask"
        else -> surfaceId
    }

    /**
     * Features that have their own funnel step (DATA.md "Funnel step keys") are sent under
     * that event name; everything else is a generic `feature_used { feature }`.
     */
    val FUNNEL_FEATURES = setOf("tarot", "compatibility", "journal", "daily_card", "palmistry", "chart_viewed")

    /** `utm_source` from a Play install-referrer string, else "referral"/"unknown". */
    fun sourceFromReferrer(referrer: String?): String {
        if (referrer.isNullOrBlank()) return "unknown"
        val params = referrer.split('&').mapNotNull { part ->
            val i = part.indexOf('=')
            if (i <= 0) null else part.substring(0, i) to runCatching {
                java.net.URLDecoder.decode(part.substring(i + 1), "UTF-8")
            }.getOrDefault("")
        }.toMap()
        val utm = params["utm_source"]
            ?.lowercase(Locale.ROOT)
            ?.filter { it.isLetterOrDigit() || it == '-' || it == '_' || it == '.' }
            ?.take(40)
            ?.takeIf { it.isNotEmpty() && it != "notset" }
        return utm ?: if (params.containsKey("ref")) "referral" else "unknown"
    }

    fun encodeBatch(events: List<TelemetryEvent>, context: Map<String, Any?>): String =
        buildJsonObject {
            put("events", buildJsonArray {
                events.forEach { e ->
                    add(buildJsonObject {
                        put("name", e.name)
                        put("at", e.atMs)
                        put("props", buildJsonObject { e.props.forEach { (k, v) -> put(k, v) } })
                    })
                }
            })
            put("context", buildJsonObject {
                context.forEach { (k, v) ->
                    when (v) {
                        is Number -> put(k, v)
                        is Boolean -> put(k, v)
                        is String -> put(k, v)
                        else -> Unit
                    }
                }
            })
        }.toString()

    fun encodeBuffer(events: List<TelemetryEvent>): String = buildJsonArray {
        events.forEach { e ->
            add(buildJsonObject {
                put("n", e.name)
                put("t", e.atMs)
                put("a", e.attempts)
                e.owner?.let { put("o", it) }
                put("p", buildJsonObject { e.props.forEach { (k, v) -> put(k, v) } })
            })
        }
    }.toString()

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun decodeBuffer(raw: String?): List<TelemetryEvent> {
        if (raw.isNullOrBlank()) return emptyList()
        val array = runCatching { json.parseToJsonElement(raw) }.getOrNull() as? JsonArray ?: return emptyList()
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val name = (obj["n"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            val at = (obj["t"] as? JsonPrimitive)?.longOrNull ?: return@mapNotNull null
            val attempts = (obj["a"] as? JsonPrimitive)?.intOrNull ?: 0
            val owner = (obj["o"] as? JsonPrimitive)?.contentOrNull
            val props = (obj["p"] as? JsonObject)
                ?.mapNotNull { (k, v) -> (v as? JsonPrimitive)?.contentOrNull?.let { k to it } }
                ?.toMap()
                .orEmpty()
            TelemetryEvent(0, name, at, sanitizeProps(props), attempts, owner)
        }
    }
}

/**
 * Batched product telemetry for the Control Center (`POST /events`).
 *
 * Events are queued in memory and mirrored to a small on-disk buffer (at most 200), then sent
 * (checked every 30 s, when 20 are waiting, and on background) — but never more than one
 * request per 60 s, because /events shares the per-user API rate limit. Sending
 * happens off the main thread and never blocks the UI; nothing is sent while signed out (the
 * events wait in the buffer) or while the account is suspended. A batch that fails three times
 * is dropped silently. Properties are restricted to [TelemetryFormat.ALLOWED_PROP_KEYS], so
 * birth data, names, emails and question text can never be attached.
 *
 * Most events arrive through [AnalyticsManager], which forwards its existing calls here.
 */
object OpsTelemetry {
    private const val PREFS = "orbitara_ops_telemetry"
    private const val KEY_BUFFER = "buffer"
    private const val KEY_FIRST_OPEN = "first_open_sent"
    private const val KEY_FIRST_INSIGHT = "first_insight_sent"
    private const val KEY_DAILY_CARD_DAY = "daily_card_day"
    private const val KEY_SOURCE = "install_source"

    private const val FLUSH_INTERVAL_MS = 30_000L
    /** /events shares the per-user API limit (100 req / 15 min): never send more than once a minute. */
    private const val MIN_SEND_GAP_MS = 60_000L
    private const val FLUSH_THRESHOLD = 20
    private const val MAX_BATCH = 50

    private val queue = TelemetryQueue(maxSize = 200, maxAttempts = 3)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val flushMutex = Mutex()

    @Volatile private var appContext: Context? = null
    @Volatile private var startedActivities = 0
    @Volatile private var lastSendAtMs = 0L
    /** False until the on-disk buffer has been read back, so an early write cannot erase it. */
    @Volatile private var restored = false

    /** The last paywall placement shown, so a purchase can carry that paywall's experiment. */
    @Volatile var lastPaywallPlacement: String? = null
        private set

    fun initialize(application: Application) {
        if (appContext != null) return
        val context = application.applicationContext
        appContext = context
        scope.launch {
            runCatching {
                queue.restore(TelemetryFormat.decodeBuffer(prefs(context).getString(KEY_BUFFER, null)))
            }
            restored = true
            persist(context)
            runCatching {
                if (!prefs(context).getBoolean(KEY_FIRST_OPEN, false)) {
                    prefs(context).edit().putBoolean(KEY_FIRST_OPEN, true).apply()
                    // An install that predates this telemetry would otherwise report a
                    // "first open" on the update that ships it. Only a fresh install counts.
                    val installedAt = runCatching {
                        @Suppress("DEPRECATION")
                        context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
                    }.getOrDefault(0L)
                    if (System.currentTimeMillis() - installedAt < 24L * 60L * 60L * 1000L) {
                        track("first_open")
                    }
                }
            }
            while (true) {
                delay(FLUSH_INTERVAL_MS)
                flush()
            }
        }
        runCatching { readInstallSourceOnce(context) }
        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                startedActivities += 1
                if (startedActivities == 1) track("session_start")
            }
            override fun onActivityStopped(activity: Activity) {
                startedActivities = (startedActivities - 1).coerceAtLeast(0)
                if (startedActivities == 0) flushAsync()
            }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }

    /** Queues one event. Cheap and safe from any thread; never throws. */
    fun track(name: String, props: Map<String, Any?> = emptyMap()) = enqueue(name, props, owner = null)

    private fun enqueue(name: String, props: Map<String, Any?>, owner: String?) {
        val context = appContext ?: return
        runCatching {
            val size = queue.add(name, System.currentTimeMillis(), TelemetryFormat.sanitizeProps(props), owner)
            persistAsync(context)
            if (size >= FLUSH_THRESHOLD) flushAsync()
        }
    }

    // ── Funnel helpers (called from AnalyticsManager and a few screens) ──

    fun signup() = track("signup")

    fun birthProfile() = track("birth_profile")

    fun ask() = track("ask")

    fun askAnswerCompleted(owner: String, followUp: Boolean) =
        enqueue(if (followUp) "ask_followup_answered" else "ask_answered", emptyMap(), owner)

    fun askProStarted(owner: String, event: String) = enqueue(event, emptyMap(), owner)

    /** The first answer or first daily reading this install has seen. Sent once. */
    fun firstInsight() {
        val context = appContext ?: return
        runCatching {
            val store = prefs(context)
            if (store.getBoolean(KEY_FIRST_INSIGHT, false)) return
            store.edit().putBoolean(KEY_FIRST_INSIGHT, true).apply()
            track("first_insight")
        }
    }

    fun featureUsed(feature: String) {
        val key = feature.trim().lowercase(Locale.ROOT)
        if (key.isEmpty()) return
        if (key !in TelemetryFormat.FUNNEL_FEATURES) {
            track("feature_used", mapOf("feature" to key))
            return
        }
        if (key == "daily_card") {
            // Once per local day: Today recomposes on every visit to the tab.
            val context = appContext ?: return
            val today = LocalDate.now().toString()
            val store = runCatching { prefs(context) }.getOrNull() ?: return
            if (store.getString(KEY_DAILY_CARD_DAY, null) == today) return
            store.edit().putString(KEY_DAILY_CARD_DAY, today).apply()
            firstInsight()
        }
        track(key)
    }

    fun paywallViewed(surfaceId: String) {
        val placement = TelemetryFormat.placementForSurface(surfaceId)
        lastPaywallPlacement = placement
        val override = runCatching { RemoteAppConfig.current.paywallFor(placement) }.getOrNull()
        track(
            "paywall_viewed",
            mapOf(
                "placement" to placement,
                "experimentId" to override?.experimentId,
                "variantId" to override?.variantId,
            ),
        )
    }

    fun checkoutStarted(productId: String) = track("checkout_started", mapOf("productId" to productId))

    fun purchase(productId: String) {
        val placement = lastPaywallPlacement
        val override = placement?.let { runCatching { RemoteAppConfig.current.paywallFor(it) }.getOrNull() }
        track(
            "purchase",
            mapOf(
                "productId" to productId,
                "placement" to placement,
                "experimentId" to override?.experimentId,
                "variantId" to override?.variantId,
            ),
        )
    }

    fun notificationReceived(campaignId: String?, slot: String?) =
        track("notification_received", mapOf("campaignId" to campaignId, "slot" to slot))

    fun notificationOpened(campaignId: String?, slot: String?) =
        track("notification_opened", mapOf("campaignId" to campaignId, "slot" to slot))

    // ── Sending ──

    fun flushAsync() {
        scope.launch { flush() }
    }

    private suspend fun flush() {
        val context = appContext ?: return
        if (!flushMutex.tryLock()) return
        try {
            run {
                if (System.currentTimeMillis() - lastSendAtMs < MIN_SEND_GAP_MS) return
                if (AccountStatus.isBlocked) return
                val owner = FirebaseAuthTokenProvider.currentUid() ?: return
                val batch = queue.nextBatch(MAX_BATCH, owner)
                if (batch.isEmpty()) return
                val body = TelemetryFormat.encodeBatch(batch, deviceContext(context))
                lastSendAtMs = System.currentTimeMillis()
                val status = BackendApiClient.postOpsEvents(body, owner)
                if (status in 200..299) {
                    queue.acknowledge(batch)
                    persist(context)
                } else {
                    queue.recordFailure(batch)
                    persist(context)
                }
            }
        } catch (_: Throwable) {
            // Telemetry never surfaces an error.
        } finally {
            flushMutex.unlock()
        }
    }

    private fun deviceContext(context: Context): Map<String, Any?> = mapOf(
        "appVersion" to BuildConfig.VERSION_NAME,
        "appVersionCode" to BuildConfig.VERSION_CODE,
        "platform" to "android",
        "country" to countryCode(context),
        "source" to (runCatching { prefs(context).getString(KEY_SOURCE, null) }.getOrNull() ?: "unknown"),
        "device" to listOfNotNull(Build.MANUFACTURER, Build.MODEL)
            .joinToString(" ").trim().take(60).ifEmpty { null },
        "locale" to Locale.getDefault().toLanguageTag(),
        "tzOffsetMinutes" to java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60_000,
    )

    private fun countryCode(context: Context): String? {
        val sim = runCatching {
            (context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager)?.simCountryIso
        }.getOrNull()
        return listOf(sim, Locale.getDefault().country)
            .firstNotNullOfOrNull { c ->
                c?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.length == 2 && it.all(Char::isLetter) }
            }
    }

    private fun readInstallSourceOnce(context: Context) {
        val store = prefs(context)
        if (store.contains(KEY_SOURCE)) return
        val client = InstallReferrerClient.newBuilder(context).build()
        client.startConnection(object : InstallReferrerStateListener {
            override fun onInstallReferrerSetupFinished(responseCode: Int) {
                try {
                    val source = when (responseCode) {
                        InstallReferrerClient.InstallReferrerResponse.OK ->
                            TelemetryFormat.sourceFromReferrer(client.installReferrer.installReferrer)
                        InstallReferrerClient.InstallReferrerResponse.FEATURE_NOT_SUPPORTED -> "unknown"
                        else -> null // Transient: try again next launch.
                    }
                    source?.let { store.edit().putString(KEY_SOURCE, it).apply() }
                } catch (_: Throwable) {
                } finally {
                    runCatching { client.endConnection() }
                }
            }

            override fun onInstallReferrerServiceDisconnected() {}
        })
    }

    private fun persistAsync(context: Context) {
        scope.launch { persist(context) }
    }

    private fun persist(context: Context) {
        if (!restored) return
        runCatching {
            prefs(context).edit()
                .putString(KEY_BUFFER, TelemetryFormat.encodeBuffer(queue.snapshot()))
                .apply()
        }
    }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
