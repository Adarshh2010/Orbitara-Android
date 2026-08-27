package com.orbitara.astrology.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object DailyNotificationManager {

    const val CHANNEL_ID         = "orbitara_daily_cosmic_channel"
    const val CHANNEL_ID_TRANSIT = "orbitara_transit_alert_channel"   // heads-up priority
    private const val CHANNEL_NAME         = "Daily Cosmic Forecasts"
    private const val CHANNEL_NAME_TRANSIT = "Planetary Transit Alerts"
    private const val CHANNEL_DESC         = "Morning astrological guidance and planetary transit alerts"
    private const val CHANNEL_DESC_TRANSIT = "Real-time alerts when rare planetary events affect your chart"
    const val EXTRA_NOTIFICATION_TYPE = "extra_notification_type"

    /**
     * Marks a broadcast as one of our own scheduled slots.
     *
     * The receiver has to stay exported for BOOT_COMPLETED, which also lets any installed
     * app send it an explicit intent. Requiring this action is what separates our alarms
     * from someone else's.
     */
    const val ACTION_SHOW_SLOT = "com.orbitara.astrology.action.SHOW_NOTIFICATION_SLOT"
    const val TYPE_MORNING         = "type_morning"
    const val TYPE_MORNING_TAROT   = "type_morning_tarot"
    const val TYPE_COSMIC_WEATHER  = "type_cosmic_weather"
    const val TYPE_AFTERNOON_VENUS = "type_afternoon_venus"
    const val TYPE_EVENING_MARS    = "type_evening_mars"
    const val TYPE_NIGHT_JOURNAL   = "type_night_journal"

    private const val ALARM_REQ_CODE_MORNING = 8801
    private const val ALARM_REQ_CODE_TAROT = 8805
    private const val ALARM_REQ_CODE_COSMIC_WEATHER = 8806
    private const val ALARM_REQ_CODE_AFTERNOON = 8802
    private const val ALARM_REQ_CODE_EVENING = 8803
    private const val ALARM_REQ_CODE_NIGHT = 8804

    /**
     * Channel ids this app used to create and no longer does.
     *
     * Android keeps a notification channel registered until it is explicitly deleted or
     * the app is uninstalled — dropping the code that created it is not enough. Without
     * this, an upgrading user is left with four entries in the app's notification
     * settings, two of them orphans that can never fire again, and no way to tell which
     * of the near-identically-named ones is live.
     */
    private val RETIRED_CHANNEL_IDS = listOf(
        "cosmic_daily_channel",   // NotificationHelper's own duplicate of CHANNEL_ID
        "cosmic_insights"         // CosmicNotificationManager, which had no callers at all
    )

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            // Standard daily channel (IMPORTANCE_DEFAULT)
            val daily = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = CHANNEL_DESC
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(daily)

            // Transit alert channel (IMPORTANCE_HIGH) — heads-up display like Zomato
            val transit = NotificationChannel(CHANNEL_ID_TRANSIT, CHANNEL_NAME_TRANSIT, NotificationManager.IMPORTANCE_HIGH).apply {
                description = CHANNEL_DESC_TRANSIT
                enableVibration(true)
                enableLights(true)
            }
            notificationManager.createNotificationChannel(transit)

            // Idempotent and silent when the channel was never created on this device,
            // which is every fresh install.
            RETIRED_CHANNEL_IDS.forEach { retired ->
                try {
                    notificationManager.deleteNotificationChannel(retired)
                } catch (e: Exception) {
                    // Cosmetic cleanup only — it must never stop the live channels being created.
                }
            }
        }
    }

    /**
     * A schedulable notification slot.
     *
     * Introduced so the five slots are data rather than five hand-written calls. The
     * duplication mattered: adding a per-slot preference meant threading the same check
     * through five near-identical lines, and the one that got missed would be the slot a
     * user had switched off and kept receiving.
     */
    data class Slot(
        val type: String,
        val requestCode: Int,
        val hour: Int,
        val minute: Int,
        /** Shown in Profile's notification settings. */
        val label: String,
        val description: String,
        val defaultEnabled: Boolean = false,
    )

    /**
     * Every slot, in the order they fire.
     *
     * Five notifications a day, four of them on the heads-up channel, is an aggressive
     * interruption budget — and until now the only control was a single on/off for all of
     * them. A reader who liked the morning reading but not the 5.30pm nudge had one option:
     * turn the whole thing off. That is how an app loses the channel it actually needed,
     * because the 9pm streak warning is the single best retention mechanic here and it dies
     * with the rest.
     */
    val SLOTS: List<Slot> = listOf(
        Slot(TYPE_MORNING, ALARM_REQ_CODE_MORNING, 8, 0,
            "Morning reading", "Today's chart and the transit that matters most", defaultEnabled = true),
        Slot(TYPE_MORNING_TAROT, ALARM_REQ_CODE_TAROT, 9, 0,
            "Daily card", "A reminder to draw your card for the day", defaultEnabled = false),
        Slot(TYPE_COSMIC_WEATHER, ALARM_REQ_CODE_COSMIC_WEATHER, 12, 0,
            "Cosmic weather", "When the sky shifts — sign changes, retrogrades, and rare alignments", defaultEnabled = false),
        Slot(TYPE_AFTERNOON_VENUS, ALARM_REQ_CODE_AFTERNOON, 13, 30,
            "Afternoon window", "Afternoon window on personal alignment", defaultEnabled = false),
        Slot(TYPE_EVENING_MARS, ALARM_REQ_CODE_EVENING, 17, 30,
            "Evening window", "Evening window on what you have been putting off", defaultEnabled = false),
        Slot(TYPE_NIGHT_JOURNAL, ALARM_REQ_CODE_NIGHT, 21, 0,
            "Night reflection", "A journal nudge, and a warning if your streak is about to end", defaultEnabled = false),
    )

    private const val PREFS_NAME = "orbitara_notification_prefs"

    /** Preference key for one slot. */
    private fun slotKey(type: String) = "slot_enabled_$type"

    /** Whether [type] is enabled. Defaults to on, matching the previous behaviour. */
    fun isSlotEnabled(context: Context, type: String): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(slotKey(type), true)

    /**
     * Enable or disable one slot, and apply it immediately.
     *
     * Re-scheduling here rather than leaving it to the next launch is the difference between
     * a switch that works and a switch that appears not to: an already-registered repeating
     * alarm keeps firing until it is explicitly cancelled.
     */
    fun setSlotEnabled(context: Context, type: String, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(slotKey(type), enabled)
            .apply()

        val slot = SLOTS.firstOrNull { it.type == type } ?: return
        if (enabled) {
            scheduleNotificationAtTime(context, slot.requestCode, slot.type, slot.hour, slot.minute)
        } else {
            cancelSlot(context, slot)
        }
    }

    fun scheduleAllNotifications(context: Context) {
        createNotificationChannel(context)
        SLOTS.forEach { slot ->
            if (isSlotEnabled(context, slot.type)) {
                scheduleNotificationAtTime(context, slot.requestCode, slot.type, slot.hour, slot.minute)
            } else {
                // Explicitly cancelled on every scheduling pass, not merely skipped. This
                // runs on launch and on BOOT_COMPLETED, so a slot the user disabled while an
                // alarm was already registered would otherwise survive indefinitely.
                cancelSlot(context, slot)
            }
        }
    }

    /** Cancel the repeating alarm for one slot. */
    private fun cancelSlot(context: Context, slot: Slot) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, DailyNotificationReceiver::class.java).apply {
            action = ACTION_SHOW_SLOT
            putExtra(EXTRA_NOTIFICATION_TYPE, slot.type)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            slot.requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        try {
            alarmManager.cancel(pending)
            pending.cancel()
        } catch (e: Exception) {
            // A failed cancel must never stop the remaining slots being processed.
        }
    }

    /**
     * Cancels the action-less alarm left behind by an earlier install.
     *
     * Builds before [ACTION_SHOW_SLOT] existed scheduled these with no action at all.
     * `PendingIntent` matching compares the action and ignores extras, so the new intent
     * is a different PendingIntent rather than an update of the old one —
     * `FLAG_UPDATE_CURRENT` would leave the original registered, repeating daily forever
     * and firing broadcasts the hardened receiver now drops on the floor. Upgrading users
     * would quietly get two alarms per slot, one of which does nothing.
     *
     * `FLAG_NO_CREATE` means this asks whether that old alarm exists without conjuring one.
     */
    private fun cancelLegacyAlarm(context: Context, requestCode: Int, alarmManager: AlarmManager) {
        val legacy = PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, DailyNotificationReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return

        try {
            alarmManager.cancel(legacy)
            legacy.cancel()
        } catch (e: Exception) {
            // Nothing recoverable here, and a failure to cancel a stale alarm must never
            // stop the current one being scheduled.
        }
    }

    private fun scheduleNotificationAtTime(context: Context, requestCode: Int, type: String, hour: Int, minute: Int) {
        createNotificationChannel(context)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelLegacyAlarm(context, requestCode, alarmManager)

        val intent = Intent(context, DailyNotificationReceiver::class.java).apply {
            action = ACTION_SHOW_SLOT
            putExtra(EXTRA_NOTIFICATION_TYPE, type)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val calendar = Calendar.getInstance().apply {
            timeInMillis = System.currentTimeMillis()
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)

            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        try {
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pendingIntent
            )
        } catch (e: Exception) {
        }
    }
}
