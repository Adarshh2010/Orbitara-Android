package com.orbitara.astrology.utils

import android.annotation.SuppressLint
import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.orbitara.astrology.MainActivity
import com.orbitara.astrology.R
import com.orbitara.astrology.notifications.DailyNotificationManager

/**
 * Posts a push notification received from FCM.
 *
 * Scheduled slot notifications are built in
 * [com.orbitara.astrology.notifications.DailyNotificationReceiver]; this path exists only
 * for server-initiated pushes.
 *
 * Both paths deliberately share [DailyNotificationManager]'s channels. This object used to
 * declare its own `cosmic_daily_channel` named "Daily Cosmic Guidance", which sat in
 * Android's per-app notification settings directly beside "Daily Cosmic Forecasts" — two
 * near-identical entries where a user who turned one off kept receiving the other, with no
 * way to tell which was which. One notification type, one channel.
 */
object NotificationHelper {
    private const val NOTIFICATION_ID = 1001

    fun createNotificationChannel(context: Context) {
        DailyNotificationManager.createNotificationChannel(context)
    }

    @SuppressLint("MissingPermission")
    fun showDailyNotification(context: Context, title: String, message: String, autoQuestion: String? = null) {
        if (!canPostNotifications(context)) return

        createNotificationChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!autoQuestion.isNullOrBlank()) {
                putExtra("extra_auto_ask_question", autoQuestion)
            }
        }

        // A fixed request code, matched to the fixed notification id. Using
        // System.currentTimeMillis() minted a brand-new PendingIntent on every push while
        // notify() kept replacing the same notification — so the visible notification
        // pointed at the newest intent, and every earlier one stayed registered with the
        // system, unreachable and never cancelled.
        val pendingIntent: PendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // The flat white brand mark, by direct R reference (a reflective getIdentifier lookup is
        // invisible to the resource shrinker). The launcher icon must not be used here: Android
        // draws a small icon as a silhouette, so a full-colour launcher renders as a white blob.
        val builder = NotificationCompat.Builder(context, DailyNotificationManager.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_orbitara)
            .setColor(0xFFC8A96E.toInt())
            .setLargeIcon(com.orbitara.astrology.utils.NotificationLogo.bitmap(context))
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        notificationManager.notify(NOTIFICATION_ID, builder.build())
    }

    private fun canPostNotifications(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
    }
}
