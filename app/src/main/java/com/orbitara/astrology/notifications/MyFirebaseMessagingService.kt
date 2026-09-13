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

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "Cosmic Guidance"

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: "New cosmic insight waiting for you!"

        val autoQuestion = remoteMessage.data["auto_ask_question"]
            ?: remoteMessage.data["extra_auto_ask_question"]
            ?: remoteMessage.data["question"]

        val rawCategory = remoteMessage.data["category"] ?: "DAILY_CARD"
        val category = runCatching { NotificationCategory.valueOf(rawCategory) }.getOrDefault(NotificationCategory.DAILY_CARD)
        val deepLink = remoteMessage.data["deep_link"] ?: "orbitara://home"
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

        val template = NotificationTemplate(
            id = "fcm_${System.currentTimeMillis()}",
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
            sourceSlot = "fcm_push"
        )
    }

    companion object {
        private const val TAG = "MyFirebaseMsgService"
    }
}
