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

    /** A subscription adds nothing to the question balance: activating premium leaves it as it was. */
    @Test
    fun `activatePremium sets entitlement without granting questions`() {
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

    // --- Premium period record ----------------------------------------------

    /** The client never moves the balance for a subscription; the server is the only grantor. */
    @Test
    fun `recordPremiumPeriod never moves the balance - the server is the only grantor`() {
        SubscriptionManager.setPremium(true)
        SubscriptionManager.setQuestionsRemaining(0)

        SubscriptionManager.recordPremiumPeriod("2026-08")
        assertEquals(0, SubscriptionManager.questionsRemaining.intValue)

        // Replayed on every launch, sign-in, purchase and restore. Still nothing.
        SubscriptionManager.recordPremiumPeriod("2026-08")
        assertEquals(0, SubscriptionManager.questionsRemaining.intValue)

        // A new calendar period changes nothing either.
        SubscriptionManager.recordPremiumPeriod("2026-09")
        assertEquals(0, SubscriptionManager.questionsRemaining.intValue)
    }

    /**
     * The period marker is recorded, so the UI can render a billing-period boundary
     * without a network call. It marks a boundary, not a payout.
     */
    @Test
    fun `recordPremiumPeriod records the period it was called for`() {
        SubscriptionManager.setPremium(true)

        SubscriptionManager.recordPremiumPeriod("2026-08")

        assertEquals("2026-08", SubscriptionManager.lastGrantedPeriod())
    }

    @Test
    fun `recordPremiumPeriod ignores non-premium accounts`() {
        SubscriptionManager.setPremium(false)
        SubscriptionManager.setQuestionsRemaining(0)

        SubscriptionManager.recordPremiumPeriod("2026-08")

        assertEquals(0, SubscriptionManager.questionsRemaining.intValue)
        assertEquals(null, SubscriptionManager.lastGrantedPeriod())
    }

    /**
     * The fair-use figure the paywall discloses and the figure the server enforces must be the
     * same number. The consequence of drift is worse than a wrong number on a card. The app says "unlimited" next to this
     * figure. If the server enforces a lower one, a subscriber is refused at a point the app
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
            30,
            SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS,
        )
    }

    // --- Compatibility reports (consumable) ----------------------------------

    /**
     * Regression for the double-grant bug: the same purchase reached
     * `recordCompatibilityPurchases` twice under two different identifier formats
     * (Play's `orderId` and RevenueCat's `transactionIdentifier`), and the ledger could
     * not tell they were one payment. Only the RevenueCat-verified path survives, and
     * replaying its identifiers must grant nothing.
     */
    @Test
    fun `recordCompatibilityPurchases grants once per transaction id`() {
        assertEquals(2, SubscriptionManager.recordCompatibilityPurchases(listOf("txn_a", "txn_b")))
        assertEquals(2, SubscriptionManager.compatibilityReportsPurchased.intValue)

        // Replayed on every launch, restore and purchase callback.
        assertEquals(0, SubscriptionManager.recordCompatibilityPurchases(listOf("txn_a", "txn_b")))
        assertEquals(2, SubscriptionManager.compatibilityReportsPurchased.intValue)

        // A genuinely new purchase still lands.
        assertEquals(1, SubscriptionManager.recordCompatibilityPurchases(listOf("txn_a", "txn_c")))
        assertEquals(3, SubscriptionManager.compatibilityReportsPurchased.intValue)
    }

    @Test
    fun `recordCompatibilityPurchases ignores blank identifiers`() {
        assertEquals(0, SubscriptionManager.recordCompatibilityPurchases(listOf("", "  ")))
        assertEquals(0, SubscriptionManager.compatibilityReportsPurchased.intValue)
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
        assertEquals(1, SubscriptionManager.recordCompatibilityPurchases(listOf("txn_paid")))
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
        SubscriptionManager.recordCompatibilityPurchases(listOf("txn_reset"))

        SubscriptionManager.resetLocalState()

        assertEquals(5, SubscriptionManager.questionsRemaining.intValue)
        assertFalse(SubscriptionManager.isPremiumUser.value)
        assertFalse(SubscriptionManager.natalChartUnlocked.value)
        assertEquals(0, SubscriptionManager.compatibilityReportsPurchased.intValue)
        assertEquals(0, SubscriptionManager.compatibilityReportsUsed.intValue)
    }

    /**
     * The ledger is namespaced per account and survives sign-out on purpose. It records
     * what has already been paid for; the store replays the whole purchase history on the
     * next sign-in, so clearing it would re-grant everything. Isolation between accounts
     * comes from the namespace, not from deletion.
     */
    @Test
    fun `resetLocalState keeps the purchase transaction ledger`() {
        SubscriptionManager.recordCompatibilityPurchases(listOf("txn_x"))
        SubscriptionManager.resetLocalState()

        assertEquals(0, SubscriptionManager.recordCompatibilityPurchases(listOf("txn_x")))
    }

    /**
     * Regression for the sign-out/sign-in revenue leak.
     *
     * Sign-out used to delete the purchase-transaction ledger while the store kept replaying
     * the full purchase history on the next sign-in, so a user could cycle sign-out → sign-in
     * to restore every spent compatibility report. Each cycle below must now be worth nothing.
     * The client grants no questions for a subscription, so no cycle can mint any either.
     */
    @Test
    fun `signing out and back in grants nothing a second time`() {
        SubscriptionManager.setPremium(true)
        SubscriptionManager.setQuestionsRemaining(50)
        SubscriptionManager.recordCompatibilityPurchases(listOf("txn_paid"))
        assertTrue(SubscriptionManager.consumeCompatibilityReport())

        val walletBefore = SubscriptionManager.questionsRemaining.intValue

        repeat(3) {
            // Sign out, then the store replays the verified purchase history on sign-in.
            SubscriptionManager.resetLocalState()
            SubscriptionManager.reloadAccountLedger()
            SubscriptionManager.activatePremium()
            SubscriptionManager.recordCompatibilityPurchases(listOf("txn_paid"))
            SubscriptionManager.recordPremiumPeriod("2026-08")
        }

        // The balance resets to the free-tier starting balance on sign-out, and no cycle may add
        // anything on top of it.
        assertEquals(5, SubscriptionManager.questionsRemaining.intValue)
        assertEquals(50, walletBefore)

        // One purchase, still one report — and the report spent before signing out stays
        // spent, so the included allowance is not refreshed by cycling either.
        assertEquals(1, SubscriptionManager.compatibilityReportsPurchased.intValue)
        assertEquals(1, SubscriptionManager.compatibilityReportsUsed.intValue)
    }
}
