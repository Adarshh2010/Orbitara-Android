package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * iOS Prominent Primary Filled Button
 */
@Composable
fun GoldenButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = rememberHapticFeedback()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "ios_button_scale",
    )

    val shape = androidx.compose.foundation.shape.CircleShape

    // Natural iOS Premium Velvet Gold Gradient (Soft, warm luxury — never harsh)
    val buttonBrush = if (enabled) {
        androidx.compose.ui.graphics.Brush.verticalGradient(
            colors = listOf(
                Color(0xFFE5CE9F), // Soft warm champagne highlight
                Color(0xFFC8A96E)  // Natural antique stardust gold
            )
        )
    } else {
        androidx.compose.ui.graphics.Brush.verticalGradient(
            colors = listOf(
                Color(0x33C8A96E),
                Color(0x22C8A96E)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .scale(scale)
            .clip(shape)
            .background(brush = buttonBrush)
            .border(
                width = 0.5.dp,
                color = if (enabled) Color(0x66FFFFFF) else Color.Transparent,
                shape = shape
            )
            .semantics { role = Role.Button }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = Color(0xFF0F1014),
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            letterSpacing = 0.3.sp
        )
    }
}

/**
 * iOS Tinted / Secondary Button
 */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = rememberHapticFeedback()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "ios_sec_button_scale",
    )

    val shape = androidx.compose.foundation.shape.CircleShape
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .scale(scale)
            .clip(shape)
            .background(
                if (enabled) Color(0x14FFFFFF) else Color(0x08FFFFFF)
            )
            .border(
                width = 0.5.dp,
                color = if (enabled) StardustGold.copy(alpha = 0.35f) else SeparatorColor,
                shape = shape
            )
            // See GoldenButton above for why the role is set here.
            .semantics { role = Role.Button }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = AccentIvory,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
        )
    }
}

/**
 * iOS Plain Text Action Button
 */
@Composable
fun PlainIosButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = AccentBlue,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = rememberHapticFeedback()

    val alpha by animateFloatAsState(
        targetValue = if (isPressed) 0.4f else 1f,
        animationSpec = tween(100),
        label = "plain_btn_alpha",
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            // 48dp minimum, which this was under.
            //
            // 8dp vertical padding around a 16sp line comes out around 36dp tall. That is
            // below the 48dp minimum touch target in both the Material and WCAG 2.5.5
            // guidance, and this component is used for the low-emphasis text actions that sit
            // *next to* other controls — "Maybe Later" beside a purchase CTA, "Skip" beside
            // Continue. A target that is too small next to a target you did not want is how a
            // mis-tap becomes a purchase.
            //
            // sizeIn rather than height, so a caller can still make it bigger.
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .semantics { role = Role.Button }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    onClick()
                },
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = color.copy(alpha = alpha),
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
        )
    }
}

@Composable
fun GoogleSignInButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = rememberHapticFeedback()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "ios_button_scale",
    )

    val shape = androidx.compose.foundation.shape.CircleShape

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .scale(scale)
            .clip(shape)
            .background(Color.White)
            // Merged, because the label is assembled from two Text nodes — a styled "G" and
            // the wording beside it. Unmerged, TalkBack reads them as separate elements and
            // the first one announces as the single letter "G".
            .semantics(mergeDescendants = true) { role = Role.Button }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Using a simple styled text for the Google G instead of a heavy drawable
            Text(
                text = "G",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF4285F4),
                fontSize = 20.sp,
                modifier = Modifier.padding(end = 12.dp)
            )
            Text(
                text = "Continue with Google",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF1F1F1F),
                fontSize = 17.sp,
            )
        }
    }
}
