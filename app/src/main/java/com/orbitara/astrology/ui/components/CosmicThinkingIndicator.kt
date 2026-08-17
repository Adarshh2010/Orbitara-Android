package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.utils.rememberEffectiveTier
import kotlin.math.PI
import kotlin.math.sin

/**
 * A quiet chat-native waiting state.
 *
 * The previous loader rendered an orrery, glow, rotating bodies, changing progress phrases and
 * a bordered assistant bubble while a network response was already competing for frame time.
 * That is appropriate for a chart-casting reveal and too theatrical between two chat messages.
 * Three breathing dots preserve continuity with the incoming reply and use a single animation
 * value. Low-tier and reduced-motion devices receive a still state with the same layout.
 */
@Composable
fun CosmicThinkingIndicator(modifier: Modifier = Modifier) {
    val tier = rememberEffectiveTier()
    val phase = if (tier.allowAmbientMotion) {
        val transition = rememberInfiniteTransition(label = "thinking_dots")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(1_350, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "thinking_phase",
        )
    } else {
        null
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Reading your chart",
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(3) { index ->
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .graphicsLayer {
                            // State is read inside the layer callback so the dots repaint without
                            // recomposing the surrounding chat row on every animation frame.
                            val wave = phase?.value?.let {
                                (sin(it - index * 0.72f) + 1f) / 2f
                            } ?: 0.5f
                            alpha = 0.28f + wave * 0.62f
                            scaleX = 0.82f + wave * 0.18f
                            scaleY = scaleX
                        }
                        .clip(CircleShape)
                        .background(AccentIvory),
                )
            }
        }
    }
}
