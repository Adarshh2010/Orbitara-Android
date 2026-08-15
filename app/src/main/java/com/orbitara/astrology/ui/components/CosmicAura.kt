package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentPurple

/**
 * A breathing, pulsating cosmic aura meant to sit *behind* premium cards or logos.
 * Uses a slow-moving radial gradient to create a sense of living energy.
 */
@Composable
fun AnimatedCosmicAura(
    modifier: Modifier = Modifier,
    color1: Color = AccentPurple.copy(alpha = 0.4f),
    color2: Color = AccentGold.copy(alpha = 0.2f),
    durationMillis: Int = 4000
) {
    val infiniteTransition = rememberInfiniteTransition(label = "aura_transition")
    
    // Animate the scale/radius of the aura
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_scale"
    )
    
    // Animate the rotation of the gradient
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis * 3, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aura_rotation"
    )

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (size.minDimension / 2f) * scale
            
            // Draw an off-center radial gradient that rotates
            val gradientCenter = Offset(
                x = center.x + (radius * 0.2f * kotlin.math.cos(Math.toRadians(rotation.toDouble()))).toFloat(),
                y = center.y + (radius * 0.2f * kotlin.math.sin(Math.toRadians(rotation.toDouble()))).toFloat()
            )
            
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color1, color2, Color.Transparent),
                    center = gradientCenter,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
        }
    }
}
