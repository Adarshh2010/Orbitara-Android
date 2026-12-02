package com.orbitara.astrology.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberOnScreen
import com.orbitara.astrology.utils.rememberVisibleLoop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A palmist's plate of the 1600s (engraved by F. H. van Houe; public domain) in
 * the page's own ink. The life, head and heart lines are traced in gold over the printed ones,
 * one after another, and then a point of gold keeps travelling along them.
 */
@Composable
internal fun LivingPalm(width: Dp, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    val context = LocalContext.current.applicationContext
    val reduce = LocalMotionPreferences.current.reduceMotion
    val onScreen = rememberOnScreen()
    val plate by produceState<ImageBitmap?>(null) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.assets.open("photos/palm.webp").use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull()
        }
    }
    val ink = remember { Animatable(if (reduce) 1f else 0f) }
    val trace = remember { Animatable(if (reduce) 3f else 0f) }
    LaunchedEffect(plate != null, onScreen.seen) {
        if (plate == null || !onScreen.seen || reduce) return@LaunchedEffect
        ink.animateTo(1f, tween(1200))
        // Life, then head, then heart, each drawn at a hand's own pace.
        for (line in 1..3) trace.animateTo(line.toFloat(), tween(1500, easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)))
    }
    val travel = rememberVisibleLoop(12_000, still = 0f)
    val measure = remember { PathMeasure() }
    Canvas(
        modifier.width(width).aspectRatio(820f / 1304f).then(onScreen.modifier).then(travel.modifier)
            .clearAndSetSemantics { contentDescription = "An engraved palm with its life, head and heart lines" },
    ) {
        plate?.let {
            drawImage(
                it, dstSize = IntSize(size.width.toInt(), size.height.toInt()), alpha = 0.92f * ink.value,
                colorFilter = ColorFilter.tint(c.ink), filterQuality = FilterQuality.High,
            )
        }
        fun at(x: Float, y: Float) = Offset(size.width * x / 650f, size.height * y / 1034f)
        fun line(start: Offset, curves: List<Offset>) = Path().apply {
            moveTo(start.x, start.y)
            for (i in curves.indices step 3) cubicTo(curves[i].x, curves[i].y, curves[i + 1].x, curves[i + 1].y, curves[i + 2].x, curves[i + 2].y)
        }
        val lines = listOf(
            line(at(442f, 548f), listOf(at(350f, 560f), at(262f, 610f), at(246f, 700f), at(238f, 770f), at(248f, 850f), at(268f, 916f))),
            line(at(420f, 518f), listOf(at(310f, 556f), at(170f, 602f), at(42f, 642f))),
            line(at(326f, 460f), listOf(at(280f, 530f), at(190f, 572f), at(42f, 563f))),
        )
        lines.forEachIndexed { n, path ->
            val amount = (trace.value - n).coerceIn(0f, 1f)
            if (amount <= 0f) return@forEachIndexed
            measure.setPath(path, false)
            val drawn = Path().also { measure.getSegment(0f, measure.length * amount, it, true) }
            drawPath(drawn, c.gold, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
            if (amount in 0.01f..0.99f) drawCircle(c.gold, 3.6.dp.toPx(), measure.getPosition(measure.length * amount))
        }
        if (trace.value >= 3f && !reduce) {
            val turn = travel.value * 3f
            val n = turn.toInt().coerceIn(0, 2)
            measure.setPath(lines[n], false)
            drawCircle(c.gold, 3.6.dp.toPx(), measure.getPosition(measure.length * (turn - n)))
        }
    }
}
