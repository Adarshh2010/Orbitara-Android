package com.orbitara.astrology.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Flagship Apple iOS "Slide to Unlock" styled Slider.
 *
 * Hallmarks of native iOS slider:
 * - Frosted glass translucent capsule track with Apple hairline border (0.5.dp).
 * - Smooth horizontal starlight shimmer wave continuously sweeping across text.
 * - Dynamic text fade-out as the user drags the puck forward.
 * - Solid pristine white/ivory circular puck with physical Apple multi-layer drop shadow.
 * - Sharp rounded iOS chevron icon inside the puck, morphing into a checkmark tick at the end.
 * - Visible target tick sign at the end of the track showing destination.
 * - Natural Apple spring physics (DampingRatioMediumBouncy) when released early.
 * - Silky smooth glide to completion, tick confirmation, and tactile haptic success feedback upon unlock.
 */
@Composable
fun SwipeToUnlockSlider(
    text: String = "Slide to reveal blueprint",
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
    thumbColor: Color = Color.White,
    trackHeight: Int = 60,
) {
    val haptic = rememberHapticFeedback()
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    val thumbInsetDp = 4.dp
    val thumbSizeDp = (trackHeight - (thumbInsetDp.value * 2).toInt()).dp
    val thumbSizePx = with(density) { thumbSizeDp.toPx() }
    val paddingPx = with(density) { thumbInsetDp.toPx() }

    val dragOffset = remember { Animatable(0f) }
    var isCompleted by remember { mutableStateOf(false) }

    val maxDragPx = (trackWidthPx - thumbSizePx - (paddingPx * 2)).coerceAtLeast(0f)

    // Continuous starlight shimmer animation across text (classic iOS light beam sweep)
    val infiniteTransition = rememberInfiniteTransition(label = "ios_slider_shimmer")
    val shimmerPhase by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer"
    )

    val progress = if (maxDragPx > 0f) (dragOffset.value / maxDragPx).coerceIn(0f, 1f) else 0f
    val isNearEnd = progress >= 0.80f || isCompleted

    // As user slides thumb, the text fades out seamlessly
    val textAlpha = (1f - (progress * 2.2f)).coerceIn(0f, 1f)

    val palette = OrbitaraTheme.colors
    val isDark = palette.isDark

    // Authentic iOS Frosted Glass Track Background
    val trackBg = if (isDark) {
        Color(0x3528203E)
    } else {
        Color(0xFFEDE6DA).copy(alpha = 0.90f)
    }

    val trackBorderColor = if (isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color.Black.copy(alpha = 0.10f)
    }

    val puckBorderColor by animateColorAsState(
        targetValue = if (isNearEnd) AccentGold.copy(alpha = 0.90f)
                      else if (isDark) Color(0x1F000000)
                      else Color(0x18000000),
        label = "puck_border"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(trackHeight.dp)
            .clip(RoundedCornerShape(trackHeight.dp / 2))
            .background(trackBg)
            .border(
                width = 0.5.dp,
                color = trackBorderColor,
                shape = RoundedCornerShape(trackHeight.dp / 2)
            )
            .onSizeChanged { size ->
                trackWidthPx = size.width.toFloat()
            }
            .draggable(
                orientation = Orientation.Horizontal,
                enabled = !isCompleted,
                state = rememberDraggableState { delta ->
                    if (!isCompleted && maxDragPx > 0f) {
                        coroutineScope.launch {
                            val target = (dragOffset.value + delta).coerceIn(0f, maxDragPx)
                            dragOffset.snapTo(target)
                        }
                    }
                },
                onDragStopped = {
                    if (!isCompleted && maxDragPx > 0f) {
                        if (dragOffset.value >= maxDragPx * 0.75f) {
                            isCompleted = true
                            coroutineScope.launch {
                                dragOffset.animateTo(
                                    maxDragPx,
                                    animationSpec = tween(160, easing = FastOutSlowInEasing)
                                )
                                haptic.play(HapticFeedbackType.Success)
                                delay(260) // Let the user see the tick confirmation
                                onUnlock()
                            }
                        } else {
                            coroutineScope.launch {
                                dragOffset.animateTo(
                                    0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                                haptic.play(HapticFeedbackType.Light)
                            }
                        }
                    }
                }
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        // Dynamic Glowing Fill Track Behind Thumb (Soft light trail)
        if (dragOffset.value > 0f) {
            val fillBrush = if (isDark) {
                Brush.horizontalGradient(
                    listOf(
                        AccentGold.copy(alpha = 0.28f),
                        AccentGold.copy(alpha = 0.08f)
                    )
                )
            } else {
                Brush.horizontalGradient(
                    listOf(
                        AccentGold.copy(alpha = 0.22f),
                        AccentGold.copy(alpha = 0.04f)
                    )
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(with(density) { (dragOffset.value + thumbSizePx / 2 + paddingPx).toDp() })
                    .clip(RoundedCornerShape(trackHeight.dp / 2))
                    .background(fillBrush)
            )
        }

        // Destination Tick Target at the right end of track
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = thumbInsetDp + 8.dp)
                .size(thumbSizeDp - 14.dp)
                .clip(CircleShape)
                .background(
                    if (isDark) Color.White.copy(alpha = 0.08f + (progress * 0.10f))
                    else Color.Black.copy(alpha = 0.05f + (progress * 0.08f))
                )
                .border(
                    width = 1.dp,
                    color = if (isDark) AccentGold.copy(alpha = 0.25f + (progress * 0.45f))
                            else AccentGold.copy(alpha = 0.35f + (progress * 0.45f)),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Confirm destination",
                tint = if (isDark) AccentGold.copy(alpha = 0.50f + (progress * 0.50f))
                       else AccentGold.copy(alpha = 0.65f + (progress * 0.35f)),
                modifier = Modifier.size(20.dp)
            )
        }

        // Shimmering Centered iOS Text (positioned in the runway clear of resting thumb and end tick)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = thumbSizeDp + thumbInsetDp + 8.dp,
                    end = thumbSizeDp + 6.dp
                ),
            contentAlignment = Alignment.Center
        ) {
            val shimmerBrush = Brush.horizontalGradient(
                colors = if (isDark) {
                    listOf(
                        Color(0x85FFFFFF).copy(alpha = 0.55f * textAlpha),
                        Color.White.copy(alpha = 1.0f * textAlpha),
                        Color(0x85FFFFFF).copy(alpha = 0.55f * textAlpha),
                    )
                } else {
                    listOf(
                        Color(0xFF5A4C3A).copy(alpha = 0.70f * textAlpha),
                        Color(0xFF140D04).copy(alpha = 1.0f * textAlpha),
                        Color(0xFF5A4C3A).copy(alpha = 0.70f * textAlpha),
                    )
                },
                startX = trackWidthPx * (shimmerPhase - 0.30f),
                endX = trackWidthPx * (shimmerPhase + 0.30f)
            )

            Text(
                text = text,
                style = androidx.compose.ui.text.TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.3.sp,
                    brush = shimmerBrush
                ),
                maxLines = 1,
                softWrap = false,
            )
        }

        // Draggable Apple iOS Circular Puck (Thumb Knob)
        Box(
            modifier = Modifier
                .padding(start = thumbInsetDp)
                .offset { IntOffset(dragOffset.value.roundToInt(), 0) }
                .size(thumbSizeDp)
                .shadow(
                    elevation = 6.dp,
                    shape = CircleShape,
                    spotColor = Color(0x45000000),
                    ambientColor = Color(0x30000000)
                )
                .clip(CircleShape)
                .background(
                    if (isDark) {
                        Color(0xFFFFFFFF)
                    } else {
                        Color(0xFFFCFBF8)
                    }
                )
                .border(
                    width = if (isNearEnd) 1.5.dp else 0.5.dp,
                    color = puckBorderColor,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Crossfade(
                targetState = isNearEnd,
                animationSpec = tween(120),
                label = "thumb_icon"
            ) { nearEnd ->
                if (nearEnd) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Confirmed",
                        tint = if (isDark) Color(0xFF120E1C) else Color(0xFF161022),
                        modifier = Modifier
                            .size(26.dp)
                            .graphicsLayer {
                                scaleX = 1.10f
                                scaleY = 1.10f
                            }
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Slide to unlock",
                        tint = Color(0xFF1A1624),
                        modifier = Modifier
                            .size(24.dp)
                            .graphicsLayer {
                                scaleX = 1f + (progress * 0.08f)
                                scaleY = 1f + (progress * 0.08f)
                            }
                    )
                }
            }
        }
    }
}
