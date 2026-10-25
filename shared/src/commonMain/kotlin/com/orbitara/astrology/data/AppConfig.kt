package com.orbitara.astrology.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

// Control Center contract copied from Android; only the platform hex conversion differs.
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
            "h" + "$title\u0000$body\u0000${link.orEmpty()}".hashCode().toUInt().toString(16)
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

