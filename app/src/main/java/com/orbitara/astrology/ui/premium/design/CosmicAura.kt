package com.orbitara.astrology.ui.premium.design

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.orbitara.astrology.utils.LocalMotionPreferences

/**
 * High-end premium ambient glow that renders a deep luminous atmospheric aura.
 */
@Composable
fun CosmicAura(
    modifier: Modifier = Modifier,
    particleColor: Color = Color(0xFF6366F1),
    @Suppress("UNUSED_PARAMETER") particleCount: Int = 0,
) {
    val motion = LocalMotionPreferences.current
    val isAnimated = motion.allowAmbientMotion

    val infiniteTransition = rememberInfiniteTransition(label = "AuraTransition")
    val pulse by if (isAnimated) {
        infiniteTransition.animateFloat(
            initialValue = 0.3f,
            targetValue = 0.65f,
            animationSpec = infiniteRepeatable(
                animation = tween(4500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "AuraPulse"
        )
    } else {
        remember { mutableFloatStateOf(0.45f) }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = pulse }
    ) {
        val center = Offset(size.width / 2f, size.height * 0.4f)
        val radius = size.minDimension * 0.7f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    particleColor.copy(alpha = 0.18f),
                    particleColor.copy(alpha = 0.05f),
                    Color.Transparent
                ),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
    }
}
