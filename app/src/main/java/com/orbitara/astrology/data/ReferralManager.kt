package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.util.Log
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

/**
 * The referral loop: one user hands out a link, both sides get credits.
 *
 * Credits are the right currency for this because they already exist. A referral that paid
 * out in free premium days would need a new entitlement path through RevenueCat and would
 * hand away the subscription this app is trying to sell; credits are the thing a free user
 * runs out of, they are already granted, spent and persisted by [SubscriptionManager], and
 * running out of them is the exact moment the paywall appears. Rewarding with credits
 * therefore buys engagement now and costs only inference later.
 *
 * ### How the two sides find each other
 *
 * The code travels inside the Play Store link's `referrer` parameter (see
 * [com.orbitara.astrology.utils.InviteLink]). Play preserves that string across the install
 * and hands it back through the Install Referrer API on first launch, which is the only
 * mechanism that survives an install — a deep link cannot, because the app was not there to
 * receive it. A user who already has the app installed arrives through
 * `orbitara://invite?ref=CODE` instead, and [captureCode] serves both.
 *
 * ### What is trusted, and what is not
 *
 * Firestore is the ledger rather than a new backend endpoint, because it is already wired
 * and its rules can express exactly the two writes involved: a referee records who referred
 * them, and only the referrer may mark that record paid. What it cannot prevent is somebody
 * farming their own codes across throwaway accounts, so [MAX_REWARDED_REFERRALS] caps the
 * payout per referrer. The cap is deliberately generous — it exists to bound abuse, not to
 * disappoint a genuinely popular user.
 *
 * Self-referral is rejected on the uid, not the code, so rotating a code changes nothing.
 */
object ReferralManager {

    private const val TAG = "ReferralManager"

    private const val PREFS_NAME = "orbitara_referral_prefs"

    /** This device's owner's code, once registered. Cached so sharing never blocks on I/O. */
    private const val KEY_MY_CODE = "my_code"

    /** The uid [KEY_MY_CODE] belongs to. A different signed-in account must not reuse it. */
    private const val KEY_MY_CODE_UID = "my_code_uid"

    /** A code we have captured but not yet redeemed — the user may not be signed in yet. */
    private const val KEY_PENDING_CODE = "pending_code"

    /** Set once the referee reward has been granted, so it can never be granted twice. */
    private const val KEY_REDEEMED = "redeemed"

    /** The Install Referrer is readable forever; we only ever want to read it once. */
    private const val KEY_REFERRER_CHECKED = "install_referrer_checked"

    private const val COLLECTION_CODES = "referralCodes"

    private const val FIELD_UID = "uid"
    private const val FIELD_CREATED_AT = "createdAt"

    /**
     * Questions paid to each side, equal on purpose: "you both get 5 free questions" is a
     * sentence a reader can repeat, and that sentence is the entire mechanism here. The server
     * pays it (REFERRAL_REWARD_QUESTIONS in backend app.js); this is only what the app says.
     */
    const val REWARD_QUESTIONS = 5

    /** Referrals a single account can be paid for. Bounds farming; nobody honest reaches it. */
    private const val MAX_REWARDED_REFERRALS = 25

    /** Reward expressed the way the invite screen says it out loud. */
    val rewardQuestions: Int
        get() = REWARD_QUESTIONS

    /** Payouts this account had already been told about, per uid (see [onBonusesPaid]). */
    private const val KEY_BONUSES_SEEN = "bonuses_seen_"

    /** For the account-state callback, which arrives without a context. */
    @Volatile
    private var appContext: Context? = null

    /**
     * Codes read aloud and retyped, so the alphabet drops the characters that get confused
     * for each other: I/1, L, O/0, U (which also keeps accidental words out of codes).
     */
    private const val ALPHABET = "23456789ABCDEFGHJKMNPQRSTVWXYZ"
    private const val CODE_LENGTH = 10

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val firestore by lazy { FirebaseFirestore.getInstance() }

    // One scope for the object's lifetime. A CoroutineScope created per call is a scope
    // nothing can ever cancel; this one matches CloudBackupManager's.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * The account this process has already settled up for.
     *
     * [initialize] runs on every resume so that signing in mid-session is picked up without
     * a restart, but the settlement itself is two Firestore reads — running them each time
     * the user glances at another app and comes back would be a network call for nothing.
     * Once per account per process is the right cadence: new referrals are collected on the
     * next launch, which is also when the credits are of any use.
     */
    @Volatile
    private var settledUid: String? = null

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // ── Public entry points ──────────────────────────────────────────────────

    /**
     * Called on launch and on resume. Reads the install referrer the first time, then
     * settles up: redeems anything captured but unpaid, and pays out referrals this user
     * has earned.
     *
     * Safe to call before sign-in — every step that needs a uid checks for one and defers.
     * That is the reason it runs on resume too: the account usually arrives partway through
     * onboarding, well after the link that brought the user here was read.
     */
    fun initialize(context: Context) {
        val app = context.applicationContext
        appContext = app
        readInstallReferrerOnce(app)

        val uid = auth.currentUser?.uid
        if (uid != null && uid == settledUid) return
        settledUid = uid

        scope.launch {
            // Registered here rather than on first share. It is one lookup per install,
            // cached afterwards, and it closes the window where somebody who signs in and
            // immediately shares sends out a link that pays nobody.
            if (uid != null) ensureCodeRegistered(app, uid)
            redeemPendingCode(app)
            collectEarnedRewards(app)
        }
    }

    /**
     * This user's code, or null when there is nobody to attribute a referral to.
     *
     * Returns the cached value immediately and registers in the background when missing, so
     * a share never waits on the network. [initialize] normally registers well before
     * anyone reaches a share button; the null is the narrow case of a share in the seconds
     * between signing in and that round-trip returning. Such a link still installs the app
     * and still carries campaign attribution — it simply pays nobody, which is a better
     * outcome than a share sheet that hangs on Firestore.
     */
    fun shareCode(context: Context): String? {
        val uid = auth.currentUser?.uid ?: return null
        val store = prefs(context)
        val cached = store.getString(KEY_MY_CODE, null)
        if (cached != null && store.getString(KEY_MY_CODE_UID, null) == uid) return cached

        scope.launch { registerCode(context, uid) }
        return null
    }

    /**
     * This user's code, registering it first when it is not cached yet. Used by the invite
     * share, which waits a moment for it rather than sending a link that pays nobody.
     */
    suspend fun awaitShareCode(context: Context): String? {
        val uid = auth.currentUser?.uid ?: return null
        val store = prefs(context)
        val cached = store.getString(KEY_MY_CODE, null)
        if (cached != null && store.getString(KEY_MY_CODE_UID, null) == uid) return cached
        return registerCode(context.applicationContext, uid)
    }

    /**
     * Called with each account state from the server. When the count of paid invites has
     * grown since this account last saw it, a friend joined: say so. The first count an install
     * sees is only recorded, so an update never announces old payouts.
     */
    fun onBonusesPaid(count: Int) {
        val context = appContext ?: return
        val uid = auth.currentUser?.uid ?: return
        val store = prefs(context)
        val key = KEY_BONUSES_SEEN + uid
        val seen = store.getInt(key, -1)
        if (seen == count) return
        store.edit().putInt(key, count).apply()
        val joined = count - seen
        if (seen < 0 || joined <= 0) return
        com.orbitara.astrology.ui.components.OrbitaraToastController.showSuccess(
            title = if (joined == 1) "A friend joined with your invite" else "$joined friends joined with your invite",
            subtitle = "${joined * REWARD_QUESTIONS} free questions are in your account.",
        )
    }

    /**
     * Records a code that arrived from a link or the install referrer.
     *
     * Ignored once a code has been redeemed, and never overwrites an already-captured one:
     * the first person to send an invite is the one who earned it.
     */
    fun captureCode(context: Context, rawCode: String?) {
        val code = rawCode?.trim()?.uppercase()?.takeIf { it.isNotBlank() } ?: return
        val store = prefs(context)
        if (store.getBoolean(KEY_REDEEMED, false)) return
        if (store.getString(KEY_PENDING_CODE, null) != null) return

        store.edit().putString(KEY_PENDING_CODE, code).apply()
        scope.launch { redeemPendingCode(context) }
    }

    /** Clears the cached code on sign-out; the next account must not inherit it. */
    fun onSignedOut(context: Context) {
        prefs(context).edit()
            .remove(KEY_MY_CODE)
            .remove(KEY_MY_CODE_UID)
            .apply()

        // Forget the settlement too, so the account signed in next is settled up for on the
        // very next resume rather than being mistaken for one already handled.
        settledUid = null
    }

    // ── Install referrer ─────────────────────────────────────────────────────

    /**
     * Reads the Play install referrer exactly once, on the first launch after install.
     *
     * The connection is torn down as soon as it answers: it binds a Play Store service, and
     * an app that keeps that binding alive for the session is holding a resource it needs
     * for a few milliseconds a lifetime.
     */
    private fun readInstallReferrerOnce(context: Context) {
        val store = prefs(context)
        if (store.getBoolean(KEY_REFERRER_CHECKED, false)) return

        val client = try {
            InstallReferrerClient.newBuilder(context).build()
        } catch (e: Exception) {
            Log.w(TAG, "Install referrer unavailable: ${e.message}")
            return
        }

        try {
            client.startConnection(object : InstallReferrerStateListener {
                override fun onInstallReferrerSetupFinished(responseCode: Int) {
                    try {
                        if (responseCode == InstallReferrerClient.InstallReferrerResponse.OK) {
                            val referrer = client.installReferrer.installReferrer
                            // Marked read only on a real answer. FEATURE_NOT_SUPPORTED and
                            // SERVICE_UNAVAILABLE are transient — a device with a stale Play
                            // Store answers on the next launch, and giving up permanently on
                            // the first failure would silently drop those referrals.
                            store.edit().putBoolean(KEY_REFERRER_CHECKED, true).apply()
                            captureCode(context, extractRefParam(referrer))
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Install referrer read failed: ${e.message}")
                    } finally {
                        try {
                            client.endConnection()
                        } catch (_: Exception) {
                        }
                    }
                }

                override fun onInstallReferrerServiceDisconnected() {
                    // Nothing to do: the next launch retries while the flag is unset.
                }
            })
        } catch (e: Exception) {
            Log.w(TAG, "Install referrer connection failed: ${e.message}")
        }
    }

    /**
     * Pulls `ref` out of the referrer string.
     *
     * Play hands back a bare query string with no scheme, so it is parsed inside a throwaway
     * URI — [Uri.getQueryParameter] is what knows the decoding rules, and hand-splitting on
     * `&` is how referral codes end up with a percent-encoded tail attached.
     */
    private fun extractRefParam(referrer: String?): String? {
        if (referrer.isNullOrBlank()) return null
        return try {
            Uri.parse("orbitara://install?$referrer").getQueryParameter("ref")
        } catch (e: Exception) {
            null
        }
    }

    // ── Code ownership ───────────────────────────────────────────────────────

    /** Claims a code for [uid] unless this device has already cached one for that account. */
    private suspend fun ensureCodeRegistered(context: Context, uid: String) {
        val store = prefs(context)
        val cached = store.getString(KEY_MY_CODE, null)
        if (cached != null && store.getString(KEY_MY_CODE_UID, null) == uid) return
        registerCode(context, uid)
    }

    /**
     * Claims a code for [uid] and caches it.
     *
     * The code is derived from the uid rather than allocated, so the same account produces
     * the same code on every device without a lookup. The claim is still written and read
     * back: derivation makes a collision astronomically unlikely, not impossible, and a
     * collision that went unnoticed would pay a stranger for this user's invites. On a
     * clash the next candidate is tried, which is deterministic too.
     */
    private suspend fun registerCode(context: Context, uid: String): String? {
        repeat(3) { attempt ->
            val code = deriveCode(uid, attempt)
            try {
                val doc = firestore.collection(COLLECTION_CODES).document(code)
                val existing = doc.get().await()
                val owner = existing.getString(FIELD_UID)

                if (owner == null) {
                    doc.set(
                        mapOf(
                            FIELD_UID to uid,
                            FIELD_CREATED_AT to FieldValue.serverTimestamp(),
                        )
                    ).await()
                } else if (owner != uid) {
                    return@repeat // Taken by someone else — try the next candidate.
                }

                prefs(context).edit()
                    .putString(KEY_MY_CODE, code)
                    .putString(KEY_MY_CODE_UID, uid)
                    .apply()
                return code
            } catch (e: Exception) {
                Log.w(TAG, "Referral code registration failed", e)
                return null
            }
        }
        return null
    }

    /**
     * A stable code for [uid]. [attempt] salts the hash so a collision has somewhere to go.
     *
     * SHA-256 rather than [String.hashCode] because the uid must not be recoverable from a
     * code that gets posted publicly, and because 32 bits would collide in the thousands.
     */
    private fun deriveCode(uid: String, attempt: Int): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$uid#$attempt".toByteArray(Charsets.UTF_8))
        val builder = StringBuilder(CODE_LENGTH)
        for (i in 0 until CODE_LENGTH) {
            builder.append(ALPHABET[(digest[i].toInt() and 0xFF) % ALPHABET.length])
        }
        return builder.toString()
    }

    // ── Referee side ─────────────────────────────────────────────────────────

    /**
     * Turns a captured code into credits, once the user has an account to attach it to.
     *
     * The local `redeemed` flag is set before the credits are granted and never cleared, so
     * the worst case of a crash mid-redemption is one lost reward rather than an endless
     * one. The server pays the referrer once this user answers a first question.
     */
    private suspend fun redeemPendingCode(context: Context) {
        val store = prefs(context)
        if (store.getBoolean(KEY_REDEEMED, false)) return
        val code = store.getString(KEY_PENDING_CODE, null) ?: return
        auth.currentUser ?: return // Try again once they sign in.

        // Redemption is server-only. The fallback that wrote the referral document directly
        // and credited the local wallet let an app pay itself for a referral the server never
        // saw; Firestore rules now refuse that write.
        when (BackendApiClient.claimReferral(code)) {
            BackendApiClient.ReferralClaimOutcome.Redeemed -> {
                store.edit().remove(KEY_PENDING_CODE).putBoolean(KEY_REDEEMED, true).apply()
                AnalyticsManager.logFeatureUsed("referral_redeemed")
                // The new reader should know why they have more questions than they expected.
                com.orbitara.astrology.ui.components.OrbitaraToastController.showSuccess(
                    title = "Your friend's invite worked",
                    subtitle = "$REWARD_QUESTIONS free questions are in your account.",
                )
            }
            BackendApiClient.ReferralClaimOutcome.Rejected -> {
                // Unknown code, own code, or already redeemed: a final answer. Cleared so the
                // lookup is not retried on every launch for the life of the install.
                store.edit().remove(KEY_PENDING_CODE).putBoolean(KEY_REDEEMED, true).apply()
            }
            BackendApiClient.ReferralClaimOutcome.RetryLater -> {
                // Left pending on purpose: the reward is owed and the next launch retries.
                Log.w(TAG, "Referral redemption deferred")
            }
        }
    }

    // ── Referrer side ────────────────────────────────────────────────────────

    /** Pulls the account state so a referral payout the server made shows in the wallet. */
    private suspend fun collectEarnedRewards(context: Context) {
        // Referrers are paid by the server when their referee answers a first question, and
        // the payment arrives with the next account-state refresh. Nothing is credited here.
        if (auth.currentUser == null) return
        runCatching { BackendApiClient.refreshAccountState() }
    }
}
