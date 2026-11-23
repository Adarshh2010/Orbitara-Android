package com.orbitara.astrology.utils

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.util.Log
import com.google.android.play.core.review.ReviewInfo
import com.google.android.play.core.review.ReviewManagerFactory
import com.orbitara.astrology.data.AnalyticsManager

/**
 * Asks for a Play Store review, at a moment the user is likely to give a good one.
 *
 * Store rating is the cheapest acquisition channel this app has: it feeds the ranking that
 * decides whether an organic search for "kundli" surfaces Orbitara or something else. The
 * only lever on it is *when* the ask happens. A prompt on app open interrupts somebody who
 * came to do something and catches them with no opinion yet, which is how apps collect
 * three-star ratings. A prompt the moment a user claims a streak reward catches them having
 * just been given something, on a screen they opened voluntarily, on the strength of a habit
 * they kept for a week.
 *
 * ### Why the guards are stricter than Play's
 *
 * Play enforces its own quota and — importantly — never tells the app whether the dialog
 * appeared or whether a review was left. So the app cannot retry intelligently: every ask is
 * fired blind. That makes each one worth spending carefully, and it makes an unguarded call
 * site indistinguishable from an app that nags. The budget (Nov 2026, the same numbers as the
 * shared EngagementPolicy that iOS uses): at most once per app version, [MIN_DAYS_BETWEEN] days
 * apart, never in the first [FIRST_OPEN_GRACE_MS] after install (so never as the app first
 * opens, while the onboarding reveal minutes later still can), and never within
 * [SETBACK_QUIET_MS] of an error or a paywall the reader closed ([noteSetback]).
 *
 * Nothing here is conditional on what the user might say. Play's policy forbids filtering the
 * ask by sentiment — asking only the users who would rate well is a ban risk, not a growth
 * tactic — so the trigger is "reached a milestone", which is a fact about engagement rather
 * than a screened opinion.
 */
object ReviewPrompter {

    private const val TAG = "ReviewPrompter"

    private const val PREFS_NAME = "orbitara_review_prefs"

    /** When the last ask was fired, whether or not Play chose to show anything. */
    private const val KEY_LAST_ASKED = "last_asked_at"

    /** Asks spent so far, for the record. */
    private const val KEY_ASK_COUNT = "ask_count"

    /** The app version the last ask was spent on: one ask per version. */
    private const val KEY_VERSION = "asked_version"

    /** Never as the app first opens. The onboarding chart reveal comes a few minutes in. */
    internal const val FIRST_OPEN_GRACE_MS = 120000L

    /** A month, so two quick releases do not mean two asks in a week. */
    internal const val MIN_DAYS_BETWEEN = 30L

    /** After an error or a closed paywall, no ask for half an hour. */
    internal const val SETBACK_QUIET_MS = 1800000L

    private const val MILLIS_PER_DAY = 24 * 60 * 60 * 1000L

    /** When the last error or closed paywall happened, in this process. */
    @Volatile
    private var setbackAt = 0L

    /**
     * Something went wrong for the reader (an error they saw, a paywall they closed): no review
     * prompt for [SETBACK_QUIET_MS]. In memory only; a fresh launch is a fresh mood.
     */
    fun noteSetback() {
        setbackAt = System.currentTimeMillis()
    }

    /**
     * Whether an ask may be spent now. Pure, so the rules are unit-tested and match the shared
     * EngagementPolicy (iOS) number for number.
     */
    internal fun allowed(now: Long, installedAt: Long, lastAsked: Long, askedVersion: String, version: String, setback: Long): Boolean {
        if (installedAt > 0L && now - installedAt < FIRST_OPEN_GRACE_MS) return false
        if (setback > 0L && setback <= now && now - setback < SETBACK_QUIET_MS) return false
        if (version.isNotBlank() && askedVersion == version) return false
        if (lastAsked > now) return false
        if (lastAsked != 0L && now - lastAsked < MIN_DAYS_BETWEEN * MILLIS_PER_DAY) return false
        return true
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Fires the Play review flow if the budget allows it.
     *
     * Safe to call from any positive moment and safe to call often — everything that would
     * make this a bad idea is checked here rather than at the call site, so a new trigger
     * cannot accidentally turn into a nag. Silent by design: it never shows an error, never
     * blocks, and never reports back, because a review prompt that did not appear is not
     * something the user needs to hear about.
     *
     * @param trigger the moment that earned the ask, e.g. `streak_milestone_15`. Recorded so
     *   triggers can be compared against Play Console rating volume later.
     */
    fun requestReview(context: Context, trigger: String) {
        val activity = context.findActivity() ?: return
        val store = prefs(activity)
        val now = System.currentTimeMillis()

        // Read from the package rather than a first-run stamp of our own. A stamp would have
        // to be written by the first call, which is also the first ask — so the earliest
        // genuine opportunity would be spent establishing the clock instead of using it.
        val installedAt = installTime(activity)
        val version = versionName(activity)
        val lastAsked = store.getLong(KEY_LAST_ASKED, 0L)
        // A clock moved backwards leaves `now - lastAsked` negative, which would otherwise
        // read as "asked in the future" and block the prompt for good. Re-based instead.
        if (lastAsked > now) {
            store.edit().putLong(KEY_LAST_ASKED, now).apply()
            return
        }
        if (!allowed(now, installedAt, lastAsked, store.getString(KEY_VERSION, "").orEmpty(), version, setbackAt)) return

        // Spent before the flow is launched, not after. Play's callbacks are unreliable to
        // budget against — the success path fires whether or not a dialog was shown, and a
        // failure that left the dialog on screen would otherwise refund the ask. Erring
        // towards asking one time fewer is the right direction for this counter.
        store.edit()
            .putInt(KEY_ASK_COUNT, store.getInt(KEY_ASK_COUNT, 0) + 1)
            .putLong(KEY_LAST_ASKED, now)
            .putString(KEY_VERSION, version)
            .apply()

        launchFlow(activity, trigger)
    }

    /**
     * Requests a [ReviewInfo] and launches the dialog.
     *
     * Two round-trips, both on Play's own executor. The `ReviewInfo` is deliberately not
     * cached: it expires, and a stale one fails the launch — which, because the ask is
     * already spent by the time we get here, would be an ask thrown away.
     */
    private fun launchFlow(activity: Activity, trigger: String) {
        try {
            val manager = ReviewManagerFactory.create(activity)
            manager.requestReviewFlow()
                .addOnCompleteListener { request ->
                    if (!request.isSuccessful) {
                        Log.w(TAG, "Review flow unavailable: ${request.exception?.message}")
                        return@addOnCompleteListener
                    }
                    try {
                        // The request is asynchronous, so by now the user may have closed the
                        // screen; launching into a dead Activity would throw.
                        if (activity.isFinishing || activity.isDestroyed) return@addOnCompleteListener
                        manager.launchReviewFlow(activity, request.result)
                            .addOnCompleteListener {
                                // Play never reveals whether a review was written, so this
                                // records that the ask happened and which moment produced it.
                                // Rating volume in Play Console over the same window is the
                                // other half of that comparison.
                                AnalyticsManager.logFeatureUsed("review_prompt_$trigger")
                            }
                    } catch (e: Exception) {
                        Log.w(TAG, "Review launch failed: ${e.message}")
                    }
                }
        } catch (e: Exception) {
            // A device with no Play Store, or one too old to serve the API. Neither is worth
            // surfacing; the app simply never asks on that device.
            Log.w(TAG, "Review manager unavailable: ${e.message}")
        }
    }

    /** Install time in epoch millis, or 0 when it cannot be read. */
    /**
     * The Play listing, for a reader who chose to rate from Profile. Their own tap, so it is
     * outside the ask budget; the Play app when present, the website otherwise.
     */
    fun openListing(context: Context) {
        val id = context.packageName
        val market = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=$id"))
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        val web = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://play.google.com/store/apps/details?id=$id"))
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(market) }.recoverCatching { context.startActivity(web) }
        AnalyticsManager.logFeatureUsed("rate_from_profile")
    }

    private fun versionName(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    } catch (e: Exception) {
        ""
    }

    private fun installTime(context: Context): Long {
        return try {
            context.packageManager
                .getPackageInfo(context.packageName, 0)
                .firstInstallTime
        } catch (e: Exception) {
            0L
        }
    }

    private fun Context.findActivity(): Activity? {
        var current: Context? = this
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }
}
