package com.orbitara.astrology.ui.tarot

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.orbitara.astrology.ui.components.StarfieldBackground

@Composable
fun CosmicTarotCanvas(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") particleCount: Int = 0
) {
    StarfieldBackground(modifier = modifier)
}
