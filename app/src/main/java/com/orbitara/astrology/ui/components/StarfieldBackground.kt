package com.orbitara.astrology.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.orbitara.astrology.theme.SystemDarkBackground

@Immutable
data class Star(
    val initialX: Float = 0f,
    val initialY: Float = 0f,
    val speedX: Float = 0f,
    val speedY: Float = 0f,
    val radius: Float = 1f,
    val baseAlpha: Float = 1f,
    val freq1: Float = 1f,
    val freq2: Float = 1f,
    val freq3: Float = 1f,
    val phase1: Float = 0f,
    val phase2: Float = 0f,
    val zDepth: Float = 1f,
    val color: Color = Color.White,
    val isProminent: Boolean = false,
)

/**
 * Ultra-smooth, high-performance static cosmic background.
 * Completely eliminates sensor listeners, canvas infinite loops, glitter, and animation lag.
 */
@Composable
fun StarfieldBackground(
    modifier: Modifier = Modifier,
    showBackgroundGradient: Boolean = false,
    starCount: Int = 95,
    showNebula: Boolean = true,
    showMeteors: Boolean = true,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        SystemDarkBackground,
                        Color(0xFF0C0A14),
                        SystemDarkBackground
                    )
                )
            )
    )
}
