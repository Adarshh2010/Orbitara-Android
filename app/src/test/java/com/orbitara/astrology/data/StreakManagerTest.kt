package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.MockitoAnnotations
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class StreakManagerTest {

    @Mock
    private lateinit var mockContext: Context

    @Mock
    private lateinit var mockSharedPrefs: SharedPreferences

    @Mock
    private lateinit var mockEditor: SharedPreferences.Editor

    private val prefsStorage = mutableMapOf<String, Any?>()

    @Before
    fun setup() {
        MockitoAnnotations.openMocks(this)
        prefsStorage.clear()

        `when`(mockContext.getSharedPreferences(anyString(), anyInt())).thenReturn(mockSharedPrefs)
        `when`(mockSharedPrefs.edit()).thenReturn(mockEditor)

        `when`(mockEditor.putString(anyString(), anyString())).thenAnswer { invocation ->
            val key = invocation.getArgument<String>(0)
            val value = invocation.getArgument<String>(1)
            prefsStorage[key] = value
            mockEditor
        }
        `when`(mockEditor.putInt(anyString(), anyInt())).thenAnswer { invocation ->
            val key = invocation.getArgument<String>(0)
            val value = invocation.getArgument<Int>(1)
            prefsStorage[key] = value
            mockEditor
        }
        `when`(mockEditor.putStringSet(anyString(), any())).thenAnswer { invocation ->
            val key = invocation.getArgument<String>(0)
            val value = invocation.getArgument<Set<String>>(1)
            prefsStorage[key] = value
            mockEditor
        }
        `when`(mockEditor.remove(anyString())).thenAnswer { invocation ->
            val key = invocation.getArgument<String>(0)
            prefsStorage.remove(key)
            mockEditor
        }
        `when`(mockEditor.apply()).thenAnswer { mockEditor }

        `when`(mockSharedPrefs.getString(anyString(), nullable(String::class.java))).thenAnswer { invocation ->
            val key = invocation.getArgument<String>(0)
            val default = invocation.getArgument<String?>(1)
            prefsStorage[key] as? String ?: default
        }
        `when`(mockSharedPrefs.getInt(anyString(), anyInt())).thenAnswer { invocation ->
            val key = invocation.getArgument<String>(0)
            val default = invocation.getArgument<Int>(1)
            prefsStorage[key] as? Int ?: default
        }
        `when`(mockSharedPrefs.getStringSet(anyString(), nullable(Set::class.java as Class<Set<String>>))).thenAnswer { invocation ->
            val key = invocation.getArgument<String>(0)
            val default = invocation.getArgument<Set<String>?>(1)
            @Suppress("UNCHECKED_CAST")
            prefsStorage[key] as? Set<String> ?: default
        }

        SubscriptionManager.resetLocalState()
        StreakManager.resetForTest(mockSharedPrefs)
    }

    @Test
    fun `overrideStreak sets streak to 40`() {
        StreakManager.overrideStreak(mockContext, 40)
        
        val state = StreakManager.streakState.value
        assertEquals(40, state.currentStreak)
        assertTrue(state.isAppOpenedToday)
    }

    @Test
    fun `break in streak creates recoverable streak of 40`() {
        // Step 1: Override streak to 40
        StreakManager.overrideStreak(mockContext, 40)
        assertEquals(40, StreakManager.streakState.value.currentStreak)

        // Step 2: Set last active date 3 days ago
        val threeDaysAgo = LocalDate.now().minusDays(3).format(DateTimeFormatter.ISO_LOCAL_DATE)
        prefsStorage["last_active_date"] = threeDaysAgo

        // Step 3: Initialize (simulating relaunch)
        StreakManager.initialize(mockContext)

        val state = StreakManager.streakState.value
        assertEquals(1, state.currentStreak)
        assertEquals(40, state.recoverableStreak)
        assertTrue(state.isAppOpenedToday)
    }

    @Test
    fun `restoreStreak fails when insufficient balance for non-premium user`() {
        // Set up broken streak of 40
        StreakManager.overrideStreak(mockContext, 40)
        prefsStorage["last_active_date"] = LocalDate.now().minusDays(3).format(DateTimeFormatter.ISO_LOCAL_DATE)
        StreakManager.initialize(mockContext)

        SubscriptionManager.setPremium(false)
        SubscriptionManager.setQuestionsRemaining(2) // Less than RESTORE_COST (4)

        val restored = StreakManager.restoreStreak(mockContext)
        assertFalse(restored)
        assertEquals(2, SubscriptionManager.questionsRemaining.intValue) // Not debited
        assertEquals(1, StreakManager.streakState.value.currentStreak)
        assertEquals(40, StreakManager.streakState.value.recoverableStreak)
    }

    @Test
    fun `restoreStreak fails closed for non-premium when balance is short`() {
        StreakManager.overrideStreak(mockContext, 40)
        prefsStorage["last_active_date"] = LocalDate.now().minusDays(3).format(DateTimeFormatter.ISO_LOCAL_DATE)
        StreakManager.initialize(mockContext)

        SubscriptionManager.setPremium(false)
        SubscriptionManager.setQuestionsRemaining(0) // Insufficient balance

        val restored = StreakManager.restoreStreak(mockContext)
        assertFalse(restored)
        assertEquals(0, SubscriptionManager.questionsRemaining.intValue)
        assertEquals(1, StreakManager.streakState.value.currentStreak)
        assertEquals(40, StreakManager.streakState.value.recoverableStreak)
    }

    @Test
    fun `restoreStreak is free for premium user`() {
        StreakManager.overrideStreak(mockContext, 40)
        prefsStorage["last_active_date"] = LocalDate.now().minusDays(3).format(DateTimeFormatter.ISO_LOCAL_DATE)
        StreakManager.initialize(mockContext)

        SubscriptionManager.setPremium(true)
        SubscriptionManager.setQuestionsRemaining(0)

        val restored = StreakManager.restoreStreak(mockContext)
        assertTrue(restored)
        assertEquals(0, SubscriptionManager.questionsRemaining.intValue) // Unchanged
        assertEquals(40, StreakManager.streakState.value.currentStreak)
        assertEquals(0, StreakManager.streakState.value.recoverableStreak)
    }

    @Test
    fun `restoreStreak cannot be redeemed twice`() {
        StreakManager.overrideStreak(mockContext, 40)
        prefsStorage["last_active_date"] = LocalDate.now().minusDays(3).format(DateTimeFormatter.ISO_LOCAL_DATE)
        StreakManager.initialize(mockContext)

        SubscriptionManager.setPremium(true)

        val firstRestore = StreakManager.restoreStreak(mockContext)
        assertTrue(firstRestore)

        val secondRestore = StreakManager.restoreStreak(mockContext)
        assertFalse(secondRestore)
    }

    @Test
    fun `later streak milestones unlock content without minting local credits`() {
        val milestone = StreakManager.milestoneFor(100)
        assertNotNull(milestone)
        assertEquals(35, milestone!!.questions)

        SubscriptionManager.setQuestionsRemaining(5)
        StreakManager.overrideStreak(mockContext, 100)

        assertTrue(StreakManager.claimMilestone(mockContext, 100))
        // The 35 questions are granted by the server, which verifies the streak against the
        // days it has recorded, and arrive with the account state it returns. Nothing is
        // credited locally in advance.
        assertEquals(5, SubscriptionManager.questionsRemaining.intValue)
    }

    // ── Streak protection: earned freezes ─────────────────────────────────────
    //
    // What these pin is the difference between *preventing* a break and *selling it back*.
    // Before freezes existed the only protection was restoreStreak, so one missed day cost a
    // long-running user their streak unless they paid — the punishment landing hardest on the
    // most invested users, for reasons they do not control (travel, illness, a flat battery).

    private fun setLastActiveDaysAgo(days: Long) {
        prefsStorage["last_active_date"] =
            LocalDate.now().minusDays(days).format(DateTimeFormatter.ISO_LOCAL_DATE)
    }

    @Test
    fun `a banked freeze absorbs a one day gap and the streak survives`() {
        StreakManager.overrideStreak(mockContext, 40)
        prefsStorage["freezes_available"] = 1
        // Earning is disabled for this test so the assertion isolates spending. Without it
        // the same initialize both spends a freeze and grants one for crossing day 41's
        // seven-day tier, and a net-zero change would hide either bug.
        prefsStorage["last_freeze_grant_at"] = 9999
        setLastActiveDaysAgo(2) // one missed day

        StreakManager.initialize(mockContext)

        val state = StreakManager.streakState.value
        // Today still counts, so 40 becomes 41 — a freeze protects the run, it does not
        // manufacture progress for the day that was skipped.
        assertEquals(41, state.currentStreak)
        assertEquals(0, state.recoverableStreak)
        assertEquals(1, state.freezesJustUsed)
        assertEquals(0, state.freezesAvailable)
    }

    @Test
    fun `two banked freezes absorb a two day gap`() {
        StreakManager.overrideStreak(mockContext, 20)
        prefsStorage["freezes_available"] = 2
        prefsStorage["last_freeze_grant_at"] = 9999 // isolate spending from earning
        setLastActiveDaysAgo(3) // two missed days

        StreakManager.initialize(mockContext)

        val state = StreakManager.streakState.value
        assertEquals(21, state.currentStreak)
        assertEquals(2, state.freezesJustUsed)
        assertEquals(0, state.freezesAvailable)
    }

    @Test
    fun `a new run earns its first freeze on day seven after a break`() {
        StreakManager.overrideStreak(mockContext, 30)
        prefsStorage["freezes_available"] = 0
        prefsStorage["last_freeze_grant_at"] = 28
        setLastActiveDaysAgo(3) // two missed days, nothing banked: the run breaks

        StreakManager.initialize(mockContext)
        assertEquals(1, StreakManager.streakState.value.currentStreak)

        // Six more kept days, then the seventh.
        prefsStorage["current_streak"] = 6
        setLastActiveDaysAgo(1)
        StreakManager.initialize(mockContext)

        val state = StreakManager.streakState.value
        assertEquals(7, state.currentStreak)
        assertEquals(1, state.freezesAvailable)
    }

    /**
     * Partial coverage must not spend anything.
     *
     * Consuming one freeze against a two-day gap would take what the user earned and still
     * break the streak — the worst of both outcomes, and it reads as the app pocketing a
     * reward.
     */
    @Test
    fun `insufficient freezes are not spent and the streak still breaks`() {
        StreakManager.overrideStreak(mockContext, 40)
        prefsStorage["freezes_available"] = 1
        setLastActiveDaysAgo(3) // two missed days, only one freeze

        StreakManager.initialize(mockContext)

        val state = StreakManager.streakState.value
        assertEquals(1, state.currentStreak)
        assertEquals(40, state.recoverableStreak)
        assertEquals(0, state.freezesJustUsed)
        assertEquals(1, state.freezesAvailable) // untouched
    }

    @Test
    fun `with no freezes the original break behaviour is unchanged`() {
        StreakManager.overrideStreak(mockContext, 40)
        setLastActiveDaysAgo(3)

        StreakManager.initialize(mockContext)

        val state = StreakManager.streakState.value
        assertEquals(1, state.currentStreak)
        assertEquals(40, state.recoverableStreak)
        assertEquals(0, state.freezesJustUsed)
    }

    @Test
    fun `a freeze is earned every seven days and granting is idempotent`() {
        // Day 6 to day 7 crosses the first tier.
        StreakManager.overrideStreak(mockContext, 6)
        setLastActiveDaysAgo(1)
        StreakManager.initialize(mockContext)

        assertEquals(7, StreakManager.streakState.value.currentStreak)
        assertEquals(1, StreakManager.streakState.value.freezesAvailable)

        // initialize runs on every onResume; re-running the same day must not grant again.
        StreakManager.initialize(mockContext)
        assertEquals(1, StreakManager.streakState.value.freezesAvailable)
    }

    @Test
    fun `freezes are capped`() {
        prefsStorage["freezes_available"] = StreakManager.MAX_FREEZES
        prefsStorage["last_freeze_grant_at"] = 7
        StreakManager.overrideStreak(mockContext, 13)
        setLastActiveDaysAgo(1)

        StreakManager.initialize(mockContext)

        assertEquals(StreakManager.MAX_FREEZES, StreakManager.streakState.value.freezesAvailable)
    }

    // ── Streak protection: vacation mode ──────────────────────────────────────

    @Test
    fun `a vacation hold covers missed days without spending freezes`() {
        StreakManager.overrideStreak(mockContext, 30)
        prefsStorage["freezes_available"] = 2
        prefsStorage["last_freeze_grant_at"] = 9999 // isolate: assert nothing is spent
        // Hold set 5 days ago running 6 days, so the gap below falls inside it.
        StreakManager.startVacation(mockContext, days = 6, from = LocalDate.now().minusDays(5))
        setLastActiveDaysAgo(4) // three missed days, all inside the hold

        StreakManager.initialize(mockContext)

        val state = StreakManager.streakState.value
        assertEquals(31, state.currentStreak)
        assertEquals(0, state.recoverableStreak)
        // The user already had permission; taking an earned freeze too would charge twice
        // for the same absence.
        assertEquals(0, state.freezesJustUsed)
        assertEquals(2, state.freezesAvailable)
    }

    @Test
    fun `an expired vacation hold does not protect and is cleared`() {
        StreakManager.overrideStreak(mockContext, 30)
        StreakManager.startVacation(mockContext, days = 1, from = LocalDate.now().minusDays(10))
        setLastActiveDaysAgo(3)

        StreakManager.initialize(mockContext)

        val state = StreakManager.streakState.value
        assertEquals(1, state.currentStreak)
        assertEquals(30, state.recoverableStreak)
        assertNull(state.vacationUntil)
    }

    @Test
    fun `vacation length is bounded`() {
        assertNull(StreakManager.startVacation(mockContext, days = 0))
        assertNull(StreakManager.startVacation(mockContext, days = -1))
        assertNull(StreakManager.startVacation(mockContext, days = StreakManager.MAX_VACATION_DAYS + 1))
        assertNotNull(StreakManager.startVacation(mockContext, days = StreakManager.MAX_VACATION_DAYS))
    }

    @Test
    fun `startVacation returns the inclusive last protected day`() {
        val from = LocalDate.now()
        val until = StreakManager.startVacation(mockContext, days = 3, from = from)
        assertEquals(from.plusDays(2), until)
    }

    @Test
    fun `endVacation clears the hold`() {
        StreakManager.startVacation(mockContext, days = 5)
        assertNotNull(StreakManager.vacationUntil(mockContext))
        StreakManager.endVacation(mockContext)
        assertNull(StreakManager.vacationUntil(mockContext))
    }
}
