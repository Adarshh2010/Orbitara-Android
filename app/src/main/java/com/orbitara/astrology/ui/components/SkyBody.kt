package com.orbitara.astrology.ui.components

import kotlinx.coroutines.launch
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.ui.home.today.MoonFilm

/** Whether there is a real globe or Moon to show for this name on this phone. */
internal fun hasSkyBody(id: String?): Boolean = id != null && (id == "moon" || PlanetMaps.has(id))

/**
 * The Moon or a planet, large and centred, at the head of a page about it: the same picture on
 * planet pages, planet stories and sky events. [moonAngle] is the Moon's degrees past new;
 * tonight's when it is not given.
 */
@Composable
internal fun SkyBody(id: String, modifier: Modifier = Modifier, moonAngle: Float? = null, nudge: () -> Float = { 0f }) {
    Box(modifier.fillMaxWidth().height(248.dp), contentAlignment = Alignment.Center) {
        if (id == "moon") PlayfulMoon(moonAngle, nudge)
        else PlanetGlobe(id, size = if (id == "saturn") 380.dp else 220.dp, playful = true, nudge = nudge)
    }
}

/** A tap runs the Moon through one whole month and leaves it where it was. */
@Composable
private fun PlayfulMoon(moonAngle: Float?, nudge: () -> Float) {
    val rest = moonAngle ?: remember { com.orbitara.astrology.data.LocalMoon.elongationDeg().toFloat() }
    val reduce = com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val haptic = com.orbitara.astrology.utils.rememberHapticFeedback()
    val month = remember { androidx.compose.animation.core.Animatable(0f) }
    MoonFilm(
        elongation = { rest + month.value * 360f + nudge() * 180f },
        size = 220.dp,
        modifier = if (reduce) Modifier else Modifier.pointerInput(Unit) {
            detectTapGestures {
                haptic.play(com.orbitara.astrology.utils.HapticFeedbackType.Light)
                scope.launch {
                    if (!month.isRunning) {
                        month.animateTo(1f, androidx.compose.animation.core.tween(6500, easing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0f, 0.2f, 1f)))
                        month.snapTo(0f)
                    }
                }
            }
        },
    )
}

/**
 * The same body, small, beside a line that is about it. [moonAngle] as in [SkyBody].
 * Check [hasSkyBody] first when there is something else to show instead.
 */
@Composable
internal fun SkyThumb(id: String, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier, moonAngle: Float? = null, still: Boolean = false) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        if (id == "moon") {
            val angle = moonAngle ?: remember { com.orbitara.astrology.data.LocalMoon.elongationDeg().toFloat() }
            MoonFilm(elongation = { angle }, size = size)
        } else {
            PlanetGlobe(id, if (id == "saturn") size * 1.45f else size, turnMillis = if (still) null else 40_000)
        }
    }
}
