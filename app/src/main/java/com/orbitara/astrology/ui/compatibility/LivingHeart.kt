package com.orbitara.astrology.ui.compatibility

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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraTitle
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.utils.rememberOnScreen
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/** Gathers gently and glides to rest. */
private val Glide = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
/** Read on the rose in both themes. */
private val Ivory = androidx.compose.ui.graphics.Color(0xFFFAF3EA)
private val Rise = CubicBezierEasing(0.3f, 0.1f, 0.15f, 1f)

/**
 * The match as a heart with something living in it.
 *
 * Two fine gold lines leave the cleft together, one for each person, and meet at the point; then
 * the heart fills from below to their score and the surface keeps moving, slowly, as water does.
 * The number is written once in ink and once in ivory: each shows only on its own side
 * of the waterline. Flat colour throughout, and nothing overshoots.
 */
@Composable
internal fun LivingHeart(score: Int, rose: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    val haptic = rememberHapticFeedback()
    val onScreen = rememberOnScreen()
    val still = motion.reduceMotion
    val trace = remember(score) { Animatable(if (still) 1f else 0f) }
    val fill = remember(score) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(score, onScreen.seen) {
        if (still || !onScreen.seen) return@LaunchedEffect
        trace.animateTo(1f, tween(1900, 200, Glide))
        haptic.play(HapticFeedbackType.Light)
        launch { fill.animateTo(1f, tween(3200, easing = Rise)) }
    }
    val flow: State<Float> = if (!motion.allowAmbientMotion) remember { mutableFloatStateOf(0.18f) } else {
        rememberInfiniteTransition(label = "heart_water").animateFloat(
            0f, 1f, infiniteRepeatable(tween(6500, easing = LinearEasing), RepeatMode.Restart), label = "heart_flow",
        )
    }
    val measurer = rememberTextMeasurer()
    val measure = remember { PathMeasure() }
    val numberStyle = OrbitaraTitle.copy(fontSize = 72.sp, lineHeight = 76.sp, fontFeatureSettings = "lnum, tnum")
    val captionStyle = TodayCaption.copy(fontSize = 13.sp)

    Canvas(
        modifier.size(width = 252.dp, height = 232.dp).then(onScreen.modifier)
            .clearAndSetSemantics { contentDescription = "$score out of 100" },
    ) {
        val inset = 5.dp.toPx()
        val w = size.width - inset * 2
        val h = size.height - inset * 2
        fun p(x: Float, y: Float) = Offset(inset + w * x, inset + h * y)
        // One side from the cleft to the point; the other is its mirror.
        fun side(mirror: Boolean) = Path().apply {
            fun m(x: Float) = if (mirror) 1f - x else x
            val a = p(0.5f, 0.23f); moveTo(a.x, a.y)
            val b1 = p(m(0.44f), 0.07f); val b2 = p(m(0.31f), 0f); val b = p(m(0.22f), 0.015f)
            cubicTo(b1.x, b1.y, b2.x, b2.y, b.x, b.y)
            val d1 = p(m(0.07f), 0.035f); val d2 = p(m(-0.01f), 0.17f); val d = p(m(0.015f), 0.34f)
            cubicTo(d1.x, d1.y, d2.x, d2.y, d.x, d.y)
            val e1 = p(m(0.05f), 0.56f); val e2 = p(m(0.29f), 0.75f); val e = p(0.5f, 1f)
            cubicTo(e1.x, e1.y, e2.x, e2.y, e.x, e.y)
        }
        val left = side(false)
        val right = side(true)
        val whole = Path().apply {
            // Each half closes on the middle line by itself.
            op(Path().apply { addPath(left); close() }, Path().apply { addPath(right); close() }, androidx.compose.ui.graphics.PathOperation.Union)
            // The two halves leave the middle open; joining them to the centre line closes it.
            op(this, centre(p(0.5f, 0.23f), p(0.5f, 1f)), androidx.compose.ui.graphics.PathOperation.Union)
        }

        val amount = score.coerceIn(0, 100) / 100f * fill.value
        val level = inset + h - (h * 0.985f) * amount
        val phase = flow.value * 2f * PI.toFloat()
        // The waves settle as the heart nears full or empty, so the surface never spills.
        val swell = 5.5.dp.toPx() * (sin(PI.toFloat() * amount.coerceIn(0.06f, 0.94f)) * 0.6f + 0.4f)
        fun water(shift: Float, lift: Float) = Path().apply {
            moveTo(0f, size.height)
            lineTo(0f, level)
            var x = 0f
            while (x <= size.width) {
                lineTo(x, level + lift + swell * sin(x / size.width * 2f * PI.toFloat() * 1.35f + phase + shift))
                x += 4f
            }
            lineTo(size.width, size.height)
            close()
        }
        val number = measurer.measure("${(score * fill.value).toInt()}", numberStyle)
        val caption = measurer.measure("out of 100", captionStyle)
        val numberAt = Offset(center.x - number.size.width / 2f, inset + h * 0.43f - number.size.height / 2f)
        val captionAt = Offset(center.x - caption.size.width / 2f, inset + h * 0.63f - caption.size.height / 2f)
        val words = ((trace.value - 0.6f) / 0.4f).coerceIn(0f, 1f)
        drawText(number, color = c.ink, topLeft = numberAt, alpha = words)
        drawText(caption, color = c.inkSecondary, topLeft = captionAt, alpha = words)

        if (fill.value > 0f) {
            val front = water(0f, 0f)
            clipPath(whole) {
                drawPath(water(2.1f, -3.dp.toPx()), rose.copy(alpha = 0.32f))
                drawPath(front, rose)
                clipPath(front) {
                    drawText(number, color = Ivory, topLeft = numberAt)
                    drawText(caption, color = Ivory, topLeft = captionAt)
                }
            }
        }

        val line = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        listOf(left, right).forEach { path ->
            measure.setPath(path, false)
            val length = measure.length
            val shown = Path()
            measure.getSegment(0f, length * trace.value, shown, true)
            drawPath(shown, c.gold, style = line)
            if (trace.value in 0.01f..0.995f) {
                drawCircle(c.gold, 3.dp.toPx(), measure.getPosition(length * trace.value))
            }
        }
    }
}

/** A sliver down the middle, so the two halves of the heart join without a seam. */
private fun centre(top: Offset, bottom: Offset) = Path().apply {
    addRect(androidx.compose.ui.geometry.Rect(Offset(top.x - 1f, top.y), Size(2f, bottom.y - top.y - 2f)))
}
