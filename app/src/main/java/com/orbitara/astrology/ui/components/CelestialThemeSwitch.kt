package com.orbitara.astrology.ui.components

import android.content.Context
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import com.orbitara.astrology.utils.LocalMotionPreferences
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.SystemDarkElevated
import com.orbitara.astrology.theme.ThemeMode
import com.orbitara.astrology.theme.ThemePreferences
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * ═════════════════════════════════════════════════════════════════════════
 *  Orbitara Celestial Day/Night Theme Switch
 * ═════════════════════════════════════════════════════════════════════════
 *
 * An authentic, high-fidelity day/night capsule toggle switch matching the
 * user's reference designs:
 *
 * - Day Mode: Rich azure sky, soft fluffy cumulus cloud banks, warm golden glowing sun,
 *   with an incandescent white sliding orb thumb on the left.
 * - Night Mode: Deep midnight cosmic indigo sky, delicate glittering stars, golden crescent moon,
 *   moonlit clouds, with an incandescent lunar white sliding orb thumb on the right.
 * - Underneath: Inverted glossy mirror reflection with soft depth blur and downward fading gradient.
 * - Label: Spaced editorial title "D A Y   M O D E" / "N I G H T   M O D E".
 * - Gesture: Supports both 1:1 real-time finger swiping & quick tapping with Apple-grade spring physics.
 */

@Composable
fun CelestialThemeSwitch(
    modifier: Modifier = Modifier,
    isDark: Boolean = ThemePreferences.isCurrentDark(),
    onToggle: (Boolean) -> Unit = {},
    showLabel: Boolean = true,
    showReflection: Boolean = true,
    width: Dp = 230.dp,
    height: Dp = 74.dp,
) {
    val haptic = rememberHapticFeedback()
    val density = LocalDensity.current

    val ambient = LocalMotionPreferences.current.allowAmbientMotion
    val twinkleFactor by if (ambient) {
        val infiniteTransition = rememberInfiniteTransition(label = "celestialTwinkle")
        infiniteTransition.animateFloat(
            initialValue = 0.70f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "twinkle"
        )
    } else {
        remember { mutableFloatStateOf(1.0f) }
    }

    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(if (isDark) 1f else 0f) }

    val targetProgress = if (isDark) 1f else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = if (isDragging) dragProgress else targetProgress,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "themeProgress"
    )

    val currentProgress = if (isDragging) dragProgress else animatedProgress

    Column(
        modifier = modifier.semantics {
            contentDescription = if (isDark) "Night Mode Active. Tap or swipe to switch to Day Mode"
                                 else "Day Mode Active. Tap or swipe to switch to Night Mode"
            role = Role.Switch
        },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Mode Eyebrow Label ("D A Y   M O D E" / "N I G H T   M O D E")
        if (showLabel) {
            val labelText = if (currentProgress < 0.5f) "D A Y   M O D E" else "N I G H T   M O D E"
            val labelColor = lerp(
                Color(0xFFE0ECFA),
                Color(0xFFCAD0E8),
                currentProgress
            )
            Text(
                text = labelText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 4.sp,
                color = labelColor,
                modifier = Modifier.padding(bottom = 14.dp)
            )
        }

        // The Capsule Switch Container
        Box(
            modifier = Modifier
                .width(width)
                .height(height)
                .clip(RoundedCornerShape(percent = 50))
                .border(
                    width = 1.dp,
                    color = lerp(
                        Color.White.copy(alpha = 0.45f),
                        Color(0xFF4C5282).copy(alpha = 0.55f),
                        currentProgress
                    ),
                    shape = RoundedCornerShape(percent = 50)
                )
                .pointerInput(isDark) {
                    val widthPx = with(density) { width.toPx() }
                    val heightPx = with(density) { height.toPx() }
                    val thumbDiameterPx = heightPx * 0.84f
                    val paddingPx = heightPx * 0.08f
                    val travelPx = widthPx - thumbDiameterPx - (paddingPx * 2f)

                    detectHorizontalDragGestures(
                        onDragStart = {
                            isDragging = true
                            dragProgress = if (isDark) 1f else 0f
                        },
                        onDragEnd = {
                            val newIsDark = dragProgress >= 0.5f
                            isDragging = false
                            if (newIsDark != isDark) {
                                haptic.play(HapticFeedbackType.Medium)
                                onToggle(newIsDark)
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            if (travelPx > 0f) {
                                val deltaFraction = dragAmount / travelPx
                                dragProgress = (dragProgress + deltaFraction).coerceIn(0f, 1f)
                            }
                        }
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    haptic.play(HapticFeedbackType.Medium)
                    onToggle(!isDark)
                }
        ) {
            CelestialCapsuleContent(
                progress = currentProgress,
                twinkleFactor = twinkleFactor,
                modifier = Modifier.matchParentSize()
            )
        }

        // Glossy Inverted Mirror Reflection Below
        if (showReflection) {
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .width(width)
                    .height(height * 0.62f)
                    .graphicsLayer {
                        scaleY = -1f
                        alpha = 0.35f
                    }
                    .clip(RoundedCornerShape(percent = 50))
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f)),
                                startY = 0f,
                                endY = size.height
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
                    .blur(radius = 6.dp)
            ) {
                CelestialCapsuleContent(
                    progress = currentProgress,
                    twinkleFactor = twinkleFactor,
                    modifier = Modifier.matchParentSize()
                )
            }
        }
    }
}

/**
 * Compact Celestial Switch designed specifically for app headers, top bars,
 * and quick-action rows.
 */
@Composable
fun CompactCelestialSwitch(
    modifier: Modifier = Modifier,
    isDark: Boolean = ThemePreferences.isCurrentDark(),
    onToggle: (Boolean) -> Unit = {},
    width: Dp = 104.dp,
    height: Dp = 38.dp,
) {
    val haptic = rememberHapticFeedback()
    val density = LocalDensity.current

    val ambient = LocalMotionPreferences.current.allowAmbientMotion
    val twinkleFactor by if (ambient) {
        val infiniteTransition = rememberInfiniteTransition(label = "compactTwinkle")
        infiniteTransition.animateFloat(
            initialValue = 0.70f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "twinkle"
        )
    } else {
        remember { mutableFloatStateOf(1.0f) }
    }

    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(if (isDark) 1f else 0f) }

    val targetProgress = if (isDark) 1f else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = if (isDragging) dragProgress else targetProgress,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "compactProgress"
    )

    val currentProgress = if (isDragging) dragProgress else animatedProgress

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(percent = 50))
            .border(
                width = 0.8.dp,
                color = lerp(
                    Color.White.copy(alpha = 0.40f),
                    Color(0xFF4C5282).copy(alpha = 0.50f),
                    currentProgress
                ),
                shape = RoundedCornerShape(percent = 50)
            )
            .pointerInput(isDark) {
                val widthPx = with(density) { width.toPx() }
                val heightPx = with(density) { height.toPx() }
                val thumbDiameterPx = heightPx * 0.84f
                val paddingPx = heightPx * 0.08f
                val travelPx = widthPx - thumbDiameterPx - (paddingPx * 2f)

                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        dragProgress = if (isDark) 1f else 0f
                    },
                    onDragEnd = {
                        val newIsDark = dragProgress >= 0.5f
                        isDragging = false
                        if (newIsDark != isDark) {
                            haptic.play(HapticFeedbackType.Medium)
                            onToggle(newIsDark)
                        }
                    },
                    onDragCancel = {
                        isDragging = false
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        if (travelPx > 0f) {
                            val deltaFraction = dragAmount / travelPx
                            dragProgress = (dragProgress + deltaFraction).coerceIn(0f, 1f)
                        }
                    }
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptic.play(HapticFeedbackType.Medium)
                onToggle(!isDark)
            }
            .semantics {
                contentDescription = if (isDark) "Night Mode. Tap to switch to Day"
                                     else "Day Mode. Tap to switch to Night"
                role = Role.Switch
            }
    ) {
        CelestialCapsuleContent(
            progress = currentProgress,
            twinkleFactor = twinkleFactor,
            modifier = Modifier.matchParentSize()
        )
    }
}

/**
 * Renders the authentic visual artwork (crossfading daytime and nighttime scenes)
 * with the sliding glowing incandescent white thumb orb.
 */
@Composable
private fun CelestialCapsuleContent(
    progress: Float,
    twinkleFactor: Float,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        // 1. Daytime Artwork (Azure sky, golden sun on right, fluffy clouds)
        if (progress < 0.99f) {
            Image(
                painter = painterResource(R.drawable.celestial_toggle_day),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        alpha = (1f - progress).coerceIn(0f, 1f)
                    }
            )
        }

        // 2. Nighttime Artwork (Midnight sky, golden crescent moon on left, stars, moonlit clouds)
        if (progress > 0.01f) {
            Image(
                painter = painterResource(R.drawable.celestial_toggle_night),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        alpha = progress.coerceIn(0f, 1f)
                    }
            )
        }

        // 3. Sliding Glowing Incandescent White Circular Thumb Orb
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val padding = h * 0.08f
            val thumbDiameter = h * 0.84f
            val thumbRadius = thumbDiameter / 2f
            val minX = padding + thumbRadius
            val maxX = w - padding - thumbRadius
            val thumbX = minX + (maxX - minX) * progress
            val thumbY = h / 2f
            val thumbCenter = Offset(thumbX, thumbY)

            // Radiant Outer Glow Halo (Spreads softly beyond the thumb)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.72f),
                        Color.White.copy(alpha = 0.32f),
                        Color.White.copy(alpha = 0.09f),
                        Color.Transparent
                    ),
                    center = thumbCenter,
                    radius = thumbRadius * 1.68f
                ),
                radius = thumbRadius * 1.68f,
                center = thumbCenter
            )

            // Brilliant White Core Disc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF),
                        Color(0xFFF4F7FC)
                    ),
                    center = Offset(thumbCenter.x - thumbRadius * 0.15f, thumbCenter.y - thumbRadius * 0.15f),
                    radius = thumbRadius
                ),
                radius = thumbRadius,
                center = thumbCenter
            )
        }
    }
}

/**
 * Full-screen / Modal Appearance Sanctuary dialog presenting the Celestial Day/Night toggle
 * with all luxury details and theme mode options.
 */
@Composable
fun CelestialAppearanceDialog(
    onDismissRequest: () -> Unit,
    currentThemeMode: ThemeMode = ThemePreferences.getThemeMode(LocalContext.current)
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val isDark = ThemePreferences.isCurrentDark()

    AlertDialog(
        onDismissRequest = onDismissRequest,
        containerColor = SystemDarkElevated,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Appearance & Sanctuary",
                    style = MaterialTheme.typography.titleMedium,
                    color = LabelPrimary,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismissRequest) {
                    Icon(
                        imageVector = OrbitaraIcons.Close,
                        contentDescription = "Close",
                        tint = LabelSecondary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                // The Hero Celestial Day / Night Switch with Mirror Reflection!
                CelestialThemeSwitch(
                    isDark = isDark,
                    onToggle = { newIsDark ->
                        val targetMode = if (newIsDark) ThemeMode.CELESTIAL_OBSIDIAN else ThemeMode.SOLAR_PARCHMENT
                        ThemePreferences.setThemeMode(context, targetMode)
                    },
                    showLabel = true,
                    showReflection = true,
                    width = 230.dp,
                    height = 74.dp
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Tap or swipe to switch between day and night colours.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelSecondary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Additional Advanced Theme Presets
                ThemeMode.entries.forEach { mode ->
                    val isSelected = currentThemeMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) AccentGold.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable {
                                haptic.play(HapticFeedbackType.Light)
                                ThemePreferences.setThemeMode(context, mode)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isSelected) AccentGold else LabelPrimary,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = mode.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = LabelSecondary,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                        if (isSelected) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = OrbitaraIcons.Check,
                                contentDescription = "Selected",
                                tint = AccentGold,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text(
                    text = "Done",
                    color = AccentGold,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}
