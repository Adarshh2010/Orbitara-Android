package com.orbitara.astrology.ui.components

import com.orbitara.astrology.R
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

// ═══════════════════════════════════════════════════════════════
//  Revolut-Style Premium Rounded Button System
//
//  Design language:
//  - Full pill shape (CircleShape / large corner radius)
//  - Solid, confident fill — no noisy gradients
//  - Theme-aware: dark button on light canvas, light button on dark canvas
//  - Subtle press-scale spring animation (0.97)
//  - Clean, medium-weight sans-serif label
//  - Generous 54dp height with balanced horizontal padding
// ═══════════════════════════════════════════════════════════════

/**
 * Primary CTA — Revolut-style solid rounded pill.
 * Dark fill on light backgrounds, near-white on dark backgrounds.
 */
@Composable
fun GoldenButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = OrbitaraTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = rememberHapticFeedback()
    var lastClickTime by remember { mutableStateOf(0L) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh,
        ),
        label = "revolut_btn_scale",
    )

    val shape = CircleShape

    // Revolut aesthetic: solid fill that contrasts with the canvas
    val fillColor = if (enabled) {
        if (palette.isDark) Color(0xFFF5EFE6) else Color(0xFF1C1917)
    } else {
        if (palette.isDark) Color(0xFF2A2A34) else Color(0xFFD5D0C8)
    }

    val labelColor = if (enabled) {
        if (palette.isDark) Color(0xFF0F0F14) else Color(0xFFF8F5EE)
    } else {
        if (palette.isDark) Color(0xFF5A5A64) else Color(0xFF9A9590)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(fillColor)
            .semantics { role = Role.Button }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    val now = android.os.SystemClock.uptimeMillis()
                    if (now - lastClickTime >= 350L) {
                        lastClickTime = now
                        haptic.play(HapticFeedbackType.Selection)
                        onClick()
                    }
                },
            )
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = labelColor,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            letterSpacing = 0.15.sp
        )
    }
}

/**
 * Secondary / Outlined — Revolut-style ghost pill.
 * Transparent fill with a subtle border, blending into the canvas.
 */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = OrbitaraTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = rememberHapticFeedback()
    var lastClickTime by remember { mutableStateOf(0L) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh,
        ),
        label = "revolut_sec_scale",
    )

    val shape = CircleShape

    val borderColor = if (enabled) {
        if (palette.isDark) Color(0xFF3A3A46) else Color(0xFFD5D0C8)
    } else {
        if (palette.isDark) Color(0xFF22222E) else Color(0xFFE6E0D6)
    }

    val labelColor = if (enabled) palette.textPrimary else palette.textMuted

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(Color.Transparent)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = shape
            )
            .semantics { role = Role.Button }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    val now = android.os.SystemClock.uptimeMillis()
                    if (now - lastClickTime >= 350L) {
                        lastClickTime = now
                        haptic.play(HapticFeedbackType.Selection)
                        onClick()
                    }
                },
            )
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = labelColor,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
        )
    }
}

/**
 * Plain text action — Revolut-style inline link button.
 * No background, just a tappable label with press-dim feedback.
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
    var lastClickTime by remember { mutableStateOf(0L) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh,
        ),
        label = "google_btn_scale",
    )

    val shape = CircleShape
    val palette = OrbitaraTheme.colors

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(Color.White)
            .border(1.dp, if (palette.isDark) Color.Transparent else palette.separator, shape)
            .semantics(mergeDescendants = true) { role = Role.Button }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    val now = android.os.SystemClock.uptimeMillis()
                    if (now - lastClickTime >= 350L) {
                        lastClickTime = now
                        haptic.play(HapticFeedbackType.Selection)
                        onClick()
                    }
                },
            )
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Google's own four-colour G, unaltered (Sign in with Google branding).
            Image(
                painter = painterResource(R.drawable.ic_google_g),
                contentDescription = null,
                modifier = Modifier.padding(end = 12.dp).size(20.dp),
            )
            Text(
                text = "Continue with Google",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF1F1F1F),
                fontSize = 18.sp,
            )
        }
    }
}

/**
 * Accent CTA — Revolut-style accent-tinted rounded pill.
 * Uses the app's gold/accent tone as background with dark text.
 * For premium upsells, special actions, and moments that need to stand out.
 */
@Composable
fun AccentButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = Color.Unspecified,
) {
    val palette = OrbitaraTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = rememberHapticFeedback()
    var lastClickTime by remember { mutableStateOf(0L) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh,
        ),
        label = "accent_btn_scale",
    )

    val shape = CircleShape

    val resolvedAccent = if (accentColor == Color.Unspecified) palette.accentGold else accentColor

    val fillColor = if (enabled) resolvedAccent else resolvedAccent.copy(alpha = 0.3f)
    val labelColor = if (enabled) Color(0xFF0F0F14) else Color(0xFF0F0F14).copy(alpha = 0.5f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(fillColor)
            .semantics { role = Role.Button }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    val now = android.os.SystemClock.uptimeMillis()
                    if (now - lastClickTime >= 350L) {
                        lastClickTime = now
                        haptic.play(HapticFeedbackType.Selection)
                        onClick()
                    }
                },
            )
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = labelColor,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            letterSpacing = 0.15.sp
        )
    }
}
