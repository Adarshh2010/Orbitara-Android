package com.orbitara.astrology.data

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.random.Random

object TarotManager {
    private const val PREFS_NAME = "tarot_prefs"
    private const val KEY_LAST_DAILY_PULL_DATE = "last_daily_pull_date"
    private const val KEY_LAST_DAILY_PULL_ID = "last_daily_pull_id"

    var canDrawDaily = mutableStateOf(true)
    var lastDrawnCard = mutableStateOf<TarotCard?>(null)

    private fun getPrefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun initialize(context: Context) {
        val prefs = getPrefs(context)
        val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val lastDate = prefs.getString(KEY_LAST_DAILY_PULL_DATE, "")

        if (lastDate == today) {
            canDrawDaily.value = false
            val savedCardId = prefs.getString(KEY_LAST_DAILY_PULL_ID, "")
            lastDrawnCard.value = FULL_TAROT_DECK.find { it.id == savedCardId }
        } else {
            canDrawDaily.value = true
            lastDrawnCard.value = null
        }
    }

    fun consumeDailyDraw(context: Context, card: TarotCard) {
        val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        getPrefs(context).edit()
            .putString(KEY_LAST_DAILY_PULL_DATE, today)
            .putString(KEY_LAST_DAILY_PULL_ID, card.id)
            .apply()

        canDrawDaily.value = false
        lastDrawnCard.value = card
    }

    fun drawRandomCards(count: Int): List<TarotCard> {
        val deck = FULL_TAROT_DECK.toMutableList()
        deck.shuffle(Random(System.currentTimeMillis()))
        return deck.take(count)
    }
}
