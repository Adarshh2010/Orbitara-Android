package com.orbitara.astrology

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.core.content.ContextCompat
import com.orbitara.astrology.theme.CosmicPathTheme

import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.ExperimentalFoundationApi

class MainActivity : ComponentActivity() {
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                com.orbitara.astrology.notifications.DailyNotificationManager.scheduleAllNotifications(this)
            }
        }

    /** Request notification access only after the user chooses it in Profile settings. */
    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            com.orbitara.astrology.notifications.DailyNotificationManager
                .scheduleAllNotifications(this)
            return
        }
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    @OptIn(ExperimentalFoundationApi::class)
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

        super.onCreate(savedInstanceState)

        // Initialize Analytics and Crashlytics
        com.orbitara.astrology.data.AnalyticsManager.initialize(this)
        
        // Root detection, off the launch path.
        //
        // `RootBeer.isRooted` stats a list of filesystem paths, queries PackageManager for known
        // root packages and shells out looking for `su` and build props. That is disk and binder
        // work, and it was running synchronously before `setContent` — so every cold start paid
        // for it before the first frame could be drawn.
        //
        // Nothing needs the answer synchronously: its only effect is a Crashlytics attribute
        // that explains failure modes stock devices do not produce, and an attribute attached a
        // few hundred milliseconds later is attached to the same session.
        lifecycleScope.launch(Dispatchers.IO) {
            if (com.scottyab.rootbeer.RootBeer(this@MainActivity).isRooted) {
                android.util.Log.w(
                    "CosmicSecurity",
                    "Rooted device detected. App features may be limited or monitored."
                )
                // A Crashlytics key, not a screen view. It belongs on the crash record it
                // helps explain, and a security flag filed as a screen inflates the screen
                // report that exists to rank actual screens.
                com.orbitara.astrology.data.AnalyticsManager.logCustomAttribute("device_rooted", "true")
            }
        }

        // Initialize FCM Push Notifications
        com.orbitara.astrology.notifications.FCMManager.initialize(this)
        
        com.orbitara.astrology.data.SubscriptionManager.initialize(this)
        com.orbitara.astrology.data.StreakManager.initialize(this)

        // Stable referral lifecycle boundary. Rewards remain disabled until grants are
        // server-authoritative; see ReferralManager.
        com.orbitara.astrology.data.ReferralManager.initialize(this)


        // Attribute a notification-driven launch before anything consumes the Intent.
        handleNotificationAttribution(intent)

        // Handle Auto Ask Deep Link from Notifications
        handleAutoAskIntent(intent)

        // Handle an orbitara:// link that cold-started the app.
        handleDeepLink(intent)

        // Initialize Billing Manager.
        // The manager is a process-lifetime singleton, so it is constructed with the
        // application context and given the Activity separately via attachActivity —
        // holding the Activity inside it would leak it and go stale on recreation.
        if (BuildConfig.REVENUECAT_API_KEY != "NO_API_KEY" && BuildConfig.REVENUECAT_API_KEY.isNotBlank()) {
            val existing = com.orbitara.astrology.data.SubscriptionManager.billingManager
            val manager = existing
                ?: com.orbitara.astrology.data.BillingManager(applicationContext).also {
                    com.orbitara.astrology.data.SubscriptionManager.billingManager = it
            }
            manager.attachActivity(this)
        }
        com.orbitara.astrology.data.AuthManager.syncCurrentSession()
        
        // Schedule Daily Notifications
        scheduleDailyNotifications()

        // No screen_view is logged here. The Activity hosts every screen in the app, so a
        // view named after it fired once per launch and outranked every real screen in the
        // report — the onboarding steps and the five tabs each log their own, and Firebase
        // collects app_open and session_start on its own.

        setContent {
            CompositionLocalProvider(
                LocalOverscrollFactory provides null
            ) {
                CosmicPathTheme {
                    // Bridges the system splash into the first screen instead of hard-cutting
                    // to it. Costs nothing at launch — the real content is composed from frame
                    // one and only its opacity animates — and plays once per process, so
                    // returning from the camera or a billing sheet does not replay it. See
                    // LaunchReveal.
                    com.orbitara.astrology.ui.components.LaunchReveal {
                        MainNavigation()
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
        ) ?: return
        if (slot.isBlank()) return

        com.orbitara.astrology.data.AnalyticsManager.logNotificationOpened(slot)
        intent.removeExtra(
            com.orbitara.astrology.notifications.DailyNotificationReceiver.EXTRA_SOURCE_SLOT
        )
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
    
    override fun onResume() {
        super.onResume()
        // Re-evaluate streak and daily resets whenever app is brought to foreground (e.g. after midnight)
        com.orbitara.astrology.data.StreakManager.initialize(this)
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

    override fun onDestroy() {
        super.onDestroy()
        // Release only this Activity; the manager itself outlives it.
        com.orbitara.astrology.data.SubscriptionManager.billingManager?.detachActivity(this)
    }

    private fun scheduleDailyNotifications() {
        // We no longer aggressively ask for POST_NOTIFICATIONS on cold start.
        // It should be requested contextually (e.g., from Profile settings or onboarding).
        com.orbitara.astrology.notifications.DailyNotificationManager.scheduleAllNotifications(this)
    }
}
