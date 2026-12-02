package com.orbitara.astrology.ui.components

import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.runtime.remember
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
 *
 * [drawn] runs 0 to 1 when it is being made in front of the reader: the edge is traced, the gold
 * fills it, the tick is written. At rest it is always whole.
 */
@Composable
fun ProSeal(size: Dp = 20.dp, modifier: Modifier = Modifier, drawn: () -> Float = { 1f }) {
    val c = rememberTodayColors()
    val paper = OrbitaraTheme.colors.canvas
    val measure = remember { PathMeasure() }
    Canvas(modifier.size(size).semantics { contentDescription = "Orbitara Pro" }) {
        val t = drawn().coerceIn(0f, 1f)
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
        val tick = Path().apply {
            moveTo(center.x - r * 0.36f, center.y + r * 0.02f)
            lineTo(center.x - r * 0.08f, center.y + r * 0.30f)
            lineTo(center.x + r * 0.40f, center.y - r * 0.26f)
        }
        fun part(of: Path, amount: Float): Path {
            if (amount >= 1f) return of
            measure.setPath(of, false)
            return Path().also { measure.getSegment(0f, measure.length * amount, it, true) }
        }
        val edge = (t / 0.5f).coerceIn(0f, 1f)
        val fill = ((t - 0.38f) / 0.3f).coerceIn(0f, 1f)
        val write = ((t - 0.66f) / 0.34f).coerceIn(0f, 1f)
        if (fill < 1f && edge > 0f) drawPath(part(rosette, edge), c.gold, style = Stroke(width = r * 0.05f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (fill > 0f) drawPath(rosette, c.gold, alpha = fill)
        if (write > 0f) drawPath(part(tick, write), paper, style = Stroke(width = r * 0.17f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
