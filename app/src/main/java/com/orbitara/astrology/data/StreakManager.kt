package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

data class StreakData(
    val currentStreak: Int = 1,
    val longestStreak: Int = 1,
    val unlockedMilestones: Set<Int> = emptySet(),
    val isAppOpenedToday: Boolean = false,
    /**
     * The streak that was lost to a missed day and can still be bought back today.
     * 0 when there is nothing to recover. See [restoreStreak].
     */
    val recoverableStreak: Int = 0,
    /** Days of the current calendar month the app was opened, for the month grid. */
    val monthActiveDays: Set<Int> = emptySet(),
    /**
     * Earned streak freezes in hand. Spent automatically to absorb a missed day.
     *
     * The counterpart to [recoverableStreak], and the reason it should fire less often:
     * a freeze prevents the break, whereas recovery sells the loss back afterwards.
     */
    val freezesAvailable: Int = 0,
    /** Freezes spent by the most recent gap, for the "we covered you" message. */
    val freezesJustUsed: Int = 0,
    /** Inclusive last day of an active vacation hold, or null when not on one. */
    val vacationUntil: LocalDate? = null,
) {
    val isOnVacation: Boolean
        get() = vacationUntil != null && !LocalDate.now().isAfter(vacationUntil)
}

/**
 * A streak reward. [credits] is what the wallet actually receives when claimed; [perk]
 * describes a non-credit reward for milestones that unlock a feature instead.
 */
data class StreakMilestone(
    val day: Int,
    val title: String,
    val questions: Int,
    val perk: String? = null
) {
    /** The text shown on the roadmap card. Derived, so it can never contradict [questions]. */
    val rewardLabel: String
        get() = perk ?: if (questions > 0) {
            if (questions <= 1) "+1 Question" else "+$questions Questions"
        } else "Milestone reached"
}

object StreakManager {
    private const val PREFS_NAME = "cosmic_streak_prefs"
    private const val KEY_LAST_ACTIVE_DATE = "last_active_date"
    private const val KEY_CURRENT_STREAK = "current_streak"
    private const val KEY_LONGEST_STREAK = "longest_streak"
    private const val KEY_UNLOCKED_MILESTONES = "unlocked_milestones"
    private const val KEY_RECOVERABLE_STREAK = "recoverable_streak"
    private const val KEY_RECOVERY_DEADLINE = "recovery_deadline"
    private const val KEY_MONTH_KEY = "month_key"
    private const val KEY_MONTH_DAYS = "month_days"
    private const val KEY_FREEZES = "freezes_available"

    private val streakScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * One line saying what happened to the last milestone claim, for the roadmap to show.
     * Without it a refused or failed claim simply re-closed the box, which read as a bug.
     */
    val claimNotice = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    /**
     * The streak length at which a freeze was last granted.
     *
     * Stored rather than derived so granting is idempotent. `currentStreak % 7 == 0` alone
     * would grant again on every `initialize` during the same day-7, and `initialize` runs
     * on every `onResume`.
     */
    private const val KEY_LAST_FREEZE_GRANT_AT = "last_freeze_grant_at"
    private const val KEY_VACATION_UNTIL = "vacation_until"
    /** The local date of the last check-in the server acknowledged. */
    private const val KEY_LAST_SERVER_CHECKIN = "last_server_checkin"

    /** Credit cost to buy back a lost streak. Premium restores for free. */
    const val RESTORE_COST = 4

    /** Streaks shorter than this are not worth a recovery prompt. */
    private const val MIN_RECOVERABLE = 3

    // ── Streak protection ─────────────────────────────────────────────────────
    //
    // Why this exists at all.
    //
    // Before it, the only protection was [restoreStreak]: after a break, pay 120 credits
    // (or subscribe) to buy the streak back. So the mechanic was pure loss aversion with no
    // safety valve — miss one day for any ordinary reason and a 60-day run is gone unless
    // you pay. That converts a few people and churns the rest, because the punishment lands
    // on exactly the users who had invested the most, and it lands for reasons they do not
    // control: travel, illness, a dead battery, a flight.
    //
    // The "Premium streak shield" card on the roadmap screen made this worse by naming a
    // shield that did not shield anything — it only described the paid buy-back.
    //
    // Freezes are earned, not bought, deliberately. A purchasable freeze is a different
    // product (it prices the anxiety); an earned one rewards the habit and removes the
    // unfair-loss case without weakening the streak, because you still cannot skip more days
    // than you have banked.

    /** Freezes are granted one per this many consecutive days kept. */
    private const val FREEZE_EARNED_EVERY = 7

    /**
     * Ceiling on banked freezes.
     *
     * Uncapped, a long-running user accumulates enough to make the streak meaningless — at
     * day 200 they could skip a month. Three is enough to absorb a holiday or an illness
     * and not enough to stop the streak meaning daily.
     */
    const val MAX_FREEZES = 3

    /**
     * Longest vacation hold that can be set at once, in days.
     *
     * Bounded because an open-ended hold is indistinguishable from switching the streak off,
     * and a user who sets one and forgets is no longer forming the habit the streak exists
     * to build.
     */
    const val MAX_VACATION_DAYS = 30L

    private val _streakState = MutableStateFlow(StreakData())
    val streakState: StateFlow<StreakData> = _streakState.asStateFlow()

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
                context.getSharedPreferences("${PREFS_NAME}_fallback", Context.MODE_PRIVATE)
            }
        }
    }

    fun initialize(context: Context) {
        val prefs = getPrefs(context)
        val lastActiveStr = runCatching { prefs.getString(KEY_LAST_ACTIVE_DATE, null) }.getOrNull()
        var currentStreak = runCatching { prefs.getInt(KEY_CURRENT_STREAK, 0) }.getOrDefault(0)
        var longestStreak = runCatching { prefs.getInt(KEY_LONGEST_STREAK, 0) }.getOrDefault(0)
        val unlocked = runCatching {
            prefs.getStringSet(KEY_UNLOCKED_MILESTONES, emptySet())?.mapNotNull { it.toIntOrNull() }?.toSet()
        }.getOrNull() ?: emptySet()

        val today = LocalDate.now()
        var isAppOpenedToday = false
        /** Set only on the open that actually spent them, so the UI can say so once. */
        var freezesUsedThisOpen = 0

        if (lastActiveStr != null) {
            try {
                val lastActive = LocalDate.parse(lastActiveStr, DateTimeFormatter.ISO_LOCAL_DATE)
                val daysBetween = ChronoUnit.DAYS.between(lastActive, today)

                if (daysBetween == 1L) {
                    // Logged in exactly yesterday, increment!
                    currentStreak += 1
                    if (currentStreak > longestStreak) longestStreak = currentStreak
                    prefs.edit()
                        .putString(KEY_LAST_ACTIVE_DATE, today.format(DateTimeFormatter.ISO_LOCAL_DATE))
                        .putInt(KEY_CURRENT_STREAK, currentStreak)
                        .putInt(KEY_LONGEST_STREAK, longestStreak)
                        .apply()
                    isAppOpenedToday = true
                    // Fires exactly once per kept day, on the increment itself.
                    //
                    // streak_milestone only fires on days 3/7/15/30/50+ and only when the user
                    // taps Claim, so the day-level retention curve — where nearly every user
                    // actually sits — was unmeasurable. This is the event that gives it shape.
                    AnalyticsManager.logStreakContinued(currentStreak)
                } else if (daysBetween == 0L) {
                    // Already logged in today
                    isAppOpenedToday = true
                } else if (daysBetween > 1L) {
                    // A gap. Before treating it as a break, see whether it was covered.
                    //
                    // Order matters: vacation is checked first because it is an explicit
                    // instruction from the user, and spending a banked freeze on a day they
                    // already told us to ignore would be taking something they earned to pay
                    // for permission they had already been given.
                    val missedDays = daysBetween - 1L
                    val vacationCovered = missedDaysCoveredByVacation(prefs, lastActive, today)
                    val uncovered = (missedDays - vacationCovered).coerceAtLeast(0L)

                    val banked = prefs.getInt(KEY_FREEZES, 0)
                    // Only whole coverage counts. Spending two freezes against a three-day
                    // gap would consume what the user earned and still break the streak,
                    // which is the worst of both outcomes.
                    val freezesToSpend = if (uncovered in 1..banked.toLong()) uncovered.toInt() else 0
                    val fullyCovered = uncovered == 0L || freezesToSpend > 0

                    if (fullyCovered) {
                        // The streak survives and today still counts, so it advances by one
                        // for today only — not by the days that were absorbed. A freeze
                        // protects a streak; it does not manufacture progress.
                        currentStreak += 1
                        if (currentStreak > longestStreak) longestStreak = currentStreak
                        freezesUsedThisOpen = freezesToSpend

                        val edit = prefs.edit()
                            .putString(KEY_LAST_ACTIVE_DATE, today.format(DateTimeFormatter.ISO_LOCAL_DATE))
                            .putInt(KEY_CURRENT_STREAK, currentStreak)
                            .putInt(KEY_LONGEST_STREAK, longestStreak)
                        if (freezesToSpend > 0) {
                            edit.putInt(KEY_FREEZES, banked - freezesToSpend)
                        }
                        edit.apply()
                        isAppOpenedToday = true

                        if (freezesToSpend > 0) {
                            AnalyticsManager.logStreakFreezeUsed(
                                daysCovered = freezesToSpend,
                                streakProtected = currentStreak,
                            )
                        }
                        AnalyticsManager.logStreakContinued(currentStreak)
                    } else {
                        // Genuinely broken. Remember what was lost so it can be bought back
                        // today only — a permanent offer would make the streak meaningless.
                        val lost = currentStreak
                        // The churn signal: how long people last before a gap, and how much
                        // was at stake when they lapsed. Recorded before the reset overwrites it.
                        AnalyticsManager.logStreakBroken(lost)
                        currentStreak = 1
                        val edit = prefs.edit()
                            .putString(KEY_LAST_ACTIVE_DATE, today.format(DateTimeFormatter.ISO_LOCAL_DATE))
                            .putInt(KEY_CURRENT_STREAK, currentStreak)
                            // The new run earns its own freezes from day 7. Keeping the old
                            // run's mark held them back until the new run passed the old one.
                            .putInt(KEY_LAST_FREEZE_GRANT_AT, 0)
                        if (lost >= MIN_RECOVERABLE) {
                            edit.putInt(KEY_RECOVERABLE_STREAK, lost)
                                .putString(KEY_RECOVERY_DEADLINE, today.format(DateTimeFormatter.ISO_LOCAL_DATE))
                        }
                        edit.apply()
                        isAppOpenedToday = true
                    }
                }
            } catch (e: Exception) {
                // Parse error, reset
                currentStreak = 1
                prefs.edit()
                    .putString(KEY_LAST_ACTIVE_DATE, today.format(DateTimeFormatter.ISO_LOCAL_DATE))
                    .putInt(KEY_CURRENT_STREAK, currentStreak)
                    .apply()
                isAppOpenedToday = true
            }
        } else {
            // First time ever opening
            currentStreak = 1
            if (longestStreak == 0) longestStreak = 1
            prefs.edit()
                .putString(KEY_LAST_ACTIVE_DATE, today.format(DateTimeFormatter.ISO_LOCAL_DATE))
                .putInt(KEY_CURRENT_STREAK, currentStreak)
                .putInt(KEY_LONGEST_STREAK, longestStreak)
                .apply()
            isAppOpenedToday = true
        }

        // The recovery offer is valid only on the day the break was noticed.
        val deadline = prefs.getString(KEY_RECOVERY_DEADLINE, null)
        val recoverable = if (deadline == today.format(DateTimeFormatter.ISO_LOCAL_DATE)) {
            prefs.getInt(KEY_RECOVERABLE_STREAK, 0)
        } else {
            if (deadline != null) {
                prefs.edit().remove(KEY_RECOVERY_DEADLINE).remove(KEY_RECOVERABLE_STREAK).apply()
            }
            0
        }

        val monthDays = recordMonthActivity(prefs, today, currentStreak)

        // One call site for granting, after every branch that could have advanced the
        // streak. Idempotent, so running it on each initialize (i.e. each onResume) is safe.
        val freezes = grantFreezesIfEarned(prefs, currentStreak)

        // A hold that has run out is cleared here rather than left to expire lazily, so the
        // roadmap screen never shows "on vacation" for a date already past.
        val vacationUntil = try {
            prefs.getString(KEY_VACATION_UNTIL, null)
                ?.let { LocalDate.parse(it, DateTimeFormatter.ISO_LOCAL_DATE) }
                ?.takeIf { !today.isAfter(it) }
                ?: run {
                    if (prefs.getString(KEY_VACATION_UNTIL, null) != null) {
                        prefs.edit().remove(KEY_VACATION_UNTIL).apply()
                    }
                    null
                }
        } catch (e: Exception) {
            null
        }

        _streakState.value = StreakData(
            currentStreak = currentStreak,
            longestStreak = longestStreak,
            unlockedMilestones = unlocked,
            isAppOpenedToday = isAppOpenedToday,
            recoverableStreak = recoverable,
            monthActiveDays = monthDays,
            freezesAvailable = freezes,
            freezesJustUsed = freezesUsedThisOpen,
            vacationUntil = vacationUntil,
        )

        reportCheckInIfDue(prefs, today, currentStreak)
    }

    /**
     * Tells the server about today's open, once per local day.
     *
     * The server counts distinct days of use on its own clock and pays milestones against
     * that count, because a streak number reported by the device can be anything. The
     * acknowledged date is stored only after the server confirms, so an offline open is
     * reported on the next launch that has a connection.
     */
    private fun reportCheckInIfDue(prefs: SharedPreferences, today: LocalDate, currentStreak: Int) {
        val todayId = today.format(DateTimeFormatter.ISO_LOCAL_DATE)
        if (prefs.getString(KEY_LAST_SERVER_CHECKIN, null) == todayId) return
        streakScope.launch {
            val activeDays = runCatching { BackendApiClient.streakCheckIn(currentStreak) }.getOrNull()
            if (activeDays != null) {
                prefs.edit().putString(KEY_LAST_SERVER_CHECKIN, todayId).apply()
            }
        }
    }

    /**
     * How many of the missed days between [lastActive] and [today] fell inside a vacation.
     *
     * Counts the days strictly between the two, which are the ones that would otherwise
     * break the streak — [lastActive] was kept and [today] is being kept now.
     *
     * There is no vacation *start* stored, only an end. A hold is always taken from the day
     * it is set, so any missed day at or before [vacationUntil] is covered; storing a start
     * as well would add a second field that could disagree with the first and buy nothing.
     */
    private fun missedDaysCoveredByVacation(
        prefs: SharedPreferences,
        lastActive: LocalDate,
        today: LocalDate,
    ): Long {
        val untilStr = prefs.getString(KEY_VACATION_UNTIL, null) ?: return 0L
        val until = try {
            LocalDate.parse(untilStr, DateTimeFormatter.ISO_LOCAL_DATE)
        } catch (e: Exception) {
            // An unparseable hold is removed rather than guessed at, so it cannot sit there
            // silently failing to protect anything.
            prefs.edit().remove(KEY_VACATION_UNTIL).apply()
            return 0L
        }

        var covered = 0L
        var day = lastActive.plusDays(1)
        while (day.isBefore(today)) {
            if (!day.isAfter(until)) covered++
            day = day.plusDays(1)
        }
        return covered
    }

    /**
     * Grants a freeze each time the streak passes another [FREEZE_EARNED_EVERY] days.
     *
     * Idempotent by comparing against the streak length at the last grant, because
     * `initialize` runs on every `onResume` and a `% 7 == 0` test alone would hand out a
     * freeze every time the app was foregrounded on day 7.
     *
     * Awards at most one per call even after a long jump (a restored streak, or the admin
     * override): banking several at once from a single event would undercut the cap.
     */
    private fun grantFreezesIfEarned(prefs: SharedPreferences, currentStreak: Int): Int {
        val banked = prefs.getInt(KEY_FREEZES, 0)
        if (banked >= MAX_FREEZES) return banked

        val lastGrantAt = prefs.getInt(KEY_LAST_FREEZE_GRANT_AT, 0)
        val earnedTier = currentStreak / FREEZE_EARNED_EVERY
        val grantedTier = lastGrantAt / FREEZE_EARNED_EVERY
        if (earnedTier <= grantedTier) return banked

        val updated = (banked + 1).coerceAtMost(MAX_FREEZES)
        prefs.edit()
            .putInt(KEY_FREEZES, updated)
            .putInt(KEY_LAST_FREEZE_GRANT_AT, currentStreak)
            .apply()
        AnalyticsManager.logStreakFreezeEarned(currentStreak, updated)
        return updated
    }

    /** The active vacation hold's last day, or null. */
    fun vacationUntil(context: Context): LocalDate? {
        val raw = getPrefs(context).getString(KEY_VACATION_UNTIL, null) ?: return null
        return try {
            LocalDate.parse(raw, DateTimeFormatter.ISO_LOCAL_DATE)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Hold the streak through [days] of absence, starting today.
     *
     * Deliberately free and unlimited in count. A paid pause monetises anxiety about a
     * number the app invented, and a user who cannot pause is a user who abandons the
     * streak the first time life makes it impossible — taking the daily open with it.
     *
     * @return the last protected day, or null when [days] is not in 1..[MAX_VACATION_DAYS].
     */
    fun startVacation(context: Context, days: Long, from: LocalDate = LocalDate.now()): LocalDate? {
        if (days < 1 || days > MAX_VACATION_DAYS) return null
        val until = from.plusDays(days - 1)
        getPrefs(context).edit()
            .putString(KEY_VACATION_UNTIL, until.format(DateTimeFormatter.ISO_LOCAL_DATE))
            .apply()
        _streakState.value = _streakState.value.copy(vacationUntil = until)
        AnalyticsManager.logStreakVacationSet(days.toInt(), _streakState.value.currentStreak)
        return until
    }

    /** Ends an active hold early. Days already protected stay protected. */
    fun endVacation(context: Context) {
        getPrefs(context).edit().remove(KEY_VACATION_UNTIL).apply()
        _streakState.value = _streakState.value.copy(vacationUntil = null)
    }

    /**
     * Adds today to the set of active days for the current month and returns it.
     * The stored set is scoped by "YYYY-MM", so rolling into a new month starts a
     * fresh grid instead of mixing day numbers across months.
     */
    private fun recordMonthActivity(prefs: SharedPreferences, today: LocalDate, currentStreak: Int = 1): Set<Int> {
        val monthKey = "${today.year}-${today.monthValue}"
        val storedKey = prefs.getString(KEY_MONTH_KEY, null)
        val existing = if (storedKey == monthKey) {
            prefs.getStringSet(KEY_MONTH_DAYS, emptySet())?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()
        } else {
            emptySet()
        }
        val streakLeadIn = (0 until currentStreak.coerceAtLeast(1).coerceAtMost(today.dayOfMonth))
            .map { today.dayOfMonth - it }
            .toSet()
        val updated = existing + streakLeadIn + today.dayOfMonth
        if (updated != existing || storedKey != monthKey) {
            prefs.edit()
                .putString(KEY_MONTH_KEY, monthKey)
                .putStringSet(KEY_MONTH_DAYS, updated.map { it.toString() }.toSet())
                .apply()
        }
        return updated
    }

    /**
     * Buy back the streak lost to a missed day.
     *
     * Free for premium subscribers; otherwise costs [RESTORE_COST] credits and fails
     * (returning false, wallet untouched) when the balance is short. The offer is
     * consumed either way on success, so a single break cannot be restored twice.
     */
    fun restoreStreak(context: Context): Boolean {
        val recoverable = _streakState.value.recoverableStreak
        if (recoverable <= 0) return false

        val wasFree = SubscriptionManager.isPremiumUser.value
        if (!wasFree) {
            if (SubscriptionManager.questionsRemaining.intValue < RESTORE_COST) return false
            SubscriptionManager.setQuestionsRemaining(
                SubscriptionManager.questionsRemaining.intValue - RESTORE_COST
            )
        }

        val prefs = getPrefs(context)
        val longest = maxOf(_streakState.value.longestStreak, recoverable)
        prefs.edit()
            .putInt(KEY_CURRENT_STREAK, recoverable)
            .putInt(KEY_LONGEST_STREAK, longest)
            .remove(KEY_RECOVERABLE_STREAK)
            .remove(KEY_RECOVERY_DEADLINE)
            .apply()

        _streakState.value = _streakState.value.copy(
            currentStreak = recoverable,
            longestStreak = longest,
            recoverableStreak = 0,
        )

        AnalyticsManager.logStreakRestored(restoredDays = recoverable, wasFree = wasFree)

        // Spend credits server-side so the deduction is authoritative.
        streakScope.launch {
            try {
                BackendApiClient.restoreStreak(recoverable)
            } catch (_: Exception) {
                // If the server call fails, the local state is already updated.
                // The next account-state sync will reconcile.
            }
        }
        return true
    }

    /**
     * The reward schedule — the only place streak rewards are defined.
     *
     * Both the roadmap UI and the granting path read this list, so what the user is
     * promised and what the wallet receives are the same number by construction.
     * Previously there were two tables that disagreed: the roadmap advertised
     * 3→50 / 15→150 / 100→+500 while StreakManager silently auto-granted 7→10 /
     * 30→50 / 100→200. The auto-grant also marked those milestones unlocked, which
     * removed the Claim button, so users never saw the reward they were shown.
     *
     * Milestones past day 30 are generated so progress never runs out; the list
     * extends to comfortably beyond [currentStreak].
     */
    /**
     * The reward schedule, weighted towards readings rather than currency.
     *
     * ## What changed and why
     *
     * The first four milestones used to be 3 → 50 credits, 7 → Weekly Forecast, 15 → 150 credits,
     * 30 → secret revelation, and everything past 50 was credits only, forever. Two thirds of the
     * schedule was therefore a payout, and a retention loop whose rewards are currency teaches
     * exactly one lesson: opening the app is a way to earn spending money. That is a slot machine
     * with a horoscope attached, and it competes with the subscription rather than supporting it —
     * every 500 credits granted for showing up is roughly sixteen questions the user no longer
     * needs to buy or subscribe for.
     *
     * The early milestones are now *readings*: a card pull, the weekly forecast, a deep reading, a
     * personal year report. Each is something the product already generates, each is worth more to
     * the user than the credits it replaces, and none of them is fungible — you cannot bank a
     * reading and spend it on something else, so it stays connected to the habit that earned it.
     *
     * Credits are kept, deliberately, at the milestones far enough out that reaching them is a
     * genuine investment (day 50 onward, and the 100-day centuries). At that distance a payout
     * reads as recognition rather than as a wage.
     *
     * ## What a perk has to be
     *
     * Only things the app can actually deliver. `perk` is a display string and nothing enforces
     * that it corresponds to a real feature, so every entry below names something that exists:
     * the daily card (DailyCardPull), the weekly forecast (WeeklyForecastGraph), the deep-analysis
     * reading tier (SubscriptionManager.isDeepAnalysisActive), and the hidden-mystery reading
     * (PreGeneratedContent.hiddenMystery, surfaced by StreakRoadmapScreen). Inventing a perk here
     * would be a promise the roadmap makes and the app cannot keep.
     *
     * Day 30 is the one milestone that pays a purchasable product: a full compatibility report,
     * the $9.99 SKU, granted outright. It replaces the 300 credits that used to sit there rather
     * than being added to them — paying both would make the milestone worth more than the thing
     * it substitutes for, and the report is one of only two ways to obtain one (the other being
     * to buy it). Thirty consecutive days is a scarce enough thing to spend that this reads as
     * earning the report rather than being given it.
     *
     * The grant is enforced server-side in `src/streakMilestones.js`; the entry here is the
     * roadmap's advertisement of it, and `claimMilestone` is what redeems it.
     */
    fun milestonesFor(currentStreak: Int): List<StreakMilestone> {
        val list = mutableListOf(
            StreakMilestone(3, "First spark", questions = 1),
            StreakMilestone(7, "One full week", questions = 3),
            StreakMilestone(14, "Two weeks strong", questions = 5),
            StreakMilestone(
                day = 30,
                title = "A whole month",
                questions = 0,
                perk = "A free compatibility report"
            )
        )

        var nextDay = 50
        val targetDayLimit = maxOf(currentStreak + 20, 50)
        while (nextDay <= targetDayLimit) {
            val title = when (nextDay) {
                50 -> "Fifty days"
                75 -> "Seventy-five days"
                100 -> "One hundred days"
                else -> "Still going"
            }
            val rewardQuestions = when (nextDay) {
                50 -> 15
                75 -> 25
                100 -> 35
                else -> if (nextDay % 100 == 0) 35 else 8
            }
            list.add(
                StreakMilestone(
                    day = nextDay,
                    title = title,
                    questions = rewardQuestions
                )
            )
            nextDay += if (nextDay < 100) 25 else 50
        }
        if (targetDayLimit >= 365) list.add(StreakMilestone(365, "A full year", questions = 100))
        return list.sortedBy { it.day }
    }

    /** Look up a single milestone by day, using the same table the roadmap renders. */
    fun milestoneFor(day: Int): StreakMilestone? =
        milestonesFor(maxOf(day, _streakState.value.currentStreak)).firstOrNull { it.day == day }

    /**
     * Claim a milestone reward.
     *
     * Idempotent: the unlocked set is the guard, so a milestone can only ever pay out once.
     *
     * @return true if successfully claimed now, false if already claimed.
     */
    fun claimMilestone(context: Context, day: Int, onGranted: (() -> Unit)? = null): Boolean {
        val prefs = getPrefs(context)
        val currentUnlocked = _streakState.value.unlockedMilestones.toMutableSet()
        if (!currentUnlocked.add(day)) return false

        val milestone = milestoneFor(day)

        prefs.edit()
            .putStringSet(KEY_UNLOCKED_MILESTONES, currentUnlocked.map { it.toString() }.toSet())
            .apply()
        _streakState.value = _streakState.value.copy(unlockedMilestones = currentUnlocked)
        AnalyticsManager.logStreakMilestone(day)

        // The reward is whatever the server confirms. It used to be added to the local
        // wallet here before the server had agreed, and the server used to agree to any
        // day it was told; both halves of that are gone. On a refusal or a failure the
        // milestone is re-opened so the Claim button comes back.
        if (milestone != null) {
            val streakNow = _streakState.value.currentStreak
            streakScope.launch {
                val outcome = runCatching {
                    BackendApiClient.claimStreakMilestone(day, streakNow)
                }.getOrDefault(BackendApiClient.StreakClaimOutcome.FAILED)
                claimNotice.value = when (outcome) {
                    BackendApiClient.StreakClaimOutcome.GRANTED -> "Opened: ${milestone.rewardLabel}"
                    BackendApiClient.StreakClaimOutcome.ALREADY_CLAIMED ->
                        "Already opened on this account. Each reward opens once."
                    BackendApiClient.StreakClaimOutcome.NOT_REACHED ->
                        "Almost. This one opens once day $day is on record. Keep your streak going."
                    BackendApiClient.StreakClaimOutcome.FAILED ->
                        "Couldn't reach Orbitara. Check your connection and tap again."
                }
                if (outcome == BackendApiClient.StreakClaimOutcome.GRANTED ||
                    outcome == BackendApiClient.StreakClaimOutcome.ALREADY_CLAIMED
                ) {
                    onGranted?.let { kotlinx.coroutines.withContext(Dispatchers.Main) { it() } }
                } else {
                    reopenMilestone(prefs, day)
                }
            }
        }
        return true
    }

    private fun reopenMilestone(prefs: SharedPreferences, day: Int) {
        val reopened = _streakState.value.unlockedMilestones - day
        prefs.edit()
            .putStringSet(KEY_UNLOCKED_MILESTONES, reopened.map { it.toString() }.toSet())
            .apply()
        _streakState.value = _streakState.value.copy(unlockedMilestones = reopened)
    }

    /**
     * Mark milestones as already claimed **without** paying out.
     *
     * Used by cloud restore: the restored wallet balance already contains those credits,
     * so running them back through [claimMilestone] would pay a second time. Restoring
     * the unlocked set separately keeps the Claim buttons correctly hidden.
     */
    fun markMilestonesUnlocked(context: Context, days: Collection<Int>) {
        if (days.isEmpty()) return
        val prefs = getPrefs(context)
        val merged = _streakState.value.unlockedMilestones + days
        prefs.edit()
            .putStringSet(KEY_UNLOCKED_MILESTONES, merged.map { it.toString() }.toSet())
            .apply()
        _streakState.value = _streakState.value.copy(unlockedMilestones = merged)
    }

    /**
     * Read the stored streak without touching it.
     *
     * [initialize] increments, resets, and writes back, so it is not safe to call from a
     * background receiver — doing so would mark the day active and hand the user a streak
     * they never earned by opening the app. This is the read-only counterpart: it answers
     * "what is the streak, and has it been kept today" and writes nothing.
     *
     * @return current streak and whether today is already logged, straight off disk.
     */
    fun peekStreak(context: Context): StreakData {
        val prefs = getPrefs(context)
        val currentStreak = prefs.getInt(KEY_CURRENT_STREAK, 0)
        val longestStreak = prefs.getInt(KEY_LONGEST_STREAK, 0)
        val lastActiveStr = prefs.getString(KEY_LAST_ACTIVE_DATE, null)

        val openedToday = lastActiveStr != null && try {
            LocalDate.parse(lastActiveStr, DateTimeFormatter.ISO_LOCAL_DATE) == LocalDate.now()
        } catch (e: Exception) {
            false
        }

        return StreakData(
            currentStreak = currentStreak,
            longestStreak = longestStreak,
            unlockedMilestones = prefs.getStringSet(KEY_UNLOCKED_MILESTONES, emptySet())
                ?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet(),
            isAppOpenedToday = openedToday
        )
    }

    fun overrideStreak(context: Context, newStreak: Int) {
        val prefs = getPrefs(context)
        val today = LocalDate.now()
        val monthDays = recordMonthActivity(prefs, today, newStreak)
        
        prefs.edit()
            .putString(KEY_LAST_ACTIVE_DATE, today.format(DateTimeFormatter.ISO_LOCAL_DATE))
            .putInt(KEY_CURRENT_STREAK, newStreak)
            .apply()
            
        _streakState.value = _streakState.value.copy(
            currentStreak = newStreak,
            monthActiveDays = monthDays,
            isAppOpenedToday = true
        )
    }

    /**
     * Test seam only. Injects a prefs instance and clears in-memory state so each test
     * starts from zero — the cached prefs are process-wide and would otherwise leak
     * between tests. Not for production call sites.
     */
    @androidx.annotation.VisibleForTesting
    fun resetForTest(prefs: SharedPreferences? = null) {
        cachedPrefs = prefs
        _streakState.value = StreakData()
    }

    fun clear(context: Context) {
        getPrefs(context).edit().clear().apply()
        _streakState.value = StreakData()
    }
}
