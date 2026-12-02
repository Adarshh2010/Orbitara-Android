package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.OrbitaraTitle
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberOnScreen
import kotlin.math.PI
import kotlin.math.sin

/**
 * A small round of water that rises to [value] (0 to 1) and keeps moving, with its percentage
 * written above and below the waterline. [order] staggers a row of them. The same idea as the
 * match's heart; flat colour, nothing overshoots.
 */
@Composable
internal fun WaterCircle(value: Float, colour: Color, size: Dp, order: Int = 0, modifier: Modifier = Modifier) {
    val ink = OrbitaraTheme.colors.textPrimary
    // By night the pastel would glow like candy: the water is its deep shade, and the rim keeps the light one.
    val dark = OrbitaraTheme.colors.isDark
    val paper = if (dark) ink else OrbitaraTheme.colors.canvas
    val deep = if (dark) androidx.compose.ui.graphics.lerp(colour, OrbitaraTheme.colors.canvas, 0.5f) else colour
    val motion = LocalMotionPreferences.current
    val onScreen = rememberOnScreen()
    val rise = remember(value) { Animatable(if (motion.reduceMotion) 1f else 0f) }
    LaunchedEffect(value, onScreen.seen) {
        if (!motion.reduceMotion && onScreen.seen) rise.animateTo(1f, tween(2200, 150 + order * 140, CubicBezierEasing(0.3f, 0.1f, 0.15f, 1f)))
    }
    val flow: State<Float> = if (!motion.allowAmbientMotion) remember { mutableFloatStateOf(0.2f) } else {
        rememberInfiniteTransition(label = "water").animateFloat(
            0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Restart), label = "water_flow",
        )
    }
    val measurer = rememberTextMeasurer()
    val style = OrbitaraTitle.copy(fontSize = 18.sp, lineHeight = 22.sp, fontFeatureSettings = "lnum, tnum")
    Canvas(modifier.size(size).then(onScreen.modifier).clearAndSetSemantics { }) {
        val r = this.size.minDimension / 2f - 1.2.dp.toPx()
        val disc = Path().apply { addOval(Rect(center, r)) }
        val amount = value.coerceIn(0f, 1f) * rise.value
        val level = center.y + r - 2f * r * amount
        val swell = 2.4.dp.toPx() * (0.35f + 0.65f * sin(PI.toFloat() * amount.coerceIn(0.05f, 0.95f)))
        val phase = flow.value * 2f * PI.toFloat() + order * 1.3f
        fun water(shift: Float, lift: Float) = Path().apply {
            moveTo(0f, this@Canvas.size.height)
            lineTo(0f, level)
            var x = 0f
            while (x <= this@Canvas.size.width) {
                lineTo(x, level + lift + swell * sin(x / this@Canvas.size.width * 2f * PI.toFloat() * 1.1f + phase + shift))
                x += 3f
            }
            lineTo(this@Canvas.size.width, this@Canvas.size.height)
            close()
        }
        val number = measurer.measure("${(value * 100f * rise.value + 0.5f).toInt()}", style)
        val at = Offset(center.x - number.size.width / 2f, center.y - number.size.height / 2f)
        drawText(number, color = ink, topLeft = at)
        val front = water(0f, 0f)
        clipPath(disc) {
            drawPath(water(2.1f, -1.6.dp.toPx()), deep.copy(alpha = 0.4f))
            drawPath(front, deep)
            clipPath(front) { drawText(number, color = paper, topLeft = at) }
        }
        drawCircle(colour, r, center, style = Stroke(1.2.dp.toPx()))
    }
}
