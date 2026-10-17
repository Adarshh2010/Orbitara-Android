package com.orbitara.astrology.notifications

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.orbitara.astrology.MainActivity
import com.orbitara.astrology.R

object NotificationComposer {

    private const val BASE_NOTIFICATION_ID = 2000

    fun resolveChannelId(category: NotificationCategory): String {
        return when (category) {
            NotificationCategory.CELESTIAL -> NotificationChannels.CHANNEL_CELESTIAL
            NotificationCategory.RELATIONSHIP,
            NotificationCategory.COMPATIBILITY -> NotificationChannels.CHANNEL_RELATIONSHIPS
            NotificationCategory.TAROT,
            NotificationCategory.STREAK -> NotificationChannels.CHANNEL_REMINDERS
            else -> NotificationChannels.CHANNEL_DAILY
        }
    }

    fun resolveNotificationId(category: NotificationCategory): Int {
        return BASE_NOTIFICATION_ID + category.ordinal
    }

    /**
     * Composes, builds, and displays the personalized notification.
     */
    @SuppressLint("MissingPermission")
    fun dispatch(
        context: Context,
        notification: PersonalizedNotification,
        template: NotificationTemplate,
        sourceSlot: String = "scheduled",
        /** Extra string extras for the tap intent (e.g. a Control Center campaign id). */
        extraIntentData: Map<String, String> = emptyMap(),
    ): Boolean {
        if (!NotificationPermissionManager.hasNotificationPermission(context)) {
            return false
        }

        // Ensure channels exist
        NotificationChannels.createAllChannels(context)

        val channelId = resolveChannelId(notification.category)
        val notificationId = resolveNotificationId(notification.category)

        // 1. Content Intent
        val contentIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(notification.deepLink)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("notification_template_id", notification.templateId)
            putExtra("notification_category", notification.category.name)
            putExtra("source_slot", sourceSlot)
            extraIntentData.forEach { (key, value) -> putExtra(key, value) }
            if (!notification.autoAskQuestion.isNullOrBlank()) {
                putExtra("extra_auto_ask_question", notification.autoAskQuestion)
                putExtra("auto_ask_question", notification.autoAskQuestion)
            }
        }

        val pendingContentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            contentIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // 2. Dismissal tracking intent
        val dismissIntent = Intent(context, NotificationDismissalReceiver::class.java).apply {
            putExtra("notification_template_id", notification.templateId)
            putExtra("notification_category", notification.category.name)
        }
        val pendingDismissIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 500,
            dismissIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val priorityLevel = when (notification.priority) {
            NotificationPriority.CRITICAL,
            NotificationPriority.HIGH -> NotificationCompat.PRIORITY_HIGH
            NotificationPriority.NORMAL -> NotificationCompat.PRIORITY_DEFAULT
            NotificationPriority.LOW -> NotificationCompat.PRIORITY_LOW
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_orbitara)
            .setColor(0xFFC8A96E.toInt())
            .setLargeIcon(com.orbitara.astrology.utils.NotificationLogo.bitmap(context))
            .setContentTitle(notification.title)
            .setContentText(notification.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notification.body))
            .setPriority(priorityLevel)
            .setContentIntent(pendingContentIntent)
            .setDeleteIntent(pendingDismissIntent)
            .setAutoCancel(true)
            .setShowWhen(true)
            .setWhen(System.currentTimeMillis())

        // Apply sound according to user preferences
        when (NotificationPreferenceManager.getSoundMode(context)) {
            NotificationSoundMode.ORBITARA_SOUND -> {
                builder.setSound(NotificationChannels.getCelestialSoundUri(context))
            }
            NotificationSoundMode.SYSTEM_DEFAULT -> {
                builder.setDefaults(NotificationCompat.DEFAULT_SOUND)
            }
            NotificationSoundMode.SILENT -> {
                builder.setSilent(true)
            }
        }

        // Interactive Quick Actions: Explore & Snooze
        builder.addAction(
            0,
            "Open Insight",
            pendingContentIntent
        )
        val snoozePendingIntent = NotificationActionReceiver.createSnoozePendingIntent(
            context = context,
            notificationId = notificationId,
            slotType = notification.templateId
        )
        builder.addAction(
            0,
            "Snooze 1h",
            snoozePendingIntent
        )


        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false

        notificationManager.notify(notificationId, builder.build())

        // Record metrics and frequency limits
        NotificationFrequencyController.recordNotificationSent(context, template)
        NotificationAnalytics.logSent(
            templateId = notification.templateId,
            category = notification.category.name,
            deepLink = notification.deepLink,
            variantId = template.experimentGroup
        )

        return true
    }
}
