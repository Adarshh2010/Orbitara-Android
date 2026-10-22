package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * The iOS activity indicator, in place of Material's spinning arc: eight rounded spokes whose
 * opacity steps round the clock, one spoke every 1/8 of a second, as UIActivityIndicatorView
 * draws it. With Reduce Motion on it holds still.
 *
 * The parameters mirror Material's CircularProgressIndicator so call sites swap one-for-one;
 * [strokeWidth], [trackColor] and [strokeCap] are accepted and ignored: the spokes take their
 * weight from the indicator's size, as Apple's do.
 */
@Composable
fun ActivityIndicator(
    modifier: Modifier = Modifier.size(20.dp),
    color: Color = rememberTodayColors().inkSecondary,
    @Suppress("UNUSED_PARAMETER") strokeWidth: Dp = 2.dp,
    @Suppress("UNUSED_PARAMETER") trackColor: Color = Color.Transparent,
    @Suppress("UNUSED_PARAMETER") strokeCap: StrokeCap = StrokeCap.Round,
) {
    val still = LocalMotionPreferences.current.reduceMotion
    val step = if (still) 0 else {
        val turn by rememberInfiniteTransition(label = "activity").animateFloat(
            initialValue = 0f,
            targetValue = 8f,
            animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart),
            label = "activity_step",
        )
        floor(turn).toInt() % 8
    }
    Canvas(modifier.semantics { contentDescription = "Loading" }) {
        val r = size.minDimension / 2f
        val inner = r * 0.44f
        val outer = r * 0.94f
        val w = r * 0.19f
        val c = Offset(size.width / 2f, size.height / 2f)
        for (i in 0 until 8) {
            // The leading spoke is darkest; the seven behind it fade.
            val age = (step - i + 8) % 8
            val alpha = 1f - age * 0.105f
            val a = Math.toRadians(i * 45.0 - 90.0)
            val dx = cos(a).toFloat()
            val dy = sin(a).toFloat()
            drawLine(
                color = color.copy(alpha = color.alpha * alpha.coerceIn(0.2f, 1f)),
                start = Offset(c.x + dx * inner, c.y + dy * inner),
                end = Offset(c.x + dx * (outer - w / 2), c.y + dy * (outer - w / 2)),
                strokeWidth = w,
                cap = StrokeCap.Round,
            )
        }
    }
}
