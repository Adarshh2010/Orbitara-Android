package com.orbitara.astrology.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import kotlin.math.cos
import kotlin.math.sin

/**
 * The Pro seal: a gold rosette with a tick, beside a Pro reader's name on Today and Profile.
 * iOS: ProBadge (SF Symbol checkmark.seal.fill in the same gold). Twelve soft scallops, the
 * page's paper for the tick, no glow.
 */
@Composable
fun ProSeal(size: Dp = 20.dp, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    val paper = OrbitaraTheme.colors.canvas
    Canvas(modifier.size(size).semantics { contentDescription = "Orbitara Pro" }) {
        val r = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val points = 12
        val rosette = Path().apply {
            for (i in 0..points * 8) {
                val a = (i.toFloat() / (points * 8)) * 2f * Math.PI.toFloat() - Math.PI.toFloat() / 2f
                val wave = 1f - 0.085f * (1f - cos(a * points).toFloat()) / 2f
                val x = center.x + r * wave * cos(a)
                val y = center.y + r * wave * sin(a)
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(rosette, c.gold)
        val tick = Path().apply {
            moveTo(center.x - r * 0.36f, center.y + r * 0.02f)
            lineTo(center.x - r * 0.08f, center.y + r * 0.30f)
            lineTo(center.x + r * 0.40f, center.y - r * 0.26f)
        }
        drawPath(tick, paper, style = Stroke(width = r * 0.17f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
