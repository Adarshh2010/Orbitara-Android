package com.orbitara.astrology.ui.onboarding.cinematic

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith

/**
 * The step-to-step transition: a calm crossfade with a short sideways slide (~300 ms).
 * No zooming. Back plays the same move in reverse.
 *
 * Reduce Motion keeps the same information architecture with a short crossfade only.
 */
fun cinematicStepTransform(forward: Boolean, reduceMotion: Boolean): ContentTransform {
    if (reduceMotion) {
        return fadeIn(tween(OrbitaraMotion.Micro + 40)) togetherWith fadeOut(tween(OrbitaraMotion.Micro))
    }

    val direction = if (forward) 1 else -1

    val enter = fadeIn(
        tween(300, delayMillis = 60, easing = FastOutSlowInEasing),
    ) + slideInHorizontally(
        tween(300, easing = FastOutSlowInEasing),
    ) { width -> direction * width / 12 }

    val exit = fadeOut(
        tween(200, easing = FastOutSlowInEasing),
    ) + slideOutHorizontally(
        tween(300, easing = FastOutSlowInEasing),
    ) { width -> -direction * width / 12 }

    return ContentTransform(targetContentEnter = enter, initialContentExit = exit, sizeTransform = SizeTransform(clip = false))
}
