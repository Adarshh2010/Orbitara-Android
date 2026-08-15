package com.orbitara.astrology.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.AccentPurple
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.SeparatorColor
import com.orbitara.astrology.theme.StardustGold
import com.orbitara.astrology.theme.SystemDarkElevated
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The "Cosmos is thinking" state for the Ask screen.
 *
 * Design notes:
 *  - Shaped and coloured exactly like [CosmosBubble]'s assistant bubble, and
 *    left-aligned, so it occupies the spot the answer will appear in. The reply
 *    then replaces it in place instead of the layout jumping.
 *  - The orrery is drawn on a Canvas rather than cycling the transit_*.jpg
 *    drawables. Those are ~900 KB each; decoding them while a network call is in
 *    flight is exactly when the UI can least afford it. Vector drawing is also
 *    crisp at any size and recolours with the theme.
 *  - Phrases advance on their own timer, decoupled from the orbital motion, and
 *    describe real stages of the request so the wait reads as progress.
 */

// Kept short so they fit one line inside the bubble on small screens.
private val thinkingPhrases = listOf(
    "Reading birth chart",
    "Checking planetary positions",
    "Analyzing current transits",
    "Preparing guidance"
)

/** One orbiting body: radius as a fraction of the canvas, speed, phase, colour. */
private data class Orbiter(
    val radiusFraction: Float,
    val speed: Float,
    val phase: Float,
    val bodyRadiusDp: Float,
    val color: Color
)

private val orbiters = listOf(
    Orbiter(radiusFraction = 0.30f, speed = 1.00f, phase = 0.00f, bodyRadiusDp = 2.6f, color = AccentIvory),
    Orbiter(radiusFraction = 0.42f, speed = 0.62f, phase = 0.38f, bodyRadiusDp = 3.2f, color = AccentBlue),
    Orbiter(radiusFraction = 0.50f, speed = 0.41f, phase = 0.71f, bodyRadiusDp = 2.2f, color = StardustGold)
)

/** Vertical squash applied to the orbits so they read as tilted rings, not flat circles. */
private const val ORBIT_TILT = 0.42f

/** Matches CosmosBubble's assistant-side corners exactly, so the reply lands in the same silhouette. */
private val thinkingBubbleShape = RoundedCornerShape(
    topStart = 22.dp,
    topEnd = 22.dp,
    bottomStart = 6.dp,
    bottomEnd = 22.dp
)

/**
 * A small orrery: a pulsing core with bodies on tilted elliptical orbits.
 *
 * Bodies on the far half of their orbit shrink and dim, which is what sells the
 * depth. Everything is derived from a single 0..1 time driver, so there is one
 * animation object regardless of how many orbiters are configured.
 */
@Composable
private fun OrreryCanvas(
    modifier: Modifier = Modifier,
    time: Float,
    pulse: Float
) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val unit = size.minDimension

        // Orbit rings.
        orbiters.forEach { orbiter ->
            val rx = unit * orbiter.radiusFraction
            val ry = rx * ORBIT_TILT
            drawOval(
                color = orbiter.color,
                topLeft = Offset(center.x - rx, center.y - ry),
                size = Size(rx * 2f, ry * 2f),
                alpha = 0.14f,
                style = Stroke(width = 0.9.dp.toPx())
            )
        }

        // Core glow, then the core itself.
        val coreRadius = unit * 0.085f * pulse
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    AccentPurple.copy(alpha = 0.55f),
                    AccentPurple.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                center = center,
                radius = unit * 0.30f * pulse
            ),
            radius = unit * 0.30f * pulse,
            center = center
        )
        drawCircle(color = AccentIvory, radius = coreRadius, center = center, alpha = 0.92f)

        // Orbiting bodies.
        orbiters.forEach { orbiter ->
            val angle = ((time * orbiter.speed) + orbiter.phase) * 2f * PI.toFloat()
            val rx = unit * orbiter.radiusFraction
            val ry = rx * ORBIT_TILT
            val pos = Offset(
                x = center.x + rx * cos(angle),
                y = center.y + ry * sin(angle)
            )

            // sin(angle) > 0 means the body is on the near half of the orbit.
            val depth = (sin(angle) + 1f) / 2f          // 0 = far, 1 = near
            val scale = 0.62f + (0.38f * depth)
            val bodyAlpha = 0.42f + (0.58f * depth)
            val bodyRadius = orbiter.bodyRadiusDp.dp.toPx() * scale

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orbiter.color.copy(alpha = 0.40f), Color.Transparent),
                    center = pos,
                    radius = bodyRadius * 3.2f
                ),
                radius = bodyRadius * 3.2f,
                center = pos,
                alpha = bodyAlpha
            )
            drawCircle(color = orbiter.color, radius = bodyRadius, center = pos, alpha = bodyAlpha)
        }
    }
}

/** Three dots that breathe in sequence, driven off the shared time value. */
@Composable
private fun ThinkingDots(time: Float, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { index ->
            // Stagger each dot by a third of the cycle.
            val wave = sin(((time * 2f) + (index * 0.18f)) * 2f * PI.toFloat())
            val level = (wave + 1f) / 2f
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(AccentIvory.copy(alpha = 0.25f + (0.55f * level)))
            )
        }
    }
}

/**
 * Drop-in replacement for the old full-width planetary loader on the Ask screen.
 *
 * Renders as an assistant-side bubble so the incoming answer replaces it in
 * place. Safe to show for as long as the request takes; nothing here allocates
 * per frame beyond the Canvas draw commands.
 */
@Composable
fun CosmicThinkingIndicator(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "cosmic_thinking")

    // One linear 0..1 driver for every derived motion, so the orbits stay in
    // phase with each other and there is no drift between animations.
    val time by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_time"
    )

    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "core_pulse"
    )

    var phraseIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        // Hold the first phrase a little longer: most answers return before the
        // second one is ever needed, and swapping too early looks restless.
        delay(2600)
        while (true) {
            phraseIndex = (phraseIndex + 1) % thinkingPhrases.size
            delay(2300)
        }
    }

    Row(modifier = modifier, horizontalArrangement = Arrangement.Start) {
        Row(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .clip(thinkingBubbleShape)
                .background(SystemDarkElevated)
                .border(0.5.dp, SeparatorColor.copy(alpha = 0.35f), thinkingBubbleShape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OrreryCanvas(
                modifier = Modifier.size(44.dp),
                time = time,
                pulse = pulse
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(verticalArrangement = Arrangement.Center) {
                AnimatedContent(
                    targetState = thinkingPhrases[phraseIndex],
                    transitionSpec = {
                        (fadeIn(tween(320)) + slideInVertically(tween(320)) { it / 3 }) togetherWith
                            (fadeOut(tween(220)) + slideOutVertically(tween(220)) { -it / 3 })
                    },
                    label = "thinking_phrase"
                ) { phrase ->
                    Text(
                        text = phrase,
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = LabelSecondary,
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                ThinkingDots(time = time)
            }
        }
    }
}
