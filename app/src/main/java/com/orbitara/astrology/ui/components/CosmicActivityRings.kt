package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.utils.SemanticLabels
import com.orbitara.astrology.theme.CosmicMotion
import com.orbitara.astrology.theme.EnergyCareer
import com.orbitara.astrology.theme.EnergyLove
import com.orbitara.astrology.theme.EnergyMind

private val bgEnergyLove = EnergyLove.copy(alpha = 0.2f)
private val bgEnergyMind = EnergyMind.copy(alpha = 0.2f)
private val bgEnergyCareer = EnergyCareer.copy(alpha = 0.2f)

@Composable
fun CosmicActivityRings(
    loveScore: Float, // 0f to 1f
    mindScore: Float, // 0f to 1f
    careerScore: Float, // 0f to 1f
    modifier: Modifier = Modifier,
    ringWidth: Dp = 8.dp,
    spacing: Dp = 2.dp
) {
    val animatedLove = remember { Animatable(0f) }
    val animatedMind = remember { Animatable(0f) }
    val animatedCareer = remember { Animatable(0f) }

    LaunchedEffect(loveScore, mindScore, careerScore) {
        launch {
            animatedLove.animateTo(
                loveScore,
                tween(CosmicMotion.Deliberate, easing = FastOutSlowInEasing),
            )
        }
        launch {
            animatedMind.animateTo(
                mindScore,
                tween(CosmicMotion.Deliberate, delayMillis = 80, easing = FastOutSlowInEasing),
            )
        }
        launch {
            animatedCareer.animateTo(
                careerScore,
                tween(CosmicMotion.Deliberate, delayMillis = 160, easing = FastOutSlowInEasing),
            )
        }
    }

    val ringsDescription = remember(loveScore, mindScore, careerScore) {
        listOf(
            SemanticLabels.energyRing("Love", loveScore),
            SemanticLabels.energyRing("Mind", mindScore),
            SemanticLabels.energyRing("Career", careerScore),
        ).joinToString(". ")
    }

    Box(
        modifier = modifier
            .size(100.dp)
            .semantics(mergeDescendants = true) { contentDescription = ringsDescription },
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val strokeW = ringWidth.toPx()
            val space = spacing.toPx()
            val center = Offset(size.width / 2, size.height / 2)

            // Reused pre-allocated strokes for zero GC pressure
            val trackStroke = Stroke(width = strokeW)
            val activeStroke = Stroke(width = strokeW, cap = StrokeCap.Round)

            // Background Rings
            val radiusLove = (size.width / 2) - (strokeW / 2)
            val radiusMind = radiusLove - strokeW - space
            val radiusCareer = radiusMind - strokeW - space

            // Draw Background Tracks
            drawCircle(color = bgEnergyLove, radius = radiusLove, center = center, style = trackStroke)
            drawCircle(color = bgEnergyMind, radius = radiusMind, center = center, style = trackStroke)
            drawCircle(color = bgEnergyCareer, radius = radiusCareer, center = center, style = trackStroke)

            // Draw Active Rings
            val startAngle = -90f
            drawArc(
                color = EnergyLove,
                startAngle = startAngle,
                sweepAngle = 360f * animatedLove.value,
                useCenter = false,
                topLeft = Offset(center.x - radiusLove, center.y - radiusLove),
                size = Size(radiusLove * 2, radiusLove * 2),
                style = activeStroke
            )

            drawArc(
                color = EnergyMind,
                startAngle = startAngle,
                sweepAngle = 360f * animatedMind.value,
                useCenter = false,
                topLeft = Offset(center.x - radiusMind, center.y - radiusMind),
                size = Size(radiusMind * 2, radiusMind * 2),
                style = activeStroke
            )

            drawArc(
                color = EnergyCareer,
                startAngle = startAngle,
                sweepAngle = 360f * animatedCareer.value,
                useCenter = false,
                topLeft = Offset(center.x - radiusCareer, center.y - radiusCareer),
                size = Size(radiusCareer * 2, radiusCareer * 2),
                style = activeStroke
            )
        }
    }
}
