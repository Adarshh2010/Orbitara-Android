package com.orbitara.astrology.notifications

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import com.orbitara.astrology.MainActivity
import com.orbitara.astrology.R
import com.orbitara.astrology.data.ChartCacheManager
import com.orbitara.astrology.data.DeepLinkRouter
import com.orbitara.astrology.data.StreakManager
import com.orbitara.astrology.data.UserManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DailyNotificationReceiver : BroadcastReceiver() {

    companion object {
        /**
         * Which slot produced the notification the user tapped.
         *
         * Read and consumed by MainActivity so an app open can be attributed to the slot that
         * caused it. Named as a constant rather than a literal because it is written here and
         * read there — the previous `extra_nav_tab` was written by this receiver and read
         * nowhere at all, which is how that bug survived.
         */
        const val EXTRA_SOURCE_SLOT = "extra_source_slot"
    }    override fun onReceive(context: Context, intent: Intent) {
        // Re-schedule after boot, package replace, or timezone/time changes
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            intent.action == Intent.ACTION_TIMEZONE_CHANGED ||
            intent.action == Intent.ACTION_TIME_CHANGED) {
            // Force JVM to purge cached default timezone so ZoneId.systemDefault() acquires the new local timezone
            java.util.TimeZone.setDefault(null)
            com.orbitara.astrology.data.ObserverLocation.invalidate()
            NotificationScheduler.scheduleAll(context)
            return
        }

        if (intent.action != DailyNotificationManager.ACTION_SHOW_SLOT) return

        val type = intent.getStringExtra(DailyNotificationManager.EXTRA_NOTIFICATION_TYPE)
            ?: DailyNotificationManager.TYPE_MORNING

        // 1. Midnight rollover slot: fires at 12:00:05 AM in local time to cache all 12 signs and refresh widgets
        if (type == DailyNotificationManager.TYPE_MIDNIGHT_ROLLOVER) {
            DailyNotificationManager.scheduleMidnightRollover(context)
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    com.orbitara.astrology.data.DailyHoroscopeRepository.preloadAll12SignsForWindow(context)
                    com.orbitara.astrology.widget.CosmicGlanceWidgetProvider.updateAllWidgets(context)
                    com.orbitara.astrology.widget.DailyHoroscopeWidget.updateAllWidgets(context)
                } catch (e: Throwable) {
                    // silent fallback
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        if (!DailyNotificationManager.isSlotEnabled(context, type)) return

        // Reschedule exact alarms for the next day, since one-off exact alarms don't repeat automatically.
        DailyNotificationManager.scheduleAllNotifications(context)

        val userProfile = UserManager.loadProfile(context) ?: return   // no profile = skip

        // goAsync keeps the receiver alive while background evaluation finishes
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Pre-cache readings for all 12 signs in background so app/widget opens instantly
                runCatching { com.orbitara.astrology.data.DailyHoroscopeRepository.preloadAll12SignsForWindow(context) }

                // Evaluate through the central 12-step eligibility engine and dispatch
                val dispatched = NotificationScheduler.evaluateAndDispatchOpportunity(
                    context = context,
                    slotType = type,
                    userProfile = userProfile
                )

                if (!dispatched) {
                    // Log that slot was gracefully evaluated and passed without cluttering user
                    android.util.Log.d("DailyNotificationReceiver", "Slot $type skipped by eligibility engine")
                }
            } catch (e: Exception) {
                android.util.Log.w("DailyNotificationReceiver", "Slot $type evaluation failed: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }
}
