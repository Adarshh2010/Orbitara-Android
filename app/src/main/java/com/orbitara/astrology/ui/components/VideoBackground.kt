package com.orbitara.astrology.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.orbitara.astrology.theme.SystemDarkBackground

/**
 * Stripped down minimalist background. Video has been removed for a clean,
 * performant iOS-style aesthetic as per the redesign requirements.
 */
@Composable
fun VideoBackground(
    modifier: Modifier = Modifier,
    @androidx.annotation.RawRes videoResId: Int = 0,
    alpha: Float = 1.0f
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SystemDarkBackground)
    )
}
