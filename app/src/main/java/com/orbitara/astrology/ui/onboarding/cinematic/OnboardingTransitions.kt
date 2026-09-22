package com.orbitara.astrology.ui.onboarding.cinematic

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith

/**
 * The step-to-step choreography: a camera moving through space, not a page turning.
 *
 * Forward:
 *   0–320 ms    outgoing content gathers and passes the camera (scales up past 1, lifts, fades)
 *   0–900 ms    the celestial world travels (driven separately by the camera spring)
 *   180–1080 ms incoming content approaches from depth (0.94 → 1) and settles upward into place
 *   240–800 ms  incoming content resolves to full opacity
 * Back is the same shot in reverse: content recedes, the previous step comes forward.
 *
 * There is deliberately no horizontal slide. Sideways motion reads as "next page";
 * depth reads as travel.
 *
 * Reduce Motion keeps the same information architecture with a short crossfade only.
 */
fun cinematicStepTransform(forward: Boolean, reduceMotion: Boolean): ContentTransform {
    if (reduceMotion) {
        return fadeIn(tween(OrbitaraMotion.Micro + 40)) togetherWith fadeOut(tween(OrbitaraMotion.Micro))
    }

    val direction = if (forward) 1 else -1

    val enter = fadeIn(
        tween(560, delayMillis = OrbitaraMotion.HandoffDelay + 40, easing = OrbitaraMotion.EaseEnter),
    ) + scaleIn(
        initialScale = if (forward) 0.94f else 1.06f,
        animationSpec = tween(
            OrbitaraMotion.Cinematic,
            delayMillis = OrbitaraMotion.HandoffDelay - 20,
            easing = OrbitaraMotion.EaseEmphasis,
        ),
    ) + slideInVertically(
        tween(
            OrbitaraMotion.Cinematic,
            delayMillis = OrbitaraMotion.HandoffDelay - 20,
            easing = OrbitaraMotion.EaseEmphasis,
        ),
    ) { height -> direction * height / 18 }

    val exit = fadeOut(
        tween(320, easing = OrbitaraMotion.EaseExit),
    ) + scaleOut(
        targetScale = if (forward) 1.07f else 0.93f,
        animationSpec = tween(520, easing = OrbitaraMotion.EaseExit),
    ) + slideOutVertically(
        tween(520, easing = OrbitaraMotion.EaseExit),
    ) { height -> -direction * height / 22 }

    return ContentTransform(targetContentEnter = enter, initialContentExit = exit, sizeTransform = SizeTransform(clip = false))
}
