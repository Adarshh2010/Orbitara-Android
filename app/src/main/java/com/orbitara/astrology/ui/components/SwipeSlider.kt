package com.orbitara.astrology.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.SystemBlack
import com.orbitara.astrology.theme.SystemDarkGrouped
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlin.math.roundToInt

@Composable
fun SwipeToUnlockSlider(
    text: String,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    
    var sliderWidth by remember { mutableFloatStateOf(0f) }
    val thumbSize = 56.dp
    val thumbSizePx = with(LocalDensity.current) { thumbSize.toPx() }
    
    var offsetX by remember { mutableFloatStateOf(0f) }
    val isUnlocked = sliderWidth > 0 && offsetX >= sliderWidth - thumbSizePx
    
    LaunchedEffect(isUnlocked) {
        if (isUnlocked) {
            haptic.play(HapticFeedbackType.Success)
            onUnlock()
        }
    }
    
    // Text opacity fades out as you swipe
    val textAlpha = 1f - (offsetX / (sliderWidth.takeIf { it > 0 } ?: 100f)).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(CircleShape)
            .glassmorphicBackground(tint = SystemDarkGrouped.copy(alpha = 0.5f))
            .onGloballyPositioned { layoutCoordinates ->
                sliderWidth = layoutCoordinates.size.width.toFloat()
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // Background text
        Text(
            text = text,
            color = AccentIvory.copy(alpha = textAlpha),
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            modifier = Modifier.align(Alignment.Center)
        )
        
        // Thumb
        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), 0) }
                .size(thumbSize)
                .padding(4.dp)
                .clip(CircleShape)
                .background(AccentIvory)
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        if (!isUnlocked) {
                            val maxDrag = (sliderWidth - thumbSizePx).coerceAtLeast(0f)
                            offsetX = (offsetX + delta).coerceIn(0f, maxDrag)
                        }
                    },
                    onDragStopped = {
                        if (!isUnlocked) {
                            val maxDrag = (sliderWidth - thumbSizePx).coerceAtLeast(0f)
                            if (offsetX >= maxDrag * 0.7f) {
                                offsetX = maxDrag
                            } else {
                                offsetX = 0f
                            }
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = SystemBlack,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}
