package com.orbitara.astrology.ui.onboarding.cinematic

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * Primary CTA for the cinematic onboarding flow.
 *
 * Designed with tactile presence:
 * - Idle: Confident solid pill with subtle celestial rim light and ambient warmth.
 * - Pressed: Spring scale to 0.97, shadow compresses, top specular shift, haptic click.
 * - Disabled: Muted ground, dim text, no elevation.
 * - Transitioning: Subtle breathing pulse while navigating.
 * - No standard Material ripple (no circular ink dispersion).
 */
@Composable
fun CinematicContinueButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isTransitioning: Boolean = false,
) {
    val palette = OrbitaraTheme.colors
    val isDark = palette.isDark
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = rememberHapticFeedback()
    var lastClickTime by remember { mutableLongStateOf(0L) }

    // Press scale: 0.97f with responsive spring or instant snap for reduced motion
    val scale by animateFloatAsState(
        targetValue = when {
            !enabled -> 1f
            isPressed -> 0.97f
            else -> 1f
        },
        animationSpec = if (reduceMotion) snap() else OrbitaraMotion.responsive(),
        label = "cinematic_btn_scale",
    )

    // Shadow compression on press
    val elevation by animateDpAsState(
        targetValue = when {
            !enabled -> 0.dp
            isPressed -> 2.dp
            isDark -> 10.dp
            else -> 6.dp
        },
        animationSpec = if (reduceMotion) snap() else tween(OrbitaraMotion.Micro),
        label = "cinematic_btn_elevation",
    )

    // Base fill colors
    val baseFillColor = when {
        !enabled -> if (isDark) Color(0xFF24242E) else Color(0xFFD5D0C8)
        isDark -> Color(0xFFF6F0E7) // Ivory champagne on dark canvas
        else -> Color(0xFF181615) // Deep obsidian on light canvas
    }

    val labelColor = when {
        !enabled -> if (isDark) Color(0xFF626270) else Color(0xFF9A9590)
        isDark -> Color(0xFF0F0E12)
        else -> Color(0xFFFAF7F2)
    }

    // Specular highlight: subtle top-lit illumination when idle, receding on press
    val highlightAlpha = when {
        !enabled -> 0f
        isPressed -> 0.05f
        isDark -> 0.22f
        else -> 0.12f
    }

    val shape = CircleShape

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = if (isDark) AccentGold.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.18f),
                spotColor = if (isDark) Color.Black.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.25f),
            )
            .clip(shape)
            .background(baseFillColor)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = highlightAlpha),
                        Color.Transparent,
                    ),
                    startY = 0f,
                    endY = 70f,
                )
            )
            .semantics { role = Role.Button }
            .clickable(
                enabled = enabled && !isTransitioning,
                interactionSource = interactionSource,
                indication = null, // No Material ripple
                onClick = {
                    val now = android.os.SystemClock.uptimeMillis()
                    if (now - lastClickTime >= 350L) {
                        lastClickTime = now
                        haptic.play(HapticFeedbackType.Selection)
                        onClick()
                    }
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = labelColor,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            letterSpacing = 0.2.sp,
        )
    }
}
