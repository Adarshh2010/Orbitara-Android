package com.orbitara.astrology.data

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/**
 * A banner shown at the top of Today. [id] is the server's id when it sends one, otherwise a
 * hash of the copy — so editing the text in the Control Center shows it again to everyone who
 * dismissed the previous version.
 */
data class AppAnnouncement(
    val id: String,
    val title: String,
    val body: String,
    val link: String?,
    val level: String,
) {
    /** SharedPreferences key that remembers this exact announcement was dismissed. */
    val dismissKey: String get() = dismissKeyFor(id)

    companion object {
        fun dismissKeyFor(id: String): String = "announcement_dismissed_$id"

        /** Stable across launches and JVMs: String.hashCode is specified by the language. */
        fun contentId(title: String, body: String, link: String?): String =
            "h" + Integer.toHexString("$title\u0000$body\u0000${link.orEmpty()}".hashCode())
    }
}

/** Paywall copy for one placement, as served by `GET /app-config` under `paywall.<placement>`. */
data class PaywallOverride(
    val headline: String? = null,
    val subtitle: String? = null,
    val cta: String? = null,
    val benefits: List<String> = emptyList(),
    val experimentId: String? = null,
    val variantId: String? = null,
)

/**
 * The parsed public app configuration. Every field defaults to today's behaviour, so a missing,
 * partial or unreachable config never changes what the app does.
 */
data class AppConfig(
    val flags: Map<String, Boolean> = emptyMap(),
    val maintenanceEnabled: Boolean = false,
    val maintenanceMessage: String? = null,
    val announcement: AppAnnouncement? = null,
    val minSupportedVersionCode: Int = 0,
    val supportEmail: String? = null,
    val privacyUrl: String? = null,
    val termsUrl: String? = null,
    val paywall: Map<String, PaywallOverride> = emptyMap(),
    val experimentAssignments: Map<String, String> = emptyMap(),
) {
    /** A flag the server does not mention keeps its built-in [default]. */
    fun isEnabled(key: String, default: Boolean = true): Boolean = flags[key] ?: default

    /** True only for a positive minimum above this build. 0 / missing never gates. */
    fun requiresUpdate(versionCode: Int): Boolean =
        minSupportedVersionCode > 0 && versionCode < minSupportedVersionCode

    fun paywallFor(placement: String): PaywallOverride? = paywall[placement]

    /** Support address for blocked-account and similar screens. */
    val supportEmailOrDefault: String
        get() = supportEmail?.takeIf { it.contains('@') } ?: DEFAULT_SUPPORT_EMAIL

    companion object {
        const val DEFAULT_SUPPORT_EMAIL = "support@myorbitara.app"
        val DEFAULT = AppConfig()

        private val json = Json { ignoreUnknownKeys = true; isLenient = true }

        /** Parses the `/app-config` body. Null when the text is not a JSON object at all. */
        fun parse(raw: String?): AppConfig? {
            if (raw.isNullOrBlank()) return null
            val root = runCatching { json.parseToJsonElement(raw) }.getOrNull() as? JsonObject
                ?: return null
            val assignments = (root["experimentAssignments"] as? JsonObject)
                ?.mapNotNull { (k, v) -> v.str()?.let { k to it } }
                ?.toMap()
                .orEmpty()
            return AppConfig(
                flags = (root["flags"] as? JsonObject)
                    ?.mapNotNull { (k, v) -> v.bool()?.let { k to it } }
                    ?.toMap()
                    .orEmpty(),
                maintenanceEnabled = when (val m = root["maintenance"]) {
                    is JsonObject -> m["enabled"].bool() ?: false
                    else -> m.bool() ?: false
                },
                maintenanceMessage = (root["maintenance"] as? JsonObject)?.get("message").str(),
                announcement = parseAnnouncement(root["announcement"]),
                minSupportedVersionCode = root["minSupportedVersionCode"].int() ?: 0,
                supportEmail = root["supportEmail"].str(),
                privacyUrl = root["privacyUrl"].str(),
                termsUrl = root["termsUrl"].str(),
                paywall = (root["paywall"] as? JsonObject)
                    ?.mapNotNull { (placement, v) ->
                        (v as? JsonObject)?.let { placement to parsePaywall(it, assignments) }
                    }
                    ?.toMap()
                    .orEmpty(),
                experimentAssignments = assignments,
            )
        }

        private fun parseAnnouncement(element: JsonElement?): AppAnnouncement? {
            val obj = element as? JsonObject ?: return null
            if (obj["enabled"].bool() == false) return null
            val title = obj["title"].str().orEmpty()
            val body = obj["body"].str().orEmpty()
            if (title.isBlank() && body.isBlank()) return null
            val link = obj["link"].str()
            return AppAnnouncement(
                id = obj["id"].str() ?: AppAnnouncement.contentId(title, body, link),
                title = title,
                body = body,
                link = link,
                level = obj["level"].str() ?: "info",
            )
        }

        private fun parsePaywall(obj: JsonObject, assignments: Map<String, String>): PaywallOverride {
            val variantId = obj["variantId"].str()
            // The experiment id is read from the placement when the server includes it. Older
            // payloads only carry `experimentAssignments`; with exactly one running experiment
            // that assignment is unambiguous, otherwise it is left out rather than guessed.
            val experimentId = obj["experimentId"].str()
                ?: if (variantId != null && assignments.size == 1) assignments.keys.first() else null
            return PaywallOverride(
                headline = obj["headline"].str(),
                subtitle = obj["subtitle"].str(),
                cta = obj["cta"].str(),
                benefits = (obj["benefits"] as? JsonArray)?.mapNotNull { it.str() }.orEmpty(),
                experimentId = experimentId,
                variantId = variantId,
            )
        }

        private fun JsonElement?.str(): String? =
            (this as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

        private fun JsonElement?.bool(): Boolean? = (this as? JsonPrimitive)?.booleanOrNull

        private fun JsonElement?.int(): Int? = (this as? JsonPrimitive)?.let { p ->
            p.intOrNull ?: p.contentOrNull?.toDoubleOrNull()?.toInt()
        }
    }
}

/**
 * The public app configuration from the Control Center (`GET /app-config`).
 *
 * Fetched at startup and every 30 minutes while the app is in the foreground. The last good
 * response is cached, so a cold start offline still honours a maintenance window or a flag
 * that was switched off. When nothing has ever been fetched, [AppConfig.DEFAULT] keeps the
 * app exactly as it behaves without a backend.
 */
object RemoteAppConfig {
    private const val PREFS = "orbitara_remote_app_config"
    private const val KEY_JSON = "last_good_json"
    private const val REFRESH_INTERVAL_MS = 30L * 60L * 1000L

    private val _state = MutableStateFlow(AppConfig.DEFAULT)
    val state: StateFlow<AppConfig> = _state.asStateFlow()

    /** The current configuration. Safe to read from any thread. */
    val current: AppConfig get() = _state.value

    fun isEnabled(key: String, default: Boolean = true): Boolean = current.isEnabled(key, default)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fetchMutex = Mutex()
    @Volatile private var appContext: Context? = null
    @Volatile private var lastFetchAtMs = 0L
    @Volatile private var startedActivities = 0
    @Volatile private var initialized = false

    fun initialize(application: Application) {
        if (initialized) return
        initialized = true
        appContext = application.applicationContext
        scope.launch {
            runCatching {
                val cached = application.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getString(KEY_JSON, null)
                AppConfig.parse(cached)?.let { if (lastFetchAtMs == 0L) _state.value = it }
            }
            refresh()
            while (true) {
                delay(REFRESH_INTERVAL_MS)
                if (startedActivities > 0) refresh()
            }
        }
        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                startedActivities += 1
                if (startedActivities == 1 &&
                    System.currentTimeMillis() - lastFetchAtMs > REFRESH_INTERVAL_MS
                ) {
                    refreshAsync()
                }
            }
            override fun onActivityStopped(activity: Activity) {
                startedActivities = (startedActivities - 1).coerceAtLeast(0)
            }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }

    /** Fire-and-forget refresh, e.g. from the maintenance screen's retry button. */
    fun refreshAsync() {
        scope.launch { refresh() }
    }

    /** @return true when a fresh configuration was fetched and applied. */
    suspend fun refresh(): Boolean = fetchMutex.withLock {
        val raw = runCatching { BackendApiClient.fetchAppConfig() }.getOrNull() ?: return@withLock false
        val parsed = AppConfig.parse(raw) ?: return@withLock false
        lastFetchAtMs = System.currentTimeMillis()
        _state.value = parsed
        runCatching {
            appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                ?.edit()?.putString(KEY_JSON, raw)?.apply()
        }
        true
    }

    // ── Announcement dismissal ──

    fun isAnnouncementDismissed(context: Context, announcement: AppAnnouncement): Boolean =
        runCatching {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(announcement.dismissKey, false)
        }.getOrDefault(false)

    fun dismissAnnouncement(context: Context, announcement: AppAnnouncement) {
        runCatching {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(announcement.dismissKey, true).apply()
        }
    }
}
