package com.orbitara.astrology.data

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.ktx.analytics
import com.google.firebase.analytics.ktx.logEvent
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.ktx.Firebase

/**
 * Analytics and crash reporting manager
 */
object AnalyticsManager {
    
    private lateinit var analytics: FirebaseAnalytics
    private lateinit var crashlytics: FirebaseCrashlytics
    private var isInitialized = false
    
    fun initialize(context: Context) {
        if (!isInitialized) {
            analytics = Firebase.analytics
            crashlytics = FirebaseCrashlytics.getInstance()
            isInitialized = true
        }
    }
    
    // ============================================
    // Screen Events
    // ============================================
    
    fun logScreenView(screenName: String, screenClass: String? = null) {
        if (!isInitialized) return
        analytics.logEvent(FirebaseAnalytics.Event.SCREEN_VIEW) {
            param(FirebaseAnalytics.Param.SCREEN_NAME, screenName)
            screenClass?.let { param(FirebaseAnalytics.Param.SCREEN_CLASS, it) }
        }
    }

    fun logCustomEvent(eventName: String, params: Map<String, Any> = emptyMap()) {
        if (!isInitialized) return
        analytics.logEvent(eventName) {
            params.forEach { (key, value) ->
                when (value) {
                    is String -> param(key, value)
                    is Long -> param(key, value)
                    is Double -> param(key, value)
                    is Int -> param(key, value.toLong())
                    is Boolean -> param(key, if (value) "true" else "false")
                    else -> param(key, value.toString())
                }
            }
        }
    }

    enum class ReadingKind(val id: String) { Ask("ask"), Chart("chart"), Match("match") }

    fun logReadingStarted(kind: ReadingKind) {
        OpsTelemetry.track("reading_started", mapOf("reading_kind" to kind.id))
        logCustomEvent("reading_started", mapOf("reading_kind" to kind.id))
    }
    fun logReadingCompleted(kind: ReadingKind) {
        OpsTelemetry.track("reading_completed", mapOf("reading_kind" to kind.id))
        logCustomEvent("reading_completed", mapOf("reading_kind" to kind.id))
    }
    fun logReadingFeedback(kind: ReadingKind, helpful: Boolean) {
        OpsTelemetry.track("reading_feedback", mapOf("reading_kind" to kind.id, "helpful" to helpful))
        logCustomEvent("reading_feedback", mapOf("reading_kind" to kind.id, "helpful" to helpful))
    }
    
    // ============================================
    // User Events
    // ============================================
    
    fun logSignUp(method: String) {
        OpsTelemetry.signup()
        if (!isInitialized) return
        analytics.logEvent(FirebaseAnalytics.Event.SIGN_UP) {
            param(FirebaseAnalytics.Param.METHOD, method)
        }
    }
    
    fun logLogin(method: String) {
        if (!isInitialized) return
        analytics.logEvent(FirebaseAnalytics.Event.LOGIN) {
            param(FirebaseAnalytics.Param.METHOD, method)
        }
    }
    
    fun setUserProperties(zodiacSign: String?, isPremium: Boolean) {
        if (!isInitialized) return
        zodiacSign?.let { analytics.setUserProperty("zodiac_sign", it) }
        analytics.setUserProperty("is_premium", if (isPremium) "true" else "false")
    }
    
    // ============================================
    // Oracle/AI Events
    // ============================================
    
    fun logQuestionAsked(category: String, questionLength: Int) {
        OpsTelemetry.ask()
        if (!isInitialized) return
        analytics.logEvent("question_asked") {
            param("category", category)
            param("question_length", questionLength.toLong())
        }
    }
    
    fun logAnswerReceived(category: String, responseTime: Long) {
        OpsTelemetry.firstInsight()
        if (!isInitialized) return
        analytics.logEvent("answer_received") {
            param("category", category)
            param("response_time_ms", responseTime)
        }
    }
    
    fun logQuickQuestionTapped(question: String) {
        if (!isInitialized) return
        analytics.logEvent("quick_question_tapped") {
            param("question_length", question.length.toLong())
        }
    }
    
    // ============================================
    // Horoscope Events
    // ============================================
    
    fun logHoroscopeViewed(zodiacSign: String) {
        OpsTelemetry.featureUsed("daily_card")
        if (!isInitialized) return
        analytics.logEvent("horoscope_viewed") {
            param("zodiac_sign", zodiacSign)
        }
    }
    
    fun logHoroscopeRevealed(zodiacSign: String) {
        if (!isInitialized) return
        analytics.logEvent("horoscope_revealed") {
            param("zodiac_sign", zodiacSign)
        }
    }
    
    // ============================================
    // Compatibility Events
    // ============================================
    
    fun logCompatibilityCheck(userSign: String, partnerSign: String, score: Int) {
        OpsTelemetry.featureUsed("compatibility")
        if (!isInitialized) return
        analytics.logEvent("compatibility_checked") {
            param("user_sign", userSign)
            param("partner_sign", partnerSign)
            param("score", score.toLong())
        }
    }
    
    // ============================================
    // Journal Events
    // ============================================
    
    fun logJournalEntry(mood: String) {
        OpsTelemetry.featureUsed("journal")
        if (!isInitialized) return
        analytics.logEvent("journal_entry_created") {
            param("mood", mood)
        }
    }
    
    fun logJournalViewed() {
        if (!isInitialized) return
        analytics.logEvent("journal_viewed") {}
    }
    
    // ============================================
    // Streak Events
    // ============================================
    
    fun logStreakMilestone(days: Int) {
        if (!isInitialized) return
        analytics.logEvent("streak_milestone") {
            param("days", days.toLong())
        }
    }
    
    fun logStreakBroken(lastStreak: Int) {
        if (!isInitialized) return
        analytics.logEvent("streak_broken") {
            param("last_streak", lastStreak.toLong())
        }
    }
    
    // ============================================
    // Subscription Events
    // ============================================
    
    /**
     * Checkout opened. [price] is the store's own amount for this user's region and
     * [currency] its ISO code — both read off the resolved RevenueCat package, never
     * assumed.
     *
     * Firebase only counts `value` as revenue when a `currency` accompanies it, so the two
     * are emitted as a pair or not at all. This previously hardcoded "USD", which would
     * have booked a ₹399 subscription as $399 — reported revenue inflated roughly 85x on
     * every Indian purchase, in the market the regional pricing was built for.
     */
    fun logPurchaseInitiated(itemId: String, price: Double? = null, currency: String? = null) {
        OpsTelemetry.checkoutStarted(itemId)
        if (!isInitialized) return
        analytics.logEvent(FirebaseAnalytics.Event.BEGIN_CHECKOUT) {
            param(FirebaseAnalytics.Param.ITEM_ID, itemId)
            if (price != null && currency != null) {
                param(FirebaseAnalytics.Param.VALUE, price)
                param(FirebaseAnalytics.Param.CURRENCY, currency)
            }
        }
    }

    /** Purchase confirmed. [currency] carries no default, for the reason given above. */
    fun logPurchaseCompleted(itemId: String, price: Double, currency: String) {
        OpsTelemetry.purchase(itemId)
        if (!isInitialized) return
        analytics.logEvent(FirebaseAnalytics.Event.PURCHASE) {
            param(FirebaseAnalytics.Param.ITEM_ID, itemId)
            param(FirebaseAnalytics.Param.VALUE, price)
            param(FirebaseAnalytics.Param.CURRENCY, currency)
        }
    }

    /** Credit-pack purchase. Reports pack size, which the generic PURCHASE event omits. */
    fun logTokenPurchase(amount: Int, price: Double, currency: String) {
        if (!isInitialized) return
        analytics.logEvent("token_purchase") {
            param("token_amount", amount.toLong())
            param("price", price)
            param("currency", currency)
        }
    }
    
    fun logInsufficientTokens(required: Int, available: Int) {
        if (!isInitialized) return
        analytics.logEvent("insufficient_tokens") {
            param("required", required.toLong())
            param("available", available.toLong())
        }
    }
    
    // ============================================
    // Engagement Events
    // ============================================
    
    fun logFeatureUsed(featureName: String) {
        OpsTelemetry.featureUsed(featureName)
        if (!isInitialized) return
        analytics.logEvent("feature_used") {
            param("feature_name", featureName)
        }
    }
    
    fun logShare(contentType: String, itemId: String) {
        if (!isInitialized) return
        analytics.logEvent(FirebaseAnalytics.Event.SHARE) {
            param(FirebaseAnalytics.Param.CONTENT_TYPE, contentType)
            param(FirebaseAnalytics.Param.ITEM_ID, itemId)
        }
    }
    
    fun logSearch(searchTerm: String) {
        if (!isInitialized) return
        analytics.logEvent(FirebaseAnalytics.Event.SEARCH) {
            // Search text can reveal health, relationship, or financial concerns. Retain the
            // usefulness metric without exporting the user's words.
            param("query_length", searchTerm.length.toLong())
        }
    }
    
    // ============================================
    // Error & Crash Reporting
    // ============================================
    
    fun logError(message: String, context: String? = null) {
        if (!isInitialized) return
        analytics.logEvent("app_error") {
            param("error_message", message)
            context?.let { param("error_context", it) }
        }
    }
    
    fun recordException(exception: Exception, context: String? = null) {
        if (!isInitialized) return
        crashlytics.recordException(exception)
        context?.let { crashlytics.log("Context: $it") }
    }
    
    fun setUserId(userId: String) {
        if (!isInitialized) return
        analytics.setUserId(userId)
        crashlytics.setUserId(userId)
    }

    fun clearUserId() {
        if (!isInitialized) return
        analytics.setUserId(null)
        crashlytics.setUserId("")
    }
    
    fun logCustomAttribute(key: String, value: String) {
        if (!isInitialized) return
        crashlytics.setCustomKey(key, value)
    }
    
    fun logBreadcrumb(message: String) {
        if (!isInitialized) return
        crashlytics.log(message)
    }
    
    // ============================================
    // API Performance
    // ============================================
    
    fun logApiCall(endpoint: String, duration: Long, success: Boolean) {
        if (!isInitialized) return
        analytics.logEvent("api_call") {
            param("endpoint", endpoint)
            param("duration_ms", duration)
            param("success", if (success) 1L else 0L)
        }
    }
    
    fun logBackendCall(endpoint: String, duration: Long, statusCode: Int) {
        if (!isInitialized) return
        analytics.logEvent("backend_api_call") {
            param("endpoint", endpoint)
            param("duration_ms", duration)
            param("status_code", statusCode.toLong())
        }
    }

    // ============================================
    // Funnel instrumentation
    //
    // Everything below closes a gap that made a decision *unanswerable*, not merely
    // uncounted — the distinction that matters. A missing `purchase` event would be an
    // omission recoverable from store reports. A missing paywall *dismissal* event means
    // conversion rate has no denominator, and no later analysis recovers it.
    //
    // Before these existed the app could see people arrive at a paywall and see the ones who
    // bought. It could not see: who left and from which plan, whether the CTA was even
    // tappable, whether the store declined them, which of five daily notifications earned its
    // interruption, where in a fourteen-step onboarding people gave up, or — worst for content
    // quality — how often a reader was served a static fallback instead of a real reading.
    // ============================================

    /** Which paid surface an event belongs to, so the three paywalls stay separable. */
    enum class PaywallSurface(val id: String) {
        Subscription("subscription"),
        NatalChart("natal_chart"),
        CompatibilityReport("compatibility_report"),
        YearForecast("year_forecast_2027"),
        CreditPack("credit_pack"),
        PartnerChange("partner_change"),

        // Deliberately no `Tarot` entry. Tarot sells the subscription — same product, same
        // packages, same BillingManager path, which tags its purchase events as `subscription`.
        // A separate surface here would put the impression and the purchase on different
        // dimensions and break the join. Tarot is distinguished by the `trigger` parameter, which
        // is exactly what that parameter is for.
    }

    /**
     * A paywall was shown.
     *
     * The numerator's denominator, and the one event this funnel was missing. Impressions
     * were previously inferred from [logScreenView] with a hand-built name per surface
     * (`"Paywall_Subscription_AskLimit"`, `"Paywall_ExtraReport"`, …), which meant the
     * impression and the dismissal were recorded under two different schemas: `surface` and
     * `trigger` as separate dimensions on the way out, concatenated into one opaque string
     * on the way in. Conversion could not be computed without string-parsing screen names in
     * the analysis layer, and any new trigger silently created a new unjoined name.
     *
     * Emitted with the same [PaywallSurface] and `trigger` values as
     * [logPaywallDismissed], [logPaywallPlanSelected] and [logPaywallCtaTapped], so the four
     * events join on the two dimensions that matter without any post-processing.
     *
     * [isEntitled] separates a genuine sell from a paywall shown to somebody who already
     * paid — which happens on the compatibility surface, where a subscriber who has spent
     * their allowance is being offered a different product to a free user. Averaging those
     * two populations into one conversion rate makes both numbers meaningless.
     */
    fun logPaywallViewed(
        surface: PaywallSurface,
        trigger: String,
        isEntitled: Boolean = false,
    ) {
        OpsTelemetry.paywallViewed(surface.id)
        if (!isInitialized) return
        analytics.logEvent("paywall_viewed") {
            param("surface", surface.id)
            param("trigger", trigger)
            param("is_entitled", if (isEntitled) 1L else 0L)
        }
    }

    /**
     * A purchase completed and the entitlement was confirmed live before the success
     * screen was shown.
     *
     * Distinct from [logPurchaseCompleted], which fires on the store callback. The gap
     * between the two is the failure this app has actually been hitting: a receipt that
     * Play accepted while the entitlement never activated. `purchase` counts money;
     * this counts money that turned into access. A divergence between the two is the
     * signal that entitlement configuration is broken, and it is invisible if only one
     * of them exists.
     */
    fun logUnlockConfirmed(surface: PaywallSurface, plan: String) {
        if (!isInitialized) return
        analytics.logEvent("unlock_confirmed") {
            param("surface", surface.id)
            param("plan", plan)
        }
    }

    /**
     * A paywall was closed without a purchase.
     *
     * The denominator. [trigger] carries the PaywallContext so the conversion rate of a
     * FeatureGate for Vastu can be told apart from the one for running out of credits — which
     * is the comparison that decides which gate is worth keeping.
     *
     * [selectedPlan] records what they were looking at when they left. A dismissal from the
     * annual card and one from the monthly card mean different things about price resistance.
     */
    fun logPaywallDismissed(
        surface: PaywallSurface,
        trigger: String,
        selectedPlan: String? = null,
        secondsOnScreen: Long? = null,
    ) {
        if (!isInitialized) return
        analytics.logEvent("paywall_dismissed") {
            param("surface", surface.id)
            param("trigger", trigger)
            selectedPlan?.let { param("selected_plan", it) }
            secondsOnScreen?.let { param("seconds_on_screen", it) }
        }
    }

    /**
     * The plan selector was changed.
     *
     * Annual-versus-monthly *intent* was previously invisible — only completed purchases were
     * observable, so a paywall where everyone inspected monthly and nobody bought looked
     * identical to one nobody engaged with at all.
     */
    fun logPaywallPlanSelected(plan: String, trigger: String) {
        if (!isInitialized) return
        analytics.logEvent("paywall_plan_selected") {
            param("plan", plan)
            param("trigger", trigger)
        }
    }

    /**
     * The purchase CTA was tapped, before anything else can fail.
     *
     * Deliberately separate from `begin_checkout`, which BillingManager fires only *after* the
     * package resolves. A tap that does nothing because offerings have not loaded logged
     * absolutely nothing, so store-availability drop-off — a real and silent revenue leak on
     * slow connections — was unmeasurable. [packageAvailable] is what makes it visible.
     */
    fun logPaywallCtaTapped(
        surface: PaywallSurface,
        plan: String,
        packageAvailable: Boolean,
    ) {
        if (!isInitialized) return
        analytics.logEvent("paywall_cta_tapped") {
            param("surface", surface.id)
            param("plan", plan)
            param("package_available", if (packageAvailable) 1L else 0L)
        }
    }

    /**
     * A purchase attempt ended without a receipt.
     *
     * Every failure branch in BillingManager previously set UI state and emitted nothing, so
     * declined cards, unconfigured products and plain cancellations were indistinguishable
     * from users who never tried. [reason] separates "changed their mind" from "we are
     * broken", which are opposite problems with opposite fixes.
     */
    fun logPurchaseFailed(itemId: String, reason: String) {
        if (!isInitialized) return
        analytics.logEvent("purchase_failed") {
            param("item_id", itemId)
            param("reason", reason)
        }
    }

    /** Restore purchases finished. Unlogged before, in both directions. */
    fun logRestorePurchases(succeeded: Boolean, entitlementsFound: Int) {
        if (!isInitialized) return
        analytics.logEvent("restore_purchases") {
            param("succeeded", if (succeeded) 1L else 0L)
            param("entitlements_found", entitlementsFound.toLong())
        }
    }

    /**
     * A subscription lapsed.
     *
     * `setPremium(false)` ran on every launch for an expired account and emitted nothing, so
     * the only churn signal was a user property silently flipping. Without an event there is
     * no date, no cohort, and no way to build a win-back audience.
     */
    fun logSubscriptionLapsed() {
        if (!isInitialized) return
        analytics.logEvent("subscription_lapsed") {}
    }

    // ── Notifications ─────────────────────────────────────────────────────────

    /** A scheduled notification was delivered. [aiCopy] flags the generated-copy path. */
    fun logNotificationSent(slot: String, aiCopy: Boolean, urgent: Boolean) {
        if (!isInitialized) return
        analytics.logEvent("notification_sent") {
            param("slot", slot)
            param("ai_copy", if (aiCopy) 1L else 0L)
            param("urgent", if (urgent) 1L else 0L)
        }
    }

    /**
     * A notification was opened.
     *
     * With five daily slots and no open-attribution, there was no way to tell which
     * interruption earned its place — or that the identical afternoon and evening copy was
     * what killed the channel. Paired with [logNotificationSent] this gives a per-slot
     * open rate, which is the only number that justifies keeping a slot.
     */
    fun logNotificationOpened(slot: String, campaignId: String? = null) {
        OpsTelemetry.notificationOpened(campaignId, slot.takeIf { it.isNotBlank() })
        if (!isInitialized) return
        analytics.logEvent("notification_opened") {
            param("slot", slot)
        }
    }

    /** A slot was switched on or off in settings. Reveals which slot people mute first. */
    fun logNotificationSlotToggled(slot: String, enabled: Boolean) {
        if (!isInitialized) return
        analytics.logEvent("notification_slot_toggled") {
            param("slot", slot)
            param("enabled", if (enabled) 1L else 0L)
        }
    }

    // ── Onboarding ────────────────────────────────────────────────────────────

    /**
     * An onboarding step was completed.
     *
     * Fourteen screens sat behind nothing but generic `screen_view`, which cannot separate a
     * step that was *reached* from one that was *finished* — and the gap between those two is
     * exactly where a funnel leaks. [stepIndex] is a numeric param so it charts as a funnel
     * rather than as an unordered set of names.
     */
    fun logOnboardingStepCompleted(stepIndex: Int, stepName: String) {
        if (!isInitialized) return
        analytics.logEvent("onboarding_step_completed") {
            param("step_index", stepIndex.toLong())
            param("step_name", stepName)
        }
    }

    /** Onboarding finished and a profile was written. The funnel's terminal event. */
    fun logOnboardingCompleted(resumedFromDraft: Boolean) {
        OpsTelemetry.birthProfile()
        if (!isInitialized) return
        analytics.logEvent("onboarding_completed") {
            param("resumed_from_draft", if (resumedFromDraft) 1L else 0L)
        }
    }

    /**
     * The 0–10 answer a user committed to on the self-rating step.
     *
     * Logged on Continue rather than on every notch, because the slider reports each notch it
     * passes through and a drag from 7 to 2 would otherwise post six events describing a
     * gesture rather than one describing an answer.
     *
     * Worth its own event rather than a param on `onboarding_step_completed`: this is the only
     * self-reported measure the app takes before it has said anything, so it is the natural
     * axis to segment later retention and conversion against — whether people who arrive at 2
     * subscribe at a different rate to people who arrive at 9 is a question the funnel event
     * cannot answer.
     */
    fun logSelfRatingCommitted(score: Int) {
        if (!isInitialized) return
        analytics.logEvent("onboarding_self_rating") {
            param("score", score.toLong())
        }
    }

    // ── Streak ────────────────────────────────────────────────────────────────

    /**
     * A lost streak was bought back.
     *
     * Arguably the most interesting monetization event in the app — a user spending 120
     * credits purely on loss aversion — and it emitted nothing. [wasFree] separates the
     * premium perk from the paid purchase, which are different behaviours entirely.
     */
    fun logStreakRestored(restoredDays: Int, wasFree: Boolean) {
        if (!isInitialized) return
        analytics.logEvent("streak_restored") {
            param("restored_days", restoredDays.toLong())
            param("was_free", if (wasFree) 1L else 0L)
        }
    }

    /**
     * A streak day was kept.
     *
     * `streak_milestone` fires only on days 3/7/15/30/50+ and only when the user taps Claim,
     * so day-level retention was unmeasurable — there was no way to see the shape of the
     * distribution between milestones, which is where nearly everyone actually sits.
     */
    fun logStreakContinued(day: Int) {
        if (!isInitialized) return
        analytics.logEvent("streak_continued") {
            param("day", day.toLong())
        }
    }

    /**
     * A banked freeze absorbed a missed day and the streak survived.
     *
     * The event that tells you whether streak protection is worth its complexity: read
     * against `streak_broken`, it is the share of would-be breaks that were caught. If this
     * fires rarely the freezes are too hard to earn; if `streak_broken` barely moves, they
     * are too easy and the streak has stopped meaning daily.
     */
    fun logStreakFreezeUsed(daysCovered: Int, streakProtected: Int) {
        if (!isInitialized) return
        analytics.logEvent("streak_freeze_used") {
            param("days_covered", daysCovered.toLong())
            param("streak_protected", streakProtected.toLong())
        }
    }

    /** A freeze was earned. Pairs with [logStreakFreezeUsed] to show earn-vs-spend balance. */
    fun logStreakFreezeEarned(atDay: Int, banked: Int) {
        if (!isInitialized) return
        analytics.logEvent("streak_freeze_earned") {
            param("at_day", atDay.toLong())
            param("banked", banked.toLong())
        }
    }

    /**
     * A vacation hold was set.
     *
     * Worth measuring because it is the honest read on whether the streak is motivating or
     * merely stressful: heavy use of holds by long-streak users says the mechanic has become
     * an obligation they are managing rather than a habit they want.
     */
    fun logStreakVacationSet(days: Int, atStreak: Int) {
        if (!isInitialized) return
        analytics.logEvent("streak_vacation_set") {
            param("days", days.toLong())
            param("at_streak", atStreak.toLong())
        }
    }

    // ── Content quality ───────────────────────────────────────────────────────

    /**
     * Static fallback content was served instead of a generated reading.
     *
     * The single most important content-quality signal in the product, and it was never
     * recorded. A rising fallback rate means readers are being handed generic per-sign copy
     * while believing it was calculated for them — invisible from the outside, and the exact
     * failure mode this codebase has already had to remove twice (the fabricated natal chart
     * and the invented palm reading).
     */
    fun logFallbackContentServed(feature: String, reason: String) {
        if (!isInitialized) return
        analytics.logEvent("fallback_content_served") {
            param("feature", feature)
            param("reason", reason)
        }
    }

    /** A metered request was refused by the backend for credits or entitlement. */
    fun logRequestRefused(reason: String, category: String) {
        if (!isInitialized) return
        analytics.logEvent("request_refused") {
            param("reason", reason)
            param("category", category)
        }
    }

    /** A palm scan produced no reading. A Pro-gated failure that was previously silent. */
    fun logPalmScanFailed(reason: String) {
        if (!isInitialized) return
        analytics.logEvent("palm_scan_failed") {
            param("reason", reason)
        }
    }

    // ── Widget ────────────────────────────────────────────────────────────────

    /** Widget placed or removed. The highest-leverage retention surface on Android. */
    fun logWidgetChanged(added: Boolean, activeCount: Int) {
        if (!isInitialized) return
        analytics.logEvent("widget_changed") {
            param("added", if (added) 1L else 0L)
            param("active_count", activeCount.toLong())
        }
    }
}
