package com.orbitara.astrology.notifications

import android.net.Uri

data class PersonalizationContext(
    val userName: String? = null,
    val partnerName: String? = null,
    val zodiacSign: String? = null,
    val streakCount: Int = 0,
    val celestialEventName: String? = null,
    val privacyMode: NotificationPrivacyMode = NotificationPrivacyMode.FULL
)

data class PersonalizedNotification(
    val templateId: String,
    val category: NotificationCategory,
    val title: String,
    val body: String,
    val deepLink: String,
    val autoAskQuestion: String?,
    val priority: NotificationPriority,
    val isShareable: Boolean
)

object NotificationPersonalizationEngine {

    /**
     * Safely extracts the clean first name or falls back gracefully.
     * Never returns "null", "undefined", or blank.
     */
    fun sanitizeFirstName(rawName: String?, fallback: String = "Seeker"): String {
        if (rawName.isNullOrBlank()) return fallback
        val clean = rawName.trim().replace(Regex("\\s+"), " ")
        val first = clean.split(" ").firstOrNull { it.isNotBlank() } ?: fallback
        return if (first.equals("null", ignoreCase = true) || first.equals("undefined", ignoreCase = true)) {
            fallback
        } else {
            first.take(30)
        }
    }

    /**
     * Returns the partner name according to the active privacy mode.
     * In PRIVATE mode, protects the user's relationship privacy on lock screens.
     */
    fun resolvePartnerName(rawPartnerName: String?, privacyMode: NotificationPrivacyMode): String {
        return when (privacyMode) {
            NotificationPrivacyMode.FULL -> {
                sanitizeFirstName(rawPartnerName, fallback = "the person on your mind")
            }
            NotificationPrivacyMode.PRIVATE,
            NotificationPrivacyMode.MINIMAL -> {
                "Someone"
            }
        }
    }

    /**
     * Resolves and personalizes a template using safe variable substitution.
     */
    fun personalize(
        template: NotificationTemplate,
        context: PersonalizationContext
    ): PersonalizedNotification {
        val userFirstName = sanitizeFirstName(context.userName, fallback = context.zodiacSign?.takeIf { it.isNotBlank() } ?: "You")
        val effectivePartnerName = resolvePartnerName(context.partnerName, context.privacyMode)
        val sign = context.zodiacSign?.takeIf { it.isNotBlank() } ?: "your sign"
        val eventName = context.celestialEventName?.takeIf { it.isNotBlank() } ?: "A sky change"

        // Handle MINIMAL privacy mode by replacing with a discreet, privacy-first lock screen card
        if (context.privacyMode == NotificationPrivacyMode.MINIMAL) {
            return PersonalizedNotification(
                templateId = template.id,
                category = template.category,
                title = "Orbitara",
                body = "A personal insight is ready for you.",
                deepLink = template.deepLink,
                autoAskQuestion = null,
                priority = template.priority,
                isShareable = false
            )
        }

        val epigram = com.orbitara.astrology.data.DailyEpigramCatalog.today()

        fun replaceVars(input: String): String {
            return input
                .replace("{name}", userFirstName)
                .replace("{firstName}", userFirstName)
                .replace("{partnerName}", effectivePartnerName)
                .replace("{sign}", sign)
                .replace("{eventName}", eventName)
                .replace("{streak}", context.streakCount.coerceAtLeast(1).toString())
                .replace("{dailyQuote}", epigram.quote)
                .replace("{dailyFocus}", epigram.focusArea)
                .replace("{dailyGrounding}", epigram.groundingAction)
                .replace("{dayOfYear}", epigram.dayOfYear.toString())
                // In case PRIVATE mode resulted in awkward grammar (e.g. "Someone + you.")
                .replace("Someone has been on your mind.", "Someone has been on your mind.")
                .replace("Thinking about Someone?", "Thinking about someone special?")
                .replace("One thoughtful thing for Someone.", "One thoughtful thing for someone on your mind.")
                .replace("Not sure what to say to Someone?", "Not sure what to say to someone special?")
                .replace("Before you text Someone...", "Before you text someone on your mind...")
                .replace("Someone + you.", "Your connection.")
                .replace("Wondering where to take Someone?", "Wondering where to take someone on your mind?")
                .replace("Need a gift idea for Someone?", "Need a thoughtful gift idea?")
        }

        val resolvedTitle = replaceVars(template.title)
        val resolvedBody = replaceVars(template.body)

        val resolvedAutoAsk = template.autoAskQuestionTemplate?.let { replaceVars(it) }

        // Securely interpolate deep link variables with URL-encoding for query params
        val resolvedDeepLink = if (template.deepLink.contains("{partnerName}")) {
            val encodedPartner = Uri.encode(effectivePartnerName)
            template.deepLink.replace("{partnerName}", encodedPartner)
        } else {
            template.deepLink
        }

        return PersonalizedNotification(
            templateId = template.id,
            category = template.category,
            title = resolvedTitle,
            body = resolvedBody,
            deepLink = resolvedDeepLink,
            autoAskQuestion = resolvedAutoAsk,
            priority = template.priority,
            isShareable = template.isShareable
        )
    }
}
