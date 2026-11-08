package com.orbitara.astrology.notifications

import android.util.Log
import com.orbitara.astrology.BuildConfig
import com.orbitara.astrology.utils.NotificationHelper
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class MyFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // The rotated token is not logged — see the note in [FCMManager.initialize].
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "FCM registration token refreshed")
        }
        FCMManager.uploadTokenToCloud(token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        // Control Center campaign: reported as received the moment it lands, then shown through
        // the same pipeline (quiet hours, category preference, privacy mode) as any other push.
        val isCampaign = remoteMessage.data["type"] == TYPE_CAMPAIGN
        val campaignId = if (isCampaign) {
            (remoteMessage.data["campaignId"] ?: remoteMessage.data["campaign_id"])
                ?.trim()?.takeIf { it.isNotEmpty() }?.take(80)
        } else {
            null
        }
        val campaignSlot = if (isCampaign) remoteMessage.data["slot"]?.trim()?.takeIf { it.isNotEmpty() }?.take(40) else null
        if (isCampaign) {
            com.orbitara.astrology.data.OpsTelemetry.notificationReceived(campaignId, campaignSlot)
        }

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "Orbitara"

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: "Something new in your chart today."

        val autoQuestion = remoteMessage.data["auto_ask_question"]
            ?: remoteMessage.data["extra_auto_ask_question"]
            ?: remoteMessage.data["question"]

        val rawCategory = remoteMessage.data["category"] ?: "DAILY_CARD"
        val category = runCatching { NotificationCategory.valueOf(rawCategory) }.getOrDefault(NotificationCategory.DAILY_CARD)
        val deepLink = if (isCampaign) {
            campaignDeepLink(remoteMessage.data["deepLink"] ?: remoteMessage.data["deep_link"])
        } else {
            remoteMessage.data["deep_link"] ?: "orbitara://home"
        }
        val isHighPriority = remoteMessage.data["priority"] == "HIGH" || category == NotificationCategory.CELESTIAL

        // Respect quiet hours unless payload explicitly specifies a critical bypass
        val canBypassQuiet = remoteMessage.data["bypass_quiet_hours"] == "true"
        if (!canBypassQuiet && NotificationPreferenceManager.isCurrentlyInQuietHours(applicationContext)) {
            Log.d(TAG, "FCM notification suppressed due to active quiet hours")
            NotificationAnalytics.logSkipped("fcm_${category.name}", category.name, "Suppressed by quiet hours")
            return
        }

        // Respect category preference
        if (!NotificationPreferenceManager.isCategoryEnabled(applicationContext, category)) {
            Log.d(TAG, "FCM notification suppressed: Category $category disabled by user")
            NotificationAnalytics.logSkipped("fcm_${category.name}", category.name, "Category disabled")
            return
        }

        // A server push counts toward the same two or three a day as everything else. Campaigns
        // are the owner's own, rare and capped on the server, so they still go through.
        if (!isCampaign && NotificationFrequencyController.isDailyCapReached(applicationContext, NotificationPriority.NORMAL)) {
            NotificationAnalytics.logSkipped("fcm_${category.name}", category.name, "Daily cap reached")
            return
        }

        val template = NotificationTemplate(
            id = if (campaignId != null) "campaign_$campaignId" else "fcm_${System.currentTimeMillis()}",
            category = category,
            title = title,
            body = body,
            deepLink = deepLink,
            priority = if (isHighPriority) NotificationPriority.HIGH else NotificationPriority.NORMAL,
            autoAskQuestionTemplate = autoQuestion
        )

        val personalizationContext = PersonalizationContext(
            privacyMode = NotificationPreferenceManager.getPrivacyMode(applicationContext)
        )

        val personalized = NotificationPersonalizationEngine.personalize(
            template = template,
            context = personalizationContext
        )

        NotificationComposer.dispatch(
            context = applicationContext,
            notification = personalized,
            template = template,
            sourceSlot = if (isCampaign) (campaignSlot ?: "campaign") else "fcm_push",
            extraIntentData = if (campaignId != null) mapOf(EXTRA_CAMPAIGN_ID to campaignId) else emptyMap(),
        )
    }

    companion object {
        private const val TAG = "MyFirebaseMsgService"

        /** Data-message `type` the Control Center uses for campaign pushes. */
        const val TYPE_CAMPAIGN = "campaign"

        /** Tap-intent extra carrying the campaign id to MainActivity's open attribution. */
        const val EXTRA_CAMPAIGN_ID = "orbitara_campaign_id"

        /**
         * A campaign's deep link if the app can route it (an `orbitara://` link, handled by
         * DeepLinkRouter), otherwise Today. Web links are not opened from a notification tap.
         */
        fun campaignDeepLink(raw: String?): String {
            val link = raw?.trim().orEmpty()
            val scheme = link.substringBefore(':', "").lowercase()
            return if (scheme == com.orbitara.astrology.data.DeepLinkRouter.SCHEME && link.length <= 300) {
                link
            } else {
                "orbitara://home"
            }
        }
    }
}
