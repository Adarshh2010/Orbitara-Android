package com.orbitara.astrology.ui.premium

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Where the next paywall opening came from, in window pixels. Set by the Profile Pro block just
 * before it opens the paywall; read once by the overlay host and cleared.
 */
object PaywallReveal {
    val origin = mutableStateOf<Offset?>(null)
}

private data class Star(val angle: Float, val start: Float, val size: Float, val twinkle: Float)

/**
 * Opens [content] as a circle widening from [origin], with a few stars streaming past from the
 * same point: a short move forward into the sky, then the page. Drawn in the theme's own inks
 * (gold on night, ink on parchment), so it reads in both. Reduced motion shows the page at once.
 */
@Composable
fun UniverseReveal(origin: Offset, onDone: () -> Unit, content: @Composable () -> Unit) {
    val c = rememberTodayColors()
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val progress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val stars = remember {
        val random = java.util.Random(7L)
        List(90) {
            Star(
                angle = random.nextFloat() * (2f * Math.PI.toFloat()),
                start = 0.04f + random.nextFloat() * 0.5f,
                size = 0.6f + random.nextFloat() * 1.6f,
                twinkle = random.nextFloat(),
            )
        }
    }
    LaunchedEffect(Unit) {
        if (!reduceMotion) progress.animateTo(1f, tween(900, easing = CubicBezierEasing(0.3f, 0.0f, 0.15f, 1f)))
        onDone()
    }
    val p = progress.value
    val starInk = if (c.isDark) c.gold else c.ink

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().drawWithContent {
                if (p >= 1f) {
                    drawContent()
                } else {
                    val far = maxOf(
                        hypot(origin.x, origin.y), hypot(size.width - origin.x, origin.y),
                        hypot(origin.x, size.height - origin.y), hypot(size.width - origin.x, size.height - origin.y),
                    )
                    val r = far * p
                    clipPath(Path().apply { addOval(Rect(origin, r)) }) { this@drawWithContent.drawContent() }
                }
            },
        ) { content() }

        if (p < 1f) {
            Canvas(Modifier.fillMaxSize()) {
                val reach = maxOf(size.width, size.height)
                // Stars stream outward from the tap, faster as they near the edge.
                stars.forEach { s ->
                    val d = reach * (s.start + p * p * (0.9f + s.start))
                    val pos = Offset(origin.x + cos(s.angle) * d, origin.y + sin(s.angle) * d)
                    val fade = (1f - p) * (0.45f + 0.55f * s.twinkle)
                    drawCircle(starInk.copy(alpha = fade.coerceIn(0f, 1f)), (s.size + p * 1.8f) * density, pos)
                }
                // The edge of the opening, a hairline of gold that fades as it widens.
                val far = hypot(maxOf(origin.x, size.width - origin.x), maxOf(origin.y, size.height - origin.y))
                drawCircle(c.gold.copy(alpha = (1f - p) * 0.8f), far * p, origin, style = Stroke(1.2f * density))
            }
        }
    }
}
