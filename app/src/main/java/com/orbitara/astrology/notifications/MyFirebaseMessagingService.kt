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

        // Debug only. Notification copy is personalised — it names the user's sign, their
        // streak, and sometimes the question we are about to put in front of them — so it
        // is user content, not diagnostics, and it does not belong in a shipping log.
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "Push received from ${remoteMessage.from}: $title / $body / $autoQuestion")
        }

        // Display push notification using NotificationHelper
        NotificationHelper.createNotificationChannel(applicationContext)
        NotificationHelper.showDailyNotification(applicationContext, title, body, autoQuestion)
    }

    companion object {
        private const val TAG = "MyFirebaseMsgService"
    }
}
