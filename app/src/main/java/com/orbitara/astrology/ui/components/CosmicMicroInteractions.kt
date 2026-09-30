package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPolicy
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * Organic tactile spring interaction modifier.
 *
 * Provides the signature luxury feel found in Co-Star and Apple Design Award winners:
 * crisp, low-travel contraction on touch (0.97f), instantaneous haptic tick on press down,
 * and deliberate smooth spring release with zero jitter.
 */
fun Modifier.cosmicPressable(
    enabled: Boolean = true,
    pressedScale: Float = 0.965f,
    hapticType: HapticFeedbackType = HapticFeedbackType.Selection,
    debounceMs: Long = 350L,
    onClick: () -> Unit,
): Modifier = this.composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = rememberHapticFeedback()
    var lastClickTime by remember { mutableStateOf(0L) }

    LaunchedEffect(isPressed) {
        if (isPressed && enabled) {
            haptic.play(hapticType)
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "cosmic_press_scale"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            onClick = {
                val now = android.os.SystemClock.uptimeMillis()
                if (now - lastClickTime >= debounceMs) {
                    lastClickTime = now
                    onClick()
                }
            }
        )
}

/**
 * Signature iOS Tactile Spring Interaction
 */
fun Modifier.iosPressable(
    enabled: Boolean = true,
    pressedScale: Float = 0.965f,
    hapticType: HapticFeedbackType = HapticFeedbackType.Selection,
    debounceMs: Long = 350L,
    onClick: () -> Unit,
): Modifier = this.cosmicPressable(
    enabled = enabled,
    pressedScale = pressedScale,
    hapticType = hapticType,
    debounceMs = debounceMs,
    onClick = onClick
)


/**
 * Breathing hairline starlight sweep.
 *
 * Adds a slow, hypnotic ambient luminance shift around card borders (cycle ~5500ms),
 * making the application feel alive and observant rather than static.
 */
fun Modifier.celestialBreathingBorder(
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(CosmicRadius.Large.dp),
    baseColor: Color = SeparatorColor,
    highlightColor: Color = Color.White,
    durationMs: Int = 6000
): Modifier = this.composed {
    val motionPolicy = LocalMotionPolicy.current
    if (motionPolicy.reduceMotion) {
        return@composed this.border(0.5.dp, baseColor, shape)
    }

    val transition = rememberInfiniteTransition(label = "celestial_border")
    val sweepProgress by transition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "border_sweep"
    )

    val brush = Brush.linearGradient(
        colors = listOf(
            baseColor,
            highlightColor.copy(alpha = 0.35f),
            baseColor
        ),
        start = Offset(100f * (sweepProgress - 0.35f), 0f),
        end = Offset(100f * (sweepProgress + 0.35f), 200f)
    )

    this.border(0.75.dp, brush, shape)
}

/**
 * Hypnotic ambient breathing aura that pulses subtly around interactive or selected items.
 */
@Composable
fun SubtleCelestialHalo(
    modifier: Modifier = Modifier,
    haloColor: Color = Color.White,
    sizeDp: Dp = 48.dp,
    cycleDurationMs: Int = 4000
) {
    val motionPolicy = LocalMotionPolicy.current
    if (motionPolicy.reduceMotion) return

    val transition = rememberInfiniteTransition(label = "celestial_halo")
    val scale by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(cycleDurationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_scale"
    )

    val alpha by transition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(cycleDurationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_alpha"
    )

    Box(
        modifier = modifier
            .size(sizeDp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .clip(CircleShape)
            .drawWithContent {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(haloColor.copy(alpha = 0.4f), Color.Transparent)
                    )
                )
            }
    )
}

/**
 * Habit-forming streak celebration micro-burst.
 *
 * Triggered on streak tap or daily check-in to provide high-dopamine, satisfying feedback.
 */
@Composable
fun StreakPulseBurst(
    trigger: Long,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val scale = remember { Animatable(1f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(trigger) {
        if (trigger > 0) {
            scale.snapTo(0.9f)
            alpha.snapTo(0.5f)
            scale.animateTo(
                targetValue = 1.05f,
                animationSpec = tween(400, easing = FastOutSlowInEasing)
            )
            alpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(300, easing = LinearEasing)
            )
            scale.snapTo(1f)
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (alpha.value > 0.01f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                        this.alpha = alpha.value
                    }
                    .clip(CircleShape)
                    .drawWithContent {
                        drawCircle(color = Color.White.copy(alpha = 0.25f))
                    }
            )
        }
        content()
    }
}
