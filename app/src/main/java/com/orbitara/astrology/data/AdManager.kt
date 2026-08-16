package com.orbitara.astrology.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import com.orbitara.astrology.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewarded.ServerSideVerificationOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object AdManager {
    // Live unit in release, Google's test unit in debug — see app/build.gradle.kts.
    private val REWARDED_AD_UNIT_ID = BuildConfig.REWARDED_AD_UNIT_ID

    private const val SSV_CUSTOM_DATA = "orbitara_reward_v1"

    /** Credits granted per completed rewarded ad. */
    const val TOKENS_PER_AD = 10

    /** Ads needed to cover one question — drives the 0/3 progress UI. */
    const val ADS_PER_QUESTION = 3

    /**
     * Hard ceiling on rewarded ads per calendar day.
     *
     * [resetSession] zeroes the progress-toward-a-question counter as soon as the user
     * earns a question, which is correct for the UI but leaves nothing bounding the loop
     * itself: watch 3, get a question, counter returns to 0, repeat forever. This cap is
     * the only thing standing between that loop and unlimited credits, so it is enforced
     * on the grant path rather than in the dialog that happens to display it.
     */
    const val MAX_REWARDED_ADS_PER_DAY = 12

    private var rewardedAd: RewardedAd? = null
    private var isInitialized = false
    private var adsInitializationStarted = false
    private var consentRequestInFlight = false
    /**
     * Whether the server has told us the real remaining-ads count yet.
     *
     * Observable, because the dialog needs it. [adsRemainingToday] starts at 0 — correctly, so
     * that nothing is granted before the server is heard from — but 0 is also what "you have
     * used all nine today" looks like. With no way to tell those apart, the paywall showed
     * "Daily limit reached — back tomorrow" to a brand-new user who had never watched an ad,
     * and kept showing it for as long as the account-state call kept failing.
     *
     * That is a fail-closed default reported with fail-open confidence: the state was unknown
     * and the copy asserted a fact. The guard in [showRewardedAd] already distinguished the two
     * ("still syncing"), so the information existed — it just was not reachable from the UI.
     */
    val isAccountStateLoaded = MutableStateFlow(false)

    private var accountStateLoaded = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val adsWatchedSession = MutableStateFlow(0)
    val isAdLoading = MutableStateFlow(false)
    val isAdReady = MutableStateFlow(false)
    val isRewardVerificationInFlight = MutableStateFlow(false)

    /** Ads still available today. Surfaced so the UI can disable the button honestly. */
    val adsRemainingToday = MutableStateFlow(0)

    fun applyAuthoritativeState(remainingToday: Int) {
        adsRemainingToday.value = remainingToday.coerceIn(0, MAX_REWARDED_ADS_PER_DAY)
        accountStateLoaded = true
        isAccountStateLoaded.value = true
    }

    fun initialize(context: Context) {
        if (isInitialized) {
            if (rewardedAd == null && !isAdLoading.value) loadRewardedAd(context)
            return
        }

        val activity = context.findActivity() ?: return
        if (consentRequestInFlight) return
        consentRequestInFlight = true
        val consentInformation = UserMessagingPlatform.getConsentInformation(activity)
        val parameters = ConsentRequestParameters.Builder().build()
        consentInformation.requestConsentInfoUpdate(
            activity,
            parameters,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    consentRequestInFlight = false
                    if (consentInformation.canRequestAds()) initializeAds(activity)
                }
            },
            {
                consentRequestInFlight = false
                if (consentInformation.canRequestAds()) initializeAds(activity)
            }
        )

        if (consentInformation.canRequestAds()) initializeAds(activity)
    }

    private fun initializeAds(context: Context) {
        if (isInitialized || adsInitializationStarted) return
        adsInitializationStarted = true
        MobileAds.initialize(context) {
            isInitialized = true
            loadRewardedAd(context)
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

    fun loadRewardedAd(context: Context) {
        if (isAdLoading.value) return
        isAdLoading.value = true
        isAdReady.value = false

        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(
            context,
            REWARDED_AD_UNIT_ID,
            adRequest,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                    isAdLoading.value = false
                    isAdReady.value = true
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    rewardedAd = null
                    isAdLoading.value = false
                    isAdReady.value = false
                }
            }
        )
    }

    fun showRewardedAd(
        activity: Activity,
        onRewardEarned: (newTotalWatched: Int) -> Unit,
        onAdFailed: (String) -> Unit
    ) {
        if (!accountStateLoaded) {
            onAdFailed("Free-credit status is still syncing. Please try again in a moment.")
            return
        }
        if (isRewardVerificationInFlight.value) {
            onAdFailed("Your last reward is still being verified. Please wait a moment.")
            return
        }
        if (adsRemainingToday.value <= 0) {
            onAdFailed("You've reached today's limit for free credits. Come back tomorrow.")
            return
        }

        val currentAd = rewardedAd
        if (currentAd != null) {
            val uid = FirebaseAuth.getInstance().currentUser?.uid
            if (uid.isNullOrBlank()) {
                onAdFailed("Your secure session is still starting. Please try again in a moment.")
                return
            }
            currentAd.setServerSideVerificationOptions(
                ServerSideVerificationOptions.Builder()
                    .setUserId(uid)
                    .setCustomData(SSV_CUSTOM_DATA)
                    .build()
            )
            // A RewardedAd is single-use. Without a full-screen callback the object stayed
            // in `rewardedAd` with isAdReady = true whenever the user closed the ad without
            // completing it, and every later show() silently did nothing — a permanently
            // dead "Watch ad" button. Discarding and reloading on dismissal is what keeps
            // the button honest. Nothing here grants credit: only the reward listener does.
            currentAd.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    rewardedAd = null
                    isAdReady.value = false
                    loadRewardedAd(activity)
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    rewardedAd = null
                    isAdReady.value = false
                    loadRewardedAd(activity)
                    onAdFailed("Ad could not be shown. Please try again in a moment.")
                }
            }

            currentAd.show(activity) {
                // The SDK callback proves only that playback completed. AdMob separately
                // sends the backend a signed transaction; no local callback may mint
                // credits. Advance the UI only after the server balance reflects it.
                val previousRemaining = adsRemainingToday.value
                isRewardVerificationInFlight.value = true
                scope.launch {
                    val confirmed = confirmServerReward(previousRemaining)
                    withContext(Dispatchers.Main.immediate) {
                        isRewardVerificationInFlight.value = false
                        if (confirmed) {
                            val newCount = (adsWatchedSession.value + 1)
                                .coerceAtMost(ADS_PER_QUESTION)
                            adsWatchedSession.value = newCount
                            onRewardEarned(newCount)
                        } else {
                            onAdFailed(
                                "Your reward is still being verified. It will appear automatically once confirmed."
                            )
                        }
                    }
                }
            }
        } else {
            // SECURITY FIX: No free credits when ad fails to load - user must watch actual ad
            onAdFailed("Ad not ready. Please try again in a moment.")
            loadRewardedAd(activity)
        }
    }

    /**
     * Clears only the progress-toward-one-question counter shown in the paywall.
     * The daily cap is deliberately untouched — it is what bounds the loop.
     */
    fun resetSession() {
        adsWatchedSession.value = 0
    }

    private suspend fun confirmServerReward(previousRemaining: Int): Boolean {
        repeat(5) { attempt ->
            if (attempt > 0) delay(750L shl (attempt - 1))
            val state = BackendApiClient.refreshAccountState()
            if (state != null && state.adsRemainingToday < previousRemaining) return true
        }
        return false
    }
}
