package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom Cosmic Pull-To-Refresh Box designed with a handcrafted Astrolabe Canvas indicator.
 *
 * Inspired by the high-craft minimalist aesthetics of Co-Star and sacred astrological geometry,
 * this replaces standard circular loading spinners with an intricate armillary astrolabe featuring:
 * - Concentric counter-rotating orbital rings
 * - Celestial coordinate tick marks (Ascendant, Midheaven, Descendant, Imum Coeli)
 * - Orbiting planetary beads (Sun, Moon, Star nodes)
 * - A radiant breathing 4-pointed celestial diamond star core
 * - Sensory haptic confirmation when celestial alignment is reached
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrbitaraPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    state: PullToRefreshState = rememberPullToRefreshState(),
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        state = state,
        contentAlignment = contentAlignment,
        indicator = {
            OrbitaraRefreshIndicator(
                state = state,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        },
        content = content
    )
}

/**
 * Handcrafted Canvas Astrolabe Indicator for Pull-To-Refresh.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrbitaraRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    val distanceFraction = state.distanceFraction

    // Tactile haptic feedback when drag threshold is crossed
    var hasTriggeredHaptic by remember { mutableStateOf(false) }
    LaunchedEffect(distanceFraction, isRefreshing) {
        if (distanceFraction >= 1.0f && !hasTriggeredHaptic && !isRefreshing) {
            haptic.play(HapticFeedbackType.Medium)
            hasTriggeredHaptic = true
        } else if (distanceFraction < 0.2f && !isRefreshing) {
            hasTriggeredHaptic = false
        }
    }

    // Motion & Rotation States
    val infiniteTransition = rememberInfiniteTransition(label = "AstrolabeCosmicMotion")

    val spinningOuterRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "SpinningOuter"
    )

    val spinningMiddleRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "SpinningMiddle"
    )

    val corePulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "CorePulseAlpha"
    )

    val corePulseScale by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "CorePulseScale"
    )

    // Pull Progress mapping
    val pullProgress = distanceFraction.coerceIn(0f, 1.3f)
    val isVisible = isRefreshing || pullProgress > 0.03f

    if (!isVisible) return

    val currentAlpha = if (isRefreshing) 1f else (pullProgress * 1.6f).coerceIn(0f, 1f)
    val currentScale = if (isRefreshing) 1f else (0.55f + pullProgress * 0.45f).coerceIn(0.55f, 1.08f)
    val outerRotation = if (isRefreshing) spinningOuterRotation else (pullProgress * 220f)
    val middleRotation = if (isRefreshing) spinningMiddleRotation else (-pullProgress * 170f)
    val coreAlpha = if (isRefreshing) corePulseAlpha else (0.6f + pullProgress * 0.4f).coerceIn(0f, 1f)
    val coreScale = if (isRefreshing) corePulseScale else (0.7f + pullProgress * 0.3f).coerceIn(0.7f, 1f)

    // Ethereal floating capsule housing
    Box(
        modifier = modifier
            .statusBarsPadding()
            .padding(top = (8.dp + (pullProgress * 16f).dp).coerceAtMost(36.dp))
            .graphicsLayer {
                alpha = currentAlpha
                scaleX = currentScale
                scaleY = currentScale
            }
            .clip(CircleShape)
            .background(SystemDarkElevated.copy(alpha = 0.90f))
            .border(
                width = 0.75.dp,
                brush = Brush.linearGradient(
                    listOf(
                        AccentGold.copy(alpha = 0.45f * currentAlpha),
                        SeparatorColor.copy(alpha = 0.25f * currentAlpha)
                    )
                ),
                shape = CircleShape
            )
            .padding(7.dp)
            .size(40.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerRadius = (size.minDimension / 2f) - 1.5.dp.toPx()
            val middleRadius = outerRadius * 0.68f
            val innerRadius = outerRadius * 0.36f

            // ── 1. Outer Astrolabe Ring & Celestial Degree Ticks ──
            drawCircle(
                color = AccentGold.copy(alpha = 0.40f * currentAlpha),
                radius = outerRadius,
                style = Stroke(width = 0.85.dp.toPx())
            )

            rotate(outerRotation, pivot = center) {
                // 12 Celestial divisions (Zodiac hours / Cardinal points)
                for (i in 0 until 12) {
                    val angleDeg = i * 30.0
                    val rad = Math.toRadians(angleDeg)
                    val isCardinal = i % 3 == 0 // 0°, 90°, 180°, 270° (Asc, MC, Dsc, IC)

                    val tickLength = if (isCardinal) 4.2.dp.toPx() else 2.2.dp.toPx()
                    val tickColor = if (isCardinal) {
                        AccentGold.copy(alpha = 0.95f * currentAlpha)
                    } else {
                        AccentIvory.copy(alpha = 0.35f * currentAlpha)
                    }
                    val strokeWidth = if (isCardinal) 1.2.dp.toPx() else 0.75.dp.toPx()

                    val startX = center.x + (outerRadius - tickLength) * cos(rad).toFloat()
                    val startY = center.y + (outerRadius - tickLength) * sin(rad).toFloat()
                    val endX = center.x + outerRadius * cos(rad).toFloat()
                    val endY = center.y + outerRadius * sin(rad).toFloat()

                    drawLine(
                        color = tickColor,
                        start = Offset(startX, startY),
                        end = Offset(endX, endY),
                        strokeWidth = strokeWidth
                    )
                }
            }

            // ── 2. Middle Planetary Orbit Ring with Planetary Beads ──
            rotate(middleRotation, pivot = center) {
                // Dashed orbital ellipse/track
                drawCircle(
                    color = AccentBlue.copy(alpha = 0.50f * currentAlpha),
                    radius = middleRadius,
                    style = Stroke(
                        width = 0.85.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(4.5.dp.toPx(), 4.5.dp.toPx()),
                            phase = 0f
                        )
                    )
                )

                // 1) Sun Node (Gold with micro aura)
                val pSun = Offset(center.x + middleRadius, center.y)
                drawCircle(
                    color = AccentGold.copy(alpha = 0.25f * currentAlpha),
                    radius = 3.6.dp.toPx(),
                    center = pSun
                )
                drawCircle(
                    color = AccentGold.copy(alpha = 0.95f * currentAlpha),
                    radius = 2.0.dp.toPx(),
                    center = pSun
                )

                // 2) Moon Node (Ivory) at 135 degrees
                val radMoon = Math.toRadians(135.0)
                val pMoon = Offset(
                    center.x + middleRadius * cos(radMoon).toFloat(),
                    center.y + middleRadius * sin(radMoon).toFloat()
                )
                drawCircle(
                    color = AccentIvory.copy(alpha = 0.90f * currentAlpha),
                    radius = 1.6.dp.toPx(),
                    center = pMoon
                )

                // 3) Astral Star Node (Celestial Blue) at 250 degrees
                val radStar = Math.toRadians(250.0)
                val pStar = Offset(
                    center.x + middleRadius * cos(radStar).toFloat(),
                    center.y + middleRadius * sin(radStar).toFloat()
                )
                drawCircle(
                    color = AccentBlue.copy(alpha = 0.80f * currentAlpha),
                    radius = 1.3.dp.toPx(),
                    center = pStar
                )
            }

            // ── 3. Inner Sacred Geometry: 4-Pointed Radiant Celestial Star Core ──
            val starPath = Path().apply {
                val rOuter = innerRadius * coreScale
                val rInner = rOuter * 0.28f
                for (step in 0 until 8) {
                    val r = if (step % 2 == 0) rOuter else rInner
                    val angleRad = Math.toRadians((step * 45.0) - 90.0)
                    val px = center.x + r * cos(angleRad).toFloat()
                    val py = center.y + r * sin(angleRad).toFloat()
                    if (step == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }

            drawPath(
                path = starPath,
                color = AccentGold.copy(alpha = 0.85f * coreAlpha * currentAlpha)
            )

            // Luminous focal nucleus
            drawCircle(
                color = AccentIvory.copy(alpha = currentAlpha),
                radius = 1.3.dp.toPx(),
                center = center
            )
        }
    }
}
