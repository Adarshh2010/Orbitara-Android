package com.orbitara.astrology.ui.home.today

import android.content.Context
import kotlin.random.Random

/**
 * The reminder and sharing invitations shown from Today. Never more than one sheet a day.
 *
 * Notifications first: while they are off, that is the only sheet, from the second open, but
 * asked at most three times and three days apart; a reader who said no three times has
 * answered. The sharing invitation can appear from the eighth open and respects the saved rest
 * period. Purchases have their own entry points inside Ask, the chart and the weekly forecast.
 */
object OfferRotation {

    enum class Offer { NOTIFICATIONS, PRO, PACKS, BIRTH_CHART, COMPATIBILITY, INVITE }

    /** An offer due on this visit; shown only if [markShown] is called for it. */
    data class Due(val offer: Offer, val visit: Int)

    private const val PREFS = "orbitara_offers"
    private const val OTHER_REST_MS = 3L * 24 * 60 * 60 * 1000
    private const val NOTIFICATION_ASKS = 3
    private const val NOTIFICATION_REST_MS = 3L * 24 * 60 * 60 * 1000
    private const val INVITE_FROM_VISIT = 8

    /** Counts this visit and returns the offer due, without spending it. */
    fun onVisit(
        context: Context,
        notificationsOn: Boolean,
        now: Long = System.currentTimeMillis(),
        today: java.time.LocalDate = java.time.LocalDate.now(),
    ): Due? {
        val prefs = prefs(context)
        val visit = prefs.getInt("visits", 0) + 1
        prefs.edit().putInt("visits", visit).apply()
        if (visit < 2) return null
        if (prefs.getString("shown_on", null) == today.toString()) return null
        if (!notificationsOn && prefs.getInt("notification_asks", 0) < NOTIFICATION_ASKS) {
            val rested = now - prefs.getLong("notification_at", 0L) >= NOTIFICATION_REST_MS
            return if (rested) Due(Offer.NOTIFICATIONS, visit) else null
        }

        if (visit < prefs.getInt("next_at", 2)) return null
        if (now - prefs.getLong("other_at", 0L) < OTHER_REST_MS) return null
        val inviteOk = !prefs.getBoolean("invited", false) && visit >= INVITE_FROM_VISIT &&
            prefs.getString("last", null) != Offer.INVITE.name
        return if (inviteOk) Due(Offer.INVITE, visit) else null
    }

    /** The sheet went up: nothing else today, and the next non-notification offer rests. */
    fun markShown(
        context: Context,
        due: Due,
        random: Random = Random.Default,
        now: Long = System.currentTimeMillis(),
        today: java.time.LocalDate = java.time.LocalDate.now(),
    ) {
        val prefs = prefs(context)
        val edit = prefs.edit().putString("shown_on", today.toString())
        if (due.offer == Offer.NOTIFICATIONS) {
            edit.putInt("notification_asks", prefs.getInt("notification_asks", 0) + 1)
                .putLong("notification_at", now)
        } else {
            edit.putString("last", due.offer.name)
                .putLong("other_at", now)
                .putInt("next_at", due.visit + random.nextInt(3, 6))
        }
        edit.apply()
    }

    /** An invite went out: the invite offer never comes back. */
    fun markInvited(context: Context) {
        prefs(context).edit().putBoolean("invited", true).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** Whether this visit to the app has been counted. Reset when the app goes to the background. */
object OfferVisit {
    @Volatile var counted: Boolean = false
}
