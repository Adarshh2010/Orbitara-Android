package com.orbitara.astrology.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import java.time.LocalDate
import kotlinx.coroutines.delay

/** A civil day, refreshed even if a reader leaves the library open across midnight. */
@Composable
internal fun rememberLibraryDay(): LocalDate {
    val day by produceState(LocalDate.now()) {
        while (true) {
            value = LocalDate.now()
            delay(30_000)
        }
    }
    return day
}
