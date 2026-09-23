package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.utils.LocalMotionPreferences

/**
 * The streak flame: a small hand-drawn flame, printed in two flat inks (ember and gold) with
 * a fine outline, like a woodcut. No gradients, no glow, no particles.
 *
 * Lit, it flickers slowly: the tip leans a little from side to side and the body breathes.
 * Reduce Motion (or a low-power device) holds it still. Unlit, it is the outline alone.
 *
 * [emberCount] is kept so existing call sites still compile; the flame no longer draws embers.
 */
@Composable
fun CosmicStreakFlame(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    isActive: Boolean = true,
    @Suppress("UNUSED_PARAMETER") emberCount: Int = 4,
) {
    val dark = OrbitaraTheme.colors.isDark
    val motion = LocalMotionPreferences.current

    val ember = if (dark) Color(0xFFE08A55) else Color(0xFFB5532A)
    val gold = if (dark) Color(0xFFEBC77E) else Color(0xFFD29A3A)
    val outline = if (dark) Color(0xFFF1D3A8) else Color(0xFF6E3218)
    val dormant = OrbitaraTheme.colors.textMuted

    val lean: State<Float>
    val breathe: State<Float>
    if (isActive && motion.allowAmbientMotion) {
        val t = rememberInfiniteTransition(label = "streak_flame")
        lean = t.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "flame_lean",
        )
        breathe = t.animateFloat(
            initialValue = 0.965f,
            targetValue = 1.03f,
            animationSpec = infiniteRepeatable(tween(1150, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "flame_breathe",
        )
    } else {
        lean = remember { mutableFloatStateOf(0f) }
        breathe = remember { mutableFloatStateOf(1f) }
    }

    Canvas(modifier = modifier.size(size).clearAndSetSemantics { }) {
        val w = this.size.width
        val h = this.size.height
        val line = (w * 0.055f).coerceAtLeast(1.dp.toPx())

        if (!isActive) {
            drawPath(
                flamePath(w, h, lean = 0f, height = 0.9f, inset = 0f),
                color = dormant,
                style = Stroke(width = line, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            return@Canvas
        }

        val l = lean.value
        val b = breathe.value
        val outer = flamePath(w, h, lean = l, height = b, inset = 0f)
        drawPath(outer, color = ember)
        drawPath(flamePath(w, h, lean = -l * 0.6f, height = b * 0.62f, inset = 0.24f), color = gold)
        drawPath(outer, color = outline, style = Stroke(width = line, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawEngravedStrokes(w, h, l, outline, line * 0.8f)
    }
}

/**
 * A flame silhouette: rounded base, a waist, and a tip that leans by [lean] (-1..1).
 * [height] scales the flame from its base; [inset] narrows it (0 = full width).
 */
private fun flamePath(w: Float, h: Float, lean: Float, height: Float, inset: Float): Path {
    val base = h * 0.94f
    val cx = w / 2f
    val half = w * 0.40f * (1f - inset)
    val tall = h * 0.86f * height
    val tipX = cx + lean * w * 0.07f
    val tipY = base - tall
    return Path().apply {
        moveTo(cx, base)
        // Left side: round belly, then in to the tip.
        cubicTo(cx - half * 1.05f, base, cx - half * 1.15f, base - tall * 0.42f, cx - half * 0.55f, base - tall * 0.66f)
        cubicTo(cx - half * 0.20f, base - tall * 0.80f, tipX - half * 0.05f, base - tall * 0.88f, tipX, tipY)
        // Right side: a small secondary tongue on the way down.
        cubicTo(tipX + half * 0.30f, base - tall * 0.78f, cx + half * 0.95f, base - tall * 0.70f, cx + half * 0.78f, base - tall * 0.46f)
        cubicTo(cx + half * 1.20f, base - tall * 0.30f, cx + half * 1.00f, base, cx, base)
        close()
    }
}

/** Two short curved hatch lines on the belly: the engraver's shading. */
private fun DrawScope.drawEngravedStrokes(w: Float, h: Float, lean: Float, color: Color, width: Float) {
    val cx = w / 2f
    val shift = lean * w * 0.02f
    val a = Path().apply {
        moveTo(cx - w * 0.24f + shift, h * 0.70f)
        quadraticTo(cx - w * 0.22f + shift, h * 0.82f, cx - w * 0.10f, h * 0.87f)
    }
    val b = Path().apply {
        moveTo(cx - w * 0.16f + shift, h * 0.58f)
        quadraticTo(cx - w * 0.19f + shift, h * 0.66f, cx - w * 0.15f, h * 0.72f)
    }
    val stroke = Stroke(width = width, cap = StrokeCap.Round)
    drawPath(a, color = color.copy(alpha = 0.55f), style = stroke)
    drawPath(b, color = color.copy(alpha = 0.40f), style = stroke)
}
