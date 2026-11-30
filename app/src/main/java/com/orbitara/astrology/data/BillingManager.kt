package com.orbitara.astrology.data

import android.app.Activity
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.EntitlementInfo
import com.revenuecat.purchases.EntitlementInfos
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PeriodType
import com.revenuecat.purchases.ProductType
import com.revenuecat.purchases.interfaces.GetStoreProductsCallback
import com.revenuecat.purchases.models.StoreProduct
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback
import com.revenuecat.purchases.interfaces.LogInCallback
import com.revenuecat.purchases.interfaces.ReceiveOfferingsCallback
import com.revenuecat.purchases.models.StoreTransaction
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.interfaces.PurchaseCallback
import com.revenuecat.purchases.PurchaseParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import kotlin.coroutines.resume

internal data class BillingAccount(val owner: String, val epoch: Int) {
    fun isCurrent(): Boolean =
        AccountScopedData.epoch.intValue == epoch && AuthManager.getCurrentUser()?.uid == owner
}

internal enum class QuestionBalanceCheck { READY, PENDING, UNAVAILABLE }

internal fun activeProEntitlement(entitlements: EntitlementInfos, identifiers: List<String>): EntitlementInfo? =
    identifiers.firstNotNullOfOrNull { entitlements.active[it] }
        ?: entitlements.active.values.firstOrNull { it.expirationDate != null }

/**
 * Outcome of the most recent billing operation, so the UI can report success and
 * failure instead of silently doing nothing.
 *
 * Every RevenueCat callback in this class previously had an empty `onError` body, which
 * meant a declined card, an unconfigured product, or a network failure all looked
 * identical to the user: the button did nothing at all.
 */
sealed interface PurchaseResult {
    /** Nothing in flight; nothing to report. */
    data object Idle : PurchaseResult

    /** A purchase or restore is running. Screens use this to disable their buttons. */
    data object InProgress : PurchaseResult

    /**
     * Purchase completed. [creditsGranted] is 0 for subscription purchases.
     *
     * [deliveryPending] marks the case where the receipt is verified but the entitlement has
     * not landed yet — a real success whose effect is still in flight, which happens when the
     * backend is unreachable at the moment of purchase. It is a flag rather than something a
     * screen infers from [message], because both this and the genuinely-already-reconciled
     * case arrive as a Success with `creditsGranted == 0`, and the two need opposite copy:
     * telling a buyer their "balance is up to date" when the credits have not arrived is a
     * false confirmation on the one path where money has already left their account.
     */
    data class Success(
        val message: String,
        val creditsGranted: Int = 0,
        val deliveryPending: Boolean = false,
    ) : PurchaseResult

    /** The user backed out. Not an error — screens should not show an alert for this. */
    data object Cancelled : PurchaseResult

    /** Something failed. [message] is safe to display. */
    data class Error(val message: String) : PurchaseResult
}

class BillingManager(context: Context) {

    /**
     * Application context. This class is held by [SubscriptionManager] for the life of
     * the process, so it must never retain an Activity — doing so leaks the Activity
     * and leaves a stale reference behind after configuration change.
     */
    private val appContext: Context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * The Activity to launch billing flows from, held weakly and refreshed by
     * [attachActivity]. Weak so a destroyed Activity can still be collected, and
     * re-attached so the reference is never stale across recreation.
     */
    private var activityRef: WeakReference<Activity?> = WeakReference(null)

    private val _isBillingClientReady = MutableStateFlow(true) // RevenueCat handles its own readiness
    val isBillingClientReady: StateFlow<Boolean> = _isBillingClientReady.asStateFlow()

    private val _premiumProductDetails = MutableStateFlow<StoreProduct?>(null)
    val premiumProductDetails: StateFlow<StoreProduct?> = _premiumProductDetails.asStateFlow()

    private val _yearlyProductDetails = MutableStateFlow<StoreProduct?>(null)
    val yearlyProductDetails: StateFlow<StoreProduct?> = _yearlyProductDetails.asStateFlow()

    private val _weeklyProductDetails = MutableStateFlow<StoreProduct?>(null)
    val weeklyProductDetails: StateFlow<StoreProduct?> = _weeklyProductDetails.asStateFlow()

    private val _allPackages = MutableStateFlow<List<StoreProduct>>(emptyList())
    val allPackages: StateFlow<List<StoreProduct>> = _allPackages.asStateFlow()

    /**
     * The one-time natal chart unlock, resolved from RevenueCat.
     *
     * Null until offerings load, or if the product is not configured in the dashboard. The
     * unlock page reads [Package.product]'s localised price from this rather than printing
     * a hardcoded "$7.99", so a user in India sees rupees and a repricing needs no release.
     */
    private val _natalChartPackage = MutableStateFlow<StoreProduct?>(null)
    val natalChartPackage: StateFlow<StoreProduct?> = _natalChartPackage.asStateFlow()

    /**
     * The extra compatibility report, resolved from RevenueCat. Same reason as
     * [natalChartPackage] for reading the price off the package: the paywall prints the
     * localised store price, not a hardcoded "$5".
     */
    private val _compatibilityReportPackage = MutableStateFlow<StoreProduct?>(null)

    /** The one-time "Your 2027" report, resolved from RevenueCat, for its localised price. */
    private val _forecast2027Package = MutableStateFlow<StoreProduct?>(null)
    val forecast2027Package: StateFlow<StoreProduct?> = _forecast2027Package.asStateFlow()
    val compatibilityReportPackage: StateFlow<StoreProduct?> = _compatibilityReportPackage.asStateFlow()

    /** One extra change of "your person" (consumable), for its localised store price. */
    private val _partnerChangePackage = MutableStateFlow<StoreProduct?>(null)
    val partnerChangePackage: StateFlow<StoreProduct?> = _partnerChangePackage.asStateFlow()

    /**
     * Resolved credit-pack packages, keyed by [CreditPack.productId].
     *
     * Resolved once when offerings load, rather than by a fresh `getOfferings` call inside
     * every purchase. The old shape fetched the catalogue again on each tap and searched only
     * `offerings.current`, so the buy screen could not tell an unavailable pack from an
     * unfetched one and had to render "Fetching…" or "Unavailable" by guessing from a
     * separate flag.
     */
    private val _creditPackages = MutableStateFlow<Map<String, StoreProduct>>(emptyMap())
    val creditPackages: StateFlow<Map<String, StoreProduct>> = _creditPackages.asStateFlow()

    data class PurchaseState(
        val surface: AnalyticsManager.PaywallSurface? = null,
        val result: PurchaseResult = PurchaseResult.Idle,
        val owner: String? = null,
        val ownerEpoch: Int? = null,
        internal val askProStartEvent: String? = null,
    )

    private val _purchaseState = MutableStateFlow(PurchaseState())
    val purchaseState: StateFlow<PurchaseState> = _purchaseState.asStateFlow()
    private var pendingProAccount by mutableStateOf<BillingAccount?>(null)
    internal val isProActivationPending: Boolean
        get() = pendingProAccount?.isCurrent() == true

    /** True once offerings have loaded, so screens can tell "loading" from "unavailable". */
    private val _offeringsLoaded = MutableStateFlow(false)
    val offeringsLoaded: StateFlow<Boolean> = _offeringsLoaded.asStateFlow()

    /** True while an offerings fetch is in flight, so a retry button can show progress. */
    private val _offeringsRefreshing = MutableStateFlow(false)
    val offeringsRefreshing: StateFlow<Boolean> = _offeringsRefreshing.asStateFlow()

    init {
        refreshOfferings()
        scope.launch {
            FirebaseAuthTokenProvider.uid()?.let(::bindToUser)
            BackendApiClient.refreshAccountState(reconcilePurchases = true)
        }

        // Restore/Check current status. Guarded for the same reason as refreshOfferings():
        // `Purchases.sharedInstance` throws when configure() was skipped for a missing key.
        if (Purchases.isConfigured) {
            Purchases.sharedInstance.getCustomerInfo(object : ReceiveCustomerInfoCallback {
                override fun onReceived(customerInfo: CustomerInfo) {
                    handleCustomerInfo(customerInfo)
                }

                override fun onError(error: PurchasesError) {
                    // Startup entitlement check. Deliberately not surfaced: the user did not
                    // ask for anything yet, and locally persisted premium state still stands.
                }
            })
        }
    }

    /** Called from the Activity's onCreate/onResume so billing flows have a live host. */
    fun attachActivity(activity: Activity) {
        activityRef = WeakReference(activity)
    }

    /** Called from the Activity's onDestroy. Only clears if it still owns the reference. */
    fun detachActivity(activity: Activity) {
        if (activityRef.get() === activity) activityRef.clear()
    }

    private fun currentActivity(): Activity? = activityRef.get()?.takeIf { !it.isFinishing }

    fun consumePurchaseResult() {
        if (_purchaseState.value.result != PurchaseResult.InProgress) _purchaseState.value = PurchaseState()
    }

    /**
     * Mark a purchase as starting on [surface].
     *
     * The surface is recorded before the result so that a collector reading both in one
     * recomposition can never see `InProgress` attributed to the previous surface.
     */
    private fun beginPurchase(surface: AnalyticsManager.PaywallSurface, account: BillingAccount? = null) {
        _purchaseState.value = PurchaseState(surface, PurchaseResult.InProgress, account?.owner, account?.epoch)
    }

    /** Report a failure that happened before the store was ever reached. */
    private fun failBeforeCheckout(
        surface: AnalyticsManager.PaywallSurface,
        message: String,
    ) {
        val account = if (surface == AnalyticsManager.PaywallSurface.CreditPack) billingAccount() else null
        _purchaseState.value = PurchaseState(surface, PurchaseResult.Error(message), account?.owner, account?.epoch)
    }

    /**
     * Re-verify entitlement against the store, and re-fetch the catalogue if it is missing.
     *
     * Called when the app returns to the foreground. Before this existed, entitlement was
     * reconciled only in `init` — that is, once per process — plus on purchase and restore. Three
     * consequences, all of which look like bugs in the paywall rather than in the refresh policy:
     *
     * 1. **A purchase that completes while the app is backgrounded was never noticed.** Play can
     *    finish a transaction after the user leaves for a bank authentication step or a payment
     *    method fix; on return, the app still showed the paywall for something they had just paid
     *    for. Nothing retried until the process died.
     * 2. **A cancellation or refund persisted until the next cold start.** Since the entitlement
     *    cache is now read on launch (see `SubscriptionManager.initialize`), a process that stays
     *    alive for days would keep serving Pro after it lapsed.
     * 3. **A failed first offerings fetch was permanent.** A user who opened the app offline, went
     *    to settings to enable data, and came back still saw "unavailable" on every purchase
     *    surface.
     *
     * Cheap to call: RevenueCat serves `getCustomerInfo` from its own cache within a short window,
     * and offerings are only re-fetched when a package is actually missing — so a warm resume
     * costs nothing.
     */
    fun refreshEntitlements() {
        if (!Purchases.isConfigured) return

        // Only re-fetch the catalogue when something is genuinely absent. Refreshing
        // unconditionally on every resume would be a network call per foreground for a catalogue
        // that changes at the pace of a dashboard edit.
        if (_premiumProductDetails.value == null ||
            _natalChartPackage.value == null ||
            _compatibilityReportPackage.value == null ||
            _forecast2027Package.value == null ||
            _partnerChangePackage.value == null ||
            _yearlyProductDetails.value == null ||
            _creditPackages.value.size < CreditCatalog.packs.size
        ) {
            refreshOfferings()
        }

        Purchases.sharedInstance.getCustomerInfo(object : ReceiveCustomerInfoCallback {
            override fun onReceived(customerInfo: CustomerInfo) {
                handleCustomerInfo(customerInfo)
            }

            override fun onError(error: PurchasesError) {
                // Silent, deliberately. The user did not ask for this and the locally cached
                // entitlement still stands; surfacing a store error on every offline resume would
                // train people to dismiss errors that matter.
            }
        })
    }

    fun bindToUser(uid: String) {
        if (!Purchases.isConfigured || uid.isBlank()) return
        if (Purchases.sharedInstance.appUserID == uid) return
        Purchases.sharedInstance.logIn(uid, object : LogInCallback {
            override fun onReceived(customerInfo: CustomerInfo, created: Boolean) {
                handleCustomerInfo(customerInfo)
                // Pro belongs to the account: once the store knows who this is (a new phone,
                // a reinstall, a purchase made before signing in), the server re-reads it now
                // rather than at the next launch.
                scope.launch { BackendApiClient.refreshAccountState(reconcilePurchases = true) }
            }

            override fun onError(error: PurchasesError) = Unit
        })
    }

    suspend fun logOutCurrentUser() {
        if (!Purchases.isConfigured || Purchases.sharedInstance.isAnonymous) return
        suspendCancellableCoroutine { continuation ->
            Purchases.sharedInstance.logOut(object : ReceiveCustomerInfoCallback {
                override fun onReceived(customerInfo: CustomerInfo) {
                    if (continuation.isActive) continuation.resume(Unit)
                }

                override fun onError(error: PurchasesError) {
                    if (continuation.isActive) continuation.resume(Unit)
                }
            })
        }
    }

    /**
     * Re-fetch the store catalogue.
     *
     * Public, and that is the point. This used to be private and called only from `init`,
     * which meant a single failed fetch was permanent for the life of the process: a cold
     * start with no connection left every package null, `offeringsLoaded` true, and every
     * paywall in the app stuck saying the product was unavailable until the user killed and
     * relaunched. Nothing retried, and there was no way for the UI to ask.
     *
     * That is the highest-value repair in this layer because of *when* it fails. A user who
     * opens the app on mobile data in a lift, taps a locked feature, and is told the purchase
     * is unavailable does not come back to try again — and the store reports no error,
     * because no purchase was ever attempted.
     *
     * Safe to call repeatedly and from any surface: RevenueCat caches offerings, so a call
     * that follows a successful fetch is answered locally.
     */
    fun refreshOfferings() {
        // CosmicApplication skips Purchases.configure entirely when REVENUECAT_API_KEY is
        // absent, and `Purchases.sharedInstance` throws rather than returning null in that
        // state. This runs from `init`, so without the guard a build with no billing key
        // crashed on startup instead of simply having no store. Marked loaded so the
        // paywalls say something truthful rather than spinning forever.
        if (!Purchases.isConfigured) {
            _offeringsLoaded.value = true
            _offeringsRefreshing.value = false
            return
        }
        _offeringsRefreshing.value = true
        Purchases.sharedInstance.getOfferings(object : ReceiveOfferingsCallback {
            override fun onReceived(offerings: Offerings) {
                if (com.orbitara.astrology.BuildConfig.DEBUG) {
                    val allOfferingIds = offerings.all.keys.joinToString()
                    val currentId = offerings.current?.identifier ?: "(none)"
                    val allPkgIds = offerings.all.values
                        .flatMap { it.availablePackages }
                        .joinToString { "${it.identifier}:${it.product.id}" }
                    android.util.Log.d("BillingManager",
                        "Offerings received — current=$currentId all=[$allOfferingIds] " +
                        "packages=[$allPkgIds]")
                }
                // Resolve each tier by its stable product ID across every offering first.
                // Package position is a dashboard convenience, not an entitlement contract:
                // a custom package or a plan moved out of `current` must not silently remove
                // that tier from the paywall.
                val premiumPackage = findPackage(
                    offerings,
                    SubscriptionManager.PRO_MONTHLY_PRODUCT_ID,
                ) ?: offerings.current?.monthly
                    ?: offerings.all.values.flatMap { it.availablePackages }
                        .firstOrNull { it.packageType == com.revenuecat.purchases.PackageType.MONTHLY }
                val yearlyPackage = findPackage(
                    offerings,
                    SubscriptionManager.PRO_ANNUAL_PRODUCT_ID,
                ) ?: offerings.current?.annual
                    ?: offerings.all.values.flatMap { it.availablePackages }
                        .firstOrNull { it.packageType == com.revenuecat.purchases.PackageType.ANNUAL }
                val weeklyPackage = findPackage(
                    offerings,
                    SubscriptionManager.PRO_WEEKLY_PRODUCT_ID,
                ) ?: offerings.current?.weekly
                    ?: offerings.all.values.flatMap { it.availablePackages }
                        .firstOrNull { it.packageType == com.revenuecat.purchases.PackageType.WEEKLY }

                _premiumProductDetails.value = premiumPackage?.product
                _yearlyProductDetails.value = yearlyPackage?.product
                _weeklyProductDetails.value = weeklyPackage?.product
                _natalChartPackage.value =
                    findPackage(offerings, SubscriptionManager.NATAL_CHART_PRODUCT_ID)?.product
                _compatibilityReportPackage.value =
                    findPackage(offerings, SubscriptionManager.COMPAT_REPORT_PRODUCT_ID)?.product
                _forecast2027Package.value =
                    findPackage(offerings, SubscriptionManager.FORECAST_2027_PRODUCT_IDS)?.product
                _partnerChangePackage.value =
                    findPackage(offerings, SubscriptionManager.PARTNER_CHANGE_PRODUCT_ID)?.product
                if (com.orbitara.astrology.BuildConfig.DEBUG) {
                    android.util.Log.d("BillingManager",
                        "Resolved: natalChart=${_natalChartPackage.value?.id ?: "NULL"} " +
                        "compat=${_compatibilityReportPackage.value?.id ?: "NULL"} " +
                        "forecast2027=${_forecast2027Package.value?.id ?: "NULL"} " +
                        "premium=${_premiumProductDetails.value?.id ?: "NULL"} " +
                        "yearly=${_yearlyProductDetails.value?.id ?: "NULL"}")
                }
                // Credit packs resolved the same way as the other one-time products.
                //
                // These were previously looked up in `offerings.current` only, at purchase
                // time, while the chart and report searched every offering. The natural
                // RevenueCat setup puts consumables in their own offering — which makes
                // `current`, the subscription offering, the one place they are not — so a
                // correctly configured dashboard produced "that credit pack isn't available
                // right now" for every pack.
                _creditPackages.value = CreditCatalog.packs.mapNotNull { pack ->
                    findPackage(offerings, pack.productId)?.product?.let { pack.productId to it }
                }.toMap()
                publishAllPlans()
                // Products that exist in Play (and RevenueCat's product list) but were never
                // attached to an offering are still sold. Ask the store for them directly, so a
                // paywall never sits on a null package for a product Play can sell.
                fetchMissingFromStore()
            }

            override fun onError(error: PurchasesError) {
                if (com.orbitara.astrology.BuildConfig.DEBUG) {
                    android.util.Log.e("BillingManager",
                        "Offerings fetch failed: ${error.code} — ${error.message}")
                }
                // Offerings can fail (none configured, dashboard error) while the store itself
                // still answers, so fall through to asking Play for each product directly.
                fetchMissingFromStore()
            }
        })
    }

    private fun publishAllPlans() {
        _allPackages.value = listOfNotNull(
            _yearlyProductDetails.value, _premiumProductDetails.value, _weeklyProductDetails.value,
        ).distinctBy { it.id }
    }

    /**
     * Fills every product the offerings did not provide straight from Google Play through
     * RevenueCat's `getProducts`. The one-time reports, question packs and partner change are
     * set up in Play Console and RevenueCat's product list without being attached to an
     * offering, so an offerings-only lookup left their packages null and every paywall CTA dead.
     */
    private fun fetchMissingFromStore() {
        val forecastIds = SubscriptionManager.FORECAST_2027_PRODUCT_IDS
        val oneTime = buildList {
            if (_natalChartPackage.value == null) add(SubscriptionManager.NATAL_CHART_PRODUCT_ID)
            if (_compatibilityReportPackage.value == null) add(SubscriptionManager.COMPAT_REPORT_PRODUCT_ID)
            if (_forecast2027Package.value == null) addAll(forecastIds)
            if (_partnerChangePackage.value == null) add(SubscriptionManager.PARTNER_CHANGE_PRODUCT_ID)
            CreditCatalog.packs.forEach { if (_creditPackages.value[it.productId] == null) add(it.productId) }
        }
        val subs = buildList {
            if (_weeklyProductDetails.value == null) add(SubscriptionManager.PRO_WEEKLY_PRODUCT_ID)
            if (_premiumProductDetails.value == null) add(SubscriptionManager.PRO_MONTHLY_PRODUCT_ID)
            if (_yearlyProductDetails.value == null) add(SubscriptionManager.PRO_ANNUAL_PRODUCT_ID)
        }
        var pending = (if (oneTime.isNotEmpty()) 1 else 0) + (if (subs.isNotEmpty()) 1 else 0)
        fun done() {
            pending--
            if (pending <= 0) {
                publishAllPlans()
                _offeringsLoaded.value = true
                _offeringsRefreshing.value = false
            }
        }
        if (pending == 0) {
            done()
            return
        }
        fun find(products: List<StoreProduct>, id: String): StoreProduct? =
            products.firstOrNull { it.id.substringBefore(':').equals(id, ignoreCase = true) }
        if (oneTime.isNotEmpty()) {
            Purchases.sharedInstance.getProducts(oneTime, ProductType.INAPP, object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) {
                    if (_natalChartPackage.value == null) _natalChartPackage.value = find(storeProducts, SubscriptionManager.NATAL_CHART_PRODUCT_ID)
                    if (_compatibilityReportPackage.value == null) _compatibilityReportPackage.value = find(storeProducts, SubscriptionManager.COMPAT_REPORT_PRODUCT_ID)
                    if (_forecast2027Package.value == null) _forecast2027Package.value = forecastIds.firstNotNullOfOrNull { find(storeProducts, it) }
                    if (_partnerChangePackage.value == null) _partnerChangePackage.value = find(storeProducts, SubscriptionManager.PARTNER_CHANGE_PRODUCT_ID)
                    val packs = _creditPackages.value.toMutableMap()
                    CreditCatalog.packs.forEach { pack ->
                        if (packs[pack.productId] == null) find(storeProducts, pack.productId)?.let { packs[pack.productId] = it }
                    }
                    _creditPackages.value = packs
                    logResolved("inapp", oneTime, storeProducts)
                    done()
                }

                override fun onError(error: PurchasesError) {
                    logResolved("inapp", oneTime, emptyList(), error)
                    done()
                }
            })
        }
        if (subs.isNotEmpty()) {
            Purchases.sharedInstance.getProducts(subs, ProductType.SUBS, object : GetStoreProductsCallback {
                override fun onReceived(storeProducts: List<StoreProduct>) {
                    if (_weeklyProductDetails.value == null) _weeklyProductDetails.value = find(storeProducts, SubscriptionManager.PRO_WEEKLY_PRODUCT_ID)
                    if (_premiumProductDetails.value == null) _premiumProductDetails.value = find(storeProducts, SubscriptionManager.PRO_MONTHLY_PRODUCT_ID)
                    if (_yearlyProductDetails.value == null) _yearlyProductDetails.value = find(storeProducts, SubscriptionManager.PRO_ANNUAL_PRODUCT_ID)
                    logResolved("subs", subs, storeProducts)
                    done()
                }

                override fun onError(error: PurchasesError) {
                    logResolved("subs", subs, emptyList(), error)
                    done()
                }
            })
        }
    }

    private fun logResolved(kind: String, asked: List<String>, got: List<StoreProduct>, error: PurchasesError? = null) {
        if (com.orbitara.astrology.BuildConfig.DEBUG) {
            android.util.Log.d("BillingManager",
                "store $kind: asked=${asked.joinToString()} got=${got.joinToString { it.id }}" +
                    (error?.let { " error=${it.code}:${it.message}" } ?: ""))
        }
    }

    /**
     * Locate a one-time product across every offering.
     *
     * Searches all offerings rather than only `current`, because the natural way to set
     * these up in RevenueCat is a separate non-subscription offering — making `current`
     * (the subscription offering) the one place they will not be found. Matching is on the
     * product identifier, which is stable, rather than on package position.
     */
    private fun findPackage(offerings: Offerings, candidateIds: List<String>): Package? {
        val everyPackage = offerings.all.values.flatMap { it.availablePackages }
        // 1. Match on product ID (exact or before base-plan suffix)
        for (id in candidateIds) {
            val match = everyPackage.firstOrNull { pkg ->
                pkg.product.id.equals(id, ignoreCase = true) ||
                    pkg.product.id.substringBefore(':').equals(id, ignoreCase = true)
            }
            if (match != null) return match
        }
        // 2. Match on package identifier (in case dashboard configured package identifier instead)
        for (id in candidateIds) {
            val match = everyPackage.firstOrNull { pkg ->
                pkg.identifier.equals(id, ignoreCase = true)
            }
            if (match != null) return match
        }
        return null
    }

    private fun findPackage(offerings: Offerings, productId: String): Package? =
        findPackage(offerings, listOf(productId))

    /**
     * Buy the lifetime natal chart unlock.
     *
     * Separate from [purchaseSubscription] because the success path differs: there is no
     * credit grant and no renewal, and the confirmation copy has to say "yours for good"
     * rather than "welcome to Pro" — a buyer who paid once and is then told they joined a
     * subscription reasonably assumes they have been signed up for recurring charges.
     */
    fun purchaseNatalChart() {
        val surface = AnalyticsManager.PaywallSurface.NatalChart
        val activity = currentActivity()
        if (activity == null) {
            failBeforeCheckout(surface, "Couldn't open checkout. Please reopen the app and try again.")
            return
        }
        val pkg = _natalChartPackage.value
        if (pkg == null) {
            if (com.orbitara.astrology.BuildConfig.DEBUG) {
                android.util.Log.w("BillingManager",
                    "purchaseNatalChart: package is null. " +
                    "Expected product id='${SubscriptionManager.NATAL_CHART_PRODUCT_ID}'. " +
                    "offeringsLoaded=${_offeringsLoaded.value}. " +
                    "Retrying offerings fetch…")
            }
            // Retry the catalogue rather than only complaining about it. The overwhelmingly
            // common cause is a first fetch that failed on a cold, offline start, and that
            // fetch had no other chance to happen.
            refreshOfferings()
            failBeforeCheckout(surface, "Your chart isn't available for purchase right now. Please try again shortly.")
            return
        }

        beginPurchase(surface)
        AnalyticsManager.logPurchaseInitiated(pkg.id, pkg.majorUnitAmount, pkg.currencyCode)
        Purchases.sharedInstance.purchase(
            purchaseParams = PurchaseParams.Builder(activity, pkg).build(),
            callback = object : PurchaseCallback {
                override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) {
                    handleCustomerInfo(customerInfo)
                    // Grant on a completed transaction even if the entitlement has not
                    // propagated yet. RevenueCat is still the authority — the next
                    // handleCustomerInfo confirms it — but a paid customer must never
                    // watch a spinner resolve into a locked chart.
                    SubscriptionManager.activateNatalChart()
                    OpsTelemetry.purchase(pkg.id)
                    CloudBackupManager.autoSync(appContext)
                    _purchaseState.value = _purchaseState.value.copy(result = PurchaseResult.Success("Your natal chart is unlocked — yours for life."))
                }

                override fun onError(error: PurchasesError, userCancelled: Boolean) {
                    reportPurchaseFailure(
                        SubscriptionManager.NATAL_CHART_PRODUCT_ID, error, userCancelled
                    )
                }
            }
        )
    }

    /**
     * Buy the one-time "Your 2027" report.
     *
     * The paywall used to call [SubscriptionManager.unlockForecast2027] straight from its
     * button: a $14.99 report granted to anyone who tapped, with no checkout at all. It now
     * goes through the store like the natal chart, and the unlock follows the receipt.
     */
    fun purchaseForecast2027() {
        val surface = AnalyticsManager.PaywallSurface.YearForecast
        val activity = currentActivity()
        if (activity == null) {
            failBeforeCheckout(surface, "Couldn't open checkout. Please reopen the app and try again.")
            return
        }
        val pkg = _forecast2027Package.value
        if (pkg == null) {
            refreshOfferings()
            failBeforeCheckout(surface, "Your 2027 isn't available for purchase right now. Please try again shortly.")
            return
        }

        beginPurchase(surface)
        AnalyticsManager.logPurchaseInitiated(pkg.id, pkg.majorUnitAmount, pkg.currencyCode)
        Purchases.sharedInstance.purchase(
            purchaseParams = PurchaseParams.Builder(activity, pkg).build(),
            callback = object : PurchaseCallback {
                override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) {
                    handleCustomerInfo(customerInfo)
                    // Same reasoning as the natal chart: a completed transaction is paid for,
                    // even if RevenueCat's view of it lags by a moment.
                    SubscriptionManager.activateForecast2027()
                    OpsTelemetry.purchase(pkg.id)
                    CloudBackupManager.autoSync(appContext)
                    _purchaseState.value = _purchaseState.value.copy(
                        result = PurchaseResult.Success("Your 2027 is unlocked — yours to keep.")
                    )
                }

                override fun onError(error: PurchasesError, userCancelled: Boolean) {
                    reportPurchaseFailure(
                        SubscriptionManager.FORECAST_2027_PRODUCT_ID, error, userCancelled
                    )
                }
            }
        )
    }

    /**
     * Buy one extra compatibility report.
     *
     * Consumable, so unlike [purchaseNatalChart] this can be bought over and over. The
     * grant runs through [SubscriptionManager.creditCompatibilityPurchases] keyed on the
     * store transaction id, which is what stops the same receipt being counted twice when
     * `handleCustomerInfo` replays it on the next launch.
     */
    fun purchaseCompatibilityReport() {
        val surface = AnalyticsManager.PaywallSurface.CompatibilityReport
        val activity = currentActivity()
        if (activity == null) {
            failBeforeCheckout(surface, "Couldn't open checkout. Please reopen the app and try again.")
            return
        }
        val pkg = _compatibilityReportPackage.value
        if (pkg == null) {
            refreshOfferings()
            failBeforeCheckout(surface, "Extra reports aren't available right now. Please try again shortly.")
            return
        }

        beginPurchase(surface)
        AnalyticsManager.logPurchaseInitiated(pkg.id, pkg.majorUnitAmount, pkg.currencyCode)
        Purchases.sharedInstance.purchase(
            purchaseParams = PurchaseParams.Builder(activity, pkg).build(),
            callback = object : PurchaseCallback {
                override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) {
                    // Exactly one credit path, deliberately. This used to also credit
                    // `storeTransaction.orderId` before calling handleCustomerInfo, which
                    // double-granted every purchase: the two paths key the same report
                    // under different strings — Play's order id here, RevenueCat's own
                    // transaction identifier there — so the idempotency ledger could not
                    // recognise them as one purchase and counted it twice. One report paid
                    // for, two reports granted.
                    //
                    // handleCustomerInfo is the surviving path because its identifiers come
                    // from RevenueCat's verified transaction list, while orderId is
                    // unverified local Play data.
                    handleCustomerInfo(customerInfo)
                    OpsTelemetry.purchase(pkg.id)
                    CloudBackupManager.autoSync(appContext)
                    _purchaseState.value = _purchaseState.value.copy(result = PurchaseResult.Success(
                        "Your reading is ready. The full chart-against-chart analysis, yours " +
                            "to reopen whenever you like."
                    ))
                }

                override fun onError(error: PurchasesError, userCancelled: Boolean) {
                    reportPurchaseFailure(
                        SubscriptionManager.COMPAT_REPORT_PRODUCT_ID, error, userCancelled
                    )
                }
            }
        )
    }

    /**
     * Buy one extra change of "your person".
     *
     * Consumable, like [purchaseCompatibilityReport]. The grant is server-side only: the
     * backend's RevenueCat reconciliation adds one `partnerChangeCredits` per transaction,
     * idempotently. So after the store confirms, this reconciles, re-reads the partner state,
     * and only then reports success, so the page can open the edit with the credit in hand.
     */
    fun purchasePartnerChange() {
        val surface = AnalyticsManager.PaywallSurface.PartnerChange
        val activity = currentActivity()
        if (activity == null) {
            failBeforeCheckout(surface, "Couldn't open checkout. Please reopen the app and try again.")
            return
        }
        val pkg = _partnerChangePackage.value
        if (pkg == null) {
            refreshOfferings()
            failBeforeCheckout(surface, "This isn't available right now. Please try again shortly.")
            return
        }

        beginPurchase(surface)
        AnalyticsManager.logPurchaseInitiated(pkg.id, pkg.majorUnitAmount, pkg.currencyCode)
        Purchases.sharedInstance.purchase(
            purchaseParams = PurchaseParams.Builder(activity, pkg).build(),
            callback = object : PurchaseCallback {
                override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) {
                    handleCustomerInfo(customerInfo)
                    OpsTelemetry.purchase(pkg.id)
                    scope.launch {
                        BackendApiClient.refreshAccountState(reconcilePurchases = true)
                        com.orbitara.astrology.data.partner.YourPerson.refresh(appContext)
                        val delivered =
                            com.orbitara.astrology.data.partner.YourPerson.credits.value > 0 ||
                                com.orbitara.astrology.data.partner.YourPerson.changesLeft.value > 0
                        _purchaseState.value = _purchaseState.value.copy(
                            result = if (delivered) {
                                PurchaseResult.Success("One more change is yours.")
                            } else {
                                PurchaseResult.Success(
                                    "Your purchase went through. We're still confirming it, " +
                                        "so give it a moment before you save.",
                                    deliveryPending = true,
                                )
                            }
                        )
                    }
                }

                override fun onError(error: PurchasesError, userCancelled: Boolean) {
                    reportPurchaseFailure(
                        SubscriptionManager.PARTNER_CHANGE_PRODUCT_ID, error, userCancelled
                    )
                }
            }
        )
    }

    /**
     * Apply a verified RevenueCat entitlement to local state.
     *
     * The SDK result updates the immediate UI. Credits and durable purchase state are
     * reconciled by the backend, which is the idempotent source of truth.
     */
    /**
     * Record a purchase attempt that ended without a receipt, and set the UI state.
     *
     * Every `onError` branch in this class previously set `_purchaseResult` and emitted no
     * analytics at all. The consequence is that declined cards, unconfigured products and
     * plain user cancellations were indistinguishable from users who simply never tapped —
     * so a misconfigured SKU in one region looked exactly like weak demand, and there was no
     * cancel rate to compare a paywall change against.
     *
     * `user_cancelled` is separated from a real error deliberately: they are opposite
     * problems. A high cancel rate is a pricing conversation; a high error rate is an
     * outage. Averaged into one number, neither is visible.
     */
    private fun reportPurchaseFailure(
        itemId: String,
        error: PurchasesError,
        userCancelled: Boolean,
    ) {
        AnalyticsManager.logPurchaseFailed(
            itemId = itemId,
            reason = if (userCancelled) "user_cancelled" else error.code.name,
        )
        _purchaseState.value = _purchaseState.value.copy(result =
            if (userCancelled) PurchaseResult.Cancelled else PurchaseResult.Error(describe(error))
        )
    }

    // monthlyCreditAllowanceFor(entitlement) is gone, and so is the allowance it selected.
    //
    // It chose between two figures by substring-matching the RevenueCat product identifier for
    // "annual" / "yearly" / "year", which carried a silent failure: a Play base-plan id of
    // `p1y`, or any dashboard rename, matched none of those substrings and paid an annual
    // subscriber the lower monthly amount, against a paywall advertising the higher one.
    //
    // Under the v2 model there is no subscription credit grant to select. Pro is unmetered, so
    // a subscription tops up no wallet — see the KDoc above
    // SubscriptionManager.PRO_WEEKLY_PRODUCT_ID, and
    // SubscriptionManager.grantMonthlyPremiumCredits for the grant history.

    fun handleCustomerInfo(customerInfo: CustomerInfo) {
        val holdsPartnerChange = applyCustomerInfo(customerInfo)
        scope.launch {
            BackendApiClient.refreshAccountState(reconcilePurchases = true)
            if (holdsPartnerChange) {
                com.orbitara.astrology.data.partner.YourPerson.refresh(appContext)
            }
        }
    }

    private fun applyCustomerInfo(customerInfo: CustomerInfo, updateInactivePro: Boolean = true): Boolean {
        // The per-account ledgers (granted period, credited transactions, reports used)
        // are namespaced by Firebase uid, and that uid can have changed since these values
        // were last read — this callback is the first thing to run after a sign-in. Reload
        // before granting anything, or the grant is decided against the previous account's
        // ledger.
        SubscriptionManager.reloadAccountLedger()

        // Recover a subscription whose entitlement is named something other than "pro".
        //
        // Premium is resolved by string: the app asks for PREMIUM_ENTITLEMENT_ID and RevenueCat
        // answers with whatever the dashboard calls it. When those disagree the lookup returns
        // null, and a customer who has genuinely paid gets nothing — no Pro, no error, no clue.
        // That is a configuration mistake, but the cost of it falls entirely on the buyer, and
        // the app is in a position to recognise what they bought regardless of its label.
        //
        // The distinguishing property is expiry, not the name. A subscription always carries an
        // expirationDate; the lifetime natal-chart unlock is non-consumable and never does. So
        // an active entitlement with an expiry is a subscription to this app — there is only
        // one — while the chart unlock and the consumable reports can never satisfy it. That is
        // why this cannot accidentally promote a chart-only buyer to Pro, which a looser
        // "any active entitlement" check would.
        val identifiers = SubscriptionManager.PREMIUM_ENTITLEMENT_IDS
        val entitlement = activeProEntitlement(customerInfo.entitlements, identifiers)
        val hasPremium = entitlement != null

        if (entitlement != null && entitlement.identifier !in identifiers) {
            // Loud, because the dashboard still needs correcting. Recovering the purchase must
            // not make the misconfiguration invisible — silently papering over it is how the
            // wrong identifier survives to the next release and to every other client.
            val message = "premium granted via fallback: expected " +
                "'${SubscriptionManager.PREMIUM_ENTITLEMENT_ID}', found " +
                "'${entitlement.identifier}' " +
                "(product '${entitlement.productIdentifier}'). " +
                "Rename the RevenueCat entitlement to " +
                "'${SubscriptionManager.PREMIUM_ENTITLEMENT_ID}'."
            if (com.orbitara.astrology.BuildConfig.DEBUG) {
                android.util.Log.w("BillingManager", message)
            }
            AnalyticsManager.logCustomAttribute("entitlement_fallback", message.take(200))
        }

        // An entitlement-identifier mismatch is otherwise completely silent.
        //
        // This lookup is by string: the app asks for "pro" (SubscriptionManager
        // .PREMIUM_ENTITLEMENT_ID) and RevenueCat answers with whatever the dashboard is
        // configured to call it. If those disagree — "premium", "Pro", "pro_access" — the map
        // access returns null, hasPremium is false, and a customer who has genuinely paid gets
        // no Pro, no error and no clue. The purchase itself succeeded, the receipt is valid,
        // Play has taken the money, and the only symptom is that nothing happens.
        //
        // That is a configuration bug the code cannot fix, but it can refuse to hide it. This
        // reports what RevenueCat actually returned against what was expected, so the mismatch
        // is a one-line answer instead of an afternoon.
        if (!hasPremium) {
            val available = customerInfo.entitlements.all.keys
            val activeIds = customerInfo.entitlements.active.keys
            val message = "premium entitlement '${SubscriptionManager.PREMIUM_ENTITLEMENT_ID}' " +
                "not active. configured=$available active=$activeIds " +
                "nonSubscriptionTransactions=${customerInfo.nonSubscriptionTransactions.size}"

            if (com.orbitara.astrology.BuildConfig.DEBUG) {
                android.util.Log.w("BillingManager", message)
            }
            // Crashlytics rather than an analytics event: this is diagnostic state for a
            // specific install, not a metric to aggregate. Only recorded when the customer
            // actually has *something* — an entitlement configured or a transaction on file —
            // because a free user with an empty CustomerInfo is the normal case and logging
            // that on every launch would bury the signal.
            if (available.isNotEmpty() || customerInfo.nonSubscriptionTransactions.isNotEmpty()) {
                AnalyticsManager.logCustomAttribute("entitlement_mismatch", message.take(200))
            }
        }

        if (hasPremium) {
            SubscriptionManager.activatePremium()

            // Record which calendar period this device has seen a top-up for. Does not grant.
            //
            // The grant lives in the backend's `getAccountState`, inside the same Firestore
            // transaction that moves the balance, and `refreshAccountState` at the bottom of
            // this function is what brings the result back. Granting here as well is what
            // produced the duplicate credits — see the long note on
            // SubscriptionManager.grantMonthlyPremiumCredits for the full sequence, including
            // why it depended on how quickly Firebase Auth restored the session and was
            // therefore intermittent.
            SubscriptionManager.grantMonthlyPremiumCredits()
        } else if (updateInactivePro) {
            SubscriptionManager.setPremium(false)
        }

        // Refresh the property every analytics event is segmented by. Passing a null sign
        // leaves zodiac_sign untouched — it is owned by the profile, not by billing.
        AnalyticsManager.setUserProperties(zodiacSign = null, isPremium = SubscriptionManager.isPremiumUser.value)

        // The lifetime chart unlock is independent of the subscription: a lapsed
        // subscriber who also bought the chart keeps the chart. Only ever grants —
        // see SubscriptionManager.activateNatalChart for why absence is not revocation.
        val chartEntitlement = SubscriptionManager.NATAL_CHART_ENTITLEMENT_IDS
            .firstNotNullOfOrNull { id -> customerInfo.entitlements[id] }
        if (chartEntitlement?.isActive == true) {
            SubscriptionManager.activateNatalChart()
        }

        // "Your 2027" is a non-consumable one-time product. It is granted from the verified
        // transaction list (or an entitlement, if the dashboard attaches one), so a reinstall
        // restores it. Only ever grants, like the chart.
        val ownsForecast = customerInfo.nonSubscriptionTransactions.any { tx ->
            SubscriptionManager.FORECAST_2027_PRODUCT_IDS.any { id ->
                tx.productIdentifier.substringBefore(':').equals(id, ignoreCase = true)
            }
        } || customerInfo.entitlements.active.values.any { ent ->
            SubscriptionManager.FORECAST_2027_PRODUCT_IDS.any { id ->
                ent.productIdentifier.substringBefore(':').equals(id, ignoreCase = true)
            }
        } || SubscriptionManager.FORECAST_2027_ENTITLEMENT_IDS.any { id ->
            customerInfo.entitlements[id]?.isActive == true
        }
        if (ownsForecast) {
            SubscriptionManager.activateForecast2027()
        }

        // Extra compatibility reports are consumables, so they never appear as an active
        // entitlement — they arrive as non-subscription transactions and have to be
        // counted. Replaying the full list on every launch is intentional: it is how a
        // reinstall recovers reports that were paid for and not yet spent.
        SubscriptionManager.creditCompatibilityPurchases(
            customerInfo.nonSubscriptionTransactions
                .filter {
                    it.productIdentifier == SubscriptionManager.COMPAT_REPORT_PRODUCT_ID ||
                        it.productIdentifier.substringBefore(':') ==
                        SubscriptionManager.COMPAT_REPORT_PRODUCT_ID
                }
                .map { it.transactionIdentifier }
        )
        // Partner changes are consumables granted only by the server's reconciliation, so
        // when the customer holds any, the partner state is re-read once that has run.
        return customerInfo.nonSubscriptionTransactions.any {
            it.productIdentifier.substringBefore(':') == SubscriptionManager.PARTNER_CHANGE_PRODUCT_ID
        }
    }

    fun launchBillingFlow(activity: Activity) {
        attachActivity(activity)
        val premiumPackage = _premiumProductDetails.value
        if (premiumPackage == null) {
            refreshOfferings()
            failBeforeCheckout(
                AnalyticsManager.PaywallSurface.Subscription,
                "Subscriptions aren't available right now. Please check your connection and try again."
            )
            return
        }
        purchaseSubscription(premiumPackage)
    }

    /**
     * Buy a specific subscription package (monthly or annual).
     *
     * Screens call this instead of driving `Purchases.sharedInstance` themselves, so
     * that entitlement handling, the monthly credit grant, and error reporting all run
     * on one path. The paywall previously cast its Compose context to an Activity and
     * had an empty `onError`, so a failed purchase just silently reset the button.
     */
    fun purchaseSubscription(pkg: StoreProduct, useTrial: Boolean = false, fromAsk: Boolean = false) {
        val surface = AnalyticsManager.PaywallSurface.Subscription
        if (_purchaseState.value.result == PurchaseResult.InProgress || isProActivationPending) return
        val account = billingAccount()
        if (account == null) {
            failBeforeCheckout(surface, "Sign in before purchasing Pro.")
            return
        }
        if (!isBound(account)) {
            bindToUser(account.owner)
            failBeforeCheckout(surface, "Couldn't connect to your account. Please try again.")
            return
        }
        val activity = currentActivity()
        if (activity == null) {
            failBeforeCheckout(surface, "Couldn't open checkout. Please reopen the app and try again.")
            return
        }

        // The yearly plan starts with its free trial when the account is still eligible (Google
        // returns only eligible offers); every other plan, and anyone past their trial, buys the
        // base plan at full price.
        val options = pkg.subscriptionOptions
        val option = (if (useTrial) options?.freeTrial else null) ?: options?.basePlan
        val purchaseParams = if (option != null) {
            PurchaseParams.Builder(activity, option).build()
        } else {
            PurchaseParams.Builder(activity, pkg).build()
        }

        beginPurchase(surface, account)
        val operation = _purchaseState.value
        AnalyticsManager.logPurchaseInitiated(pkg.id, pkg.majorUnitAmount, pkg.currencyCode)

        Purchases.sharedInstance.purchase(
            purchaseParams = purchaseParams,
            callback = object : PurchaseCallback {
                override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) {
                    if (_purchaseState.value !== operation) return
                    if (!isBound(account)) {
                        _purchaseState.value = PurchaseState()
                        return
                    }
                    pendingProAccount = account
                    val askStartEvent = if (fromAsk) {
                        val entitlement = activeProEntitlement(customerInfo.entitlements, SubscriptionManager.PREMIUM_ENTITLEMENT_IDS)
                            ?.takeIf { it.productIdentifier.substringBefore(':') == pkg.id.substringBefore(':') }
                        when (entitlement?.periodType) {
                            PeriodType.TRIAL -> "ask_pro_trial_started"
                            PeriodType.NORMAL, PeriodType.PREPAID ->
                                if (pkg.price.amountMicros > 0) "ask_pro_paid_started" else "ask_pro_activated"
                            else -> "ask_pro_activated"
                        }
                    } else null
                    _purchaseState.value = operation.copy(
                        result = PurchaseResult.Success(
                            message = "The store confirmed your subscription. Check Pro access to finish syncing your account.",
                            deliveryPending = true,
                        ),
                        askProStartEvent = askStartEvent,
                    )
                    AnalyticsManager.logPurchaseCompleted(
                        pkg.id, pkg.majorUnitAmount, pkg.currencyCode
                    )
                    scope.launch { checkProActivation() }
                }

                override fun onError(error: PurchasesError, userCancelled: Boolean) {
                    if (_purchaseState.value !== operation) return
                    if (!isBound(account)) {
                        _purchaseState.value = PurchaseState()
                        return
                    }
                    reportPurchaseFailure(pkg.id, error, userCancelled)
                }
            }
        )
    }

    internal suspend fun checkProActivation(): Boolean = withContext(Dispatchers.Main.immediate) {
        val account = pendingProAccount ?: return@withContext false
        if (!isBound(account) || !restoreInProgress.tryLock()) return@withContext false
        try {
            val state = BackendApiClient.refreshAccountState(reconcilePurchases = true, expectedAccount = account)
            if (!isBound(account) || state?.isPremium != true) return@withContext false
            confirmProActivation(account)
            true
        } finally {
            restoreInProgress.unlock()
        }
    }

    internal suspend fun recoverProActivation() = withContext(Dispatchers.Main.immediate) {
        val account = billingAccount() ?: return@withContext
        if (!isBound(account) || _purchaseState.value.result == PurchaseResult.InProgress) return@withContext
        if (isProActivationPending) {
            checkProActivation()
            return@withContext
        }
        val info = customerInfo { Purchases.sharedInstance.getCustomerInfo(it) } ?: return@withContext
        if (!isBound(account) || isProActivationPending || _purchaseState.value.result == PurchaseResult.InProgress) return@withContext
        if (storeShowsPro(info)) {
            pendingProAccount = account
            checkProActivation()
        }
    }

    private fun storeShowsPro(info: CustomerInfo): Boolean {
        val productIds = setOf(SubscriptionManager.PRO_WEEKLY_PRODUCT_ID, SubscriptionManager.PRO_MONTHLY_PRODUCT_ID,
            SubscriptionManager.PRO_ANNUAL_PRODUCT_ID)
        return activeProEntitlement(info.entitlements, SubscriptionManager.PREMIUM_ENTITLEMENT_IDS) != null ||
            info.activeSubscriptions.any { it.substringBefore(':') in productIds }
    }

    private fun confirmProActivation(account: BillingAccount) {
        if (pendingProAccount != account) return
        pendingProAccount = null
        val purchase = _purchaseState.value
        if (purchase.owner == account.owner && purchase.ownerEpoch == account.epoch &&
            purchase.surface == AnalyticsManager.PaywallSurface.Subscription) {
            _purchaseState.value = purchase.copy(
                result = PurchaseResult.Success("Orbitara Pro is active on your account."),
                askProStartEvent = null,
            )
            purchase.askProStartEvent?.let { OpsTelemetry.askProStarted(account.owner, it) }
        }
    }

    private val questionCheckout = QuestionCheckout(java.io.File(appContext.noBackupFilesDir, QuestionCheckout.FOLDER))

    private suspend fun packTransactions(account: BillingAccount, productId: String): Set<String>? {
        if (!isBound(account)) return null
        val info = customerInfo { Purchases.sharedInstance.getCustomerInfo(com.revenuecat.purchases.CacheFetchPolicy.FETCH_CURRENT, it) }
        if (!isBound(account)) return null
        return info?.nonSubscriptionTransactions?.filter { it.productIdentifier.substringBefore(':') == productId }
            ?.map { it.transactionIdentifier }?.toSet()
    }

    internal suspend fun checkQuestionBalance(): QuestionBalanceCheck = withContext(Dispatchers.Main.immediate) {
        val account = billingAccount() ?: return@withContext QuestionBalanceCheck.UNAVAILABLE
        if (_purchaseState.value.result == PurchaseResult.InProgress) return@withContext QuestionBalanceCheck.PENDING
        val receipt = try {
            withContext(Dispatchers.IO) { questionCheckout.read(account.owner) }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return@withContext QuestionBalanceCheck.UNAVAILABLE
        }
        if (!isBound(account)) {
            bindToUser(account.owner)
            return@withContext QuestionBalanceCheck.UNAVAILABLE
        }
        if (receipt == null) {
            val balance = BackendApiClient.refreshAccountState(reconcilePurchases = true, expectedAccount = account)
            return@withContext if (isBound(account) && balance != null) QuestionBalanceCheck.READY else QuestionBalanceCheck.UNAVAILABLE
        }
        val pack = CreditCatalog.findByProductId(receipt.productId) ?: return@withContext QuestionBalanceCheck.UNAVAILABLE
        if (settleQuestionCheckout(account, pack, receipt)) QuestionBalanceCheck.READY else QuestionBalanceCheck.PENDING
    }

    private suspend fun settleQuestionCheckout(
        account: BillingAccount,
        pack: CreditPack,
        receipt: QuestionCheckout.Receipt,
    ): Boolean {
        val transactions = packTransactions(account, pack.productId) ?: return false
        val candidates = receipt.newTransactions(transactions).take(32)
        val probe = candidates.takeIf { it.isNotEmpty() }?.let {
            org.json.JSONObject().put("productId", pack.productId).put("transactionIds", org.json.JSONArray(it))
        }
        val state = BackendApiClient.refreshAccountState(
            reconcilePurchases = true, expectedAccount = account, questionPurchase = probe,
        ) ?: return false
        if (!receipt.delivered(state.questions, transactions, pack.questions, state.questionPurchaseConfirmed) ||
            !isBound(account)
        ) return false
        return withContext(Dispatchers.IO) {
            runCatching { questionCheckout.finish(receipt) }.getOrDefault(false)
        }
    }

    private data class PackResult(val customer: CustomerInfo? = null, val cancelled: Boolean = false, val error: PurchasesError? = null)

    private suspend fun openQuestionPack(activity: Activity, pkg: StoreProduct): PackResult =
        suspendCancellableCoroutine { continuation ->
            Purchases.sharedInstance.purchase(
                purchaseParams = PurchaseParams.Builder(activity, pkg).build(),
                callback = object : PurchaseCallback {
                    override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) {
                        if (continuation.isActive) continuation.resume(PackResult(customer = customerInfo))
                    }

                    override fun onError(error: PurchasesError, userCancelled: Boolean) {
                        if (continuation.isActive) continuation.resume(PackResult(cancelled = userCancelled, error = error))
                    }
                },
            )
        }

    /** The next purchase remains blocked until this pack is reconciled or checkout was cancelled. */
    fun purchaseCredits(pack: CreditPack) {
        val surface = AnalyticsManager.PaywallSurface.CreditPack
        if (_purchaseState.value.result == PurchaseResult.InProgress || restoreInProgress.isLocked) return
        val activity = currentActivity() ?: run {
            failBeforeCheckout(surface, "Couldn’t open checkout. Please reopen the app and try again.")
            return
        }
        val account = billingAccount() ?: run {
            failBeforeCheckout(surface, "Log in before buying questions.")
            return
        }
        if (!isBound(account)) {
            bindToUser(account.owner)
            failBeforeCheckout(surface, "Couldn’t connect to your account. Please try again.")
            return
        }
        val pkg = _creditPackages.value[pack.productId] ?: run {
            refreshOfferings()
            failBeforeCheckout(surface, "That question pack isn’t available right now.")
            return
        }

        beginPurchase(surface, account)
        val operation = _purchaseState.value
        scope.launch(Dispatchers.Main.immediate) {
            var saved: QuestionCheckout.Receipt? = null
            var result: PurchaseResult = PurchaseResult.Cancelled
            fun pending() = PurchaseResult.Success("Check your balance before buying another pack.", deliveryPending = true)
            try {
                val previous = withContext(Dispatchers.IO) { questionCheckout.read(account.owner) }
                if (previous != null) {
                    result = pending()
                    return@launch
                }
                val balance = BackendApiClient.refreshAccountState(reconcilePurchases = true, expectedAccount = account)
                val transactions = packTransactions(account, pack.productId)
                if (!isBound(account)) return@launch
                if (balance == null || transactions == null) {
                    result = PurchaseResult.Error("Couldn’t check your balance. Try again when you’re online.")
                    return@launch
                }
                val receipt = QuestionCheckout.Receipt(account.owner, pack.productId, balance.questions, transactions)
                withContext(Dispatchers.IO) { questionCheckout.begin(receipt) }
                saved = receipt
                if (!isBound(account) || activity.isFinishing || activity.isDestroyed) {
                    withContext(Dispatchers.IO) { questionCheckout.finish(receipt) }
                    return@launch
                }

                AnalyticsManager.logPurchaseInitiated(pkg.id, pkg.majorUnitAmount, pkg.currencyCode)
                val purchase = openQuestionPack(activity, pkg)
                if (!isBound(account)) return@launch
                if (purchase.cancelled) {
                    val cleared = withContext(Dispatchers.IO) { questionCheckout.finish(receipt) }
                    result = if (cleared) PurchaseResult.Cancelled else pending()
                } else if (purchase.customer != null) {
                    handleCustomerInfo(purchase.customer)
                    AnalyticsManager.logPurchaseCompleted(pkg.id, pkg.majorUnitAmount, pkg.currencyCode)
                    AnalyticsManager.logTokenPurchase(pack.total, pkg.majorUnitAmount, pkg.currencyCode)
                    result = if (settleQuestionCheckout(account, pack, receipt)) {
                        PurchaseResult.Success("Your questions are ready.", creditsGranted = pack.questions)
                    } else pending()
                } else {
                    val noCharge = purchase.error?.code in setOf(
                        com.revenuecat.purchases.PurchasesErrorCode.PurchaseNotAllowedError,
                        com.revenuecat.purchases.PurchasesErrorCode.PurchaseInvalidError,
                        com.revenuecat.purchases.PurchasesErrorCode.ProductNotAvailableForPurchaseError,
                    ) && packTransactions(account, pack.productId)?.all { it in receipt.previousTransactions } == true
                    val cleared = noCharge && withContext(Dispatchers.IO) { questionCheckout.finish(receipt) }
                    result = if (cleared) PurchaseResult.Error(purchase.error?.let(::describe) ?: "The store declined the purchase.")
                    else pending()
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                result = if (saved != null) pending() else PurchaseResult.Error("Couldn’t check saved purchases. Please check your balance or contact support.")
            } finally {
                if (_purchaseState.value === operation) {
                    _purchaseState.value = if (account.isCurrent()) operation.copy(result = result) else PurchaseState()
                }
            }
        }
    }

    /** Overload kept so existing callers that only have a product id keep compiling. */
    fun purchaseCredits(productId: String) {
        val pack = CreditCatalog.findByProductId(productId)
        if (pack == null) {
            _purchaseState.value = _purchaseState.value.copy(result = PurchaseResult.Error("That credit pack isn't available right now."))
            return
        }
        purchaseCredits(pack)
    }

    /** Turns a RevenueCat error into something worth showing a user. */
    private fun describe(error: PurchasesError): String {
        val underlying = error.underlyingErrorMessage?.takeIf { it.isNotBlank() }
        return error.message.takeIf { it.isNotBlank() }
            ?: underlying
            ?: "Google Play didn't respond. Try again in a moment."
    }

    /**
     * The store's own amount for this user's region, in major units.
     *
     * Read from `amountMicros` rather than parsed out of `formatted`: that string is
     * localised ("1.299,00 €", "₹2,999") and was never a number. Micros are integers, so
     * the conversion is exact for every currency Play supports.
     */
    private val StoreProduct.majorUnitAmount: Double
        get() = price.amountMicros / 1_000_000.0

    /** ISO currency code from the store. Never assumed — see [AnalyticsManager]. */
    private val StoreProduct.currencyCode: String
        get() = price.currencyCode

    private val restoreInProgress = Mutex()

    private fun billingAccount(): BillingAccount? =
        AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }
            ?.let { BillingAccount(it.uid, AccountScopedData.epoch.intValue) }

    private fun isBound(account: BillingAccount): Boolean =
        account.isCurrent() && Purchases.isConfigured && Purchases.sharedInstance.appUserID == account.owner

    private suspend fun customerInfo(request: (ReceiveCustomerInfoCallback) -> Unit): CustomerInfo? =
        suspendCancellableCoroutine { continuation ->
            request(object : ReceiveCustomerInfoCallback {
                override fun onReceived(customerInfo: CustomerInfo) {
                    if (continuation.isActive) continuation.resume(customerInfo)
                }

                override fun onError(error: PurchasesError) {
                    if (continuation.isActive) continuation.resume(null)
                }
            })
        }

    internal suspend fun managementUrl(): Uri? = withContext(Dispatchers.Main.immediate) {
        val account = billingAccount() ?: return@withContext null
        if (!isBound(account)) return@withContext null
        val info = customerInfo { Purchases.sharedInstance.getCustomerInfo(it) }
        info?.managementURL?.takeIf { isBound(account) && it.scheme == "https" && !it.host.isNullOrBlank() }
    }

    internal suspend fun restorePurchases(): PurchaseResult = withContext(Dispatchers.Main.immediate) {
        if (!Purchases.isConfigured) return@withContext PurchaseResult.Error("The store isn't available right now.")
        val account = billingAccount() ?: return@withContext PurchaseResult.Error("Sign in before restoring purchases.")
        if (!isBound(account)) {
            bindToUser(account.owner)
            return@withContext PurchaseResult.Error("Couldn't connect to your account. Please try again.")
        }
        if (_purchaseState.value.result == PurchaseResult.InProgress || !restoreInProgress.tryLock()) {
            return@withContext PurchaseResult.Error("A store request is already open.")
        }
        try {
            val info = customerInfo { Purchases.sharedInstance.restorePurchases(it) }
            if (!isBound(account)) return@withContext PurchaseResult.Cancelled
            if (info == null) return@withContext PurchaseResult.Error("Couldn't reach the store. Please try again.")
            val holdsPartnerChange = applyCustomerInfo(info, updateInactivePro = false)
            val synced = BackendApiClient.refreshAccountState(reconcilePurchases = true, expectedAccount = account)
            if (!isBound(account)) return@withContext PurchaseResult.Cancelled
            if (synced?.isPremium == true) confirmProActivation(account)
            if (holdsPartnerChange && synced != null) {
                com.orbitara.astrology.data.partner.YourPerson.refresh(appContext)
            }
            if (info.entitlements.active.isEmpty() && info.activeSubscriptions.isEmpty() &&
                info.nonSubscriptionTransactions.isEmpty()) {
                return@withContext PurchaseResult.Error("No Orbitara purchases were found for this Google Play account.")
            }
            val proStillPending = synced?.isPremium != true && storeShowsPro(info)
            if (proStillPending) pendingProAccount = account
            if (synced == null || proStillPending) {
                PurchaseResult.Success("The store found your purchases. Your account is still syncing.", deliveryPending = true)
            } else {
                PurchaseResult.Success("Your purchases have been restored.")
            }
        } finally {
            restoreInProgress.unlock()
        }
    }

    fun terminate() {
        activityRef.clear()
        scope.cancel()
        // RevenueCat manages its own lifecycle via the Application context; there is no
        // connection to close.
    }
}
