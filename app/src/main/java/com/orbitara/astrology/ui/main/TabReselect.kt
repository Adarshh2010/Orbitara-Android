package com.orbitara.astrology.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/** A tap on the tab that is already open: that page goes back to its top. */
internal object TabReselect {
    private val ticks = mutableStateMapOf<MainDestination, Int>()

    fun request(destination: MainDestination) {
        ticks[destination] = (ticks[destination] ?: 0) + 1
    }

    fun tick(destination: MainDestination): Int = ticks[destination] ?: 0
}

/** Runs [action] each time [destination]'s tab is tapped again while open (never on arrival). */
@Composable
internal fun OnTabReselected(destination: MainDestination, action: suspend () -> Unit) {
    val tick = TabReselect.tick(destination)
    val seen = remember { mutableIntStateOf(tick) }
    val latest by rememberUpdatedState(action)
    LaunchedEffect(tick) {
        if (tick != seen.intValue) {
            seen.intValue = tick
            latest()
        }
    }
}
