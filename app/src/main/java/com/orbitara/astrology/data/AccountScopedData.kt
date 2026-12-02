package com.orbitara.astrology.data

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf

/**
 * Everything on this device that belongs to one signed-in person, wiped together.
 *
 * Sign-out used to clear the profile, streak, journal, chart cache and wallet, and leave
 * the rest: saved compatibility reports (a partner's name and birthday), "your person",
 * the questions the notification loop remembers, and today's planned notifications — which
 * quote those questions. On a shared or handed-down phone the next account inherited all
 * of it. And because sign-out does not end the process, in-memory holders that had already
 * loaded (the Ask history, "your person") kept showing the previous account's data until
 * the app was killed.
 *
 * Two parts, both called from [UserManager.clear]:
 *  - every per-person preference file is deleted, and posted notifications and alarms
 *    are cancelled;
 *  - [epoch] is bumped, and anything holding per-person data in memory compares the
 *    epoch it loaded under before trusting what it has.
 *
 * Adding a new per-person store means adding its file name here. Device-level settings
 * (theme, notification preferences, remote config) are deliberately kept.
 */
object AccountScopedData {

    /** Increments on every sign-out and account deletion. */
    val epoch = mutableIntStateOf(0)

    private val PER_PERSON_PREFS = listOf(
        "orbitara_compat_reports",
        "orbitara_compat_unlocks",
        ProfileReadingShortcut.PREFS,
        "orbitara_partner_prefs",
        "orbitara_notif_signals",
        "orbitara_daily_loop",
        "orbitara_frequency_prefs",
        "orbitara_daily_tarot",
        "tarot_prefs",
        "orbitara_ask_stats",
        "orbitara_ask_prompts",
        "orbitara_purchases_prefs",
        "orbitara_review_prefs",
        "share_prompt_policy",
        ReadingRecord.PREFS,
        LibraryProgress.PREFS,
        MomentStore.PREFS,
        ExploreNews.PREFS,
        AskedQuestions.PREFS,
        "ask_suggestion_memory",
    )

    fun wipe(context: Context) {
        askSession.clear()
        DeepLinkRouter.clearPendingNavigation()
        val app = context.applicationContext
        runCatching { com.orbitara.astrology.data.partner.YourPerson.signOut(app) }
        // Alarms and visible notifications first: they reference data about to disappear.
        runCatching { com.orbitara.astrology.notifications.DailyLoop.cancelAll(app) }
        PER_PERSON_PREFS.forEach { name ->
            runCatching { app.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit() }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                runCatching { app.deleteSharedPreferences(name) }
            }
        }
        AskedQuestions.clear()
        epoch.intValue += 1
        runCatching { com.orbitara.astrology.data.reports.ReportWriting.clear(app) }
        runCatching { com.orbitara.astrology.data.reports.ReportArchive.clear(app) }
    }
}
