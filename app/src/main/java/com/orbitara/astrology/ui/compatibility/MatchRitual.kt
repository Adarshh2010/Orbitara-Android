package com.orbitara.astrology.ui.compatibility

import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.animation.Crossfade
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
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

/**
 * The moment between "Check" and the reading, about six seconds, told in four true lines.
 *
 * Two orbits, one per person, the same two-circle mark as the Together highlight. Yours traces
 * itself ("Your Sun in Leo"), then theirs, the other way round ("Their Sun in Pisces"); they draw
 * together ("Fire meets water"); a light tick lands as they lock, and the stretch of sky they
 * share fills with gold ("Leo and Pisces", "Where your two skies overlap"). Then the reading.
 *
 * The reading itself is instant, so every line here is a fact about the two people, not a claim
 * of work ("analysing 10,000 data points"). A tap skips it at any point. It plays only after
 * Check: a restored screen goes straight to the reading, and reduce-motion never shows it.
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
    val yourTrace = remember { Animatable(0f) }
    val theirTrace = remember { Animatable(0f) }
    val meet = remember { Animatable(0f) }
    val lens = remember { Animatable(0f) }
    var step by remember { mutableIntStateOf(0) }

    val lines = remember(yourSign, theirSign) {
        fun element(sign: String) = com.orbitara.astrology.data.zodiacSigns
            .firstOrNull { it.name.equals(sign, ignoreCase = true) }?.element?.lowercase()
        val a = element(yourSign)
        val b = element(theirSign)
        listOf(
            "Your Sun in $yourSign",
            "Their Sun in $theirSign",
            when {
                a == null || b == null -> "Two skies, side by side"
                a == b -> "Both $a signs"
                else -> "${a.replaceFirstChar { it.uppercase() }} meets $b"
            },
            "$yourSign and $theirSign",
        )
    }

    LaunchedEffect(Unit) {
        // 0.0 to 1.4 s: your orbit.
        yourTrace.animateTo(1f, tween(1400, easing = CosmicMotion.Emphasized))
        // 1.4 to 2.8 s: theirs.
        step = 1
        theirTrace.animateTo(1f, tween(1400, easing = CosmicMotion.Emphasized))
        // 2.8 to 4.2 s: they draw together and lock.
        step = 2
        meet.animateTo(1f, tween(1400, easing = CosmicMotion.EmphasizedDecelerate))
        haptic.play(HapticFeedbackType.Light)
        // 4.2 to 5.0 s: the shared sky fills; then a moment to read it.
        step = 3
        lens.animateTo(1f, tween(800, easing = CosmicMotion.StandardDecelerate))
        delay(800)
        finish()
    }

    Column(
        modifier
            .fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { finish() }
            .padding(vertical = 36.dp)
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = "$yourSign and $theirSign: where your two skies overlap"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val yourPlate = ritualPlate(yourSign)
        val theirPlate = ritualPlate(theirSign)
        Canvas(Modifier.size(width = 300.dp, height = 204.dp)) {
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
            // Each person's constellation comes up inside their circle as it is drawn, and travels
            // with it when the two draw together.
            fun plate(painter: androidx.compose.ui.graphics.painter.Painter?, at: Offset, amount: Float) {
                if (painter == null || amount <= 0f) return
                val fit = r * 1.45f
                val ratio = painter.intrinsicSize.let { if (it.height > 0f) it.width / it.height else 1f }
                val w = if (ratio >= 1f) fit else fit * ratio
                val h = if (ratio >= 1f) fit / ratio else fit
                translate(at.x - w / 2f, at.y - h / 2f) {
                    with(painter) {
                        draw(Size(w, h), alpha = 0.8f * amount, colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(c.ink))
                    }
                }
            }
            plate(yourPlate, yours, yourTrace.value)
            plate(theirPlate, theirs, theirTrace.value)
            drawArc(c.ink, -90f, 360f * yourTrace.value, false, yours - Offset(r, r), box, style = stroke)
            drawArc(c.ink, -90f, -360f * theirTrace.value, false, theirs - Offset(r, r), box, style = stroke)

            // The pen point at the end of each trace, gone once its circle closes.
            val dot = 2.6.dp.toPx()
            if (yourTrace.value in 0.01f..0.99f) {
                val a = Math.toRadians(-90.0 + 360.0 * yourTrace.value)
                drawCircle(c.ink, dot, Offset(yours.x + r * Math.cos(a).toFloat(), yours.y + r * Math.sin(a).toFloat()))
            }
            if (theirTrace.value in 0.01f..0.99f) {
                val b = Math.toRadians(-90.0 - 360.0 * theirTrace.value)
                drawCircle(c.ink, dot, Offset(theirs.x + r * Math.cos(b).toFloat(), theirs.y + r * Math.sin(b).toFloat()))
            }
        }
        Spacer(Modifier.height(20.dp))
        Crossfade(
            targetState = step,
            animationSpec = tween(CosmicMotion.Deliberate, easing = CosmicMotion.StandardDecelerate),
            label = "match_ritual_line",
        ) { i ->
            Text(
                lines[i],
                style = OrbitaraRitual.copy(fontSize = 24.sp, lineHeight = 32.sp),
                color = c.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Where your two skies overlap",
            style = TodayCaption,
            color = c.inkMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer { alpha = lens.value },
        )
    }
}

@Composable
private fun ritualPlate(sign: String): androidx.compose.ui.graphics.painter.Painter? {
    val plate = com.orbitara.astrology.ui.components.sky.SkyPlate.forSign(sign) ?: return null
    return androidx.compose.ui.res.painterResource(if (rememberTodayColors().isDark) plate.night else plate.day)
}
