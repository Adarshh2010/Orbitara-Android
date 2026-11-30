package com.orbitara.astrology.ui.components

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
 * The one slider in Orbitara: an engraved pill to slide along.
 *
 * A hairline gold track on the page's own paper, an ink puck carrying an arrow, and the words
 * in the reading serif, fading as the puck passes. The track fills with a quiet gold tint behind
 * it; past three quarters it glides home, turns to a tick and the next page opens. Released early
 * it settles back without bouncing. A tap anywhere also continues, for anyone who cannot drag.
 */
@Composable
fun SwipeToUnlockSlider(
    text: String = "Slide to begin",
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") thumbColor: Color = Color.White,
    trackHeight: Int = 64,
) {
    val haptic = rememberHapticFeedback()
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val c = com.orbitara.astrology.ui.home.today.rememberTodayColors()

    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    val inset = 5.dp
    val puck = (trackHeight.dp - inset * 2)
    val puckPx = with(density) { puck.toPx() }
    val insetPx = with(density) { inset.toPx() }

    val dragOffset = remember { Animatable(0f) }
    var isCompleted by remember { mutableStateOf(false) }
    val maxDragPx = (trackWidthPx - puckPx - insetPx * 2).coerceAtLeast(0f)
    val progress = if (maxDragPx > 0f) (dragOffset.value / maxDragPx).coerceIn(0f, 1f) else 0f
    val textAlpha = (1f - progress * 2f).coerceIn(0f, 1f)
    var lastTick by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(trackHeight.dp)
            .clip(RoundedCornerShape(50))
            .border(1.dp, c.gold.copy(alpha = if (c.isDark) 0.5f else 0.55f), RoundedCornerShape(50))
            .semantics(mergeDescendants = true) { contentDescription = text; role = androidx.compose.ui.semantics.Role.Button }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onUnlock)
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
            .draggable(
                orientation = Orientation.Horizontal,
                enabled = !isCompleted,
                state = rememberDraggableState { delta ->
                    if (!isCompleted && maxDragPx > 0f) coroutineScope.launch {
                        dragOffset.snapTo((dragOffset.value + delta).coerceIn(0f, maxDragPx))
                        // A light tick at each quarter, like a dial clicking past its marks.
                        val q = (dragOffset.value / maxDragPx * 4).toInt()
                        if (q > lastTick) { lastTick = q; haptic.play(HapticFeedbackType.Selection) }
                    }
                },
                onDragStopped = {
                    if (!isCompleted && maxDragPx > 0f) {
                        if (dragOffset.value >= maxDragPx * 0.75f) {
                            isCompleted = true
                            coroutineScope.launch {
                                dragOffset.animateTo(maxDragPx, tween(180, easing = FastOutSlowInEasing))
                                haptic.play(HapticFeedbackType.Success)
                                delay(240)
                                onUnlock()
                            }
                        } else coroutineScope.launch {
                            lastTick = 0
                            dragOffset.animateTo(0f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow))
                        }
                    }
                },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        // The gold tint the puck leaves behind it.
        if (dragOffset.value > 0f) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .width(with(density) { (dragOffset.value + puckPx + insetPx * 2).toDp() })
                    .clip(RoundedCornerShape(50))
                    .background(c.gold.copy(alpha = if (c.isDark) 0.16f else 0.12f)),
            )
        }
        // The words, in the reading serif, centred in the runway and fading as the puck passes.
        Box(
            Modifier.fillMaxWidth().padding(start = puck + inset + 6.dp, end = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = androidx.compose.ui.text.TextStyle(
                    fontFamily = com.orbitara.astrology.theme.OrbitaraSerifFamily,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                    fontWeight = FontWeight.Medium,
                    fontSize = 20.sp,
                    letterSpacing = 0.2.sp,
                ),
                color = c.ink.copy(alpha = textAlpha),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // The puck: ink, an arrow, a tick once it is home.
        Box(
            modifier = Modifier
                .padding(start = inset)
                .offset { IntOffset(dragOffset.value.roundToInt(), 0) }
                .size(puck)
                .clip(CircleShape)
                .background(c.primaryFill),
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(targetState = isCompleted || progress >= 0.85f, animationSpec = tween(140), label = "puck_icon") { home ->
                Icon(
                    imageVector = if (home) OrbitaraIcons.Check else OrbitaraIcons.ArrowRight,
                    contentDescription = null,
                    tint = c.primaryInk,
                    modifier = Modifier.size(if (home) 24.dp else 22.dp),
                )
            }
        }
    }
}
