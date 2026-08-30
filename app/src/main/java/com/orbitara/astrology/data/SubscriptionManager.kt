package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.time.LocalDate
import java.time.YearMonth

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
     * High-conversion psychological paywall presenting the calculated Destiny Blueprint,
     * the Curiosity Gap (Zeigarnik Effect), and the 70% Welcome Grant.
     */
    data class DestinyBlueprint(
        val discountPercent: Int = 70,
        val house: Int? = null
    ) : PaywallContext()
}

object SubscriptionManager {
    private const val PREFS_NAME = "cosmic_subscription_prefs"
    private const val KEY_WALLET_TOKENS = "wallet_tokens"
    private const val KEY_IS_PREMIUM = "is_premium"
    private const val KEY_LAST_GRANTED_PERIOD = "last_granted_period"
    private const val KEY_PREMIUM_USAGE_DATE = "premium_usage_date"
    private const val KEY_PREMIUM_USAGE_COUNT = "premium_usage_count"
    private const val KEY_NATAL_CHART_UNLOCKED = "natal_chart_unlocked"
    private const val KEY_COMPAT_REPORTS_USED = "compat_reports_used"
    private const val KEY_COMPAT_CREDITED_TXNS = "compat_credited_txns"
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
    private const val FREE_STARTING_TOKENS = 150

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
     * Extra compatibility reports, beyond the [PREMIUM_COMPATIBILITY_REPORTS] a
     * subscription includes. A consumable: the user can buy it repeatedly.
     *
     * RevenueCat reports consumables as entries in `nonSubscriptionTransactions` rather
     * than as an active entitlement, so the grant is driven off the transaction count —
     * see [creditCompatibilityPurchases]. Price comes from the store, as above.
     */
    const val COMPAT_REPORT_PRODUCT_ID = "orbitara_compatibility_report"

    /** Compatibility reports a subscription includes, before the per-report price applies. */
    const val PREMIUM_COMPATIBILITY_REPORTS = 2

    /**
     * The Orbitara Pro monthly credit allowance.
     *
     * ## One number, and why there used to be two
     *
     * This replaces a pair — `PREMIUM_MONTHLY_CREDITS = 300` and
     * `PREMIUM_ANNUAL_MONTHLY_CREDITS = 360` — selected at grant time by string-matching the
     * RevenueCat product identifier for "annual"/"yearly"/"year" in
     * `BillingManager.monthlyCreditAllowanceFor`. That inference was load-bearing and could
     * not be relied on: a Play base-plan id that says `p1y` rather than `annual`, or a
     * dashboard rename, silently downgraded an annual subscriber to the monthly figure. The
     * paywall meanwhile advertised "up to 360", so the app was making a promise whose delivery
     * depended on a substring search. Under-granting a subscriber is a refund request with a
     * delay on it, and it is not detectable from any metric.
     *
     * A single allowance makes the promise and the grant the same fact. It is also the honest
     * shape of the offer: what the annual plan buys is a lower monthly price, not a different
     * product.
     *
     * ## What this number is actually for
     *
     * Not for asking questions. Pro is unmetered — [decrementTokens] returns true for a
     * subscriber without touching the wallet, and `StreakManager.restoreStreak` is free for
     * them too — so a subscriber can ask without limit and never spend a credit. That is the
     * entitlement the paywall sells and it is not changing.
     *
     * The allowance matters because **credits do not expire and are not revoked when a
     * subscription lapses.** A member who subscribes for six months accumulates a balance they
     * keep, so the month they decide not to renew they are not cut off — they still have
     * thousands of credits' worth of questions in hand. That is a real, checkable benefit, and
     * it is the only claim about these credits that is true for a subscriber. Anything the UI
     * says about them has to be that claim; see the KDoc on `PremiumScreen`'s feature rows.
     *
     * ## Authority
     *
     * This constant exists so the *display* has a number to show. It is **not** what grants
     * credits. The server grants, in `getAccountState`, keyed on a persisted calendar period —
     * see the note on [grantMonthlyPremiumCredits] for why the client granting as well was the
     * cause of the "my credits went up on their own" reports. Keep this value in step with
     * `PREMIUM_MONTHLY_CREDITS` in backend/functions/index.js; the backend is the one that pays.
     */
    const val PREMIUM_WEEKLY_CREDITS = 100
    const val PREMIUM_MONTHLY_CREDITS = 420
    const val PREMIUM_ANNUAL_CREDITS = 1500

    const val PRO_WEEKLY_PRODUCT_ID = "orbitara_pro_weekly"
    const val PRO_MONTHLY_PRODUCT_ID = "orbitara_pro_monthly"
    const val PRO_ANNUAL_PRODUCT_ID = "orbitara_pro_annual"

    /**
     * Fair-use reference point for premium, in questions per day. Premium is never
     * metered and never blocked — this exists only so abnormal automated usage is
     * observable. Crossing it changes nothing for the user.
     */
    const val PREMIUM_FAIR_USE_DAILY_QUESTIONS = 100

    var walletTokens = mutableIntStateOf(FREE_STARTING_TOKENS)
        private set
    var isPremiumUser = mutableStateOf(false)
        private set
    val isProUser get() = isPremiumUser

    var showProCelebrationScreen = mutableStateOf(false)
    var celebrationPlanTitle = mutableStateOf("Orbitara Pro")
    var celebrationCreditsGranted = mutableIntStateOf(PREMIUM_ANNUAL_CREDITS)

    fun showCelebration(planTitle: String = "Orbitara Pro", credits: Int = PREMIUM_ANNUAL_CREDITS) {
        celebrationPlanTitle.value = planTitle
        celebrationCreditsGranted.intValue = credits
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
     * The `BuildConfig.DEBUG` term is what keeps this from being an entitlement bypass:
     * the flag cannot be set in a release build, and is not even read there.
     */
    val debugEntitlementsForced: Boolean
        get() = com.orbitara.astrology.BuildConfig.DEBUG && debugForceEntitlements.value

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

    /**
     * Compatibility reports the user has revealed, and the extra ones they have paid for.
     *
     * Reports are counted rather than gated by an entitlement because the allowance is a
     * quantity: a subscription includes [PREMIUM_COMPATIBILITY_REPORTS], and after that
     * each one is bought individually. Both are snapshot state so the matcher's footer
     * recomposes the moment a purchase lands.
     */
    var compatibilityReportsUsed = mutableIntStateOf(0)
        private set
    var compatibilityExtraCredits = mutableIntStateOf(0)
        private set

    /** Reports the user may still open right now. Zero means the paywall. */
    val compatibilityReportsRemaining: Int
        get() = (compatibilityReportsTotal - compatibilityReportsUsed.intValue).coerceAtLeast(0)

    /**
     * The whole allowance this account holds: what the subscription includes plus every extra
     * report bought outright.
     *
     * Exposed so the matcher can show a meter — "1 / 2 full reports used" — rather than only a
     * remaining count. A bare "1 left" does not tell a reader what the limit is, so the moment
     * it reaches zero the paywall reads as a surprise; a used/total pair makes the ceiling
     * legible from the first run.
     */
    val compatibilityReportsTotal: Int
        get() {
            val included = if (isPremiumUser.value) PREMIUM_COMPATIBILITY_REPORTS else 0
            return included + compatibilityExtraCredits.intValue
        }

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
     * The compatibility report paywall. Separate again, and for the same reason: what it
     * sells depends on who is looking at it. A free user is being sold the subscription
     * (which carries [PREMIUM_COMPATIBILITY_REPORTS] reports); a subscriber who has spent
     * their allowance is being sold one more report at the store's own price.
     * One flag, two offers, decided by [isPremiumUser] at the moment it opens.
     */
    var showCompatibilityPaywall = mutableStateOf(false)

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
        } catch (e: Exception) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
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
        // Not read at all in a release build, so a stored `true` left behind by a debug
        // install can never carry over into a shipped one.
        if (com.orbitara.astrology.BuildConfig.DEBUG) {
            debugForceEntitlements.value = prefs.getBoolean(KEY_DEBUG_FORCE_ENTITLEMENTS, false)
        }
        reloadAccountLedger()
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
        if (loadedScope != scope) {
            walletTokens.intValue = prefs.getInt("${scope}__$KEY_WALLET_TOKENS", FREE_STARTING_TOKENS)
                .coerceAtLeast(0)
            isPremiumUser.value = prefs.getBoolean("${scope}__$KEY_IS_PREMIUM", false)
            natalChartUnlocked.value = prefs.getBoolean("${scope}__$KEY_NATAL_CHART_UNLOCKED", false)
            deepAnalysisEnabled.value = prefs.getBoolean("${scope}__$KEY_DEEP_ANALYSIS", false)
            loadedScope = scope
        }

        compatibilityReportsUsed.intValue = prefs.getInt(scopedKey(KEY_COMPAT_REPORTS_USED), 0)
        compatibilityExtraCredits.intValue =
            prefs.getStringSet(scopedKey(KEY_COMPAT_CREDITED_TXNS), emptySet())?.size ?: 0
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
            .putInt(writeKey(KEY_WALLET_TOKENS), walletTokens.intValue)
            .putBoolean(writeKey(KEY_IS_PREMIUM), isPremiumUser.value)
            .putBoolean(writeKey(KEY_NATAL_CHART_UNLOCKED), natalChartUnlocked.value)
            .putBoolean(writeKey(KEY_DEEP_ANALYSIS), deepAnalysisEnabled.value)
            .apply()
    }

    fun setWalletTokens(tokens: Int) {
        walletTokens.intValue = tokens.coerceAtLeast(0)
        persist()
    }

    internal fun applyAuthoritativeState(state: AccountState) {
        walletTokens.intValue = state.credits.coerceAtLeast(0)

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

        val included = if (state.isPremium) PREMIUM_COMPATIBILITY_REPORTS else 0
        if (state.compatibilityReportsRemaining >= included) {
            compatibilityReportsUsed.intValue = 0
            compatibilityExtraCredits.intValue = state.compatibilityReportsRemaining - included
        } else {
            compatibilityReportsUsed.intValue = included - state.compatibilityReportsRemaining
            compatibilityExtraCredits.intValue = 0
        }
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
    fun decrementTokens(amount: Int = QUESTION_COST): Boolean {
        if (isPremiumUser.value) {
            recordPremiumQuestion()
            return true
        }
        return if (walletTokens.intValue >= amount) {
            walletTokens.intValue -= amount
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

    fun addTokens(amount: Int) {
        setWalletTokens(walletTokens.intValue + amount)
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
        // It ran `addTokens(500)` behind a local `pro_welcome_bonus_granted` flag. The server
        // knew nothing about it, and `handleCustomerInfo` ends by calling
        // `BackendApiClient.refreshAccountState`, whose response goes through
        // [applyAuthoritativeState] and *assigns* `walletTokens = state.credits`. So the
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
        compatibilityReportsUsed.intValue += 1
        val context = appContext ?: return true
        getPrefs(context).edit()
            .putInt(scopedKey(KEY_COMPAT_REPORTS_USED), compatibilityReportsUsed.intValue)
            .apply()
        return true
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
        val result = BackendApiClient.consumeCompatibilityReport()
            ?: return CompatibilityConsumeStatus.TEMPORARY_FAILURE
        return if (result.consumed) {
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

        // The ledger is the balance. Keeping a separate running total meant a crash between
        // the two writes left them disagreeing with no way to tell which was right;
        // deriving the balance from the ledger's size makes that state unrepresentable.
        val updated = credited + fresh
        prefs.edit().putStringSet(key, updated).apply()
        compatibilityExtraCredits.intValue = updated.size
        return fresh.size
    }

    /**
     * Grant the monthly premium allowance, at most once per period.
     *
     * Idempotent by construction: the granted period is persisted and compared before
     * granting, so this is safe to call on every app launch, every entitlement refresh,
     * and every `handleCustomerInfo` callback. Neither missed nor doubled.
     *
     * [periodId] is a calendar month ("2026-08") rather than a RevenueCat transaction
     * date, so annual subscribers receive credits every month — not once a year — and
     * monthly renewals need no webhook to be detected.
     *
     * The granted period is stored per account and survives sign-out, so the allowance
     * cannot be re-collected by signing out and signing back in.
     *
     * @return true if credits were granted by this call.
     */
    fun grantMonthlyPremiumCredits(
        periodId: String = YearMonth.now().toString(),
        @Suppress("UNUSED_PARAMETER") amount: Int = PREMIUM_MONTHLY_CREDITS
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
        //     `addTokens(amount)` on the local wallet.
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
        // This function is kept, rather than deleted, for two reasons. It is the marker that
        // stops a future change from reintroducing a second grant here, and its persisted
        // period is still worth writing: it is what lets the UI say "next top-up in N days"
        // without a network call. It returns false always now — nothing was granted by this
        // call, because nothing is granted by this side of the wire.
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
        walletTokens.intValue = FREE_STARTING_TOKENS
        isPremiumUser.value = false
        natalChartUnlocked.value = false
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
                .putInt(writeKey(KEY_WALLET_TOKENS), walletTokens.intValue)
                .putBoolean(writeKey(KEY_IS_PREMIUM), false)
                .putBoolean(writeKey(KEY_NATAL_CHART_UNLOCKED), false)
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
    // Everything below is inert unless BuildConfig.DEBUG. That guard is the whole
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
        if (!com.orbitara.astrology.BuildConfig.DEBUG) return
        setDebugForceEntitlements(true)
        isPremiumUser.value = true
        natalChartUnlocked.value = true
        walletTokens.intValue = DEBUG_WALLET_TOKENS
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
        if (!com.orbitara.astrology.BuildConfig.DEBUG) return
        setDebugForceEntitlements(false)
        isPremiumUser.value = false
        natalChartUnlocked.value = false
        walletTokens.intValue = FREE_STARTING_TOKENS
        persist()
        debugResetCompatibilityUsage()
        debugSetCompatibilityExtraCredits(0)
    }

    /** Orbitara Pro on its own — palmistry, Vastu, unmetered questions, 2 free reports. */
    fun debugSetPremium(value: Boolean) {
        if (!com.orbitara.astrology.BuildConfig.DEBUG) return
        setDebugForceEntitlements(value)
        isPremiumUser.value = value
        persist()
    }

    /** The one-time natal chart + PDF unlock on its own. Never granted by a subscription. */
    fun debugSetNatalChartUnlocked(value: Boolean) {
        if (!com.orbitara.astrology.BuildConfig.DEBUG) return
        natalChartUnlocked.value = value
        persist()
    }

    /** Zero the spent-report counter, so the included allowance is available again. */
    fun debugResetCompatibilityUsage() {
        if (!com.orbitara.astrology.BuildConfig.DEBUG) return
        compatibilityReportsUsed.intValue = 0
        val context = appContext ?: return
        getPrefs(context).edit()
            .putInt(scopedKey(KEY_COMPAT_REPORTS_USED), 0)
            .apply()
    }

    /**
     * Hold exactly [count] test report credits, on top of anything actually purchased.
     *
     * Writes into the same credited-transaction ledger a real purchase uses, because that
     * ledger's size *is* the balance. Only the synthetic entries are rewritten — a real
     * receipt in the set is preserved, so switching test mode off never destroys a
     * purchase made on the same device.
     */
    fun debugSetCompatibilityExtraCredits(count: Int) {
        if (!com.orbitara.astrology.BuildConfig.DEBUG) return
        val context = appContext ?: return
        val prefs = getPrefs(context)
        val key = scopedKey(KEY_COMPAT_CREDITED_TXNS)
        val purchased = (prefs.getStringSet(key, emptySet()) ?: emptySet())
            .filterNot { it.startsWith(DEBUG_TXN_PREFIX) }
        val synthetic = (0 until count.coerceAtLeast(0)).map { "$DEBUG_TXN_PREFIX$it" }
        val updated = (purchased + synthetic).toSet()
        prefs.edit().putStringSet(key, updated).apply()
        compatibilityExtraCredits.intValue = updated.size
    }

    private fun setDebugForceEntitlements(value: Boolean) {
        debugForceEntitlements.value = value
        val context = appContext ?: return
        getPrefs(context).edit()
            .putBoolean(KEY_DEBUG_FORCE_ENTITLEMENTS, value)
            .apply()
    }
}
