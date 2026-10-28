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
 * site indistinguishable from an app that nags. [MAX_ASKS] over the life of the install,
 * [MIN_DAYS_BETWEEN] apart, and never in the first [MIN_DAYS_INSTALLED] days, is the budget.
 * Once it is used up this object is permanently inert.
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

    /** Asks spent so far, against [MAX_ASKS]. */
    private const val KEY_ASK_COUNT = "ask_count"

    /** A user who has just installed has nothing to review yet. */
    private const val MIN_DAYS_INSTALLED = 1L

    /** Two months. Long enough that a second ask reads as a fresh occasion, not a nag. */
    private const val MIN_DAYS_BETWEEN = 60L

    /** Lifetime budget. Three asks, two months apart, spans most of a year. */
    private const val MAX_ASKS = 3

    private const val MILLIS_PER_DAY = 24 * 60 * 60 * 1000L

    /** Set once the budget is spent, so a repeat call costs nothing at all. */
    @Volatile
    private var exhausted = false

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
        if (exhausted) return

        val activity = context.findActivity() ?: return
        val store = prefs(activity)
        val now = System.currentTimeMillis()

        // Read from the package rather than a first-run stamp of our own. A stamp would have
        // to be written by the first call, which is also the first ask — so the earliest
        // genuine opportunity would be spent establishing the clock instead of using it.
        // firstInstallTime is already there, costs a binder call on a path that runs a
        // handful of times per install, and is not resettable by clearing this prefs file.
        val installedAt = installTime(activity)
        if (installedAt > 0L && now - installedAt < MIN_DAYS_INSTALLED * MILLIS_PER_DAY) return

        val askCount = store.getInt(KEY_ASK_COUNT, 0)
        if (askCount >= MAX_ASKS) {
            exhausted = true
            return
        }

        val lastAsked = store.getLong(KEY_LAST_ASKED, 0L)
        // A clock moved backwards leaves `now - lastAsked` negative, which would otherwise
        // read as "asked in the future" and block the prompt for good. Re-based instead.
        if (lastAsked > now) {
            store.edit().putLong(KEY_LAST_ASKED, now).apply()
            return
        }
        if (lastAsked != 0L && now - lastAsked < MIN_DAYS_BETWEEN * MILLIS_PER_DAY) return

        // Spent before the flow is launched, not after. Play's callbacks are unreliable to
        // budget against — the success path fires whether or not a dialog was shown, and a
        // failure that left the dialog on screen would otherwise refund the ask. Erring
        // towards asking one time fewer is the right direction for this counter.
        store.edit()
            .putInt(KEY_ASK_COUNT, askCount + 1)
            .putLong(KEY_LAST_ASKED, now)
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
