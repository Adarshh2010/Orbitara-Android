package com.orbitara.astrology.notifications

import com.orbitara.astrology.data.AnalyticsManager

object NotificationAnalytics {

    fun logScheduled(slot: String, hour: Int, minute: Int) {
        AnalyticsManager.logCustomEvent("notification_scheduled", mapOf(
            "slot" to slot,
            "scheduled_hour" to hour,
            "scheduled_minute" to minute
        ))
    }

    fun logEligible(templateId: String, category: String, score: Int) {
        AnalyticsManager.logCustomEvent("notification_eligible", mapOf(
            "template_id" to templateId,
            "category" to category,
            "score" to score
        ))
    }

    fun logSkipped(templateId: String, category: String, reason: String) {
        AnalyticsManager.logCustomEvent("notification_skipped", mapOf(
            "template_id" to templateId,
            "category" to category,
            "reason" to reason
        ))
    }

    fun logSent(
        templateId: String,
        category: String,
        deepLink: String,
        variantId: String? = null
    ) {
        AnalyticsManager.logCustomEvent("notification_sent", mapOf(
            "template_id" to templateId,
            "category" to category,
            "deep_link" to deepLink,
            "variant_id" to (variantId ?: "control")
        ))
    }

    fun logOpened(
        templateId: String,
        category: String,
        sourceSlot: String? = null
    ) {
        AnalyticsManager.logCustomEvent("notification_opened", mapOf(
            "template_id" to templateId,
            "category" to category,
            "source_slot" to (sourceSlot ?: "direct")
        ))
    }

    fun logDismissed(templateId: String, category: String) {
        AnalyticsManager.logCustomEvent("notification_dismissed", mapOf(
            "template_id" to templateId,
            "category" to category
        ))
    }
}
