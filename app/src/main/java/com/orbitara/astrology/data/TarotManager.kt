package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate

object TarotManager {
    private const val PREFS = "tarot_prefs"
    private val cards = FULL_TAROT_DECK.associateBy(TarotCard::id)

    internal data class Session(val owner: String, val epoch: Int, val day: LocalDate) {
        val spreadKey: String get() = "$owner|$epoch"
    }

    internal data class DailyDraw(val card: TarotCard, val restored: Boolean)

    internal fun session(): Session = Session(
        runCatching { AuthManager.getCurrentUser()?.uid }.getOrNull() ?: "local",
        AccountScopedData.epoch.intValue,
        LocalDate.now(),
    )

    private fun daily(context: Context) =
        DailyTarotCards(context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE), cards)

    internal fun savedDaily(context: Context, session: Session): TarotCard? =
        daily(context).saved(session)?.takeIf { session == TarotManager.session() }

    internal fun drawDaily(context: Context, session: Session): DailyDraw? =
        daily(context).resolve(session, isCurrent = { session == TarotManager.session() }) { drawRandomCards(1).single() }

    fun drawRandomCards(count: Int): List<TarotCard> = FULL_TAROT_DECK.shuffled().take(count)
}

/** One committed card per account and civil day. Legacy receipts carry no account identity. */
internal class DailyTarotCards(
    private val prefs: SharedPreferences,
    private val cards: Map<String, TarotCard>,
) {
    private val legacyDay = "last_daily_pull_date"
    private val legacyCard = "last_daily_pull_id"

    private fun key(session: TarotManager.Session) = "daily:${session.owner.length}:${session.owner}:${session.day}"
    private fun currentRecord(session: TarotManager.Session): String? =
        prefs.getString(key(session), null)

    private fun currentCard(session: TarotManager.Session): TarotCard? =
        currentRecord(session)?.split('|', limit = 2)?.takeIf { it.size == 2 && it[0] == session.day.toString() }
            ?.get(1)?.let(cards::get)

    fun saved(session: TarotManager.Session): TarotCard? = synchronized(prefs) { currentCard(session) }

    fun resolve(
        session: TarotManager.Session,
        isCurrent: () -> Boolean,
        draw: () -> TarotCard,
    ): TarotManager.DailyDraw? = synchronized(prefs) {
        if (!isCurrent()) return null
        currentCard(session)?.let { return TarotManager.DailyDraw(it, restored = true) }
        val previousRecord = currentRecord(session)
        val previousDay = prefs.getString(legacyDay, null)
        val previousCard = prefs.getString(legacyCard, null)
        val card = draw()
        if (!isCurrent()) return null
        val saved = prefs.edit().putString(key(session), "${session.day}|${card.id}")
            .remove(legacyDay).remove(legacyCard).commit()
        if (!saved) {
            // A failed SharedPreferences commit can still update the in-memory copy.
            prefs.edit().putString(key(session), previousRecord)
                .putString(legacyDay, previousDay).putString(legacyCard, previousCard).apply()
            return null
        }
        TarotManager.DailyDraw(card, restored = false).takeIf { isCurrent() }
    }
}
