package com.orbitara.astrology.ui.compatibility

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.orbitara.astrology.theme.CosmicMotion
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The moment between "Check" and the reading.
 *
 * Two orbits, one per person, the same two-circle mark as the Together highlight: each traces
 * itself from the top (yours clockwise, theirs the other way), they draw together until they
 * share a stretch of sky, a light tick lands as they lock, and that shared lens fills with gold.
 * Then the reading arrives. Under two seconds, and a tap skips it.
 *
 * The reading itself is instant; this is a pause, not a progress bar, so it claims no work it
 * is not doing (no "analysing 10,000 data points"). It plays only after Check: a restored screen
 * goes straight to the reading, and reduce-motion never shows it.
 */
@Composable
internal fun MatchRitual(
    yourSign: String,
    theirSign: String,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val haptic = rememberHapticFeedback()
    val finish by rememberUpdatedState(onDone)
    val trace = remember { Animatable(0f) }
    val meet = remember { Animatable(0f) }
    val lens = remember { Animatable(0f) }
    val words = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { words.animateTo(1f, tween(CosmicMotion.Deliberate, easing = CosmicMotion.StandardDecelerate)) }
        trace.animateTo(1f, tween(720, easing = CosmicMotion.Emphasized))
        meet.animateTo(1f, tween(560, easing = CosmicMotion.EmphasizedDecelerate))
        haptic.play(HapticFeedbackType.Light)
        lens.animateTo(1f, tween(CosmicMotion.Standard + 60, easing = CosmicMotion.StandardDecelerate))
        delay(240)
        finish()
    }

    Column(
        modifier
            .fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { finish() }
            .padding(vertical = 36.dp)
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = "Reading $yourSign with $theirSign"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(width = 260.dp, height = 176.dp)) {
            val r = size.height * 0.34f
            val mid = Offset(size.width / 2f, size.height / 2f)
            // Apart they just touch at the centre; together they overlap by a third.
            val offset = lerp(r * 1.18f, r * 0.62f, meet.value)
            val yours = Offset(mid.x - offset, mid.y)
            val theirs = Offset(mid.x + offset, mid.y)
            val stroke = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
            val box = Size(r * 2f, r * 2f)

            if (lens.value > 0f) {
                val shared = Path().apply {
                    op(
                        Path().apply { addOval(Rect(yours, r)) },
                        Path().apply { addOval(Rect(theirs, r)) },
                        PathOperation.Intersect,
                    )
                }
                drawPath(shared, c.gold.copy(alpha = 0.22f * lens.value))
            }
            drawArc(c.ink, -90f, 360f * trace.value, false, yours - Offset(r, r), box, style = stroke)
            drawArc(c.ink, -90f, -360f * trace.value, false, theirs - Offset(r, r), box, style = stroke)

            // The pen point at the end of each trace, gone once the circle closes.
            if (trace.value in 0.01f..0.99f) {
                val a = Math.toRadians((-90.0 + 360.0 * trace.value))
                val b = Math.toRadians((-90.0 - 360.0 * trace.value))
                val dot = 2.6.dp.toPx()
                drawCircle(c.ink, dot, Offset(yours.x + r * Math.cos(a).toFloat(), yours.y + r * Math.sin(a).toFloat()))
                drawCircle(c.ink, dot, Offset(theirs.x + r * Math.cos(b).toFloat(), theirs.y + r * Math.sin(b).toFloat()))
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            "$yourSign and $theirSign",
            style = OrbitaraRitual.copy(fontSize = 24.sp, lineHeight = 32.sp),
            color = c.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer { alpha = words.value; translationY = (1f - words.value) * 8.dp.toPx() },
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Where your two skies overlap",
            style = TodayCaption,
            color = c.inkMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer { alpha = words.value * lerp(0.4f, 1f, lens.value) },
        )
    }
}
