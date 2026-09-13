package com.orbitara.astrology.notifications

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import com.orbitara.astrology.MainActivity

/**
 * Handles interactive actions tapped directly within notifications, such as:
 * - Snoozing notification for 1 hour
 * - Quick dismissal with fatigue learning
 * - Direct deep link launches
 */
class NotificationActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_SNOOZE = "com.orbitara.astrology.action.SNOOZE"
        const val ACTION_DISMISS = "com.orbitara.astrology.action.DISMISS"
        const val ACTION_LAUNCH_DEEP_LINK = "com.orbitara.astrology.action.LAUNCH_DEEP_LINK"

        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_SLOT_TYPE = "extra_slot_type"
        const val EXTRA_DEEP_LINK_URI = "extra_deep_link_uri"
        const val EXTRA_CATEGORY_NAME = "extra_category_name"

        fun createSnoozePendingIntent(
            context: Context,
            notificationId: Int,
            slotType: String
        ): PendingIntent {
            val intent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = ACTION_SNOOZE
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_SLOT_TYPE, slotType)
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            return PendingIntent.getBroadcast(
                context,
                notificationId + 1000,
                intent,
                flags
            )
        }

        fun createDismissPendingIntent(
            context: Context,
            notificationId: Int,
            categoryName: String
        ): PendingIntent {
            val intent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = ACTION_DISMISS
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_CATEGORY_NAME, categoryName)
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            return PendingIntent.getBroadcast(
                context,
                notificationId + 2000,
                intent,
                flags
            )
        }
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)

        when (intent.action) {
            ACTION_SNOOZE -> {
                if (notificationId != -1) {
                    notificationManager?.cancel(notificationId)
                }
                val slotType = intent.getStringExtra(EXTRA_SLOT_TYPE) ?: DailyNotificationManager.TYPE_COSMIC_WEATHER

                // Schedule re-delivery in 60 minutes
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                val retryIntent = Intent(context, DailyNotificationReceiver::class.java).apply {
                    action = DailyNotificationManager.ACTION_SHOW_SLOT
                    putExtra(DailyNotificationManager.EXTRA_NOTIFICATION_TYPE, slotType)
                    putExtra(DailyNotificationReceiver.EXTRA_SOURCE_SLOT, slotType)
                }
                val retryPending = PendingIntent.getBroadcast(
                    context,
                    notificationId + 3000,
                    retryIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val triggerAt = SystemClock.elapsedRealtime() + (60 * 60 * 1000L) // 1 hour
                alarmManager?.set(
                    AlarmManager.ELAPSED_REALTIME,
                    triggerAt,
                    retryPending
                )
            }

            ACTION_DISMISS -> {
                if (notificationId != -1) {
                    notificationManager?.cancel(notificationId)
                }
                NotificationFrequencyController.recordNotificationDismissed(context)
            }

            ACTION_LAUNCH_DEEP_LINK -> {
                if (notificationId != -1) {
                    notificationManager?.cancel(notificationId)
                }
                NotificationFrequencyController.recordNotificationOpened(context)

                val uri = intent.getStringExtra(EXTRA_DEEP_LINK_URI)
                val launchIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    if (!uri.isNullOrBlank()) {
                        data = android.net.Uri.parse(uri)
                    }
                }
                context.startActivity(launchIntent)
            }
        }
    }
}
