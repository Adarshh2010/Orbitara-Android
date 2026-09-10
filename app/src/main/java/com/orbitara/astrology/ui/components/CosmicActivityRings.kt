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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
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

            // Draw Active Rings with Ambient Glow & Luminous Head Caps
            val startAngle = -90f

            fun drawCosmicRing(
                radius: Float,
                animatedProgress: Float,
                baseColor: Color,
                highlightColor: Color
            ) {
                if (animatedProgress <= 0.005f) return
                val sweep = (360f * animatedProgress).coerceIn(0f, 360f)
                val rectTopLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2, radius * 2)

                // 1. Ambient photon glow under-pass
                drawArc(
                    color = highlightColor.copy(alpha = 0.22f),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = rectTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW * 1.7f, cap = StrokeCap.Round)
                )

                // 2. Radiant directional gradient across trajectory
                val headAngleRad = Math.toRadians((startAngle + sweep).toDouble())
                val headX = center.x + radius * cos(headAngleRad).toFloat()
                val headY = center.y + radius * sin(headAngleRad).toFloat()

                val gradient = Brush.linearGradient(
                    colors = listOf(baseColor, highlightColor),
                    start = Offset(center.x, center.y - radius),
                    end = Offset(headX, headY)
                )

                drawArc(
                    brush = gradient,
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = rectTopLeft,
                    size = arcSize,
                    style = activeStroke
                )

                // 3. Illuminated Leading Head Cap
                if (animatedProgress > 0.02f) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.90f),
                        radius = strokeW * 0.28f,
                        center = Offset(headX, headY)
                    )
                }
            }

            drawCosmicRing(
                radius = radiusLove,
                animatedProgress = animatedLove.value,
                baseColor = EnergyLove,
                highlightColor = Color(0xFFFF7597)
            )

            drawCosmicRing(
                radius = radiusMind,
                animatedProgress = animatedMind.value,
                baseColor = EnergyMind,
                highlightColor = Color(0xFF80D8FF)
            )

            drawCosmicRing(
                radius = radiusCareer,
                animatedProgress = animatedCareer.value,
                baseColor = EnergyCareer,
                highlightColor = Color(0xFFFFE57F)
            )
        }
    }
}
