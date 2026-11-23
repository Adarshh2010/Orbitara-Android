package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import com.revenuecat.purchases.EntitlementInfo
import com.revenuecat.purchases.EntitlementInfos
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

    @Test fun `expired named plan does not hide an active subscription under a new identifier`() {
        val expired = mock(EntitlementInfo::class.java)
        val active = mock(EntitlementInfo::class.java)
        val chart = mock(EntitlementInfo::class.java)
        val entitlements = mock(EntitlementInfos::class.java)
        `when`(active.expirationDate).thenReturn(java.util.Date())
        `when`(entitlements["pro"]).thenReturn(expired)
        `when`(entitlements.active).thenReturn(mapOf("natal_chart" to chart, "renamed_pro" to active))

        assertSame(active, activeProEntitlement(entitlements, listOf("pro")))
        `when`(entitlements.active).thenReturn(mapOf("natal_chart" to chart))
        assertNull(activeProEntitlement(entitlements, listOf("pro")))
        `when`(entitlements.active).thenReturn(mapOf("pro" to active))
        assertSame(active, activeProEntitlement(entitlements, listOf("pro")))
    }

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
        assertEquals(5, SubscriptionManager.questionsRemaining.intValue)
        assertFalse(SubscriptionManager.isPremiumUser.value)
    }

    @Test
    fun `setQuestionsRemaining updates question count`() {
        SubscriptionManager.setQuestionsRemaining(5)

        assertEquals(5, SubscriptionManager.questionsRemaining.intValue)
        // Namespaced by account, not device-global. The bare "wallet_tokens" this used to
        // expect is what let a second account on the same device read back the first
        // account's balance and entitlement. "anon" is the scope used when no Firebase user
        // is signed in, which is every unit test.
        verify(mockEditor).putInt(eq("anon__wallet_tokens"), eq(5))
    }

    @Test
    fun `setQuestionsRemaining prevents negative values`() {
        SubscriptionManager.setQuestionsRemaining(-10)

        assertEquals(0, SubscriptionManager.questionsRemaining.intValue)
    }

    @Test
    fun `decrementQuestions returns true when sufficient questions`() {
        SubscriptionManager.setQuestionsRemaining(5)

        val result = SubscriptionManager.decrementQuestions(1)

        assertTrue(result)
        assertEquals(4, SubscriptionManager.questionsRemaining.intValue)
    }

    @Test
    fun `decrementQuestions returns false when insufficient questions`() {
        SubscriptionManager.setQuestionsRemaining(0)

        val result = SubscriptionManager.decrementQuestions(1)

        assertFalse(result)
        assertEquals(0, SubscriptionManager.questionsRemaining.intValue)
    }

    @Test
    fun `addQuestions increases question count`() {
        SubscriptionManager.setQuestionsRemaining(5)
        SubscriptionManager.addQuestions(3)

        assertEquals(8, SubscriptionManager.questionsRemaining.intValue)
    }

    // --- Premium entitlement -------------------------------------------------

    /**
     * Regression: this used to assert 400, expecting `activatePremium` to hand out 300 credits
     * on the `!isPremiumUser` edge. That grant fired exactly once per install and never again,
     * so renewing subscribers stopped receiving the allowance the paywall sold.
     *
     * The allowance itself has since been retired — a subscription grants no credits at all now
     * — which makes this assertion stronger rather than obsolete: activating premium must leave
     * the wallet exactly where it was.
     */
    @Test
    fun `activatePremium sets entitlement without granting credits`() {
        SubscriptionManager.setQuestionsRemaining(10)
        SubscriptionManager.setPremium(false)

        SubscriptionManager.activatePremium()

        assertTrue(SubscriptionManager.isPremiumUser.value)
        assertEquals(10, SubscriptionManager.questionsRemaining.intValue)
    }

    @Test
    fun `activatePremium is idempotent`() {
        SubscriptionManager.setQuestionsRemaining(10)
        SubscriptionManager.setPremium(false)

        SubscriptionManager.activatePremium()
        val firstTotal = SubscriptionManager.questionsRemaining.intValue
        SubscriptionManager.activatePremium()

        assertEquals(firstTotal, SubscriptionManager.questionsRemaining.intValue)
        assertTrue(SubscriptionManager.isPremiumUser.value)
    }

    /** Premium is unmetered: a subscriber must never be drained or blocked. */
    @Test
    fun `decrementQuestions never spends a premium user's wallet`() {
        SubscriptionManager.setPremium(true)
        SubscriptionManager.setQuestionsRemaining(0)

        assertTrue(SubscriptionManager.decrementQuestions(1))
        assertEquals(0, SubscriptionManager.questionsRemaining.intValue)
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
        SubscriptionManager.setQuestionsRemaining(0)

        assertFalse(SubscriptionManager.grantMonthlyPremiumCredits("2026-08"))
        assertEquals(0, SubscriptionManager.questionsRemaining.intValue)

        // Replayed on every launch, sign-in, purchase and restore. Still nothing.
        assertFalse(SubscriptionManager.grantMonthlyPremiumCredits("2026-08"))
        assertEquals(0, SubscriptionManager.questionsRemaining.intValue)

        // A new calendar period is the case that used to pay out a second time.
        assertFalse(SubscriptionManager.grantMonthlyPremiumCredits("2026-09"))
        assertEquals(0, SubscriptionManager.questionsRemaining.intValue)
    }

    /**
     * The period marker is still recorded, so the UI can render a billing-period boundary
     * without a network call. It marks a boundary, not a payout — nothing is topped up.
     */
    @Test
    fun `grantMonthlyPremiumCredits records the period it was called for`() {
        SubscriptionManager.setPremium(true)

        SubscriptionManager.grantMonthlyPremiumCredits("2026-08")

        assertEquals("2026-08", SubscriptionManager.lastGrantedPeriod())
    }

    @Test
    fun `grantMonthlyPremiumCredits refuses non-premium accounts`() {
        SubscriptionManager.setPremium(false)
        SubscriptionManager.setQuestionsRemaining(0)

        assertFalse(SubscriptionManager.grantMonthlyPremiumCredits("2026-08"))
        assertEquals(0, SubscriptionManager.questionsRemaining.intValue)
    }

    /**
     * The fair-use figure the paywall discloses and the figure the server enforces must be the
     * same number.
     *
     * This replaces `advertised premium allowance is pinned to the backend constant`, which
     * pinned `PREMIUM_WEEKLY_CREDITS` / `PREMIUM_MONTHLY_CREDITS` / `PREMIUM_ANNUAL_CREDITS` to
     * 144 / 504 / 6048. Those constants are gone: a subscription grants no credits, so there is
     * no allowance left to keep in step.
     *
     * What now has to agree across the wire is the fair-use ceiling, and the consequence of
     * drift is worse than a wrong number on a card. The app says "Up to 10 personal questions a
     * day". If the server enforces a lower one, a subscriber is refused at a point the app
     * told them they would not be — the app would be advertising a limit it does not honour.
     *
     * A JVM unit test cannot read the Node constant, so it pins the client side and names the
     * file that has to match. If this fails, change both this expectation and
     * `PRO_DAILY_QUESTION_CAP` in backend/functions/src/pricing.js — not just this line. The
     * backend has its own guard on the same pair in
     * `backend/functions/src/services/monetization.test.js`.
     */
    @Test
    fun `disclosed fair-use cap is pinned to the backend constant`() {
        assertEquals(
            "PREMIUM_FAIR_USE_DAILY_QUESTIONS must match PRO_DAILY_QUESTION_CAP " +
                "in backend/functions/src/pricing.js",
            10,
            SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS,
        )
    }

    /**
     * A question must cost the same on both sides of the wire.
     *
     * The client debits optimistically so the balance moves the instant the user sends, and the
     * server debits authoritatively. If the two costs differ, every question leaves the wallet
     * off by the difference until the next `refreshAccountState` snaps it back — which reads as
     * a balance that changes on its own.
     */
    @Test
    fun `question cost is pinned to the backend constant`() {
        assertEquals(
            "QUESTION_COST must match QUESTION_COST_CREDITS in backend/functions/src/pricing.js",
            30,
            SubscriptionManager.QUESTION_COST,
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
    fun `free user has no compatibility reports`() {
        SubscriptionManager.setPremium(false)

        assertEquals(0, SubscriptionManager.compatibilityReportsRemaining)
        assertFalse(SubscriptionManager.canOpenCompatibilityReport)
        assertFalse(SubscriptionManager.consumeCompatibilityReport())
    }

    /**
     * The report is not a subscription perk.
     *
     * Pro used to include two, which made the $9.99 SKU unsellable: weekly Pro is $6.99,
     * so anyone who wanted one report was better off subscribing, taking both, and
     * cancelling. Subscribing must now grant exactly nothing here — a subscriber and a
     * free user read from the same balance, and the only ways to fill it are a one-time
     * purchase or the 30-day streak milestone.
     */
    @Test
    fun `premium alone grants no compatibility reports`() {
        SubscriptionManager.setPremium(true)

        assertEquals(0, SubscriptionManager.compatibilityReportsTotal)
        assertEquals(0, SubscriptionManager.compatibilityReportsRemaining)
        assertFalse(SubscriptionManager.canOpenCompatibilityReport)
        assertFalse(SubscriptionManager.consumeCompatibilityReport())
    }

    /**
     * Losing a subscription must not disturb a report the user bought outright.
     *
     * Under the old bundle the remaining count was a function of `isPremiumUser`, so a
     * lapsed subscription silently revoked purchased reports along with the included
     * ones. Reports are now one-time property: nothing renews, so nothing expires.
     */
    @Test
    fun `purchased reports survive losing premium`() {
        SubscriptionManager.setPremium(true)
        assertEquals(1, SubscriptionManager.creditCompatibilityPurchases(listOf("txn_paid")))
        assertEquals(1, SubscriptionManager.compatibilityReportsRemaining)

        SubscriptionManager.setPremium(false)

        assertEquals(1, SubscriptionManager.compatibilityReportsRemaining)
        assertTrue(SubscriptionManager.canOpenCompatibilityReport)
        assertTrue(SubscriptionManager.consumeCompatibilityReport())
        assertEquals(0, SubscriptionManager.compatibilityReportsRemaining)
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
        SubscriptionManager.setQuestionsRemaining(50)
        SubscriptionManager.setPremium(true)
        SubscriptionManager.activateNatalChart()
        SubscriptionManager.creditCompatibilityPurchases(listOf("txn_reset"))

        SubscriptionManager.resetLocalState()

        assertEquals(5, SubscriptionManager.questionsRemaining.intValue)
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
        SubscriptionManager.setQuestionsRemaining(50)
        SubscriptionManager.creditCompatibilityPurchases(listOf("txn_paid"))
        assertTrue(SubscriptionManager.consumeCompatibilityReport())

        val walletBefore = SubscriptionManager.questionsRemaining.intValue

        repeat(3) {
            // Sign out, then the store replays the verified purchase history on sign-in.
            SubscriptionManager.resetLocalState()
            SubscriptionManager.reloadAccountLedger()
            SubscriptionManager.activatePremium()
            SubscriptionManager.creditCompatibilityPurchases(listOf("txn_paid"))
            SubscriptionManager.grantMonthlyPremiumCredits("2026-08")
        }

        // The wallet resets to the free-tier starting balance on sign-out, and no cycle may add
        // anything on top of it — activatePremium no longer pays a welcome bonus and
        // grantMonthlyPremiumCredits no longer pays at all.
        assertEquals(5, SubscriptionManager.questionsRemaining.intValue)
        assertEquals(50, walletBefore)

        // One purchase, still one report — and the report spent before signing out stays
        // spent, so the included allowance is not refreshed by cycling either.
        assertEquals(1, SubscriptionManager.compatibilityExtraCredits.intValue)
        assertEquals(1, SubscriptionManager.compatibilityReportsUsed.intValue)
    }
}
