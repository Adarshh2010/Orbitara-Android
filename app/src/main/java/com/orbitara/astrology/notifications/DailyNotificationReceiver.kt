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
    }

    override fun onReceive(context: Context, intent: Intent) {
        // Re-schedule after boot or package replace
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            DailyNotificationManager.scheduleAllNotifications(context)
            CosmicEventNotificationScheduler.scheduleAllEventNotifications(context)
            return
        }

        // The receiver is not exported, so only the system and this app can reach it.
        if (intent.action != DailyNotificationManager.ACTION_SHOW_SLOT) return

        val type = intent.getStringExtra(DailyNotificationManager.EXTRA_NOTIFICATION_TYPE)
            ?: DailyNotificationManager.TYPE_MORNING

        // Respect the per-slot preference at delivery, not only at scheduling.
        //
        // Belt and braces on purpose. Disabling a slot cancels its alarm, but a repeating
        // alarm registered by an earlier install — or one that survived a cancel that threw —
        // would otherwise keep delivering a notification the user explicitly switched off.
        // Checking here means the preference is honoured even when the alarm is not.
        if (!DailyNotificationManager.isSlotEnabled(context, type)) return

        val userProfile = UserManager.loadProfile(context) ?: return   // no profile = skip

        // goAsync keeps the receiver alive while we do an async AI call
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Load natal chart if cached (zero network cost, pure local read)
                val natalChart = ChartCacheManager.getChart(context, userProfile)

                // Calculate days since install
                val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                val installTime = packageInfo.firstInstallTime
                val daysSinceInstall = ((System.currentTimeMillis() - installTime) / (1000 * 60 * 60 * 24)).toInt()

                // peekStreak, not initialize: initialize() writes today's date and would
                // hand the user a streak day they never earned by opening the app.
                val copy = TransitNotificationCopyEngine.getSlotNotification(
                    slotType   = type,
                    user       = userProfile,
                    natalChart = natalChart,
                    streak     = StreakManager.peekStreak(context),
                    daysSinceInstall = daysSinceInstall
                )

                // Night journal slot → journal tab; every other slot → ask.
                //
                // Carried as the Intent's data rather than as an extra. MainActivity already
                // routes `orbitara://` through DeepLinkRouter and MainScreen consumes the
                // destination it leaves behind, so this reuses a path that is exercised by
                // every shared link. The extra it replaces — `extra_nav_tab` — was written
                // here and read nowhere in the app: the night notification landed on
                // whichever tab happened to be open, and a slot carrying an auto-ask question
                // could set it while the user sat on Home, where the Ask screen that consumes
                // the question is not composed and the question was silently dropped.
                val destination = when (type) {
                    DailyNotificationManager.TYPE_NIGHT_JOURNAL -> "${DeepLinkRouter.SCHEME}://journal"
                    DailyNotificationManager.TYPE_MORNING_TAROT -> "${DeepLinkRouter.SCHEME}://tarot"
                    DailyNotificationManager.TYPE_COSMIC_WEATHER -> "${DeepLinkRouter.SCHEME}://home"
                    else -> "${DeepLinkRouter.SCHEME}://ask"
                }

                val openAppIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    // Explicit component, so this data never affects resolution — it is here
                    // purely as the payload handleDeepLink reads and then clears.
                    data = Uri.parse(destination)
                    if (!copy.autoAskQuestion.isNullOrBlank()) {
                        putExtra("extra_auto_ask_question", copy.autoAskQuestion)
                    }
                    // Which slot produced this, so an open can be attributed to it. With five
                    // daily slots and no attribution there was no way to tell which
                    // interruption earned its place — or which one was driving people to mute
                    // the channel and take the streak warning down with it.
                    putExtra(Companion.EXTRA_SOURCE_SLOT, type)
                }

                // Paired with the open event in MainActivity, this yields a per-slot open
                // rate, which is the only figure that justifies keeping a slot.
                com.orbitara.astrology.data.AnalyticsManager.logNotificationSent(
                    slot = type,
                    aiCopy = false,
                    urgent = copy.urgent,
                )

                val notifId = when (type) {
                    DailyNotificationManager.TYPE_MORNING         -> 8001
                    DailyNotificationManager.TYPE_AFTERNOON_VENUS -> 8002
                    DailyNotificationManager.TYPE_EVENING_MARS    -> 8003
                    DailyNotificationManager.TYPE_NIGHT_JOURNAL   -> 8004
                    DailyNotificationManager.TYPE_MORNING_TAROT   -> 8005
                    DailyNotificationManager.TYPE_COSMIC_WEATHER  -> 8007
                    else                                          -> 8006
                }

                val pendingIntent = PendingIntent.getActivity(
                    context, notifId, openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                // Heads-up channel for transit events and cosmic weather, and for any
                // slot whose copy is time-critical.
                val channelId = if (
                    type == DailyNotificationManager.TYPE_COSMIC_WEATHER ||
                    type != DailyNotificationManager.TYPE_NIGHT_JOURNAL ||
                    copy.urgent
                )
                    DailyNotificationManager.CHANNEL_ID_TRANSIT
                else
                    DailyNotificationManager.CHANNEL_ID

                val notification = NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(copy.title)
                    .setContentText(copy.body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(copy.body))
                    .setPriority(
                        if (channelId == DailyNotificationManager.CHANNEL_ID_TRANSIT)
                            NotificationCompat.PRIORITY_HIGH
                        else
                            NotificationCompat.PRIORITY_DEFAULT
                    )
                    .setAutoCancel(true)
                    .setContentIntent(pendingIntent)
                    .build()

                val notificationManager =
                    context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                notificationManager.notify(notifId, notification)

            } catch (e: Exception) {
                // A throw here would reach the default handler and crash the app from the
                // background, with no screen open to explain it. A missed notification is
                // recoverable; a silent crash costs the install.
                android.util.Log.w("DailyNotificationReceiver", "Slot $type failed: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }
}
