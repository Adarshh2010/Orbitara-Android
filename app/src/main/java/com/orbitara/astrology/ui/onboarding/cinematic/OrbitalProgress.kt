package com.orbitara.astrology.ui.onboarding.cinematic

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

/**
 * Progress told as a journey: a shallow arc of the sky with one small planet travelling along it.
 *
 * Replaces a linear bar. Each step is a faint star on the arc; stars behind the planet are lit.
 * Announced to TalkBack as "Step n of m" with proper range semantics.
 */
@Composable
fun OrbitalProgress(
    step: Int,
    steps: Int,
    modifier: Modifier = Modifier,
) {
    val reduce = LocalMotionPreferences.current.reduceMotion
    val target = if (steps > 1) step.coerceIn(0, steps - 1) / (steps - 1f) else 1f
    val progress = animateFloatAsState(
        targetValue = target,
        animationSpec = if (reduce) snap() else OrbitaraMotion.celestial(),
        label = "orbital_progress",
    )

    Canvas(
        modifier = modifier
            .height(22.dp)
            .semantics {
                contentDescription = "Step ${step + 1} of $steps"
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = (step + 1).toFloat(),
                    range = 1f..steps.toFloat(),
                )
            },
    ) {
        val gold = AccentGold
        val muted = LabelSecondary
        val w = size.width
        val radius = w * 1.35f
        val center = Offset(w / 2f, radius + size.height * 0.3f)
        val half = asin((w / 2f) / radius)
        val startRad = (-PI / 2 - half).toFloat()
        val sweepRad = (2 * half).toFloat()
        val toDeg = (180.0 / PI).toFloat()

        fun point(f: Float): Offset {
            val a = startRad + sweepRad * f
            return Offset(center.x + radius * cos(a), center.y + radius * sin(a))
        }

        val arcTopLeft = Offset(center.x - radius, center.y - radius)
        val arcSize = Size(radius * 2f, radius * 2f)
        drawArc(
            color = muted.copy(alpha = 0.28f),
            startAngle = startRad * toDeg,
            sweepAngle = sweepRad * toDeg,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
        )
        val p = progress.value
        drawArc(
            color = gold.copy(alpha = 0.75f),
            startAngle = startRad * toDeg,
            sweepAngle = sweepRad * toDeg * p,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round),
        )

        if (steps > 1) {
            for (i in 0 until steps) {
                val f = i / (steps - 1f)
                val lit = f <= p + 0.001f
                drawCircle(
                    color = if (lit) gold else muted.copy(alpha = 0.4f),
                    radius = (if (lit) 1.9f else 1.5f).dp.toPx(),
                    center = point(f),
                )
            }
        }

        val planet = point(p)
        val glow = 9.dp.toPx()
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(gold.copy(alpha = 0.45f), Color.Transparent),
                center = planet,
                radius = glow,
            ),
            radius = glow,
            center = planet,
        )
        drawCircle(color = gold, radius = 3.6.dp.toPx(), center = planet)
    }
}
