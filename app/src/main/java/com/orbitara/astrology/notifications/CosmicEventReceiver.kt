package com.orbitara.astrology.notifications

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.orbitara.astrology.MainActivity
import com.orbitara.astrology.R
import com.orbitara.astrology.data.CosmicEventsRepository

class CosmicEventReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != CosmicEventNotificationScheduler.ACTION_CELESTIAL_EVENT) return

        val eventId = intent.getStringExtra(CosmicEventNotificationScheduler.EXTRA_EVENT_ID) ?: return
        val timing = intent.getStringExtra(CosmicEventNotificationScheduler.EXTRA_TIMING) ?: return
        
        val event = CosmicEventsRepository.findById(eventId) ?: return
        
        // Build the notification content based on timing
        val title: String
        val text: String
        
        when (timing) {
            CosmicEventNotificationScheduler.TIMING_24H -> {
                title = "Tomorrow: ${event.title}"
                text = "The ${event.title} begins tomorrow. Here is what it changes for you."
            }
            CosmicEventNotificationScheduler.TIMING_1H -> {
                title = "In an hour: ${event.title}"
                text = "The ${event.title} is almost here. Worth five minutes outside."
            }
            CosmicEventNotificationScheduler.TIMING_NOW -> {
                title = "Happening now: ${event.title}"
                text = "${event.title} is happening right now. Look up, then read what it means for you."
            }
            else -> return
        }

        if (ActivityCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            // We could add an extra here to deep link directly to the Explore tab
            putExtra("navigate_to", "explore")
        }
        
        val pendingIntent = PendingIntent.getActivity(
            context,
            eventId.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, DailyNotificationManager.CHANNEL_ID_TRANSIT)
            .setSmallIcon(R.drawable.ic_stat_orbitara)
            .setColor(0xFFC8A96E.toInt())
            .setLargeIcon(com.orbitara.astrology.utils.NotificationLogo.bitmap(context))
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        with(NotificationManagerCompat.from(context)) {
            notify(eventId.hashCode(), builder.build())
        }
    }
}
