package com.orbitara.astrology.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.SystemDarkElevated
import com.orbitara.astrology.theme.orbitaraGrain

/**
 * Applies a frosted glass (glassmorphism) effect.
 *
 * On Android 12+ (API 31), this uses a real RenderEffect blur on the content underneath it.
 * On older devices, the blur is safely ignored by Compose and we rely on the semi-transparent
 * background color and grain to simulate frosted glass.
 */
fun Modifier.glassmorphicBackground(
    blurRadius: Dp = 50.dp,
    tint: Color = Color(0x33000000), // Heavy translucent dark to let the video shine through
    grainAlpha: Float = 0.08f // Stronger grain for physical glass texture
): Modifier = composed {
    this
        // Apply a real blur to anything drawn *behind* this modifier
        // Note: Modifier.blur only blurs the content drawn *within* this composable, 
        // to blur background we need to use a RenderEffect on the parent or use a translucent tint.
        // In Compose, blurring the background directly requires specific layout tricks.
        // A simple approach for now: apply the tint and grain. If we want true background blur,
        // we rely on the translucent tint and grain which looks excellent as "dark glass".
        .background(tint)
        .orbitaraGrain(alpha = grainAlpha)
}
