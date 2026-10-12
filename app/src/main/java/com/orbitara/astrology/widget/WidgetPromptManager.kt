package com.orbitara.astrology.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf

/**
 * The small card that rises above the tab bar every few opens.
 *
 * It used to sell one thing, the home-screen widget, forever. Now it is a quiet spotlight that
 * rotates through the things worth having, picked for this reader:
 *
 *  - Nothing they already own. A chart buyer never sees the chart; a subscriber never sees Pro
 *    or question packs; someone with the widget placed never sees the widget.
 *  - The one that matters right now first. A free reader with no questions left is shown
 *    question packs before anything else, because that is the moment they want one.
 *  - Never twice in a row, and never more than once per [PROMPT_INTERVAL] opens, so it reads as
 *    a recommendation rather than an ad.
 *
 * The choice is pure ([pickOffer]) so it is unit-tested without Android.
 */
object WidgetPromptManager {
    private const val PREFS_NAME = "orbitara_widget_prompt_prefs"
    private const val KEY_APP_OPEN_COUNT = "app_open_count"
    private const val KEY_LAST_OFFER = "last_offer"
    private const val PROMPT_INTERVAL = 4

    /** What the spotlight can show. */
    enum class Offer { WIDGET, NATAL_PDF, COMPATIBILITY, QUESTION_PACK, PRO }

    /** What the reader already has, read fresh at launch. */
    data class FunnelState(
        val isPro: Boolean,
        val hasNatalChart: Boolean,
        val questionsRemaining: Int,
        val hasWidget: Boolean,
    )

    private val _showPrompt = mutableStateOf(false)
    val showPrompt: State<Boolean> = _showPrompt

    private val _offer = mutableStateOf(Offer.WIDGET)
    val offer: State<Offer> = _offer

    /** Pure cadence check for unit testing without Android SharedPreferences. */
    fun shouldTriggerPrompt(openCount: Int): Boolean =
        openCount > 0 && openCount % PROMPT_INTERVAL == 0

    /**
     * The offer for this showing, or null when there is nothing left worth offering.
     *
     * [openCount] turns the rotation, so consecutive showings walk the list rather than repeat;
     * [last] is skipped when anything else is eligible.
     */
    fun pickOffer(openCount: Int, state: FunnelState, last: Offer? = null): Offer? {
        // Out of questions mid-curiosity: the only offer that solves the problem in front of them.
        if (!state.isPro && state.questionsRemaining <= 0 && last != Offer.QUESTION_PACK) {
            return Offer.QUESTION_PACK
        }
        val eligible = buildList {
            if (!state.hasNatalChart) add(Offer.NATAL_PDF)
            add(Offer.COMPATIBILITY) // Bought per couple, so there is always another to read.
            if (!state.hasWidget) add(Offer.WIDGET)
            if (!state.isPro) add(Offer.PRO)
            if (!state.isPro && state.questionsRemaining <= 2) add(Offer.QUESTION_PACK)
        }
        if (eligible.isEmpty()) return null
        val pool = eligible.filter { it != last }.ifEmpty { eligible }
        val turn = (openCount / PROMPT_INTERVAL).coerceAtLeast(0)
        return pool[turn % pool.size]
    }

    /**
     * Call on app launch (e.g. from MainActivity onCreate).
     * Increments the open count and, every [PROMPT_INTERVAL] opens, raises the spotlight.
     */
    fun recordAppOpen(context: Context, state: FunnelState? = null) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentCount = prefs.getInt(KEY_APP_OPEN_COUNT, 0) + 1
        prefs.edit().putInt(KEY_APP_OPEN_COUNT, currentCount).apply()

        if (!shouldTriggerPrompt(currentCount)) return
        val funnel = state ?: FunnelState(
            isPro = false,
            hasNatalChart = false,
            questionsRemaining = 1,
            hasWidget = hasWidgetPlaced(context),
        )
        val last = prefs.getString(KEY_LAST_OFFER, null)
            ?.let { name -> Offer.entries.firstOrNull { it.name == name } }
        val chosen = pickOffer(currentCount, funnel, last) ?: return
        prefs.edit().putString(KEY_LAST_OFFER, chosen.name).apply()
        _offer.value = chosen
        _showPrompt.value = true
    }

    /** Whether any Orbitara widget is already on a home screen. */
    fun hasWidgetPlaced(context: Context): Boolean = runCatching {
        val manager = AppWidgetManager.getInstance(context)
        listOf(CosmicGlanceWidgetProvider::class.java, DailyHoroscopeWidgetReceiver::class.java).any { cls ->
            manager.getAppWidgetIds(ComponentName(context, cls)).isNotEmpty()
        }
    }.getOrDefault(false)

    /**
     * User tapped the cross ('X') button to dismiss the banner.
     */
    fun dismiss() {
        _showPrompt.value = false
    }

    /**
     * Requests the native Android OS to pin the Orbitara widget to the user's home screen.
     */
    fun pinWidget(context: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val appWidgetManager = context.getSystemService(AppWidgetManager::class.java)
                val provider = ComponentName(context, CosmicGlanceWidgetProvider::class.java)
                if (appWidgetManager != null && appWidgetManager.isRequestPinAppWidgetSupported) {
                    appWidgetManager.requestPinAppWidget(provider, null, null)
                } else {
                    Toast.makeText(
                        context,
                        "Touch and hold your home screen, tap Widgets, and choose Orbitara",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } else {
                Toast.makeText(
                    context,
                    "Touch and hold your home screen, tap Widgets, and choose Orbitara",
                    Toast.LENGTH_LONG
                ).show()
            }
        } catch (e: Throwable) {
            Toast.makeText(
                context,
                "Touch and hold your home screen, tap Widgets, and choose Orbitara",
                Toast.LENGTH_LONG
            ).show()
        } finally {
            dismiss()
        }
    }
}
