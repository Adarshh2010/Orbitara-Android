package com.orbitara.astrology.utils

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.abs

/** A 0 to 1 value that keeps going round, and the modifier that tells it whether it can be seen. */
internal class VisibleLoop(val modifier: Modifier, private val read: () -> Float) {
    val value: Float get() = read()
}

/**
 * Never-ending motion that only runs while it is on screen. A thing scrolled out of sight holds
 * where it was and carries on from there, so a long page never draws motion nobody can see.
 *
 * [reverse] turns back at each end instead of starting over. [enabled] false, and weak phones or
 * Reduce Motion, leave it at [still].
 */
@Composable
internal fun rememberVisibleLoop(
    millis: Int,
    reverse: Boolean = false,
    easing: Easing = LinearEasing,
    still: Float = 0.2f,
    enabled: Boolean = true,
): VisibleLoop {
    val run = enabled && LocalMotionPreferences.current.allowAmbientMotion
    var visible by remember { mutableStateOf(false) }
    val loop = remember { Animatable(still) }
    val heading = remember { floatArrayOf(1f) }
    LaunchedEffect(run, visible, millis) {
        if (!run || !visible) return@LaunchedEffect
        while (true) {
            val left = abs(heading[0] - loop.value)
            if (left > 0.001f) loop.animateTo(heading[0], tween((millis * left).toInt().coerceAtLeast(1), easing = easing))
            if (reverse) heading[0] = 1f - heading[0] else loop.snapTo(0f)
        }
    }
    return remember {
        VisibleLoop(
            Modifier.onGloballyPositioned { at -> visible = at.boundsInWindow().let { it.width > 0f && it.height > 0f } },
        ) { loop.value }
    }
}
