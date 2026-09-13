package com.orbitara.astrology.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentResolver
import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import com.orbitara.astrology.R

/**
 * Centralized, production-grade notification channels for Orbitara.
 *
 * Designed to provide transparent, user-controllable notification channels
 * with custom celestial sound attribution and clean retirement of legacy channels.
 */
object NotificationChannels {

    const val CHANNEL_DAILY = "orbitara_daily_channel"
    const val CHANNEL_RELATIONSHIPS = "orbitara_relationship_channel"
    const val CHANNEL_CELESTIAL = "orbitara_celestial_channel"
    const val CHANNEL_REMINDERS = "orbitara_reminders_channel"

    private val RETIRED_CHANNEL_IDS = listOf(
        "cosmic_daily_channel",
        "cosmic_insights",
        "orbitara_daily_cosmic_channel",
        "orbitara_transit_alert_channel"
    )

    fun getCelestialSoundUri(context: Context): Uri {
        return Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/${R.raw.sfx_celestial_chime}")
    }

    /**
     * Creates or updates the 4 primary notification channels on Android O (API 26) and above.
     * Safely retires legacy orphaned channels so settings stay clean.
     */
    fun createAllChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val soundUri = getCelestialSoundUri(context)
        val audioAttributes = AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .build()

        // 1. Daily Guidance (Horoscope, Daily Celestial Card, Morning Focus)
        val dailyChannel = NotificationChannel(
            CHANNEL_DAILY,
            "Daily Guidance",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Morning horoscope, daily celestial card, and daily reflections"
            enableVibration(true)
            setSound(soundUri, audioAttributes)
            setShowBadge(true)
        }

        // 2. Relationships & Insights (Partner prompts, relational curiosity, compatibility)
        val relationshipChannel = NotificationChannel(
            CHANNEL_RELATIONSHIPS,
            "Relationships & Connections",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Thoughtful relationship prompts and connection insights"
            enableVibration(true)
            setSound(soundUri, audioAttributes)
            setShowBadge(true)
        }

        // 3. Celestial & Sky Events (High importance: real transits, full moon, direct stations)
        val celestialChannel = NotificationChannel(
            CHANNEL_CELESTIAL,
            "Celestial & Sky Events",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Rare planetary transits, lunar phases, and sky events affecting your chart"
            enableVibration(true)
            enableLights(true)
            setSound(soundUri, audioAttributes)
            setShowBadge(true)
        }

        // 4. Reminders & Rituals (Tarot draws, evening journal, habit streaks)
        val remindersChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            "Reminders & Rituals",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Tarot draw reminders, unhurried evening reflection, and streak habits"
            enableVibration(true)
            setSound(soundUri, audioAttributes)
            setShowBadge(false)
        }

        notificationManager.createNotificationChannels(
            listOf(dailyChannel, relationshipChannel, celestialChannel, remindersChannel)
        )

        // Clean up retired legacy channels silently
        RETIRED_CHANNEL_IDS.forEach { retiredId ->
            try {
                notificationManager.deleteNotificationChannel(retiredId)
            } catch (_: Throwable) {
                // Non-critical cleanup
            }
        }
    }
}
