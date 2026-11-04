package com.orbitara.astrology.ui.home.today

import android.content.Context
import kotlin.random.Random

/**
 * Which offer, if any, Today shows on this visit to the app. Never more than one sheet a day.
 *
 * Notifications first: while they are off, that is the only sheet, offered once a day from the
 * second open, because they are what brings a reader back. With notifications on, the other
 * offers are rare: at most one every three days and every three to five opens, never the same
 * one twice in a row. The invite is the rarest (about one in ten of those, never before the
 * eighth open) and never again once the reader has invited someone. What the reader already
 * has is never offered: a chart or compatibility report bought, Pro or packs for a Pro reader.
 */
object OfferRotation {

    enum class Offer { NOTIFICATIONS, PRO, PACKS, BIRTH_CHART, COMPATIBILITY, INVITE }

    /** What the reader already has. */
    data class Holdings(
        val notificationsOn: Boolean,
        val isPro: Boolean,
        val hasBirthChart: Boolean,
        val hasCompatibilityReport: Boolean,
    )

    /** An offer due on this visit; shown only if [markShown] is called for it. */
    data class Due(val offer: Offer, val visit: Int)

    private const val PREFS = "orbitara_offers"
    private const val OTHER_REST_MS = 3L * 24 * 60 * 60 * 1000
    private const val INVITE_FROM_VISIT = 8

    /** Counts this visit and returns the offer due, without spending it. */
    fun onVisit(
        context: Context,
        holdings: Holdings,
        random: Random = Random.Default,
        now: Long = System.currentTimeMillis(),
        today: java.time.LocalDate = java.time.LocalDate.now(),
    ): Due? {
        val prefs = prefs(context)
        val visit = prefs.getInt("visits", 0) + 1
        prefs.edit().putInt("visits", visit).apply()
        if (visit < 2) return null
        if (prefs.getString("shown_on", null) == today.toString()) return null
        if (!holdings.notificationsOn) return Due(Offer.NOTIFICATIONS, visit)

        if (visit < prefs.getInt("next_at", 2)) return null
        if (now - prefs.getLong("other_at", 0L) < OTHER_REST_MS) return null
        val eligible = buildList {
            if (!holdings.isPro) { add(Offer.PRO); add(Offer.PACKS) }
            if (!holdings.hasBirthChart) add(Offer.BIRTH_CHART)
            if (!holdings.hasCompatibilityReport) add(Offer.COMPATIBILITY)
        }
        val last = prefs.getString("last", null)
        val pool = eligible.filter { it.name != last }.ifEmpty { eligible }
        val inviteOk = !prefs.getBoolean("invited", false) && visit >= INVITE_FROM_VISIT && last != Offer.INVITE.name
        val offer = when {
            inviteOk && (pool.isEmpty() || random.nextInt(10) == 0) -> Offer.INVITE
            pool.isNotEmpty() -> pool.random(random)
            else -> return null
        }
        return Due(offer, visit)
    }

    /** The sheet went up: nothing else today, and the next non-notification offer rests. */
    fun markShown(
        context: Context,
        due: Due,
        random: Random = Random.Default,
        now: Long = System.currentTimeMillis(),
        today: java.time.LocalDate = java.time.LocalDate.now(),
    ) {
        val edit = prefs(context).edit().putString("shown_on", today.toString())
        if (due.offer != Offer.NOTIFICATIONS) {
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
