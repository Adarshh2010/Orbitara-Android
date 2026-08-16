package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.utils.rememberEffectiveTier
import kotlin.math.PI
import kotlin.math.sin

/**
 * The app's loading state: a slow expanding ring, breathing.
 *
 * ## Why this exists instead of `CircularProgressIndicator`
 *
 * Material's spinner is the strongest "this is an Android app" tell in the toolkit after the
 * ripple. It also says the wrong thing: a spinner rotating at 1.5 revolutions a second
 * communicates *work in progress, hurry*, which is the opposite of the register this product
 * wants while it reads a chart. The app was using it in the daily-horoscope reveal, on the
 * Quick Questions refresh and inside several sheets — the exact moments meant to feel
 * unhurried and considered.
 *
 * A ring expanding outward on a four-second cycle communicates *something is happening,
 * settle*. That is both honest and correct for a two-second network call, and it matches the
 * breathing rhythm the rest of the motion system uses.
 *
 * ## Why four seconds
 *
 * It is roughly a relaxed human breath, and pacing ambient motion to the body is the
 * difference between a wait that feels calm and one that feels stalled. Faster reads as
 * impatience; slower and the user stops believing anything is happening.
 *
 * ## Cost
 *
 * Two stroked circles per frame in a single `drawBehind`, no allocation, no offscreen layer.
 * On [com.orbitara.astrology.utils.DeviceCapabilityTier.Low] — which includes anyone who
 * turned animations off — the clock is never created and a single static ring is drawn, so the
 * indicator still reads as an indicator rather than disappearing.
 *
 * @param label announced by TalkBack. A loading indicator with no label is a silent gap in the
 *   flow for a screen-reader user, which is worse than no indicator at all.
 */
@Composable
fun CosmicPulse(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    color: Color = AccentIvory,
    label: String = "Loading",
) {
    val tier = rememberEffectiveTier()
    val animate = tier.allowAmbientMotion && !LocalInspectionMode.current

    val phase = if (animate) {
        val transition = rememberInfiniteTransition(label = "cosmic_pulse")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = TWO_PI,
            animationSpec = infiniteRepeatable(
                animation = tween(PULSE_PERIOD_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "pulse_phase",
        ).value
    } else {
        // Mid-inhale. The still frame shows the ring at a legible size rather than at either
        // extreme, where it would look either absent or clipped.
        (PI / 2).toFloat()
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = label }
            .drawBehind {
                val maxRadius = this.size.minDimension / 2f
                val stroke = Stroke(width = 1.4.dp.toPx())
                val centre = Offset(this.size.width / 2f, this.size.height / 2f)

                // Two rings half a cycle apart, so one is always arriving as the other
                // fades. A single ring leaves a dead beat at the end of each cycle where
                // nothing is on screen, and a dead beat in a loading indicator reads as the
                // thing having finished.
                drawBreath(phase, maxRadius, centre, stroke, color)
                drawBreath(phase + PI.toFloat(), maxRadius, centre, stroke, color)
            }
    )
}

private const val TWO_PI = (2.0 * PI).toFloat()

/** Four seconds. A relaxed breath — see the note on [CosmicPulse]. */
private const val PULSE_PERIOD_MS = 4_000

/**
 * One ring of the breath.
 *
 * Progress runs 0..1 across a half cycle. Radius grows linearly with it and alpha follows a
 * sine, so the ring is brightest mid-expansion and gone at both ends — the fade is what makes
 * it read as light rather than as an object leaving the frame.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBreath(
    phase: Float,
    maxRadius: Float,
    centre: Offset,
    stroke: Stroke,
    color: Color,
) {
    // Normalise into 0..1 over half the cycle.
    val t = ((phase % TWO_PI) / TWO_PI).let { if (it < 0f) it + 1f else it }
    val radius = maxRadius * (0.18f + 0.82f * t)
    val alpha = sin(t * PI.toFloat()) * 0.7f
    if (alpha <= 0.01f) return

    drawCircle(
        color = color.copy(alpha = alpha),
        radius = radius,
        center = centre,
        style = stroke,
    )
}
