package com.orbitara.astrology.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.orbitara.astrology.MainActivity
import com.orbitara.astrology.R

/**
 * The reminder the trial promo promises ("a reminder from us"): one notification the day before
 * a free trial ends, so the first charge is never a surprise. Scheduled when a trial starts, kept
 * across reboots, and posted only while notifications are allowed. Never before noon, as the
 * notification budget requires.
 */
object TrialReminder {
    private const val PREFS = "orbitara_trial_reminder"
    private const val KEY_AT = "at"
    private const val KEY_BILLING = "billing"
    private const val KEY_PRICE = "price"
    private const val REQUEST_CODE = 0x7419
    internal const val ACTION = "com.orbitara.astrology.TRIAL_REMINDER"
    private const val NOTIFICATION_ID = 7419

    /** One day before the trial ends, at the hour the trial started, but never before noon. */
    internal fun reminderAt(startedAt: Long, trialDays: Int, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): Long? {
        if (trialDays < 2 || startedAt <= 0L) return null
        var at = java.time.Instant.ofEpochMilli(startedAt).atZone(zone).plusDays((trialDays - 1).toLong())
        if (at.hour < 12) at = at.withHour(12).withMinute(0).withSecond(0).withNano(0)
        return at.toInstant().toEpochMilli()
    }

    internal fun title() = "Your free trial ends tomorrow"
    internal fun body(billingDate: String, price: String) =
        "Your Orbitara Pro year begins on $billingDate at $price. You can manage your plan anytime in Google Play."

    fun schedule(context: Context, startedAt: Long, trialDays: Int, billingDate: String, price: String) {
        val at = reminderAt(startedAt, trialDays) ?: return
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong(KEY_AT, at).putString(KEY_BILLING, billingDate).putString(KEY_PRICE, price).apply()
        arm(context, at)
    }

    /** After a reboot or an app update, puts a pending reminder back. */
    fun restore(context: Context) {
        val at = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_AT, 0L)
        if (at > System.currentTimeMillis()) arm(context, at)
    }

    private fun arm(context: Context, at: Long) {
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching { alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context)) }
    }

    private fun pending(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, REQUEST_CODE,
        Intent(context, TrialReminderReceiver::class.java).setAction(ACTION),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    internal fun post(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val billing = prefs.getString(KEY_BILLING, null) ?: return
        val price = prefs.getString(KEY_PRICE, null) ?: return
        prefs.edit().clear().apply()
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED) return
        DailyNotificationManager.createNotificationChannel(context)
        val open = PendingIntent.getActivity(
            context, REQUEST_CODE,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = body(billing, price)
        val notification = NotificationCompat.Builder(context, DailyNotificationManager.CHANNEL_ID)
            .setSmallIcon(R.drawable.orbitara_logo_white)
            .setContentTitle(title())
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
    }
}

/** Posts the trial reminder when its alarm fires. Not exported: the alarm intent is explicit. */
class TrialReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == TrialReminder.ACTION) TrialReminder.post(context)
    }
}
