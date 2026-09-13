package com.orbitara.astrology.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf

/**
 * Manages the "Add Widget to Home Screen" prompt lifecycle.
 *
 * Prompts the user on every 4th open of the app (4th, 8th, 12th, etc.) with
 * an elegant dismissible banner popup, enabling one-tap native home screen pinning.
 */
object WidgetPromptManager {
    private const val PREFS_NAME = "orbitara_widget_prompt_prefs"
    private const val KEY_APP_OPEN_COUNT = "app_open_count"
    private const val PROMPT_INTERVAL = 4

    private val _showPrompt = mutableStateOf(false)
    val showPrompt: State<Boolean> = _showPrompt

    /** Pure cadence check for unit testing without Android SharedPreferences. */
    fun shouldTriggerPrompt(openCount: Int): Boolean =
        openCount > 0 && openCount % PROMPT_INTERVAL == 0

    /**
     * Call on app launch (e.g. from MainActivity onCreate).
     * Increments session count and triggers the banner prompt on every 4th launch.
     */
    fun recordAppOpen(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentCount = prefs.getInt(KEY_APP_OPEN_COUNT, 0) + 1
        prefs.edit().putInt(KEY_APP_OPEN_COUNT, currentCount).apply()

        if (shouldTriggerPrompt(currentCount)) {
            _showPrompt.value = true
        }
    }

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
                    Toast.makeText(context, "Adding Orbitara widget to your home screen...", Toast.LENGTH_SHORT).show()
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
