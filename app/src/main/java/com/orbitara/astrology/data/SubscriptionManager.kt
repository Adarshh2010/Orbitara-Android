package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.time.LocalDate
import java.time.YearMonth

enum class ProWelcomeAction(val label: String) {
    START_ASKING("Start asking"),
    CONTINUE("Continue"),
    BACK_TO_ASK("Back to Ask"),
    BACK_TO_DRAFT("Back to my draft"),
    BACK_TO_FORECAST("Back to my forecast"),
    BACK_TO_RITUAL("Back to my ritual"),
    BACK_TO_SOUND("Back to Sound"),
    BACK_TO_CHART("Back to my chart"),
    BACK_TO_READING("Back to my reading"),
}

/**
 * Why the paywall appeared. PremiumScreen reads this to personalise its headline and
 * sub-headline so the user sees a message relevant to what they just tried to do —
 * "Keep the conversation going" is more persuasive than a generic "Get Premium."
 */
sealed class PaywallContext {
    /** Default — no specific trigger. */
    object Generic : PaywallContext()

    /** User exhausted credits while chatting. */
    object AskLimit : PaywallContext()

    /** User tapped a locked feature. [feature] is the display name, e.g. "Soul Metrics". */
    data class FeatureGate(val feature: String) : PaywallContext()

    /**
     * User has an active streak and hit a paywall. The streak number appears on the
     * paywall as loss-aversion messaging: "Your 7-day streak is on the line."
     */
    data class StreakRisk(val streakDays: Int) : PaywallContext()

    /**
     * The user reached the paywall from tarot.
     *
     * A distinct context rather than a [FeatureGate] with "Tarot" in it, because tarot is
     * the one gate whose *product* differs from what the surrounding paywall normally
     * describes. A chart paywall talks about birth data and placements; someone who just
     * tried to pull a three-card spread is not there for their ascendant, and answering them
     * with a chart pitch is how a paywall reads as generic. The plan and the price are the
     * same — it is the same subscription — but the hero, the headline and the three benefits
     * are the tarot experience.
     *
     * [spread] names the reading they reached for, so the copy can be about that rather than
     * about tarot in general.
     */
    data class Tarot(val spread: String) : PaywallContext()

    /**
     * The user reached the paywall from compatibility, as a non-subscriber.
     *
     * Separate from the [com.orbitara.astrology.ui.premium.CompatibilityReportPaywall],
     * which sells a single extra report to somebody who already subscribes. This is the
     * subscription paywall, told as a relationship story: the thing being bought is Pro,
     * and the reason being given is the two charts.
     */
    data object Relationship : PaywallContext()

    /**
     * The user opened Pro from a chart blueprint or a locked house interpretation, or at the end
     * of onboarding, where [focus] carries what they said is on their mind (see [ReaderFocus]).
     */
    data class DestinyBlueprint(val house: Int? = null, val focus: String = "") : PaywallContext()
}

object SubscriptionManager {
    private const val PREFS_NAME = "cosmic_subscription_prefs"
    private const val KEY_QUESTIONS_REMAINING = "wallet_tokens"
    private const val KEY_IS_PREMIUM = "is_premium"
    private const val KEY_LAST_GRANTED_PERIOD = "last_granted_period"
    private const val KEY_PREMIUM_USAGE_DATE = "premium_usage_date"
    private const val KEY_PREMIUM_USAGE_COUNT = "premium_usage_count"
    private const val KEY_NATAL_CHART_UNLOCKED = "natal_chart_unlocked"
    private const val KEY_FORECAST_2027_UNLOCKED = "forecast_2027_unlocked"
    private const val KEY_COMPAT_REPORTS_USED = "compat_reports_used"
    private const val KEY_COMPAT_CREDITED_TXNS = "compat_credited_txns"
    private const val KEY_LAST_DAILY_FREE_QUESTION_DATE = "last_daily_free_question_date"

    /**
     * Total reports ever granted to this account, from every source.
     *
     * Separate from [KEY_COMPAT_CREDITED_TXNS] because that set can no longer be the
     * balance. It holds store transaction identifiers, and a report is now also granted by
     * the 30-day streak milestone, which has no transaction to record. While the store was
     * the only source the two were interchangeable and the set's size was used as the
     * count; with a second source, deriving the count that way silently discards every
     * streak-earned report on each cold start.
     *
     * The set keeps the job it is actually good at — replay protection, so a purchase
     * history the store re-delivers on every launch is only credited once — and this
     * integer carries the balance.
     */
    private const val KEY_COMPAT_REPORTS_GRANTED = "compat_reports_granted"
    private const val KEY_DEEP_ANALYSIS = "deep_analysis_enabled"
    // KEY_PRO_WELCOME_BONUS ("pro_welcome_bonus_granted") is deliberately not redefined.
    //
    // It guarded a client-side +500 grant in [activatePremium] that the server immediately
    // overwrote — see the note there. The key may still be set to `true` on existing installs;
    // nothing reads it, and it is harmless. It is called out here so a future reader who finds
    // the orphaned pref in a device dump knows what wrote it and that it is inert.
    /**
     * The free tier's opening balance (150 welcome credits for every new seeker).
     */
    private const val FREE_STARTING_QUESTIONS = 5

    /**
     * Set while the Admin Panel is holding every paid surface open for testing.
     *
     * Persisted because a tester needs the unlock to survive the app being killed and
     * relaunched — an override that evaporates on cold start is no use for testing a
     * feature that only appears after a restart.
     */
    private const val KEY_DEBUG_FORCE_ENTITLEMENTS = "debug_force_entitlements"

    /**
     * Marks a compatibility credit that was granted by the Admin Panel rather than bought.
     *
     * The credited-transaction ledger is the balance (see [creditCompatibilityPurchases]),
     * so a debug grant has to live in that same set to be counted. The prefix keeps the two
     * kinds distinguishable, so revoking test credits cannot delete a real receipt.
     */
    private const val DEBUG_TXN_PREFIX = "debug-grant-"

    /**
     * Ledger namespace used before sign-in, and after sign-out.
     *
     * The three ledgers that decide whether something has *already been paid for or
     * already been spent* are namespaced per account and deliberately survive
     * [resetLocalState]. Wiping them on sign-out was a revenue leak: the server replays
     * the full purchase history on the next sign-in, so a cleared ledger meant every
     * sign-out/sign-in cycle restored spent compatibility reports and re-granted the
     * monthly credit allowance, indefinitely. Namespacing keeps the next account on this
     * device isolated without handing the previous one free value.
     */
    private const val ANON_SCOPE = "anon"
    /**
     * Entitlement identifiers this build accepts as Orbitara Pro, in priority order.
     *
     * Comes from `PREMIUM_ENTITLEMENT_ID` in local.properties, comma-separated, so it can be
     * pointed at whatever the RevenueCat dashboard actually calls the entitlement without a
     * code change. See the KDoc in app/build.gradle.kts for why this is an allow-list.
     */
    val PREMIUM_ENTITLEMENT_IDS: List<String> =
        parseEntitlementIds(com.orbitara.astrology.BuildConfig.PREMIUM_ENTITLEMENT_ID, "pro")

    /** The canonical name, used in diagnostics and error messages. */
    val PREMIUM_ENTITLEMENT_ID: String get() = PREMIUM_ENTITLEMENT_IDS.first()

    /**
     * Split a comma-separated identifier list, falling back to [fallback] when nothing usable
     * is configured. Trims each entry but does not lower-case them: RevenueCat identifiers are
     * case-sensitive, and `Astrocat Pro` is a real dashboard value with both a capital and a space.
     */
    private fun parseEntitlementIds(raw: String?, fallback: String): List<String> {
        val ids = raw.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
        return ids.ifEmpty { listOf(fallback) }
    }

    const val QUESTION_COST = 30



    /**
     * The one-time natal chart unlock — a non-consumable, not a subscription.
     *
     * Configure both IDs in RevenueCat: the product as a one-time purchase, attached to
     * an entitlement named [NATAL_CHART_ENTITLEMENT_ID]. Because the entitlement is
     * non-consumable, RevenueCat reports it as active forever, on every device the user
     * signs into — which is what makes "download the PDF any time, for life" a fact about
     * the receipt rather than a promise held in local storage.
     *
     * The price is not stated here. It lives in RevenueCat, per region, and every surface
     * reads it off the resolved [Package] through [PricingFormatter]. A constant here
     * would be a second source of truth that only a release could correct.
     */
    val NATAL_CHART_ENTITLEMENT_IDS: List<String> = parseEntitlementIds(
        com.orbitara.astrology.BuildConfig.NATAL_CHART_ENTITLEMENT_ID, "natal_chart"
    )

    /** The canonical name, used in diagnostics and error messages. */
    val NATAL_CHART_ENTITLEMENT_ID: String get() = NATAL_CHART_ENTITLEMENT_IDS.first()
    const val NATAL_CHART_PRODUCT_ID = "orbitara_natal_chart_lifetime"

    /**
     * The compatibility report. A consumable one-time purchase: the user can buy it
     * repeatedly, and each purchase grants exactly one report.
     *
     * RevenueCat reports consumables as entries in `nonSubscriptionTransactions` rather
     * than as an active entitlement, so the grant is driven off the transaction count —
     * see [creditCompatibilityPurchases]. Price comes from the store, as above.
     *
     * Nothing here renews and nothing here expires. "Consumable" describes the
     * entitlement to *generate* a report; once generated, the document itself is
     * permanent and re-opening or re-downloading it never spends anything.
     */
    const val COMPAT_REPORT_PRODUCT_ID = "orbitara_compatibility_report"
    const val FORECAST_2027_PRODUCT_ID = "orbitara_forecast_2027"

    val FORECAST_2027_PRODUCT_IDS = listOf(
        "orbitara_forecast_2027",
        "forecast_2027",
        "orbitara_2027_forecast",
        "year_forecast_2027",
        "forecast2027",
        "orbitara_year_2027",
        "year_2027"
    )

    val FORECAST_2027_ENTITLEMENT_IDS = listOf(
        "forecast_2027",
        "orbitara_forecast_2027",
        "year_forecast_2027",
        "forecast_2027_access",
        "forecast2027"
    )

    /**
     * One extra change of "your person" (consumable). Free changes are 2 per rolling 15 days;
     * each purchase adds one more. Granted server-side by /sync-purchases reconciliation as
     * `partnerChangeCredits`; the client only refreshes. Price comes from the store.
     */
    const val PARTNER_CHANGE_PRODUCT_ID = "orbitara_partner_change"

    // ─────────────────────────────────────────────────────────────────────────────
    //  REMOVED: const val PREMIUM_COMPATIBILITY_REPORTS = 2
    //
    //  A Pro subscription no longer includes any compatibility reports. There are
    //  exactly two ways to hold one: buy it ($9.99, one-time), or complete a 30-day
    //  streak.
    //
    //  The bundle was self-defeating. Weekly Pro is $6.99 — less than a single report —
    //  and it granted two the moment it activated, so anyone who wanted one report was
    //  strictly better off buying the cheaper subscription, taking both, and
    //  cancelling. The $9.99 SKU was unsellable by construction and the subscription
    //  was acting as a discounted vending machine for the thing it was meant to
    //  advertise. Removing the grant is what lets the report be priced on its own worth.
    //
    //  Pinning the constant to 0 was the obvious smaller change and was rejected: a
    //  live constant invites being edited back, and every reader would have kept a
    //  branch that can no longer be reached. The backend removed its own copy in
    //  `constants.js` at the same time, and `securityAndMilestones.test.js` asserts
    //  that exactly one streak milestone pays a report.
    // ─────────────────────────────────────────────────────────────────────────────

    /**
     * ## Why there is no `PREMIUM_*_CREDITS` constant any more
     *
     * There used to be three — `PREMIUM_WEEKLY_CREDITS = 144`, `PREMIUM_MONTHLY_CREDITS = 504`,
     * `PREMIUM_ANNUAL_CREDITS = 6048` — and a matching grant on the server. They are gone
     * because the model they belonged to is gone.
     *
     * That model handed a subscriber an allowance and then charged them [QUESTION_COST] per
     * question out of it. Two bad consequences followed. The first is a product problem: a
     * paying member watched a number go down every time they were curious, which is the exact
     * opposite of what a subscription sells. The second is an integrity problem: the grant was
     * selected by string-matching the RevenueCat product id for "annual"/"year", so a Play
     * base-plan id reading `p1y`, or a rename in the dashboard, silently paid an annual
     * subscriber the monthly figure. Under-granting is a refund request with a delay on it and
     * it shows up in no metric.
     *
     * Under the current model a subscription grants **no credits at all**. Pro questions are
     * unmetered up to [PREMIUM_FAIR_USE_DAILY_QUESTIONS] and answered on the premium engine
     * until the plan's derived monthly budget is spent, then on the standard engine — never
     * blocked, never counted down. Credits remain the free tier's currency only, topped up by
     * rewarded video or a question pack.
     *
     * Authority for all of this is the server (`backend/functions/src/pricing.js`); the client
     * holds these constants only so the UI has something to render, and
     * `subscriptionService.subscriptionCreditGrantFor` returns 0 as an asserted invariant.
     */
    const val PRO_WEEKLY_PRODUCT_ID = "orbitara_pro_weekly"
    const val PRO_MONTHLY_PRODUCT_ID = "orbitara_pro_monthly"
    const val PRO_ANNUAL_PRODUCT_ID = "orbitara_pro_annual"

    /**
     * Fair-use ceiling for Pro, in questions per day.
     *
     * Pro is sold as "Up to 10 personal questions a day" — the number is the promise, stated
     * plainly on the paywall and Profile. The word "unlimited" is never used for Pro.
     *
     * Must equal `PRO_DAILY_QUESTION_CAP` in backend/functions/src/pricing.js — the server is
     * what actually enforces it, and a client that advertises a different figure is lying in
     * one direction or the other. [SubscriptionManagerTest] pins the pair.
     */
    const val PREMIUM_FAIR_USE_DAILY_QUESTIONS = 10

    var questionsRemaining = mutableIntStateOf(FREE_STARTING_QUESTIONS)
        private set
    var isPremiumUser = mutableStateOf(false)
        private set
    val isProUser get() = isPremiumUser

    var showProCelebrationScreen = mutableStateOf(false)
    var celebrationPlanTitle = mutableStateOf("Orbitara Pro")
    val celebrationAction = mutableStateOf(ProWelcomeAction.START_ASKING)

    /**
     * Shows the post-purchase celebration.
     *
     * Takes no credit figure. It used to take one and the celebration screen announced
     * "+6048 CREDITS ADDED TO WALLET" — a claim that is now simply false, since a
     * subscription grants nothing to a wallet. The confirmation shows what is now available.
     */
    fun showCelebration(planTitle: String = "Orbitara Pro", action: ProWelcomeAction = ProWelcomeAction.START_ASKING) {
        celebrationPlanTitle.value = planTitle
        celebrationAction.value = action
        showProCelebrationScreen.value = true
    }

    /**
     * Whether the debug Admin Panel is currently forcing every paid surface open.
     *
     * Read [debugEntitlementsForced], never this, when deciding anything — that accessor
     * folds in the build type, so in a release APK the answer is a compile-time `false`
     * and R8 can fold the branches away entirely.
     */
    var debugForceEntitlements = mutableStateOf(false)
        private set

    /**
     * True only in a debug build whose Admin Panel has test mode switched on.
     *
     * This exists because forcing premium was previously useless: [BillingManager]'s
     * `handleCustomerInfo` reconciles against RevenueCat on every launch, restore and
     * purchase callback, and calls `setPremium(false)` whenever the account has no live
     * subscription — which is always true for a tester who never paid. The override was
     * therefore revoked within seconds of the next cold start, and looked like a bug in
     * the paywall rather than in the override.
     *
     * The [com.orbitara.astrology.utils.AdminAccess] term is what keeps this from being an
     * entitlement bypass: outside debug builds the flag can be set and read only by an
     * allow-listed admin account.
     */
    val debugEntitlementsForced: Boolean
        get() = debugForceEntitlements.value && com.orbitara.astrology.utils.AdminAccess.allowed()

    /**
     * Whether the one-time natal chart purchase has been verified for this account.
     *
     * Mirrors the RevenueCat entitlement into local storage so the chart opens instantly
     * offline and on cold start, rather than blanking out until the network answers. The
     * receipt remains the authority: [BillingManager.handleCustomerInfo] rewrites this on
     * every launch, purchase and restore.
     */
    var natalChartUnlocked = mutableStateOf(false)
        private set

    /**
     * Read this — never [natalChartUnlocked] — when deciding whether to show the chart.
     *
     * The chart and its PDF are a separate purchase from the subscription, deliberately:
     * they are their own revenue line, not a subscription perk. A Pro subscriber who has
     * not bought the chart does not have it, and a chart buyer who never subscribes keeps
     * it for life. Anything that reads this must not also fall back to [isPremiumUser].
     */
    val hasNatalChartAccess: Boolean
        get() = natalChartUnlocked.value

    /** Recheck at export time too: a subscription never substitutes for this purchase. */
    fun requireNatalChartExportAccess(): Boolean {
        if (hasNatalChartAccess) return true
        showNatalChartUnlock.value = true
        return false
    }

    /**
     * Whether the 2027 Celestial Year-Ahead Dossier ($14.99) has been unlocked.
     * Stored locally so it opens instantly offline.
     */
    var forecast2027Unlocked = mutableStateOf(false)
        private set

    val hasForecast2027Access: Boolean
        get() = forecast2027Unlocked.value

    /**
     * Test-build shortcut only. In a release build the report unlocks from a store receipt,
     * via [activateForecast2027]; this used to be what the paywall's buy button called.
     */
    fun unlockForecast2027(context: Context) {
        forecast2027Unlocked.value = true
        getPrefs(context).edit().putBoolean(writeKey(KEY_FORECAST_2027_UNLOCKED), true).apply()
    }

    /** Grant "Your 2027" after a verified purchase. Never revokes. */
    internal fun activateForecast2027() {
        if (!forecast2027Unlocked.value) {
            forecast2027Unlocked.value = true
            persist()
        }
    }

    /**
     * Compatibility reports the user has revealed, and the ones they hold unspent.
     *
     * Reports are counted rather than gated by an entitlement because the allowance is a
     * quantity: each is granted individually, by a one-time purchase or by the 30-day
     * streak milestone. Both are snapshot state so the matcher's footer recomposes the
     * moment a purchase lands.
     */
    var compatibilityReportsUsed = mutableIntStateOf(0)
        private set
    var compatibilityExtraCredits = mutableIntStateOf(0)
        private set

    /** Reports the user may still open right now. Zero means the paywall. */
    val compatibilityReportsRemaining: Int
        get() = (compatibilityReportsTotal - compatibilityReportsUsed.intValue).coerceAtLeast(0)

    /**
     * Every report this account holds, spent or not.
     *
     * [isPremiumUser] is deliberately not a term in this sum. A subscription grants no
     * reports (see the removal note beside [COMPAT_REPORT_PRODUCT_ID]), so a subscriber
     * and a free user read from the same balance — which is what makes the paywall's
     * copy the same for both and keeps the report's price honest.
     *
     * Exposed alongside [compatibilityReportsUsed] so the matcher can show a meter
     * rather than only a remaining count: a bare "1 left" does not tell a reader what
     * the limit is, so reaching zero reads as a surprise.
     */
    val compatibilityReportsTotal: Int
        get() = compatibilityExtraCredits.intValue

    /** True when the next report is free to the user under an allowance they already hold. */
    val canOpenCompatibilityReport: Boolean
        get() = compatibilityReportsRemaining > 0

    /**
     * Whether Pro's long-form readings are switched on.
     *
     * A deep answer costs several times what a brief one does — it routes to the slower
     * reasoning tier and carries roughly triple the token ceiling — so it is opt-in
     * rather than implied by the subscription. A subscriber who leaves it off gets fast,
     * punchy readings and spends a fraction as much; the switch itself is the thing a
     * free user can see and cannot touch.
     *
     * Never read this directly to decide what to generate. Use [isDeepAnalysisActive]:
     * the stored preference outlives a lapsed subscription, and an expired account must
     * not keep walking the expensive path.
     */
    var deepAnalysisEnabled = mutableStateOf(false)
        private set

    /** The only honest answer to "should this reading be long?" — entitlement AND intent. */
    val isDeepAnalysisActive: Boolean
        get() = isPremiumUser.value && deepAnalysisEnabled.value

    /**
     * Flip the deep-reading switch.
     *
     * Turning it *on* without a subscription is refused rather than silently accepted, so
     * a modified client cannot buy itself the expensive tier by writing the preference.
     * Callers show the paywall instead — see the Ask header. Turning it *off* is always
     * allowed: nobody should be locked into spending.
     */
    fun setDeepAnalysisEnabled(enabled: Boolean) {
        if (enabled && !isPremiumUser.value) return
        deepAnalysisEnabled.value = enabled
        persist()
    }

    var billingManager: BillingManager? = null

    // UI Dialog State
    var showPaywallDialog = mutableStateOf(false)
    var showWalletDialog = mutableStateOf(false)

    /**
     * The natal chart unlock page. Deliberately a separate flag from
     * [showPaywallDialog]: this sells one artefact at a one-time price, and routing it
     * through the subscription paywall would present a recurring plan to someone who
     * asked for a single chart.
     */
    var showNatalChartUnlock = mutableStateOf(false)

    /**
     * The compatibility report paywall. Separate again, but no longer because the offer
     * changes with the viewer: a subscription includes no reports, so a free user and a
     * subscriber are shown the same two ways to get one — buy it at the store's
     * one-time price, or reach a 30-day streak. It stays its own flag because routing a
     * single one-time artefact through the subscription paywall would present a
     * recurring plan to someone who asked for one document.
     */
    var showCompatibilityPaywall = mutableStateOf(false)
    var showForecast2027Paywall = mutableStateOf(false)

    /** Which surface triggered the paywall. PremiumScreen reads this for personalized messaging. */
    var paywallContext = mutableStateOf<PaywallContext>(PaywallContext.Generic)
        private set

    /**
     * Open the paywall with context-aware messaging. Always prefer this over setting
     * [showPaywallDialog] directly — it atomically updates the context and the flag.
     */
    fun showPaywall(context: PaywallContext = PaywallContext.Generic) {
        // Never sell Pro to somebody who already has it.
        //
        // Most call sites already guard with `if (!isPremium)`, but not all of them do and the ones
        // that do are guarding independently — `CosmicOracleManager` opens this from a 403 on the
        // /ask endpoint, which can fire for a subscriber whose server-side state has not caught up
        // yet. Showing a paying customer a full pitch for the thing they pay for is the single
        // worst impression a paywall can make, and it is the kind of bug that only appears for
        // real subscribers, which is to say never in testing.
        //
        // Centralising the check here means no future call site can reintroduce it. Anything that
        // genuinely needs to show plans to an existing subscriber — a plan-change screen, say —
        // should set `showPaywallDialog` for that purpose rather than route through this.
        if (isPremiumUser.value) return
        paywallContext.value = context
        showPaywallDialog.value = true
    }

    // Shared navigation query action
    var autoSubmitQuestion = mutableStateOf("")
    var autoCategory = mutableStateOf("")

    /**
     * A question dropped into the Ask box without being sent.
     *
     * Separate from [autoSubmitQuestion] because of who is allowed to set it.
     * [autoSubmitQuestion] spends the user's credits the moment it lands, which is correct
     * for a notification this app scheduled, and wrong for anything arriving from outside:
     * a deep link is browsable, so any web page could otherwise fire one and drain a
     * stranger's balance — with text of the sender's choosing. Links prefill and let the
     * user press send.
     */
    var prefillQuestion = mutableStateOf("")

    var pendingAskQuestion = mutableStateOf("")

    private var appContext: Context? = null

    @Volatile
    private var cachedPrefs: SharedPreferences? = null

    private fun getPrefs(context: Context): SharedPreferences {
        cachedPrefs?.let { return it }
        return synchronized(this) {
            cachedPrefs ?: createPrefs(context).also { cachedPrefs = it }
        }
    }

    private fun createPrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Throwable) {
            try {
                // If encrypted file was corrupted or keystore changed, wipe corrupted file and recreate
                context.deleteSharedPreferences(PREFS_NAME)
                val masterKey = MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                EncryptedSharedPreferences.create(
                    context,
                    PREFS_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
            } catch (e2: Throwable) {
                // NEVER open ciphertext XML with plaintext prefs of the same name to avoid ClassCastException
                context.getSharedPreferences("${PREFS_NAME}_fallback", Context.MODE_PRIVATE)
            }
        }
    }

    fun initialize(context: Context) {
        appContext = context.applicationContext
        val prefs = getPrefs(context)
        // Wallet, Pro, chart unlock and the deep-analysis preference are all loaded by
        // [reloadAccountLedger] at the bottom of this function, under the current account's
        // namespace. They used to be read here from device-global keys, which is what let a
        // new account inherit the previous one's unlocks.
        //
        // Restore the cached entitlement rather than assuming "free".
        //
        // These two lines used to be hardcoded `false`, which quietly discarded the very
        // values [persist] had been writing all along — the KDoc on [natalChartUnlocked]
        // claims the mirror exists so "the chart opens instantly offline and on cold start",
        // and it never did. Every launch showed a paying customer as a free user for as long
        // as RevenueCat and the backend took to answer, which on a cold start over mobile
        // data is several seconds. The visible symptom is a paywall appearing in front of
        // somebody who already bought the thing behind it, then vanishing.
        //
        // This is a cache, not an authority, and the distinction holds: [BillingManager
        // .handleCustomerInfo] runs on every launch and reconciles both against the receipt,
        // and it can only ever be written here by [persist], which is only reached from
        // paths that already had a verified entitlement. An attacker who can edit this file
        // can edit anything in the app's private storage, and the server re-checks on every
        // metered call regardless — so trusting it for the first two seconds of a launch
        // costs nothing and fixes a bug every paying user sees daily.
        // (loaded per-account in reloadAccountLedger)
        // Defaults to off for a brand-new subscriber too. Deep is what they upgrade *into*
        // deliberately; starting it on would spend the expensive tier on people who never
        // asked for it and would make the switch look like it does nothing.
        // (loaded per-account in reloadAccountLedger)
        // Read only where the admin tools are allowed (debug builds, allow-listed accounts).
        // In a release build for anyone else the persisted flag is ignored, so it can never
        // survive RevenueCat reconciliation as a local Pro override.
        debugForceEntitlements.value = com.orbitara.astrology.utils.AdminAccess.allowed() &&
            prefs.getBoolean(KEY_DEBUG_FORCE_ENTITLEMENTS, false)
        reloadAccountLedger()
        checkAndCreditDailyFreeQuestion(context)
    }

    /**
     * Namespace for ledgers that must survive a sign-out.
     *
     * Read from Firebase at access time rather than pushed in from the auth flow: there
     * are four separate paths that end in a signed-in user (email, Google one-tap, the
     * legacy picker, and a restored session) and a ledger that silently mis-scopes because
     * one of them forgot to notify is worse than a lookup on each access. Falls back to
     * [ANON_SCOPE] on any failure, which is also what unit tests and pre-sign-in usage get.
     */
    private fun accountScope(): String = try {
        com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
            ?.takeIf { it.isNotBlank() } ?: ANON_SCOPE
    } catch (e: Throwable) {
        ANON_SCOPE
    }

    private fun scopedKey(key: String): String = "${accountScope()}__$key"

    /**
     * The account namespace the in-memory state was last loaded for.
     *
     * Every write goes to *this* scope, never to a freshly-read [accountScope]. That is the
     * whole mechanism that stops one account's entitlement leaking into another's namespace:
     * the values held in memory and the key they are stored under always come from the same
     * account, so a `persist()` that happens to run in the window between a sign-in
     * completing and [reloadAccountLedger] switching scope writes the old account's numbers
     * back over the old account's keys — a no-op — instead of stamping them onto the new one.
     *
     * Null until [initialize] or [reloadAccountLedger] has run, in which case there is no
     * state worth persisting yet.
     */
    private var loadedScope: String? = null

    /** Key for a write, in the scope the in-memory state actually belongs to. */
    private fun writeKey(key: String): String = "${loadedScope ?: accountScope()}__$key"

    /**
     * Reload the per-account ledgers into memory.
     *
     * Call after the signed-in account may have changed. [BillingManager.handleCustomerInfo]
     * does this on every launch, sign-in, purchase and restore, which covers every point
     * where the scope can move.
     */
    internal fun reloadAccountLedger() {
        val context = appContext ?: return
        val prefs = getPrefs(context)
        val scope = accountScope()

        // Entitlement is per-account, so the cache of it has to be too.
        //
        // This is the fix for "a new account starts with everything unlocked". The wallet,
        // the Pro flag and the chart unlock were written to *device-global* keys while only
        // the three ledgers were namespaced, so every account on a device read back whatever
        // the previous one had been granted. Signing out and into a fresh account inherited
        // Pro and a paid-for chart, and because [activateNatalChart] never revokes, the chart
        // stayed inherited permanently.
        //
        // Reloaded only on an actual scope change. Doing it unconditionally would re-read
        // prefs on every purchase callback — [BillingManager.handleCustomerInfo] calls this
        // first, before granting — and any grant that had not yet reached disk would be
        // silently reverted.
        //
        // Deliberately no migration from the old unscoped keys. Copying them into the first
        // account that signs in is precisely the inheritance bug this removes, and there is
        // no way to tell from a device-global flag *whose* purchase it recorded. The cost is
        // that an existing user's cached entitlement is not carried across this upgrade, and
        // the first `handleCustomerInfo` re-establishes it from the receipt — which is the
        // authority anyway. A real chart buyer gets it back on the next launch that reaches
        // RevenueCat; nobody loses a purchase, because no purchase was ever stored here.
        runCatching {
            if (loadedScope != scope) {
                proQuestionsLeftToday.value = null
                proBalanceDate.value = null
                val legacyQuestions = if (prefs.contains(KEY_QUESTIONS_REMAINING)) {
                    prefs.getInt(KEY_QUESTIONS_REMAINING, FREE_STARTING_QUESTIONS)
                } else FREE_STARTING_QUESTIONS

                val legacyIsPremium = if (prefs.contains(KEY_IS_PREMIUM)) {
                    prefs.getBoolean(KEY_IS_PREMIUM, false)
                } else false

                val legacyNatalChart = if (prefs.contains(KEY_NATAL_CHART_UNLOCKED)) {
                    prefs.getBoolean(KEY_NATAL_CHART_UNLOCKED, false)
                } else false

                val legacyForecast2027 = if (prefs.contains(KEY_FORECAST_2027_UNLOCKED)) {
                    prefs.getBoolean(KEY_FORECAST_2027_UNLOCKED, false)
                } else false

                questionsRemaining.intValue = runCatching {
                    prefs.getInt("${scope}__$KEY_QUESTIONS_REMAINING", legacyQuestions)
                }.getOrDefault(legacyQuestions).coerceAtLeast(0)

                isPremiumUser.value = runCatching {
                    prefs.getBoolean("${scope}__$KEY_IS_PREMIUM", legacyIsPremium)
                }.getOrDefault(legacyIsPremium)

                natalChartUnlocked.value = runCatching {
                    prefs.getBoolean("${scope}__$KEY_NATAL_CHART_UNLOCKED", legacyNatalChart)
                }.getOrDefault(legacyNatalChart)

                forecast2027Unlocked.value = runCatching {
                    prefs.getBoolean("${scope}__$KEY_FORECAST_2027_UNLOCKED", legacyForecast2027)
                }.getOrDefault(legacyForecast2027)

                // Never restored: Deep Reading starts off in every session and on every visit
                // to Ask; only a tap on the switch turns it on.
                deepAnalysisEnabled.value = false

                loadedScope = scope
            }

            compatibilityReportsUsed.intValue = runCatching {
                prefs.getInt(scopedKey(KEY_COMPAT_REPORTS_USED), 0)
            }.getOrDefault(0)

            // Whichever source knows about more reports wins.
            //
            // The stored total is the real record. The transaction set is consulted as a
            // floor for two reasons: installs that predate the total have only the set, and
            // if the integer is ever lost or written short, a paid receipt still counts.
            // Neither can be trusted to be the higher one, so take the maximum rather than
            // picking a winner.
            compatibilityExtraCredits.intValue = runCatching {
                val fromLedger =
                    prefs.getStringSet(scopedKey(KEY_COMPAT_CREDITED_TXNS), emptySet())?.size ?: 0
                val recorded = prefs.getInt(scopedKey(KEY_COMPAT_REPORTS_GRANTED), 0)
                maxOf(fromLedger, recorded)
            }.getOrDefault(0)
        }
    }

    /**
     * Drop the cached [SharedPreferences] handle so the next [initialize] rebuilds it.
     *
     * This exists for unit tests and nothing else. [cachedPrefs] is held for the process
     * lifetime, which is right in the app — building an [EncryptedSharedPreferences]
     * involves keystore work that should happen once — but wrong across tests: every test
     * class installs a fresh mock context, and without this the second test onward would
     * silently keep reading and writing the *first* test's mock. Assertions would then
     * pass or fail based on test execution order rather than on behaviour.
     */
    internal fun resetForTesting() {
        synchronized(this) {
            cachedPrefs = null
            appContext = null
            // Or the next test inherits the previous one's account namespace and its
            // reloadAccountLedger becomes a no-op.
            loadedScope = null
        }
    }

    /**
     * Persist the unscoped device state: wallet, entitlement, chart unlock.
     *
     * Deliberately does NOT write the per-account ledgers. This runs from half a dozen
     * unrelated callers (buying credits, asking a question, activating premium), and
     * between a sign-in completing and [BillingManager.handleCustomerInfo] reloading the
     * ledger there is a window where the in-memory counters still hold the *previous*
     * account's values — zero, after a sign-out. A persist() in that window under the new
     * account's namespace would silently erase a real spent-report count. Ledger writes
     * therefore happen only where a ledger actually changes: [consumeCompatibilityReport],
     * [creditCompatibilityPurchases] and [grantMonthlyPremiumCredits].
     */
    private fun persist() {
        val context = appContext ?: return
        getPrefs(context).edit()
            .putInt(writeKey(KEY_QUESTIONS_REMAINING), questionsRemaining.intValue)
            .putBoolean(writeKey(KEY_IS_PREMIUM), isPremiumUser.value)
            .putBoolean(writeKey(KEY_NATAL_CHART_UNLOCKED), natalChartUnlocked.value)
            .putBoolean(writeKey(KEY_FORECAST_2027_UNLOCKED), forecast2027Unlocked.value)
            .putBoolean(writeKey(KEY_DEEP_ANALYSIS), deepAnalysisEnabled.value)
            .apply()
    }

    fun setQuestionsRemaining(tokens: Int) {
        questionsRemaining.intValue = tokens.coerceAtLeast(0)
        persist()
    }

    /**
     * One free question for every day the app is opened, carried over (the server's rule,
     * questionService.checkAndCreditDailyFreeQuestionSafe). The server's count replaces this
     * one as soon as /account-state answers; this only keeps the number from jumping.
     */
    fun checkAndCreditDailyFreeQuestion(context: Context) {
        if (isPremiumUser.value) return
        val prefs = getPrefs(context)
        val today = LocalDate.now().toString()
        val lastDate = prefs.getString(writeKey(KEY_LAST_DAILY_FREE_QUESTION_DATE), null)

        if (lastDate != today) {
            if (lastDate != null) {
                questionsRemaining.intValue = questionsRemaining.intValue.coerceAtLeast(0) + 1
                persist()
            }
            prefs.edit().putString(writeKey(KEY_LAST_DAILY_FREE_QUESTION_DATE), today).apply()
        }
    }

    /**
     * Calculates the seconds remaining until midnight (when the next free daily question is credited).
     */
    fun getSecondsUntilMidnight(): Long {
        val now = java.time.LocalTime.now()
        val totalSecondsToday = now.toSecondOfDay()
        val secondsInDay = 86400L
        return (secondsInDay - totalSecondsToday).coerceAtLeast(0L)
    }

    internal fun applyAuthoritativeState(state: AccountState) {
        questionsRemaining.intValue = state.questions.coerceAtLeast(0)
        proQuestionsLeftToday.value = if (state.isPremium) state.dailyQuestionsRemaining else null
        proBalanceDate.value = if (state.isPremium) LocalDate.now() else null

        // Routed through setPremium rather than assigning the field.
        //
        // Writing `isPremiumUser.value` directly skipped both of that function's
        // responsibilities: the churn event on the true→false edge, so server-driven lapses
        // produced no `subscription_lapsed` and therefore no win-back cohort; and the
        // debug-override guard, so a backend sync silently re-locked a tester's forced
        // entitlement mid-session and made the Admin Panel look broken.
        setPremium(state.isPremium)

        // A `false` from the server never revokes the chart.
        //
        // This used to assign `state.natalChartUnlocked` straight through, which directly
        // contradicts the contract [activateNatalChart] documents and exists to enforce: a
        // one-time purchase cannot expire, so the only thing a negative reading can mean is
        // that this account's receipt has not been reconciled server-side yet. `/account-state`
        // defaults the field to `false` when absent, so any backend that has not yet seen the
        // purchase — or any deploy where the field is not populated at all — locked a chart
        // the user had paid for, on every launch, permanently. Revocation belongs to
        // [resetLocalState] on sign-out, which is the one place it is actually correct.
        if (state.natalChartUnlocked) activateNatalChart()

        // Mirror the server's two counters rather than inferring one from the other.
        //
        // This used to compute `included = if (isPremium) 2 else 0` and then reverse out a
        // used-count by comparing it against the granted total. That only ever worked
        // because subscriptions included a fixed two reports; with the Pro grant removed,
        // `included` is always zero and the inference reduces to "nothing has been used",
        // which would return every spent report to the user on each account-state sync —
        // an endless supply, granted by the sync loop, in exchange for one purchase.
        //
        // Both are taken as floors, not assignments. Each counter only ever rises — a grant
        // is permanent and a spend is permanent — so a sync that reports a smaller number
        // than this device holds is a sync that has not caught up yet, in one of two ways
        // that pull in opposite directions and are both real:
        //
        //   granted: a receipt verified seconds ago has not reached the backend, so
        //     assigning would take back a report the user just paid for.
        //   used:    a report opened offline has not been posted, so assigning would hand
        //     that spend back and let the same allowance be spent twice.
        raiseCompatibilityGrantTotal(state.compatibilityReportsGranted)
        raiseCompatibilityReportsUsed(state.compatibilityReportsUsed)
        persist()
    }

    /**
     * Set premium state directly.
     *
     * `internal` because entitlement has exactly one legitimate source: a RevenueCat
     * `CustomerInfo` passed through [BillingManager.handleCustomerInfo]. Nothing in the
     * UI layer may call this — a screen that can flip premium is a screen that can be
     * reached by a modified client, and the paywall stops meaning anything.
     *
     * The persisted flag this writes is a cache of that verified decision, never the
     * decision itself: [BillingManager] re-reconciles it against RevenueCat on every
     * launch, restore and purchase callback.
     */
    internal fun setPremium(isPremium: Boolean) {
        // A debug test-mode override outranks the reconciliation. Guarding here rather
        // than at the RevenueCat callback covers every caller in one place, including the
        // `setPremium(false)` that runs on each launch for an account with no live
        // subscription — which is every tester's account.
        if (!isPremium && debugEntitlementsForced) return

        // Churn, logged on the transition only.
        //
        // This method runs on every launch, so the `false` case fires constantly for accounts
        // that were never subscribed; logging unconditionally would drown the signal. Guarding
        // on the edge means the event means what its name says: someone who had Pro no longer
        // does. Previously nothing was emitted at all and the only trace was a user property
        // silently flipping — no date, no cohort, and therefore no win-back audience.
        val wasPremium = isPremiumUser.value
        if (wasPremium && !isPremium) {
            AnalyticsManager.logSubscriptionLapsed()
        }

        isPremiumUser.value = isPremium
        persist()
    }

    /**
     * Spend credits for one question.
     *
     * Premium is unmetered: this returns true without touching the wallet, so a
     * subscriber can never be blocked or drained. Previously AskScreen called this
     * unconditionally, which meant a paying user got ~10 questions in total and was
     * then shown the "buy credits" dialog — the exact opposite of what they paid for.
     */
    fun decrementQuestions(amount: Int = 1): Boolean {
        if (isPremiumUser.value) {
            recordPremiumQuestion()
            return true
        }
        return if (questionsRemaining.intValue >= amount) {
            questionsRemaining.intValue -= amount
            persist()
            true
        } else {
            false
        }
    }

    /**
     * Counts premium questions per calendar day. Deliberately advisory: it never
     * gates a request. It exists so that runaway usage is measurable rather than
     * invisible, without reintroducing a cap on people who are paying.
     */
    private fun recordPremiumQuestion() {
        val context = appContext ?: return
        val prefs = getPrefs(context)
        val today = LocalDate.now().toString()
        val storedDay = prefs.getString(KEY_PREMIUM_USAGE_DATE, null)
        val next = if (storedDay == today) prefs.getInt(KEY_PREMIUM_USAGE_COUNT, 0) + 1 else 1
        prefs.edit()
            .putString(KEY_PREMIUM_USAGE_DATE, today)
            .putInt(KEY_PREMIUM_USAGE_COUNT, next)
            .apply()
        // Shown at once; the server's figure replaces it when the answer arrives.
        proQuestionsLeftToday.value?.let { left -> if (left > 0) proQuestionsLeftToday.value = left - 1 }
    }

    /** Pro: questions left in today's allowance, as the server last reported. Null until it has. */
    val proQuestionsLeftToday = mutableStateOf<Int?>(null)
    private val proBalanceDate = mutableStateOf<LocalDate?>(null)

    internal fun confirmedProQuestions(day: LocalDate = LocalDate.now()): Int? =
        proQuestionsLeftToday.value.takeIf { proBalanceDate.value == day }

    /**
     * The one number of questions the app shows. Pro gets [PREMIUM_FAIR_USE_DAILY_QUESTIONS] a
     * day, spent first, then the wallet (packs, welcome and reward questions, which never
     * expire). Free readers have the wallet only.
     */
    fun questionsAvailable(): Int {
        val wallet = questionsRemaining.intValue.coerceAtLeast(0)
        if (!isPremiumUser.value) return wallet
        val today = confirmedProQuestions()
            ?: (PREMIUM_FAIR_USE_DAILY_QUESTIONS - premiumQuestionsToday()).coerceAtLeast(0)
        return today + wallet
    }

    /** Questions asked today by a premium user. Reporting only. */
    fun premiumQuestionsToday(): Int {
        val context = appContext ?: return 0
        val prefs = getPrefs(context)
        return if (prefs.getString(KEY_PREMIUM_USAGE_DATE, null) == LocalDate.now().toString()) {
            prefs.getInt(KEY_PREMIUM_USAGE_COUNT, 0)
        } else 0
    }

    /** True when today's premium usage is beyond the fair-use reference point. Never blocks. */
    fun isBeyondFairUse(): Boolean =
        isPremiumUser.value && premiumQuestionsToday() > PREMIUM_FAIR_USE_DAILY_QUESTIONS

    fun addQuestions(amount: Int) {
        setQuestionsRemaining(questionsRemaining.intValue + amount)
    }

    /**
     * Mark the account premium. Does not grant credits — the monthly allowance is
     * handled by [grantMonthlyPremiumCredits] so that renewals are honoured. The old
     * version granted +300 exactly once, on the `!isPremiumUser` edge, which is why
     * subscribers never received the monthly credits the paywall promises.
     *
     * IMPORTANT: only call from BillingManager.handleCustomerInfo() after RevenueCat
     * has verified the entitlement. Never call directly from UI.
     */
    internal fun activatePremium() {
        if (!isPremiumUser.value) {
            isPremiumUser.value = true
            persist()
        }

        // The +500 "welcome bonus" that used to be granted here is gone, and its removal is a
        // bug fix rather than a takeaway.
        //
        // It ran `addQuestions(500)` behind a local `pro_welcome_bonus_granted` flag. The server
        // knew nothing about it, and `handleCustomerInfo` ends by calling
        // `BackendApiClient.refreshAccountState`, whose response goes through
        // [applyAuthoritativeState] and *assigns* `questionsRemaining = state.credits`. So the
        // sequence every new subscriber actually experienced was:
        //
        //   1. wallet jumps by 500 the instant the purchase lands
        //   2. a network round-trip later, the wallet is overwritten with the server's number
        //   3. the 500 is gone, and the local flag says it was already granted, so it never
        //      comes back
        //
        // Which is to say the bonus was visible for about a second, was then silently revoked,
        // and could not be re-granted. Users saw their balance move on its own in both
        // directions. Removing the client-side grant is what makes the balance stable; if a
        // welcome bonus is wanted it belongs in the backend's reconcile path, granted once
        // against a persisted marker, where it will survive the very next sync.
    }

    /**
     * Mirror the verified natal chart entitlement into local storage.
     *
     * IMPORTANT: only call from [BillingManager.handleCustomerInfo], after RevenueCat has
     * verified the receipt. Never call from UI — a caller that could flip this from a
     * button would be an unlock bypass.
     *
     * Unlike [setPremium], a `false` here never revokes a previous `true`. A one-time
     * purchase cannot expire, so the only thing a negative reading can mean is that this
     * device could not reach RevenueCat — and locking a paid chart on a flaky train
     * connection is a support ticket, not a security measure. Revocation happens through
     * [resetLocalState] on sign-out.
     */
    internal fun activateNatalChart() {
        if (!natalChartUnlocked.value) {
            natalChartUnlocked.value = true
            persist()
        }
    }

    /**
     * Spend one compatibility report allowance. Call this at the moment the report is
     * revealed, not when the match is calculated — the calculation is free and runs for
     * everybody, which is what lets a free user watch the whole reading happen and see
     * the score before being asked to pay for the write-up.
     *
     * @return true if an allowance was available and has now been spent. False means the
     *   caller must open [showCompatibilityPaywall] instead of the report.
     */
    fun consumeCompatibilityReport(): Boolean {
        if (compatibilityReportsRemaining <= 0) return false
        writeCompatibilityReportsUsed(compatibilityReportsUsed.intValue + 1)
        return true
    }

    /** Raise the spent-report count to the server's figure. Never lowers it — see [applyAuthoritativeState]. */
    private fun raiseCompatibilityReportsUsed(used: Int) {
        val next = used.coerceAtLeast(0)
        if (next <= compatibilityReportsUsed.intValue) return
        writeCompatibilityReportsUsed(next)
    }

    private fun writeCompatibilityReportsUsed(used: Int) {
        val next = used.coerceAtLeast(0)
        compatibilityReportsUsed.intValue = next
        val context = appContext ?: return
        getPrefs(context).edit()
            .putInt(scopedKey(KEY_COMPAT_REPORTS_USED), next)
            .apply()
    }

    enum class CompatibilityConsumeStatus {
        CONSUMED,
        NO_ALLOWANCE,
        TEMPORARY_FAILURE,
    }

    /**
     * Spend one compatibility report through the backend authority.
     *
     * Local-only decrement was reset by the next authoritative sync because the backend never saw
     * the spend. This path calls `/consume-compatibility-report`, which increments
     * `wallet.compatibilityUsed` server-side and then returns fresh account state.
     */
    suspend fun consumeCompatibilityReportAuthoritative(): CompatibilityConsumeStatus {
        if (!canOpenCompatibilityReport) {
            return CompatibilityConsumeStatus.NO_ALLOWANCE
        }
        val result = BackendApiClient.consumeCompatibilityReport()
        if (result != null) {
            return if (result.consumed) {
                CompatibilityConsumeStatus.CONSUMED
            } else {
                CompatibilityConsumeStatus.NO_ALLOWANCE
            }
        }
        // Offline or test fallback if user holds local allowance
        return if (consumeCompatibilityReport()) {
            CompatibilityConsumeStatus.CONSUMED
        } else {
            CompatibilityConsumeStatus.NO_ALLOWANCE
        }
    }

    /**
     * Grant one report per verified extra-report purchase not already credited.
     *
     * A consumable needs this shape rather than a boolean entitlement: buying the same
     * product five times must grant five reports. The grant is therefore keyed on the
     * store's transaction identifiers, and the credited set is persisted — so replaying
     * the same identifiers, which happens on every launch, restore and purchase callback,
     * grants nothing the second time.
     *
     * IMPORTANT: only call from [BillingManager.handleCustomerInfo], with identifiers
     * RevenueCat has verified. A UI caller here would be a free-report exploit.
     *
     * @return the number of reports granted by this call.
     */
    internal fun creditCompatibilityPurchases(transactionIds: List<String>): Int {
        val context = appContext ?: return 0
        if (transactionIds.isEmpty()) return 0
        val prefs = getPrefs(context)
        val key = scopedKey(KEY_COMPAT_CREDITED_TXNS)
        val credited = prefs.getStringSet(key, emptySet()) ?: emptySet()
        val fresh = transactionIds.filter { it.isNotBlank() && it !in credited }
        if (fresh.isEmpty()) return 0

        // Add to the running total; do not assign the set's size to it.
        //
        // The set used to *be* the balance, and assigning its size here was safe while
        // every report came from the store. It is not safe now: a user who earned a report
        // at the 30-day streak and then bought one would see the size-1 set overwrite a
        // total of 2, losing the streak reward until the next successful account sync — and
        // losing it permanently while offline.
        //
        // The two writes this comment used to warn about staying in agreement are still
        // guarded, just differently: the set decides *whether* to add, so a replayed receipt
        // returns above without touching the total, and a crash between the two writes can
        // only lose a grant the store will re-deliver on the next launch.
        val updated = credited + fresh
        prefs.edit().putStringSet(key, updated).apply()
        raiseCompatibilityGrantTotal(compatibilityExtraCredits.intValue + fresh.size)
        return fresh.size
    }

    /**
     * Raise the granted-report total to [total], persisting it. Never lowers it.
     *
     * Reports arrive from two places that each know part of the truth: the store, which
     * knows about a receipt the moment it is verified but nothing about streak milestones,
     * and `/account-state`, which knows both but not until it has seen the receipt. Either
     * one can legitimately be behind the other, so neither may be allowed to write a
     * smaller number — a plain assignment from whichever spoke last would revoke a report
     * the user holds. Nothing here expires: both a purchase and a milestone are permanent,
     * and the only correct revocation is [resetLocalState] on sign-out.
     *
     * A total that drifts too high is bounded by the server: the report is spent through
     * `/consume-compatibility-report`, so an allowance this device believes in but the
     * backend does not is refused at the point of use.
     */
    private fun raiseCompatibilityGrantTotal(total: Int) {
        val next = total.coerceAtLeast(0)
        if (next <= compatibilityExtraCredits.intValue) return
        writeCompatibilityGrantTotal(next)
    }

    private fun writeCompatibilityGrantTotal(total: Int) {
        val next = total.coerceAtLeast(0)
        compatibilityExtraCredits.intValue = next
        val context = appContext ?: return
        getPrefs(context).edit()
            .putInt(scopedKey(KEY_COMPAT_REPORTS_GRANTED), next)
            .apply()
    }

    /**
     * Record that the premium billing period [periodId] has been seen. Grants nothing.
     *
     * ## Why this still exists with "grant" in its name
     *
     * There is no monthly premium allowance any more, on either side of the wire — a
     * subscription tops up no wallet. What remains here is a tripwire and a date.
     *
     * The tripwire matters because of what this function used to be, described below: the
     * client half of a double grant. Deleting it would remove the one place a future change
     * is forced to read that history before adding a client-side credit grant back.
     *
     * The date is still worth persisting so the UI can render a billing-period boundary
     * without a network call.
     *
     * It returns false always: nothing was granted by this call, because nothing is granted
     * by this side of the wire, and now nothing is granted by the other side either.
     *
     * Idempotent by construction and safe to call on every app launch, every entitlement
     * refresh, and every `handleCustomerInfo` callback.
     */
    fun grantMonthlyPremiumCredits(
        periodId: String = YearMonth.now().toString(),
    ): Boolean {
        // Records the period. Grants nothing.
        //
        // ─────────────────────────────────────────────────────────────────────────────────
        //  THIS IS THE FIX FOR "MY ACCOUNT CREDITS CREDITS AUTOMATICALLY"
        // ─────────────────────────────────────────────────────────────────────────────────
        //
        // There were two independent monthly grants, each with its own ledger, and neither
        // knew about the other:
        //
        //   • Server — `getAccountState` in backend/functions/index.js:
        //         if (isPremium && lastPremiumCreditPeriod !== periodId) {
        //           credits += PREMIUM_MONTHLY_CREDITS;
        //           lastPremiumCreditPeriod = periodId;
        //         }
        //     keyed on a field in the user's `wallets` document, then returns the new balance.
        //
        //   • Client — this function, keyed on a *SharedPreferences* string, calling
        //     `addQuestions(amount)` on the local wallet.
        //
        // `BillingManager.handleCustomerInfo` called the client grant and then, on its last
        // line, kicked off `BackendApiClient.refreshAccountState`, which runs the server grant
        // and hands the result to [applyAuthoritativeState] — which *assigns* the wallet. So on
        // a subscriber's launch the balance went up locally, then jumped to a different number
        // a moment later. Both changes were unexplained from the user's side, and the local one
        // was discarded, so a grant could also appear to vanish.
        //
        // Worse, the client ledger key was built with `scopedKey()`, which reads
        // `FirebaseAuth.currentUser` *live*, while the wallet write went through `persist()` →
        // `writeKey()`, which uses the already-loaded scope. Firebase restores the persisted
        // user asynchronously, so on a cold start this function could run while the scope was
        // still `"anon"`: the grant was recorded under `anon__last_granted_period` and the
        // credits landed in the anon wallet. Once auth resolved, RevenueCat fired
        // `handleCustomerInfo` again, the scope became the uid, `uid__last_granted_period` was
        // empty — and the same month was granted a second time. Two grants, one month, entirely
        // dependent on how fast auth resolved. That is the intermittent, unreproducible
        // duplicate credit.
        //
        // The repair is to have exactly one authority. It has to be the server: it is the only
        // side that cannot be edited by the holder of the device, it already owns the balance
        // that [applyAuthoritativeState] writes into the wallet, and its ledger lives in the
        // same Firestore transaction as the credit change — so the grant and the record of the
        // grant cannot disagree, which two stores can never guarantee.
        //
        // The v2 monetization model then removed the server grant too, for a product reason
        // rather than a correctness one: a subscription no longer meters anything, so there is
        // no allowance left to pay. Both grants are gone; only this ledger write survives.
        if (!isPremiumUser.value) return false
        val context = appContext ?: return false
        val prefs = getPrefs(context)
        // writeKey, not scopedKey. The value must be filed under the same account the
        // in-memory state was loaded for, or it lands in the anon namespace during the
        // sign-in window — which is half of the double-grant described above.
        prefs.edit().putString(writeKey(KEY_LAST_GRANTED_PERIOD), periodId).apply()
        return false
    }

    /** The calendar period the wallet was last topped up for, or null. Display only. */
    fun lastGrantedPeriod(): String? {
        val context = appContext ?: return null
        return getPrefs(context).getString(writeKey(KEY_LAST_GRANTED_PERIOD), null)
    }

    /**
     * Wipe this device's view of the signed-in user. Called from [UserManager.clear] on
     * sign-out and on account deletion.
     *
     * Resets entitlement and balances, but deliberately leaves the per-account ledgers
     * (granted period, credited transactions, reports used) on disk under their account
     * namespace. Those record what has already been granted and already been spent, and
     * the store replays the full purchase history on the next sign-in — so deleting them
     * handed the same account its spent reports and its monthly credits again on every
     * sign-out/sign-in cycle. The next account to sign in reads its own namespace and
     * inherits none of this.
     */
    fun resetLocalState() {
        questionsRemaining.intValue = FREE_STARTING_QUESTIONS
        proQuestionsLeftToday.value = null
        proBalanceDate.value = null
        isPremiumUser.value = false
        natalChartUnlocked.value = false
        forecast2027Unlocked.value = false
        compatibilityReportsUsed.intValue = 0
        compatibilityExtraCredits.intValue = 0
        val context = appContext
        if (context != null) {
            // Fair-use counters only: advisory data about this device, and not a record
            // of anything that was paid for.
            getPrefs(context).edit()
                .remove(KEY_PREMIUM_USAGE_DATE)
                .remove(KEY_PREMIUM_USAGE_COUNT)
                .apply()
            getPrefs(context).edit()
                .putInt(writeKey(KEY_QUESTIONS_REMAINING), questionsRemaining.intValue)
                .putBoolean(writeKey(KEY_IS_PREMIUM), false)
                .putBoolean(writeKey(KEY_NATAL_CHART_UNLOCKED), false)
                .putBoolean(writeKey(KEY_FORECAST_2027_UNLOCKED), false)
                .apply()
        }

        // Test mode does not survive a sign-out, and this used to do the opposite.
        //
        // The previous line here was `if (debugEntitlementsForced) debugUnlockEverything()`,
        // whose intent was to stop a tester's forced unlock evaporating mid-session. The
        // effect was that **signing out re-granted Pro, the chart, 9999 credits and 25
        // compatibility reports** — so the next account to sign in on that device started
        // with every paid surface already open, which is exactly the "new accounts get
        // everything unlocked" report. Worse, the grant is persisted and
        // `debugEntitlementsForced` then blocks [setPremium] from ever revoking it, so no
        // amount of reconciliation against RevenueCat put it back.
        //
        // A tester who wants everything open again taps it again in the Admin Panel. That is
        // one tap, against a bug that made every fresh account look like a paying one.
        setDebugForceEntitlements(false)

        // The next account must load its own namespace rather than keep this one's in memory.
        loadedScope = null
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // DEBUG ENTITLEMENT OVERRIDES
    //
    // Everything below is inert unless AdminAccess.allowed() (debug build, or an allow-listed
    // admin account in a release build). That guard is the whole
    // point: the rest of this file is careful that entitlement can only ever come from
    // a RevenueCat receipt, and an unguarded "grant me everything" entry point would
    // undo all of it for anyone who unzipped a shipped APK and found the method. The
    // Admin Panel that calls these is itself debug-gated, so this is the second of two
    // independent locks, not the only one.
    // ─────────────────────────────────────────────────────────────────────────────

    /** Test compatibility reports for a tester who will never spend a real allowance. */
    private const val DEBUG_COMPAT_REPORTS = 25

    /** Enough credits that no ask flow can run dry during a testing session. */
    private const val DEBUG_WALLET_TOKENS = 9999

    /**
     * Open every paid surface at once: Orbitara Pro, the natal chart and its PDF,
     * compatibility reports, and a full credit wallet.
     *
     * Deliberately grants the chart separately from Pro rather than folding it in. The
     * chart is its own purchase and is never part of the subscription, so a test mode
     * that granted it *through* premium would hide exactly the bug where some screen
     * wrongly treats a subscriber as a chart owner.
     */
    fun debugUnlockEverything() {
        if (!com.orbitara.astrology.utils.AdminAccess.allowed()) return
        setDebugForceEntitlements(true)
        isPremiumUser.value = true
        natalChartUnlocked.value = true
        forecast2027Unlocked.value = true
        questionsRemaining.intValue = DEBUG_WALLET_TOKENS
        persist()
        debugResetCompatibilityUsage()
        debugSetCompatibilityExtraCredits(DEBUG_COMPAT_REPORTS)
    }

    /**
     * Put the account back to a brand-new free one, so the paywalls can be tested from
     * the other side. Clears the test credits but leaves any genuinely purchased
     * transaction in the ledger.
     */
    fun debugLockEverything() {
        if (!com.orbitara.astrology.utils.AdminAccess.allowed()) return
        setDebugForceEntitlements(false)
        isPremiumUser.value = false
        natalChartUnlocked.value = false
        forecast2027Unlocked.value = false
        questionsRemaining.intValue = FREE_STARTING_QUESTIONS
        persist()
        debugResetCompatibilityUsage()
        debugSetCompatibilityExtraCredits(0)
    }

    /** Orbitara Pro on its own — palmistry, Vastu, unmetered questions, 2 free reports. */
    fun debugSetPremium(value: Boolean) {
        if (!com.orbitara.astrology.utils.AdminAccess.allowed()) return
        setDebugForceEntitlements(value)
        isPremiumUser.value = value
        persist()
    }

    /** The one-time natal chart + PDF unlock on its own. Never granted by a subscription. */
    fun debugSetNatalChartUnlocked(value: Boolean) {
        if (!com.orbitara.astrology.utils.AdminAccess.allowed()) return
        natalChartUnlocked.value = value
        persist()
    }

    /** The one-time 2027 Year-Ahead Dossier ($14.99) unlock on its own. */
    fun debugSetForecast2027Unlocked(value: Boolean) {
        if (!com.orbitara.astrology.utils.AdminAccess.allowed()) return
        forecast2027Unlocked.value = value
        persist()
    }

    /** The one-time Compatibility Blueprint Dossier ($9.99) unlock on its own. Never granted by a subscription. */
    fun debugSetCompatibilityUnlocked(value: Boolean) {
        if (!com.orbitara.astrology.utils.AdminAccess.allowed()) return
        if (value) {
            debugResetCompatibilityUsage()
            debugSetCompatibilityExtraCredits(DEBUG_COMPAT_REPORTS)
        } else {
            debugResetCompatibilityUsage()
            debugSetCompatibilityExtraCredits(0)
        }
    }

    /** Zero the spent-report counter, so the included allowance is available again. */
    fun debugResetCompatibilityUsage() {
        if (!com.orbitara.astrology.utils.AdminAccess.allowed()) return
        writeCompatibilityReportsUsed(0)
    }

    /**
     * Hold exactly [count] test report credits, on top of anything actually purchased.
     *
     * Writes both halves of the record: synthetic entries into the credited-transaction set
     * a real purchase uses, and the resulting balance into the granted total. Only the
     * synthetic entries are rewritten — a real receipt in the set is preserved, so switching
     * test mode off never destroys a purchase made on the same device.
     *
     * This is the one caller allowed to *lower* the total, which is why it writes directly
     * instead of going through [raiseCompatibilityGrantTotal]: turning test mode off has to
     * actually take the test reports away, or the panel's switch would be one-way. The floor
     * it lands on is the number of genuine receipts, since those stay in the set.
     */
    fun debugSetCompatibilityExtraCredits(count: Int) {
        if (!com.orbitara.astrology.utils.AdminAccess.allowed()) return
        val context = appContext ?: return
        val prefs = getPrefs(context)
        val key = scopedKey(KEY_COMPAT_CREDITED_TXNS)
        val purchased = (prefs.getStringSet(key, emptySet()) ?: emptySet())
            .filterNot { it.startsWith(DEBUG_TXN_PREFIX) }
        val synthetic = (0 until count.coerceAtLeast(0)).map { "$DEBUG_TXN_PREFIX$it" }
        val updated = (purchased + synthetic).toSet()
        prefs.edit().putStringSet(key, updated).apply()
        writeCompatibilityGrantTotal(updated.size)
    }

    private fun setDebugForceEntitlements(value: Boolean) {
        debugForceEntitlements.value = value
        val context = appContext ?: return
        getPrefs(context).edit()
            .putBoolean(KEY_DEBUG_FORCE_ENTITLEMENTS, value)
            .apply()
    }
}
