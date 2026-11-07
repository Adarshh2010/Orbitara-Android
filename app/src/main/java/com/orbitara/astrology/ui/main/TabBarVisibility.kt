package com.orbitara.astrology.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf

/**
 * Full-screen pages opened inside a tab (Sound Sanctuary, numerology, palm reading, a journal
 * entry, Profile's chart and print pages) hide the tab bar while they are open, so nothing on
 * them ever sits under it. Their own back button and the system back gesture lead out; the bar
 * slides back the moment they close.
 */
internal object TabBarVisibility {
    private val hiddenBy = mutableStateMapOf<String, Boolean>()

    val hidden: Boolean get() = hiddenBy.values.any { it }

    fun set(key: String, hidden: Boolean) {
        if (hidden) hiddenBy[key] = true else hiddenBy.remove(key)
    }
}

/** Hides the tab bar while [hidden] is true for this screen [key]. */
@Composable
internal fun HideTabBarWhile(key: String, hidden: Boolean) {
    DisposableEffect(key, hidden) {
        TabBarVisibility.set(key, hidden)
        onDispose { TabBarVisibility.set(key, false) }
    }
}
