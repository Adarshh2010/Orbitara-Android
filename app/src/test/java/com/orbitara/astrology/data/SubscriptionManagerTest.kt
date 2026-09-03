package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.MockitoAnnotations

/**
 * Unit tests for [SubscriptionManager].
 *
 * The prefs mock is backed by a real map rather than bare stubs. The previous version
 * left `putString`, `putStringSet` and `remove` un-stubbed, so Mockito returned null for
 * the builder chain and `resetLocalState` died on a NullPointerException before it could
 * assert anything. A map-backed fake also lets the idempotency tests below actually
 * observe the persisted ledger, which is the whole point of those tests.
 */
class SubscriptionManagerTest {

    @Mock
    private lateinit var mockContext: Context

    @Mock
    private lateinit var mockSharedPrefs: SharedPreferences

    @Mock
    private lateinit var mockEditor: SharedPreferences.Editor

    private val prefsStorage = mutableMapOf<String, Any?>()

    @Before
    @Suppress("UNCHECKED_CAST")
    fun setup() {
        MockitoAnnotations.openMocks(this)
        prefsStorage.clear()

        // SubscriptionManager is a Kotlin object and caches its SharedPreferences handle
        // for the process lifetime. Without this, every test after the first would read
        // and write the first test's mock and the results would depend on run order.
        SubscriptionManager.resetForTesting()

        `when`(mockContext.applicationContext).thenReturn(mockContext)
        `when`(mockContext.getSharedPreferences(anyString(), anyInt())).thenReturn(mockSharedPrefs)
        `when`(mockSharedPrefs.edit()).thenReturn(mockEditor)

        `when`(mockEditor.putInt(anyString(), anyInt())).thenAnswer {
            prefsStorage[it.getArgument<String>(0)] = it.getArgument<Int>(1); mockEditor
        }
        `when`(mockEditor.putBoolean(anyString(), anyBoolean())).thenAnswer {
            prefsStorage[it.getArgument<String>(0)] = it.getArgument<Boolean>(1); mockEditor
        }
        `when`(mockEditor.putString(anyString(), nullable(String::class.java))).thenAnswer {
            prefsStorage[it.getArgument<String>(0)] = it.getArgument<String?>(1); mockEditor
        }
        `when`(mockEditor.putStringSet(anyString(), any())).thenAnswer {
            prefsStorage[it.getArgument<String>(0)] = it.getArgument<Set<String>?>(1); mockEditor
        }
        `when`(mockEditor.remove(anyString())).thenAnswer {
            prefsStorage.remove(it.getArgument<String>(0)); mockEditor
        }
        `when`(mockEditor.apply()).thenAnswer { mockEditor }

        `when`(mockSharedPrefs.getInt(anyString(), anyInt())).thenAnswer {
            prefsStorage[it.getArgument<String>(0)] as? Int ?: it.getArgument<Int>(1)
        }
        `when`(mockSharedPrefs.getBoolean(anyString(), anyBoolean())).thenAnswer {
            prefsStorage[it.getArgument<String>(0)] as? Boolean ?: it.getArgument<Boolean>(1)
        }
        `when`(mockSharedPrefs.getString(anyString(), nullable(String::class.java))).thenAnswer {
            prefsStorage[it.getArgument<String>(0)] as? String ?: it.getArgument<String?>(1)
        }
        `when`(mockSharedPrefs.getStringSet(anyString(), any())).thenAnswer {
            prefsStorage[it.getArgument<String>(0)] as? Set<String> ?: it.getArgument<Set<String>?>(1)
        }

        SubscriptionManager.initialize(mockContext)
    }

    @After
    fun tearDown() {
        // Leave no cached handle behind for the next test class in this JVM.
        SubscriptionManager.resetForTesting()
    }

    @Test
    fun `initialize sets default values`() {
        assertEquals(150, SubscriptionManager.walletTokens.intValue)
        assertFalse(SubscriptionManager.isPremiumUser.value)
    }

    @Test
    fun `setWalletTokens updates token count`() {
        SubscriptionManager.setWalletTokens(150)

        assertEquals(150, SubscriptionManager.walletTokens.intValue)
        // Namespaced by account, not device-global. The bare "wallet_tokens" this used to
        // expect is what let a second account on the same device read back the first
        // account's balance and entitlement. "anon" is the scope used when no Firebase user
        // is signed in, which is every unit test.
        verify(mockEditor).putInt(eq("anon__wallet_tokens"), eq(150))
    }

    @Test
    fun `setWalletTokens prevents negative values`() {
        SubscriptionManager.setWalletTokens(-10)

        assertEquals(0, SubscriptionManager.walletTokens.intValue)
    }

    @Test
    fun `decrementTokens returns true when sufficient tokens`() {
        SubscriptionManager.setWalletTokens(50)

        val result = SubscriptionManager.decrementTokens(30)

        assertTrue(result)
        assertEquals(20, SubscriptionManager.walletTokens.intValue)
    }

    @Test
    fun `decrementTokens returns false when insufficient tokens`() {
        SubscriptionManager.setWalletTokens(20)

        val result = SubscriptionManager.decrementTokens(30)

        assertFalse(result)
        assertEquals(20, SubscriptionManager.walletTokens.intValue)
    }

    @Test
    fun `addTokens increases token count`() {
        SubscriptionManager.setWalletTokens(100)
        SubscriptionManager.addTokens(50)

        assertEquals(150, SubscriptionManager.walletTokens.intValue)
    }

    // --- Premium entitlement -------------------------------------------------

    /**
     * Regression: this used to assert 400, expecting `activatePremium` to hand out the
     * monthly 300 credits on the `!isPremiumUser` edge. That grant fired exactly once
     * per install and never again, so renewing subscribers stopped receiving the
     * allowance the paywall sells. Credits now come only from
     * [SubscriptionManager.grantMonthlyPremiumCredits], and this test pins that split.
     */
    @Test
    fun `activatePremium sets entitlement without granting credits`() {
        SubscriptionManager.setWalletTokens(100)
        SubscriptionManager.setPremium(false)

        SubscriptionManager.activatePremium()

        assertTrue(SubscriptionManager.isPremiumUser.value)
        assertEquals(100, SubscriptionManager.walletTokens.intValue)
    }

    @Test
    fun `activatePremium is idempotent`() {
        SubscriptionManager.setWalletTokens(100)
        SubscriptionManager.setPremium(false)

        SubscriptionManager.activatePremium()
        val firstTotal = SubscriptionManager.walletTokens.intValue
        SubscriptionManager.activatePremium()

        assertEquals(firstTotal, SubscriptionManager.walletTokens.intValue)
        assertTrue(SubscriptionManager.isPremiumUser.value)
    }

    /** Premium is unmetered: a subscriber must never be drained or blocked. */
    @Test
    fun `decrementTokens never spends a premium user's wallet`() {
        SubscriptionManager.setPremium(true)
        SubscriptionManager.setWalletTokens(0)

        assertTrue(SubscriptionManager.decrementTokens(30))
        assertEquals(0, SubscriptionManager.walletTokens.intValue)
    }

    // --- Monthly credit grant ------------------------------------------------

    /**
     * The client must never move the balance for a subscription. This is the regression test for
     * "my account credits credits automatically".
     *
     * The previous version of this test asserted the opposite — that the first call granted 300,
     * a replay granted nothing, and the next period granted another 300. Those assertions passed
     * while the bug was live, because they only ever exercised *one* of the two ledgers that
     * existed. The backend grants the same allowance in `getAccountState`, keyed on a field in
     * the wallet document, and `refreshAccountState` then overwrites the local wallet with the
     * server's figure. So a subscriber's launch moved the balance twice, and on a cold start
     * where Firebase Auth had not yet restored the session the client's own ledger was filed
     * under the "anon" namespace while the credits landed in the signed-in wallet — which meant
     * the same month could be granted twice as soon as the uid resolved.
     *
     * A test that pins client-side granting cannot coexist with the fix, so it is inverted
     * rather than deleted: the point worth defending is that this call has no effect on the
     * wallet, whatever it is passed and however often it runs.
     */
    @Test
    fun `grantMonthlyPremiumCredits never moves the wallet - the server is the only grantor`() {
        SubscriptionManager.setPremium(true)
        SubscriptionManager.setWalletTokens(0)

        assertFalse(SubscriptionManager.grantMonthlyPremiumCredits("2026-08", 420))
        assertEquals(0, SubscriptionManager.walletTokens.intValue)

        // Replayed on every launch, sign-in, purchase and restore. Still nothing.
        assertFalse(SubscriptionManager.grantMonthlyPremiumCredits("2026-08", 420))
        assertEquals(0, SubscriptionManager.walletTokens.intValue)

        // A new calendar period is the case that used to pay out a second time.
        assertFalse(SubscriptionManager.grantMonthlyPremiumCredits("2026-09", 420))
        assertEquals(0, SubscriptionManager.walletTokens.intValue)
    }

    /** The period marker is still recorded, so the UI can say when the next top-up lands. */
    @Test
    fun `grantMonthlyPremiumCredits records the period it was called for`() {
        SubscriptionManager.setPremium(true)

        SubscriptionManager.grantMonthlyPremiumCredits("2026-08", 420)

        assertEquals("2026-08", SubscriptionManager.lastGrantedPeriod())
    }

    @Test
    fun `grantMonthlyPremiumCredits refuses non-premium accounts`() {
        SubscriptionManager.setPremium(false)
        SubscriptionManager.setWalletTokens(0)

        assertFalse(SubscriptionManager.grantMonthlyPremiumCredits("2026-08", 420))
        assertEquals(0, SubscriptionManager.walletTokens.intValue)
    }

    /**
     * The advertised allowance and the figure the server pays must be the same number.
     *
     * This cannot assert against the backend directly from a JVM unit test, so it pins the
     * client constant instead and names the file that has to match. It exists because the two
     * values are in different languages in different directories, and the failure mode when they
     * drift is silent: the paywall promises one number and the wallet receives another, which
     * looks to the user like the app shortchanged them.
     *
     * If this fails, the fix is to change both this expectation and
     * `PREMIUM_MONTHLY_CREDITS` in backend/functions/index.js — not just this line.
     */
    @Test
    fun `advertised premium allowance is pinned to the backend constant`() {
        assertEquals(
            "PREMIUM_WEEKLY_CREDITS must match backend/functions/src/constants.js",
            144,
            SubscriptionManager.PREMIUM_WEEKLY_CREDITS,
        )
        assertEquals(
            "PREMIUM_MONTHLY_CREDITS must match backend/functions/src/constants.js",
            504,
            SubscriptionManager.PREMIUM_MONTHLY_CREDITS,
        )
        assertEquals(
            "PREMIUM_ANNUAL_CREDITS must match backend/functions/src/constants.js",
            6048,
            SubscriptionManager.PREMIUM_ANNUAL_CREDITS,
        )
    }

    // --- Compatibility reports (consumable) ----------------------------------

    /**
     * Regression for the double-credit bug: the same purchase reached
     * `creditCompatibilityPurchases` twice under two different identifier formats
     * (Play's `orderId` and RevenueCat's `transactionIdentifier`), and the ledger could
     * not tell they were one payment. Only the RevenueCat-verified path survives, and
     * replaying its identifiers must grant nothing.
     */
    @Test
    fun `creditCompatibilityPurchases grants once per transaction id`() {
        assertEquals(2, SubscriptionManager.creditCompatibilityPurchases(listOf("txn_a", "txn_b")))
        assertEquals(2, SubscriptionManager.compatibilityExtraCredits.intValue)

        // Replayed on every launch, restore and purchase callback.
        assertEquals(0, SubscriptionManager.creditCompatibilityPurchases(listOf("txn_a", "txn_b")))
        assertEquals(2, SubscriptionManager.compatibilityExtraCredits.intValue)

        // A genuinely new purchase still lands.
        assertEquals(1, SubscriptionManager.creditCompatibilityPurchases(listOf("txn_a", "txn_c")))
        assertEquals(3, SubscriptionManager.compatibilityExtraCredits.intValue)
    }

    @Test
    fun `creditCompatibilityPurchases ignores blank identifiers`() {
        assertEquals(0, SubscriptionManager.creditCompatibilityPurchases(listOf("", "  ")))
        assertEquals(0, SubscriptionManager.compatibilityExtraCredits.intValue)
    }

    @Test
    fun `free user has no included compatibility reports`() {
        SubscriptionManager.setPremium(false)

        assertEquals(0, SubscriptionManager.compatibilityReportsRemaining)
        assertFalse(SubscriptionManager.canOpenCompatibilityReport)
        assertFalse(SubscriptionManager.consumeCompatibilityReport())
    }

    @Test
    fun `premium user consumes the included allowance then hits the paywall`() {
        SubscriptionManager.setPremium(true)

        assertEquals(
            SubscriptionManager.PREMIUM_COMPATIBILITY_REPORTS,
            SubscriptionManager.compatibilityReportsRemaining
        )
        repeat(SubscriptionManager.PREMIUM_COMPATIBILITY_REPORTS) {
            assertTrue(SubscriptionManager.consumeCompatibilityReport())
        }

        assertEquals(0, SubscriptionManager.compatibilityReportsRemaining)
        assertFalse(SubscriptionManager.consumeCompatibilityReport())
    }

    // --- Natal chart (non-consumable) ----------------------------------------

    /**
     * The chart is a separate purchase from the subscription. A Pro subscriber who has
     * not bought it must not receive it, or the one-time revenue line disappears.
     */
    @Test
    fun `premium alone does not unlock the natal chart`() {
        SubscriptionManager.setPremium(true)

        assertFalse(SubscriptionManager.hasNatalChartAccess)

        SubscriptionManager.activateNatalChart()

        assertTrue(SubscriptionManager.hasNatalChartAccess)
    }

    // --- Sign-out ------------------------------------------------------------

    @Test
    fun `resetLocalState restores default values`() {
        SubscriptionManager.setWalletTokens(500)
        SubscriptionManager.setPremium(true)
        SubscriptionManager.activateNatalChart()
        SubscriptionManager.creditCompatibilityPurchases(listOf("txn_reset"))

        SubscriptionManager.resetLocalState()

        assertEquals(150, SubscriptionManager.walletTokens.intValue)
        assertFalse(SubscriptionManager.isPremiumUser.value)
        assertFalse(SubscriptionManager.natalChartUnlocked.value)
        assertEquals(0, SubscriptionManager.compatibilityExtraCredits.intValue)
        assertEquals(0, SubscriptionManager.compatibilityReportsUsed.intValue)
    }

    /**
     * The ledger is namespaced per account and survives sign-out on purpose. It records
     * what has already been paid for; the store replays the whole purchase history on the
     * next sign-in, so clearing it would re-grant everything. Isolation between accounts
     * comes from the namespace, not from deletion.
     */
    @Test
    fun `resetLocalState keeps the credited transaction ledger`() {
        SubscriptionManager.creditCompatibilityPurchases(listOf("txn_x"))
        SubscriptionManager.resetLocalState()

        assertEquals(0, SubscriptionManager.creditCompatibilityPurchases(listOf("txn_x")))
    }

    /**
     * Regression for the sign-out/sign-in revenue leak.
     *
     * Sign-out used to delete the granted-period and credited-transaction ledgers while
     * the store kept replaying the full purchase history on the next sign-in. A subscriber
     * could therefore cycle sign-out → sign-in to restore every spent $5 compatibility
     * report and re-collect the monthly credit allowance, without limit. Each cycle
     * below must now be worth nothing.
     *
     * The credit half of this is now structurally impossible rather than defended by a ledger:
     * the client does not grant credits at all, so no number of sign-out cycles can mint any.
     * The compatibility-report half still depends on the namespaced transaction ledger, and that
     * is what the assertions below are really pinning.
     */
    @Test
    fun `signing out and back in grants nothing a second time`() {
        SubscriptionManager.setPremium(true)
        SubscriptionManager.setWalletTokens(500)
        SubscriptionManager.creditCompatibilityPurchases(listOf("txn_paid"))
        assertTrue(SubscriptionManager.consumeCompatibilityReport())

        val walletBefore = SubscriptionManager.walletTokens.intValue

        repeat(3) {
            // Sign out, then the store replays the verified purchase history on sign-in.
            SubscriptionManager.resetLocalState()
            SubscriptionManager.reloadAccountLedger()
            SubscriptionManager.activatePremium()
            SubscriptionManager.creditCompatibilityPurchases(listOf("txn_paid"))
            SubscriptionManager.grantMonthlyPremiumCredits("2026-08", 420)
        }

        // The wallet resets to the free-tier starting balance on sign-out, and no cycle may add
        // anything on top of it — activatePremium no longer pays a welcome bonus and
        // grantMonthlyPremiumCredits no longer pays at all.
        assertEquals(150, SubscriptionManager.walletTokens.intValue)
        assertEquals(500, walletBefore)

        // One purchase, still one report — and the report spent before signing out stays
        // spent, so the included allowance is not refreshed by cycling either.
        assertEquals(1, SubscriptionManager.compatibilityExtraCredits.intValue)
        assertEquals(1, SubscriptionManager.compatibilityReportsUsed.intValue)
    }
}
