package com.orbitara.astrology

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.core.content.ContextCompat
import com.orbitara.astrology.theme.CosmicPathTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                com.orbitara.astrology.notifications.DailyNotificationManager.scheduleAllNotifications(this)
                com.orbitara.astrology.notifications.CosmicEventNotificationScheduler.scheduleAllEventNotifications(this)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Hand back from the launch theme to the real one, before super.onCreate.
        //
        // The activity is declared with Theme.CosmicPath.Splash so the window opens on a
        // branded launch screen instead of the empty black rectangle it used to show. That
        // theme's windowBackground is the splash drawable, and it stays the window background
        // for the whole session unless it is swapped — so on API 24-30 the mark would sit
        // behind the UI, visible through any translucent surface, for as long as the app ran.
        //
        // On API 31+ the platform does this itself via postSplashScreenTheme, and calling it
        // again here is harmless. Doing it unconditionally is simpler than branching on a
        // version, and one code path cannot drift from the other.
        //
        // Must precede super.onCreate: after it the window has already been created with the
        // old theme and the change has no effect on the background.
        setTheme(R.style.Theme_CosmicPath)

        // A saved-state bundle from an older build can fail to unparcel. That used to be
        // handled by catching the failure and calling super.onCreate a second time, which
        // Android does not support. Instead, deeply inspect the bundle and its inner bundles
        // to detect any BadParcelableException or ClassNotFoundException from older versions
        // before passing to super.onCreate. If unreadable, pass null so the app launches fresh.
        val restorableState = savedInstanceState?.takeIf { bundle ->
            runCatching {
                bundle.classLoader = classLoader
                for (key in bundle.keySet()) {
                    val value = bundle.get(key)
                    if (value is android.os.Bundle) {
                        value.classLoader = classLoader
                        for (innerKey in value.keySet()) {
                            value.get(innerKey)
                        }
                    }
                }
                true
            }.onFailure { e ->
                android.util.Log.e("MainActivity", "Discarding unreadable/incompatible saved state", e)
            }.getOrDefault(false)
        }
        super.onCreate(restorableState)
        enableEdgeToEdge()
        com.orbitara.astrology.data.askSession.onActivityCreated(restorableState != null)

        // Initialize Analytics and Crashlytics
        try {
            com.orbitara.astrology.data.AnalyticsManager.initialize(this)
        } catch (e: Throwable) {
            android.util.Log.e("MainActivity", "AnalyticsManager init failed", e)
        }
        
        // Safe root detection, off the launch path (100% pure Kotlin, zero native .so crashes)
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                if (isRootedPureKotlin()) {
                    android.util.Log.w(
                        "CosmicSecurity",
                        "Rooted device detected. App features may be limited or monitored."
                    )
                    com.orbitara.astrology.data.AnalyticsManager.logCustomAttribute("device_rooted", "true")
                }
            }.onFailure { e ->
                android.util.Log.w("CosmicSecurity", "Root detection check failed: ${e.message}")
            }
        }

        // Initialize FCM Push Notifications
        try {
            com.orbitara.astrology.notifications.FCMManager.initialize(this)
        } catch (e: Throwable) {
            android.util.Log.e("MainActivity", "FCMManager init failed", e)
        }
        
        try {
            com.orbitara.astrology.data.SubscriptionManager.initialize(this)
        } catch (e: Throwable) {
            android.util.Log.e("MainActivity", "SubscriptionManager init failed", e)
        }

        try {
            com.orbitara.astrology.data.StreakManager.initialize(this)
        } catch (e: Throwable) {
            android.util.Log.e("MainActivity", "StreakManager init failed", e)
        }

        // Referrals. Ordered after SubscriptionManager because a reward granted during the
        // install-referrer read is credited through it, and a grant before its wallet has
        // been loaded from disk would be overwritten by the load.
        try {
            com.orbitara.astrology.data.ReferralManager.initialize(this)
        } catch (e: Throwable) {
            android.util.Log.e("MainActivity", "ReferralManager init failed", e)
        }

        // Attribute a notification-driven launch before anything consumes the Intent.
        runCatching { handleNotificationAttribution(intent) }

        // Handle Auto Ask Deep Link from Notifications
        runCatching { handleAutoAskIntent(intent) }

        // Handle an orbitara:// link that cold-started the app.
        runCatching { handleDeepLink(intent) }

        // Initialize Billing Manager.
        if (BuildConfig.REVENUECAT_API_KEY != "NO_API_KEY" && BuildConfig.REVENUECAT_API_KEY.isNotBlank()) {
            try {
                val existing = com.orbitara.astrology.data.SubscriptionManager.billingManager
                val manager = existing
                    ?: com.orbitara.astrology.data.BillingManager(applicationContext).also {
                        com.orbitara.astrology.data.SubscriptionManager.billingManager = it
                }
                manager.attachActivity(this)
            } catch (e: Throwable) {
                android.util.Log.e("MainActivity", "BillingManager attach failed", e)
            }
        }
        runCatching { com.orbitara.astrology.data.AuthManager.syncCurrentSession() }
        
        // Schedule Daily Notifications
        runCatching { scheduleDailyNotifications() }

        // Preload and cache daily horoscope readings for all 12 signs in background on startup (today + tomorrow window)
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                com.orbitara.astrology.data.DailyHoroscopeRepository.warmOwnReadingWindow(applicationContext)
            }
        }

        // Every 4th open, the spotlight above the tab bar: one offer chosen for what this
        // reader does not have yet (chart PDF, a compatibility report, packs, Pro, the widget).
        runCatching {
            val subs = com.orbitara.astrology.data.SubscriptionManager
            val prompts = com.orbitara.astrology.widget.WidgetPromptManager
            prompts.recordAppOpen(
                this,
                com.orbitara.astrology.widget.WidgetPromptManager.FunnelState(
                    isPro = subs.isPremiumUser.value,
                    hasNatalChart = subs.hasNatalChartAccess,
                    questionsRemaining = subs.questionsRemaining.intValue,
                    hasWidget = prompts.hasWidgetPlaced(this),
                ),
            )
        }

        // No screen_view is logged here. The Activity hosts every screen in the app, so a
        // view named after it fired once per launch and outranked every real screen in the
        // report — the onboarding steps and the five tabs each log their own, and Firebase
        // collects app_open and session_start on its own.

        setContent {
            CosmicPathTheme {
                // Maintenance, forced update and suspended-account screens from the Control
                // Center sit above the app; with no config they render nothing.
                com.orbitara.astrology.ui.gate.AppGate {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier.fillMaxSize().background(com.orbitara.astrology.theme.OrbitaraTheme.colors.canvas),
                        contentAlignment = androidx.compose.ui.Alignment.TopCenter,
                    ) {
                        androidx.compose.foundation.layout.Box(
                            Modifier.widthIn(max = 600.dp).fillMaxSize()
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        ) { MainNavigation() }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationAttribution(intent)
        handleAutoAskIntent(intent)
        handleDeepLink(intent)
    }

    /**
     * Routes an `orbitara://` link, then clears it off the Intent.
     *
     * Same reason the auto-ask extras are consumed: this Activity is `singleTask` with
     * `alwaysRetainTaskState`, so its launch Intent outlives the instance. A link left in
     * place would re-navigate on every recreation — every rotation the config-changes list
     * does not absorb, and every return from a process the system reclaimed — dragging the
     * user back to a screen they had already left.
     */
    private fun handleDeepLink(intent: android.content.Intent?) {
        // A tap on one of our own Ask notifications sends its question at once. Only a
        // notification this app posted carries the matching token (NotificationSendGate).
        com.orbitara.astrology.notifications.NotificationSendGate.questionFrom(this, intent)?.let { question ->
            com.orbitara.astrology.notifications.NotificationSendGate.consume(intent)
            intent?.data = null
            com.orbitara.astrology.data.SubscriptionManager.autoSubmitQuestion.value = question
            com.orbitara.astrology.data.DeepLinkRouter.pendingTab.value = com.orbitara.astrology.data.DeepLinkTab.Ask
            return
        }
        val uri = intent?.data ?: return
        if (com.orbitara.astrology.data.DeepLinkRouter.handle(this, uri)) {
            intent.data = null
        }
    }

    /**
     * Attribute this launch to the notification slot that caused it, then clear the marker.
     *
     * Paired with `logNotificationSent` in the receiver, this is what turns five daily
     * interruptions into five measurable open rates. Until now there was no notification
     * analytics of any kind, so the app could not tell which slot earned its place — or that
     * the identical afternoon and evening copy was what drove people to mute the channel.
     *
     * Consumed like the auto-ask extra and for the same reason: this Activity is
     * `singleTask`, so its launch Intent outlives the instance and an un-cleared marker would
     * log a fresh open on every recreation, inflating the very number it exists to measure.
     */
    private fun handleNotificationAttribution(intent: android.content.Intent?) {
        val slot = intent?.getStringExtra(
            com.orbitara.astrology.notifications.DailyNotificationReceiver.EXTRA_SOURCE_SLOT
        ) ?: intent?.getStringExtra("source_slot") ?: ""

        val templateId = intent?.getStringExtra("notification_template_id") ?: "unknown"
        val category = intent?.getStringExtra("notification_category") ?: "unknown"
        // A campaign the system tray displayed itself (a push with a notification block while
        // the app was in the background) arrives with its data keys as plain extras instead.
        val trayCampaign = intent?.getStringExtra("type") ==
            com.orbitara.astrology.notifications.MyFirebaseMessagingService.TYPE_CAMPAIGN
        val campaignId = (
            intent?.getStringExtra(
                com.orbitara.astrology.notifications.MyFirebaseMessagingService.EXTRA_CAMPAIGN_ID
            ) ?: if (trayCampaign) {
                intent?.getStringExtra("campaignId") ?: intent?.getStringExtra("campaign_id")
            } else {
                null
            }
        )?.trim()?.takeIf { it.isNotEmpty() }?.take(80)
        if (trayCampaign && intent?.data == null) {
            val link = com.orbitara.astrology.notifications.MyFirebaseMessagingService.campaignDeepLink(
                intent?.getStringExtra("deepLink") ?: intent?.getStringExtra("deep_link")
            )
            runCatching { intent?.data = android.net.Uri.parse(link) }
        }

        if (slot.isNotBlank() || templateId != "unknown") {
            com.orbitara.astrology.notifications.NotificationFrequencyController.recordNotificationOpened(this)
            com.orbitara.astrology.notifications.NotificationAnalytics.logOpened(templateId, category, slot)
            com.orbitara.astrology.notifications.DailyLoop.onOpened(this, templateId)
            if (slot.isNotBlank() || campaignId != null) {
                com.orbitara.astrology.data.AnalyticsManager.logNotificationOpened(slot, campaignId)
            }
        } else if (campaignId != null) {
            com.orbitara.astrology.data.AnalyticsManager.logNotificationOpened("", campaignId)
        }

        intent?.removeExtra(
            com.orbitara.astrology.notifications.DailyNotificationReceiver.EXTRA_SOURCE_SLOT
        )
        intent?.removeExtra("source_slot")
        intent?.removeExtra("notification_template_id")
        intent?.removeExtra("notification_category")
        intent?.removeExtra(
            com.orbitara.astrology.notifications.MyFirebaseMessagingService.EXTRA_CAMPAIGN_ID
        )
        if (trayCampaign) {
            intent?.removeExtra("type")
            intent?.removeExtra("campaignId")
            intent?.removeExtra("campaign_id")
        }
    }

    private fun handleAutoAskIntent(intent: android.content.Intent?) {
        val question = intent?.getStringExtra("extra_auto_ask_question")
            ?: intent?.getStringExtra("auto_ask_question")
            ?: intent?.extras?.getString("auto_ask_question")
            ?: intent?.extras?.getString("question")

        if (!question.isNullOrBlank()) {
            com.orbitara.astrology.data.SubscriptionManager.autoCategory.value = "Astrology"
            com.orbitara.astrology.data.SubscriptionManager.autoSubmitQuestion.value = question

            // Consume it. The launch Intent outlives the Activity instance, so leaving the
            // extra in place makes every recreation — including the one after the process
            // is reclaimed behind the camera — replay a notification the user already acted
            // on, yanking them into Ask mid-task.
            intent?.removeExtra("extra_auto_ask_question")
            intent?.removeExtra("auto_ask_question")
            intent?.removeExtra("question")
        }
    }
    
    override fun onStop() {
        super.onStop()
        // Leaving the app: the notification ask may show again on the next open.
        if (!isChangingConfigurations) com.orbitara.astrology.ui.home.today.NotificationAsk.shownThisVisit = false
    }

    override fun onResume() {
        super.onResume()
        com.orbitara.astrology.notifications.NotificationEligibilityEngine.isAppInForeground = true
        // The daily loop learns when this person opens the app, keeps today planned, and
        // clears reminders that this visit has answered.
        com.orbitara.astrology.notifications.NotificationSignals.recordAppOpen(this)
        com.orbitara.astrology.notifications.DailyLoop.clearAnswered(this)
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                com.orbitara.astrology.notifications.DailyLoop.ensurePlanned(this@MainActivity)
                // Widgets are drawn from local data; bring them up to date with the app.
                com.orbitara.astrology.widget.OrbitaraWidgets.refreshAll(this@MainActivity)
                kotlinx.coroutines.withTimeoutOrNull(10_000) {
                    com.orbitara.astrology.notifications.DailyLoop.enrich(this@MainActivity)
                }
            }
        }
        // Re-evaluate streak and daily resets whenever app is brought to foreground (e.g. after midnight)
        com.orbitara.astrology.data.StreakManager.initialize(this)
        com.orbitara.astrology.data.SubscriptionManager.checkAndCreditDailyFreeQuestion(this)
        // Settle referrals again in case the user signed in since launch — the account
        // usually arrives partway through onboarding, long after onCreate ran. The call is
        // a no-op once the current account has been settled for.
        com.orbitara.astrology.data.ReferralManager.initialize(this)
        // Make sure billing flows launch from the Activity that is actually on screen.
        com.orbitara.astrology.data.SubscriptionManager.billingManager?.attachActivity(this)

        // Re-verify what this account is entitled to, every time the app comes forward.
        //
        // Entitlement was previously reconciled once per process, in BillingManager's init, plus
        // on purchase and restore. That misses the case where the transaction finishes *while the
        // app is in the background* — Play does this whenever the user is sent out to authenticate
        // a card or fix a payment method — so they returned to the paywall for something they had
        // already bought, with no way forward but Restore. It also let a lapsed or refunded
        // subscription keep working for as long as the process happened to live.
        //
        // See BillingManager.refreshEntitlements for why this is cheap enough to do on every
        // resume.
        com.orbitara.astrology.data.SubscriptionManager.billingManager?.refreshEntitlements()
    }

    override fun onPause() {
        super.onPause()
        com.orbitara.astrology.notifications.NotificationEligibilityEngine.isAppInForeground = false
    }

    override fun onDestroy() {
        super.onDestroy()
        // Release only this Activity; the manager itself outlives it.
        com.orbitara.astrology.data.SubscriptionManager.billingManager?.detachActivity(this)
    }

    private fun scheduleDailyNotifications() {
        // We no longer aggressively ask for POST_NOTIFICATIONS on cold start.
        // It should be requested contextually (e.g., from Profile settings or onboarding).
        com.orbitara.astrology.notifications.DailyNotificationManager.scheduleAllNotifications(this)
        com.orbitara.astrology.notifications.CosmicEventNotificationScheduler.scheduleAllEventNotifications(this)
    }

    private fun isRootedPureKotlin(): Boolean {
        val paths = arrayOf(
            "/system/app/Superuser.apk",
            "/sbin/su",
            "/system/bin/su",
            "/system/xbin/su",
            "/data/local/xbin/su",
            "/data/local/bin/su",
            "/system/sd/xbin/su",
            "/system/bin/failsafe/su",
            "/data/local/su"
        )
        for (path in paths) {
            try {
                if (java.io.File(path).exists()) return true
            } catch (_: Throwable) {}
        }
        val buildTags = android.os.Build.TAGS
        return buildTags != null && buildTags.contains("test-keys")
    }
}
