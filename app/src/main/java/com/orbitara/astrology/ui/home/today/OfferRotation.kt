package com.orbitara.astrology.ui.home.today

import android.content.Context
import kotlin.random.Random

/**
 * Which offer, if any, Today shows on this visit to the app.
 *
 * One quiet sheet, never on the first open, then on a random second to fourth open after the
 * last one. It picks one of the offers this reader does not already have (notifications that
 * are off, Pro, question packs, the birth chart PDF, a compatibility report, an invite) and
 * never the same one twice in a row. Notifications count double while they are off: they are
 * what brings a reader back. What the reader already has is never offered: notifications that
 * are on, a chart or a compatibility report already bought, Pro or packs for a Pro reader, an
 * invite shared in the last fourteen days.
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
    private const val INVITE_REST_MS = 14L * 24 * 60 * 60 * 1000

    /** Counts this visit and returns the offer due, without spending it. */
    fun onVisit(context: Context, holdings: Holdings, random: Random = Random.Default, now: Long = System.currentTimeMillis()): Due? {
        val prefs = prefs(context)
        val visit = prefs.getInt("visits", 0) + 1
        prefs.edit().putInt("visits", visit).apply()
        if (visit < 2 || visit < prefs.getInt("next_at", 2)) return null

        val invitedRecently = now - prefs.getLong("invited_at", 0L) < INVITE_REST_MS
        val eligible = buildList {
            if (!holdings.notificationsOn) { add(Offer.NOTIFICATIONS); add(Offer.NOTIFICATIONS) }
            if (!holdings.isPro) { add(Offer.PRO); add(Offer.PACKS) }
            if (!holdings.hasBirthChart) add(Offer.BIRTH_CHART)
            if (!holdings.hasCompatibilityReport) add(Offer.COMPATIBILITY)
            if (!invitedRecently) add(Offer.INVITE)
        }
        if (eligible.isEmpty()) return null
        val last = prefs.getString("last", null)
        val pool = eligible.filter { it.name != last }.ifEmpty { eligible }
        return Due(pool.random(random), visit)
    }

    /** The sheet went up: the next one is two to four visits away. */
    fun markShown(context: Context, due: Due, random: Random = Random.Default) {
        prefs(context).edit()
            .putString("last", due.offer.name)
            .putInt("next_at", due.visit + random.nextInt(2, 5))
            .apply()
    }

    /** An invite went out; the invite offer rests for fourteen days. */
    fun markInvited(context: Context, now: Long = System.currentTimeMillis()) {
        prefs(context).edit().putLong("invited_at", now).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** Whether this visit to the app has been counted. Reset when the app goes to the background. */
object OfferVisit {
    @Volatile var counted: Boolean = false
}
