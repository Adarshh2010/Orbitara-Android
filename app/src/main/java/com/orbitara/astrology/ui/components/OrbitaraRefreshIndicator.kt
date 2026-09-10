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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPolicy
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
 * - A radiant breathing 8-pointed celestial diamond star core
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
 * Features multi-speed gyroscopic spin, starlight corona, and fluid pull transitions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrbitaraRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    val motionPolicy = LocalMotionPolicy.current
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

    val spinningOuterRotation by if (!motionPolicy.reduceMotion) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "SpinningOuter"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val spinningMiddleRotation by if (!motionPolicy.reduceMotion) {
        infiniteTransition.animateFloat(
            initialValue = 360f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "SpinningMiddle"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val corePulseAlpha by if (!motionPolicy.reduceMotion) {
        infiniteTransition.animateFloat(
            initialValue = 0.40f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "CorePulseAlpha"
        )
    } else {
        remember { mutableFloatStateOf(0.85f) }
    }

    val corePulseScale by if (!motionPolicy.reduceMotion) {
        infiniteTransition.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.18f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "CorePulseScale"
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    // Pull Progress mapping
    // Liquid smooth iOS spring damping for pull progress
    val smoothPullProgress by animateFloatAsState(
        targetValue = if (isRefreshing) 1f else distanceFraction.coerceIn(0f, 1.3f),
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "smoothPullProgress"
    )

    val isVisible = isRefreshing || smoothPullProgress > 0.02f
    if (!isVisible) return

    val currentAlpha by animateFloatAsState(
        targetValue = if (isRefreshing) 1f else (smoothPullProgress * 1.5f).coerceIn(0f, 1f),
        animationSpec = tween(150),
        label = "pullAlpha"
    )
    val currentScale by animateFloatAsState(
        targetValue = if (isRefreshing) 1f else (0.60f + smoothPullProgress * 0.40f).coerceIn(0.60f, 1.05f),
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
        label = "pullScale"
    )
    val outerRotation = if (isRefreshing) spinningOuterRotation else (smoothPullProgress * 240f)
    val middleRotation = if (isRefreshing) spinningMiddleRotation else (-smoothPullProgress * 180f)
    val coreAlpha = if (isRefreshing) corePulseAlpha else (0.6f + smoothPullProgress * 0.4f).coerceIn(0f, 1f)
    val coreScale = if (isRefreshing) corePulseScale else (0.7f + smoothPullProgress * 0.3f).coerceIn(0.7f, 1f)

    // Smooth elastic vertical offset with gentle levitation pulse when refreshing
    val levitationOffset by if (isRefreshing && !motionPolicy.reduceMotion) {
        infiniteTransition.animateFloat(
            initialValue = -2f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "levitation"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val animatedTopPadding by animateDpAsState(
        targetValue = if (isRefreshing) 26.dp else (10.dp + (smoothPullProgress * 20f).dp).coerceAtMost(42.dp),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "animatedTopPadding"
    )

    // Ethereal floating capsule housing
    Box(
        modifier = modifier
            .statusBarsPadding()
            .padding(top = animatedTopPadding)
            .graphicsLayer {
                alpha = currentAlpha
                scaleX = currentScale
                scaleY = currentScale
                translationY = if (isRefreshing) levitationOffset else 0f
            }
            .clip(CircleShape)
            .background(SystemDarkElevated.copy(alpha = 0.94f))
            .border(
                width = 0.75.dp,
                brush = Brush.linearGradient(
                    listOf(
                        AccentGold.copy(alpha = 0.55f * currentAlpha),
                        SeparatorColor.copy(alpha = 0.30f * currentAlpha)
                    )
                ),
                shape = CircleShape
            )
            .padding(7.dp)
            .size(42.dp),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(id = com.orbitara.astrology.R.drawable.real_moon_hd),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = outerRotation }
                .clip(CircleShape),
            colorFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0f) }
            )
        )
    }
}

/**
 * Signature bespoke celestial refresh glyph.
 * Replaces generic Material spinning circles across the entire app with a high-luxury,
 * dual-arc celestial vortex featuring tapered starlight diamond heads and a radiant core.
 */
@Composable
fun CosmicRefreshIcon(
    modifier: Modifier = Modifier,
    isRefreshing: Boolean = false,
    tint: Color = AccentGold,
    size: Dp = 16.dp
) {
    val motionPolicy = LocalMotionPolicy.current
    val infiniteTransition = rememberInfiniteTransition(label = "CosmicRefreshIconSpin")
    val rotation by if (isRefreshing && !motionPolicy.reduceMotion) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "refresh_spin"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    Canvas(modifier = modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val radius = (this.size.minDimension / 2f) - 1.2.dp.toPx()

        rotate(rotation, pivot = center) {
            // Arc 1: Top-right crescent
            drawArc(
                color = tint,
                startAngle = -25f,
                sweepAngle = 135f,
                useCenter = false,
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f)
            )

            // Arc 2: Bottom-left crescent
            drawArc(
                color = tint.copy(alpha = 0.85f),
                startAngle = 155f,
                sweepAngle = 135f,
                useCenter = false,
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f)
            )

            // Terminal diamond star node on Arc 1
            val rad1 = Math.toRadians(110.0)
            val p1 = Offset(center.x + radius * cos(rad1).toFloat(), center.y + radius * sin(rad1).toFloat())
            drawCircle(color = tint, radius = 1.6.dp.toPx(), center = p1)

            // Terminal diamond star node on Arc 2
            val rad2 = Math.toRadians(290.0)
            val p2 = Offset(center.x + radius * cos(rad2).toFloat(), center.y + radius * sin(rad2).toFloat())
            drawCircle(color = tint, radius = 1.6.dp.toPx(), center = p2)

            // Central astral diamond core
            val coreSize = radius * 0.32f
            val starPath = Path().apply {
                moveTo(center.x, center.y - coreSize)
                lineTo(center.x + coreSize * 0.38f, center.y)
                lineTo(center.x, center.y + coreSize)
                lineTo(center.x - coreSize * 0.38f, center.y)
                close()
            }
            drawPath(path = starPath, color = tint)
        }
    }
}
