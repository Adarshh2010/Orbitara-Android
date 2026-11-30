package com.orbitara.astrology.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.OrbitaraTheme

/**
 * The Pro seal: a filled gold rosette with a paper-coloured tick, shown beside a Pro reader's
 * name (Today's greeting, Profile). The same seal shape as the Verified icon, filled.
 */
@Composable
fun ProBadge(size: Dp = 20.dp, modifier: Modifier = Modifier) {
    val gold = OrbitaraTheme.colors.accentGold
    val paper = OrbitaraTheme.colors.canvas
    val seal = remember {
        PathParser().parsePathString(
            "M3.85 8.62a4 4 0 0 1 4.78-4.77 4 4 0 0 1 6.74 0 4 4 0 0 1 4.78 4.78 4 4 0 0 1 0 6.74 4 4 0 0 1-4.77 4.78 4 4 0 0 1-6.75 0 4 4 0 0 1-4.78-4.77 4 4 0 0 1 0-6.76Z",
        ).toPath()
    }
    val tick = remember { PathParser().parsePathString("M8 12l2.5 2.5L16 9").toPath() }
    Canvas(modifier.size(size).semantics { contentDescription = "Orbitara Pro" }) {
        scale(this.size.width / 24f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(seal, gold)
            drawPath(tick, paper,
                style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
