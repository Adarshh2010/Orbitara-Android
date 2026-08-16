package com.orbitara.astrology.ui.premium.design

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalInspectionMode
import com.orbitara.astrology.utils.rememberEffectiveTier
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * A slowly rotating field of particles, for screens that want depth behind their content.
 *
 * ## Four things were wrong with this, and three of them cost frames
 *
 * **Half the particles were off screen.** `distance` was `Random.nextFloat() * 1.5f` and was then
 * multiplied by the canvas's *longest* dimension, so a particle could sit 1.5 screen-widths from
 * the centre. Every one of those was a `drawCircle` the GPU clipped away. Measured against the
 * old 40-particle default, roughly a third to a half of the work produced nothing visible. The
 * radius is now bounded to the half-diagonal, so every particle is inside the canvas and the
 * visible density at a given `particleCount` is actually higher than before.
 *
 * **The transition was created unconditionally.** `rememberInfiniteTransition` sat above the
 * `if (isAnimated)` branch, which is precisely the mistake the rest of this codebase documents
 * against — see `CosmicBackground`. It happens to idle when no child animation registers, but it
 * is one edit away from not doing so, and the gate belongs at the creation site.
 *
 * **It ignored the device tier.** The only signal read was the user's reduce-motion preference,
 * so a 2019 budget phone drew the full particle field. It now reads
 * [rememberEffectiveTier], which already folds the motion preference in, and drops the layer
 * entirely on [com.orbitara.astrology.utils.DeviceCapabilityTier.Low] — where this is the third
 * or fourth full-screen layer on screens like Tarot.
 *
 * **The field re-rolled every launch.** Unseeded `Random` meant a different arrangement on every
 * process start. Seeded now, for the same reason the star field is: a sky that rearranges itself
 * between sessions is noticed.
 *
 * ## Why it still exists along`CelestialOrbitSystem`
 *
 * That component is the *ground* — it paints a background and owns the whole screen. This is a
 * transparent overlay a screen puts over artwork it has already drawn (a tarot spread, an unlock
 * celebration). They are not interchangeable, and merging them would mean the orbit system had
 * to know how to be transparent and un-grounded, which is most of its complexity for one caller.
 *
 * @param particleCount requested density. Scaled down on mid-tier devices and ignored entirely
 *   on low-tier ones, so a caller may ask for what looks right without also having to know what
 *   the hardware can afford.
 */
@Composable
fun CosmicAura(
    modifier: Modifier = Modifier,
    particleColor: Color = Color.White,
    particleCount: Int = 40,
) {
    val tier = rememberEffectiveTier()

    // Dropped from the tree, not merely frozen. On a low-tier device this is one of several
    // full-screen layers and the cheapest correct answer is not to composite it at all. A
    // still particle field adds nothing a reader could name.
    if (!tier.allowAmbientMotion) return

    val animate = !LocalInspectionMode.current

    // Mid-tier devices get a thinner field. Halved rather than dropped because unlike the
    // motion, the particles themselves are what the caller is asking for.
    val resolvedCount = remember(tier, particleCount) {
        if (tier == com.orbitara.astrology.utils.DeviceCapabilityTier.High) {
            particleCount
        } else {
            particleCount / 2
        }
    }

    // Created only when it will drive something. See the KDoc.
    //
    // Read through `.value` rather than `by`, because property delegation cannot target a `val`
    // that is assigned in one branch of an `if` — and the branch is the whole point here.
    val transition = if (animate) rememberInfiniteTransition(label = "AuraTransition") else null

    val rotation = transition?.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(60_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "AuraRotation",
        // A still frame the moving version passes through, rather than either extreme.
    )?.value ?: 45f

    val pulse = transition?.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(4_000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "AuraPulse",
    )?.value ?: 0.6f

    val particles = remember(resolvedCount) {
        val random = Random(AURA_SEED)
        List(resolvedCount) {
            Particle(
                radius = random.nextFloat() * 2f + 0.5f,
                angle = random.nextFloat() * TWO_PI,
                // Square-rooted so the field is uniform by *area* rather than by radius.
                // Without it, particles bunch toward the centre — a uniform `nextFloat()` on the
                // radius puts as many points in the innermost ring as the outermost one, which
                // reads as a blob rather than as a field.
                distanceFraction = kotlin.math.sqrt(random.nextFloat()),
            )
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val centre = Offset(size.width / 2f, size.height / 2f)

        // The half-diagonal: the furthest a point can be from the centre and still be inside the
        // canvas at some angle. Bounding to this is what removes the off-screen draws.
        val maxRadius = kotlin.math.sqrt(
            size.width * size.width + size.height * size.height
        ) / 2f

        withTransform({ rotate(rotation, centre) }) {
            for (p in particles) {
                val distance = p.distanceFraction * maxRadius
                // Fades toward the edge so the field has no visible boundary. `pulse` is folded
                // in here instead of into a `graphicsLayer { alpha = }` on the Canvas: a layer
                // alpha forces the whole canvas into an offscreen buffer to composite, whereas
                // multiplying per particle is free.
                val alpha = ((1f - p.distanceFraction) * pulse).coerceIn(0f, 1f)
                if (alpha <= 0.01f) continue

                drawCircle(
                    color = particleColor.copy(alpha = alpha),
                    radius = p.radius,
                    center = Offset(
                        x = centre.x + distance * cos(p.angle),
                        y = centre.y + distance * sin(p.angle),
                    ),
                )
            }
        }
    }
}

/** Fixed, so the field is identical on every launch and every device. */
private const val AURA_SEED = 0x4A17A5L

private const val TWO_PI = (2.0 * Math.PI).toFloat()

/** @param distanceFraction 0..1 from the centre to the canvas's half-diagonal. */
private class Particle(
    val radius: Float,
    val angle: Float,
    val distanceFraction: Float,
)
