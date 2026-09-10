package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.Mockito.any
import org.mockito.Mockito.anyBoolean
import org.mockito.Mockito.anyInt
import org.mockito.Mockito.anyString
import org.mockito.Mockito.nullable
import org.mockito.Mockito.`when`
import org.mockito.MockitoAnnotations

/**
 * The subscription lifecycle, as far as it can be checked without a store.
 *
 * ## What this can and cannot cover
 *
 * Phase 12 of the brief asks for the whole purchase matrix - purchase, failure, cancellation,
 * pending, restore, reinstall, logout/login, expiry, renewal. Most of those cannot be exercised
 * here and it is worth being precise about why rather than implying coverage that does not exist:
 * they are properties of Google Play Billing and the RevenueCat SDK, both of which need a real
 * signed build, a real Play account and a real network. A JVM unit test cannot make a purchase.
 *
 * What *is* testable - and is where the bugs in this codebase actually were - is the state machine
 * those callbacks drive. Every scenario below is expressed as the sequence of
 * `SubscriptionManager` calls that `BillingManager.handleCustomerInfo` makes for that store
 * outcome, which is the layer where the duplicate-credit and inherited-entitlement defects lived.
 *
 * So: these tests pin the local reconciliation logic. They do **not** verify that RevenueCat
 * reports the entitlement correctly, and the final report says so.
 *
 * The prefs fake is map-backed, matching [SubscriptionManagerTest] - bare stubs return null for
 * the editor builder chain and any test touching `resetLocalState` dies on an NPE before it can
 * assert anything.
 */
class EntitlementLifecycleTest {

    @Mock
    private lateinit var mockContext: Context

    @Mock
    private lateinit var mockSharedPrefs: SharedPreferences

    @Mock
    private lateinit var mockEditor: SharedPreferences.Editor

    private val store = mutableMapOf<String, Any?>()

    @Before
    @Suppress("UNCHECKED_CAST")
    fun setUp() {
        MockitoAnnotations.openMocks(this)
        store.clear()
        SubscriptionManager.resetForTesting()

        `when`(mockContext.applicationContext).thenReturn(mockContext)
        `when`(mockContext.getSharedPreferences(anyString(), anyInt())).thenReturn(mockSharedPrefs)
        `when`(mockSharedPrefs.edit()).thenReturn(mockEditor)

        `when`(mockEditor.putInt(anyString(), anyInt())).thenAnswer {
            store[it.getArgument<String>(0)] = it.getArgument<Int>(1); mockEditor
        }
        `when`(mockEditor.putBoolean(anyString(), anyBoolean())).thenAnswer {
            store[it.getArgument<String>(0)] = it.getArgument<Boolean>(1); mockEditor
        }
        `when`(mockEditor.putString(anyString(), nullable(String::class.java))).thenAnswer {
            store[it.getArgument<String>(0)] = it.getArgument<String?>(1); mockEditor
        }
        `when`(mockEditor.putStringSet(anyString(), any())).thenAnswer {
            store[it.getArgument<String>(0)] = it.getArgument<Set<String>?>(1); mockEditor
        }
        `when`(mockEditor.remove(anyString())).thenAnswer {
            store.remove(it.getArgument<String>(0)); mockEditor
        }
        `when`(mockEditor.apply()).thenAnswer { mockEditor }

        `when`(mockSharedPrefs.getInt(anyString(), anyInt())).thenAnswer {
            store[it.getArgument<String>(0)] as? Int ?: it.getArgument<Int>(1)
        }
        `when`(mockSharedPrefs.getBoolean(anyString(), anyBoolean())).thenAnswer {
            store[it.getArgument<String>(0)] as? Boolean ?: it.getArgument<Boolean>(1)
        }
        `when`(mockSharedPrefs.getString(anyString(), nullable(String::class.java))).thenAnswer {
            store[it.getArgument<String>(0)] as? String ?: it.getArgument<String?>(1)
        }
        `when`(mockSharedPrefs.getStringSet(anyString(), any())).thenAnswer {
            store[it.getArgument<String>(0)] as? Set<String> ?: it.getArgument<Set<String>?>(1)
        }

        SubscriptionManager.initialize(mockContext)
    }

    @After
    fun tearDown() {
        SubscriptionManager.resetForTesting()
    }

    /** The calls `handleCustomerInfo` makes when the entitlement is active. */
    private fun storeReportsActiveSubscription() {
        SubscriptionManager.reloadAccountLedger()
        SubscriptionManager.activatePremium()
        SubscriptionManager.grantMonthlyPremiumCredits()
    }

    /** The calls it makes when there is no active subscription. */
    private fun storeReportsNoSubscription() {
        SubscriptionManager.reloadAccountLedger()
        SubscriptionManager.setPremium(false)
    }

    // --- Purchase -------------------------------------------------------------

    @Test
    fun `a successful purchase grants premium and does not mint credits locally`() {
        SubscriptionManager.setQuestionsRemaining(4)

        storeReportsActiveSubscription()

        assertTrue(SubscriptionManager.isPremiumUser.value)
        // The server owns the balance. A local grant here is what produced the duplicate credits.
        assertEquals(4, SubscriptionManager.questionsRemaining.intValue)
    }

    @Test
    fun `a cancelled or failed purchase leaves the account untouched`() {
        SubscriptionManager.setQuestionsRemaining(4)

        // Neither cancellation nor failure produces an entitlement, so the reconciliation that
        // runs afterwards is the no-subscription one.
        storeReportsNoSubscription()

        assertFalse(SubscriptionManager.isPremiumUser.value)
        assertEquals(4, SubscriptionManager.questionsRemaining.intValue)
    }

    // --- Relaunch and renewal -------------------------------------------------

    /**
     * `handleCustomerInfo` runs on every launch, restore and purchase callback. Replaying it must
     * be inert — this is the property the old client-side monthly grant broke.
     */
    @Test
    fun `replaying the store callback many times changes nothing`() {
        SubscriptionManager.setQuestionsRemaining(10)

        repeat(25) { storeReportsActiveSubscription() }

        assertTrue(SubscriptionManager.isPremiumUser.value)
        assertEquals(10, SubscriptionManager.questionsRemaining.intValue)
    }

    /**
     * A renewal crossing a month boundary must not mint credits on the client either. Neither
     * side grants a subscription allowance any more; the client only records which billing
     * period it has seen, and this pins that the recording never moves the wallet.
     */
    @Test
    fun `a renewal into a new calendar month grants nothing locally`() {
        SubscriptionManager.setQuestionsRemaining(10)
        storeReportsActiveSubscription()

        SubscriptionManager.grantMonthlyPremiumCredits("2026-09")
        SubscriptionManager.grantMonthlyPremiumCredits("2026-10")

        assertEquals(10, SubscriptionManager.questionsRemaining.intValue)
        assertEquals("2026-10", SubscriptionManager.lastGrantedPeriod())
    }

    // --- Expiry ---------------------------------------------------------------

    @Test
    fun `expiry revokes premium but never the wallet or the chart`() {
        storeReportsActiveSubscription()
        SubscriptionManager.activateNatalChart()
        SubscriptionManager.setQuestionsRemaining(15)

        // The next launch after the subscription lapses.
        storeReportsNoSubscription()

        assertFalse(SubscriptionManager.isPremiumUser.value)
        // Credits do not expire — this is the claim the paywall makes about the allowance, so
        // it is worth a test rather than a comment.
        assertEquals(15, SubscriptionManager.questionsRemaining.intValue)
        // A one-time purchase cannot lapse with a subscription.
        assertTrue(SubscriptionManager.hasNatalChartAccess)
    }

    @Test
    fun `deep analysis stops being active when the subscription lapses`() {
        storeReportsActiveSubscription()
        SubscriptionManager.setDeepAnalysisEnabled(true)
        assertTrue(SubscriptionManager.isDeepAnalysisActive)

        storeReportsNoSubscription()

        // The stored preference outlives the entitlement, so the entitlement has to be re-checked
        // at read time — otherwise a lapsed account keeps routing to the expensive model tier.
        assertFalse(SubscriptionManager.isDeepAnalysisActive)
    }

    @Test
    fun `deep analysis cannot be switched on without a subscription`() {
        storeReportsNoSubscription()

        SubscriptionManager.setDeepAnalysisEnabled(true)

        assertFalse(SubscriptionManager.deepAnalysisEnabled.value)
    }

    // --- Reinstall ------------------------------------------------------------

    /**
     * A reinstall starts with empty storage and then replays the full purchase history. Consumables
     * must come back; nothing may come back twice.
     */
    @Test
    fun `a reinstall restores paid consumables exactly once`() {
        SubscriptionManager.creditCompatibilityPurchases(listOf("txn_a", "txn_b"))
        assertEquals(2, SubscriptionManager.compatibilityExtraCredits.intValue)

        // Wipe local state the way a fresh install would, then let the store replay.
        store.clear()
        SubscriptionManager.resetForTesting()
        SubscriptionManager.initialize(mockContext)

        assertEquals(2, SubscriptionManager.creditCompatibilityPurchases(listOf("txn_a", "txn_b")))
        assertEquals(2, SubscriptionManager.compatibilityExtraCredits.intValue)

        // The same replay on a warm install must be worth nothing.
        assertEquals(0, SubscriptionManager.creditCompatibilityPurchases(listOf("txn_a", "txn_b")))
        assertEquals(2, SubscriptionManager.compatibilityExtraCredits.intValue)
    }

    // --- Entitlement configuration -------------------------------------------

    /**
     * The entitlement identifier is resolved by string against the RevenueCat dashboard, and a
     * mismatch is silent: a paying customer simply gets nothing. The allow-list is what spans a
     * rename, so its parsing is worth pinning.
     */
    @Test
    fun `premium entitlement ids are a non-empty allow-list`() {
        assertTrue(SubscriptionManager.PREMIUM_ENTITLEMENT_IDS.isNotEmpty())
        assertTrue(SubscriptionManager.PREMIUM_ENTITLEMENT_IDS.none { it.isBlank() })
        assertEquals(
            SubscriptionManager.PREMIUM_ENTITLEMENT_IDS.first(),
            SubscriptionManager.PREMIUM_ENTITLEMENT_ID,
        )
    }

    @Test
    fun `the natal chart entitlement is separate from premium`() {
        storeReportsActiveSubscription()

        // A subscription must never imply the one-time chart purchase: they are different revenue
        // lines and SubscriptionManager documents this as its most explicit boundary.
        assertFalse(SubscriptionManager.hasNatalChartAccess)
    }
}
